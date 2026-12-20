package me.padi.qqlite.revived.hooks.home

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.view.WindowCompat
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.compose.screens.home.RecentChatMenuAction
import me.padi.qqlite.revived.compose.screens.home.RecentChatMenuActionType
import me.padi.qqlite.revived.compose.screens.home.RecentChatMenuSheet
import me.padi.qqlite.revived.hooks.common.BaseHook
import me.padi.qqlite.revived.hooks.common.StatusBarHook
import me.padi.qqlite.revived.hooks.common.findTargetClass
import me.padi.qqlite.revived.utils.addHostComposeView

internal object HomeRecentMenuHook : BaseHook() {
    private const val SELECT_DIALOG_CLASS = "com.tencent.qqnt.watch.ui.componet.select.SelectDialogFragment"
    private const val HOST_ITEM_CLASS = "com.tencent.qqnt.watch.ui.componet.AbsItem"
    private const val RECENT_ITEM_PACKAGE = "com.tencent.qqnt.watch.chat.list.longclick."
    private const val SHEET_TAG = "QQRevived.RecentChatMenu"
    private const val SHEET_BINDING_KEY = 0x5152484D

    private var installed = false

    override fun reset() {
        installed = false
    }

    override fun install(module: ModuleMainKt, classLoader: ClassLoader?) {
        if (installed) return
        val loader = requireClassLoader(classLoader)
        runCatching {
            val fragmentClass = loader.findTargetClass(SELECT_DIALOG_CLASS)
            val itemsField = fragmentClass.getDeclaredField("b").apply { isAccessible = true }
            val getActivity = fragmentClass.getMethod("getActivity")
            val getDialog = fragmentClass.getMethod("getDialog")
            val dismiss = fragmentClass.getMethod("dismissAllowingStateLoss")
            val createDialog = fragmentClass.getMethod("onCreateDialog", Bundle::class.java)
            val createView = fragmentClass.getDeclaredMethod(
                "onCreateView", LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java
            )
            val getText = loader.findTargetClass(HOST_ITEM_CLASS).getMethod("getText")

            module.intercept(createView) {
                val fragment = thisObject ?: return@intercept proceed()
                val dialog = getDialog.invoke(fragment) as? RecentMenuDialog
                    ?: return@intercept proceed()
                val activity = getActivity.invoke(fragment) as? Activity ?: return@intercept proceed()
                val anchor = FrameLayout(activity)

                // 保留宿主 Fragment 和已挂载的 View，供原始点击回调使用。
                val actions = dialog.actions.map { action ->
                    RecentChatMenuAction(action.title, action.type) {
                        if (anchor.isAttachedToWindow) {
                            runCatching { action.listener.onClick(anchor) }.onFailure {
                                module.logHook(Log.WARN, "Recent chat menu action failed", it)
                            }
                        }
                    }
                }
                anchor.addHostComposeView(
                    tag = SHEET_TAG,
                    bindingKey = SHEET_BINDING_KEY,
                    layoutParamsFactory = {
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    },
                    wrapInContainer = false
                ) {
                    RecentChatMenuSheet(actions) {
                        dismiss.invoke(fragment)
                    }
                }
                anchor
            }
            module.intercept(createDialog) {
                val fragment = thisObject ?: return@intercept proceed()
                if (!fragmentClass.isInstance(fragment)) return@intercept proceed()
                val items = itemsField.get(fragment) as? List<*> ?: return@intercept proceed()
                if (items.isEmpty() || !items.all { it?.javaClass?.name?.startsWith(RECENT_ITEM_PACKAGE) == true }) {
                    return@intercept proceed()
                }
                val activity = getActivity.invoke(fragment) as? Activity ?: return@intercept proceed()
                runCatching {
                    val actions = items.map { item ->
                        val listener = item as View.OnClickListener
                        val label = activity.getString(getText.invoke(item) as Int)
                        val type = when (item.javaClass.simpleName) {
                            "DeleteItem" -> RecentChatMenuActionType.Delete
                            "SetTopItem" -> RecentChatMenuActionType.Pin
                            "SetDisturbItem" -> RecentChatMenuActionType.Notifications
                            else -> RecentChatMenuActionType.Other
                        }
                        HostAction(label, type, listener)
                    }
                    RecentMenuDialog(activity, actions)
                }.getOrElse { error ->
                    module.logHook(Log.WARN, "Recent chat bottom sheet creation failed", error)
                    proceed()
                }
            }
            installed = true
        }.onFailure {
            module.logHook(Log.WARN, "Recent chat bottom sheet hook skipped", it)
        }
    }

    private data class HostAction(
        val title: String,
        val type: RecentChatMenuActionType,
        val listener: View.OnClickListener
    )

    private class RecentMenuDialog(private val activity: Activity, val actions: List<HostAction>) :
        Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar) {
        init {
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        override fun onStart() {
            super.onStart()
            val dialogWindow = window ?: return
            StatusBarHook.applyWindowStatusBarPolicy(dialogWindow)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                dialogWindow.attributes = dialogWindow.attributes.apply {
                    layoutInDisplayCutoutMode = activity.window.attributes.layoutInDisplayCutoutMode
                }
            }
            val activityBars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            val dialogBars = WindowCompat.getInsetsController(dialogWindow, dialogWindow.decorView)
            dialogBars.isAppearanceLightStatusBars = activityBars.isAppearanceLightStatusBars
            dialogBars.isAppearanceLightNavigationBars = activityBars.isAppearanceLightNavigationBars
        }
    }
}
