package me.padi.qqlite.revived.hooks.aio

import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.widget.TextView
import androidx.compose.ui.unit.IntOffset
import androidx.core.view.isVisible
import androidx.paging.PagingData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.compose.screens.aio.AioUiController
import me.padi.qqlite.revived.hooks.qav.QavRuntimeStore
import me.padi.qqlite.revived.shared.model.aio.AioGroupAnnouncement
import me.padi.qqlite.revived.shared.model.aio.AioChatDetailsPage
import me.padi.qqlite.revived.shared.model.aio.AioPersonProfile
import me.padi.qqlite.revived.shared.model.aio.AioFriendRequestResult
import me.padi.qqlite.revived.shared.model.aio.AioProfileTarget
import me.padi.qqlite.revived.shared.model.aio.AioChatInfo
import me.padi.qqlite.revived.shared.model.aio.AioGroupMember
import me.padi.qqlite.revived.shared.model.aio.AioChatSetting
import me.padi.qqlite.revived.shared.model.aio.AioEmotionCategory
import me.padi.qqlite.revived.shared.model.aio.AioEmotionKind
import me.padi.qqlite.revived.shared.model.aio.AioEmotionItem
import me.padi.qqlite.revived.shared.model.aio.AioMessage
import me.padi.qqlite.revived.shared.model.aio.AioMessageKind
import me.padi.qqlite.revived.shared.model.aio.AioPeer
import me.padi.qqlite.revived.shared.model.aio.AioLongPressMenuItem
import me.padi.qqlite.revived.shared.model.aio.AioLongPressMenuState
import me.padi.qqlite.revived.shared.model.aio.AioUiState
import me.padi.qqlite.revived.shared.model.aio.sortedOldestFirst
import me.padi.qqlite.revived.shared.model.aio.usableOriginalImagePath
import me.padi.qqlite.revived.shared.model.home.AvatarSpec
import java.io.File
import java.lang.ref.WeakReference

