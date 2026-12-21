package me.padi.qqlite.revived.hooks.home

import android.content.Context
import android.util.Log
import android.view.View
import android.widget.TextView
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.shared.model.home.AvatarSpec
import me.padi.qqlite.revived.shared.model.home.QZoneNotification
import me.padi.qqlite.revived.shared.viewmodel.home.QZoneNotificationsViewModel
import java.lang.ref.WeakReference
import java.lang.reflect.Proxy

internal class QZoneNotificationsSource(
    private val fragment: Any,
    private val loader: ClassLoader,
    context: Context
) {
    val viewModel = QZoneNotificationsViewModel()
    private val vm get() = fragment.findFieldValue("f")
    private val parserView = TextView(context)
    private val nativeRows = mutableMapOf<String, Any>()
    private val requestTimeout = Runnable { viewModel.failed() }
    private val handler = HomeRuntimeStore.mainHandler
    private var removeObserver: (() -> Unit)? = null

    fun start() {
        if (removeObserver != null) return
        viewModel.loading()
        handler.postDelayed(requestTimeout, 15_000L)
        runCatching {
            val liveData = requireNotNull(vm?.findFieldValue("c"))
            val observerType = loader.loadClass("androidx.lifecycle.Observer")
            val ownerType = loader.loadClass("androidx.lifecycle.LifecycleOwner")
            val observer = Proxy.newProxyInstance(loader, arrayOf(observerType)) { proxy, method, args ->
                when (method.name) {
                    "onChanged" -> {
                        args?.firstOrNull()?.let(::publish)
                        null
                    }
                    "equals" -> proxy === args?.firstOrNull()
                    "hashCode" -> System.identityHashCode(proxy)
                    "toString" -> "QZoneNotificationsObserver"
                    else -> null
                }
            }
            val remove = liveData.javaClass.getMethod("removeObserver", observerType)
            removeObserver = { remove.invoke(liveData, observer) }
            liveData.javaClass.getMethod("observe", ownerType, observerType).invoke(liveData, fragment, observer)
        }.onFailure {
            Log.w(ModuleMainKt.TAG, "Unable to observe QZone notifications", it)
            close()
            viewModel.failed()
        }
    }

    fun close() {
        handler.removeCallbacks(requestTimeout)
        runCatching { removeObserver?.invoke() }
        removeObserver = null
        nativeRows.clear()
    }

    fun loadMore() {
        val state = viewModel.state.value
        if (state.loading || (!state.hasMore && state.error == null)) return
        if (removeObserver == null) start() else viewModel.loading()
        if (removeObserver == null) return
        handler.removeCallbacks(requestTimeout)
        handler.postDelayed(requestTimeout, 15_000L)
        runCatching {
            val intent = loader.loadClass("$NOTIFY_INTENT\$LoadMore").getField("a").get(null)
            dispatch(intent)
        }.onFailure {
            Log.w(ModuleMainKt.TAG, "Unable to load more QZone notifications", it)
            handler.removeCallbacks(requestTimeout)
            viewModel.failed()
        }
    }

    fun openAvatar(row: QZoneNotification) = dispatchForRow(row, "OnAvatarClick")

    fun reply(row: QZoneNotification) = dispatchForRow(row, "ReplyComment")

    private fun dispatchForRow(row: QZoneNotification, intentName: String) {
        val item = nativeRows[row.key] ?: return
        runCatching {
            val itemType = loader.loadClass("com.tencent.watch.qzone_impl.feed.model.BusinessFeedData")
            val intent = loader.loadClass("$NOTIFY_INTENT\$$intentName").getConstructor(itemType).newInstance(item)
            dispatch(intent)
        }.onFailure { Log.w(ModuleMainKt.TAG, "Unable to handle QZone notification action", it) }
    }

    private fun dispatch(intent: Any) {
        val viewModel = requireNotNull(vm)
        val intentType = loader.loadClass("com.tencent.qqnt.base.mvi.IUserIntent")
        viewModel.javaClass.getMethod("g", intentType).invoke(viewModel, intent)
    }

    private fun publish(state: Any) {
        handler.removeCallbacks(requestTimeout)
        val items = state.findFieldValue("a") as? List<*>
        if (items == null) {
            viewModel.failed()
            return
        }
        nativeRows.clear()
        val rows = items.mapIndexedNotNull { index, item ->
            item?.let { feed ->
                runCatching { parseRow(feed, index) }
                    .onFailure { Log.w(ModuleMainKt.TAG, "Unable to read QZone notification row", it) }
                    .getOrNull()?.also { row -> nativeRows[row.key] = feed }
            }
        }
        viewModel.loaded(rows, hasMore = state.findFieldValue("b") == true)
    }

    private fun parseRow(feed: Any, index: Int): QZoneNotification {
        val user = feed.invokeNoArg("getUser")
        val uin = (user?.findFieldValue("uin") as? Number)?.toLong() ?: 0L
        val uid = user?.findFieldValue("uid").asText()
        val name = user?.findFieldValue("nickName").asText()
        val info = feed.invokeNoArg("getFeedCommInfoV2")
        val isLike = info?.findFieldValue("appid") == 311 && info.findFieldValue("subid") == 217
        val title = feed.invokeNoArg("getTitleInfoV2")
        val summary = feed.invokeNoArg("getCellSummaryV2")
        val rawComment = if (isLike) null else feed.invokeNoArg("getCellCommentInfo")?.findFieldValue("d")
        val commentId = rawComment?.findFieldValue("commentid").asText()
        val action = if (isLike) "赞了我" else {
            title?.parseText("getParsedTitle").orEmpty()
                .ifBlank { title?.findFieldValue("displayTitle").asText() }
                .ifBlank { summary?.findFieldValue("summary").asText() }
                .ifBlank { rawComment?.findFieldValue("comment").asText() }
        }
        val original = feed.invokeNoArg("getLeftThumb")
        val originalText = original?.parseText("getParsedSummary").orEmpty()
            .ifBlank { original?.parseText("getParseTitle").orEmpty() }
            .ifBlank { original?.invokeNoArg("getSummary").asText() }
            .ifBlank { original?.invokeNoArg("getTitle").asText() }
        val pictures = listOfNotNull(original?.invokeNoArg("getPictureItem")?.toQZonePicture())
            .ifEmpty { feed.invokeNoArg("getPictureInfo")?.extractQZonePictures()?.take(2).orEmpty() }
        return QZoneNotification(
            key = "${info?.findFieldValue("feedskey")}:$uin:${info?.findFieldValue("time")}:$index",
            sender = name.ifBlank { uin.takeIf { it > 0L }?.toString() ?: "QQ 用户" },
            time = info?.invokeNoArg("getDisplayTimeString").asText(),
            avatar = AvatarSpec(1, uid, uin, WeakReference(fragment)),
            action = action,
            isLike = isLike,
            originalText = originalText,
            pictures = pictures,
            canReply = commentId.isNotBlank()
        )
    }

    private fun Any.parseText(method: String): String = runCatching {
        javaClass.getMethod(method, View::class.java).invoke(this, parserView).asText()
    }.getOrDefault("")

    private fun Any?.asText(): String = (this as? CharSequence)?.toString()?.replace("\uFFFC", "")?.trim().orEmpty()

    private companion object {
        const val NOTIFY_INTENT = "com.tencent.watch.qzone_impl.alert.ui.mvi.QZoneNotifyIntent"
    }
}
