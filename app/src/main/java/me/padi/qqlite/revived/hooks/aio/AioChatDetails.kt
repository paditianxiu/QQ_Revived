package me.padi.qqlite.revived.hooks.aio

import android.os.Bundle
import android.text.Html
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.shared.model.aio.AioChatInfo
import me.padi.qqlite.revived.shared.model.aio.AioChatSetting
import me.padi.qqlite.revived.shared.model.aio.AioGroupAnnouncement
import me.padi.qqlite.revived.shared.model.aio.AioGroupMember
import me.padi.qqlite.revived.shared.model.aio.AioPeer
import me.padi.qqlite.revived.shared.model.aio.AioPersonProfile
import me.padi.qqlite.revived.shared.model.aio.AioProfileTarget
import me.padi.qqlite.revived.shared.model.aio.AioFriendRequestResult
import me.padi.qqlite.revived.shared.model.home.AvatarSpec
import java.lang.ref.WeakReference
import java.lang.reflect.Proxy
import java.time.MonthDay
import java.util.UUID

internal class AioChatDetails(private val host: AioHookState) {
    private val loader = host.classLoader
    private val contactsType by lazy { loader.loadClass("com.tencent.qqnt.watch.contact.api.IContactRuntimeService") }
    private val troopType by lazy { loader.loadClass("com.tencent.qqnt.watch.troop.api.ITroopRuntimeService") }
    private val groupType by lazy { loader.loadClass("com.tencent.qqnt.kernel.api.IGroupService") }
    private val operateType by lazy { nativeType("IOperateCallback") }
    private val buddyType by lazy { loader.loadClass("com.tencent.qqnt.kernel.api.IBuddyService") }

    suspend fun loadInfo(peer: AioPeer): AioChatInfo = withContext(Dispatchers.IO) {
        if (peer.chatType == 2) loadGroupInfo(peer.chatUin) else loadContactInfo(peer)
    }

    private suspend fun loadContactInfo(peer: AioPeer): AioChatInfo = coroutineScope {
        val contacts = runtimeService(contactsType)
        val uid = contactUid(peer, contacts)
        val profile = async { loadContactProfile(uid) }
        val pinned = async { readContactPinned(contacts, uid, peer.chatType) }
        val muted = contactsType.getMethod("isDisturb", String::class.java).invoke(contacts, uid) as? Boolean
        val person = profile.await()
        AioChatInfo(name = person?.nickname, number = person?.number, description = person?.signature,
            pinned = pinned.await(), muted = muted)
    }

    suspend fun loadAvatarProfile(target: AioProfileTarget): AioPersonProfile = withContext(Dispatchers.IO) {
        val avatar = target.avatar
        val number = avatar.uin.takeIf { it > 0L } ?: avatar.uid.toLongOrNull()?.takeIf { it > 0L }
        val uid = avatar.uid.takeIf { it.isNotBlank() && it.toLongOrNull() == null }
            ?: (if (target.isSelf) host.findHostRuntime(waitRuntime = false).text("getCurrentUid") else null)
            ?: number?.let {
                contactsType.getMethod("getUidByUin", java.lang.Long.TYPE)
                    .invoke(runtimeService(contactsType), it) as? String
            }
        check(!uid.isNullOrBlank()) { "QQ profile UID is unavailable" }
        val member = async {
            target.groupCode?.let { groupCode ->
                optionalGroupRequest("member profile") {
                    withTimeoutOrNull(5_000L) { fetchGroupMemberInfo(groupService(), groupCode, listOf(uid))?.get(uid) }
                }
            }
        }
        val profile = loadContactProfile(uid)
        val groupMember = member.await()
        check(profile != null || groupMember != null) { "QQ did not return a profile" }
        val person = profile ?: AioPersonProfile(nickname = groupMember.text("getNick"))
        val isFriend = if (target.groupCode != null && !target.isSelf) {
            buddyType.getMethod("isBuddy", String::class.java).invoke(buddyService(), uid) as? Boolean
        } else null
        person.copy(
            number = person.number ?: groupMember.number("getUin")?.takeIf { it > 0L }
                ?: number ?: host.resolvePeerUin(uid),
            groupCard = groupMember.text("getCardName"),
            groupRole = (groupMember?.invokeNoArg("getRole") as? Enum<*>)?.name,
            groupTitle = groupMember.text("getMemberSpecialTitle"),
            friendUid = uid.takeIf { isFriend != null },
            isFriend = isFriend
        )
    }