internal class AioBinding(
    private val module: ModuleMainKt,
    private val hookState: AioHookState,
    root: ViewGroup,
    viewPager: View?,
    hostFragment: Any?,
    peer: AioPeer,
    initialState: AioUiState
) : AioUiController {
    private val chatDetails by lazy { AioChatDetails(hookState) }
    private val _chatDetailsPage = MutableStateFlow<AioChatDetailsPage?>(null)
    override val chatDetailsPage: StateFlow<AioChatDetailsPage?> = _chatDetailsPage
    private val _avatarProfile = MutableStateFlow<AioProfileTarget?>(null)
    override val avatarProfile: StateFlow<AioProfileTarget?> = _avatarProfile
    private val rootRef = WeakReference(root)
    private var viewPagerRef = WeakReference(viewPager)
    private var hostFragmentRef = WeakReference(hostFragment)
    private var hostMsgRepoRef: WeakReference<Any>? = null
    private var hostAioListVbRef: WeakReference<Any>? = null
    private var inputBarControllerRef: WeakReference<Any>? = null
    private var hostListViewRef: WeakReference<View>? = null
    private var hostListOperationRef: WeakReference<Any>? = null
    private var hasHostListSnapshot = false
    private val pendingMessages = LinkedHashMap<String, AioMessage>()
    private val messageViewRefs = LinkedHashMap<String, WeakReference<View>>()
    private val pendingVoiceAutoPlayKeys = LinkedHashSet<String>()
    private val pendingEmotionDownloads = mutableMapOf<String, EmotionDownload>()
    private val originalImageScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val requestedOriginalImages = mutableSetOf<String>()
    private var flushScheduled = false
    private var renderRefreshScheduled = false
    private var mediaRefreshSequence = 0
    private var hostListSyncSequence = 0
    private var pendingHostAction: Runnable? = null
    private var loadOlderRequestId = 0
    private var emotionLoadStarted = false
    private var peerNumberLookupStarted = false
    private val pendingMemberInfoUids = LinkedHashSet<String>()
    private var activeLongPressActions: List<() -> Unit> = emptyList()
    private var pendingLongPress: MessageLongPress? = null
    private val _pagingMessages = MutableStateFlow(PagingData.from(initialState.messages))
    private val _uiState = MutableStateFlow(
        initialState.copy(
            peer = peer,
            peerAvatar = hookState.toPeerAvatar(peer, hostFragment)
        )
    )

    override val uiState: StateFlow<AioUiState>
        get() = _uiState
    override val pagingMessages: Flow<PagingData<AioMessage>>
        get() = _pagingMessages

    val currentState: AioUiState
        get() = _uiState.value
    var suppressHostExitAnimation = false
        private set

    fun updateHost(hostFragment: Any?, viewPager: View?, peer: AioPeer) {
        if (hostFragmentRef.get() !== hostFragment) peerNumberLookupStarted = false
        hostFragmentRef = WeakReference(hostFragment)
        if (viewPager != null) {
            viewPagerRef = WeakReference(viewPager)
        }
        updateState { state ->
            val peerAvatar = hookState.toPeerAvatar(peer, hostFragment)
            val avatarFragment = state.peerAvatar?.fragmentRef?.get()
            if (state.peer == peer &&
                state.peerAvatar?.stableKey() == peerAvatar?.stableKey() &&
                avatarFragment === hostFragment
            ) {
                state
            } else {
                state.copy(peer = peer, peerAvatar = peerAvatar)
            }
        }
    }

    fun requestPeerNumber() {
        val peer = currentState.peer
        if (peer.chatType != SINGLE_CHAT_TYPE || peer.chatUin > 0L ||
            currentState.peerNumber != null || peerNumberLookupStarted
        ) {
            return
        }
        val fragment = hostFragment() ?: return
        peerNumberLookupStarted = true
        Thread({
            val number = hookState.resolvePeerUin(peer.peerId)
            AioRuntimeStore.mainHandler.post {
                if (AioRuntimeStore.findBindingForFragment(fragment) !== this ||
                    hostFragment() !== fragment || currentState.peer.peerId != peer.peerId
                ) return@post
                if (number != null && currentState.peerNumber == null) {
                    updateState { it.copy(peerNumber = number) }
                }
            }
        }, "QQR-PeerNumber").start()
    }

    fun enqueueMessage(message: AioMessage) {
        rememberMessageView(message)
        if (hasHostListSnapshot && currentState.messages.none { it.key == message.key }) return
        pendingMessages[message.key] = message.copy(itemViewRef = null)
        if (flushScheduled) return

        flushScheduled = true
        AioRuntimeStore.mainHandler.postDelayed({
            flushScheduled = false
            flushMessages()
        }, MESSAGE_FLUSH_DELAY_MS)
    }

    fun markLoaded() {
        updateState { state -> state.copy(loading = false) }
    }

    fun flushMessagesNow() {
        flushScheduled = false
        flushMessages()
    }

    fun hostFragment(): Any? = hostFragmentRef.get()

    fun snapshot() {
        AioRuntimeStore.snapshotsByPeer[currentState.peer.stableKey()] = currentState
    }

    fun clearTransientStateForExit() {
        _avatarProfile.value = null
        cancelPendingHostAction()
        dismissLongPressMenu()
        hostListSyncSequence++
        loadOlderRequestId++
        if (currentState.loadingOlder) updateState { it.copy(loadingOlder = false) }
        pendingEmotionDownloads.clear()
        originalImageScope.coroutineContext.cancelChildren()
        requestedOriginalImages.clear()
        clearScrollSnapshotForExit()
        AioRuntimeStore.clearChatTransientState(currentState.peer)
    }

    fun attachHostMsgRepo(repo: Any?) {
        if (repo != null) {
            hostMsgRepoRef = WeakReference(repo)
        }
    }

    fun attachHostAioListVb(listVb: Any?) {
        if (listVb != null) {
            hostAioListVbRef = WeakReference(listVb)
        }
    }

    fun attachInputBarController(inputBarController: Any?) {
        if (inputBarController != null) {
            inputBarControllerRef = WeakReference(inputBarController)
        }
    }

    fun attachHostListView(listView: View?) {
        if (listView != null) {
            hostListViewRef = WeakReference(listView)
        }
    }

    fun attachHostListOperation(operation: Any) {
        hostListOperationRef = WeakReference(operation)
    }

    fun replaceMessagesFromHost(hostRows: Iterable<*>?) {
        val rawRows = hostRows?.toList() ?: return
        runOnMain {
            val rows = hookState.toMessages(rawRows, hostFragment())
            if (rawRows.isNotEmpty() && rows.isEmpty()) return@runOnMain
            hasHostListSnapshot = true
            pendingMessages.clear()
            if (!currentState.loadingOlder || rows.isNotEmpty()) {
                applyMessages(rows, replace = !currentState.loadingOlder)
            }
        }
    }

    fun completeOlderMessages(hostRows: List<*>?) {
        runOnMain {
            if (!currentState.loadingOlder) return@runOnMain
            val rows = hostRows?.let { hookState.toMessages(it, hostFragment()) }.orEmpty()
            if (rows.isNotEmpty()) applyMessages(rows, replace = false)
            updateState { it.copy(loadingOlder = false) }
        }
    }

    fun upsertMessagesFromHost(hostRows: Iterable<*>?) {
        val rawRows = hostRows?.toList() ?: return
        if (rawRows.isEmpty()) return
        runOnMain {
            val rows = hookState.toMessages(rawRows, hostFragment())
            val relevantRows = if (hasHostListSnapshot) {
                val keys = currentState.messages.mapTo(HashSet()) { it.key }
                rows.filter { it.key in keys }
            } else {
                rows
            }
            if (relevantRows.isNotEmpty()) {
                applyMessages(relevantRows, replace = false)
            }
        }
    }

    fun upsertMessageFromHost(hostRow: Any?) {
        if (hostRow == null) return
        upsertMessagesFromHost(listOf(hostRow))
    }

    fun removeMessagesByIds(hostIds: Iterable<*>?) {
        val ids = hostIds
            ?.mapNotNull { (it as? Number)?.toLong() }
            ?.toHashSet()
            ?: return
        if (ids.isEmpty()) return
        runOnMain {
            pendingMessages.entries.removeAll { it.value.msgId in ids }
            messageViewRefs.entries.removeAll { it.key in currentState.messages
                .filter { message -> message.msgId in ids }
                .map { message -> message.key }
                .toHashSet()
            }
            val nextRows = currentState.messages.filterNot { it.msgId in ids }
            updateState { state ->
                state.copy(messages = nextRows, loading = false)
            }
            publishMessages(nextRows)
        }
    }

    fun clearMessages() {
        runOnMain {
            pendingMessages.clear()
            messageViewRefs.clear()
            updateState { state ->
                state.copy(messages = emptyList(), loading = false, loadingOlder = false)
            }
            publishMessages(emptyList())
        }
    }

    override fun navigateBack() {
        if (suppressHostExitAnimation) return
        if (_avatarProfile.value != null) {
            _avatarProfile.value = null
            return
        }
        _chatDetailsPage.value?.let { page ->
            _chatDetailsPage.value = if (page == AioChatDetailsPage.Info) null else AioChatDetailsPage.Info
            return
        }
        runCatching {
            if (viewPagerRef.get().moveToPreviousAIOFrame()) {
                return
            }
            suppressHostExitAnimation = true
            val popped = hostFragmentRef.get()?.popWatchFragment() == true
            if (popped) {
                clearTransientStateForExit()
                AioRuntimeStore.mainHandler.postDelayed({
                    suppressHostExitAnimation = false
                    if (!AioRuntimeStore.hasActiveAioSurface()) AioRuntimeStore.restoreHomeComposeAfterAio()
                }, RELEASE_AIO_AFTER_BACK_DELAY_MS)
            } else suppressHostExitAnimation = false
        }.onFailure {
            suppressHostExitAnimation = false
            clearTransientStateForExit()
            AioRuntimeStore.releaseAioSurfaceForHome()
            module.logHook(Log.WARN, "AIO compose back failed", it)
        }
    }

    override fun openPeerPanel() {
        if (currentState.peer.chatType in SINGLE_CHAT_TYPE..GROUP_CHAT_TYPE) {
            _chatDetailsPage.value = AioChatDetailsPage.Info
        }
    }

    override fun openAvatarProfile(message: AioMessage) {
        val state = currentState
        val peer = state.peer
        val group = peer.chatType == GROUP_CHAT_TYPE
        val privatePeer = !message.isSelf && peer.chatType == SINGLE_CHAT_TYPE
        val uid = message.senderUid.ifBlank { peer.peerId.takeIf { privatePeer }.orEmpty() }
        val number = message.senderUin.takeIf { it > 0L }
            ?: (peer.chatUin.takeIf { it > 0L } ?: state.peerNumber)?.takeIf { privatePeer }
            ?: 0L
        if (uid.isBlank() && number == 0L && !message.isSelf) {
            hookState.showHostToast("暂无该发送者的个人资料")
            return
        }
        val avatar = message.avatar ?: AvatarSpec(1, uid, number, WeakReference(hostFragment()))
        _avatarProfile.value = AioProfileTarget(
            avatar = avatar.copy(uid = uid, uin = number),
            displayName = message.senderName.takeUnless { it == message.senderUid }.orEmpty().ifBlank {
                when {
                    message.isSelf -> "我"
                    privatePeer -> peer.chatNick.orEmpty().ifBlank { "联系人" }
                    group -> "群成员"
                    else -> "联系人"
                }
            },
            isSelf = message.isSelf,
            groupCode = peer.chatUin.takeIf { group && it > 0L },
            groupName = peer.chatNick.takeIf { group }
        )
    }

    override suspend fun loadAvatarProfile(target: AioProfileTarget): AioPersonProfile =
        chatDetails.loadAvatarProfile(target)

    override suspend fun requestAvatarFriend(profile: AioPersonProfile, message: String): AioFriendRequestResult {
        val target = checkNotNull(_avatarProfile.value)
        check(!target.isSelf && target.groupCode != null && profile.isFriend == false)
        return chatDetails.requestFriend(profile, message)
    }

    override fun openAvatarChat(profile: AioPersonProfile) {
        val target = _avatarProfile.value ?: return
        if (target.isSelf || target.groupCode == null || profile.isFriend != true) return
        runCatching {
            chatDetails.openPrivateChat(checkNotNull(hostFragment()), profile, target.displayName)
            _avatarProfile.value = null
        }.onFailure {
            module.logHook(Log.WARN, "Unable to open a private chat from the group member profile", it)
            hookState.showHostToast("打开私聊失败，请重试")
        }
    }

    override fun showChatDetailsPage(page: AioChatDetailsPage) {
        if (_chatDetailsPage.value != null && currentState.peer.chatType == GROUP_CHAT_TYPE) {
            _chatDetailsPage.value = page
        }
    }

    override suspend fun loadChatInfo(): AioChatInfo = chatDetails.loadInfo(currentState.peer)

    override suspend fun loadGroupMembers(): List<AioGroupMember> =
        chatDetails.loadGroupMembers(currentState.peer.chatUin, hostFragment())

    override suspend fun loadGroupAnnouncements(): List<AioGroupAnnouncement> =
        chatDetails.loadAnnouncements(currentState.peer.chatUin)

    override suspend fun updateChatSetting(setting: AioChatSetting, enabled: Boolean) {
        chatDetails.updateChatSetting(currentState.peer, setting, enabled)
    }

    override fun updateDraft(value: String) {
        updateState { state -> state.copy(draft = value) }
    }

    override fun sendDraft() {
        val text = currentState.draft.trim()
        val listVb = hostAioListVbRef?.get() ?: AioRuntimeStore.latestAioListVb?.get()
        val inputBar = inputBarControllerRef?.get()
            ?: AioRuntimeStore.latestInputBarController?.get()
        if (text.isNotBlank()) {
            updateDraft("")
        }
        val sent = if (text.isBlank()) {
            false
        } else {
            runCatching {
                hookState.trySendText(rootRef.get(), listVb, inputBar, text)
            }.onFailure {
                module.logHook(Log.WARN, "AIO compose send failed", it)
            }.getOrDefault(false)
        }
        if (sent) {
            updateState { state ->
                state.copy(scrollToBottomRequest = state.scrollToBottomRequest + 1L)
            }
        }
    }

    override fun sendImage(path: String): Boolean {
        return runCatching {
            hookState.sendImage(currentState.peer, path)
        }.onFailure {
            module.logHook(Log.WARN, "AIO compose image send failed path=$path", it)
        }.getOrDefault(false)
    }

    override fun pickImageFromAlbum() {
        val opened = clickHostMediaEntry("相册")
        if (!opened) {
            hookState.showHostToast("打开相册失败")
        }
    }

    override fun captureImage() {
        val opened = clickHostMediaEntry("拍照")
        if (!opened) {
            hookState.showHostToast("打开相机失败")
        }
    }

    override fun startVoiceCall(): Boolean = startAvCall(isVideo = false)

    override fun startVideoCall(): Boolean = startAvCall(isVideo = true)

    override fun openEmojiPanel() {
        val inputBar = inputBarControllerRef?.get()
            ?: AioRuntimeStore.latestInputBarController?.get()
        runCatching {
            hookState.tryOpenEmoji(rootRef.get(), hostAioListVbRef?.get(), inputBar)
        }.onFailure {
            module.logHook(Log.WARN, "AIO compose emoji click failed", it)
        }
    }

    override fun sendCustomPbMessage(json: String): Boolean {
        return runCatching {
            hookState.sendCustomPbMessage(currentState.peer, json)
        }.onFailure {
            module.logHook(Log.WARN, "AIO compose custom PbSendMsg failed", it)
        }.getOrDefault(false)
    }

    override fun requestEmotionCategories() {
        if (emotionLoadStarted && currentState.emotionCategories.isNotEmpty()) {
            return
        }
        emotionLoadStarted = true
        runCatching {
            val categories = hookState.loadInitialEmotionCategories()
            updateState { state -> state.copy(emotionCategories = categories) }
            hookState.loadFavoriteEmotionItems { items ->
                replaceEmotionCategory(
                    AioEmotionCategory(
                        key = EMOTION_CATEGORY_FAVORITE,
                        title = "收藏",
                        items = items,
                        loading = false
                    )
                )
            }
            hookState.loadHotEmotionItems { items ->
                replaceEmotionCategory(
                    AioEmotionCategory(
                        key = EMOTION_CATEGORY_HOT,
                        title = "热门",
                        items = items,
                        loading = false
                    )
                )
            }
        }.onFailure {
            emotionLoadStarted = false
            module.logHook(Log.WARN, "AIO compose emotion load failed", it)
            updateState { state ->
                state.copy(
                    emotionCategories = listOf(
                        AioEmotionCategory(EMOTION_CATEGORY_FAVORITE, "收藏"),
                        AioEmotionCategory(EMOTION_CATEGORY_SYSTEM, "表情"),
                        AioEmotionCategory(EMOTION_CATEGORY_BIG_SYSTEM, "大表情"),
                        AioEmotionCategory(EMOTION_CATEGORY_HOT, "热门")
                    )
                )
            }
        }
    }

    override fun clickEmotion(item: AioEmotionItem): Boolean {
        if (item.isPictureEmotion()) {
            val path = item.cachedEmotionPicturePath()
            if (path == null) return requestEmotionPicture(item, send = true)
            return sendLoadedEmotion(item.copy(localPath = path, resultPath = path))
        }
        return sendLoadedEmotion(item)
    }

    private fun sendLoadedEmotion(item: AioEmotionItem): Boolean {
        val sent = runCatching {
            val listVb = hostAioListVbRef?.get()
                ?: AioRuntimeStore.latestAioListVb?.get()
                    ?.takeIf { AioRuntimeStore.latestBinding?.get() === this }
            hookState.sendEmotion(listVb, hostFragment(), item)
        }.onFailure {
            module.logHook(Log.WARN, "AIO compose emotion send failed", it)
        }.getOrDefault(false)
        if (!sent) hookState.showHostToast("表情发送失败")
        return sent
    }

    override fun ensureEmotionPreview(item: AioEmotionItem) {
        if (!item.isPictureEmotion() || item.cachedEmotionPicturePath() != null) return
        requestEmotionPicture(item, send = false)
    }

    private fun requestEmotionPicture(item: AioEmotionItem, send: Boolean): Boolean {
        pendingEmotionDownloads[item.key]?.let { pending ->
            if (send) pending.send = true
            return true
        }
        val fragment = hostFragment()
        val request = EmotionDownload(send)
        pendingEmotionDownloads[item.key] = request
        val started = runCatching {
            hookState.downloadEmotionPicture(item) { path ->
                if (pendingEmotionDownloads[item.key] !== request) return@downloadEmotionPicture
                pendingEmotionDownloads.remove(item.key)
                if (fragment !== hostFragment()) return@downloadEmotionPicture
                if (path != null) {
                    val updated = item.copy(localPath = path, resultPath = path)
                    updateEmotionItem(updated)
                    if (request.send) sendLoadedEmotion(updated)
                } else if (request.send) {
                    hookState.showHostToast("表情下载失败，请重试")
                }
            }
        }.onFailure {
            module.logHook(Log.WARN, "AIO compose emotion download failed", it)
        }.getOrDefault(false)
        if (!started) {
            pendingEmotionDownloads.remove(item.key)
            if (send) hookState.showHostToast("表情下载失败，请重试")
        }
        return started
    }

    private class EmotionDownload(var send: Boolean)

    override fun getEmotionPreviewDrawable(item: AioEmotionItem): Drawable? {
        return hookState.getEmotionPreviewDrawable(item)
    }

    override fun createEmotionPreviewView(context: Context, item: AioEmotionItem): View? {
        return hookState.createEmotionPreviewView(context, item)
    }

    override fun reloadEmotionPreview(view: View, item: AioEmotionItem) {
        hookState.reloadEmotionPreview(view, item)
    }

    override fun loadOlderMessages() {
        val repo = hostMsgRepoRef?.get() ?: return
        if (currentState.loadingOlder || currentState.messages.isEmpty()) return

        val requestId = ++loadOlderRequestId
        updateState { state -> state.copy(loadingOlder = true) }
        val requested = runCatching {
            hookState.requestLoadOlderMessages(repo)
        }.onFailure {
            module.logHook(Log.WARN, "AIO compose load older failed", it)
        }.getOrDefault(false)
        if (!requested) {
            updateState { state -> state.copy(loadingOlder = false) }
            return
        }
        AioRuntimeStore.mainHandler.postDelayed({
            if (loadOlderRequestId == requestId && currentState.loadingOlder) {
                updateState { state -> state.copy(loadingOlder = false) }
            }
        }, LOAD_OLDER_TIMEOUT_MS)
    }

    override fun syncHostVisibleMessages(messageKeys: List<String>) {
        if (messageKeys.isEmpty()) return
        val visibleMessages = messageKeys.mapNotNull { key ->
            currentState.messages.firstOrNull { it.key == key }
        }
        visibleMessages.forEach { requestOriginalImage(it) }
        if (visibleMessages.any { it.needsMediaRefreshPoll() }) {
            schedulePendingMediaRefresh(currentState.messages)
        }
        if (pendingHostAction != null) return
        val target = visibleMessages.firstOrNull { message ->
            message.needsHostBinding() && resolvePreviewMessageView(message) == null
        } ?: return
        val sequence = ++hostListSyncSequence
        HOST_LIST_SYNC_DELAYS_MS.forEach { delayMs ->
            AioRuntimeStore.mainHandler.postDelayed({
                if (hostListSyncSequence != sequence) return@postDelayed
                val listView = hostListViewRef?.get() ?: return@postDelayed
                val position = readHostMessagePosition(target)
                if (position < 0 || !hookState.scrollListToPosition(listView, position)) return@postDelayed
                AioRuntimeStore.mainHandler.postDelayed({
                    if (hostListSyncSequence != sequence) return@postDelayed
                    if (findVisiblePreviewMessageView(target) != null) {
                        scheduleRenderRefresh()
                    }
                }, HOST_LIST_BIND_DELAY_MS)
            }, delayMs)
        }
    }

    override fun updateScrollSnapshot(firstVisibleMessageKey: String, firstVisibleMessageOffset: Int) {
        if (currentState.firstVisibleMessageKey == firstVisibleMessageKey &&
            currentState.firstVisibleMessageOffset == firstVisibleMessageOffset
        ) {
            return
        }
        updateState { state ->
            state.copy(
                firstVisibleMessageKey = firstVisibleMessageKey,
                firstVisibleMessageOffset = firstVisibleMessageOffset
            )
        }
    }

    override fun consumeScrollToBottomRequest(request: Long): Boolean {
        val state = currentState
        if (request != state.scrollToBottomRequest || request <= state.consumedScrollToBottomRequest) {
            return false
        }
        updateState { it.copy(consumedScrollToBottomRequest = request) }
        return true
    }

    private fun copyMessageText(text: String) {
        val clipboard = rootRef.get()?.context?.getSystemService(ClipboardManager::class.java) ?: return
        runCatching { clipboard.setPrimaryClip(ClipData.newPlainText("聊天消息", text)) }
            .onSuccess { if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) hookState.showHostToast("已复制") }
            .onFailure { hookState.showHostToast("复制失败") }
    }

    override fun clickMessage(message: AioMessage, onPreviewFallback: () -> Unit) {
        when (message.renderKind) {
            AioMessageKind.Wallet -> {
                if (!hookState.clickWalletMessage(currentState.peer, message)) {
                    withHostMessageView(message) { it.performBestClick() }
                }
            }

            AioMessageKind.Voice -> {
                withHostMessageView(message) { itemView ->
                    if (itemView != null && !message.isVoicePlayable()) {
                        pendingVoiceAutoPlayKeys += message.key
                    }
                    itemView.performBoundVoiceClick()
                }
            }

            AioMessageKind.Image,
            AioMessageKind.Giphy -> {
                requestOriginalImage(message, retry = true)
                onPreviewFallback()
            }

            AioMessageKind.FaceBubble -> withHostMessageView(message) { it.performBoundMediaClick() }

            AioMessageKind.Video -> withHostMessageView(message) { it.performBoundVideoClick() }

            else -> Unit
        }
    }

    override fun doubleTapAvatar(message: AioMessage) {
        val sent = sendPai(message)
        if (!sent) {
            hookState.showHostToast(
                "戳一戳失败: ${message.senderName.ifBlank { message.senderUid.ifBlank { message.senderUin.toString() } }}"
            )
            module.logHook(
                Log.WARN,
                "AIO compose pai failed key=${message.key} senderUid=${message.senderUid} senderUin=${message.senderUin}"
            )
        }
    }

    override fun longClickMessage(message: AioMessage, anchor: IntOffset) {
        dismissLongPressMenu()
        val press = MessageLongPress(anchor, message.copyText ?: message.text.takeIf {
            message.renderKind == AioMessageKind.Text && it.isNotBlank()
        })
        pendingLongPress = press
        withHostMessageView(message) { itemView ->
            if (pendingLongPress !== press) return@withHostMessageView
            val handled = itemView.performBestLongClick().clicked
            if (!handled && pendingLongPress === press) {
                showMessageLongPressMenu(anchor, emptyList(), emptyList())
            } else if (pendingLongPress === press) {
                AioRuntimeStore.mainHandler.postDelayed({
                    if (pendingLongPress === press) publishMessageLongPressMenu(press, anchor, emptyList(), emptyList())
                }, HOST_MENU_WAIT_MS)
            }
        }
    }

    override fun sendPai(toUin: String, peerUin: String, chatType: Int): Boolean {
        if (chatType != currentState.peer.chatType) {
            hookState.showHostToast("戳一戳失败: chatType 不匹配")
            return false
        }
        val currentPeer = currentState.peer
        val samePeer =
            peerUin == currentPeer.peerId ||
                (currentPeer.chatUin > 0L && peerUin == currentPeer.chatUin.toString())
        if (!samePeer) {
            hookState.showHostToast("戳一戳失败: peerUin 不匹配")
            return false
        }
        val target = currentState.messages
            .asReversed()
            .firstOrNull { message ->
                !message.isSelf &&
                    (toUin == message.senderUid ||
                        (message.senderUin > 0L && toUin == message.senderUin.toString()))
            }
        return sendPai(
            targetUid = target?.senderUid ?: toUin,
            targetUin = target?.senderUin ?: toUin.toLongOrNull() ?: 0L
        )
    }

    override fun showLongPressMenu(anchor: IntOffset, items: List<AioLongPressMenuItem>) {
        if (items.isEmpty()) {
            dismissLongPressMenu()
            return
        }
        updateState { state ->
            state.copy(
                longPressMenu = AioLongPressMenuState(
                    anchorX = anchor.x,
                    anchorY = anchor.y,
                    items = items
                )
            )
        }
    }

    fun showMessageLongPressMenu(
        anchor: IntOffset,
        items: List<AioLongPressMenuItem>,
        actions: List<() -> Unit>
    ) {
        val press = pendingLongPress
        pendingLongPress = null
        publishMessageLongPressMenu(press, anchor, items, actions)
    }

    private fun publishMessageLongPressMenu(
        press: MessageLongPress?,
        anchor: IntOffset,
        items: List<AioLongPressMenuItem>,
        actions: List<() -> Unit>
    ) {
        val copyText = press?.copyText
        if (copyText != null && items.none { it.label == "复制" }) {
            activeLongPressActions = listOf<() -> Unit>({ copyMessageText(copyText) }) + actions
            showLongPressMenu(press.anchor, listOf(AioLongPressMenuItem("复制")) + items)
        } else {
            activeLongPressActions = actions
            showLongPressMenu(press?.anchor ?: anchor, items)
        }
    }

    override fun dismissLongPressMenu() {
        pendingLongPress = null
        activeLongPressActions = emptyList()
        updateState { state -> state.copy(longPressMenu = null) }
    }

    override fun selectLongPressMenu(index: Int) {
        val action = activeLongPressActions.getOrNull(index)
        dismissLongPressMenu()
        action?.invoke()
    }

    private data class MessageLongPress(val anchor: IntOffset, val copyText: String?)

    override fun createAvatarView(context: Context, spec: AvatarSpec?): View {
        return hookState.createAvatarView(context, spec)
    }

    override fun reloadAvatar(view: View, spec: AvatarSpec?) {
        hookState.loadAvatar(view, spec)
    }

    override fun createHostMessagePreviewView(context: Context, message: AioMessage): View? {
        val itemView = resolvePreviewMessageView(message) ?: return null
        return itemView.findHostMediaSource()
    }

    private fun startAvCall(isVideo: Boolean): Boolean {
        val peer = currentState.peer
        if (peer.chatType != SINGLE_CHAT_TYPE) {
            return false
        }
        return runCatching {
            QavRuntimeStore.rememberOutgoingCall(isVideo)
            hookState.startAvCall(hostFragment(), peer, isVideo)
        }.onFailure {
            module.logHook(
                Log.WARN,
                "AIO compose ${if (isVideo) "video" else "voice"} call failed peer=${peer.peerId}",
                it
            )
            QavRuntimeStore.clearOutgoingCall()
        }.getOrDefault(false)
    }

    private fun updateState(transform: (AioUiState) -> AioUiState) {
        val next = transform(_uiState.value)
        _uiState.value = next
        AioRuntimeStore.snapshotsByPeer[next.peer.stableKey()] = next
    }

    private fun clearScrollSnapshotForExit() {
        updateState { state ->
            state.copy(
                firstVisibleMessageKey = null,
                firstVisibleMessageOffset = 0,
                loadingOriginalImageKeys = emptySet(),
                consumedScrollToBottomRequest = state.scrollToBottomRequest
            )
        }
    }

    private fun replaceEmotionCategory(category: AioEmotionCategory) {
        runOnMain {
            updateState { state ->
                val next = state.emotionCategories.map { old ->
                    if (old.key == category.key) category else old
                }
                state.copy(emotionCategories = next)
            }
        }
    }

    private fun updateEmotionItem(item: AioEmotionItem) {
        runOnMain {
            updateState { state ->
                val nextCategories = state.emotionCategories.map { category ->
                    var changed = false
                    val nextItems = category.items.map { current ->
                        if (current.key == item.key) {
                            changed = true
                            item
                        } else {
                            current
                        }
                    }
                    if (changed) category.copy(items = nextItems) else category
                }
                state.copy(emotionCategories = nextCategories)
            }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            AioRuntimeStore.mainHandler.post(block)
        }
    }

    private fun applyMessages(rows: List<AioMessage>, replace: Boolean) {
        val previousRows = currentState.messages
        val previousByKey = previousRows.associateBy { it.key }
        val nextByKey = LinkedHashMap<String, AioMessage>()
        if (!replace) {
            nextByKey.putAll(previousByKey)
        }
        rows.forEach { message ->
            rememberMessageView(message)
            val oldOriginalPath = previousByKey[message.key]?.media?.originalImagePath
            val media = message.media
            val updatedMedia = if (media != null && media.imageElementId != 0L &&
                media.originalImagePath.usableOriginalImagePath() == null &&
                oldOriginalPath.usableOriginalImagePath() != null
            ) {
                media.copy(originalImagePath = oldOriginalPath)
            } else {
                media
            }
            nextByKey[message.key] = message.copy(
                media = updatedMedia,
                itemViewRef = null,
                replyPreview = message.replyPreview ?: previousByKey[message.key]?.replyPreview
            )
        }

        val nextRows = nextByKey.values
            .toList()
            .dedupeSemanticMessages()
            .sortedOldestFirst()
        val visibleKeys = nextRows.mapTo(HashSet()) { it.key }
        messageViewRefs.keys.retainAll(visibleKeys)
        requestedOriginalImages.retainAll(visibleKeys)
        val changed = !previousRows.sameMessageUi(nextRows)
        updateState { state ->
            val peerNumber = state.peerNumber ?: if (
                state.peer.chatType == SINGLE_CHAT_TYPE && state.peer.chatUin <= 0L
            ) {
                rows.lastOrNull { !it.isSelf && it.senderUid == state.peer.peerId && it.senderUin > 0L }
                    ?.senderUin
            } else {
                null
            }
            if (!state.loading && !changed && peerNumber == state.peerNumber) {
                state
            } else {
                state.copy(
                    messages = nextRows,
                    loading = false,
                    peerNumber = peerNumber
                )
            }
        }
        if (changed) publishMessages(nextRows)
        triggerPendingVoiceAutoPlay(nextRows)
        schedulePendingMediaRefresh(nextRows)
        requestMissingMemberInfo(nextRows)
    }

    private fun flushMessages() {
        if (pendingMessages.isEmpty()) return
        val rows = pendingMessages.values.toList()
        pendingMessages.clear()
        applyMessages(rows, replace = false)
    }

    private fun requestMissingMemberInfo(rows: List<AioMessage>) {
        val peer = currentState.peer
        val groupCode = peer.groupCode() ?: return
        val missingUids = rows.asSequence()
            .filter { it.badges.isEmpty() }
            .map { it.senderUid }
            .filter { it.isNotBlank() && pendingMemberInfoUids.add(it) }
            .toList()
        if (missingUids.isEmpty()) return
        val requested = hookState.requestGroupMemberInfo(groupCode, missingUids) { infos ->
            runOnMain {
                val fragment = hostFragment() ?: return@runOnMain
                if (AioRuntimeStore.findBindingForFragment(fragment) !== this ||
                    currentState.peer.groupCode() != groupCode
                ) return@runOnMain
                pendingMemberInfoUids.removeAll(infos.keys)
                AioRuntimeStore.mergeMemberInfoCache(groupCode, infos)
                val operation = hostListOperationRef?.get() ?: return@runOnMain
                runCatching { hookState.readListUiMessages(operation) }
                    .getOrNull()?.let(::upsertMessagesFromHost)
            }
        }
        if (!requested) {
            pendingMemberInfoUids.removeAll(missingUids.toSet())
        }
    }

    private fun publishMessages(rows: List<AioMessage>) {
        _pagingMessages.value = PagingData.from(rows)
    }

    private fun requestOriginalImage(message: AioMessage, retry: Boolean = false) {
        val media = message.media ?: return
        val peer = currentState.peer
        val key = message.key
        if (media.imageElementId == 0L || message.msgId == 0L || peer.peerId.isBlank() ||
            media.originalImagePath.usableOriginalImagePath() != null ||
            key in currentState.loadingOriginalImageKeys
        ) return
        if (!requestedOriginalImages.add(key) && !retry) return

        updateState { it.copy(loadingOriginalImageKeys = it.loadingOriginalImageKeys + key) }
        originalImageScope.launch {
            try {
                val path = hookState.downloadOriginalImage(peer, message) ?: return@launch
                if (currentState.peer != peer) return@launch
                val rows = currentState.messages.map { row ->
                    if (row.key == key && row.media?.imageElementId == media.imageElementId) {
                        row.copy(media = row.media.copy(originalImagePath = path))
                    } else {
                        row
                    }
                }
                updateState { it.copy(messages = rows, renderRevision = it.renderRevision + 1L) }
                publishMessages(rows)
            } finally {
                updateState { it.copy(loadingOriginalImageKeys = it.loadingOriginalImageKeys - key) }
            }
        }
    }

    private fun currentHostListVb(): Any? {
        return hostAioListVbRef?.get() ?: AioRuntimeStore.latestAioListVb?.get()
    }

    private fun sendPai(message: AioMessage): Boolean {
        return sendPai(message.senderUid, message.senderUin)
    }

    private fun sendPai(targetUid: String, targetUin: Long): Boolean {
        return runCatching {
            hookState.sendPai(
                peer = currentState.peer,
                targetUin = targetUin.takeIf { it > 0L } ?: targetUid.toLongOrNull() ?: 0L
            )
        }.onFailure {
            hookState.showHostToast("戳一戳失败: ${it.javaClass.simpleName}")
            module.logHook(
                Log.WARN,
                "AIO compose pai send failed chatType=${currentState.peer.chatType} targetUid=$targetUid targetUin=$targetUin",
                it
            )
        }.getOrDefault(false)
    }

    private fun schedulePendingMediaRefresh(rows: List<AioMessage>) {
        if (rows.none { it.needsMediaRefreshPoll() }) return
        val sequence = ++mediaRefreshSequence
        repeat(20) { index ->
            AioRuntimeStore.mainHandler.postDelayed({
                if (mediaRefreshSequence != sequence) return@postDelayed
                updateState { state ->
                    state.copy(renderRevision = state.renderRevision + 1L)
                }
            }, 500L * (index + 1))
        }
    }

    private fun triggerPendingVoiceAutoPlay(rows: List<AioMessage>) {
        if (pendingVoiceAutoPlayKeys.isEmpty()) return
        val readyMessages = rows.filter { message ->
            message.key in pendingVoiceAutoPlayKeys && message.renderKind == AioMessageKind.Voice &&
                message.isVoicePlayable()
        }
        if (readyMessages.isEmpty()) return
        readyMessages.forEach { message ->
            pendingVoiceAutoPlayKeys.remove(message.key)
            val itemView = messageViewRefs[message.key]?.get() ?: return@forEach
            AioRuntimeStore.mainHandler.postDelayed({
                itemView.performBoundVoiceClick()
            }, 120L)
        }
    }

    private fun rememberMessageView(message: AioMessage) {
        val view = message.itemViewRef?.get() ?: return
        if (messageViewRefs[message.key]?.get() === view) return
        messageViewRefs[message.key] = WeakReference(view)
        scheduleRenderRefresh()
    }

    private fun resolvePreviewMessageView(message: AioMessage): View? {
        messageViewRefs[message.key]?.get()?.takeIf { it.isUsableHostPreviewView() }?.let { return it }
        messageViewRefs.remove(message.key)
        return findVisiblePreviewMessageView(message)
    }

    private fun findVisiblePreviewMessageView(message: AioMessage): View? {
        val listView = hostListViewRef?.get() ?: return null
        val itemView = findBoundMessageItemView(listView, message) ?: return null
        if (!itemView.isUsableHostPreviewView()) return null
        if (messageViewRefs[message.key]?.get() !== itemView) {
            messageViewRefs[message.key] = WeakReference(itemView)
        }
        return itemView
    }

    private fun withHostMessageView(message: AioMessage, action: (View?) -> Unit) {
        cancelPendingHostAction()
        hostListSyncSequence++
        val listView = hostListViewRef?.get()?.takeIf { AioRuntimeStore.findBindingForView(it) === this }
        if (listView == null) {
            action(null)
            return
        }
        val itemView = findBoundMessageItemView(listView, message)
        if (itemView.isUsableHostActionView()) {
            action(itemView)
            return
        }
        val position = readHostMessagePosition(message)
        if (position < 0 || !hookState.scrollListToPosition(listView, position)) {
            action(null)
            return
        }

        var remainingAttempts = HOST_ACTION_BIND_ATTEMPTS
        val retry = object : Runnable {
            override fun run() {
                if (pendingHostAction !== this) return
                if (hostListViewRef?.get() !== listView ||
                    AioRuntimeStore.findBindingForView(listView) !== this@AioBinding ||
                    currentState.messages.none { it.key == message.key }
                ) {
                    pendingHostAction = null
                    return
                }
                val target = findBoundMessageItemView(listView, message)
                    ?.takeIf { it.isUsableHostActionView() }
                if (target != null || --remainingAttempts == 0) {
                    pendingHostAction = null
                    action(target)
                } else {
                    AioRuntimeStore.mainHandler.postDelayed(this, HOST_LIST_BIND_DELAY_MS)
                }
            }
        }
        pendingHostAction = retry
        AioRuntimeStore.mainHandler.postDelayed(retry, HOST_LIST_BIND_DELAY_MS)
    }

    private fun cancelPendingHostAction() {
        pendingHostAction?.let(AioRuntimeStore.mainHandler::removeCallbacks)
        pendingHostAction = null
    }

    private fun readHostMessageRows(): List<*>? {
        val operation = hostListOperationRef?.get() ?: return null
        return runCatching { hookState.readListUiMessages(operation) }.getOrNull()
    }

    private fun readHostMessagePosition(message: AioMessage): Int {
        val rows = readHostMessageRows() ?: return -1
        return rows.indexOfFirst { runCatching { hookState.messageKeyOf(it) }.getOrNull() == message.key }
    }

    private fun findBoundMessageItemView(listView: View, message: AioMessage): View? {
        val recyclerView = listView as? ViewGroup ?: return null
        val hostRows by lazy(LazyThreadSafetyMode.NONE) { readHostMessageRows() }
        for (index in 0 until recyclerView.childCount) {
            val child = recyclerView.getChildAt(index) ?: continue
            val position = hookState.readChildAdapterPosition(listView, child)
            if (position < 0) continue
            val holderKey = hookState.readChildMessageKey(listView, child)
            val key = holderKey ?: runCatching {
                hookState.messageKeyOf(hostRows?.getOrNull(position))
            }.getOrNull()
            if (key == message.key) {
                return child
            }
        }
        return null
    }

    private fun scheduleRenderRefresh() {
        if (renderRefreshScheduled) return
        renderRefreshScheduled = true
        AioRuntimeStore.mainHandler.postDelayed({
            renderRefreshScheduled = false
            updateState { state ->
                state.copy(renderRevision = state.renderRevision + 1L)
            }
        }, RENDER_REFRESH_DELAY_MS)
    }

    private fun clickHostMediaEntry(label: String): Boolean {
        val viewPager = viewPagerRef.get() ?: return false
        return runCatching {
            viewPager.setViewPagerCurrentItem(MENU_PAGE_INDEX, true)
            AioRuntimeStore.mainHandler.postDelayed({
                val clicked = runCatching {
                    val target = viewPager.findHostMenuEntryClickTarget(label)
                        ?: rootRef.get()?.findHostMenuEntryClickTarget(label)
                    when {
                        target == null -> false
                        target.performClick() -> true
                        else -> target.invokeBoundClickListener().clicked
                    }
                }.onFailure {
                    module.logHook(Log.WARN, "AIO compose click host media entry failed label=$label", it)
                }.getOrDefault(false)
                if (!clicked) {
                    hookState.showHostToast("打开${label}失败")
                }
            }, HOST_MEDIA_CLICK_DELAY_MS)
            true
        }.onFailure {
            module.logHook(Log.WARN, "AIO compose schedule host media entry failed label=$label", it)
        }.getOrDefault(false)
    }

    private fun View?.moveToPreviousAIOFrame(): Boolean {
        if (this == null) return false
        val currentItem = readCurrentViewPagerItem() ?: return false
        if (currentItem <= 0) return false
        setViewPagerCurrentItem(currentItem - 1, true)
        return true
    }

    private fun Any.popWatchFragment(): Boolean {
        val navHost = hookState.classLoader.loadClass("androidx.navigation.fragment.NavHostFragment")
        val controller = navHost.getMethod("U", hookState.fragmentClass).invoke(null, this) ?: return false
        return controller.javaClass.getMethod("j").invoke(controller) == true
    }

    private companion object {
        const val MESSAGE_FLUSH_DELAY_MS = 48L
        const val RENDER_REFRESH_DELAY_MS = 80L
        const val LOAD_OLDER_TIMEOUT_MS = 15_000L
        const val RELEASE_AIO_AFTER_BACK_DELAY_MS = 120L
        const val HOST_MEDIA_CLICK_DELAY_MS = 180L
        val HOST_LIST_SYNC_DELAYS_MS = longArrayOf(48L, 144L, 288L)
        const val HOST_LIST_BIND_DELAY_MS = 72L
        const val HOST_MENU_WAIT_MS = 400L
        const val HOST_ACTION_BIND_ATTEMPTS = 4
        const val SINGLE_CHAT_TYPE = 1
        const val GROUP_CHAT_TYPE = 2
        const val EMOTION_CATEGORY_FAVORITE = "favorite"
        const val EMOTION_CATEGORY_SYSTEM = "system"
        const val EMOTION_CATEGORY_BIG_SYSTEM = "big-system"
        const val EMOTION_CATEGORY_HOT = "hot"
    }
}

