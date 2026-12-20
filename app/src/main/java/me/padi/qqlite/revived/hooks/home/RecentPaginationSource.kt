package me.padi.qqlite.revived.hooks.home

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import me.padi.qqlite.revived.ModuleMainKt
import java.lang.ref.WeakReference

internal object RecentPaginationSource {
    private var fragmentRef = WeakReference<Any>(null)
    private var api: HostApi? = null

    fun reset() {
        fragmentRef.clear()
        api = null
    }

    fun install(module: ModuleMainKt, state: HomeHookState) {
        runCatching {
            val loader = state.classLoader
            val fragmentClass = loader.loadClass("com.tencent.qqnt.watch.chat.ui.ChatListFragment")
            val viewModelClass = loader.loadClass("com.tencent.qqnt.chats.main.vm.ChatsListVM")
            val listViewClass = loader.loadClass("com.tencent.qqnt.chats.core.ui.ChatsListVB")
            val repoClass = loader.loadClass("$DATA_SOURCE_PACKAGE.MainRecentContactRepo")
            val listenerClass = loader.loadClass("$DATA_SOURCE_PACKAGE.MainRecentContactRepo\$platformListenerWrapper\$1")
            val changeClass = loader.loadClass("com.tencent.qqnt.kernel.nativeinterface.RecentContactListChangedInfo")
            val fragmentViewModel = fragmentClass.getDeclaredField("g").apply { isAccessible = true }
            val fragmentListView = fragmentClass.getDeclaredField("h").apply { isAccessible = true }
            val listAdapter = listViewClass.getDeclaredField("l").apply { isAccessible = true }
            val viewModelRepo = viewModelClass.getDeclaredField("q").apply { isAccessible = true }
            val listenerRepo = listenerClass.getDeclaredField("a").apply { isAccessible = true }
            val loadNext = repoClass.getMethod(
                "i", state.recentItemClass, Integer.TYPE, Boolean::class.javaPrimitiveType
            )
            val hostApi = HostApi(
                getRepo = { fragment ->
                    fragmentViewModel.get(fragment)?.takeIf(viewModelClass::isInstance)
                        ?.let(viewModelRepo::get)?.takeIf(repoClass::isInstance)
                },
                getAdapter = { fragment -> fragmentListView.get(fragment)?.let(listAdapter::get) },
                publishItems = { items, binding ->
                    val rows = items.filter(state.recentItemClass::isInstance)
                        .map { item -> state.toRecentRow(requireNotNull(item), binding.hostFragmentRef.get()) }
                        .distinctBy { it.key }
                    Log.i(TAG, "Received ${rows.size} recent conversations from the QQ adapter")
                    binding.updateRecentRows(rows)
                },
                loadNext = { repo ->
                    val items = repo.invokeNoArg("g") as? List<*>
                    val tail = items?.lastOrNull()?.takeIf(state.recentItemClass::isInstance)
                    if (items == null || tail == null) {
                        false
                    } else {
                        Log.i(TAG, "Requesting older conversations after ${items.size} loaded rows")
                        loadNext.invoke(repo, tail, items.lastIndex, true)
                        true
                    }
                }
            )
            module.intercept(fragmentClass.getDeclaredMethod(
                "a0", LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java
            )) {
                val fragment = thisObject
                if (fragment != null && fragmentRef.get() !== fragment) {
                    fragmentRef = WeakReference(fragment)
                }
                val result = proceed()
                if (fragment != null) {
                    HomeRuntimeStore.mainHandler.post {
                        if (fragmentRef.get() === fragment) {
                            HomeRuntimeStore.latestBinding?.get()?.let(::syncRows)
                        }
                    }
                }
                result
            }
            // QQ submits the list with a commit callback, and the adapter may also contain headers.
            module.intercept(state.listAdapterClass.getDeclaredMethod(
                "onCurrentListChanged", List::class.java, List::class.java
            )) {
                val result = proceed()
                val adapter = thisObject ?: return@intercept result
                val fragment = fragmentRef.get() ?: return@intercept result
                if (hostApi.getAdapter(fragment) === adapter) {
                    val items = args[1] as? List<*> ?: return@intercept result
                    HomeRuntimeStore.latestBinding?.get()?.let { hostApi.publishItems(items, it) }
                }
                result
            }
            module.intercept(listenerClass.getDeclaredMethod(
                "e", changeClass, Boolean::class.javaPrimitiveType
            )) {
                val result = proceed()
                val change = args[0] ?: return@intercept result
                if (change.findFieldValue("notificationType") == 1) {
                    val hasMore = change.findFieldValue("moreDataAtTheBottom") as? Boolean
                    val repo = thisObject?.let(listenerRepo::get)
                    if (repo != null && hasMore != null) {
                        dispatch(repo) {
                            Log.i(TAG, "QQ updated recent conversations, hasMore=$hasMore")
                            it.finishRecentLoadMore(hasMore)
                        }
                    }
                }
                result
            }
            module.intercept(listenerClass.getDeclaredMethod("d", Integer.TYPE, String::class.java)) {
                val result = proceed()
                thisObject?.let(listenerRepo::get)?.let { repo ->
                    dispatch(repo, HomeBinding::failRecentLoadMore)
                }
                result
            }
            api = hostApi
        }.onFailure {
            module.logHook(Log.WARN, "Unable to install recent conversation pagination", it)
        }
    }

    fun request(): Boolean {
        val hostApi = api ?: return false
        val fragment = fragmentRef.get() ?: return false
        return runCatching {
            val repo = hostApi.getRepo(fragment) ?: return false
            hostApi.loadNext(repo)
        }.onFailure { Log.w(ModuleMainKt.TAG, "Unable to load more recent conversations", it) }
            .getOrDefault(false)
    }

    fun syncRows(binding: HomeBinding) {
        val hostApi = api ?: return
        val fragment = fragmentRef.get() ?: return
        val items = hostApi.getAdapter(fragment)?.invokeNoArg("getCurrentList") as? List<*> ?: return
        if (items.isNotEmpty()) hostApi.publishItems(items, binding)
    }

    private fun dispatch(repo: Any, update: (HomeBinding) -> Unit) {
        HomeRuntimeStore.mainHandler.post {
            val fragment = fragmentRef.get() ?: return@post
            if (api?.getRepo?.invoke(fragment) === repo) {
                HomeRuntimeStore.latestBinding?.get()?.let(update)
            }
        }
    }

    private class HostApi(
        val getRepo: (Any) -> Any?,
        val getAdapter: (Any) -> Any?,
        val publishItems: (List<*>, HomeBinding) -> Unit,
        val loadNext: (Any) -> Boolean
    )

    private const val DATA_SOURCE_PACKAGE = "com.tencent.qqnt.chats.main.vm.datasource"
    private const val TAG = "QQRevived.Recent"
}
