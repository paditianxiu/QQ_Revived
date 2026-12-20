package me.padi.qqlite.revived.compose.screens.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import me.padi.qqlite.revived.compose.theme.ApplyTransparentSystemBars
import me.padi.qqlite.revived.compose.theme.RevivedTheme
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet

internal enum class RecentChatMenuActionType { Delete, Pin, Notifications, Other }

internal data class RecentChatMenuAction(
    val title: String,
    val type: RecentChatMenuActionType,
    val onClick: () -> Unit
)

@Composable
internal fun RecentChatMenuSheet(actions: List<RecentChatMenuAction>, onDismiss: () -> Unit) {
    var shown by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf<RecentChatMenuAction?>(null) }
    RevivedTheme {
        WindowBottomSheet(
            show = shown,
            title = "会话操作",
            onDismissRequest = { shown = false },
            onDismissFinished = {
                try {
                    selected?.onClick?.invoke()
                } finally {
                    onDismiss()
                }
            }
        ) {
            ApplyTransparentSystemBars(MiuixTheme.colorScheme.surface)
            Card(
                modifier = Modifier.fillMaxWidth(),
                insideMargin = PaddingValues(vertical = 4.dp)
            ) {
                actions.forEach { action ->
                    val icon = when (action.type) {
                        RecentChatMenuActionType.Delete -> Icons.Filled.Delete
                        RecentChatMenuActionType.Pin -> Icons.Filled.PushPin
                        RecentChatMenuActionType.Notifications -> Icons.Filled.NotificationsOff
                        RecentChatMenuActionType.Other -> Icons.Filled.MoreHoriz
                    }
                    val color = if (action.type == RecentChatMenuActionType.Delete) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MiuixTheme.colorScheme.onSurface
                    }
                    BasicComponent(
                        title = action.title,
                        titleColor = BasicComponentDefaults.titleColor(color),
                        enabled = shown,
                        role = Role.Button,
                        startAction = {
                            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                        },
                        onClick = {
                            if (shown) {
                                selected = action
                                shown = false
                            }
                        }
                    )
                }
            }
        }
    }
}