private fun AioMessage.isVoicePlayable(): Boolean {
    if (renderKind != AioMessageKind.Voice) return false
    val path = media?.localPath?.trim().orEmpty()
    if (path.isBlank()) return false
    return path.startsWith("content://") ||
        path.startsWith("file://") ||
        File(path).exists()
}

private fun AioEmotionItem.isPictureEmotion(): Boolean =
    kind == AioEmotionKind.Favorite || kind == AioEmotionKind.Hot

private fun AioMessage.needsMediaRefreshPoll(): Boolean {
    if (renderKind != AioMessageKind.Image &&
        renderKind != AioMessageKind.Video &&
        renderKind != AioMessageKind.Giphy
    ) {
        return false
    }
    val media = media ?: return false
    if (media.isAnimatedImage && !media.originalImagePath.isNullOrBlank()) {
        return !media.originalImagePath.isUsableMediaPath()
    }
    val previewPath = media.previewPath?.trim().orEmpty()
    val playbackPath = media.playbackPath?.trim().orEmpty()
    val localPath = media.localPath?.trim().orEmpty()
    if (previewPath.isBlank() && playbackPath.isBlank() && localPath.isBlank()) {
        return false
    }
    return !media.hasUsablePreviewPath()
}

private fun AioMessage.needsHostBinding(): Boolean {
    return renderKind == AioMessageKind.Image ||
        renderKind == AioMessageKind.Video ||
        renderKind == AioMessageKind.Giphy ||
        rawKind == AioMessageKind.FaceBubble
}

