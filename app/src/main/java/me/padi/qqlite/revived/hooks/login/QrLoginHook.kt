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

internal object QrLoginHook : BaseHook() {
    private const val ACTION_TO_WELCOME = 0x7e090063
    private const val ACTION_TO_QR_LOGIN = 0x7e090064

    private var installed = false

    override fun reset() {
        installed = false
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
        module.intercept(
            watchFragment.getDeclaredMethod(
                "X", watchFragment, Int::class.javaPrimitiveType, Bundle::class.java,
                Int::class.javaPrimitiveType, Any::class.java
            )
        ) {
            if (args[1] != ACTION_TO_WELCOME || !entryPoint.isInstance(args[0])) {
                return@intercept proceed()
            }
            // QQ's direct QR action removes the login entry point from the back stack.
            proceed(args.toTypedArray().apply { this[1] = ACTION_TO_QR_LOGIN })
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
