package me.padi.qqlite.revived.hooks.aio

import android.graphics.Color
import android.content.Context
import android.os.Bundle
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.compose.screens.aio.AioChatScreen
import me.padi.qqlite.revived.hooks.common.BaseHook
import me.padi.qqlite.revived.hooks.common.findTargetClass
import me.padi.qqlite.revived.shared.model.aio.AioPeer
import me.padi.qqlite.revived.shared.model.aio.AioUiState
import me.padi.qqlite.revived.utils.addHostComposeView
import me.padi.qqlite.revived.utils.removeHostComposeView
import me.padi.qqlite.revived.utils.setHostComposeViewActive
import java.lang.ref.WeakReference
import java.util.WeakHashMap
import java.util.concurrent.atomic.AtomicBoolean

internal object AioComposeHook : BaseHook() {
    private var fragmentHookInstalled = false
    private var exitAnimationHookInstalled = false
    private var faceBubbleEffectHookInstalled = false
    private var messageHookInstalled = false
    private var listUiHookInstalled = false
    private var listCommitHookInstalled = false
    private var repoHookInstalled = false
    private var watchAioListVbHookInstalled = false
    private var nickNameAbilityHookInstalled = false
    private var hookState: AioHookState? = null
    private val listOperations = WeakHashMap<Any, WeakReference<Any>>()

    override fun reset() {
        fragmentHookInstalled = false
        exitAnimationHookInstalled = false
        faceBubbleEffectHookInstalled = false
        messageHookInstalled = false
        listUiHookInstalled = false
        listCommitHookInstalled = false
        repoHookInstalled = false
        watchAioListVbHookInstalled = false
        nickNameAbilityHookInstalled = false
        hookState = null
        synchronized(listOperations) { listOperations.clear() }
        AioRuntimeStore.reset()
    }

    override fun install(module: ModuleMainKt, classLoader: ClassLoader?) {
        val targetClassLoader = requireClassLoader(classLoader)
        hookFaceBubbleEffect(module, targetClassLoader)
        val state = hookState ?: AioHookState.create(targetClassLoader).also { hookState = it }
        hookFragment(module, state)
        hookExitAnimation(module, state)
        hookMessageBind(module, state)
        hookListUiOperation(module, state)
        hookMsgListRepo(module, state)
        hookWatchAioListVb(module, state)
        hookNickNameAbility(module, state)
    }

    private fun hookExitAnimation(module: ModuleMainKt, state: AioHookState) {
        if (exitAnimationHookInstalled) return
        runCatching {
            val fragmentAnim = state.classLoader.findTargetClass("androidx.fragment.app.FragmentAnim")
            val loadAnimation = fragmentAnim.getDeclaredMethod(
                "loadAnimation", Context::class.java, state.fragmentClass,
                java.lang.Boolean.TYPE, java.lang.Boolean.TYPE
            )
            val setAnimations = state.fragmentClass.getDeclaredMethod(
                "setAnimations", Integer.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE
            ).apply { isAccessible = true }
            val setNextTransition = state.fragmentClass.getDeclaredMethod(
                "setNextTransition", Integer.TYPE
            ).apply { isAccessible = true }
            module.intercept(loadAnimation) {
                val fragment = args.getOrNull(1)
                val binding = AioRuntimeStore.findBindingForFragment(fragment)
                if (binding?.suppressHostExitAnimation == true && args.getOrNull(2) == false && args.getOrNull(3) == true) {
                    setAnimations.invoke(fragment, 0, 0, 0, 0)
                    setNextTransition.invoke(fragment, 0)
                    null
                } else {
                    proceed()
                }
            }
            exitAnimationHookInstalled = true
        }.onFailure {
            module.logHook(Log.WARN, "AIO exit animation hook skipped", it)
        }
    }