private fun me.padi.qqlite.revived.shared.model.aio.AioMediaSpec.hasUsablePreviewPath(): Boolean {
    return previewPath.isUsableMediaPath() ||
        playbackPath.isUsableMediaPath() ||
        localPath.isUsableMediaPath()
}

private fun String?.isUsableMediaPath(): Boolean {
    val path = this?.trim()?.takeIf { it.isNotBlank() } ?: return false
    return path.startsWith("content://") ||
        path.startsWith("file://") ||
        File(path).exists()
}

private fun View.findHostMediaSource(): View? {
    findFirstDescendantByClassName(PIC_GROUP_WIDGET_CLASS)
        ?.invokeHostMediaGetter(PIC_VIEW_GETTER)
        ?.let { return it }
    findFirstDescendantByClassName(VIDEO_GROUP_WIDGET_CLASS)
        ?.invokeHostMediaGetter(VIDEO_COVER_GETTER)
        ?.let { return it }
    findFirstDescendantByClassName(FACE_BUBBLE_GROUP_WIDGET_CLASS)
        ?.invokeHostMediaGetter(FACE_EMO_GETTER)
        ?.let { return it }
    findFirstDescendantByClassName(MARKET_FACE_GROUP_WIDGET_CLASS)
        ?.invokeHostMediaGetter(CONTENT_WIDGET_GETTER)
        ?.findLargestHostMediaCandidate()
        ?.let { return it }

    return findLargestHostMediaCandidate()
}

