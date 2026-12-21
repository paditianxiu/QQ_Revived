package me.padi.qqlite.revived.hooks.home

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.compose.screens.home.QZoneNotificationsScreen
import me.padi.qqlite.revived.hooks.common.BaseHook
import me.padi.qqlite.revived.utils.addHostComposeView
import java.lang.reflect.Method

internal object QZoneNotificationsHook : BaseHook() {
    private var navigation: Navigation? = null

    override fun reset() {
        navigation = null
    }

    override fun install(module: ModuleMainKt, classLoader: ClassLoader?) {
        val loader = requireClassLoader(classLoader)
        runCatching {
            val fragmentClass = loader.loadClass(FRAGMENT_CLASS)
            val fragmentType = loader.loadClass("com.tencent.watch.qzone_impl.alert.ui.QZoneUnreadFragment")
            val hostNavigation = Navigation(
                loader.loadClass("WatchPicElementExtKt").getMethod("A0", fragmentClass),
                loader.loadClass("androidx.navigation.fragment.NavHostFragment").getMethod("U", fragmentClass),
                loader.loadClass("androidx.navigation.NavController").getMethod(
                    "f", Integer.TYPE, Bundle::class.java, loader.loadClass("androidx.navigation.NavOptions")
                )
            )
            val pop = fragmentType.getMethod("pop")
            module.intercept(
                fragmentType.getDeclaredMethod("a0", LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java)
            ) {
                val original = proceed()
                val fragment = thisObject ?: return@intercept original
                val controller = HomeRuntimeStore.latestBinding?.get() ?: return@intercept original
                val nativeView = original as? View ?: return@intercept original
                val source = QZoneNotificationsSource(fragment, loader, nativeView.context)
                FrameLayout(nativeView.context).apply {
                    // The host observer still updates its adapter and refresh view.
                    nativeView.visibility = View.GONE
                    addView(nativeView, fullSize())
                    addHostComposeView(
                        tag = "QQRevived.QZoneNotifications",
                        bindingKey = 0x51525A4E,
                        isolateComposition = true,
                        layoutParamsFactory = { fullSize() },
                        onOwnerReady = { source.start() },
                        onOwnerDestroyed = source::close
                    ) {
                        val state by source.viewModel.state.collectAsState()
                        QZoneNotificationsScreen(
                            state = state,
                            controller = controller,
                            onBack = { pop.invoke(fragment) },
                            onAvatarClick = source::openAvatar,
                            onReply = source::reply,
                            onLoadMore = source::loadMore
                        )
                    }
                }
            }
            navigation = hostNavigation
            module.logHook(Log.INFO, "QZone notifications compose hook installed")
        }.onFailure {
            module.logHook(Log.WARN, "QZone notifications compose hook skipped", it)
        }
    }

    fun open(fragment: Any?): Boolean {
        val hostNavigation = navigation ?: return false
        if (fragment == null) return false
        return runCatching {
            val navHost = hostNavigation.findNavFragment.invoke(null, fragment) ?: return false
            val navController = hostNavigation.findController.invoke(null, navHost) ?: return false
            hostNavigation.navigate.invoke(navController, QZONE_NOTIFICATIONS_DESTINATION, Bundle(), null)
            true
        }.onFailure {
            Log.w(ModuleMainKt.TAG, "Unable to open QZone notifications", it)
        }.getOrDefault(false)
    }

    private fun fullSize() = FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
    )

    private data class Navigation(val findNavFragment: Method, val findController: Method, val navigate: Method)

    private const val QZONE_NOTIFICATIONS_DESTINATION = 0x7e090667
}
