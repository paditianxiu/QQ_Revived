package me.padi.qqlite.revived.hooks.aio

import android.content.Context
import android.os.Bundle
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.util.Log
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import android.widget.TextView
import androidx.core.os.BundleCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import me.padi.qqlite.revived.hooks.common.findTargetClass
import me.padi.qqlite.revived.shared.model.aio.AioEmotionCategory
import me.padi.qqlite.revived.shared.model.aio.AioEmotionItem
import me.padi.qqlite.revived.shared.model.aio.AioEmotionKind
import me.padi.qqlite.revived.shared.model.aio.AioArkPreview
import me.padi.qqlite.revived.shared.model.aio.AioForwardPreview
import me.padi.qqlite.revived.shared.model.aio.AioMediaSpec
import me.padi.qqlite.revived.shared.model.aio.AioMessage
import me.padi.qqlite.revived.shared.model.aio.AioMessageBadge
import me.padi.qqlite.revived.shared.model.aio.AioMessageKind
import me.padi.qqlite.revived.shared.model.aio.AioPeer
import me.padi.qqlite.revived.shared.model.aio.AioReplyPreview
import me.padi.qqlite.revived.shared.model.aio.AioWalletPreview
import me.padi.qqlite.revived.shared.model.aio.usableOriginalImagePath
import me.padi.qqlite.revived.shared.model.home.AvatarSpec
import me.padi.qqlite.revived.utils.findActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.lang.ref.WeakReference
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.util.IdentityHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