private fun View.findLargestHostMediaCandidate(): View? {
    var bestView: View? = null
    var bestArea = 0
    forEachDescendant { view ->
        val width = view.width.takeIf { it > 0 } ?: view.measuredWidth
        val height = view.height.takeIf { it > 0 } ?: view.measuredHeight
        val area = width * height
        if (area > bestArea && view.isLikelyHostMediaView()) {
            bestView = view
            bestArea = area
        }
        false
    }
    return bestView
}

private fun View.invokeHostMediaGetter(name: String): View? {
    return runCatching { invokeNoArg(name) as? View }.getOrNull()
}

private fun View.isLikelyHostMediaView(): Boolean {
    if (this is ImageView) return width > 12 && height > 12
    val name = javaClass.name.lowercase()
    return width > 12 && height > 12 &&
        (name.contains("image") ||
            name.contains("pic") ||
            name.contains("gif") ||
            name.contains("video") ||
            name.contains("texture") ||
            name.contains("player"))
}

private fun View?.performBestClick(): HostClickResult {
    if (this == null) return HostClickResult(false, "null")
    if (performClick()) return HostClickResult(true, clickTargetName())
    val target = findLargestClickableDescendant()
    return HostClickResult(target?.performClick() == true, target.clickTargetName())
}

private fun View?.performBoundVoiceClick(): HostClickResult {
    if (this == null) return HostClickResult(false, "null")
    val pttGroup = findFirstDescendantByClassName(PTT_GROUP_WIDGET_CLASS) ?: return HostClickResult(
        false,
        "null"
    )
    pttGroup.findFirstDescendantByClassName(PTT_WAVE_VIEW_CLASS)?.let { target ->
        val result = target.invokeBoundClickListener(fallbackToPerformClick = false)
        if (result.clicked) return result
    }
    pttGroup.findFirstClickableDescendantBySimpleName("LinearLayout")?.let { target ->
        val result = target.invokeBoundClickListener(fallbackToPerformClick = false)
        if (result.clicked) return result
    }
    return HostClickResult(false, pttGroup.clickTargetName())
}

