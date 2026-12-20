package me.padi.qqlite.revived.hooks.home

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.MainThread
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.shared.model.home.AvatarSpec
import me.padi.qqlite.revived.shared.model.home.ContactNotificationRow
import java.lang.ref.WeakReference
import java.lang.reflect.Proxy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal class GroupNotificationSource(
    fragment: Any,
    private val classLoader: ClassLoader,
    private val onRows: (List<ContactNotificationRow>, Boolean) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private val fragmentRef = WeakReference<Any?>(fragment)
    private val host by lazy { HostApi(classLoader) }
    private val nativeItems = mutableMapOf<String, Any>()
    private val dateFormat = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
    private var subscription: Subscription? = null

    @MainThread
    fun start() {
        if (subscription != null) return

        val token = Any()
        val callback = Proxy.newProxyInstance(classLoader, arrayOf(host.callbackType)) { proxy, method, args ->
            when (method.name) {
                "invoke" -> {
                    val items = (args?.getOrNull(0) as? List<*>).orEmpty().toList()
                    val hasMore = args?.getOrNull(1) == true
                    handler.post {
                        if (subscription?.token === token) publishRows(items, hasMore)
                    }
                    host.unit
                }

                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "GroupNotificationCallback"
                else -> null
            }
        }
        val repo = host.createRepo.newInstance(callback)
        val service = checkNotNull(host.getService.invoke(repo)) { "Group service is unavailable" }
        subscription = Subscription(token, repo, service)
        try {
            host.addListener.invoke(service, repo)
            host.loadMore.invoke(repo)
        } catch (error: Exception) {
            close()
            throw error
        }
    }

    @MainThread
    fun loadMore() {
        val active = checkNotNull(subscription)
        host.loadMore.invoke(active.repo)
    }

    @MainThread
    fun act(key: String, activity: Activity?, agree: Boolean) {
        val active = subscription ?: return
        val item = nativeItems[key]?.takeIf { it.isActionable() } ?: return
        host.act.invoke(active.repo, activity, item, if (agree) host.agree else host.refuse)
    }

    @MainThread
    fun close() {
        val active = subscription ?: return
        subscription = null
        nativeItems.clear()
        runCatching { host.removeListener.invoke(active.service, active.repo) }
            .onFailure { Log.w(ModuleMainKt.TAG, "Unable to remove group notification listener", it) }
    }

    private fun publishRows(items: List<*>, hasMore: Boolean) {
        nativeItems.clear()
        val rows = items.mapNotNull { item ->
            item ?: return@mapNotNull null
            val sequence = item.findFieldValue("seq") as? Long ?: return@mapNotNull null
            val key = sequence.toString()
            if (nativeItems.putIfAbsent(key, item) != null) return@mapNotNull null

            val group = item.findFieldValue("group")
            val groupName = (group?.findFieldValue("groupName") as? String).orEmpty()
            val groupCode = group?.findFieldValue("groupCode") as? Long ?: 0L
            val presentation = runCatching { host.presentation.invoke(host.summaryUtils, item) }.getOrNull()
            val user = presentation?.takeIf { it.invokeNoArg("getFirst") == false }?.invokeNoArg("getSecond")
            val nickname = (user?.findFieldValue("nickName") as? String).orEmpty()
            val uid = (user?.findFieldValue("uid") as? String).orEmpty()
            val summary = runCatching { host.summary.invoke(host.summaryUtils, item) as? String }.getOrNull()
            val actionable = item.isActionable()
            val status = when ((item.findFieldValue("status") as? Enum<*>)?.name) {
                "KUNHANDLE" -> "待处理".takeIf { actionable }
                "KAGREED" -> "已同意"
                "KREFUSED" -> "已拒绝"
                "KIGNORED" -> "已忽略"
                else -> null
            }
            val postscript = (item.findFieldValue("postscript") as? String)?.takeIf {
                it.isNotBlank() && it != summary
            }
            val time = sequence.takeIf { it > 0 }?.let { dateFormat.format(Date(it / 1_000L)) }
            val avatar = when {
                uid.isNotBlank() -> AvatarSpec(1, uid, 0L, fragmentRef)
                groupCode > 0 -> AvatarSpec(2, groupCode.toString(), groupCode, fragmentRef)
                else -> null
            }
            ContactNotificationRow(
                key = key,
                title = nickname.ifBlank { groupName.ifBlank { "群通知" } },
                subtitle = summary.orEmpty(),
                detail = listOfNotNull(postscript, status, time).joinToString(" · "),
                avatar = avatar,
                actionLabel = "处理".takeIf { actionable },
                clickable = actionable
            )
        }
        onRows(rows, hasMore)
    }

    private fun Any.isActionable(): Boolean {
        val status = (findFieldValue("status") as? Enum<*>)?.name
        val type = (findFieldValue("type") as? Enum<*>)?.name
        return status == "KUNHANDLE" && type in actionableTypes
    }

    private class HostApi(classLoader: ClassLoader) {
        val callbackType = classLoader.loadClass("kotlin.jvm.functions.Function2")
        val unit = requireNotNull(classLoader.loadClass("kotlin.Unit").getField("INSTANCE").get(null))
        private val repoType = classLoader.loadClass("$NOTIFICATION_PACKAGE.GroupNotificationRepo")
        private val msgType = classLoader.loadClass("$NATIVE_PACKAGE.GroupNotifyMsg")
        private val operateType = classLoader.loadClass("$NATIVE_PACKAGE.GroupNotifyOperateType")
        private val serviceType = classLoader.loadClass("com.tencent.qqnt.kernel.api.IGroupService")
        private val listenerType = classLoader.loadClass("$NATIVE_PACKAGE.IKernelGroupListener")
        private val summaryType = classLoader.loadClass("$NOTIFICATION_PACKAGE.NotificationSummaryUtils")

        val createRepo = repoType.getConstructor(callbackType)
        val getService = repoType.getMethod("c")
        val addListener = serviceType.getMethod("m", listenerType)
        val removeListener = serviceType.getMethod("x", listenerType)
        val loadMore = repoType.getMethod("b")
        val act = repoType.getMethod("a", Activity::class.java, msgType, operateType)
        val agree = requireNotNull(operateType.getField("KAGREE").get(null))
        val refuse = requireNotNull(operateType.getField("KREFUSE").get(null))
        val summaryUtils = requireNotNull(findOptionalField(summaryType, "a")?.get(null))
        val summary = summaryType.getMethod("a", msgType)
        val presentation = summaryType.getMethod("d", msgType)
    }

    private data class Subscription(val token: Any, val repo: Any, val service: Any)

    private companion object {
        const val NOTIFICATION_PACKAGE = "com.tencent.qqnt.watch.troop.ui.notification"
        const val NATIVE_PACKAGE = "com.tencent.qqnt.kernel.nativeinterface"
        val actionableTypes = setOf(
            "INVITEDBYMEMBER",
            "INVITEDNEEDADMINISTRATORPASS",
            "REQUESTJOINNEEDADMINISTRATORPASS"
        )
    }
}