internal data class AioHookState(
    val classLoader: ClassLoader,
    val watchAIOFragmentClass: Class<*>,
    val fragmentClass: Class<*>,
    val requireArgumentsMethod: Method,
    val viewPagerField: Field?,
    val absMsgListVBClass: Class<*>,
    val listUIOperationApiImplClass: Class<*>?,
    val listSubmitMethod: Method?,
    val listReadOnlyListMethod: Method?,
    val listRecyclerViewMethod: Method?,
    val listOwnerField: Field?,
    val listAdapterMethod: Method?,
    val adapterDifferMethod: Method?,
    val listCommitMethod: Method?,
    val aioMsgViewHolderClass: Class<*>,
    val iMsgItemClass: Class<*>,
    val watchMsgItemClass: Class<*>,
    val nickNameAbilityClass: Class<*>?,
    val nickNameAbilityInjectMethod: Method?,
    val nickNameAbilityMemberInfoCacheField: Field?,
    val nickNameAbilityRepoField: Field?,
    val watchMsgListRepoClass: Class<*>?,
    val watchAioListVbClass: Class<*>?,
    val watchAioListCreateViewMethod: Method?,
    val inputBarControllerField: Field?,
    val inputBarIconFaceField: Field?,
    val inputBarImeContentField: Field?,
    val inputBarEmotionClickConstructor: Constructor<*>?,
    val inputBarIntentDispatchMethod: Method?,
    val watchAioListVmClass: Class<*>?,
    val watchAioListVmSendElementsMethod: Method?,
    val kernelGroupServiceUtilCompanion: Any?,
    val kernelGroupServiceGetterMethod: Method?,
    val groupMemberListCallbackClass: Class<*>?,
    val groupMemberListResultInfosField: Field?,
    val imeTextUtilCompanion: Any?,
    val imeTextToElementsMethod: Method?,
    val repoConstructor: Constructor<*>?,
    val repoLoadOlderMethod: Method?,
    val repoPublishMessagesMethod: Method?,
    val repoMessagesField: Field?,
    val repoAddLocalSendMethod: Method?,
    val repoClearMethod: Method?,
    val repoReceiveMethod: Method?,
    val repoDeleteMethod: Method?,
    val repoUpdateMethod: Method?,
    val repoContextField: Field?,
    val aioParamMethod: Method?,
    val aioSessionField: Field?,
    val aioContactField: Field?,
    val aioContactTypeField: Field?,
    val aioContactIdField: Field?,
    val topGestureLayoutClass: Class<*>?,
    val topGestureInterceptMethod: Method?,
    val topGestureSetInterceptTouchFlagMethod: Method?,
    val watchAioSwipeEnableMethod: Method?,
    val itemViewField: Field,
    val msgRecordField: Field,
    val isSelfMethod: Method,
    val msgIdGetter: Method,
    val msgSeqGetter: Method,
    val msgRandomGetter: Method,
    val msgTimeGetter: Method,
    val timeStampGetter: Method,
    val msgTypeGetter: Method,
    val msgChatTypeGetter: Method,
    val msgPeerUidGetter: Method,
    val msgPeerUinGetter: Method,
    val senderUidGetter: Method,
    val senderUinGetter: Method,
    val sendNickNameGetter: Method?,
    val sendMemberNameGetter: Method?,
    val fromGuildRoleInfoGetter: Method?,
    val fromChannelRoleInfoGetter: Method?,
    val levelRoleInfoGetter: Method?,
    val elementsGetter: Method,
    val watchMsgShowNickNameField: Field?,
    val watchMsgShowTimeStampFlagField: Field?,
    val watchMsgMemberInfoField: Field?,
    val memberInfoCardNameGetter: Method?,
    val memberInfoRemarkGetter: Method?,
    val memberInfoNickGetter: Method?,
    val memberInfoSpecialTitleGetter: Method?,
    val memberInfoRoleGetter: Method?,
    val memberInfoLevelGetter: Method?,
    val fromRoleInfoNameGetter: Method?,
    val fromRoleInfoColorGetter: Method?,
    val elementTypeGetter: Method,
    val textElementGetter: Method,
    val replyElementGetter: Method?,
    val picElementGetter: Method,
    val arkElementGetter: Method,
    val multiForwardElementGetter: Method,
    val walletElementGetter: Method,
    val avRecordElementGetter: Method,
    val videoElementGetter: Method,
    val pttElementGetter: Method,
    val fileElementGetter: Method,
    val grayTipElementGetter: Method,
    val textContentGetter: Method,
    val arkBytesDataGetter: Method,
    val arkLinkInfoGetter: Method,
    val arkSubElementTypeGetter: Method,
    val linkInfoTitleGetter: Method,
    val linkInfoIconGetter: Method,
    val linkInfoDescGetter: Method,
    val multiForwardXmlContentGetter: Method,
    val multiForwardFileNameGetter: Method,
    val avRecordTextGetter: Method,
    val avRecordTypeGetter: Method,
    val picSourcePathGetter: Method,
    val picThumbPathGetter: Method,
    val picOriginUrlGetter: Method,
    val picWidthGetter: Method,
    val picHeightGetter: Method,
    val picFileNameGetter: Method,
    val watchPicThumbPathMethod: Method?,
    val watchPicOriginPathMethod: Method?,
    val watchPicIsAnimatedMethod: Method?,
    val videoFileNameGetter: Method,
    val videoFilePathGetter: Method,
    val videoFileSizeGetter: Method,
    val videoFileTimeGetter: Method,
    val videoThumbPathGetter: Method,
    val videoThumbWidthGetter: Method,
    val videoThumbHeightGetter: Method,
    val pttDurationGetter: Method,
    val pttTextGetter: Method?,
    val pttFilePathGetter: Method?,
    val fileNameGetter: Method,
    val filePathGetter: Method?,
    val fileSizeGetter: Method,
    val fileThumbGetter: Method?,
    val fileVideoDurationGetter: Method?,
    val watchAvatarConstructor: Constructor<*>?,
    val avatarFacadeCompanion: Any?,
    val avatarFacadeContextMethod: Method?,
    val avatarFacadeFragmentMethod: Method?,
    val avatarTargetBindMethod: Method?,
    val avatarRequestOptionMethod: Method?,
    val avatarOptionBuilderClass: Class<*>?,
    val avatarOptionBuilderSizeMethod: Method?,
    val avatarOptionBuilderBuildMethod: Method?,
    val avatarSizeType: Any?,
    val avatarRequestLoadUidMethod: Method?,
    val avatarRequestLoadUinMethod: Method?,
    val lifecycleScopeMethod: Method?
) {
    private val marketEmotionPreview by lazy { AioMarketEmotionPreview(classLoader) }
    private val favoriteEmotionDownload by lazy { AioFavoriteEmotionDownload(classLoader) }
    private var marketEmotionRows = emptyMap<String, Any>()

    fun readPeerInfo(fragment: Any?): AioPeer? {
        if (fragment == null) return null
        return runCatching {
            val arguments = requireArgumentsMethod.invoke(fragment) as? Bundle ?: return null
            val peerId = arguments.getString(KEY_PEER_ID)?.takeIf { it.isNotBlank() }
                ?: return null
            val chatType = arguments.getInt(KEY_CHAT_TYPE)
            val chatNick = arguments.getString(KEY_CHAT_NICK)?.takeIf { it.isNotBlank() }
            val chatUin =
                arguments.getString(KEY_CHAT_UIN)?.toLongOrNull()?.takeIf { it > 0L }
                    ?: peerId.toLongOrNull()?.takeIf { it > 0L }
                    ?: 0L
            AioPeer(
                peerId = peerId,
                chatType = chatType,
                chatNick = chatNick,
                chatUin = chatUin
            )
        }.getOrNull()
    }

    fun resolvePeerUin(peerId: String): Long? = runCatching {
        val runtime = findHostRuntime(waitRuntime = false) ?: return null
        val serviceClass = classLoader.findOptionalClass(CONTACT_RUNTIME_SERVICE_CLASS) ?: return null
        val service = runtime.javaClass.getMethod(
            "getRuntimeService", Class::class.java, String::class.java
        ).invoke(runtime, serviceClass, "") ?: return null
        val uin = serviceClass.getMethod("getUinByUid", String::class.java)
            .invoke(service, peerId) as? Number
        uin?.toLong()?.takeIf { it > 0L }
    }.getOrNull()

    fun toPeerAvatar(peer: AioPeer, fragment: Any?): AvatarSpec? {
        if (peer.peerId.isBlank() && peer.chatUin <= 0L) return null
        return AvatarSpec(
            chatType = peer.chatType,
            uid = peer.peerId,
            uin = peer.chatUin,
            fragmentRef = WeakReference(fragment)
        )
    }

    fun toMessage(
        data: Any?,
        holder: Any?,
        hostFragment: Any?
    ): AioMessage? {
        if (data == null || !watchMsgItemClass.isInstance(data)) return null
        return runCatching {
            val itemView = holder?.let { itemViewField.get(it) as? View }
            val msgRecord = msgRecordField.get(data) ?: return null
            val msgId = msgIdGetter.invokeLong(msgRecord)
            val msgSeq = msgSeqGetter.invokeLong(msgRecord)
            val msgRandom = msgRandomGetter.invokeLong(msgRecord)
            val msgTime = timeStampGetter.invokeLong(msgRecord).takeIf { it > 0L }
                ?: msgTimeGetter.invokeLong(msgRecord)
            val msgType = msgTypeGetter.invokeInt(msgRecord)
            val senderUid = senderUidGetter.invokeString(msgRecord).orEmpty()
            val senderUin = senderUinGetter.invokeLong(msgRecord)
            val isSelf = isSelfMethod.invoke(data) as? Boolean == true
            val chatType = msgChatTypeGetter.invokeInt(msgRecord)
            val groupCode = if (chatType == GROUP_CHAT_TYPE) {
                msgPeerUidGetter.invokeString(msgRecord)?.toLongOrNull()?.takeIf { it > 0L }
                    ?: msgPeerUinGetter.invokeLong(msgRecord).takeIf { it > 0L }
                    ?: readPeerInfo(hostFragment)?.groupCode()
            } else null
            val memberInfo = if (chatType == GROUP_CHAT_TYPE) {
                watchMsgMemberInfoField?.get(data) ?: AioRuntimeStore.findMemberInfo(groupCode, senderUid)
            } else null
            val senderName = readSenderName(data, msgRecord, senderUid, memberInfo, chatType)
            val badges = if (chatType == SINGLE_CHAT_TYPE) emptyList() else readSenderBadges(msgRecord, memberInfo)
            val showTimeDivider = readShowTimeDivider(data)
            val parsed = parseElements(msgRecord, groupCode)
            val rawKind = parsed.rawKind.takeIf { it != AioMessageKind.Unsupported }
                ?: AioMessageKind.fromMsgType(msgType)
            if (shouldDebugWallet(rawKind, parsed.text)) {
                debugLogWalletRecord(msgRecord)
            }
            val hostTipText = if (parsed.renderKind == AioMessageKind.Tip) {
                readHostGrayTipText(data, msgRecord)
            } else {
                null
            }
            val key = buildMessageKey(msgId, msgSeq, msgRandom, msgTime, senderUid, senderUin)

            AioMessage(
                key = key,
                msgId = msgId,
                msgSeq = msgSeq,
                msgRandom = msgRandom,
                msgTime = msgTime,
                senderUid = senderUid,
                senderUin = senderUin,
                isSelf = isSelf,
                renderKind = parsed.renderKind,
                rawKind = rawKind,
                text = (hostTipText ?: parsed.text).ifBlank {
                    defaultMessageText(parsed.renderKind, rawKind, msgType)
                },
                senderName = senderName,
                badges = badges,
                showTimeDivider = showTimeDivider,
                forwardPreview = parsed.forwardPreview,
                arkPreview = parsed.arkPreview,
                walletPreview = parsed.walletPreview,
                replyPreview = parsed.replyPreview,
                copyText = parsed.copyText,
                media = parsed.media,
                avatar = senderAvatar(senderUid, senderUin, hostFragment),
                msgRecordRef = WeakReference(msgRecord),
                itemViewRef = itemView?.let { WeakReference(it) }
            )
        }.getOrNull()
    }

    fun toMessages(rows: Iterable<*>, hostFragment: Any?): List<AioMessage> {
        return rows.mapNotNull { row ->
            toMessage(data = row, holder = null, hostFragment = hostFragment)
        }
    }

    fun messageKeyOf(data: Any?): String? {
        if (data == null || !watchMsgItemClass.isInstance(data)) return null
        val msgRecord = msgRecordField.get(data) ?: return null
        val msgId = msgIdGetter.invokeLong(msgRecord)
        val msgSeq = msgSeqGetter.invokeLong(msgRecord)
        val msgRandom = msgRandomGetter.invokeLong(msgRecord)
        val msgTime = timeStampGetter.invokeLong(msgRecord).takeIf { it > 0L }
            ?: msgTimeGetter.invokeLong(msgRecord)
        val senderUid = senderUidGetter.invokeString(msgRecord).orEmpty()
        val senderUin = senderUinGetter.invokeLong(msgRecord)
        return buildMessageKey(msgId, msgSeq, msgRandom, msgTime, senderUid, senderUin)
    }

    fun messageKeyFromHolder(holder: Any?): String? {
        val data = holder.findFirstFieldValueAssignableTo(watchMsgItemClass) ?: return null
        return messageKeyOf(data)
    }

    fun isWatchMsgListRepo(value: Any?): Boolean {
        return value != null && watchMsgListRepoClass?.isInstance(value) == true
    }

    fun readListUiMessages(operation: Any?): List<*>? {
        if (operation == null || listUIOperationApiImplClass?.isInstance(operation) != true) {
            return null
        }
        return listReadOnlyListMethod?.invoke(operation) as? List<*>
    }

    fun readListUiView(operation: Any?): View? {
        if (operation == null || listUIOperationApiImplClass?.isInstance(operation) != true) {
            return null
        }
        return listRecyclerViewMethod?.invoke(operation) as? View
    }

    private val listOwnerViewMethod = findMethodInHierarchy(absMsgListVBClass, "X")
    private val scrollListMethod = listRecyclerViewMethod?.returnType?.let {
        findMethodInHierarchy(it, "scrollToPosition", Integer.TYPE)
    }
    private val childAdapterPositionMethod = listRecyclerViewMethod?.returnType?.let {
        findMethodInHierarchy(it, "getChildAdapterPosition", View::class.java)
    }
    private val childViewHolderMethod = listRecyclerViewMethod?.returnType?.let {
        findMethodInHierarchy(it, "getChildViewHolder", View::class.java)
    }

    fun readListOwnerView(owner: Any?): View? = runCatching {
        listOwnerViewMethod?.invoke(owner) as? View
    }.getOrNull()

    fun scrollListToPosition(listView: View, position: Int): Boolean = runCatching {
        val method = scrollListMethod ?: return false
        method.invoke(listView, position)
        true
    }.getOrDefault(false)

    fun readChildAdapterPosition(listView: View, child: View): Int = runCatching {
        (childAdapterPositionMethod?.invoke(listView, child) as? Int) ?: -1
    }.getOrDefault(-1)

    fun readChildMessageKey(listView: View, child: View): String? = runCatching {
        messageKeyFromHolder(childViewHolderMethod?.invoke(listView, child))
    }.getOrNull()

    fun readListDiffer(operation: Any): Any? {
        val listOwner = listOwnerField?.get(operation) ?: return null
        val adapter = listAdapterMethod?.invoke(listOwner) ?: return null
        return adapterDifferMethod?.invoke(adapter)
    }

    fun readRepoPeer(repo: Any): Pair<Int, String>? = runCatching {
        val context = repoContextField?.get(repo) ?: return null
        val param = aioParamMethod?.invoke(context) ?: return null
        val session = aioSessionField?.get(param) ?: return null
        val contact = aioContactField?.get(session) ?: return null
        val chatType = aioContactTypeField?.getInt(contact) ?: return null
        val peerId = (aioContactIdField?.get(contact) as? String)?.takeIf(String::isNotBlank)
            ?: return null
        chatType to peerId
    }.getOrNull()

    fun isWatchAioListVb(value: Any?): Boolean {
        return value != null && watchAioListVbClass?.isInstance(value) == true
    }

    fun readInputBarController(listVb: Any?): Any? {
        if (!isWatchAioListVb(listVb)) return null
        return inputBarControllerField?.get(listVb)
    }

    fun requestLoadOlderMessages(repo: Any): Boolean {
        val method = repoLoadOlderMethod ?: return false
        if (!isWatchMsgListRepo(repo)) return false
        val rows = repoMessagesField?.get(repo) as? List<*> ?: return false
        val firstRecord = rows.firstOrNull()?.let { msgRecordField.get(it) } ?: return false
        if (msgIdGetter.invokeLong(firstRecord) == 0L) return false
        method.invoke(repo)
        return true
    }

    fun requestGroupMemberInfo(
        groupCode: Long,
        uids: Collection<String>,
        onLoaded: (Map<String, Any>) -> Unit
    ): Boolean {
        if (groupCode <= 0L || uids.isEmpty()) return false
        val groupService = kernelGroupServiceGetterMethod?.invoke(kernelGroupServiceUtilCompanion)
            ?: return false
        val callbackClass = groupMemberListCallbackClass ?: return false
        val infosField = groupMemberListResultInfosField ?: return false
        val callback = Proxy.newProxyInstance(
            classLoader,
            arrayOf(callbackClass)
        ) { _, method, args ->
            if (method.name == "onResult") {
                val resultCode = (args?.getOrNull(0) as? Number)?.toInt() ?: -1
                val result = args?.getOrNull(2)
                if (resultCode == 0 && result != null) {
                    @Suppress("UNCHECKED_CAST")
                    val infos = (infosField.get(result) as? Map<String, Any>).orEmpty()
                    if (infos.isNotEmpty()) {
                        AioRuntimeStore.mainHandler.post { onLoaded(infos) }
                    }
                }
            }
            defaultInvocationReturn(method.returnType)
        }
        val uidList = ArrayList(uids.filter { it.isNotBlank() }.distinct())
        if (uidList.isEmpty()) return false
        val fetchMethod = groupService.javaClass.methods.firstOrNull { method ->
            method.name == "n" && method.parameterTypes.size == 5
        } ?: return false
        return runCatching {
            fetchMethod.invoke(groupService, groupCode, uidList, false, "", callback)
            true
        }.getOrDefault(false)
    }

    fun createAvatarView(context: Context, spec: AvatarSpec?): View {
        val avatar = runCatching {
            watchAvatarConstructor?.newInstance(context, null, 0, 0) as? View
        }.getOrNull() ?: ImageView(context)

        (avatar as? ImageView)?.scaleType = ImageView.ScaleType.CENTER_CROP
        avatar.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.rgb(226, 232, 240))
        }
        loadAvatar(avatar, spec)
        return avatar
    }

    fun loadAvatar(view: View, spec: AvatarSpec?) {
        if (spec == null) return
        val fragment = spec.fragmentRef?.get()
        val bindingKey =
            "${spec.stableKey()}:${fragment?.let { System.identityHashCode(it) } ?: 0}"
        if (view.getTag(AIO_AVATAR_BINDING_KEY) == bindingKey) return
        view.setTag(AIO_AVATAR_BINDING_KEY, bindingKey)

        runCatching {
            val companion = avatarFacadeCompanion ?: return
            val bindMethod = avatarTargetBindMethod ?: return
            val optionMethod = avatarRequestOptionMethod ?: return
            val builderClass = avatarOptionBuilderClass ?: return
            val optionBuilder = builderClass.getDeclaredConstructor().newInstance()
            avatarOptionBuilderSizeMethod?.invoke(optionBuilder, avatarSizeType)
            val option = avatarOptionBuilderBuildMethod?.invoke(optionBuilder)
            val target = if (fragment != null && avatarFacadeFragmentMethod != null) {
                avatarFacadeFragmentMethod.invoke(companion, fragment)
            } else {
                avatarFacadeContextMethod?.invoke(companion, view.context)
            } ?: return
            val request = bindMethod.invoke(target, view) ?: return
            val requestWithOption = if (option != null) {
                optionMethod.invoke(request, option) ?: request
            } else {
                request
            }
            val scope = fragment?.let { lifecycleScopeMethod?.invoke(null, it) } ?: return
            if (spec.chatType == GROUP_CHAT_TYPE) {
                avatarRequestLoadUinMethod?.invoke(requestWithOption, spec.uin, scope)
            } else {
                val uid = spec.uid.takeIf { it.isNotBlank() }
                if (!uid.isNullOrBlank() && avatarRequestLoadUidMethod != null) {
                    avatarRequestLoadUidMethod.invoke(requestWithOption, uid, spec.uin, scope)
                } else if (spec.uin > 0L) {
                    avatarRequestLoadUinMethod?.invoke(requestWithOption, spec.uin, scope)
                }
            }
        }
    }

    fun tryOpenEmoji(root: View?, listVb: Any?, inputBarController: Any?): Boolean {
        if (dispatchEmotionClick(listVb)) {
            return true
        }
        if (clickInputBarView(inputBarController, inputBarIconFaceField, "b")) {
            return true
        }
        return root?.findHostActionView(
            "表情",
            "emoji",
            "emoticon",
            "face"
        )?.performClick() == true
    }

    fun loadInitialEmotionCategories(): List<AioEmotionCategory> {
        return listOf(
            AioEmotionCategory(
                key = EMOTION_CATEGORY_FAVORITE,
                title = "收藏",
                loading = true
            ),
            AioEmotionCategory(
                key = EMOTION_CATEGORY_SYSTEM,
                title = "表情",
                items = loadSystemEmotionItems(bigSticker = false)
            ),
            AioEmotionCategory(
                key = EMOTION_CATEGORY_BIG_SYSTEM,
                title = "大表情",
                items = loadSystemEmotionItems(bigSticker = true)
            ),
            AioEmotionCategory(
                key = EMOTION_CATEGORY_HOT,
                title = "热门",
                loading = true
            )
        )
    }

    fun loadFavoriteEmotionItems(onLoaded: (List<AioEmotionItem>) -> Unit) {
        val callbackClass = classLoader.findOptionalClass(FETCH_FAV_EMOJI_CALLBACK_CLASS)
            ?: run {
                onLoaded(emptyList())
                return
            }
        val callback = Proxy.newProxyInstance(
            classLoader,
            arrayOf(callbackClass)
        ) { _, method, args ->
            if (method.name == "onFetchFavEmojiListCallback") {
                val result = (args?.getOrNull(0) as? Number)?.toInt() ?: -1
                val rows = args?.getOrNull(2) as? Iterable<*>
                val marketRows = mutableMapOf<String, Any>()
                val items = if (result == 0) {
                    rows?.mapNotNull { row ->
                        val item = toFavoriteEmotionItem(row) ?: return@mapNotNull null
                        if (row != null && item.kind == AioEmotionKind.MarketFavorite) {
                            marketRows[item.key] = row
                        }
                        item
                    }.orEmpty()
                } else {
                    emptyList()
                }
                AioRuntimeStore.mainHandler.post {
                    marketEmotionRows = marketRows
                    onLoaded(items)
                }
            }
            null
        }

        Thread {
            val msgService = findMsgService(waitRuntime = true)
                ?: run {
                    AioRuntimeStore.mainHandler.post { onLoaded(emptyList()) }
                    return@Thread
                }
            runCatching {
                val fetchMethod = msgService.javaClass.methods.firstOrNull { method ->
                    method.name == "fetchFavEmojiList" && method.parameterTypes.size == 5
                } ?: error("Missing favorite emoji list API")
                fetchMethod.invoke(msgService, "", 1000, true, false, callback)
            }.onFailure {
                AioRuntimeStore.mainHandler.post { onLoaded(emptyList()) }
            }
        }.start()
    }

    fun loadHotEmotionItems(onLoaded: (List<AioEmotionItem>) -> Unit) {
        val callbackClass = classLoader.findOptionalClass(GET_HOT_PIC_CALLBACK_CLASS)
            ?: run {
                onLoaded(emptyList())
                return
            }
        val msgService = findMsgService(waitRuntime = false)
            ?: run {
                onLoaded(emptyList())
                return
            }
        val callback = Proxy.newProxyInstance(
            classLoader,
            arrayOf(callbackClass)
        ) { _, method, args ->
            if (method.name == "onGetHotPicInfoList") {
                val result = (args?.getOrNull(0) as? Number)?.toInt() ?: -1
                val rows = args?.getOrNull(2) as? Iterable<*>
                val items = if (result == 0) {
                    rows?.mapNotNull(::toHotEmotionItem).orEmpty()
                } else {
                    emptyList()
                }
                AioRuntimeStore.mainHandler.post { onLoaded(items) }
            }
            null
        }

        runCatching {
            val fetchMethod = msgService.javaClass.methods.firstOrNull { method ->
                method.name == "getHotPicInfoListSearchString" &&
                    method.parameterTypes.size == 6
            } ?: error("Missing hot emoji list API")
            fetchMethod.invoke(msgService, "", "", 10, 1, false, callback)
        }.onFailure {
            onLoaded(emptyList())
        }
    }

    fun createEmotionPreviewView(context: Context, item: AioEmotionItem): View? {
        if (item.kind == AioEmotionKind.MarketFavorite) {
            val row = marketEmotionRows[item.key] ?: return null
            val activity = context.findActivity() ?: return null
            return marketEmotionPreview.createView(activity, row)
        }
        if (item.kind != AioEmotionKind.System) return null
        return ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            adjustViewBounds = true
            reloadEmotionPreview(this, item)
        }
    }

    fun reloadEmotionPreview(view: View, item: AioEmotionItem) {
        if (view !is ImageView || item.kind != AioEmotionKind.System) return
        view.setImageDrawable(loadSystemEmotionDrawable(item))
    }

    fun getEmotionPreviewDrawable(item: AioEmotionItem): Drawable? {
        if (item.kind != AioEmotionKind.System) return null
        return loadSystemEmotionDrawable(item)
    }

    fun sendEmotion(listVb: Any?, fragment: Any?, item: AioEmotionItem): Boolean {
        if (sendEmotionWithHostVm(listVb, item)) {
            return true
        }
        return sendEmotionByFragmentResult(fragment, item)
    }

    private fun sendEmotionWithHostVm(listVb: Any?, item: AioEmotionItem): Boolean {
        if (!isWatchAioListVb(listVb)) {
            return false
        }
        val hostVm = listVb?.findHostWatchAioListVm()
        if (hostVm == null) {
            return false
        }
        return when (item.kind) {
            AioEmotionKind.System -> {
                val element = createSystemEmotionElement(item)
                sendSingleElement(hostVm, element)
            }

            AioEmotionKind.Favorite,
            AioEmotionKind.Hot -> {
                val path = item.cachedEmotionPicturePath() ?: return false
                sendPictureEmotionPath(hostVm, path)
            }

            AioEmotionKind.MarketFavorite -> {
                sendMarketEmotion(hostVm, item)
            }
        }
    }

    private fun sendEmotionByFragmentResult(fragment: Any?, item: AioEmotionItem): Boolean {
        if (fragment == null || !fragmentClass.isInstance(fragment)) return false
        val requestKey = (requireArgumentsMethod.invoke(fragment) as? Bundle)
            ?.getString(REQUEST_KEY)
            ?.takeIf { it.isNotBlank() }
            ?: return false
        val extClass = classLoader.findOptionalClass(WATCH_PIC_ELEMENT_EXT_CLASS) ?: return false
        val parentFragment = extClass.getDeclaredMethod("A0", fragmentClass)
            .apply { isAccessible = true }
            .invoke(null, fragment)
            ?: return false
        val result = Bundle()
        when (item.kind) {
            AioEmotionKind.System -> {
                result.putInt("request_result_type", 0)
                result.putInt("request_result_emotion_code", item.systemCode)
                result.putInt("request_result_emotion_type", item.systemType)
            }

            AioEmotionKind.Favorite -> {
                result.putInt("request_result_type", 1)
                result.putString("request_result", item.resultPath.orEmpty())
                result.putString("request_result_fav_emotion_url", item.resultUrl.orEmpty())
                result.putString("request_result_fav_emotion_res_id", item.resultResId.orEmpty())
                result.putString("request_result_fav_emotion_md5", item.resultMd5.orEmpty())
            }

            AioEmotionKind.MarketFavorite -> {
                result.putInt("request_result_type", 3)
                result.putString("request_result_market_epid", item.marketEpId.orEmpty())
                result.putString("request_result_market_eid", item.marketEId.orEmpty())
            }

            AioEmotionKind.Hot -> {
                result.putInt("request_result_type", 2)
                result.putString("request_result", item.resultPath.orEmpty())
                result.putString("request_result_fav_emotion_url", item.resultUrl.orEmpty())
                result.putString("request_result_fav_emotion_res_id", item.resultResId.orEmpty())
                result.putString("request_result_fav_emotion_md5", item.resultMd5.orEmpty())
            }
        }
        extClass.getDeclaredMethod("s2", fragmentClass, String::class.java, Bundle::class.java)
            .apply { isAccessible = true }
            .invoke(null, parentFragment, requestKey, result)
        return true
    }

    private fun createSystemEmotionElement(item: AioEmotionItem): Any? {
        return runCatching {
            val emoMsgUtilsClass = classLoader.findOptionalClass(EMO_MSG_UTILS_CLASS)
                ?: return@runCatching null
            val emoMsgUtils = emoMsgUtilsClass.getDeclaredField("a")
                .apply { isAccessible = true }
                .get(null)
                ?: return@runCatching null
            if (item.systemType == SYSTEM_EMOTION_TYPE_EMOJI) {
                emoMsgUtilsClass.getDeclaredMethod("b", Integer.TYPE, Integer.TYPE)
                    .apply { isAccessible = true }
                    .invoke(emoMsgUtils, item.systemCode, item.systemType)
            } else {
                markRecentSystemEmotion(item.systemCode)
                val serverCode = classLoader.findOptionalClass(QQ_SYS_FACE_UTIL_CLASS)
                    ?.getDeclaredMethod("convertToServer", Integer.TYPE)
                    ?.apply { isAccessible = true }
                    ?.invoke(null, item.systemCode) as? Number
                emoMsgUtilsClass.getDeclaredMethod("a", Integer.TYPE)
                    .apply { isAccessible = true }
                    .invoke(emoMsgUtils, serverCode?.toInt() ?: item.systemCode)
            }
        }.getOrNull()
    }

    private fun markRecentSystemEmotion(code: Int) {
        runCatching {
            val recentClass = classLoader.findOptionalClass(RECENT_USE_DATA_SOURCE_CLASS)
                ?: return
            val recent = recentClass.getDeclaredField("b")
                .apply { isAccessible = true }
                .get(null)
                ?: return
            recentClass.getDeclaredMethod("b", Integer.TYPE)
                .apply { isAccessible = true }
                .invoke(recent, code)
        }
    }

    private fun sendPictureEmotionPath(hostVm: Any, path: String): Boolean {
        val element = runCatching {
            val msgUtilClass = classLoader.findOptionalClass(MSG_UTIL_CLASS) ?: return@runCatching null
            val msgUtil = msgUtilClass.getDeclaredField("a")
                .apply { isAccessible = true }
                .get(null)
                ?: return@runCatching null
            msgUtilClass.getDeclaredMethod(
                "a",
                String::class.java,
                Integer.TYPE,
                String::class.java
            ).apply { isAccessible = true }
                .invoke(msgUtil, path, 1, null)
        }.getOrNull()
        return sendSingleElement(hostVm, element)
    }

    fun downloadEmotionPicture(item: AioEmotionItem, onLoaded: (String?) -> Unit): Boolean {
        val url = item.resultUrl?.takeIf(String::isNotBlank)
            ?: item.remoteUrl?.takeIf(String::isNotBlank) ?: return false
        if (item.kind == AioEmotionKind.Favorite) {
            val cachePath = item.resultPath?.takeIf(String::isNotBlank) ?: item.localPath
            val started = runCatching {
                favoriteEmotionDownload.start(url, cachePath) { path ->
                    val cachedPath = path ?: item.cachedEmotionPicturePath()
                    if (cachedPath != null) {
                        onLoaded(cachedPath)
                    } else {
                        val fallbackStarted = runCatching {
                            downloadEmotionFromKernel(item, url, onLoaded)
                        }.getOrDefault(false)
                        if (!fallbackStarted) onLoaded(null)
                    }
                }
            }.isSuccess
            if (started) return true
        }
        return downloadEmotionFromKernel(item, url, onLoaded)
    }

    private fun downloadEmotionFromKernel(
        item: AioEmotionItem,
        url: String,
        onLoaded: (String?) -> Unit
    ): Boolean {
        val resId = item.resultResId.orEmpty()
        val md5 = item.resultMd5.orEmpty()
        if (resId.isBlank() && md5.isBlank()) return false
        val listenerClass = classLoader.findOptionalClass(I_KERNEL_MSG_LISTENER_CLASS) ?: return false
        val paramsClass = classLoader.findOptionalClass(GPRO_EMOJI_DOWNLOAD_PARAMS_CLASS) ?: return false
        val params = paramsClass.getConstructor(
            String::class.java, String::class.java, String::class.java
        ).newInstance(url, resId, md5)
        val handler = AioRuntimeStore.mainHandler

        Thread({
            val service = findMsgService(waitRuntime = true)
            val download = service?.javaClass?.methods?.firstOrNull { method ->
                method.name == "downloadEmojiPic" && method.parameterTypes.size == 4
            }
            if (service == null || download == null) {
                handler.post { onLoaded(null) }
                return@Thread
            }

            val finished = AtomicBoolean()
            lateinit var listener: Any
            lateinit var timeout: Runnable
            fun complete(path: String?) {
                if (!finished.compareAndSet(false, true)) return
                handler.removeCallbacks(timeout)
                unregisterKernelMsgListener(service, listenerClass, listener)
                handler.post { onLoaded(path.usableEmotionPicturePath() ?: item.cachedEmotionPicturePath()) }
            }
            timeout = Runnable { complete(null) }
            listener = Proxy.newProxyInstance(classLoader, arrayOf(listenerClass)) { proxy, method, args ->
                when (method.name) {
                    "equals" -> proxy === args?.firstOrNull()
                    "hashCode" -> System.identityHashCode(proxy)
                    "toString" -> "EmotionDownloadListener"
                    "onEmojiDownloadComplete" -> {
                        val info = args?.firstOrNull()
                        val replyResId = (info?.findFieldValue("resId") as? String).orEmpty()
                        val replyMd5 = (info?.findFieldValue("md5") as? String).orEmpty()
                        val resultPath = info?.findFieldValue("path") as? String
                        val sameResId = resId.isNotBlank() && replyResId == resId
                        val sameMd5 = md5.isNotBlank() && replyMd5.equals(md5, ignoreCase = true)
                        val differentResId = resId.isNotBlank() && replyResId.isNotBlank() && !sameResId
                        val differentMd5 = md5.isNotBlank() && replyMd5.isNotBlank() && !sameMd5
                        val matches = (sameResId || sameMd5) && !differentResId && !differentMd5
                        val matchesPath = !resultPath.isNullOrBlank() &&
                            (resultPath == item.resultPath || resultPath == item.localPath)
                        if (matches || matchesPath) {
                            val success = (info?.findFieldValue("result") as? Number)?.toInt() == 0
                            complete(resultPath.takeIf { success })
                        }
                        null
                    }
                    else -> defaultInvocationReturn(method.returnType)
                }
            }

            handler.postDelayed(timeout, EMOTION_DOWNLOAD_TIMEOUT_MS)
            if (!registerKernelMsgListener(service, listenerClass, listener)) {
                complete(null)
                return@Thread
            }
            runCatching {
                download.invoke(service, 1, arrayListOf(params), 0, HashMap<Any, Any>())
            }.onFailure { complete(null) }
        }, "QQR-EmotionDownload").start()
        return true
    }

    private fun sendMarketEmotion(hostVm: Any, item: AioEmotionItem): Boolean {
        return runCatching {
            val epId = item.marketEpId?.toIntOrNull() ?: return@runCatching false
            val eId = item.marketEId?.takeIf { it.isNotBlank() } ?: return@runCatching false
            val vmClass = watchAioListVmClass ?: hostVm.javaClass
            val runnableClass = classLoader.findOptionalClass(MARKET_EMOTION_SEND_RUNNABLE_CLASS)
                ?: return@runCatching false
            val runnable = runnableClass.getDeclaredConstructor(
                vmClass,
                Int::class.javaObjectType,
                String::class.java
            ).apply { isAccessible = true }
                .newInstance(hostVm, epId, eId) as? Runnable
                ?: return@runCatching false
            Thread(runnable, "QQR-MarketEmotion").start()
            true
        }.getOrDefault(false)
    }

    private fun registerKernelMsgListener(
        msgService: Any,
        listenerClass: Class<*>,
        listener: Any?
    ): Boolean {
        if (listener == null) return false
        return runCatching {
            val registerMethod = msgService.javaClass.methods.firstOrNull { method ->
                method.name == "u" &&
                    method.parameterTypes.size == 1 &&
                    method.parameterTypes[0].isAssignableFrom(listenerClass)
            } ?: return@runCatching false
            registerMethod.invoke(msgService, listener)
            true
        }.getOrDefault(false)
    }

    private fun unregisterKernelMsgListener(
        msgService: Any,
        listenerClass: Class<*>,
        listener: Any?
    ) {
        if (listener == null) return
        runCatching {
            msgService.javaClass.methods.firstOrNull { method ->
                method.name == "e" &&
                    method.parameterTypes.size == 1 &&
                    method.parameterTypes[0].isAssignableFrom(listenerClass)
            }?.invoke(msgService, listener)
        }
    }

    private fun sendSingleElement(hostVm: Any, element: Any?): Boolean {
        if (element == null) return false
        val elements = java.util.ArrayList<Any>(1).apply { add(element) }
        val send = watchAioListVmSendElementsMethod ?: return false
        send.invoke(hostVm, elements)
        return true
    }

    private fun defaultInvocationReturn(type: Class<*>): Any? {
        return when (type) {
            java.lang.Boolean.TYPE -> false
            java.lang.Byte.TYPE -> 0.toByte()
            java.lang.Short.TYPE -> 0.toShort()
            Integer.TYPE -> 0
            java.lang.Long.TYPE -> 0L
            java.lang.Float.TYPE -> 0f
            java.lang.Double.TYPE -> 0.0
            Character.TYPE -> 0.toChar()
            else -> null
        }
    }

    private fun dispatchEmotionClick(listVb: Any?): Boolean {
        if (!isWatchAioListVb(listVb)) return false
        val constructor = inputBarEmotionClickConstructor ?: return false
        val dispatch = inputBarIntentDispatchMethod ?: return false
        val intent = constructor.newInstance(true)
        dispatch.invoke(listVb, intent)
        return true
    }

    private fun loadSystemEmotionItems(bigSticker: Boolean): List<AioEmotionItem> {
        return runCatching {
            val sysFaceClass = classLoader.findOptionalClass(QQ_SYS_FACE_UTIL_CLASS)
                ?: return@runCatching emptyList()
            val qqEmojiClass = classLoader.findOptionalClass(QQ_EMOJI_UTIL_CLASS)
                ?: return@runCatching emptyList()
            val managerClass = classLoader.findOptionalClass(SYSTEM_EMOJI_DATA_MANAGER_CLASS)
                ?: return@runCatching emptyList()
            val manager = managerClass.getDeclaredField("a").apply { isAccessible = true }
                .get(null)
            val systemMapper = manager.javaClass.methods.firstOrNull { method ->
                method.name == "b" && method.parameterTypes.size == 1
            } ?: return@runCatching emptyList()
            val emojiMapper = manager.javaClass.methods.firstOrNull { method ->
                method.name == "a" && method.parameterTypes.size == 1
            } ?: return@runCatching emptyList()
            val isBigSticker = sysFaceClass.methods.firstOrNull { method ->
                method.name == "isBigStickerById" && method.parameterTypes.size == 1
            } ?: return@runCatching emptyList()

            val rows = ArrayList<Any?>()
            rows.addAll(
                (systemMapper.invoke(
                    manager,
                    sysFaceClass.getDeclaredMethod("getOrderList").invoke(null)
                ) as? Iterable<*>)?.toList().orEmpty()
            )
            rows.addAll(
                (emojiMapper.invoke(
                    manager,
                    qqEmojiClass.getDeclaredMethod("getOrderList").invoke(null)
                ) as? Iterable<*>)?.toList().orEmpty()
            )
            rows.addAll(
                (systemMapper.invoke(
                    manager,
                    sysFaceClass.getDeclaredMethod("getAllAniStickerOrderList").invoke(null)
                ) as? Iterable<*>)?.toList().orEmpty()
            )

            rows.mapNotNull { row ->
                val type = (row?.findFieldValue("j") as? Number)?.toInt() ?: return@mapNotNull null
                val code = (row.findFieldValue("k") as? Number)?.toInt() ?: return@mapNotNull null
                val visible = if (type != SYSTEM_EMOTION_TYPE_FACE) {
                    !bigSticker
                } else {
                    val isBig = isBigSticker.invoke(null, code) as? Boolean == true
                    isBig == bigSticker && code !in HIDDEN_BIG_STICKER_CODES
                }
                if (!visible) return@mapNotNull null
                AioEmotionItem(
                    key = "system:$type:$code",
                    title = code.toString(),
                    kind = AioEmotionKind.System,
                    systemCode = code,
                    systemType = type
                )
            }.distinctBy { item -> item.key }
        }.getOrDefault(emptyList())
    }

    private fun toFavoriteEmotionItem(row: Any?): AioEmotionItem? {
        if (row == null) return null
        val isMarket = row.findFieldValue("isMarkFace") as? Boolean == true
        val emoId = (row.findFieldValue("emoId") as? Number)?.toInt() ?: 0
        if (isMarket) {
            val epId = row.findFieldValue("epId")?.toString().orEmpty()
            val eId = row.findFieldValue("eId")?.toString().orEmpty()
            return AioEmotionItem(
                key = "fav-market:$epId:$eId:$emoId",
                title = emoId.takeIf { it > 0 }?.toString() ?: "收藏",
                kind = AioEmotionKind.MarketFavorite,
                marketEpId = epId,
                marketEId = eId
            )
        }
        val path = row.findFieldValue("emoPath")?.toString().orEmpty()
        val url = row.findFieldValue("url")?.toString().orEmpty()
        val resId = row.findFieldValue("resId")?.toString().orEmpty()
        val md5 = row.findFieldValue("md5")?.toString().orEmpty()
        return AioEmotionItem(
            key = "fav:$md5:$resId:$path:$url",
            title = emoId.takeIf { it > 0 }?.toString() ?: "收藏",
            kind = AioEmotionKind.Favorite,
            localPath = path,
            remoteUrl = url,
            resultPath = path,
            resultUrl = url,
            resultResId = resId,
            resultMd5 = md5
        )
    }

    private fun toHotEmotionItem(row: Any?): AioEmotionItem? {
        if (row == null) return null
        val path = row.findFieldValue("path")?.toString().orEmpty()
        val url = row.findFieldValue("downloadUrl")?.toString().orEmpty()
        val picId = row.findFieldValue("picId")?.toString().orEmpty()
        val md5 = row.findFieldValue("fileMd5")?.toString().orEmpty()
        return AioEmotionItem(
            key = "hot:$picId:$md5:$path:$url",
            title = picId.ifBlank { "热门" },
            kind = AioEmotionKind.Hot,
            localPath = path,
            remoteUrl = url,
            resultPath = path,
            resultUrl = url,
            resultResId = picId,
            resultMd5 = md5
        )
    }

    private fun loadSystemEmotionDrawable(item: AioEmotionItem): Drawable? {
        return runCatching {
            if (item.systemType == SYSTEM_EMOTION_TYPE_FACE) {
                classLoader.findOptionalClass(QQ_SYS_FACE_UTIL_CLASS)
                    ?.getDeclaredMethod("getFaceDrawable", Integer.TYPE)
                    ?.invoke(null, item.systemCode) as? Drawable
            } else {
                classLoader.findOptionalClass(QQ_EMOJI_UTIL_CLASS)
                    ?.getDeclaredMethod("getEmojiDrawable", Integer.TYPE)
                    ?.invoke(null, item.systemCode) as? Drawable
            }
        }.getOrNull()
    }

    private fun findMsgService(waitRuntime: Boolean): Any? {
        return runCatching {
            val runtime = findHostRuntime(waitRuntime) ?: return null
            val kernelServiceClass = classLoader.findOptionalClass(I_KERNEL_SERVICE_CLASS)
                ?: return null
            val getRuntimeService = runtime.javaClass.methods.firstOrNull { method ->
                method.name == "getRuntimeService" &&
                    method.parameterTypes.size == 2 &&
                    method.parameterTypes[0] == Class::class.java
            } ?: return null
            val kernelService = getRuntimeService.invoke(runtime, kernelServiceClass, "all")
                ?: getRuntimeService.invoke(runtime, kernelServiceClass, "")
                ?: return null
            kernelService.invokeNoArg("getMsgService")
        }.getOrNull()
    }

    suspend fun downloadOriginalImage(peer: AioPeer, message: AioMessage): String? =
        withContext(Dispatchers.IO) {
            val media = message.media ?: return@withContext null
            val service = findMsgService(waitRuntime = false) ?: return@withContext null
            val listenerClass = classLoader.findOptionalClass(I_KERNEL_MSG_LISTENER_CLASS)
                ?: return@withContext null
            val requestClass = classLoader.findOptionalClass(RICH_MEDIA_GET_REQUEST_CLASS)
                ?: return@withContext null
            val result = CompletableDeferred<String?>()
            val listener = Proxy.newProxyInstance(classLoader, arrayOf(listenerClass)) { proxy, method, args ->
                when (method.name) {
                    "equals" -> proxy === args?.firstOrNull()
                    "hashCode" -> System.identityHashCode(proxy)
                    "toString" -> "OriginalImageDownloadListener"
                    "onRichMediaDownloadComplete" -> {
                        val info = args?.firstOrNull()
                        val msgId = info?.findFieldValue("msgId") as? Long
                        val elementId = info?.findFieldValue("msgElementId") as? Long
                        val downloadType = info?.findFieldValue("fileDownType") as? Int
                        if (msgId == message.msgId && elementId == media.imageElementId &&
                            downloadType == PIC_DOWNLOAD_ORIGINAL
                        ) {
                            result.complete(info.findFieldValue("filePath") as? String)
                        }
                        null
                    }
                    else -> defaultInvocationReturn(method.returnType)
                }
            }
            if (!registerKernelMsgListener(service, listenerClass, listener)) return@withContext null
            try {
                val requested = runCatching {
                    val request = requestClass.getConstructor().newInstance()
                    requestClass.getField("msgId").setLong(request, message.msgId)
                    requestClass.getField("peerUid").set(request, peer.peerId)
                    requestClass.getField("chatType").setInt(request, peer.chatType)
                    requestClass.getField("elementId").setLong(request, media.imageElementId)
                    requestClass.getField("downloadType").setInt(request, PIC_DOWNLOAD_ORIGINAL)
                    requestClass.getField("downSourceType").setInt(request, 1)
                    requestClass.getField("triggerType").setInt(request, 1)
                    service.javaClass.getMethod("getRichMediaElement", requestClass).invoke(service, request)
                }.isSuccess
                if (!requested) return@withContext null
                withTimeoutOrNull(20_000L) { result.await() }.usableOriginalImagePath()
                    ?: media.originalImagePath.usableOriginalImagePath()
            } finally {
                unregisterKernelMsgListener(service, listenerClass, listener)
            }
        }

    fun findHostRuntime(waitRuntime: Boolean): Any? {
        val mobileQQClass = classLoader.findOptionalClass(MOBILE_QQ_CLASS) ?: return null
        val mobileQQ = mobileQQClass.getDeclaredField("sMobileQQ")
            .apply { isAccessible = true }
            .get(null) ?: return null
        val method = if (waitRuntime) "waitAppRuntime" else "peekAppRuntime"
        return mobileQQ.invokeNoArg(method)
    }

    fun sendImage(peer: AioPeer, path: String): Boolean {
        val normalizedPath = path.trim()
            .removePrefix("file://")
            .takeIf { it.isNotBlank() }
            ?: return false
        if (!File(normalizedPath).isFile) return false
        return runCatching {
            val element = createHostImageElement(normalizedPath) ?: return@runCatching false
            sendHostElements(peer, java.util.ArrayList<Any>(1).apply { add(element) })
        }.getOrDefault(false)
    }

    fun startAvCall(fragment: Any?, peer: AioPeer, isVideo: Boolean): Boolean {
        if (fragment == null || !fragmentClass.isInstance(fragment)) return false
        if (peer.chatType != SINGLE_CHAT_TYPE) return false
        return runCatching {
            val qavFacadeClass = classLoader.findOptionalClass(I_WATCH_QAV_FACADE_CLASS)
                ?: return@runCatching false
            val qavFacade = findQRouteApi(qavFacadeClass) ?: return@runCatching false
            val context = fragment.invokeNoArg("requireContext") ?: return@runCatching false
            val parentFragment = fragment.invokeNoArg("requireParentFragment")
                ?: return@runCatching false
            val method = qavFacade.javaClass.methods.firstOrNull { candidate ->
                candidate.name == "goToAVScene" && candidate.parameterTypes.size == 6
            } ?: return@runCatching false
            method.invoke(
                qavFacade,
                context,
                parentFragment,
                peer.chatUin.takeIf { it > 0L }?.toString().orEmpty(),
                peer.peerId,
                peer.chatNick.orEmpty(),
                isVideo
            )
            true
        }.getOrDefault(false)
    }

    fun tryOpenIme(root: View?, inputBarController: Any?): Boolean {
        if (clickInputBarView(inputBarController, inputBarImeContentField, "f")) {
            return true
        }
        return root?.findHostActionView("输入", "键盘", "keyboard", "ime")?.performClick() == true
    }

    fun trySendText(root: View?, listVb: Any?, inputBarController: Any?, text: String): Boolean {
        if (sendTextWithHostVm(listVb, text)) {
            root?.clearHostDraftText()
            return true
        }
        val editText = root?.findFirstEditText()
        if (editText != null) {
            editText.requestFocus()
            editText.setText(text)
            editText.setSelection(editText.text?.length ?: 0)
        }
        val sendView = root?.findHostActionView("发送", "send")
        if (sendView?.performClick() == true) {
            root.clearHostDraftText()
            return true
        }
        return false
    }

    private fun clickInputBarView(
        inputBarController: Any?,
        viewField: Field?,
        functionFieldName: String
    ): Boolean {
        if (inputBarController == null) return false
        val actionView = viewField?.get(inputBarController) as? View
        if (actionView?.performClick() == true) {
            return true
        }
        return inputBarController.findFieldValue(functionFieldName).invokeFunction0()
    }

    private fun sendTextWithHostVm(listVb: Any?, text: String): Boolean {
        if (!isWatchAioListVb(listVb) || text.isBlank()) return false
        val hostVm = listVb?.findHostWatchAioListVm()
            ?: return false
        val elements = imeTextToElementsMethod
            ?.invoke(imeTextUtilCompanion, text) as? java.util.ArrayList<*>
            ?: return false
        if (elements.isEmpty()) return false
        watchAioListVmSendElementsMethod?.invoke(hostVm, elements) ?: return false
        return true
    }

    private fun createHostImageElement(path: String): Any? {
        return runCatching {
            val msgUtilClass = classLoader.findOptionalClass(MSG_UTIL_CLASS) ?: return@runCatching null
            val msgUtil = msgUtilClass.getDeclaredField("a")
                .apply { isAccessible = true }
                .get(null)
                ?: return@runCatching null
            msgUtilClass.getDeclaredMethod(
                "a",
                String::class.java,
                Integer.TYPE,
                String::class.java
            ).apply { isAccessible = true }
                .invoke(msgUtil, path, HOST_IMAGE_SUB_TYPE, null)
        }.getOrNull()
    }

    private fun sendHostElements(peer: AioPeer, elements: java.util.ArrayList<Any>): Boolean {
        if (elements.isEmpty()) return false
        val msgServiceApiClass = classLoader.findOptionalClass(HOST_MSG_SERVICE_API_CLASS) ?: return false
        val msgService = findQRouteApi(msgServiceApiClass) ?: return false
        val contactClass = classLoader.findOptionalClass(HOST_CONTACT_CLASS) ?: return false
        val contact = contactClass.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
        contactClass.setIntFieldIfPresent(contact, "chatType", peer.chatType)
        contactClass.setObjectFieldIfPresent(contact, "peerUid", peer.peerId)
        val sendMsgMethod = msgService.javaClass.methods.firstOrNull { method ->
            method.name == "sendMsg" && method.parameterTypes.size == 4
        } ?: return false
        sendMsgMethod.invoke(msgService, contact, 0L, elements, null)
        return true
    }

    private fun findQRouteApi(apiClass: Class<*>): Any? {
        val qRouteClass = classLoader.findOptionalClass(Q_ROUTE_CLASS) ?: return null
        val apiMethod = qRouteClass.methods.firstOrNull { method ->
            method.name == "api" &&
                method.parameterTypes.size == 1 &&
                method.parameterTypes[0] == Class::class.java
        } ?: return null
        return apiMethod.invoke(null, apiClass)
    }

    fun sendPai(peer: AioPeer, targetUin: Long): Boolean {
        if (peer.chatType !in SUPPORTED_PAI_CHAT_TYPES) {
            showHostToast("拍一拍失败: 当前会话类型不支持")
            return false
        }
        if (targetUin <= 0L) {
            showHostToast("拍一拍失败: 目标 QQ 号无效")
            return false
        }
        val body = buildPaiPacketBody(peer, targetUin) ?: run {
            showHostToast("拍一拍失败: 包体构造失败")
            return false
        }
        val sent = sendSsoPacket(
            cmd = HOST_PAI_CMD,
            body = body,
            onComplete = { success, _ ->
                if (success) {
                    showHostToast("拍一拍已发送")
                } else {
                    showHostToast("拍一拍失败: 宿主发包返回失败")
                }
            }
        )
        if (!sent) {
            showHostToast("拍一拍失败: 发包启动失败")
        }
        return sent
    }

    private fun buildPaiPacketBody(peer: AioPeer, targetUin: Long): ByteArray? {
        val peerUin = peer.chatUin.takeIf { it > 0L } ?: peer.peerId.toLongOrNull() ?: return null
        val extNode = HostProtoNode().apply {
            put(1, targetUin)
            when (peer.chatType) {
                SINGLE_CHAT_TYPE -> put(5, peerUin)
                GROUP_CHAT_TYPE -> put(2, peerUin)
            }
            put(6, 0)
        }
        val body = HostProtoNode().apply {
            put(1, HOST_PAI_OIDB)
            put(2, 1)
            put(3, 0)
            put(4, extNode)
            put(6, HOST_PAI_CLIENT_VERSION)
        }
        Log.d(
            "QQRevived.PaiSend",
            "build body chatType=${peer.chatType} peerUin=$peerUin targetUin=$targetUin json=${body.toJson()}"
        )
        return body.encode()
    }

    private fun Any.findHostWatchAioListVm(): Any? {
        val vmClass = watchAioListVmClass ?: return null
        findFieldValue("b")?.takeIf { vmClass.isInstance(it) }?.let { return it }
        findFieldValue("E")?.findFieldValue("b")?.takeIf { vmClass.isInstance(it) }?.let {
            return it
        }
        return null
    }

    private fun parseElements(msgRecord: Any, groupCode: Long?): ParsedMessage {
        val elements = elementsGetter.invoke(msgRecord) as? Iterable<*> ?: return ParsedMessage()
        val textParts = mutableListOf<String>()
        val copyText = StringBuilder()
        var media: AioMediaSpec? = null
        var renderKind = AioMessageKind.Unsupported
        var rawKind = AioMessageKind.Unsupported
        var forwardPreview: AioForwardPreview? = null
        var arkPreview: AioArkPreview? = null
        var walletPreview: AioWalletPreview? = null
        var replyPreview: AioReplyPreview? = null
        var hasTip = false

        elements.filterNotNull().forEach { element ->
            if (rawKind == AioMessageKind.Unsupported) {
                rawKind = AioMessageKind.fromElementType(elementTypeGetter.invokeInt(element))
            }
            textElementGetter.invokeAny(element)?.let { textElement ->
                val content = textContentGetter.invokeString(textElement).orEmpty()
                copyText.append(content)
                if (content.isNotBlank()) textParts.add(content)
            }
            if (replyPreview == null) {
                replyPreview = replyElementGetter?.invokeAny(element)?.let { parseReplyPreview(it, groupCode) }
            }
            arkElementGetter.invokeAny(element)?.let { ark ->
                val preview = parseArkPreview(ark)
                arkPreview = preview
                preview.title.takeIf { it.isNotBlank() }?.let(textParts::add)
                preview.desc.takeIf { it.isNotBlank() }?.let(textParts::add)
                renderKind = AioMessageKind.ArkStruct
            }
            multiForwardElementGetter.invokeAny(element)?.let { multiForward ->
                val preview = parseMultiForwardPreview(multiForward)
                forwardPreview = preview
                preview.items.takeIf { it.isNotEmpty() }?.let(textParts::addAll)
                renderKind = AioMessageKind.MultiMsgForward
            }
            walletElementGetter.invokeAny(element)?.let { wallet ->
                val preview = parseWalletElement(wallet)
                walletPreview = preview
                preview.title.takeIf { it.isNotBlank() }?.let(textParts::add)
                preview.desc.takeIf { it.isNotBlank() }?.let(textParts::add)
                renderKind = AioMessageKind.Wallet
            }
            avRecordElementGetter.invokeAny(element)?.let { avRecord ->
                parseAvRecordText(avRecord).takeIf { it.isNotBlank() }?.let(textParts::add)
                renderKind = AioMessageKind.Call
            }
            if (media == null) {
                videoElementGetter.invokeAny(element)?.let { video ->
                    media = parseVideo(video)
                    renderKind = AioMessageKind.Video
                }
            }
            if (media == null) {
                picElementGetter.invokeAny(element)?.let { pic ->
                    media = parsePic(element, pic)
                    renderKind = AioMessageKind.Image
                }
            }
            if (media == null) {
                pttElementGetter.invokeAny(element)?.let { ptt ->
                    media = parsePtt(ptt)
                    pttTextGetter?.invokeString(ptt)?.takeIf { it.isNotBlank() }
                        ?.let(textParts::add)
                    renderKind = AioMessageKind.Voice
                }
            }
            if (media == null) {
                fileElementGetter.invokeAny(element)?.let { file ->
                    media = parseFile(file)
                    renderKind = AioMessageKind.File
                }
            }
            if (grayTipElementGetter.invokeAny(element) != null) {
                hasTip = true
            }
        }

        if (renderKind == AioMessageKind.Unsupported) {
            val mergedText = textParts.joinToString("")
            renderKind = when {
                rawKind == AioMessageKind.Wallet -> AioMessageKind.Wallet
                looksLikeWalletFallback(mergedText) -> AioMessageKind.Wallet
                textParts.isNotEmpty() -> AioMessageKind.Text
                replyPreview != null -> AioMessageKind.Reply
                hasTip -> AioMessageKind.Tip
                else -> AioMessageKind.Unsupported
            }
        }
        val mergedText = textParts.joinToString("")
        if (renderKind == AioMessageKind.Text &&
            (rawKind == AioMessageKind.Wallet || looksLikeWalletFallback(mergedText))
        ) {
            renderKind = AioMessageKind.Wallet
        }
        if (renderKind == AioMessageKind.Wallet) {
            walletPreview = parseWalletPreview(mergedText)
        }
        return ParsedMessage(
            renderKind = renderKind,
            rawKind = rawKind,
            text = mergedText,
            copyText = copyText.toString().takeIf(String::isNotBlank),
            media = media,
            forwardPreview = forwardPreview,
            arkPreview = arkPreview,
            walletPreview = walletPreview,
            replyPreview = replyPreview
        )
    }

    private fun parseReplyPreview(reply: Any, groupCode: Long?): AioReplyPreview {
        val senderUid = (reply.findFieldValue("senderUidStr") as? String).orEmpty().trim()
        val senderUin = (reply.findFieldValue("senderUid") as? Long) ?: 0L
        val senderName = (reply.findFieldValue("anonymousNickName") as? String)?.trim()
            ?.takeIf(String::isNotBlank)
            ?: readMemberInfoDisplayName(AioRuntimeStore.findMemberInfo(groupCode, senderUid)).orEmpty()
        val hostText = (reply.findFieldValue("sourceMsgText") as? String).orEmpty().trim()
        val elements = (reply.findFieldValue("sourceMsgTextElems") as? Iterable<*>)
            ?.filterNotNull().orEmpty()
        val elementSummary = elements.joinToString("") { element ->
            when {
                element.findFieldValue("picElem") != null -> "[图片]"
                element.findFieldValue("faceElem") != null -> "[表情]"
                else -> (element.findFieldValue("textElemContent") as? String).orEmpty()
            }
        }.trim()
        val hasPicture = reply.findFieldValue("sourceMsgIsIncPic") == true || "[图片]" in elementSummary
        val summary = hostText.ifBlank { elementSummary }
        val sourceId = (reply.findFieldValue("sourceMsgIdInRecords") as? Long)?.takeIf { it != 0L }
            ?: (reply.findFieldValue("replayMsgId") as? Long) ?: 0L
        return AioReplyPreview(
            sourceMessageId = sourceId,
            sourceSequence = (reply.findFieldValue("replayMsgSeq") as? Long) ?: 0L,
            senderUid = senderUid,
            senderUin = senderUin,
            senderName = senderName,
            summary = if (hasPicture && "[图片]" !in summary) "$summary[图片]" else summary
        )
    }

    private fun parseWalletPreview(text: String): AioWalletPreview {
        val brief = text.trim()
        val normalized = brief.removePrefix("[QQ红包]").trim()
        val title = when {
            normalized.isBlank() -> "QQ红包"
            normalized.contains("请使用新版手机QQ") || normalized.contains("查收红包") -> "QQ红包"
            else -> normalized.lineSequence().firstOrNull().orEmpty().ifBlank { "QQ红包" }
        }
        val desc = when {
            normalized.isBlank() -> "点击查看红包"
            normalized.contains("请使用新版手机QQ") || normalized.contains("查收红包") -> normalized
            normalized == title -> "赶紧点击拆开吧"
            else -> normalized
        }
        val redId = RED_PACKET_ID_REGEX.find(brief)?.groupValues?.getOrNull(1).orEmpty()
        return AioWalletPreview(
            title = title,
            desc = desc,
            brief = brief,
            redId = redId
        )
    }

    private fun parseWalletElement(wallet: Any): AioWalletPreview {
        val receiver = wallet.findFieldValue("receiver") ?: wallet.findFieldValue("sender") ?: wallet
        val title = receiver.findFieldValue("title")?.toString().orEmpty()
        val subTitle = receiver.findFieldValue("subTitle")?.toString().orEmpty()
        val content = receiver.findFieldValue("content")?.toString().orEmpty()
        val notice = receiver.findFieldValue("notice")?.toString().orEmpty()
        val nativeAndroid = receiver.findFieldValue("nativeAndroid")?.toString().orEmpty()
        val billNo = wallet.findFieldValue("billNo")?.toString().orEmpty()
        val redId = billNo.ifBlank {
            nativeAndroid.takeIf { it.startsWith("red?id=") }?.removePrefix("red?id=").orEmpty()
        }
        return AioWalletPreview(
            title = title.ifBlank { "QQ红包" },
            desc = subTitle.ifBlank { notice.removePrefix("[QQ红包]").trim() },
            sourceName = content.ifBlank { "QQ红包" },
            brief = notice.ifBlank { nativeAndroid },
            redId = redId,
            authKey = wallet.findFieldValue("authkey")?.toString().orEmpty(),
            nativeUrl = nativeAndroid,
            channel = (wallet.findFieldValue("redChannel") as? Number)?.toInt() ?: 0,
            sessionType = (wallet.findFieldValue("sessiontype") as? Number)?.toInt() ?: 0,
            walletMsgType = (wallet.findFieldValue("msgType") as? Number)?.toInt() ?: 0,
            redType = (wallet.findFieldValue("redType") as? Number)?.toInt() ?: 0,
            grabState = (wallet.findFieldValue("grabState") as? Number)?.toInt() ?: 0
        )
    }

    fun clickWalletMessage(peer: AioPeer, message: AioMessage): Boolean {
        Log.d(
            "QQRevived.WalletGrab",
            "wallet click blocked msgId=${message.msgId} peer=${peer.peerId} preview=${message.walletPreview != null}"
        )
        showWalletToast("当前版本仅支持查看红包，暂不可领取")
        return true
    }

    fun sendCustomPbMessage(peer: AioPeer, json: String): Boolean {
        val body = buildCustomPbSendMsgBody(peer, json)
        if (body == null) {
            showWalletToast("Pb JSON 无效或当前会话不支持")
            return false
        }
        val sent = sendSsoPacket(
            cmd = "MessageSvc.PbSendMsg",
            body = body,
            onComplete = { success, response ->
                if (success) {
                    Log.d(
                        "QQRevived.PbSendMsg",
                        "custom element sent peer=${peer.peerId} chatType=${peer.chatType} rsp=${response?.size ?: 0}"
                    )
                    showWalletToast("PbSendMsg 发包成功")
                } else {
                    Log.w(
                        "QQRevived.PbSendMsg",
                        "custom element send failed peer=${peer.peerId} chatType=${peer.chatType}"
                    )
                    showWalletToast("PbSendMsg 发包失败")
                }
            }
        )
        if (!sent) {
            showWalletToast("PbSendMsg 发包启动失败")
        }
        return sent
    }

    private fun buildCustomPbSendMsgBody(peer: AioPeer, json: String): ByteArray? {
        val routeNode = HostProtoNode().apply {
            when (peer.chatType) {
                SINGLE_CHAT_TYPE -> {
                    val peerUid = peer.peerId.takeIf { it.isNotBlank() } ?: return null
                    put(1, HostProtoNode().apply {
                        put(2, peerUid)
                    })
                }

                GROUP_CHAT_TYPE -> {
                    val peerUin = peer.chatUin.takeIf { it > 0L } ?: return null
                    put(2, HostProtoNode().apply {
                        put(1, peerUin)
                    })
                }

                else -> return null
            }
        }
        val customElement = parseProtoJsonNode(json) ?: return null
        val sendOptionNode = HostProtoNode().apply {
            put(1, 1L)
            put(2, 0L)
            put(3, 0L)
        }
        val msgContentNode = HostProtoNode().apply {
            put(2, customElement)
        }
        val msgNode = HostProtoNode().apply {
            put(1, msgContentNode)
        }
        val body = HostProtoNode().apply {
            put(1, routeNode)
            put(2, sendOptionNode)
            put(3, msgNode)
            put(4, Random.nextInt(1, Int.MAX_VALUE).toLong())
            put(5, Random.nextInt(1, Int.MAX_VALUE).toLong())
        }
        Log.d(
            "QQRevived.PbSendMsg",
            "build body peer=${peer.peerId} chatType=${peer.chatType} json=${body.toJson()}"
        )
        return body.encode()
    }

    private fun parseProtoJsonNode(json: String): HostProtoNode? {
        val trimmed = json.trim()
        if (trimmed.isBlank()) return null
        val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
        return root.toHostProtoNode()
    }

    private fun JSONObject.toHostProtoNode(): HostProtoNode {
        val node = HostProtoNode()
        keys().forEach { key ->
            val field = key.toIntOrNull() ?: return@forEach
            when (val value = opt(key)) {
                is JSONArray -> {
                    for (index in 0 until value.length()) {
                        value.opt(index)?.let { item ->
                            convertJsonValue(item)?.let { node.put(field, it) }
                        }
                    }
                }

                else -> {
                    convertJsonValue(value)?.let { node.put(field, it) }
                }
            }
        }
        return node
    }

    private fun convertJsonValue(value: Any?): Any? {
        return when (value) {
            null,
            JSONObject.NULL -> null
            is JSONObject -> value.toHostProtoNode()
            is JSONArray -> {
                val listNode = HostProtoNode()
                for (index in 0 until value.length()) {
                    val child = convertJsonValue(value.opt(index)) ?: continue
                    listNode.put(index + 1, child)
                }
                listNode
            }

            is Int -> value
            is Long -> value
            is Number -> {
                val longValue = value.toLong()
                if (longValue in Int.MIN_VALUE..Int.MAX_VALUE) longValue.toInt() else longValue
            }

            is Boolean -> if (value) 1 else 0
            is String -> value
            else -> value.toString()
        }
    }

    private fun sendSsoPacket(
        cmd: String,
        body: ByteArray,
        onComplete: ((Boolean, ByteArray?) -> Unit)? = null
    ): Boolean {
        return runCatching {
            val runtime = findAppRuntime(waitRuntime = true) ?: return@runCatching false
            val mobileQQClass = classLoader.findOptionalClass(MOBILE_QQ_CLASS) ?: return@runCatching false
            val mobileQQ = mobileQQClass.getDeclaredField("sMobileQQ")
                .apply { isAccessible = true }
                .get(null) as? Context ?: return@runCatching false
            val currentUin = findCurrentUin(runtime) ?: return@runCatching false
            val newIntentClass = classLoader.findOptionalClass(NEW_INTENT_CLASS) ?: return@runCatching false
            val servletClass = classLoader.findOptionalClass(SSO_EASY_SERVLET_CLASS) ?: return@runCatching false
            val toServiceMsgClass = classLoader.findOptionalClass(TO_SERVICE_MSG_CLASS) ?: return@runCatching false
            val fromServiceMsgClass = classLoader.findOptionalClass(FROM_SERVICE_MSG_CLASS) ?: return@runCatching false

            val intent = newIntentClass.getDeclaredConstructor(Context::class.java, Class::class.java)
                .apply { isAccessible = true }
                .newInstance(mobileQQ, servletClass)
            val toServiceMsg = toServiceMsgClass.constructors.firstOrNull { constructor ->
                constructor.parameterTypes.contentEquals(
                    arrayOf(String::class.java, String::class.java, String::class.java)
                )
            }?.apply { isAccessible = true }
                ?.newInstance("mobileqq.service", currentUin, cmd)
                ?: return@runCatching false

            toServiceMsgClass.methods.firstOrNull { method ->
                method.name == "putWupBuffer" &&
                    method.parameterTypes.contentEquals(arrayOf(ByteArray::class.java))
            }?.invoke(toServiceMsg, HostProtoNode.wrapPacket(body))

            val setObserver = intent.javaClass.methods.firstOrNull { method ->
                method.name == "setObserver" && method.parameterTypes.size == 1
            } ?: return@runCatching false
            val observerType = setObserver.parameterTypes[0]
            if (!observerType.isInterface) return@runCatching false
            val observer = Proxy.newProxyInstance(
                classLoader,
                arrayOf(observerType)
            ) { _, method, args ->
                if (args != null && args.size >= 3) {
                    val success = args.getOrNull(1) as? Boolean ?: false
                    val bundle = args.getOrNull(2) as? Bundle
                    val response = if (success && bundle != null) {
                        val fromServiceMsg = BundleCompat.getParcelable(
                            bundle,
                            FROM_SERVICE_MSG_EXTRA,
                            fromServiceMsgClass
                        )
                        fromServiceMsg?.javaClass?.methods?.firstOrNull { inner ->
                            inner.name == "getWupBuffer" && inner.parameterTypes.isEmpty()
                        }?.invoke(fromServiceMsg) as? ByteArray
                    } else {
                        null
                    }
                    onComplete?.invoke(success, response)
                }
                defaultInvocationReturn(method.returnType)
            }
            setObserver.invoke(intent, observer)
            intent.javaClass.methods.firstOrNull { method ->
                method.name == "putExtra" &&
                    method.parameterTypes.size == 2 &&
                    method.parameterTypes[0] == String::class.java &&
                    method.parameterTypes[1].isAssignableFrom(toServiceMsg.javaClass)
            }?.invoke(intent, TO_SERVICE_MSG_EXTRA, toServiceMsg)

            runtime.javaClass.methods.firstOrNull { method ->
                method.name == "startServlet" &&
                    method.parameterTypes.size == 1 &&
                    method.parameterTypes[0].isAssignableFrom(intent.javaClass)
            }?.invoke(runtime, intent)
            true
        }.getOrElse {
            Log.w("QQRevived.PbSendMsg", "sendSsoPacket failed cmd=$cmd", it)
            false
        }
    }

    private fun findAppRuntime(waitRuntime: Boolean): Any? {
        val mobileQQClass = classLoader.findOptionalClass(MOBILE_QQ_CLASS) ?: return null
        val mobileQQ = mobileQQClass.getDeclaredField("sMobileQQ")
            .apply { isAccessible = true }
            .get(null) ?: return null
        val methodName = if (waitRuntime) "waitAppRuntime" else "peekAppRuntime"
        return mobileQQ.javaClass.methods.firstOrNull { method ->
            method.name == methodName && method.parameterTypes.isEmpty()
        }?.invoke(mobileQQ)
    }

    private fun findCurrentUin(runtime: Any): String? {
        return runtime.javaClass.methods.firstNotNullOfOrNull { method ->
            if (method.parameterTypes.isNotEmpty()) return@firstNotNullOfOrNull null
            when (method.name) {
                "getCurrentUin",
                "getAccount",
                "getCurrentAccountUin" -> {
                    runCatching {
                        method.invoke(runtime)?.toString()?.takeIf { it.isNotBlank() }
                    }.getOrNull()
                }

                else -> null
            }
        }
    }

    private fun showWalletToast(text: String) {
        val runtime = findAppRuntime(waitRuntime = false)
        val context = runtime?.javaClass?.methods?.firstOrNull { method ->
            method.name == "getApplication" && method.parameterTypes.isEmpty()
        }?.invoke(runtime) as? Context
        val safeContext = context ?: return
        AioRuntimeStore.mainHandler.post {
            Toast.makeText(safeContext, text, Toast.LENGTH_SHORT).show()
        }
    }

    fun showHostToast(text: String) {
        showWalletToast(text)
    }

    private fun looksNumericOnly(text: String): Boolean {
        if (text.isBlank()) return false
        return text.all { it.isDigit() }
    }

    private fun normalizeMessageEpochSeconds(value: Long): Long {
        return if (value > 100_000_000_000L) value / 1000L else value
    }

    private fun shouldDebugWallet(rawKind: AioMessageKind, text: String): Boolean {
        return rawKind == AioMessageKind.Wallet ||
            looksLikeWalletFallback(text) ||
            text.contains("[QQ红包]") ||
            text.contains("查收红包") ||
            text.contains("红包")
    }

    private fun looksLikeWalletFallback(text: String): Boolean {
        if (text.isBlank()) return false
        return text.contains("[QQ红包]") ||
            text.contains("查收红包") ||
            text.contains("点击拆开") ||
            text.contains("恭喜发财")
    }

    private fun debugLogWalletRecord(msgRecord: Any) {
        runCatching {
            val lines = mutableListOf<String>()
            lines += "msgRecordClass=${msgRecord.javaClass.name}"
            msgRecord.javaClass.declaredFields.forEach { field ->
                runCatching {
                    field.isAccessible = true
                    lines += "field ${field.name}: ${summarizeWalletValue(field.get(msgRecord))}"
                }
            }
            msgRecord.javaClass.methods
                .filter { method ->
                    method.parameterTypes.isEmpty() &&
                        WALLET_DEBUG_METHOD_KEYWORDS.any { keyword ->
                            method.name.contains(keyword, ignoreCase = true)
                        }
                }
                .distinctBy { it.name }
                .forEach { method ->
                    runCatching {
                        method.isAccessible = true
                        val value = method.invoke(msgRecord)
                        lines += "method ${method.name}(): ${summarizeWalletValue(value)}"
                    }
                }

            val elements = elementsGetter.invoke(msgRecord) as? Iterable<*>
            elements?.filterNotNull()?.forEachIndexed { index, element ->
                lines += "element[$index] class=${element.javaClass.name} type=${
                    runCatching { elementTypeGetter.invokeInt(element) }.getOrDefault(-1)
                }"
                element.javaClass.declaredFields.forEach { field ->
                    runCatching {
                        field.isAccessible = true
                        lines += "element[$index].field ${field.name}: ${
                            summarizeWalletValue(field.get(element))
                        }"
                    }
                }
                element.javaClass.methods
                    .filter { it.parameterTypes.isEmpty() && it.declaringClass != Object::class.java }
                    .sortedBy { it.name }
                    .forEach { method ->
                        runCatching {
                            method.isAccessible = true
                            val value = method.invoke(element)
                            lines += "element[$index].method ${method.name}(): ${summarizeWalletValue(value)}"
                            if (value != null && shouldInspectWalletNestedValue(value)) {
                                value.javaClass.declaredFields.forEach { nestedField ->
                                    runCatching {
                                        nestedField.isAccessible = true
                                        lines += "element[$index].${method.name}.${nestedField.name}: ${
                                            summarizeWalletValue(nestedField.get(value))
                                        }"
                                    }
                                }
                            }
                        }
                    }
            }

            val msgAttrsField = runCatching {
                msgRecord.javaClass.getDeclaredField("msgAttrs").apply { isAccessible = true }
            }.getOrNull()
            inspectWalletObject(
                name = "msgAttrs",
                value = msgAttrsField?.get(msgRecord),
                lines = lines,
                depth = 0,
                maxDepth = 3,
                visited = IdentityHashMap()
            )
            Log.d("QQRevived.WalletProbe", lines.joinToString("\n"))
        }
    }

    private fun summarizeWalletValue(value: Any?): String {
        if (value == null) return "null"
        return when (value) {
            is String -> value.take(300)
            is ByteArray -> "ByteArray(size=${value.size}, hex=${value.take(48).joinToString("") { "%02x".format(it) }})"
            is Iterable<*> -> buildString {
                append(value.javaClass.name)
                append("(size~")
                append(value.count())
                append(')')
            }
            else -> {
                val text = value.toString()
                if (text.length > 300) {
                    "${value.javaClass.name}(${text.take(300)}...)"
                } else {
                    "${value.javaClass.name}($text)"
                }
            }
        }
    }

    private fun shouldInspectWalletNestedValue(value: Any): Boolean {
        return value !is String &&
            value !is Number &&
            value !is Boolean &&
            value !is Enum<*> &&
            value !is ByteArray &&
            !value.javaClass.isPrimitive
    }

    private fun inspectWalletObject(
        name: String,
        value: Any?,
        lines: MutableList<String>,
        depth: Int,
        maxDepth: Int,
        visited: IdentityHashMap<Any, Boolean>
    ) {
        lines.add("$name: ${summarizeWalletValue(value)}")
        if (value == null || depth >= maxDepth || !shouldInspectWalletNestedValue(value)) return
        if (visited.put(value, true) != null) return

        when (value) {
            is Map<*, *> -> {
                value.entries.take(8).forEachIndexed { index, entry ->
                    inspectWalletObject(
                        name = "$name.entry[$index].key",
                        value = entry.key,
                        lines = lines,
                        depth = depth + 1,
                        maxDepth = maxDepth,
                        visited = visited
                    )
                    inspectWalletObject(
                        name = "$name.entry[$index].value",
                        value = entry.value,
                        lines = lines,
                        depth = depth + 1,
                        maxDepth = maxDepth,
                        visited = visited
                    )
                }
                return
            }

            is Iterable<*> -> {
                value.take(8).forEachIndexed { index, item ->
                    inspectWalletObject(
                        name = "$name[$index]",
                        value = item,
                        lines = lines,
                        depth = depth + 1,
                        maxDepth = maxDepth,
                        visited = visited
                    )
                }
                return
            }
        }

        value.javaClass.declaredFields.take(20).forEach { field ->
            runCatching {
                field.isAccessible = true
                inspectWalletObject(
                    name = "$name.${field.name}",
                    value = field.get(value),
                    lines = lines,
                    depth = depth + 1,
                    maxDepth = maxDepth,
                    visited = visited
                )
            }
        }
    }

    private fun parseArkPreview(ark: Any): AioArkPreview {
        val bytesData = arkBytesDataGetter.invokeString(ark).orEmpty()
        val linkInfo = arkLinkInfoGetter.invokeAny(ark)
        val linkTitle = linkInfo?.let(linkInfoTitleGetter::invokeString).orEmpty()
        val linkIcon = linkInfo?.let(linkInfoIconGetter::invokeString).orEmpty()
        val linkDesc = linkInfo?.let(linkInfoDescGetter::invokeString).orEmpty()
        val jsonPreview = parseArkJsonPreview(bytesData)
        val title = linkTitle.ifBlank { jsonPreview.title }
        val icon = linkIcon.ifBlank { jsonPreview.icon }
        val desc = linkDesc.ifBlank { jsonPreview.desc }
        val preview = jsonPreview.preview
        val sourceName = jsonPreview.sourceName
        val subType = arkSubElementTypeGetter.invokeInt(ark)
        if (title.isNotBlank() || desc.isNotBlank() || bytesData.isNotBlank()) {
            Log.d(
                "QQRevived.ArkStruct",
                "subType=$subType title=$title desc=$desc icon=$icon preview=$preview sourceName=$sourceName bytesData=$bytesData"
            )
        }
        return AioArkPreview(
            title = title,
            desc = desc,
            icon = icon,
            preview = preview,
            sourceName = sourceName,
            subType = subType,
            rawBytesData = bytesData
        )
    }

    private fun parseArkJsonPreview(bytesData: String): AioArkPreview {
        if (bytesData.isBlank()) return AioArkPreview()
        return runCatching {
            val root = JSONObject(bytesData)
            val meta = root.optJSONObject("meta")
            val detail = meta
                ?.keys()
                ?.asSequence()
                ?.mapNotNull(meta::optJSONObject)
                ?.firstOrNull()

            val title = detail?.optString("title").orEmpty()
                .ifBlank { root.optString("prompt").orEmpty() }
            val desc = detail?.optString("desc").orEmpty()
                .ifBlank { root.optString("desc").orEmpty() }
                .ifBlank { root.optString("prompt").orEmpty() }
            val icon = detail?.optString("icon").orEmpty()
            val preview = detail?.optString("preview").orEmpty()
            val sourceName = root.optString("sourceName").orEmpty()
                .ifBlank {
                    when (root.optString("app")) {
                        "com.tencent.miniapp_01" -> "QQ小程序"
                        else -> ""
                    }
                }

            AioArkPreview(
                title = title,
                desc = desc,
                icon = icon,
                preview = preview,
                sourceName = sourceName,
                rawBytesData = bytesData
            )
        }.getOrDefault(AioArkPreview(rawBytesData = bytesData))
    }

    private fun parseMultiForwardPreview(multiForward: Any): AioForwardPreview {
        val xmlContent = multiForwardXmlContentGetter.invokeString(multiForward).orEmpty()
        if (xmlContent.isNotBlank()) {
            Log.d("QQRevived.MultiForwardXml", xmlContent)
        }
        val fileName = multiForwardFileNameGetter.invokeString(multiForward)?.trim().orEmpty()
        val titles = MULTI_FORWARD_TITLE_REGEX.findAll(xmlContent)
            .mapNotNull { sanitizeXmlText(it.groupValues[1]).takeIf(String::isNotBlank) }
            .toList()
        val summary = MULTI_FORWARD_SUMMARY_REGEX.find(xmlContent)
            ?.groupValues
            ?.getOrNull(1)
            ?.let(::sanitizeXmlText)
            .orEmpty()
        val header = titles.firstOrNull()
            ?: fileName.takeIf { it.isNotBlank() }
            ?: "合并转发"
        val items = titles.drop(1)
        val count = MULTI_FORWARD_TSUM_REGEX.find(xmlContent)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: summary.takeIf { it.isNotBlank() }?.let(::extractForwardCount)
            ?: 0
        val footerText = summary.ifBlank {
            count.takeIf { it > 0 }?.let { "查看${it}条转发消息" } ?: "合并转发"
        }
        return AioForwardPreview(
            header = header,
            items = items,
            count = count,
            footer = footerText,
            rawXml = xmlContent
        )
    }

    private fun sanitizeXmlText(value: String): String {
        return value
            .replace("<![CDATA[", "")
            .replace("]]>", "")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    private fun extractForwardCount(text: String): Int {
        return FORWARD_COUNT_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    private fun parsePic(element: Any, pic: Any): AioMediaSpec {
        val sourcePath = bestMediaCandidatePath(
            watchPicOriginPathMethod?.invokeStringOrNull(null, pic),
            picSourcePathGetter.invokeString(pic)
        )
        val thumbPath = bestMediaCandidatePath(
            watchPicThumbPathMethod?.invokeStringOrNull(null, pic, PIC_THUMB_SIZE_LARGE),
            watchPicThumbPathMethod?.invokeStringOrNull(null, pic, PIC_THUMB_SIZE_AUTO),
            watchPicThumbPathMethod?.invokeStringOrNull(null, pic, PIC_THUMB_SIZE_SMALL),
            picThumbPathGetter.invokeMapPath(pic)
        )
        val originUrl = picOriginUrlGetter.invokeString(pic)?.takeIf { it.isNotBlank() }
        return AioMediaSpec(
            localPath = sourcePath,
            remoteUrl = normalizeRemoteUrl(originUrl),
            previewPath = bestMediaCandidatePath(thumbPath, sourcePath),
            playbackPath = sourcePath,
            width = picWidthGetter.invokeInt(pic),
            height = picHeightGetter.invokeInt(pic),
            fileName = picFileNameGetter.invokeString(pic),
            originalImagePath = sourcePath,
            isAnimatedImage = runCatching {
                watchPicIsAnimatedMethod?.invoke(null, pic) == true
            }.getOrDefault(false),
            imageElementId = (element.findFieldValue("elementId") as? Long) ?: 0L
        )
    }

    private fun parseAvRecordText(avRecord: Any): String {
        val detail = avRecordTextGetter.invokeString(avRecord)?.trim().orEmpty()
        val type = avRecordTypeGetter.invokeInt(avRecord)
        val kindLabel = if (type in VIDEO_AV_RECORD_TYPES) "视频通话" else "语音通话"
        if (detail.isBlank()) return kindLabel
        return if (detail.contains(kindLabel)) detail else "$kindLabel $detail"
    }

    private fun parseVideo(video: Any): AioMediaSpec {
        val thumbPath = bestMediaCandidatePath(videoThumbPathGetter.invokeMapPath(video))
        val filePath = videoFilePathGetter.invokeString(video)?.takeIf { it.isNotBlank() }
        return AioMediaSpec(
            localPath = bestMediaCandidatePath(filePath, thumbPath),
            previewPath = bestMediaCandidatePath(thumbPath, filePath),
            playbackPath = bestMediaCandidatePath(filePath, thumbPath),
            width = videoThumbWidthGetter.invokeInt(video),
            height = videoThumbHeightGetter.invokeInt(video),
            durationSeconds = videoFileTimeGetter.invokeInt(video),
            fileName = videoFileNameGetter.invokeString(video),
            fileSize = videoFileSizeGetter.invokeLong(video)
        )
    }

    private fun parsePtt(ptt: Any): AioMediaSpec {
        return AioMediaSpec(
            localPath = pttFilePathGetter?.invokeString(ptt),
            durationSeconds = pttDurationGetter.invokeInt(ptt)
        )
    }

    private fun parseFile(file: Any): AioMediaSpec {
        return AioMediaSpec(
            localPath = fileThumbGetter?.invokeString(file) ?: filePathGetter?.invokeString(file),
            durationSeconds = fileVideoDurationGetter?.invokeInt(file) ?: 0,
            fileName = fileNameGetter.invokeString(file),
            fileSize = fileSizeGetter.invokeLong(file)
        )
    }

    private fun senderAvatar(senderUid: String, senderUin: Long, fragment: Any?): AvatarSpec? {
        if (senderUid.isBlank() && senderUin <= 0L) return null
        return AvatarSpec(
            chatType = 1,
            uid = senderUid,
            uin = senderUin,
            fragmentRef = WeakReference(fragment)
        )
    }

    private fun preferredLocalPath(vararg values: String?): String? {
        return values
            .mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }
            .firstOrNull { path ->
                path.startsWith("content://") ||
                    path.startsWith("file://") ||
                    File(path).exists()
            }
    }

    private fun firstCandidatePath(vararg values: String?): String? {
        return values
            .mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }
            .firstOrNull()
    }

    private fun bestMediaCandidatePath(vararg values: String?): String? {
        val candidates = values
            .mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }
        return candidates.firstOrNull(::isUsableMediaCandidatePath)
            ?: candidates.firstOrNull()
    }

    private fun isUsableMediaCandidatePath(path: String): Boolean {
        return path.startsWith("content://") ||
            path.startsWith("file://") ||
            File(path).exists()
    }

    private fun normalizeRemoteUrl(value: String?): String? {
        val url = value?.trim()?.takeIf(String::isNotBlank) ?: return null
        return when {
            url.startsWith("http://", ignoreCase = true) ||
                url.startsWith("https://", ignoreCase = true) -> url
            url.startsWith("//") -> "https:$url"
            url.contains('.') && !url.startsWith("/") -> "https://$url"
            else -> url
        }
    }

    private fun readHostGrayTipText(data: Any, msgRecord: Any): String? {
        readGrayTipTextFromObject(data)?.let { return it }
        val elements = elementsGetter.invokeAny(msgRecord) as? Iterable<*> ?: return null
        return elements.firstNotNullOfOrNull { element ->
            val grayTip = element?.let(grayTipElementGetter::invokeAny) ?: return@firstNotNullOfOrNull null
            readGrayTipTextFromObject(grayTip)
        }
    }

    private fun readGrayTipTextFromObject(target: Any?): String? {
        if (target == null) return null
        readGrayTipTextFields(target)?.let { return it }

        listOf(
            "jsonGrayTipElement",
            "localGrayTipElement",
            "groupElement",
            "buddyElement",
            "revokeElement",
            "aioOpGrayTipElement",
            "xmlElement"
        ).forEach { fieldName ->
            readGrayTipTextFromObject(target.findFieldValue(fieldName))?.let { return it }
        }
        return null
    }

    private fun readGrayTipTextFields(target: Any): String? {
        listOf(
            "r",
            "grayTipText",
            "tipText",
            "recentAbstract",
            "msgSummary",
            "summary",
            "brief",
            "content",
            "text"
        ).forEach { fieldName ->
            (target.findFieldValue(fieldName) as? CharSequence)
                ?.toString()
                ?.takeIf { it.isNotBlank() }
                ?.let { return it }
        }

        listOf(
            "getRecentAbstract",
            "getGrayTipText",
            "getTipText",
            "getSummary",
            "getBrief",
            "getContent",
            "getText"
        ).forEach { methodName ->
            (target.invokeNoArg(methodName) as? CharSequence)
                ?.toString()
                ?.takeIf { it.isNotBlank() }
                ?.let { return it }
        }

        listOf("extraJson", "jsonStr").forEach { fieldName ->
            (target.findFieldValue(fieldName) as? CharSequence)
                ?.toString()
                ?.takeIf { it.isNotBlank() }
                ?.let { parseGrayTipJsonText(it) }
                ?.let { return it }
        }
        return null
    }

    private fun parseGrayTipJsonText(raw: String): String? {
        val text = raw.trim()
        if (text.isBlank()) return null
        if (!text.startsWith("{") && !text.startsWith("[")) return text
        return runCatching {
            when {
                text.startsWith("{") -> parseGrayTipJsonObject(JSONObject(text))
                text.startsWith("[") -> parseGrayTipJsonArray(JSONArray(text))
                else -> null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun parseGrayTipJsonObject(json: JSONObject): String? {
        listOf("recentAbstract", "grayTipText", "tipText", "summary", "brief", "content", "text")
            .forEach { key ->
                json.optString(key)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { return it }
            }

        val items = json.optJSONArray("items")
        if (items != null) {
            return parseGrayTipJsonArray(items)
        }
        return null
    }

    private fun parseGrayTipJsonArray(array: JSONArray): String? {
        val parts = buildList {
            for (index in 0 until array.length()) {
                when (val item = array.opt(index)) {
                    is JSONObject -> {
                        val type = item.optString("type")
                        val text = when (type) {
                            "qq" -> item.optString("nm")
                            "img" -> item.optString("alt")
                            else -> item.optString("txt")
                        }.takeIf { it.isNotBlank() }
                            ?: item.optString("text").takeIf { it.isNotBlank() }
                            ?: item.optString("content").takeIf { it.isNotBlank() }
                            ?: parseGrayTipJsonObject(item)
                        if (!text.isNullOrBlank()) add(text)
                    }

                    is JSONArray -> parseGrayTipJsonArray(item)?.let(::add)
                    is String -> item.takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }
        return parts.joinToString("").takeIf { it.isNotBlank() }
    }

    private fun readSenderName(data: Any, msgRecord: Any, senderUid: String, memberInfo: Any?, chatType: Int): String {
        val hostName = (watchMsgShowNickNameField?.get(data) as? CharSequence)
            ?.toString()
            ?.takeIf { it.isNotBlank() }
        if (hostName != null) return hostName
        readMemberInfoDisplayName(memberInfo)?.let { return it }
        if (chatType != SINGLE_CHAT_TYPE) {
            sendMemberNameGetter?.invokeString(msgRecord)?.takeIf { it.isNotBlank() }?.let { return it }
        }
        val nickName = sendNickNameGetter?.invokeString(msgRecord)?.takeIf { it.isNotBlank() }
        if (nickName != null) return nickName
        return senderUid
    }

    private fun readSenderBadges(msgRecord: Any, memberInfo: Any?): List<AioMessageBadge> {
        buildMemberInfoBadge(memberInfo)?.let { return listOf(it) }

        val badges = linkedSetOf<AioMessageBadge>()
        addRoleBadge(badges, fromGuildRoleInfoGetter?.invokeAny(msgRecord))
        addRoleBadge(badges, fromChannelRoleInfoGetter?.invokeAny(msgRecord))
        addRoleBadge(badges, levelRoleInfoGetter?.invokeAny(msgRecord))
        if (badges.isNotEmpty()) return badges.toList()

        addFallbackRoleBadge(badges, memberInfo)
        return badges.toList()
    }

    private fun readMemberInfoDisplayName(memberInfo: Any?): String? {
        if (memberInfo == null) return null
        val cardName = memberInfoCardNameGetter?.invokeString(memberInfo)?.trim().orEmpty()
        if (cardName.isNotEmpty()) return cardName
        val remark = memberInfoRemarkGetter?.invokeString(memberInfo)?.trim().orEmpty()
        if (remark.isNotEmpty()) return remark
        return memberInfoNickGetter?.invokeString(memberInfo)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun buildMemberInfoBadge(memberInfo: Any?): AioMessageBadge? {
        if (memberInfo == null) return null
        val roleValue = memberInfoRoleGetter?.invokeAny(memberInfo)
        val specialTitle = memberInfoSpecialTitleGetter?.invokeString(memberInfo)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
        val memberLevel = memberInfoLevelGetter?.invokeInt(memberInfo) ?: 0
        val type = when {
            roleValue.isOwnerRole() -> BadgeType.Owner
            roleValue.isAdminRole() -> BadgeType.Admin
            specialTitle != null -> BadgeType.Special
            else -> BadgeType.Normal
        }
        val text = buildString {
            append("LV")
            append(memberLevel.coerceAtLeast(0))
            when {
                specialTitle != null -> {
                    append(" ")
                    append(specialTitle)
                }

                type == BadgeType.Owner -> append(" 群主")
                type == BadgeType.Admin -> append(" 管理员")
            }
        }
        val colors = type.colors()
        return AioMessageBadge(
            text = text,
            colorArgb = colors.textColor,
            backgroundColorArgb = colors.backgroundColor
        )
    }

    private fun addRoleBadge(target: MutableSet<AioMessageBadge>, roleInfo: Any?) {
        if (roleInfo == null) return
        val text = fromRoleInfoNameGetter?.invokeString(roleInfo)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: return
        val color = (fromRoleInfoColorGetter?.invokeAny(roleInfo) as? Number)?.toInt()
        target += AioMessageBadge(text = text, colorArgb = color)
    }

    private fun addFallbackRoleBadge(target: MutableSet<AioMessageBadge>, memberInfo: Any?) {
        if (memberInfo == null) return
        if (target.any { it.text == "群主" || it.text == "管理员" }) return
        val roleValue = memberInfoRoleGetter?.invokeAny(memberInfo)
        when {
            roleValue.isOwnerRole() -> {
                target += AioMessageBadge(
                    text = "群主",
                    colorArgb = COLOR_OWNER_TEXT,
                    backgroundColorArgb = COLOR_OWNER_BG
                )
            }

            roleValue.isAdminRole() -> {
                target += AioMessageBadge(
                    text = "管理员",
                    colorArgb = COLOR_ADMIN_TEXT,
                    backgroundColorArgb = COLOR_ADMIN_BG
                )
            }
        }
    }

    private fun readShowTimeDivider(data: Any): Boolean {
        return (watchMsgShowTimeStampFlagField?.get(data) as? Boolean) == true
    }

    private fun buildMessageKey(
        msgId: Long,
        msgSeq: Long,
        msgRandom: Long,
        msgTime: Long,
        senderUid: String,
        senderUin: Long
    ): String {
        return "$msgId:$msgSeq:$msgRandom:$msgTime:$senderUid:$senderUin"
    }

    private fun defaultMessageText(
        renderKind: AioMessageKind,
        rawKind: AioMessageKind,
        msgType: Int
    ): String {
        return when (renderKind) {
            AioMessageKind.Image -> "图片"
            AioMessageKind.Call -> "通话"
            AioMessageKind.Video -> "视频"
            AioMessageKind.Voice -> "语音"
            AioMessageKind.File -> "文件"
            AioMessageKind.Tip -> "系统提示"
            AioMessageKind.Text, AioMessageKind.Reply -> ""
            else -> rawKind.takeIf { it != AioMessageKind.Unsupported }
                ?.let { "[${it.displayName}]" }
                ?: "暂不支持的消息类型 $msgType"
        }
    }

    private fun View.findFirstEditText(): EditText? {
        var target: EditText? = null
        forEachDescendant { view ->
            if (view is EditText) {
                target = view
                true
            } else {
                false
            }
        }
        return target
    }

    private fun View.clearHostDraftText() {
        findFirstEditText()?.let { editText ->
            editText.text?.clear()
            editText.setText("")
        }
    }

    private fun View.findHostActionView(vararg tokens: String): View? {
        val normalizedTokens = tokens.map { it.lowercase() }
        var target: View? = null
        forEachDescendant { view ->
            val signature = view.hostActionSignature()
            if ((view.hasOnClickListeners() || view.isClickable) &&
                normalizedTokens.any { signature.contains(it) }
            ) {
                target = view
                true
            } else {
                false
            }
        }
        return target
    }

    private fun View.hostActionSignature(): String {
        val parts = mutableListOf(javaClass.name)
        contentDescription?.toString()?.let(parts::add)
        if (this is TextView) {
            text?.toString()?.let(parts::add)
            hint?.toString()?.let(parts::add)
        }
        if (id != View.NO_ID) {
            runCatching { resources.getResourceEntryName(id) }.getOrNull()?.let(parts::add)
        }
        return parts.joinToString(" ").lowercase()
    }

    private data class ParsedMessage(
        val copyText: String? = null,
        val renderKind: AioMessageKind = AioMessageKind.Unsupported,
        val rawKind: AioMessageKind = AioMessageKind.Unsupported,
        val text: String = "",
        val media: AioMediaSpec? = null,
        val forwardPreview: AioForwardPreview? = null,
        val arkPreview: AioArkPreview? = null,
        val walletPreview: AioWalletPreview? = null,
        val replyPreview: AioReplyPreview? = null
    )

    companion object {
        private const val PIC_THUMB_SIZE_SMALL = 198
        private const val PIC_THUMB_SIZE_AUTO = 0
        private const val PIC_THUMB_SIZE_LARGE = 720
        private const val PIC_DOWNLOAD_ORIGINAL = 1
        private const val RICH_MEDIA_GET_REQUEST_CLASS =
            "com.tencent.qqnt.kernel.nativeinterface.RichMediaElementGetReq"
        private val WHITESPACE_REGEX = Regex("\\s+")
        private val FORWARD_COUNT_REGEX = Regex("(\\d+)\\s*条(?:聊天记录|转发消息)")
        private val MULTI_FORWARD_TITLE_REGEX = Regex(
            "<title[^>]*>(.*?)</title>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        private val MULTI_FORWARD_SUMMARY_REGEX = Regex(
            "<summary[^>]*>(.*?)</summary>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        private val MULTI_FORWARD_TSUM_REGEX = Regex(
            "\\btSum=[\"'](\\d+)[\"']",
            RegexOption.IGNORE_CASE
        )
        private val RED_PACKET_ID_REGEX = Regex("red\\?id=([0-9A-Za-z]+)")
        private val WALLET_DEBUG_METHOD_KEYWORDS = listOf(
            "wallet",
            "hongbao",
            "red",
            "pb",
            "proto",
            "buffer",
            "byte",
            "data",
            "elem"
        )
        private val VIDEO_AV_RECORD_TYPES = setOf(2, 3, 4, 5, 6, 12, 26, 28)
        private const val REQUEST_KEY = "request_key"
        private const val SINGLE_CHAT_TYPE = 1
        private const val EMOTION_CATEGORY_FAVORITE = "favorite"
        private const val EMOTION_CATEGORY_SYSTEM = "system"
        private const val EMOTION_CATEGORY_BIG_SYSTEM = "big-system"
        private const val EMOTION_CATEGORY_HOT = "hot"
        private const val EMOTION_DOWNLOAD_TIMEOUT_MS = 20_000L
        private const val SYSTEM_EMOTION_TYPE_FACE = 1
        private const val SYSTEM_EMOTION_TYPE_EMOJI = 2
        private val HIDDEN_BIG_STICKER_CODES = setOf(392, 393, 394)

        private const val MOBILE_QQ_CLASS = "mqq.app.MobileQQ"
        private const val NEW_INTENT_CLASS = "mqq.app.NewIntent"
        private const val SSO_EASY_SERVLET_CLASS = "mqq.app.api.impl.SSOEasyServlet"
        private const val TO_SERVICE_MSG_CLASS = "com.tencent.qphone.base.remote.ToServiceMsg"
        private const val FROM_SERVICE_MSG_CLASS = "com.tencent.qphone.base.remote.FromServiceMsg"
        private const val TO_SERVICE_MSG_EXTRA = "ToServiceMsg"
        private const val FROM_SERVICE_MSG_EXTRA = "FromServiceMsg"
        private const val Q_ROUTE_CLASS = "com.tencent.mobileqq.qroute.QRoute"
        private const val I_KERNEL_SERVICE_CLASS = "com.tencent.qqnt.kernel.api.IKernelService"
        private const val CONTACT_RUNTIME_SERVICE_CLASS = "com.tencent.qqnt.watch.contact.api.IContactRuntimeService"
        private const val HOST_CONTACT_CLASS = "com.tencent.qqnt.kernel.nativeinterface.Contact"
        private const val HOST_MSG_SERVICE_API_CLASS = "com.tencent.qqnt.msg.api.IMsgService"
        private const val I_WATCH_QAV_FACADE_CLASS = "com.tencent.qqnt.watch.IWatchQavFacade"
        private const val I_KERNEL_MSG_LISTENER_CLASS =
            "com.tencent.qqnt.kernel.nativeinterface.IKernelMsgListener"
        private val SUPPORTED_PAI_CHAT_TYPES = setOf(1, 2)
        private const val HOST_PAI_CMD = "OidbSvc.0xed3"
        private const val HOST_PAI_OIDB = 3795
        private const val HOST_PAI_CLIENT_VERSION = "android 9.0.5"
        private const val GPRO_EMOJI_DOWNLOAD_PARAMS_CLASS =
            "com.tencent.qqnt.kernel.nativeinterface.GproEmojiDownloadParams"
        private const val FETCH_FAV_EMOJI_CALLBACK_CLASS =
            "com.tencent.qqnt.kernel.nativeinterface.IFetchFavEmojiListCallback"
        private const val GET_HOT_PIC_CALLBACK_CLASS =
            "com.tencent.qqnt.kernel.nativeinterface.IGetHotPicInfoListCallback"
        private const val QQ_SYS_FACE_UTIL_CLASS = "com.tencent.mobileqq.emoticon.QQSysFaceUtil"
        private const val QQ_EMOJI_UTIL_CLASS = "com.tencent.mobileqq.emoticon.QQEmojiUtil"
        private const val SYSTEM_EMOJI_DATA_MANAGER_CLASS =
            "com.tencent.qqnt.emotion.data.SystemAndEmojiDataManager"
        private const val EMO_MSG_UTILS_CLASS = "com.tencent.qqnt.watch.emotion.popemo.EmoMsgUtils"
        private const val RECENT_USE_DATA_SOURCE_CLASS =
            "com.tencent.qqnt.watch.emotion.recentuse.RecentUseDataSource"
        private const val MSG_UTIL_CLASS = "com.tencent.watch.aio_impl.ext.MsgUtil"
        private const val MARKET_EMOTION_SEND_RUNNABLE_CLASS = "d.c.q.a.a.e.f"
        private const val MEMBER_INFO_CLASS = "com.tencent.qqnt.kernel.nativeinterface.MemberInfo"
        private const val FROM_ROLE_INFO_CLASS = "com.tencent.qqnt.kernel.nativeinterface.FromRoleInfo"
        private const val NICK_NAME_ABILITY_CLASS =
            "com.tencent.watch.aio_impl.coreImpl.repo.NickNameAbility"
        private const val KERNEL_SERVICE_UTIL_CLASS = "com.tencent.qqnt.msg.KernelServiceUtil"
        private const val GROUP_MEMBER_LIST_CALLBACK_CLASS =
            "com.tencent.qqnt.kernel.nativeinterface.IGroupMemberListCallback"
        private const val GROUP_MEMBER_LIST_RESULT_CLASS =
            "com.tencent.qqnt.kernel.nativeinterface.GroupMemberListResult"
        private const val COLOR_SPECIAL_BG = 0xFF30263F.toInt()
        private const val COLOR_SPECIAL_TEXT = 0xFFBB87F7.toInt()
        private const val COLOR_NORMAL_BG = 0xFF2E2E2E.toInt()
        private const val COLOR_NORMAL_TEXT = 0xFF9E9E9E.toInt()
        private const val COLOR_ADMIN_BG = 0xFF0E2D41.toInt()
        private const val COLOR_ADMIN_TEXT = 0xFF0088EE.toInt()
        private const val COLOR_OWNER_BG = 0xFF412917.toInt()
        private const val COLOR_OWNER_TEXT = 0xFFFF8D40.toInt()
        private const val HOST_IMAGE_SUB_TYPE = 0

        fun create(classLoader: ClassLoader): AioHookState {
            val watchAIOFragmentClass = classLoader.findTargetClass(WATCH_AIO_FRAGMENT_CLASS)
            val fragmentClass = classLoader.findTargetClass(FRAGMENT_CLASS)
            val absMsgListVBClass = classLoader.findTargetClass(ABS_MSG_LIST_VB_CLASS)
            val listUIOperationApiImplClass =
                classLoader.findOptionalClass(LIST_UI_OPERATION_API_IMPL_CLASS)
            val dataSubmitActionClass = classLoader.findOptionalClass(DATA_SUBMIT_ACTION_CLASS)
            val aioMsgViewHolderClass = classLoader.findTargetClass(AIO_MSG_VIEW_HOLDER_CLASS)
            val iMsgItemClass = classLoader.findTargetClass(I_MSG_ITEM_CLASS)
            val watchMsgItemClass = classLoader.findTargetClass(WATCH_AIO_MSG_ITEM_CLASS)
            val nickNameAbilityClass = classLoader.findOptionalClass(NICK_NAME_ABILITY_CLASS)
            val nickNameAbilityMemberInfoCacheField = nickNameAbilityClass?.let {
                findOptionalField(it, "memberInfoCache") ?: findOptionalField(it, "d")
            }
            val kernelServiceUtilClass = classLoader.findOptionalClass(KERNEL_SERVICE_UTIL_CLASS)
            val groupMemberListCallbackClass =
                classLoader.findOptionalClass(GROUP_MEMBER_LIST_CALLBACK_CLASS)
            val groupMemberListResultClass =
                classLoader.findOptionalClass(GROUP_MEMBER_LIST_RESULT_CLASS)
            val watchMsgListRepoClass = classLoader.findOptionalClass(WATCH_MSG_LIST_REPO_CLASS)
            val msgListRepoClass = classLoader.findOptionalClass(
                "com.tencent.aio.part.root.panel.content.firstLevel.msglist.mvx.data.MsgListRepo"
            )
            val repoOperationClass = classLoader.findOptionalClass(
                "com.tencent.aio.part.root.panel.content.firstLevel.msglist.mvx.data.IMsgListRepository\$MsgListRepoOpType"
            )
            val watchAioListVbClass = classLoader.findOptionalClass(WATCH_AIO_LIST_VB_CLASS)
            val watchAioListVmClass = classLoader.findOptionalClass(WATCH_AIO_LIST_VM_CLASS)
            val inputBarControllerClass = classLoader.findOptionalClass(INPUT_BAR_CONTROLLER_CLASS)
            val inputBarEmotionClickClass =
                classLoader.findOptionalClass(INPUT_BAR_EMOTION_CLICK_CLASS)
            val imeTextUtilClass = classLoader.findOptionalClass(IME_TEXT_UTIL_CLASS)
            val imeTextUtilCompanion = imeTextUtilClass?.getDeclaredField("a")
                ?.apply { isAccessible = true }
                ?.get(null)
            val topGestureLayoutClass = classLoader.findOptionalClass(TOP_GESTURE_LAYOUT_CLASS)
            val msgRecordClass = classLoader.findTargetClass(MSG_RECORD_CLASS)
            val msgElementClass = classLoader.findTargetClass(MSG_ELEMENT_CLASS)
            val textElementClass = classLoader.findTargetClass(TEXT_ELEMENT_CLASS)
            val picElementClass = classLoader.findTargetClass(PIC_ELEMENT_CLASS)
            val watchPicElementExtClass = classLoader.findOptionalClass(WATCH_PIC_ELEMENT_EXT_CLASS)
            val arkElementClass = classLoader.findTargetClass(ARK_ELEMENT_CLASS)
            val linkInfoClass = classLoader.findTargetClass(LINK_INFO_CLASS)
            val multiForwardElementClass = classLoader.findTargetClass(MULTI_FORWARD_MSG_ELEMENT_CLASS)
            val avRecordElementClass = classLoader.findTargetClass(AV_RECORD_ELEMENT_CLASS)
            val videoElementClass = classLoader.findTargetClass(VIDEO_ELEMENT_CLASS)
            val pttElementClass = classLoader.findTargetClass(PTT_ELEMENT_CLASS)
            val fileElementClass = classLoader.findTargetClass(FILE_ELEMENT_CLASS)
            val memberInfoClass = classLoader.findOptionalClass(MEMBER_INFO_CLASS)
            val fromRoleInfoClass = classLoader.findOptionalClass(FROM_ROLE_INFO_CLASS)
            val watchAvatarViewClass = classLoader.findOptionalClass(WATCH_AVATAR_VIEW_CLASS)
            val avatarFacadeClass = classLoader.findOptionalClass(AVATAR_FACADE_CLASS)
            val avatarTargetClass = classLoader.findOptionalClass(I_AVATAR_TARGET_CLASS)
            val avatarRequestLoadClass = classLoader.findOptionalClass(I_AVATAR_REQUEST_LOAD_CLASS)
            val avatarOptionClass = classLoader.findOptionalClass(AVATAR_OPTION_CLASS)
            val avatarOptionBuilderClass = classLoader.findOptionalClass(AVATAR_OPTION_BUILDER_CLASS)
            val avatarSizeTypeClass = classLoader.findOptionalClass(AVATAR_SIZE_TYPE_CLASS)
            val coroutineScopeClass = classLoader.findOptionalClass(COROUTINE_SCOPE_CLASS)
            val lifecycleOwnerClass = classLoader.findOptionalClass(LIFECYCLE_OWNER_CLASS)
            val lifecycleOwnerKtClass = classLoader.findOptionalClass(LIFECYCLE_OWNER_KT_CLASS)
            val avatarFacadeCompanion =
                avatarFacadeClass?.getDeclaredField("a")?.apply { isAccessible = true }?.get(null)

            return AioHookState(
                classLoader = classLoader,
                watchAIOFragmentClass = watchAIOFragmentClass,
                fragmentClass = fragmentClass,
                requireArgumentsMethod = fragmentClass.requiredMethod("requireArguments"),
                viewPagerField = findOptionalField(watchAIOFragmentClass, "f"),
                absMsgListVBClass = absMsgListVBClass,
                listUIOperationApiImplClass = listUIOperationApiImplClass,
                listSubmitMethod = listUIOperationApiImplClass?.let { apiClass ->
                    dataSubmitActionClass?.let { actionClass ->
                        apiClass.optionalMethod("A", actionClass)
                    }
                },
                listReadOnlyListMethod = listUIOperationApiImplClass?.optionalMethod("m"),
                listRecyclerViewMethod = listUIOperationApiImplClass?.optionalMethod("j"),
                listOwnerField = listUIOperationApiImplClass?.let { findOptionalField(it, "b") },
                listAdapterMethod = absMsgListVBClass.optionalMethod("T"),
                adapterDifferMethod = absMsgListVBClass.optionalMethod("T")?.returnType?.optionalMethod("c"),
                listCommitMethod = classLoader.findOptionalClass(
                    "com.tencent.aio.part.root.panel.content.firstLevel.msglist.mvx.vb.ui.adapter.differ.DifferSubmitCallBack"
                )?.let { callback ->
                    classLoader.findOptionalClass(
                        "com.tencent.aio.part.root.panel.content.firstLevel.msglist.mvx.vb.ui.adapter.differ.AutoCancelAsyncListDiffer"
                    )?.optionalMethod("a", callback)
                },
                aioMsgViewHolderClass = aioMsgViewHolderClass,
                iMsgItemClass = iMsgItemClass,
                watchMsgItemClass = watchMsgItemClass,
                nickNameAbilityClass = nickNameAbilityClass,
                nickNameAbilityInjectMethod = nickNameAbilityClass?.optionalMethod("a", List::class.java),
                nickNameAbilityMemberInfoCacheField = nickNameAbilityMemberInfoCacheField,
                nickNameAbilityRepoField = nickNameAbilityClass?.let { findOptionalField(it, "c") },
                watchMsgListRepoClass = watchMsgListRepoClass,
                watchAioListVbClass = watchAioListVbClass,
                watchAioListCreateViewMethod = watchAioListVbClass?.declaredMethods
                    ?.firstOrNull { method ->
                        method.name == "i" &&
                            method.parameterTypes.size == 3 &&
                            View::class.java.isAssignableFrom(method.returnType)
                    }
                    ?.apply { isAccessible = true },
                inputBarControllerField = watchAioListVbClass?.let {
                    findOptionalField(it, "J")
                },
                inputBarIconFaceField = inputBarControllerClass?.let {
                    findOptionalField(it, "n")
                },
                inputBarImeContentField = inputBarControllerClass?.let {
                    findOptionalField(it, "o")
                },
                inputBarEmotionClickConstructor = inputBarEmotionClickClass
                    ?.getDeclaredConstructor(java.lang.Boolean.TYPE)
                    ?.apply { isAccessible = true },
                inputBarIntentDispatchMethod = watchAioListVbClass?.methods?.firstOrNull { method ->
                    method.name == "O" &&
                        method.parameterTypes.size == 1 &&
                        inputBarEmotionClickClass?.let { method.parameterTypes[0].isAssignableFrom(it) } == true
                }?.apply { isAccessible = true },
                watchAioListVmClass = watchAioListVmClass,
                watchAioListVmSendElementsMethod = watchAioListVmClass
                    ?.optionalMethod("J", java.util.ArrayList::class.java),
                kernelGroupServiceUtilCompanion = kernelServiceUtilClass,
                kernelGroupServiceGetterMethod = kernelServiceUtilClass?.methods?.firstOrNull {
                    it.name == "c" && it.parameterTypes.isEmpty()
                }?.apply { isAccessible = true },
                groupMemberListCallbackClass = groupMemberListCallbackClass,
                groupMemberListResultInfosField = groupMemberListResultClass?.let {
                    findOptionalField(it, "infos")
                },
                imeTextUtilCompanion = imeTextUtilCompanion,
                imeTextToElementsMethod = imeTextUtilCompanion?.javaClass?.declaredMethods
                    ?.firstOrNull { method ->
                        method.name == "b" &&
                            method.parameterTypes.contentEquals(arrayOf(String::class.java))
                    }
                    ?.apply { isAccessible = true },
                repoConstructor = watchMsgListRepoClass?.declaredConstructors
                    ?.let { constructors ->
                        constructors.firstOrNull { it.parameterTypes.size == 2 }
                            ?: constructors.firstOrNull()
                    }
                    ?.apply { isAccessible = true },
                repoLoadOlderMethod = watchMsgListRepoClass?.optionalMethod("D"),
                repoPublishMessagesMethod = repoOperationClass?.let {
                    msgListRepoClass?.optionalMethod("l", it, List::class.java, Bundle::class.java)
                },
                repoMessagesField = msgListRepoClass?.let { findOptionalField(it, "e") },
                repoAddLocalSendMethod = watchMsgListRepoClass?.optionalMethod(
                    "a",
                    watchMsgItemClass
                ),
                repoClearMethod = watchMsgListRepoClass?.optionalMethod("b"),
                repoReceiveMethod = watchMsgListRepoClass?.optionalMethod("c", List::class.java),
                repoDeleteMethod = watchMsgListRepoClass?.optionalMethod("d", List::class.java),
                repoUpdateMethod = watchMsgListRepoClass?.optionalMethod("g", List::class.java),
                repoContextField = msgListRepoClass?.let { findOptionalField(it, "h") },
                aioParamMethod = classLoader.findOptionalClass("com.tencent.aio.api.runtime.AIOContext")
                    ?.optionalMethod("f"),
                aioSessionField = classLoader.findOptionalClass("com.tencent.aio.data.AIOParam")
                    ?.let { findOptionalField(it, "b") },
                aioContactField = classLoader.findOptionalClass("com.tencent.aio.data.AIOSession")
                    ?.let { findOptionalField(it, "b") },
                aioContactTypeField = classLoader.findOptionalClass("com.tencent.aio.data.AIOContact")
                    ?.let { findOptionalField(it, "b") },
                aioContactIdField = classLoader.findOptionalClass("com.tencent.aio.data.AIOContact")
                    ?.let { findOptionalField(it, "c") },
                topGestureLayoutClass = topGestureLayoutClass,
                topGestureInterceptMethod = topGestureLayoutClass?.optionalMethod(
                    "onInterceptTouchEvent",
                    android.view.MotionEvent::class.java
                ),
                topGestureSetInterceptTouchFlagMethod = topGestureLayoutClass?.optionalMethod(
                    "setInterceptTouchFlag",
                    java.lang.Boolean.TYPE
                ),
                watchAioSwipeEnableMethod = watchAIOFragmentClass.optionalMethod("Z"),
                itemViewField = findRequiredField(aioMsgViewHolderClass, "itemView"),
                msgRecordField = findRequiredField(watchMsgItemClass, "d"),
                isSelfMethod = watchMsgItemClass.requiredMethod("h"),
                msgIdGetter = msgRecordClass.requiredMethod("getMsgId"),
                msgSeqGetter = msgRecordClass.requiredMethod("getMsgSeq"),
                msgRandomGetter = msgRecordClass.requiredMethod("getMsgRandom"),
                msgTimeGetter = msgRecordClass.requiredMethod("getMsgTime"),
                timeStampGetter = msgRecordClass.requiredMethod("getTimeStamp"),
                msgTypeGetter = msgRecordClass.requiredMethod("getMsgType"),
                msgChatTypeGetter = msgRecordClass.requiredMethod("getChatType"),
                msgPeerUidGetter = msgRecordClass.requiredMethod("getPeerUid"),
                msgPeerUinGetter = msgRecordClass.requiredMethod("getPeerUin"),
                senderUidGetter = msgRecordClass.requiredMethod("getSenderUid"),
                senderUinGetter = msgRecordClass.requiredMethod("getSenderUin"),
                sendNickNameGetter = msgRecordClass.optionalMethod("getSendNickName"),
                sendMemberNameGetter = msgRecordClass.optionalMethod("getSendMemberName"),
                fromGuildRoleInfoGetter = msgRecordClass.optionalMethod("getFromGuildRoleInfo"),
                fromChannelRoleInfoGetter = msgRecordClass.optionalMethod("getFromChannelRoleInfo"),
                levelRoleInfoGetter = msgRecordClass.optionalMethod("getLevelRoleInfo"),
                elementsGetter = msgRecordClass.requiredMethod("getElements"),
                watchMsgShowNickNameField = findOptionalField(watchMsgItemClass, "showNickName"),
                watchMsgShowTimeStampFlagField = findOptionalField(watchMsgItemClass, "showTimeStampFlag"),
                watchMsgMemberInfoField = findOptionalField(watchMsgItemClass, "memberInfo"),
                memberInfoCardNameGetter = memberInfoClass?.optionalMethod("getCardName"),
                memberInfoRemarkGetter = memberInfoClass?.optionalMethod("getRemark"),
                memberInfoNickGetter = memberInfoClass?.optionalMethod("getNick"),
                memberInfoSpecialTitleGetter = memberInfoClass?.optionalMethod("getMemberSpecialTitle"),
                memberInfoRoleGetter = memberInfoClass?.optionalMethod("getRole"),
                memberInfoLevelGetter = memberInfoClass?.optionalMethod("getMemberLevel"),
                fromRoleInfoNameGetter = fromRoleInfoClass?.optionalMethod("getName"),
                fromRoleInfoColorGetter = fromRoleInfoClass?.optionalMethod("getColor"),
                elementTypeGetter = msgElementClass.requiredMethod("getElementType"),
                textElementGetter = msgElementClass.requiredMethod("getTextElement"),
                replyElementGetter = msgElementClass.optionalMethod("getReplyElement"),
                picElementGetter = msgElementClass.requiredMethod("getPicElement"),
                arkElementGetter = msgElementClass.requiredMethod("getArkElement"),
                multiForwardElementGetter = msgElementClass.requiredMethod("getMultiForwardMsgElement"),
                walletElementGetter = msgElementClass.requiredMethod("getWalletElement"),
                avRecordElementGetter = msgElementClass.requiredMethod("getAvRecordElement"),
                videoElementGetter = msgElementClass.requiredMethod("getVideoElement"),
                pttElementGetter = msgElementClass.requiredMethod("getPttElement"),
                fileElementGetter = msgElementClass.requiredMethod("getFileElement"),
                grayTipElementGetter = msgElementClass.requiredMethod("getGrayTipElement"),
                textContentGetter = textElementClass.requiredMethod("getContent"),
                arkBytesDataGetter = arkElementClass.requiredMethod("getBytesData"),
                arkLinkInfoGetter = arkElementClass.requiredMethod("getLinkInfo"),
                arkSubElementTypeGetter = arkElementClass.requiredMethod("getSubElementType"),
                linkInfoTitleGetter = linkInfoClass.requiredMethod("getTitle"),
                linkInfoIconGetter = linkInfoClass.requiredMethod("getIcon"),
                linkInfoDescGetter = linkInfoClass.requiredMethod("getDesc"),
                multiForwardXmlContentGetter = multiForwardElementClass.requiredMethod("getXmlContent"),
                multiForwardFileNameGetter = multiForwardElementClass.requiredMethod("getFileName"),
                avRecordTextGetter = avRecordElementClass.requiredMethod("getText"),
                avRecordTypeGetter = avRecordElementClass.requiredMethod("getType"),
                picSourcePathGetter = picElementClass.requiredMethod("getSourcePath"),
                picThumbPathGetter = picElementClass.requiredMethod("getThumbPath"),
                picOriginUrlGetter = picElementClass.requiredMethod("getOriginImageUrl"),
                picWidthGetter = picElementClass.requiredMethod("getPicWidth"),
                picHeightGetter = picElementClass.requiredMethod("getPicHeight"),
                picFileNameGetter = picElementClass.requiredMethod("getFileName"),
                watchPicThumbPathMethod = watchPicElementExtClass?.optionalMethod(
                    "G0",
                    picElementClass,
                    Integer.TYPE
                ),
                watchPicOriginPathMethod = watchPicElementExtClass?.optionalMethod(
                    "D0",
                    picElementClass
                ),
                watchPicIsAnimatedMethod = watchPicElementExtClass?.optionalMethod("m1", picElementClass),
                videoFileNameGetter = videoElementClass.requiredMethod("getFileName"),
                videoFilePathGetter = videoElementClass.requiredMethod("getFilePath"),
                videoFileSizeGetter = videoElementClass.requiredMethod("getFileSize"),
                videoFileTimeGetter = videoElementClass.requiredMethod("getFileTime"),
                videoThumbPathGetter = videoElementClass.requiredMethod("getThumbPath"),
                videoThumbWidthGetter = videoElementClass.requiredMethod("getThumbWidth"),
                videoThumbHeightGetter = videoElementClass.requiredMethod("getThumbHeight"),
                pttDurationGetter = pttElementClass.requiredMethod("getDuration"),
                pttTextGetter = pttElementClass.optionalMethod("getText"),
                pttFilePathGetter = pttElementClass.optionalMethod("getFilePath"),
                fileNameGetter = fileElementClass.requiredMethod("getFileName"),
                filePathGetter = fileElementClass.optionalMethod("getFilePath"),
                fileSizeGetter = fileElementClass.requiredMethod("getFileSize"),
                fileThumbGetter = fileElementClass.optionalMethod("getPicThumbPath"),
                fileVideoDurationGetter = fileElementClass.optionalMethod("getVideoDuration"),
                watchAvatarConstructor = watchAvatarViewClass?.getDeclaredConstructor(
                    Context::class.java,
                    AttributeSet::class.java,
                    Integer.TYPE,
                    Integer.TYPE
                )?.apply { isAccessible = true },
                avatarFacadeCompanion = avatarFacadeCompanion,
                avatarFacadeContextMethod = avatarFacadeCompanion?.javaClass?.methods?.firstOrNull {
                    it.name == "b" && it.parameterTypes.size == 1 &&
                        it.parameterTypes[0].isAssignableFrom(Context::class.java)
                }?.apply { isAccessible = true },
                avatarFacadeFragmentMethod = avatarFacadeCompanion?.javaClass?.methods?.firstOrNull {
                    it.name == "c" && it.parameterTypes.size == 1 &&
                        it.parameterTypes[0].name == FRAGMENT_CLASS
                }?.apply { isAccessible = true },
                avatarTargetBindMethod = avatarTargetClass?.optionalMethod("b", View::class.java),
                avatarRequestOptionMethod = avatarRequestLoadClass?.let { requestClass ->
                    avatarOptionClass?.let { requestClass.optionalMethod("b", it) }
                },
                avatarOptionBuilderClass = avatarOptionBuilderClass,
                avatarOptionBuilderSizeMethod = avatarOptionBuilderClass?.methods?.firstOrNull {
                    it.name == "b" && it.parameterTypes.size == 1 &&
                        it.parameterTypes[0].name == AVATAR_SIZE_TYPE_CLASS
                }?.apply { isAccessible = true },
                avatarOptionBuilderBuildMethod = avatarOptionBuilderClass?.optionalMethod("a"),
                avatarSizeType = avatarSizeTypeClass?.enumConstants
                    ?.firstOrNull { (it as? Enum<*>)?.name == "SMALL" }
                    ?: avatarSizeTypeClass?.getDeclaredField("b")?.apply { isAccessible = true }
                        ?.get(null),
                avatarRequestLoadUidMethod = avatarRequestLoadClass?.let {
                    coroutineScopeClass?.let { scopeClass ->
                        it.optionalMethod(
                            "d",
                            String::class.java,
                            java.lang.Long.TYPE,
                            scopeClass
                        )
                    }
                },
                avatarRequestLoadUinMethod = avatarRequestLoadClass?.let {
                    coroutineScopeClass?.let { scopeClass ->
                        it.optionalMethod("e", java.lang.Long.TYPE, scopeClass)
                    }
                },
                lifecycleScopeMethod = lifecycleOwnerClass?.let { ownerClass ->
                    lifecycleOwnerKtClass?.optionalMethod("a", ownerClass)
                }
            )
        }

        private fun Class<*>.requiredMethod(name: String, vararg parameterTypes: Class<*>): Method {
            return getDeclaredMethod(name, *parameterTypes).apply { isAccessible = true }
        }

        private fun Class<*>.optionalMethod(name: String, vararg parameterTypes: Class<*>): Method? {
            return runCatching {
                getDeclaredMethod(name, *parameterTypes).apply { isAccessible = true }
            }.getOrNull()
        }
    }
}

private fun Method.invokeAny(target: Any): Any? {
    return runCatching { invoke(target) }.getOrNull()
}

private fun Method.invokeString(target: Any): String? {
    return invokeAny(target)?.toString()
}

private fun Method.invokeStringOrNull(target: Any?, vararg args: Any?): String? {
    return runCatching { invoke(target, *args)?.toString()?.takeIf { it.isNotBlank() } }
        .getOrNull()
}

private fun Method.invokeLong(target: Any): Long {
    return (invokeAny(target) as? Number)?.toLong() ?: 0L
}

private fun Method.invokeInt(target: Any): Int {
    return (invokeAny(target) as? Number)?.toInt() ?: 0
}

private fun Method.invokeMapPath(target: Any): String? {
    val map = invokeAny(target) as? Map<*, *> ?: return null
    return map.values.firstNotNullOfOrNull { value ->
        value?.toString()?.takeIf { it.isNotBlank() }
    }
}

private fun Class<*>.setIntFieldIfPresent(target: Any, name: String, value: Int) {
    runCatching {
        findOptionalField(this, name)?.setInt(target, value)
    }
}

private fun Class<*>.setObjectFieldIfPresent(target: Any, name: String, value: Any?) {
    runCatching {
        findOptionalField(this, name)?.set(target, value)
    }
}

private fun Any?.invokeFunction0(): Boolean {
    if (this == null) return false
    return runCatching {
        javaClass.methods.firstOrNull { method ->
            method.name == "invoke" && method.parameterTypes.isEmpty()
        }?.invoke(this) ?: return false
        true
    }.getOrDefault(false)
}

private fun Any?.isOwnerRole(): Boolean {
    return when (this) {
        is Number -> toInt() == 2
        is Enum<*> -> name.contains("OWNER", ignoreCase = true)
        else -> toString().contains("owner", ignoreCase = true) || toString().contains("群主")
    }
}

private fun Any?.isAdminRole(): Boolean {
    return when (this) {
        is Number -> toInt() == 1
        is Enum<*> -> name.contains("ADMIN", ignoreCase = true)
        else -> toString().contains("admin", ignoreCase = true) || toString().contains("管理员")
    }
}

internal fun AioEmotionItem.cachedEmotionPicturePath(): String? =
    resultPath.usableEmotionPicturePath() ?: localPath.usableEmotionPicturePath()

internal fun String?.usableEmotionPicturePath(): String? {
    val path = this?.trim()?.removePrefix("file://")?.takeIf(String::isNotBlank) ?: return null
    val file = File(path)
    return path.takeIf { file.isFile && file.length() > 0 }
}

private enum class BadgeType {
    Owner,
    Admin,
    Special,
    Normal
}

private data class BadgeColors(
    val backgroundColor: Int,
    val textColor: Int
)

private fun BadgeType.colors(): BadgeColors {
    return when (this) {
        BadgeType.Owner -> BadgeColors(0xFF412917.toInt(), 0xFFFF8D40.toInt())
        BadgeType.Admin -> BadgeColors(0xFF0E2D41.toInt(), 0xFF0088EE.toInt())
        BadgeType.Special -> BadgeColors(0xFF30263F.toInt(), 0xFFBB87F7.toInt())
        BadgeType.Normal -> BadgeColors(0xFF2E2E2E.toInt(), 0xFF9E9E9E.toInt())
    }
}