private fun View?.performBoundMediaClick(): HostClickResult {
    if (this == null) return HostClickResult(false, "null")
    val mediaView = findHostMediaSource() ?: return HostClickResult(false, "null")
    val directResult = mediaView.invokeBoundClickListener(fallbackToPerformClick = true)
    if (directResult.clicked) return directResult
    generateSequence(mediaView.parent) { parent -> (parent as? View)?.parent }
        .mapNotNull { it as? View }
        .forEach { parentView ->
            val result = parentView.invokeBoundClickListener(fallbackToPerformClick = false)
            if (result.clicked) {
                return result
            }
        }
    return directResult
}

private fun View?.performBoundVideoClick(): HostClickResult {
    if (this == null) return HostClickResult(false, "null")
    if (performClick()) return HostClickResult(true, clickTargetName())
    findLargestClickableDescendant()?.let { target ->
        if (target === this) return@let
        if (target.performClick()) {
            return HostClickResult(true, target.clickTargetName())
        }
    }
    return HostClickResult(false, clickTargetName())
}

private fun View?.performBestAvatarClick(): HostClickResult {
    if (this == null) return HostClickResult(false, "null")
    val target = findPreferredClickableDescendant(
        preferredClassNames = listOf(
            HOST_AVATAR_VIEW_CLASS.lowercase(),
            "avatar",
            "head",
            "profile"
        )
    ) ?: findFirstDescendantByClassName(HOST_AVATAR_VIEW_CLASS)
    return target.invokeBoundClickListener()
}