    private fun hookFaceBubbleEffect(module: ModuleMainKt, classLoader: ClassLoader) {
        if (faceBubbleEffectHookInstalled) return

        runCatching {
            val dialogClass = classLoader.findTargetClass(FACE_BUBBLE_MAX_DIALOG_CLASS)
            val popupShowing = dialogClass.getDeclaredField("c")
                .apply { isAccessible = true }
                .get(null) as AtomicBoolean
            val cellClass = classLoader.findTargetClass("$WATCH_ANI_STICKER_PACKAGE.WatchAniStickerItemCell")
            val showEffect = cellClass.getDeclaredMethod(
                "n",
                cellClass,
                classLoader.findTargetClass("$WATCH_ANI_STICKER_PACKAGE.WatchAniStickerGroupWidget"),
                classLoader.findTargetClass("$WATCH_ANI_STICKER_PACKAGE.WatchAniStickerMsgItem")
            )
            module.intercept(showEffect) {
                synchronized(popupShowing) {
                    // 跳过全屏预览分支，保留宿主对已播放状态的更新。
                    val claimed = popupShowing.compareAndSet(false, true)
                    try {
                        proceed()
                    } finally {
                        if (claimed) popupShowing.set(false)
                    }
                }
            }
            faceBubbleEffectHookInstalled = true
            module.logHook(Log.INFO, "AIO full-screen sticker effect hook installed")
        }.onFailure {
            module.logHook(Log.WARN, "AIO full-screen sticker effect hook skipped", it)
        }
    }

    private fun hookFragment(module: ModuleMainKt, state: AioHookState) {
        if (fragmentHookInstalled) return

        runCatching {
            val watchFragment = state.classLoader.findTargetClass("com.tencent.qqnt.watch.ui.kit.WatchFragment")
            module.intercept(watchFragment.getDeclaredMethod("onPause")) {
                AioRuntimeStore.findRootForFragment(thisObject)
                    ?.setHostComposeViewActive(AIO_COMPOSE_BINDING_KEY, false)
                proceed()
            }
            module.intercept(watchFragment.getDeclaredMethod("onResume")) {
                val result = proceed()
                val fragment = thisObject
                val root = AioRuntimeStore.findRootForFragment(fragment)
                val binding = AioRuntimeStore.findBindingForFragment(fragment)
                if (root != null && binding != null) {
                    AioRuntimeStore.registerBinding(root, fragment, binding)
                    AioRuntimeStore.markAioSurfaceActive()
                    root.setHostComposeViewActive(AIO_COMPOSE_BINDING_KEY, true)
                }
                result
            }
            module.intercept(
                state.watchAIOFragmentClass.getDeclaredMethod(
                    "a0",
                    LayoutInflater::class.java,
                    ViewGroup::class.java,
                    Bundle::class.java
                )
            ) {
                val fragment = thisObject
                AioRuntimeStore.creatingFragment = WeakReference(fragment ?: Any())
                try {
                    val result = proceed()
                    runCatching {
                        val root = result as? ViewGroup ?: return@runCatching
                        val viewPager = state.viewPagerField?.get(fragment) as? View
                            ?: root.findFirstDescendantByClassName(VIEW_PAGER_CLASS)
                        val peer = state.readPeerInfo(fragment) ?: return@runCatching
                        root.bindComposeAio(module, state, fragment, viewPager, peer)
                    }.onFailure {
                        module.logHook(Log.WARN, "AIO compose bind skipped", it)
                    }
                    result
                } finally {
                    AioRuntimeStore.creatingFragment = null
                }
            }
            module.intercept(
                state.watchAIOFragmentClass.getDeclaredMethod("onDestroy")
            ) {
                AioRuntimeStore.findRootForFragment(thisObject)
                    ?.removeHostComposeView(AIO_COMPOSE_TAG, AIO_COMPOSE_BINDING_KEY)
                AioRuntimeStore.findBindingForFragment(thisObject)?.clearTransientStateForExit()
                AioRuntimeStore.unregisterBinding(thisObject)
                val result = proceed()
                if (!AioRuntimeStore.hasActiveAioSurface()) AioRuntimeStore.restoreHomeComposeAfterAio()
                result
            }
            fragmentHookInstalled = true
            module.logHook(Log.INFO, "AIO compose fragment hook installed")
        }.onFailure {
            module.logHook(Log.WARN, "AIO compose fragment hook skipped", it)
        }
    }

