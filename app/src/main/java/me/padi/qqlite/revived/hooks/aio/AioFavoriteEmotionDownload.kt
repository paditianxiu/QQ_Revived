package me.padi.qqlite.revived.hooks.aio

import android.util.Log
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicBoolean

internal class AioFavoriteEmotionDownload(classLoader: ClassLoader) {
    private val loaderClass = classLoader.loadClass("com.tencent.qqnt.watch.gallery.WatchPicLoader")
    private val watchLoader = loaderClass.getField("a").get(null)
    private val getLoader = loaderClass.getMethod("a")
    private val optionClass = classLoader.loadClass("com.tencent.libra.request.Option")
    private val listenerClass = classLoader.loadClass("com.tencent.libra.listener.IPicLoadStateListener")
    private val groupKeyClass = classLoader.loadClass("com.tencent.libra.download.LibraGroupKey")
    private val cacheStrategyClass = classLoader.loadClass("com.tencent.libra.download.LibraGroupKey\$CacheStrategy")
    private val highestCachePriority = cacheStrategyClass.getField("HIGHEST").get(null)
    private val newOption = optionClass.getMethod("obtainDownloadOption")
    private val setUrl = optionClass.getMethod("setUrl", String::class.java)
    private val setLocalPath = optionClass.getMethod("setLocalPath", String::class.java)
    private val readOptionPath = optionClass.getMethod("getLocalPath")
    private val setGroupKey = optionClass.getMethod("setGroupKey", groupKeyClass)
    private val newGroupKey = groupKeyClass.getConstructor(String::class.java)
    private val setCacheStrategy = groupKeyClass.getMethod("setCacheStrategy", cacheStrategyClass)
    private val getLocalPath = getLoader.returnType.getMethod("getPicLocalPath", optionClass)
    private val download = getLoader.returnType.getMethod("download", optionClass, listenerClass)

    fun start(url: String, cachePath: String?, onLoaded: (String?) -> Unit) {
        val loader = getLoader.invoke(watchLoader)
        val option = newOption.invoke(null)
        setUrl.invoke(option, url)
        if (!cachePath.isNullOrBlank()) {
            val groupKey = newGroupKey.newInstance(cachePath)
            setCacheStrategy.invoke(groupKey, highestCachePriority)
            setGroupKey.invoke(option, groupKey)
            setLocalPath.invoke(option, cachePath)
        }
        val resolvedPath = getLocalPath.invoke(loader, option) as? String
        val handler = AioRuntimeStore.mainHandler
        val finished = AtomicBoolean()
        lateinit var timeout: Runnable
        fun complete(path: String?) {
            if (!finished.compareAndSet(false, true)) return
            handler.removeCallbacks(timeout)
            if (path != null) Log.d("QQRevived.Aio", "Favorite emoji file downloaded")
            handler.post { onLoaded(path) }
        }
        timeout = Runnable { complete(resolvedPath.usableEmotionPicturePath()) }
        val listener = Proxy.newProxyInstance(listenerClass.classLoader, arrayOf(listenerClass)) { proxy, method, args ->
            when (method.name) {
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "FavoriteEmotionDownloadListener"
                "onStateChange" -> {
                    val state = (args?.getOrNull(0) as? Enum<*>)?.name
                    if (state == "STATE_DOWNLOAD_SUCCESS" || state == "STATE_SUCCESS") {
                        val callbackPath = runCatching {
                            readOptionPath.invoke(args?.getOrNull(1) ?: option) as? String
                        }.getOrNull()
                        val path = callbackPath.usableEmotionPicturePath() ?: resolvedPath.usableEmotionPicturePath()
                        if (path != null || state == "STATE_SUCCESS") complete(path)
                    } else if (state in FAILED_STATES) {
                        complete(null)
                    }
                    null
                }
                else -> null
            }
        }
        handler.postDelayed(timeout, DOWNLOAD_TIMEOUT_MS)
        runCatching { download.invoke(loader, option, listener) }.onFailure { complete(null) }
    }

    private companion object {
        const val DOWNLOAD_TIMEOUT_MS = 15_000L
        val FAILED_STATES = setOf(
            "STATE_DOWNLOAD_FAILED", "STATE_DECODE_FAILED", "STATE_URL_ILLEGAL", "STATE_CANCEL"
        )
    }
}