    suspend fun requestFriend(profile: AioPersonProfile, message: String): AioFriendRequestResult =
        withContext(Dispatchers.IO) {
            val uid = checkNotNull(profile.friendUid)
            val number = checkNotNull(profile.number?.takeIf { it > 0 })
            val buddy = buddyService()
            if (buddyType.getMethod("isBuddy", String::class.java).invoke(buddy, uid) == true) {
                return@withContext AioFriendRequestResult.Added
            }
            val setting = try {
                fetchBuddySetting(uid, number)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(ModuleMainKt.TAG, "Unable to check QQ friend verification", error)
                return@withContext AioFriendRequestResult.Failed(
                    "无法获取对方的好友验证设置" + error.qqErrorCode()
                )
            }
            val mode = setting.invokeNoArg("getAddFriendSetting") as? Int
            if (mode != 0 && mode != 1) {
                return@withContext AioFriendRequestResult.Failed("对方的好友验证方式暂不支持")
            }
            val targetNumber = setting.number("getBuddyUin")?.takeIf { it > 0 } ?: number
            val phone = setting.text("getPhoneNumber").orEmpty()
            try {
                awaitResult(operateType) { callback ->
                    if (mode == 0 || message.isBlank()) {
                        contactsType.getMethod(
                            "reqToAddFriends", java.lang.Long.TYPE, String::class.java,
                            Integer.TYPE, Integer.TYPE, Integer.TYPE, operateType
                        ).invoke(runtimeService(contactsType), targetNumber, phone, mode, 3004, 0, callback)
                    } else {
                        val requestType = nativeType("ReqToFriend")
                        val request = requestType.getConstructor().newInstance()
                        requestType.getField("buddyUin").setLong(request, targetNumber)
                        requestType.getField("phoneNumber").set(request, phone)
                        requestType.getField("addFriendSetting").setInt(request, mode)
                        requestType.getField("answer").set(request, "")
                        requestType.getField("remark").set(request, "")
                        requestType.getField("defaultCatgory").set(request, 0)
                        requestType.getField("verifyInfo").set(request, message)
                        requestType.getField("securityVerify").set(request, nativeType("Verify").getConstructor().newInstance())
                        requestType.getField("sourceID").setInt(request, 3004)
                        buddyType.getMethod("d", requestType, operateType).invoke(buddy, request, callback)
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(ModuleMainKt.TAG, "Unable to send QQ friend request", error)
                return@withContext AioFriendRequestResult.Failed(
                    if (error is QqOperationException) "QQ 拒绝了好友申请${error.qqErrorCode()}"
                    else "未收到好友申请结果，请在 QQ 中确认后重试"
                )
            }
            if (mode == 0) AioFriendRequestResult.Added else AioFriendRequestResult.Sent
        }

    private suspend fun fetchBuddySetting(uid: String, number: Long): Any {
        val kernel = loader.loadClass("com.tencent.qqnt.kernel.api.IKernelService")
        val sessionType = nativeType("IQQNTWrapperSession")
        val session = checkNotNull(kernel.getMethod("getWrapperSession").invoke(runtimeService(kernel)))
        val nativeType = nativeType("IKernelBuddyService")
        val native = checkNotNull(sessionType.getMethod("getBuddyService").invoke(session))
        val listenerType = nativeType("IKernelBuddyListener")
        val type = nativeType("ReqBuddySettingType")
        val result = CompletableDeferred<Any>()
        val listener = callback(listenerType) { name, args ->
            if (name == "onCheckBuddySettingResult") {
                args?.firstOrNull()?.takeIf {
                    it.number("getBuddyUin") == number || it.text("getBuddyUid") == uid ||
                        it.text("getPhoneNumber") == number.toString()
                }?.let(result::complete)
            }
        }
        val operation = callback(operateType) { name, args ->
            val code = args?.firstOrNull() as? Int
            if (name == "onResult" && code != null && code != 0) {
                result.completeExceptionally(QqOperationException(code))
            }
        }
        val remove = nativeType.getMethod("removeKernelBuddyListener", java.lang.Long.TYPE)
        val listenerId = nativeType.getMethod("addKernelBuddyListener", listenerType).invoke(native, listener) as Long
        try {
            nativeType.getMethod(
                "getTargetBuddySettingByType", java.lang.Long.TYPE, String::class.java, type, operateType
            ).invoke(native, number, number.toString(), type.getField("KBYUIN").get(null), operation)
            return checkNotNull(withTimeoutOrNull(10_000L) { result.await() }) { "QQ buddy setting request timed out" }
        } finally {
            runCatching { remove.invoke(native, listenerId) }
                .onFailure { Log.w(ModuleMainKt.TAG, "Unable to remove QQ buddy listener", it) }
        }
    }

    private class QqOperationException(val code: Int) : IllegalStateException("QQ returned code $code")

    private fun Exception.qqErrorCode(): String =
        if (this is QqOperationException) "（错误码 $code）" else ""

    private fun buddyService(): Any {
        val kernel = loader.loadClass("com.tencent.qqnt.kernel.api.IKernelService")
        return checkNotNull(kernel.getMethod("getBuddyService").invoke(runtimeService(kernel)))
    }

    fun openPrivateChat(fragment: Any, profile: AioPersonProfile, fallback: String) {
        val uid = checkNotNull(profile.friendUid)
        val ext = loader.loadClass("WatchPicElementExtKt")
        val arguments = ext.getMethod(
            "c0", String::class.java, Integer.TYPE, String::class.java, Integer.TYPE, String::class.java, Integer.TYPE
        ).invoke(null, uid, 1, profile.nickname ?: fallback, 0, profile.number?.toString(), 8) as Bundle
        val navHost = loader.loadClass("androidx.navigation.fragment.NavHostFragment")
        val controller = checkNotNull(navHost.getMethod("U", host.fragmentClass).invoke(null, fragment))
        val navOptions = loader.loadClass("androidx.navigation.NavOptions")
        controller.javaClass.getMethod("f", Integer.TYPE, Bundle::class.java, navOptions)
            .invoke(controller, 0x7e0900b4, arguments, null)
    }

    private suspend fun loadContactProfile(uid: String): AioPersonProfile? {
        val kernelType = loader.loadClass("com.tencent.qqnt.kernel.api.IKernelService")
        val profileType = loader.loadClass("com.tencent.qqnt.kernel.api.IProfileService")
        val service = checkNotNull(kernelType.getMethod("getProfileService").invoke(runtimeService(kernelType)))
        val cached = profileType.getMethod("getCoreAndBaseInfo", String::class.java, ArrayList::class.java)
            .invoke(service, "ProfileRuntime", arrayListOf(uid)) as? Map<*, *>
        val source = nativeType("Source")
        val business = nativeType("ProfileBizType")
        val detailCallback = nativeType("IDetailInfoCallback")
        val result = CompletableDeferred<Any?>()
        val listener = callback(detailCallback) { name, args ->
            if (name == "onResult") result.complete((args?.getOrNull(3) as? Map<*, *>)?.get(uid))
        }
        profileType.getMethod(
            "fetchUserDetailInfo", String::class.java, ArrayList::class.java, source, ArrayList::class.java, detailCallback
        ).invoke(
            service, "fetchProfileFromService", arrayListOf(uid), source.getField("KSERVER").get(null),
            arrayListOf(business.getField("KALL").get(null)), listener
        )
        val detail = withTimeoutOrNull(5_000L) { result.await() }
        val simple = detail?.invokeNoArg("getSimpleInfo")
        val cachedSimple = cached?.get(uid)
        if (simple == null && cachedSimple == null && detail == null) return null
        val base = simple?.invokeNoArg("getBaseInfo") ?: cachedSimple?.invokeNoArg("getBaseInfo")
        val core = simple?.invokeNoArg("getCoreInfo") ?: cachedSimple?.invokeNoArg("getCoreInfo")
        val extended = detail?.invokeNoArg("getCommonExt")
        val month = base.number("getBirthdayMonth")?.toInt()
        val day = base.number("getBirthdayDay")?.toInt()
        val birthday = if (month != null && day != null) {
            runCatching { MonthDay.of(month, day) }.getOrNull()?.let { "${it.monthValue}月${it.dayOfMonth}日" }
        } else null
        return AioPersonProfile(
            nickname = core.text("getNick"),
            number = sequenceOf(detail, simple, cachedSimple).mapNotNull { it.number("getUin") }
                .firstOrNull { it > 0 },
            signature = base.text("getLongNick"),
            qid = base.text("getQid"),
            birthday = birthday,
            location = listOfNotNull(extended.text("getCountry"), extended.text("getProvince"), extended.text("getCity"))
                .filterNot { it == "0" }.distinct().joinToString(" ").takeIf(String::isNotBlank)
        )
    }

    private suspend fun readContactPinned(contacts: Any, uid: String, chatType: Int): Boolean? {
        val result = CompletableDeferred<Boolean?>()
        val function = loader.loadClass("kotlin.jvm.functions.Function1")
        val unit = loader.loadClass("kotlin.Unit").getField("INSTANCE").get(null)
        val listener = Proxy.newProxyInstance(loader, arrayOf(function)) { proxy, method, args ->
            when (method.name) {
                "invoke" -> {
                    result.complete(args?.firstOrNull() as? Boolean)
                    unit
                }
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "ChatTopCallback"
                else -> null
            }
        }
        contactsType.getMethod("isTop", String::class.java, Integer.TYPE, function)
            .invoke(contacts, uid, chatType, listener)
        return withTimeoutOrNull(5_000L) { result.await() }
    }

    private suspend fun loadGroupInfo(groupCode: Long): AioChatInfo = coroutineScope {
        check(groupCode > 0)
        val source = nativeType("GroupInfoSource")
        val fullIntroduction = async { optionalGroupRequest("group introduction") { fetchGroupIntroduction(groupCode) } }
        val info = awaitGroupEvent("onGroupDetailInfoChange", { args ->
            args?.firstOrNull()?.takeIf { it.invokeNoArg("getGroupCode") == groupCode }
        }) { service, callback ->
            groupType.getMethod("getGroupDetailInfo", java.lang.Long.TYPE, source, operateType)
                .invoke(service, groupCode, source.getField("KDATACARD").get(null), callback)
        }
        val mask = (info.invokeNoArg("getCmdUinMsgMask") as? Enum<*>)?.name
        val notice = info.text("getGroupMemo")?.decodeBulletinText()?.takeIf(String::isNotBlank)
        val introduction = (fullIntroduction.await() ?: info.groupIntroduction())?.takeUnless { it == notice }
        AioChatInfo(
            name = info.text("getGroupName"),
            number = groupCode,
            description = introduction,
            groupNotice = notice,
            memberCount = (info.invokeNoArg("getMemberNum") as? Int)?.takeIf { it > 0 },
            pinned = info.invokeNoArg("getIsTop") as? Boolean,
            muted = mask?.let { it != "NOTIFY" }
        )
    }

    private suspend fun fetchGroupIntroduction(groupCode: Long): String? = withTimeoutOrNull(5_000L) {
        val group = nativeGroupService(groupService())
        val requestType = nativeType("GroupDetailInfoReq")
        val callbackType = nativeType("IGroupDetailInfoCallback")
        val request = requestType.getConstructor().newInstance()
        requestType.getField("groupCode").setLong(request, groupCode)
        val filter = checkNotNull(requestType.getMethod("getFilter").invoke(request))
        filter.javaClass.getField("fingerMemo").setInt(filter, 1)
        filter.javaClass.getField("richFingerMemo").setInt(filter, 1)
        val result = awaitResult(callbackType) { callback ->
            nativeType("IKernelGroupService").getMethod(
                "getGroupDetailInfoByFilter", requestType, Integer.TYPE, Integer.TYPE, java.lang.Boolean.TYPE, callbackType
            ).invoke(group, request, 0, 0, true, callback)
        }.getOrNull(2)
        result?.groupIntroduction()
    }

    private fun Any.groupIntroduction(): String? =
        sequenceOf(text("getRichFingerMemo"), text("getFingerMemo"))
            .filterNotNull()
            .map { it.decodeBulletinText() }
            .firstOrNull(String::isNotBlank)

    suspend fun loadGroupMembers(groupCode: Long, fragment: Any?): List<AioGroupMember> = withContext(Dispatchers.IO) {
        check(groupCode > 0)
        val service = groupService()
        val type = nativeType("IGroupMemberListCallback")
        val ids = awaitResult(type) { callback ->
            groupType.getMethod("getAllMemberList", java.lang.Long.TYPE, java.lang.Boolean.TYPE, type)
                .invoke(service, groupCode, true, callback)
        }.getOrNull(2)?.invokeNoArg("getIds") as? List<*>
        val uids = checkNotNull(ids).mapNotNull { it.text("getUid") }.distinct()
        val fragmentRef = WeakReference(fragment)
        val known = mutableMapOf<String, Any>()
        for (batch in uids.chunked(200)) {
            val infos = fetchGroupMemberInfo(service, groupCode, batch)
            batch.forEach { uid -> infos?.get(uid)?.let { known[uid] = it } }
        }
        uids.map { uid ->
            val member = known[uid]
            val number = (member?.invokeNoArg("getUin") as? Long) ?: 0L
            val name = member.text("getCardName") ?: member.text("getRemark") ?: member.text("getNick")
            AioGroupMember(
                avatar = AvatarSpec(1, uid, number, fragmentRef),
                name = name ?: number.takeIf { it > 0 }?.toString() ?: "群成员",
                role = (member?.invokeNoArg("getRole") as? Enum<*>)?.name
            )
        }.sortedBy { when (it.role) { "OWNER" -> 0; "ADMIN" -> 1; else -> 2 } }
    }

    private suspend fun fetchGroupMemberInfo(service: Any, groupCode: Long, uids: List<String>): Map<*, *>? {
        val type = nativeType("IGroupMemberListCallback")
        return awaitResult(type) { callback ->
            groupType.getMethod("n", java.lang.Long.TYPE, ArrayList::class.java, java.lang.Boolean.TYPE, String::class.java, type)
                .invoke(service, groupCode, ArrayList(uids), false, "", callback)
        }.getOrNull(2)?.invokeNoArg("getInfos") as? Map<*, *>
    }

    suspend fun updateChatSetting(peer: AioPeer, setting: AioChatSetting, enabled: Boolean) = withContext(Dispatchers.IO) {
        val group = peer.chatType == 2
        val type = if (group) troopType else contactsType
        val service = runtimeService(type)
        val target = if (group) peer.chatUin.also { check(it > 0) } else contactUid(peer, service)
        val targetType = if (group) java.lang.Long.TYPE else String::class.java
        val name = if (setting == AioChatSetting.Pinned) "setTop" else "setDisturb"
        awaitResult(operateType) { callback ->
            type.getMethod(name, targetType, java.lang.Boolean.TYPE, operateType)
                .invoke(service, target, enabled, callback)
        }
        Unit
    }

    suspend fun loadAnnouncements(groupCode: Long): List<AioGroupAnnouncement> = withContext(Dispatchers.IO) {
        check(groupCode > 0)
        val full = optionalGroupRequest("group bulletin list") { loadBulletinList(groupCode) }
        if (full != null) return@withContext full
        val bulletin = awaitGroupEvent("onGroupBulletinChange", { args ->
            if (args?.firstOrNull() == groupCode) args.getOrNull(1) else null
        }) { service, callback ->
            groupType.getMethod("getGroupBulletin", java.lang.Long.TYPE, operateType).invoke(service, groupCode, callback)
        }
        readAnnouncements(bulletin.invokeNoArg("getFeedsRecords") as? List<*>)
    }

    private suspend fun loadBulletinList(groupCode: Long): List<AioGroupAnnouncement> {
        val requestType = nativeType("GroupBulletinListReq")
        val fetch = nativeType("IKernelGroupService").getMethod(
            "getGroupBulletinList", java.lang.Long.TYPE, String::class.java, String::class.java,
            requestType, operateType
        )
        val notices = linkedMapOf<String, AioGroupAnnouncement>()
        var index = 0
        do {
            val request = requestType.getConstructor().newInstance()
            requestType.getField("startIndex").setInt(request, index)
            requestType.getField("num").setInt(request, 20)
            val requestId = UUID.randomUUID().toString()
            val result = awaitGroupEvent("onGetGroupBulletinListResult", { args ->
                val responseId = args?.getOrNull(1) as? String
                args?.getOrNull(2)?.takeIf {
                    args.firstOrNull() == groupCode && (responseId.isNullOrEmpty() || responseId == requestId)
                }
            }, timeoutMs = 5_000L) { service, callback ->
                fetch.invoke(nativeGroupService(service), groupCode, requestId, "", request, callback)
            }
            check(result.invokeNoArg("getSrvCode") == 0) { "QQ bulletin list request failed" }
            val feeds = result.invokeNoArg("getFeeds") as? List<*>
            readAnnouncements(feeds).forEach { notice ->
                val key = notice.id ?: "${notice.publishedAtSeconds}:${notice.title}:${notice.text}"
                notices.putIfAbsent(key, notice)
            }
            val previous = index
            index = (result.invokeNoArg("getNextIndex") as? Int) ?: 0
        } while (!feeds.isNullOrEmpty() && index > previous)
        return notices.values.toList().sortedForDisplay()
    }

    private suspend fun awaitGroupEvent(
        event: String,
        match: (Array<out Any?>?) -> Any?,
        timeoutMs: Long = 12_000L,
        request: (service: Any, callback: Any) -> Unit
    ): Any {
        val service = groupService()
        val listenerType = nativeType("IKernelGroupListener")
        val removeListener = groupType.getMethod("x", listenerType)
        val result = CompletableDeferred<Any>()
        val listener = callback(listenerType) { name, args ->
            if (name == event) match(args)?.let(result::complete)
        }
        val operation = callback(operateType) { name, args ->
            if (name == "onResult" && args?.firstOrNull() != 0) {
                result.completeExceptionally(IllegalStateException("QQ group request failed"))
            }
        }
        try {
            groupType.getMethod("m", listenerType).invoke(service, listener)
            request(service, operation)
            return checkNotNull(withTimeoutOrNull(timeoutMs) { result.await() }) { "QQ group request timed out" }
        } finally {
            runCatching { removeListener.invoke(service, listener) }
                .onFailure { Log.w(ModuleMainKt.TAG, "Unable to remove QQ group listener", it) }
        }
    }

    private suspend fun awaitResult(type: Class<*>, request: (Any) -> Unit): Array<out Any?> {
        val result = CompletableDeferred<Array<out Any?>>()
        request(callback(type) { name, args ->
            if (name == "onResult" && args != null) result.complete(args)
        })
        val args = checkNotNull(withTimeoutOrNull(12_000L) { result.await() }) { "QQ request timed out" }
        val code = checkNotNull(args.firstOrNull() as? Int) { "QQ callback returned no result code" }
        if (code != 0) throw QqOperationException(code)
        return args
    }

    private fun contactUid(peer: AioPeer, contacts: Any): String {
        val uid = if (peer.peerId.toLongOrNull() == null) peer.peerId else {
            contactsType.getMethod("getUidByUin", java.lang.Long.TYPE).invoke(contacts, peer.chatUin) as? String
        }
        return checkNotNull(uid?.takeIf(String::isNotBlank))
    }

    private fun groupService(): Any = checkNotNull(
        host.kernelGroupServiceGetterMethod?.invoke(host.kernelGroupServiceUtilCompanion)
    )

    private fun nativeGroupService(service: Any): Any = checkNotNull(
        service.javaClass.getMethod("getService").invoke(service)
    )

    private suspend fun <T> optionalGroupRequest(label: String, request: suspend () -> T): T? = try {
        request()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w(ModuleMainKt.TAG, "Unable to fetch QQ $label", error)
        null
    }

    private fun nativeType(name: String) = loader.loadClass("com.tencent.qqnt.kernel.nativeinterface.$name")

    private fun Any?.text(getter: String): String? = (this?.invokeNoArg(getter) as? String)?.takeIf(String::isNotBlank)

    private fun Any?.number(getter: String): Long? = (this?.invokeNoArg(getter) as? Number)?.toLong()

    private fun runtimeService(type: Class<*>): Any {
        val runtime = checkNotNull(host.findHostRuntime(waitRuntime = false))
        return checkNotNull(
            runtime.javaClass.getMethod("getRuntimeService", Class::class.java, String::class.java)
                .invoke(runtime, type, "")
        )
    }

    private fun callback(type: Class<*>, onCall: (String, Array<out Any?>?) -> Unit): Any =
        Proxy.newProxyInstance(loader, arrayOf(type)) { proxy, method, args ->
            when (method.name) {
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> type.simpleName
                else -> onCall(method.name, args).let { null }
            }
        }

    private fun readAnnouncements(feeds: List<*>?): List<AioGroupAnnouncement> {
        return feeds.orEmpty().mapNotNull { feed ->
            val message = feed?.invokeNoArg("getMsg") ?: return@mapNotNull null
            val title = (message.invokeNoArg("getTitle") as? String).orEmpty().decodeBulletinText()
            val text = (message.invokeNoArg("getText") as? String).orEmpty().decodeBulletinText()
            val images = (message.invokeNoArg("getPics") as? List<*>).orEmpty().filterNotNull().size
            if (title.isBlank() && text.isBlank() && images == 0) return@mapNotNull null
            AioGroupAnnouncement(
                id = feed.text("getFeedId"),
                title = title,
                text = text,
                publishedAtSeconds = (feed.invokeNoArg("getPublishTime") as? Long) ?: 0L,
                pinned = feed.invokeNoArg("getPinned") == 1,
                imageCount = images
            )
        }.sortedForDisplay()
    }

    private fun List<AioGroupAnnouncement>.sortedForDisplay(): List<AioGroupAnnouncement> =
        sortedWith(compareByDescending<AioGroupAnnouncement> { it.pinned }.thenByDescending { it.publishedAtSeconds })

    private fun String.decodeBulletinText(): String {
        val value = replace("\r\n", "\n").trim()
        if (!bulletinMarkup.containsMatchIn(value)) return value
        return Html.fromHtml(value.replace("\n", "<br>"), Html.FROM_HTML_MODE_LEGACY).toString().trim()
    }

    private companion object {
        val bulletinMarkup = Regex("<\\s*/?\\s*(?:p|br|div|span|a|b|i|strong|font|em)\\b|&(?:#\\d+|#x[\\da-f]+|amp|lt|gt|quot|nbsp);", RegexOption.IGNORE_CASE)
    }
}