    private fun hookMessageBind(module: ModuleMainKt, state: AioHookState) {
        if (messageHookInstalled) return

        runCatching {
            module.intercept(
                state.absMsgListVBClass.getDeclaredMethod(
                    "j",
                    state.aioMsgViewHolderClass,
                    Integer.TYPE,
                    state.iMsgItemClass,
                    List::class.java
                )
            ) {
                val result = proceed()
                runCatching {
                    val creatingFragment = AioRuntimeStore.creatingFragment?.get()
                    val holder = args.getOrNull(0)
                    val itemView = runCatching {
                        state.itemViewField.get(holder) as? View
                    }.getOrNull()
                    val listView = state.readListOwnerView(thisObject)
                    val binding = AioRuntimeStore.findBindingForView(listView)
                        ?: AioRuntimeStore.findBindingForView(itemView)
                        ?: AioRuntimeStore.findBindingForFragment(creatingFragment)
                    if (binding == null && creatingFragment == null) return@runCatching
                    val message = state.toMessage(
                        data = args.getOrNull(2),
                        holder = holder,
                        hostFragment = binding?.hostFragment() ?: creatingFragment
                    ) ?: return@runCatching
                    if (binding == null) {
                        AioRuntimeStore.bufferMessage(creatingFragment, message)
                    } else {
                        if (Looper.myLooper() == Looper.getMainLooper()) {
                            binding.attachHostListView(listView)
                            binding.enqueueMessage(message)
                        } else {
                            AioRuntimeStore.mainHandler.post {
                                binding.attachHostListView(listView)
                                binding.enqueueMessage(message)
                            }
                        }
                    }
                }.onFailure {
                    module.logHook(Log.WARN, "AIO compose message capture skipped", it)
                }
                result
            }
            messageHookInstalled = true
            module.logHook(Log.INFO, "AIO compose message hook installed")
        }.onFailure {
            module.logHook(Log.WARN, "AIO compose message hook skipped", it)
        }
    }

    private fun hookListUiOperation(module: ModuleMainKt, state: AioHookState) {
        if (listUiHookInstalled) return
        val submitMethod = state.listSubmitMethod ?: return

        state.listCommitMethod?.let { method ->
            runCatching {
                module.intercept(method) {
                    val differ = thisObject
                    val result = proceed()
                    val operation = synchronized(listOperations) {
                        listOperations[differ]?.get()
                    }
                    if (operation != null) {
                        AioRuntimeStore.mainHandler.post {
                            syncListUiMessages(module, state, operation)
                        }
                    }
                    result
                }
                listCommitHookInstalled = true
            }.onFailure {
                module.logHook(Log.WARN, "AIO compose list commit hook skipped", it)
            }
        }

        runCatching {
            module.intercept(submitMethod) {
                val operation = thisObject
                val tracked = operation != null && rememberListOperation(state, operation)
                val result = proceed()
                if (operation != null && (!listCommitHookInstalled || !tracked)) {
                    AioRuntimeStore.mainHandler.post {
                        syncListUiMessages(module, state, operation)
                    }
                }
                result
            }
            listUiHookInstalled = true
            module.logHook(Log.INFO, "AIO compose list UI hook installed")
        }.onFailure {
            module.logHook(Log.WARN, "AIO compose list UI hook skipped", it)
        }
    }

