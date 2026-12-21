package me.padi.qqlite.revived.hooks.login

import android.content.res.Resources
import android.os.Bundle
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.view.doOnAttach
import androidx.core.widget.doAfterTextChanged
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.compose.screens.login.QrLoginScreen
import me.padi.qqlite.revived.hooks.common.BaseHook
import me.padi.qqlite.revived.shared.viewmodel.login.QrLoginViewModel
import me.padi.qqlite.revived.shared.viewmodel.login.QrLoginViewModel.Status
import me.padi.qqlite.revived.utils.addHostComposeView
import java.lang.ref.WeakReference
import java.lang.reflect.Method

internal object QrLoginHook : BaseHook() {
    private const val ACTION_TO_WELCOME = 0x7e090063
    private const val ACTION_TO_QR_LOGIN = 0x7e090064
    private const val ACTION_TO_SAVED_ACCOUNT = 0x7e09009e
    private const val ACTION_SWITCH_ACCOUNT = 0x7e090068
    private const val SAVED_ACCOUNT_DESTINATION = 0x7e090503
    private const val QR_LOGIN_DESTINATION = 0x7e09075a

    private var installed = false
    private var logoutAction: ((Any) -> Unit)? = null
    private var switchAccountController: WeakReference<Any>? = null
    private var dispatchingSwitchController: Any? = null

    override fun reset() {
        installed = false
        logoutAction = null
        switchAccountController = null
        dispatchingSwitchController = null
    }

    fun logoutAndSwitchAccount(rawAction: Any) {
        checkNotNull(logoutAction).invoke(rawAction)
    }

    override fun install(module: ModuleMainKt, classLoader: ClassLoader?) {
        if (installed) return
        val loader = requireClassLoader(classLoader)
        runCatching {
            val fragment = loader.loadClass("com.tencent.qqnt.account.login.ui.QrLoginFragment")
            val bindingField = fragment.getDeclaredField("f").apply { isAccessible = true }
            val qrSessionField = fragment.getDeclaredField("g").apply { isAccessible = true }
            val refresh = qrSessionField.type.getMethod("b")
            val statusField = bindingField.type.getField("d")
            val qrField = bindingField.type.getField("c")
            val registrationField = bindingField.type.getField("b")
            module.intercept(
                fragment.getDeclaredMethod("a0", LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java)
            ) {
                val result = proceed()
                val original = result as? ViewGroup ?: return@intercept result
                val hostFragment = thisObject ?: return@intercept original
                runCatching {
                    val binding = bindingField.get(hostFragment) ?: return@runCatching original
                    val qr = qrField.get(binding) as? View ?: return@runCatching original
                    val statusText = statusField.get(binding) as? TextView ?: return@runCatching original
                    val registration = registrationField.get(binding) as? TextView
                    val session = qrSessionField.get(hostFragment) ?: return@runCatching original
                    val model = QrLoginViewModel()
                    val statuses = statusText.resources.loginStatuses()
                    fun updateStatus() {
                        val text = statusText.text.toString()
                        model.update(statuses[text] ?: Status.Failed, text)
                    }
                    FrameLayout(original.context).apply {
                        addView(original, fullSize())
                        original.visibility = View.INVISIBLE
                        original.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                        var watcher: TextWatcher? = null
                        addHostComposeView(
                            tag = "QQRevived.QrLogin",
                            bindingKey = 0x51524C51,
                            isolateComposition = true,
                            layoutParamsFactory = { fullSize() },
                            onOwnerReady = {
                                watcher = statusText.doAfterTextChanged { updateStatus() }
                                updateStatus()
                            },
                            onOwnerDestroyed = {
                                watcher?.let(statusText::removeTextChangedListener)
                                watcher = null
                            }
                        ) {
                            QrLoginScreen(
                                model = model,
                                qr = qr,
                                registrationLabel = registration?.takeIf { it.visibility == View.VISIBLE }?.text?.toString(),
                                onRegister = { registration?.performClick() },
                                onRefresh = {
                                    model.update(Status.Loading, "二维码加载中")
                                    runCatching { refresh.invoke(session) }
                                        .onFailure {
                                            module.logHook(Log.WARN, "Unable to renew QQ login QR code", it)
                                            model.update(Status.Failed, "加载二维码失败")
                                        }
                                }
                            )
                        }
                    }
                }.onFailure { module.logHook(Log.WARN, "QQ QR login screen could not be replaced", it) }
                    .getOrDefault(original)
            }
            hookFirstLaunch(module, loader)
            installed = true
            runCatching { hookLoginNavigation(module, loader) }
                .onFailure { module.logHook(Log.WARN, "QQ direct QR login navigation hook skipped", it) }
        }.onFailure { module.logHook(Log.WARN, "QQ QR login hook skipped", it) }
    }