private fun View?.performBestLongClick(): HostClickResult {
    if (this == null) return HostClickResult(false, "null")
    if (isUsableHostActionView() && runCatching { performLongClick() }.getOrDefault(false)) {
        return HostClickResult(true, clickTargetName())
    }
    val target = findLargestLongClickableDescendant()
    val clicked = (
        target
            ?.takeIf { it.isUsableHostActionView() }
            ?.let { safeTarget -> runCatching { safeTarget.performLongClick() }.getOrDefault(false) }
        ) == true
    return HostClickResult(clicked, target.clickTargetName())
}

private fun View.findLargestClickableDescendant(): View? {
    var bestView: View? = null
    var bestArea = 0
    forEachDescendant { view ->
        if (view !== this && view.isVisible && view.isEnabled &&
            (view.hasOnClickListeners() || view.isClickable)
        ) {
            val area = view.touchArea()
            if (area >= bestArea) {
                bestView = view
                bestArea = area
            }
        }
        false
    }
    return bestView
}

private fun View.findPreferredClickableDescendant(preferredClassNames: List<String>): View? {
    val normalized = preferredClassNames.map { it.lowercase() }
    var bestView: View? = null
    var bestScore = Int.MIN_VALUE
    var bestArea = Int.MIN_VALUE
    forEachDescendant { view ->
        if (view !== this && view.isVisible && view.isEnabled &&
            (view.hasOnClickListeners() || view.isClickable)
        ) {
            val className = view.javaClass.name.lowercase()
            val score = normalized.indexOfFirst { token -> className.contains(token) }
                .let { index -> if (index >= 0) normalized.size - index else Int.MIN_VALUE }
            if (score > bestScore || (score == bestScore && view.touchArea() > bestArea)) {
                bestView = view
                bestScore = score
                bestArea = view.touchArea()
            }
        }
        false
    }
    return bestView?.takeIf { bestScore > Int.MIN_VALUE }
}