    private fun hookMsgListRepo(module: ModuleMainKt, state: AioHookState) {
        if (repoHookInstalled) return

        var installedCount = 0
        state.repoConstructor?.let { constructor ->
            runCatching {
                module.hookConstructor(constructor) {
                    val result = proceed()
                    resolveBindingForRepo(state, thisObject)
                    result
                }
                installedCount++
            }.onFailure {
                module.logHook(Log.WARN, "AIO compose repo constructor hook skipped", it)
            }
        }
        state.repoLoadOlderMethod?.let { method ->
            runCatching {
                module.intercept(method) {
                    resolveBindingForRepo(state, thisObject)?.attachHostMsgRepo(thisObject)
                    proceed()
                }
                installedCount++
            }.onFailure {
                module.logHook(Log.WARN, "AIO compose repo load older hook skipped", it)
            }
        }
        state.repoPublishMessagesMethod?.let { method ->
            runCatching {
                module.intercept(method) {
                    val repo = thisObject
                    val operation = (args.getOrNull(0) as? Enum<*>)?.name
                    val binding = if (operation == "LoadPrePage" || operation == "LoadPrePageFail") {
                        resolveBindingForRepo(state, repo)
                    } else {
                        null
                    }
                    val rows = if (binding != null && operation == "LoadPrePage") {
                        (args.getOrNull(1) as? List<*>)?.toList()
                    } else {
                        null
                    }
                    val result = proceed()
                    binding?.completeOlderMessages(rows)
                    result
                }
                installedCount++
            }.onFailure {
                module.logHook(Log.WARN, "AIO compose history result hook skipped", it)
            }
        }
        state.repoAddLocalSendMethod?.let { method ->
            runCatching {
                module.intercept(method) {
                    val repo = thisObject
                    val row = args.getOrNull(0)
                    val result = proceed()
                    resolveBindingForRepo(state, repo)?.upsertMessageFromHost(row)
                    result
                }
                installedCount++
            }.onFailure {
                module.logHook(Log.WARN, "AIO compose repo local send hook skipped", it)
            }
        }
        state.repoReceiveMethod?.let { method ->
            runCatching {
                module.intercept(method) {
                    val repo = thisObject
                    val rows = (args.getOrNull(0) as? Iterable<*>)?.toList()
                    val result = proceed()
                    resolveBindingForRepo(state, repo)?.upsertMessagesFromHost(rows)
                    result
                }
                installedCount++
            }.onFailure {
                module.logHook(Log.WARN, "AIO compose repo receive hook skipped", it)
            }
        }
        state.repoUpdateMethod?.let { method ->
            runCatching {
                module.intercept(method) {
                    val repo = thisObject
                    val rows = (args.getOrNull(0) as? Iterable<*>)?.toList()
                    val result = proceed()
                    resolveBindingForRepo(state, repo)?.upsertMessagesFromHost(rows)
                    result
                }
                installedCount++
            }.onFailure {
                module.logHook(Log.WARN, "AIO compose repo update hook skipped", it)
            }
        }
        state.repoDeleteMethod?.let { method ->
            runCatching {
                module.intercept(method) {
                    val repo = thisObject
                    val ids = (args.getOrNull(0) as? Iterable<*>)?.toList()
                    val result = proceed()
                    resolveBindingForRepo(state, repo)?.removeMessagesByIds(ids)
                    result
                }
                installedCount++
            }.onFailure {
                module.logHook(Log.WARN, "AIO compose repo delete hook skipped", it)
            }
        }
        state.repoClearMethod?.let { method ->
            runCatching {
                module.intercept(method) {
                    val repo = thisObject
                    val result = proceed()
                    resolveBindingForRepo(state, repo)?.clearMessages()
                    result
                }
                installedCount++
            }.onFailure {
                module.logHook(Log.WARN, "AIO compose repo clear hook skipped", it)
            }
        }

        if (installedCount > 0) {
            repoHookInstalled = true
            module.logHook(Log.INFO, "AIO compose repo hook installed: $installedCount")
        } else {
            module.logHook(Log.WARN, "AIO compose repo hook skipped: no method resolved")
        }
    }

