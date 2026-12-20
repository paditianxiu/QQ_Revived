package me.padi.qqlite.revived.hooks.home

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.compose.screens.home.ContactNotificationsScreen
import me.padi.qqlite.revived.hooks.common.BaseHook
import me.padi.qqlite.revived.shared.model.home.ContactNotificationTab
import me.padi.qqlite.revived.shared.viewmodel.home.ContactNotificationsViewModel
import me.padi.qqlite.revived.utils.addHostComposeView
import me.padi.qqlite.revived.utils.findActivity
import java.lang.reflect.Method

internal object ContactNotificationsHook : BaseHook() {
    private var navigation: Navigation? = null

    override fun reset() {
        navigation = null
    }

    override fun install(module: ModuleMainKt, classLoader: ClassLoader?) {
        val loader = requireClassLoader(classLoader)
        runCatching {
            val fragmentType = loader.loadClass(FRAGMENT_CLASS)
            val navHostType = loader.loadClass("androidx.navigation.fragment.NavHostFragment")
            val navType = loader.loadClass("androidx.navigation.NavController")
            val navOptions = loader.loadClass("androidx.navigation.NavOptions")
            val hostNavigation = Navigation(
                navHostType.getMethod("U", fragmentType),
                navType.getMethod("f", Integer.TYPE, Bundle::class.java, navOptions)
            )
            val notifyType = loader.loadClass("com.tencent.qqnt.watch.notify.ui.ContactNotifyFragment")
            val pop = notifyType.getMethod("pop")
            module.intercept(
                notifyType.getDeclaredMethod(
                    "a0", LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java
                )
            ) {
                val fragment = thisObject ?: return@intercept proceed()
                val inflater = args.firstOrNull() as? LayoutInflater ?: return@intercept proceed()
                val controller = HomeRuntimeStore.latestBinding?.get() ?: return@intercept proceed()
                FrameLayout(inflater.context).apply {
                    val binding = NotificationBinding(fragment, loader, context.findActivity())
                    addHostComposeView(
                        tag = "QQRevived.ContactNotifications",
                        bindingKey = 0x51524F51,
                        isolateComposition = true,
                        layoutParamsFactory = {
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        },
                        onOwnerReady = { binding.start() },
                        onOwnerDestroyed = binding::close
                    ) {
                        val state by binding.viewModel.state.collectAsState()
                        ContactNotificationsScreen(
                            state = state,
                            controller = controller,
                            onBack = { pop.invoke(fragment) },
                            onRetry = binding::retry,
                            onOpen = { row -> binding.openFriend(row.key) },
                            onGroupAction = { row, agree -> binding.actOnGroup(row.key, agree) },
                            onTabSelected = binding::selectTab,
                            onLoadMore = binding::loadMore
                        )
                    }
                }
            }
            navigation = hostNavigation
            module.logHook(Log.INFO, "Contact notifications compose hook installed")
        }.onFailure {
            module.logHook(Log.WARN, "Contact notifications compose hook skipped", it)
        }
    }

    fun open(mainFragment: Any?, rawItem: Any): Boolean {
        val hostNavigation = navigation ?: return false
        if (mainFragment == null) return false
        return runCatching {
            val navController = hostNavigation.findController.invoke(null, mainFragment)
            val arguments = Bundle().apply {
                putInt("type", 5)
                val unreadCount = rawItem.findFieldValue("a")?.findFieldValue("a") as? Int ?: 0
                putInt("unread_cnt_key", unreadCount)
            }
            hostNavigation.navigate.invoke(navController, ADD_FRIEND_GRAPH_ID, arguments, null)
            true
        }.onFailure {
            Log.w(ModuleMainKt.TAG, "Unable to navigate to contact notifications", it)
        }.getOrDefault(false)
    }

    private data class Navigation(val findController: Method, val navigate: Method)

    private const val ADD_FRIEND_GRAPH_ID = 0x7e0900af
}

private class NotificationBinding(fragment: Any, loader: ClassLoader, private val activity: Activity?) {
    val viewModel = ContactNotificationsViewModel()
    private val handler = HomeRuntimeStore.mainHandler
    private val friend = FriendNotificationSource(fragment, loader) { rows ->
        viewModel.loaded(ContactNotificationTab.Friend, rows)
    }
    private val group = GroupNotificationSource(fragment, loader) { rows, hasMore ->
        handler.removeCallbacks(groupTimeout)
        viewModel.loaded(ContactNotificationTab.Group, rows, hasMore)
    }
    private var groupStarted = false
    private val groupTimeout = Runnable {
        viewModel.failed(ContactNotificationTab.Group, "群通知加载超时")
    }

    fun start() {
        friend.start()
    }

    fun close() {
        friend.close()
        group.close()
        handler.removeCallbacks(groupTimeout)
        groupStarted = false
        viewModel.reset()
    }

    fun selectTab(tab: ContactNotificationTab) {
        if (tab == ContactNotificationTab.Group && !groupStarted && viewModel.state.value.group.error == null) {
            startGroup()
        }
    }

    fun retry(tab: ContactNotificationTab) {
        when (tab) {
            ContactNotificationTab.Friend -> {
                viewModel.loading(tab)
                friend.refresh()
            }
            ContactNotificationTab.Group -> {
                group.close()
                groupStarted = false
                startGroup()
            }
        }
    }

    fun loadMore() {
        val list = viewModel.state.value.group
        if (groupStarted && list.hasMore && !list.loading && list.error == null) {
            fetchGroup(group::loadMore)
        }
    }

    fun openFriend(key: String) {
        friend.open(key)
    }

    fun actOnGroup(key: String, agree: Boolean) {
        runCatching { group.act(key, activity, agree) }.onFailure {
            Log.w(ModuleMainKt.TAG, "Unable to process the group notification", it)
            viewModel.failed(ContactNotificationTab.Group, "群通知处理失败")
        }
    }

    private fun startGroup() {
        fetchGroup {
            group.start()
            groupStarted = true
        }
    }

    private fun fetchGroup(fetch: () -> Unit) {
        viewModel.loading(ContactNotificationTab.Group)
        handler.removeCallbacks(groupTimeout)
        handler.postDelayed(groupTimeout, 10_000L)
        runCatching(fetch).onFailure {
            handler.removeCallbacks(groupTimeout)
            Log.w(ModuleMainKt.TAG, "Unable to load group notifications", it)
            viewModel.failed(ContactNotificationTab.Group, "群通知加载失败")
        }
    }
}
