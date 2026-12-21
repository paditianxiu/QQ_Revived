package me.padi.qqlite.revived.hooks.common

import android.app.Activity
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.webkit.MimeTypeMap
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.padi.qqlite.revived.ModuleMainKt
import java.io.File
import java.io.IOException
import java.lang.reflect.Proxy
import java.util.Locale
import java.util.WeakHashMap

internal object GalleryDocumentPickerHook : BaseHook() {
    private const val GALLERY = "com.tencent.qqnt.watch.gallery.GalleryFragment"
    private const val REQUEST_KEY = "request_key"
    private const val LOAD_VIDEO = "request_key_load_video"
    private const val LOAD_GIF = "request_key_is_load_gif"
    private const val RESULT_PATH = "request_result"
    private const val RESULT_MEDIA_TYPE = "request_result_media_type"
    private const val MAX_FILE_BYTES = 30L * 1024 * 1024
    private const val CACHE_MAX_AGE_MS = 24L * 60 * 60 * 1000

    override fun install(module: ModuleMainKt, classLoader: ClassLoader?) {
        val loader = requireClassLoader(classLoader)
        runCatching {
            val picker = HostPicker(module, loader)
            val destination = loader.loadClass("androidx.navigation.NavDestination")
            val navOptions = loader.loadClass("androidx.navigation.NavOptions")
            val extras = loader.loadClass("androidx.navigation.Navigator\$Extras")
            listOf(
                "androidx.navigation.fragment.FragmentNavigator",
                "com.tencent.qqnt.base.navigation.CustomFragmentNavigator"
            ).forEach { name ->
                runCatching {
                    val navigator = loader.loadClass(name)
                    val destinationType = loader.loadClass("$name\$Destination")
                    val targetName = destinationType.getDeclaredField("j").apply { isAccessible = true }
                    val managerField = navigator.getDeclaredField("b").apply { isAccessible = true }
                    module.intercept(navigator.getDeclaredMethod("b", destination, Bundle::class.java, navOptions, extras)) {
                        val target = args[0]
                        if (!destinationType.isInstance(target) || targetName.get(target) != GALLERY) {
                            return@intercept proceed()
                        }
                        val arguments = args[1] as? Bundle ?: return@intercept proceed()
                        val key = arguments.getString(REQUEST_KEY)?.takeIf(String::isNotBlank)
                            ?: return@intercept proceed()
                        val manager = managerField.get(thisObject) ?: return@intercept proceed()
                        val handled = runCatching { picker.open(manager, key, arguments) }
                            .onFailure { module.logHook(Log.WARN, "Unable to open Android document picker for QQ", it) }
                            .getOrDefault(false)
                        if (handled) null else proceed()
                    }
                }.onFailure { module.logHook(Log.WARN, "QQ document picker navigation hook skipped for $name", it) }
            }
        }.onFailure { module.logHook(Log.WARN, "QQ document picker hook skipped", it) }
    }

    private class HostPicker(private val module: ModuleMainKt, loader: ClassLoader) {
        private val managerType = loader.loadClass("androidx.fragment.app.FragmentManager")
        private val getPrimary = managerType.getMethod("getPrimaryNavigationFragment")
        private val setResult = managerType.getMethod("setFragmentResult", String::class.java, Bundle::class.java)
        private val clearListener = managerType.getMethod("clearFragmentResultListener", String::class.java)
        private val requireActivity = loader.loadClass("androidx.fragment.app.Fragment").getMethod("requireActivity")
        private val getRegistry = loader.loadClass("androidx.activity.ComponentActivity").getMethod("getActivityResultRegistry")
        private val registryType = getRegistry.returnType
        private val callbackType = loader.loadClass("androidx.activity.result.ActivityResultCallback")
        private val contract = loader.loadClass("androidx.activity.result.contract.ActivityResultContracts\$OpenDocument")
            .getConstructor().newInstance()
        private val register = registryType.getMethod(
            "register", String::class.java,
            loader.loadClass("androidx.activity.result.contract.ActivityResultContract"), callbackType
        )
        private val unregister = registryType.getMethod("unregister", String::class.java)
        private val launch = register.returnType.getMethod(
            "a", Any::class.java, loader.loadClass("androidx.core.app.ActivityOptionsCompat")
        )
        private val pending = WeakHashMap<Any, String>()