    private fun hookWatchAioListVb(module: ModuleMainKt, state: AioHookState) {
        if (watchAioListVbHookInstalled) return
        val createViewMethod = state.watchAioListCreateViewMethod ?: return

        runCatching {
            module.intercept(createViewMethod) {
                val result = proceed()
                val listVb = thisObject
                AioRuntimeStore.rememberAioListVb(listVb)
                val inputBar = state.readInputBarController(listVb)
                val operation = args.getOrNull(2)
                AioRuntimeStore.rememberInputBarController(inputBar)
                if (operation != null) {
                    rememberListOperation(state, operation)
                    AioRuntimeStore.mainHandler.post {
                        val listView = runCatching { state.readListUiView(operation) }.getOrNull()
                        AioRuntimeStore.findBindingForView(listView)?.let { binding ->
                            binding.attachHostAioListVb(listVb)
                            binding.attachInputBarController(inputBar)
                        }
                        syncListUiMessages(module, state, operation, ignoreEmpty = true)
                    }
                }
                result
            }
            watchAioListVbHookInstalled = true
            module.logHook(Log.INFO, "AIO WatchAIOListVB hook installed")
        }.onFailure {
            module.logHook(Log.WARN, "AIO WatchAIOListVB hook skipped", it)
        }
    }

    private fun hookNickNameAbility(module: ModuleMainKt, state: AioHookState) {
        if (nickNameAbilityHookInstalled) return
        val method = state.nickNameAbilityInjectMethod ?: return

        runCatching {
            module.intercept(method) {
                val rows = (args.getOrNull(0) as? Iterable<*>)?.toList()
                val result = proceed()
                runCatching {
                    val repo = state.nickNameAbilityRepoField?.get(thisObject) ?: return@runCatching
                    val peer = state.readRepoPeer(repo) ?: return@runCatching
                    if (peer.first != GROUP_CHAT_TYPE) return@runCatching
                    val groupCode = peer.second.toLongOrNull()?.takeIf { it > 0L } ?: return@runCatching
                    val binding = AioRuntimeStore.findBindingForPeer(peer) ?: return@runCatching
                    @Suppress("UNCHECKED_CAST")
                    val infos = state.nickNameAbilityMemberInfoCacheField?.get(thisObject) as? Map<String, Any>
                    if (!infos.isNullOrEmpty()) AioRuntimeStore.mergeMemberInfoCache(groupCode, infos)
                    if (!rows.isNullOrEmpty()) binding.upsertMessagesFromHost(rows)
                }.onFailure {
                    module.logHook(Log.WARN, "AIO group nickname sync skipped", it)
                }
                result
            }
            nickNameAbilityHookInstalled = true
            module.logHook(Log.INFO, "AIO NickNameAbility hook installed")
        }.onFailure {
            module.logHook(Log.WARN, "AIO NickNameAbility hook skipped", it)
        }
    }

    private fun rememberListOperation(state: AioHookState, operation: Any): Boolean {
        val differ = runCatching { state.readListDiffer(operation) }.getOrNull() ?: return false
        synchronized(listOperations) {
            listOperations[differ] = WeakReference(operation)
        }
        return true
    }

    private fun syncListUiMessages(
        module: ModuleMainKt,
        state: AioHookState,
        operation: Any,
        ignoreEmpty: Boolean = false
    ) {
        runCatching {
            val listView = state.readListUiView(operation) ?: return@runCatching
            val binding = AioRuntimeStore.findBindingForView(listView) ?: return@runCatching
            binding.attachHostListView(listView)
            binding.attachHostListOperation(operation)
            val rows = state.readListUiMessages(operation) ?: return@runCatching
            if (ignoreEmpty && rows.isEmpty()) return@runCatching
            binding.replaceMessagesFromHost(rows)
        }.onFailure {
            module.logHook(Log.WARN, "AIO compose list UI sync skipped", it)
        }
    }

    private fun resolveBindingForRepo(state: AioHookState, repo: Any?): AioBinding? {
        if (repo == null || !state.isWatchMsgListRepo(repo)) return null
        val peer = state.readRepoPeer(repo) ?: return null
        AioRuntimeStore.rememberMsgRepo(peer, repo)
        val binding = AioRuntimeStore.findBindingForPeer(peer) ?: return null
        binding.attachHostMsgRepo(repo)
        return binding
    }

