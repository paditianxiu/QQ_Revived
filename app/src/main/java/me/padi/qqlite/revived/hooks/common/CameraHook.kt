package me.padi.qqlite.revived.hooks.common

import android.Manifest
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.doOnAttach
import androidx.core.widget.doAfterTextChanged
import me.padi.qqlite.revived.ModuleMainKt

internal object CameraHook : BaseHook() {
    private const val PERMISSION_LIST_KEY = "request_permission_list"
    private const val CAMERA_PERMISSION_REASON = "拍照功能需要获取相机权限"
    private const val CHAT_CAMERA_REQUEST_KEY = "QQRevived.ChatCamera"

    override fun install(module: ModuleMainKt, classLoader: ClassLoader?) {
        val loader = requireClassLoader(classLoader)
        runCatching { hookChatCamera(module, loader) }
            .onFailure { module.logHook(Log.WARN, "QQ chat system camera hook skipped", it) }
        runCatching { hookPermissionPage(module, loader) }
            .onFailure { module.logHook(Log.WARN, "QQ camera permission hook skipped", it) }
    }

    private fun hookChatCamera(module: ModuleMainKt, loader: ClassLoader) {
        val cameraUtils = loader.loadClass("com.tencent.qqnt.watch.camera.CameraUtils")
        val fragment = loader.loadClass("androidx.fragment.app.Fragment")
        val function1 = loader.loadClass("kotlin.jvm.functions.Function1")
        val function0 = loader.loadClass("kotlin.jvm.functions.Function0")
        val chatResult = loader.loadClass("com.tencent.watch.aio_impl.ui.frames.MenuFrame\$datas\$2\$onClick\$1")
        val getContext = fragment.getMethod("getContext")
        val systemCameraResult = loader.loadClass("${cameraUtils.name}\$startSysCameraFragment\$1")
            .getDeclaredConstructor(fragment, String::class.java, function1).apply { isAccessible = true }
        val permissionUtils = loader.loadClass("com.tencent.qqnt.watch.ui.componet.permission.PermissionUtils")
        val permissionRequester = permissionUtils.getField("a").get(null)
        val requestPermission = permissionUtils.getDeclaredMethod(
            "a", String::class.java, fragment, List::class.java, function1
        )
        module.intercept(cameraUtils.getDeclaredMethod(
            "a", cameraUtils, fragment, String::class.java, String::class.java, String::class.java,
            Int::class.javaObjectType, function1, function0, String::class.java, Int::class.javaPrimitiveType
        )) {
            val caller = args[1] ?: return@intercept proceed()
            val resultCallback = args[6]?.takeIf(chatResult::isInstance) ?: return@intercept proceed()
            runCatching {
                // The system camera returns a local image path to QQ's existing chat send callback.
                val onPermissionResult = systemCameraResult.newInstance(caller, CHAT_CAMERA_REQUEST_KEY, resultCallback)
                requestPermission.invoke(
                    permissionRequester, CAMERA_PERMISSION_REASON, caller,
                    listOf(Manifest.permission.CAMERA), onPermissionResult
                )
            }.onFailure {
                module.logHook(Log.WARN, "Unable to open the system camera for QQ chat", it)
                (getContext.invoke(caller) as? Context)?.let { context ->
                    Toast.makeText(context, "打开相机失败", Toast.LENGTH_SHORT).show()
                }
            }
            null
        }
    }

    private fun hookPermissionPage(module: ModuleMainKt, loader: ClassLoader) {
        val fragment = loader.loadClass("com.tencent.qqnt.watch.ui.componet.permission.PermissionRequestFragment")
        val requireArguments = fragment.getMethod("requireArguments")
        val bindingField = fragment.getDeclaredField("f").apply { isAccessible = true }
        val cancelField = bindingField.type.getField("b")
        val requestField = bindingField.type.getField("c")
        module.intercept(fragment.getDeclaredMethod("onViewCreated", View::class.java, Bundle::class.java)) {
            val result = proceed()
            val hostFragment = thisObject ?: return@intercept result
            val root = args.firstOrNull() as? View ?: return@intercept result
            if (args[1] != null) return@intercept result

            runCatching {
                val arguments = requireArguments.invoke(hostFragment) as? Bundle ?: return@runCatching
                if (arguments.getStringArrayList(PERMISSION_LIST_KEY) != listOf(Manifest.permission.CAMERA)) {
                    return@runCatching
                }

                val binding = bindingField.get(hostFragment) ?: return@runCatching
                val cancel = cancelField.get(binding) as? TextView ?: return@runCatching
                val request = requestField.get(binding) as? TextView ?: return@runCatching
                if (!request.hasOnClickListeners()) return@runCatching

                requestPermission(module, root, cancel, request)
            }.onFailure { module.logHook(Log.WARN, "Unable to open QQ camera permission request", it) }
            result
        }
    }

    private fun requestPermission(module: ModuleMainKt, root: View, cancel: TextView, request: TextView) {
        val originalVisibility = root.visibility
        var awaitingResult = true
        fun restorePage() {
            if (!awaitingResult) return
            awaitingResult = false
            root.visibility = originalVisibility
        }

        // QQ closes the fragment on approval and updates either button on denial.
        cancel.doAfterTextChanged { restorePage() }
        request.doAfterTextChanged { restorePage() }
        root.visibility = View.INVISIBLE
        root.doOnAttach {
            val posted = root.post {
                if (!root.isAttachedToWindow) {
                    restorePage()
                    return@post
                }
                runCatching { check(request.performClick()) }
                    .onFailure {
                        restorePage()
                        module.logHook(Log.WARN, "Unable to request QQ camera permission", it)
                    }
            }
            if (!posted) restorePage()
        }
    }
}
