package me.padi.qqlite.revived.hooks.home

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.MainThread
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.shared.model.home.AvatarSpec
import me.padi.qqlite.revived.shared.model.home.ContactNotificationRow
import me.padi.qqlite.revived.shared.model.home.normalizedImageValue
import java.lang.ref.WeakReference
import java.lang.reflect.Method
import java.lang.reflect.Proxy

internal class FriendNotificationSource(
    private val fragment: Any,
    private val classLoader: ClassLoader,
    private val onRows: (List<ContactNotificationRow>) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private val fragmentRef = WeakReference<Any?>(fragment)
    private val nativeItems = mutableMapOf<String, Any>()
    private val vm get() = fragment.findFieldValue("e")
    private val requestTypes by lazy {
        runCatching {
            classLoader.loadClass(REQUEST_TYPE).enumConstants.orEmpty().map { (it as? Enum<*>)?.name }
        }.getOrDefault(emptyList())
    }
    private var subscription: Subscription? = null
    private var rows: List<ContactNotificationRow> = emptyList()
    private val settle = Runnable { onRows(rows) }

    @MainThread
    fun start() {
        if (subscription != null) return

        runCatching {
            val liveData = requireNotNull(vm?.findFieldValue("c"))
            val lifecycleClassLoader = liveData.javaClass.classLoader ?: classLoader
            val observerType = lifecycleClassLoader.loadClass("androidx.lifecycle.Observer")
            val ownerType = lifecycleClassLoader.loadClass("androidx.lifecycle.LifecycleOwner")
            val observer = Proxy.newProxyInstance(lifecycleClassLoader, arrayOf(observerType)) { proxy, method, args ->
                when (method.name) {
                    "onChanged" -> {
                        args?.firstOrNull()?.let(::publishState)
                        null
                    }

                    "equals" -> proxy === args?.firstOrNull()
                    "hashCode" -> System.identityHashCode(proxy)
                    "toString" -> "FriendNotificationObserver"
                    else -> null
                }
            }
            subscription = Subscription(
                liveData = liveData,
                observer = observer,
                removeObserver = liveData.javaClass.getMethod("removeObserver", observerType)
            )
            waitForRows()
            liveData.javaClass.getMethod("observe", ownerType, observerType)
                .invoke(liveData, fragment, observer)
        }.onFailure {
            Log.w(ModuleMainKt.TAG, "Unable to observe friend notifications", it)
            close()
            onRows(emptyList())
        }
    }

    @MainThread
    fun refresh() {
        if (subscription == null) start()
        if (subscription == null) return

        waitForRows()
        runCatching {
            val repo = requireNotNull(vm?.findFieldValue("e"))
            val kernel = requireNotNull(repo.invokeNoArg("a"))
            val kernelType = classLoader.loadClass(KERNEL_SERVICE)
            val buddy = requireNotNull(kernelType.getMethod("getBuddyService").invoke(kernel))
            val buddyType = classLoader.loadClass(BUDDY_SERVICE)
            val callbackType = classLoader.loadClass(OPERATE_CALLBACK)
            val callback = classLoader.loadClass(REQUEST_CALLBACK).getDeclaredField("a")
                .apply { isAccessible = true }.get(null)
            buddyType.getMethod("getBuddyReq", callbackType).invoke(buddy, callback)
        }.onFailure {
            Log.w(ModuleMainKt.TAG, "Unable to refresh friend notifications", it)
            handler.removeCallbacks(settle)
            onRows(rows)
        }
    }

    @MainThread
    fun open(key: String) {
        val item = nativeItems[key] ?: return
        runCatching {
            val adapter = requireNotNull(fragment.findFieldValue("f"))
            val ability = requireNotNull(adapter.findFieldValue("a"))
            val intentType = classLoader.loadClass(CONTACT_INTENT)
            val clickIntent = classLoader.loadClass(CONTACT_CLICK_INTENT)
                .getConstructor(classLoader.loadClass(CONTACT_ITEM)).newInstance(item)
            classLoader.loadClass(CONTACT_ABILITY).getMethod("a", intentType)
                .invoke(ability, clickIntent)
        }.onFailure {
            Log.w(ModuleMainKt.TAG, "Unable to open the friend notification", it)
        }
    }

    @MainThread
    fun close() {
        handler.removeCallbacks(settle)
        val active = subscription
        subscription = null
        if (active != null) {
            runCatching { active.removeObserver.invoke(active.liveData, active.observer) }
                .onFailure { Log.w(ModuleMainKt.TAG, "Unable to remove friend notification observer", it) }
        }
        nativeItems.clear()
        rows = emptyList()
    }

    private fun waitForRows() {
        handler.removeCallbacks(settle)
        handler.postDelayed(settle, FETCH_TIMEOUT_MS)
    }

    private fun publishState(state: Any) {
        if (subscription == null) return
        val items = state.findFieldValue("a") as? List<*> ?: return
        handler.removeCallbacks(settle)
        nativeItems.clear()
        rows = items.mapNotNull { item ->
            item ?: return@mapNotNull null
            val uid = item.findFieldValue("e") as? String ?: ""
            val nickname = item.findFieldValue("b") as? String ?: ""
            val verification = item.findFieldValue("c") as? String ?: ""
            val time = item.findFieldValue("g") as? Long ?: 0
            val type = item.findFieldValue("f") as? Int ?: -1
            val status = requestTypes.getOrNull(type).requestStatus().orEmpty()
            val baseKey = "$uid:$time:$type"
            var key = baseKey
            var duplicate = 1
            while (nativeItems.containsKey(key)) {
                key = "$baseKey:${duplicate++}"
            }
            nativeItems[key] = item

            val avatarUrl = (item.findFieldValue("d") as? String)?.normalizedImageValue()
            ContactNotificationRow(
                key = key,
                title = nickname.ifBlank { uid.ifBlank { "好友通知" } },
                subtitle = status.ifBlank { verification },
                detail = verification.takeIf { status.isNotBlank() && it != status }.orEmpty(),
                avatar = AvatarSpec(
                    chatType = 1,
                    uid = uid,
                    uin = -1L,
                    fragmentRef = fragmentRef,
                    imageUrl = avatarUrl?.takeIf { uid.isBlank() }
                ),
                clickable = uid.isNotBlank()
            )
        }
        onRows(rows)
    }

    private fun String?.requestStatus(): String? = when (this) {
        "KMEINITIATOR" -> "请求添加对方为好友"
        "KMEAGREEANYONE" -> "已添加你为好友"
        "KPEERINITIATOR" -> "对方请求加为好友"
        "KMESETQUESTION", "KMEAGREED", "KMEAGREEDANDADDED" -> "你已同意好友申请"
        "KPEERAGREED", "KPEERAGREEDANDADDED" -> "对方已同意好友申请"
        "KPEERREFUSED" -> "对方拒绝好友申请"
        "KMEREFUSED" -> "你已拒绝好友申请"
        "KMEIGNORED" -> "已忽略"
        "KMEAGREEANDADDFAILED" -> "添加失败"
        "KMEINITIATORWAITPEERCONFIRM" -> "等待对方验证"
        else -> null
    }

    private data class Subscription(
        val liveData: Any,
        val observer: Any,
        val removeObserver: Method
    )

    private companion object {
        const val FETCH_TIMEOUT_MS = 4_000L
        const val REQUEST_TYPE = "com.tencent.qqnt.kernel.nativeinterface.ReqType"
        const val KERNEL_SERVICE = "com.tencent.qqnt.kernel.api.IKernelService"
        const val BUDDY_SERVICE = "com.tencent.qqnt.kernel.api.IBuddyService"
        const val OPERATE_CALLBACK = "com.tencent.qqnt.kernel.nativeinterface.IOperateCallback"
        const val REQUEST_CALLBACK = "d.c.k.j.p.a.b"
        const val CONTACT_ITEM = "com.tencent.qqnt.watch.notify.data.ContactNotifyItem"
        const val CONTACT_INTENT = "com.tencent.qqnt.watch.notify.mvi.ContactNotifyIntent"
        const val CONTACT_CLICK_INTENT = "$CONTACT_INTENT\$OnContactNotifyItemClick"
        const val CONTACT_ABILITY = "com.tencent.qqnt.watch.notify.mvi.MVIAbility"
    }
}