    private fun ViewGroup.bindComposeAio(
        module: ModuleMainKt,
        state: AioHookState,
        hostFragment: Any?,
        viewPager: View?,
        peer: AioPeer
    ) {
        clipChildren = false
        clipToPadding = false
        viewPager?.keepInvisibleDataHost()
        hideAioHostChrome(viewPager)
        keepAioHostTransparent()

        val initialState = AioRuntimeStore.snapshotsByPeer[peer.stableKey()] ?: AioUiState(
            peer = peer,
            loading = true
        )
        val existingBinding = (getTag(AIO_STATE_BINDING_KEY) as? AioBinding)
            ?.takeIf { it.currentState.peer.stableKey() == peer.stableKey() }
        val binding = (existingBinding ?: AioBinding(
            module = module,
            hookState = state,
            root = this,
            viewPager = viewPager,
            hostFragment = hostFragment,
            peer = peer,
            initialState = initialState
        )).also {
            it.updateHost(hostFragment, viewPager, peer)
            setTag(AIO_STATE_BINDING_KEY, it)
        }
        AioRuntimeStore.registerBinding(this, hostFragment, binding)
        AioRuntimeStore.findMsgRepo(peer)?.let(binding::attachHostMsgRepo)
        AioRuntimeStore.drainPendingMessages(hostFragment).forEach(binding::enqueueMessage)
        binding.flushMessagesNow()
        binding.requestPeerNumber()
        val operations = synchronized(listOperations) { listOperations.values.mapNotNull { it.get() } }
        operations.forEach { operation ->
            syncListUiMessages(module, state, operation, ignoreEmpty = true)
        }

        AioRuntimeStore.mainHandler.postDelayed({
            binding.markLoaded()
        }, 1200L)

        val mountRoot = this

        if (existingBinding != null && mountRoot.getTag(AIO_COMPOSE_BINDING_KEY) != null) {
            return
        }

        mountRoot.addHostComposeView(
            tag = AIO_COMPOSE_TAG,
            bindingKey = AIO_COMPOSE_BINDING_KEY,
            layoutParamsFactory = { createFullComposeLayoutParams() },
            lifecycleAnchor = this,
            useWindowLayer = true,
            initiallyActive = false,
            animateWindow = false,
            wrapInContainer = false,
            configure = {
                isClickable = false
                isFocusable = false
                isFocusableInTouchMode = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                alpha = 1f
                elevation = 128f
                translationZ = 128f
            },
            onHostViewReady = AioRuntimeStore::rememberComposeView,
            onHostViewDestroyed = {
                if (AioRuntimeStore.latestComposeView?.get() === it) {
                    AioRuntimeStore.forgetComposeView(it)
                    AioRuntimeStore.markAioSurfaceInactive()
                }
            },
            onOwnerDestroyed = {
                binding.snapshot()
            },
            onWindowBackPressed = {
                binding.navigateBack()
            },
            onWindowDismissed = {
                binding.navigateBack()
            }
        ) {
            AioChatScreen(binding)
        }
    }

    private fun ViewGroup.keepAioHostTransparent() {
        setBackgroundColor(Color.TRANSPARENT)
        alpha = 1f
        isClickable = false
        isLongClickable = false
        isFocusable = false
        isFocusableInTouchMode = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        requestDisallowInterceptTouchEvent(false)
    }

    private fun ViewGroup.hideAioHostChrome(viewPager: View?) {
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            if (child === viewPager) {
                child.keepInvisibleDataHost()
            } else if (child.tag != AIO_COMPOSE_TAG) {
                child.visibility = View.INVISIBLE
                child.alpha = 0f
                child.isClickable = false
                child.isLongClickable = false
                child.isFocusable = false
                child.isFocusableInTouchMode = false
                child.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                (child as? ViewGroup)?.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            }
        }
    }

}

private fun View.findActivityContentRoot(): ViewGroup? {
    return rootView?.findViewById(android.R.id.content)
}