    private fun hookLoginNavigation(module: ModuleMainKt, loader: ClassLoader) {
        val entryPoint = loader.loadClass("com.tencent.qqnt.account.login.ui.LoginEntryPointFragment")
        val watchFragment = loader.loadClass("com.tencent.qqnt.watch.ui.kit.WatchFragment")
        val fragmentType = loader.loadClass("androidx.fragment.app.Fragment")
        val findController = loader.loadClass("androidx.navigation.fragment.NavHostFragment")
            .getDeclaredMethod("U", fragmentType)
        module.intercept(
            watchFragment.getDeclaredMethod(
                "X", watchFragment, Int::class.javaPrimitiveType, Bundle::class.java,
                Int::class.javaPrimitiveType, Any::class.java
            )
        ) {
            val fragment = args[0]
            if (!entryPoint.isInstance(fragment)) return@intercept proceed()

            val requestedController = switchAccountController?.get()
            val switchingAccount = requestedController != null && runCatching {
                findController.invoke(null, fragment) === requestedController
            }.getOrDefault(false)
            val action = args[1]
            if (switchingAccount && action != ACTION_TO_SAVED_ACCOUNT) switchAccountController = null
            if (action != ACTION_TO_WELCOME) return@intercept proceed()

            // QQ's direct QR action removes the login entry point from the back stack.
            proceed(args.toTypedArray().apply { this[1] = ACTION_TO_QR_LOGIN })
        }

        runCatching {
            hookSavedAccountSwitch(module, loader, findController)
            bindLogoutAction(loader, fragmentType, findController)
        }
            .onFailure { module.logHook(Log.WARN, "QQ logout action binding skipped", it) }
    }

    private fun hookSavedAccountSwitch(module: ModuleMainKt, loader: ClassLoader, findController: Method) {
        val savedAccount = loader.loadClass("com.tencent.qqnt.account.login.ui.LoginWithStateFragment")
        val bindingField = savedAccount.getDeclaredField("f").apply { isAccessible = true }
        val switchButton = bindingField.type.getField("d")
        val controllerType = findController.returnType
        val optionsType = loader.loadClass("androidx.navigation.NavOptions")
        val intType = Integer.TYPE
        val booleanType = java.lang.Boolean.TYPE
        val options = optionsType.getDeclaredConstructor(
            booleanType, intType, booleanType, intType, intType, intType, intType
        ).newInstance(false, SAVED_ACCOUNT_DESTINATION, true, -1, -1, -1, -1)
        val currentDestination = controllerType.getDeclaredMethod("c")
        val destinationId = currentDestination.returnType.getDeclaredField("d").apply { isAccessible = true }
        val navigate = controllerType.getDeclaredMethod("f", intType, Bundle::class.java, optionsType)
        module.intercept(navigate) {
            if (thisObject === dispatchingSwitchController && args[0] == ACTION_SWITCH_ACCOUNT) {
                proceed(args.toTypedArray().apply { this[2] = options })
            } else {
                proceed()
            }
        }

        module.intercept(savedAccount.getDeclaredMethod("onViewCreated", View::class.java, Bundle::class.java)) {
            val result = proceed()
            val expectedController = switchAccountController?.get() ?: return@intercept result
            val hostFragment = thisObject ?: return@intercept result
            val root = args[0] as? View ?: return@intercept result
            runCatching {
                if (findController.invoke(null, hostFragment) !== expectedController) return@runCatching
                switchAccountController = null
                val button = switchButton.get(bindingField.get(hostFragment)) as? View ?: return@runCatching
                if (!button.hasOnClickListeners()) return@runCatching

                // Keep QQ's saved-account initialization and invoke its switch button after attachment.
                val visibility = root.visibility
                root.visibility = View.INVISIBLE
                root.doOnAttach {
                    val posted = root.post {
                        if (!root.isAttachedToWindow) {
                            root.visibility = visibility
                            return@post
                        }
                        dispatchingSwitchController = expectedController
                        try {
                            check(button.performClick())
                            val destination = currentDestination.invoke(expectedController)
                            check(destination != null && destinationId.getInt(destination) == QR_LOGIN_DESTINATION)
                        } catch (failure: Exception) {
                            root.visibility = visibility
                            module.logHook(Log.WARN, "Unable to continue to QQ QR login", failure)
                        } finally {
                            dispatchingSwitchController = null
                        }
                    }
                    if (!posted) root.visibility = visibility
                }
            }.onFailure { module.logHook(Log.WARN, "Unable to prepare QQ account switch", it) }
            result
        }
    }