private fun View.findFirstClickableDescendantBySimpleName(simpleName: String): View? {
    var matched: View? = null
    forEachDescendant { view ->
        if (view !== this &&
            view.isVisible &&
            view.isEnabled &&
            (view.hasOnClickListeners() || view.isClickable) &&
            view.javaClass.simpleName == simpleName
        ) {
            matched = view
            true
        } else {
            false
        }
    }
    return matched
}

private fun View.findLargestLongClickableDescendant(): View? {
    var bestView: View? = null
    var bestArea = 0
    forEachDescendant { view ->
        if (view !== this && view.isVisible && view.isEnabled && view.isLongClickable) {
            val area = view.touchArea()
            if (area >= bestArea) {
                bestView = view
                bestArea = area
            }
        }
        false
    }
    return bestView
}

private fun View.touchArea(): Int {
    val resolvedWidth = width.takeIf { it > 0 } ?: measuredWidth
    val resolvedHeight = height.takeIf { it > 0 } ?: measuredHeight
    return resolvedWidth * resolvedHeight
}

private fun View?.isUsableHostActionView(): Boolean {
    if (this == null) return false
    return isAttachedToWindow && parent != null
}

private fun View?.isUsableHostPreviewView(): Boolean {
    if (this == null) return false
    return parent != null || isAttachedToWindow
}

private fun View?.invokeBoundClickListener(fallbackToPerformClick: Boolean = true): HostClickResult {
    if (this == null) return HostClickResult(false, "null")
    val listener = readBoundClickListener()
    if (listener != null) {
        runCatching {
            listener.javaClass.getMethod("onClick", View::class.java).invoke(listener, this)
        }.onSuccess {
            return HostClickResult(true, clickTargetName())
        }
    }
    return HostClickResult(if (fallbackToPerformClick) performClick() else false, clickTargetName())
}

private fun View.readBoundClickListener(): Any? {
    val listenerInfo = runCatching {
        View::class.java.getDeclaredMethod("getListenerInfo").apply { isAccessible = true }.invoke(this)
    }.getOrNull() ?: return null
    return runCatching {
        listenerInfo.javaClass.getDeclaredField("mOnClickListener")
            .apply { isAccessible = true }
            .get(listenerInfo)
    }.getOrNull()
}

private fun View?.clickTargetName(): String {
    if (this == null) return "null"
    return "${javaClass.simpleName}{clickable=$isClickable longClickable=$isLongClickable size=${width}x$height}"
}

private fun View.findHostMenuEntryClickTarget(label: String): View? {
    var matched: View? = null
    forEachDescendant { view ->
        if (view is TextView && view.text?.toString() == label) {
            matched = view.parentAsView()?.findMenuEntryClickableChild()
                ?: view.findMenuEntryClickableChild()
                ?: view.parentAsView()
                ?: view
            true
        } else {
            false
        }
    }
    return matched
}

private fun View.findMenuEntryClickableChild(): View? {
    if (isClickable || hasOnClickListeners()) return this
    var matched: View? = null
    forEachDescendant { child ->
        if (child !== this && (child.isClickable || child.hasOnClickListeners())) {
            matched = child
            true
        } else {
            false
        }
    }
    return matched
}

private fun View.parentAsView(): View? = parent as? View

private data class HostClickResult(
    val clicked: Boolean,
    val target: String
)

private fun List<AioMessage>.dedupeSemanticMessages(): List<AioMessage> {
    val deduped = LinkedHashMap<String, AioMessage>()
    for (message in this) {
        val semanticKey = message.semanticIdentityKey()
        val existing = deduped[semanticKey]
        deduped[semanticKey] = if (existing == null) {
            message
        } else {
            existing.preferMoreComplete(message)
        }
    }
    return deduped.values.toList()
}

private fun AioMessage.semanticIdentityKey(): String {
    return when {
        msgId > 0L -> "id:$msgId"
        msgSeq > 0L && msgRandom > 0L -> "seqrand:$senderUin:$msgSeq:$msgRandom"
        msgSeq > 0L -> "seq:$senderUin:$msgSeq"
        else -> buildString {
            append("fallback:")
            append(senderUin)
            append(':')
            append(senderUid)
            append(':')
            append(msgTime)
            append(':')
            append(renderKind.name)
            append(':')
            append(text)
            append(':')
            append(media?.fileName.orEmpty())
            append(':')
            append(media?.playbackPath.orEmpty())
            append(':')
            append(media?.previewPath.orEmpty())
            append(':')
            append(media?.localPath.orEmpty())
        }
    }
}

private fun AioMessage.preferMoreComplete(other: AioMessage): AioMessage {
    val currentScore = completenessScore()
    val otherScore = other.completenessScore()
    return when {
        otherScore > currentScore -> other
        otherScore < currentScore -> this
        other.sortTime > sortTime -> other
        other.msgId > msgId -> other
        else -> this
    }
}

private fun AioMessage.completenessScore(): Int {
    var score = 0
    if (text.isNotBlank()) score += 1
    if (media != null) score += 2
    if (!media?.localPath.isNullOrBlank()) score += 2
    if (!media?.previewPath.isNullOrBlank()) score += 2
    if (!media?.playbackPath.isNullOrBlank()) score += 2
    if (!media?.remoteUrl.isNullOrBlank()) score += 1
    if (avatar != null) score += 1
    if (rawKind != AioMessageKind.Unsupported) score += 1
    if (senderName.isNotBlank()) score += 1
    if (badges.isNotEmpty()) score += 2
    if (replyPreview != null) score += 2
    if (showTimeDivider) score += 1
    return score
}

private const val PIC_GROUP_WIDGET_CLASS =
    "com.tencent.watch.aio_impl.ui.cell.pic.WatchPicGroupWidget"
private const val VIDEO_GROUP_WIDGET_CLASS =
    "com.tencent.watch.aio_impl.ui.cell.video.WatchVideoGroupWidget"
private const val PTT_GROUP_WIDGET_CLASS =
    "com.tencent.watch.aio_impl.ui.cell.ptt.WatchPttCellGroupWidget"
private const val PTT_WAVE_VIEW_CLASS =
    "com.tencent.watch.aio_impl.ui.cell.ptt.PttAudioWaveView"
private const val HOST_AVATAR_VIEW_CLASS =
    "com.tencent.qqnt.avatar.WatchAvatarView"
private const val FACE_BUBBLE_GROUP_WIDGET_CLASS =
    "com.tencent.watch.aio_impl.ui.cell.facebubble.bubble.WatchFaceBubbleGroupWidget"
private const val MARKET_FACE_GROUP_WIDGET_CLASS =
    "com.tencent.watch.aio_impl.ui.cell.marketface.WatchMarketFaceGroupWidget"
private const val PIC_VIEW_GETTER = "getPicView"
private const val VIDEO_COVER_GETTER = "getCoverImage\$aio_impl_release"
private const val FACE_EMO_GETTER = "getEmoIv\$aio_impl_release"
private const val CONTENT_WIDGET_GETTER = "getContentWidget"

private fun List<AioMessage>.sameMessageUi(other: List<AioMessage>): Boolean {
    if (size != other.size) return false
    return indices.all { index -> this[index].sameUi(other[index]) }
}

private fun AioMessage.sameUi(other: AioMessage): Boolean {
    return key == other.key &&
        msgId == other.msgId &&
        msgSeq == other.msgSeq &&
        msgRandom == other.msgRandom &&
        msgTime == other.msgTime &&
        senderUid == other.senderUid &&
        senderUin == other.senderUin &&
        isSelf == other.isSelf &&
        renderKind == other.renderKind &&
        rawKind == other.rawKind &&
        text == other.text &&
        senderName == other.senderName &&
        badges == other.badges &&
        copyText == other.copyText &&
        showTimeDivider == other.showTimeDivider &&
        forwardPreview == other.forwardPreview &&
        arkPreview == other.arkPreview &&
        walletPreview == other.walletPreview &&
        replyPreview == other.replyPreview &&
        media == other.media &&
        avatar?.stableKey() == other.avatar?.stableKey()
}