        fun open(manager: Any, key: String, arguments: Bundle): Boolean {
            val caller = getPrimary.invoke(manager) ?: return false
            val activity = requireActivity.invoke(caller) as? Activity ?: return false
            val registry = getRegistry.invoke(activity) ?: return false
            val registryKey = "QQRevived.Gallery.$key"
            val pendingKey = pending[registry]
            if (pendingKey != null) {
                if (pendingKey != registryKey) clearListener.invoke(manager, key)
                return true
            }

            val allowVideo = arguments.getBoolean(LOAD_VIDEO, true)
            val allowGif = arguments.getBoolean(LOAD_GIF, true)
            val callback = Proxy.newProxyInstance(callbackType.classLoader, arrayOf(callbackType)) { _, method, args ->
                if (method.name == "a") {
                    pending.remove(registry)
                    unregister.invoke(registry, registryKey)
                    val uri = args?.firstOrNull() as? Uri
                    if (uri == null) {
                        clearListener.invoke(manager, key)
                    } else {
                        deliver(activity, manager, caller, key, uri, allowVideo, allowGif)
                    }
                }
                null
            }
            pending[registry] = registryKey
            runCatching {
                val launcher = register.invoke(registry, registryKey, contract, callback)
                val mimeTypes = if (allowVideo) arrayOf("image/*", "video/*") else arrayOf("image/*")
                launch.invoke(launcher, mimeTypes, null)
            }.onFailure {
                pending.remove(registry)
                unregister.invoke(registry, registryKey)
                clearListener.invoke(manager, key)
                module.logHook(Log.WARN, "Unable to launch Android document picker", it)
                Toast.makeText(activity, "打开系统文件选择器失败", Toast.LENGTH_SHORT).show()
            }
            return true
        }

        private fun deliver(
            activity: Activity,
            manager: Any,
            caller: Any,
            key: String,
            uri: Uri,
            allowVideo: Boolean,
            allowGif: Boolean
        ) {
            CoroutineScope(Dispatchers.Main).launch {
                runCatching {
                    val (file, isVideo) = withContext(Dispatchers.IO) {
                        copySelectedMedia(activity.applicationContext, uri, allowVideo, allowGif)
                    }
                    if (activity.isDestroyed || getPrimary.invoke(manager) !== caller) {
                        file.delete()
                        clearListener.invoke(manager, key)
                        return@launch
                    }
                    // QQ's album callback expects a local path and uses 1 for video.
                    setResult.invoke(manager, key, Bundle().apply {
                        putString(RESULT_PATH, file.absolutePath)
                        putInt(RESULT_MEDIA_TYPE, if (isVideo) 1 else 0)
                    })
                }.onFailure {
                    clearListener.invoke(manager, key)
                    module.logHook(Log.WARN, "Unable to return Android document picker selection to QQ", it)
                    val message = (it as? MediaSelectionException)?.message ?: "读取所选文件失败"
                    Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun copySelectedMedia(context: Context, uri: Uri, allowVideo: Boolean, allowGif: Boolean): Pair<File, Boolean> {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) throw MediaSelectionException("无法读取所选文件")
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri)?.lowercase(Locale.ROOT).orEmpty()
        val isVideo = mimeType.startsWith("video/")
        if (!(mimeType.startsWith("image/") || (allowVideo && isVideo)) || (!allowGif && mimeType == "image/gif")) {
            throw MediaSelectionException("不支持所选文件类型")
        }

        val directory = File(context.cacheDir, "qq-revived-gallery")
        val cutoff = System.currentTimeMillis() - CACHE_MAX_AGE_MS
        directory.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }?.forEach { it.delete() }
        directory.mkdirs()
        val suffix = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)?.let { ".$it" }.orEmpty()
        val file = File.createTempFile("media-", suffix, directory)
        try {
            val stream = resolver.openInputStream(uri) ?: throw IOException("Cannot open selected document")
            stream.use { input ->
                file.outputStream().buffered().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var size = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count == -1) break
                        size += count
                        if (size > MAX_FILE_BYTES) throw MediaSelectionException("超过 30 MB 无法发送")
                        output.write(buffer, 0, count)
                    }
                    if (size == 0L) throw MediaSelectionException("所选文件为空")
                }
            }
            return file to isVideo
        } catch (failure: Exception) {
            file.delete()
            throw failure
        }
    }

    private class MediaSelectionException(message: String) : IOException(message)
}