    private fun bindLogoutAction(loader: ClassLoader, fragmentType: Class<*>, findController: Method) {
        val itemType = loader.loadClass("com.tencent.qqnt.watch.selftab.item.LogoutItem")
        val itemFragment = checkNotNull(itemType.superclass).getDeclaredField("b").apply { isAccessible = true }
        val requireParent = fragmentType.getMethod("requireParentFragment")
        val actionType = loader.loadClass("${itemType.name}\$onClick\$2")
        val createAction = actionType.getDeclaredConstructor(fragmentType).apply { isAccessible = true }
        val invokeAction = actionType.getDeclaredMethod("invoke").apply { isAccessible = true }
        logoutAction = { item ->
            check(itemType.isInstance(item))
            val parent = requireParent.invoke(itemFragment.get(item))
            val controller = checkNotNull(findController.invoke(null, parent))
            val action = createAction.newInstance(parent)
            val pending = WeakReference(controller)
            // Consume this when the logout callback's login graph reaches its entry fragment.
            switchAccountController = pending
            try {
                invokeAction.invoke(action)
            } catch (failure: Exception) {
                if (switchAccountController === pending) switchAccountController = null
                throw failure
            }
        }
    }

    private fun hookFirstLaunch(module: ModuleMainKt, loader: ClassLoader) {
        val fragment = loader.loadClass("com.tencent.qqnt.watch.mainframe.PrivacyLicenseFragment")
        val bindingField = fragment.getDeclaredField("f").apply { isAccessible = true }
        val agreeField = bindingField.type.getField("b")
        module.intercept(fragment.getDeclaredMethod("onViewCreated", View::class.java, Bundle::class.java)) {
            val result = proceed()
            val hostFragment = thisObject ?: return@intercept result
            val root = args.firstOrNull() as? View ?: return@intercept result
            val agree = runCatching { agreeField.get(bindingField.get(hostFragment)) as? View }
                .getOrNull() ?: return@intercept result
            root.visibility = View.INVISIBLE
            root.doOnAttach {
                root.post {
                    if (!root.isAttachedToWindow) return@post
                    runCatching { check(agree.performClick()) }
                        .onFailure {
                            root.visibility = View.VISIBLE
                            module.logHook(Log.WARN, "Unable to continue from QQ privacy screen", it)
                        }
                }
            }
            result
        }
    }

    private fun fullSize() = FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
    )

    @android.annotation.SuppressLint("ResourceType")
    private fun Resources.loginStatuses() = mapOf(
        // These string IDs belong to the QQ host APK.
        getString(0x7e1209df) to Status.Loading,
        getString(0x7e1209e1) to Status.Ready,
        getString(0x7e1209e3) to Status.Scanned,
        getString(0x7e1209e0) to Status.Success
    )
}
