package me.padi.qqlite.revived.hooks.home

import android.os.Handler
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.shared.model.home.QZoneFeedRow
import java.lang.reflect.Proxy
import java.util.UUID

internal suspend fun postQZoneComment(row: QZoneFeedRow, text: String): String? {
    if (text.isBlank()) return "请输入评论内容"
    val feed = row.rawFeed
    if (feed.invokeNoArg("getLocalInfo")?.invokeNoArg("isFake") == true) return "动态正在发布，请稍后再评论"
    val info = feed.invokeNoArg("getFeedCommInfo")
    val feedKey = info?.findFieldValue("feedskey") as? String
    val ugcKey = (info?.findFieldValue("ugckey") as? String).orEmpty()
    val appId = info?.findFieldValue("appid") as? Int
    val author = feed.invokeNoArg("getUser")?.findFieldValue("uin") as? Long
    val cellId = feed.invokeNoArg("getIdInfo")?.findFieldValue("cellId") as? String
    if (feedKey.isNullOrBlank() || appId == null ||
        author == null || author <= 0L || cellId.isNullOrBlank()
    ) return "这条动态暂时无法评论"

    val result = CompletableDeferred<String>()
    val queued = runCatching {
        val loader = requireNotNull(feed.javaClass.classLoader)
        val requestBase = loader.loadClass("$QZONE_PACKAGE.protocol.request.QZoneRequest")
        val requestClass = loader.loadClass("$QZONE_PACKAGE.protocol.request.QZoneAddCommentRequest")
        val taskClass = loader.loadClass("$QZONE_PACKAGE.common.task.QZoneTask")
        val listenerClass = loader.loadClass("$QZONE_PACKAGE.common.IQZoneServiceListener")
        val serviceClass = loader.loadClass("$QZONE_PACKAGE.service.QZoneWriteOperationService")
        val looperClass = loader.loadClass("$QZONE_PACKAGE.common.QZoneBusinessLooper")

        val service = serviceClass.getMethod("h").invoke(null)
        val notifyResponse = serviceClass.getMethod("onTaskResponse", taskClass)
        val listener = Proxy.newProxyInstance(loader, arrayOf(listenerClass)) { proxy, method, args ->
            when (method.name) {
                "onTaskResponse" -> {
                    val task = args?.firstOrNull()
                    val message = runCatching {
                        // Let QQ process the server response and reconcile its comment in the feed.
                        notifyResponse.invoke(service, task)
                        if (task?.invokeNoArg("succeeded") == true) ""
                        else (task?.findFieldValue("msg") as? String)?.takeIf(String::isNotBlank)
                            ?: "评论发送失败"
                    }.getOrElse {
                        Log.w(ModuleMainKt.TAG, "Unable to read QZone comment response", it)
                        "评论发送结果暂未确认"
                    }
                    result.complete(message)
                    null
                }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "QZoneCommentListener"
                else -> null
            }
        }

        val businessParams = feed.invokeNoArg("getOperationInfo")?.findFieldValue("busiParam")
        val request = requestClass.getConstructor(
            Integer.TYPE, java.lang.Long.TYPE, String::class.java, String::class.java,
            String::class.java, java.lang.Boolean.TYPE, Map::class.java
        ).newInstance(appId, author, cellId, text, null, false, businessParams)
        val task = taskClass.getConstructor(requestBase, Handler::class.java, listenerClass, Integer.TYPE)
            .newInstance(request, null, listener, 0)
        val commentKey = UUID.randomUUID().toString()
        val addParameter = taskClass.getMethod("addParameter", Any::class.java, Any::class.java)
        addParameter.invoke(task, "ugckey", ugcKey)
        addParameter.invoke(task, "feedkey", feedKey)
        addParameter.invoke(task, "uniKey", commentKey)
        addParameter.invoke(task, "clickScene", 0)

        val notifyPending = serviceClass.getMethod("f", Integer.TYPE, Array<Any>::class.java)
        val looper = looperClass.getMethod("a").invoke(null)
        looperClass.getMethod("c", taskClass).invoke(looper, task)
        runCatching {
            notifyPending.invoke(service, 3, arrayOf(ugcKey, commentKey, text, feedKey))
        }.onFailure { Log.w(ModuleMainKt.TAG, "Unable to notify QZone of the pending comment", it) }
        true
    }.onFailure { Log.w(ModuleMainKt.TAG, "Unable to queue QZone comment", it) }.getOrDefault(false)

    if (!queued) return "评论发送失败"
    val message = withTimeoutOrNull(30_000L) { result.await() }
        ?: return "评论发送结果暂未确认"
    return message.takeIf(String::isNotEmpty)
}

private const val QZONE_PACKAGE = "com.tencent.watch.qzone_impl"
