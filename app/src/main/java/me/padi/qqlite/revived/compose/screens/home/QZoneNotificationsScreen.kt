package me.padi.qqlite.revived.compose.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.filter
import me.padi.qqlite.revived.compose.component.avatar.HostAvatar
import me.padi.qqlite.revived.compose.component.state.AppLoadingIndicator
import me.padi.qqlite.revived.compose.screens.home.pages.QZoneMediaImage
import me.padi.qqlite.revived.compose.theme.ApplyTransparentSystemBars
import me.padi.qqlite.revived.compose.theme.RevivedTheme
import me.padi.qqlite.revived.shared.model.home.QZoneNotification
import me.padi.qqlite.revived.shared.model.home.QZoneNotificationsUiState
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun QZoneNotificationsScreen(
    state: QZoneNotificationsUiState,
    controller: HomeUiController,
    onBack: () -> Unit,
    onAvatarClick: (QZoneNotification) -> Unit,
    onReply: (QZoneNotification) -> Unit,
    onLoadMore: () -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(state.rows.size, state.hasMore, state.error) {
        if (!state.hasMore || state.rows.isEmpty() || state.error != null) return@LaunchedEffect
        snapshotFlow {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= 0 && lastVisible >= state.rows.lastIndex - 2
        }.filter { it }.collect { onLoadMore() }
    }

    RevivedTheme {
        ApplyTransparentSystemBars(MiuixTheme.colorScheme.surface)
        Scaffold(
            containerColor = MiuixTheme.colorScheme.secondaryVariant,
            topBar = {
                SmallTopAppBar(title = "动态消息", navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                })
            }
        ) { padding ->
            Box(
                modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
                contentAlignment = Alignment.TopCenter
            ) {
                if (state.rows.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        when {
                            state.loading -> AppLoadingIndicator()
                            state.error != null -> TextButton(text = "重新加载", onClick = onLoadMore)
                            else -> Text("暂无动态消息", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.widthIn(max = 640.dp).fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.rows, key = { it.key }) { row ->
                            QZoneNotificationCard(row, controller, { onAvatarClick(row) }, { onReply(row) })
                        }
                        if (state.loading || state.error != null) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    if (state.loading) AppLoadingIndicator(Modifier.size(32.dp))
                                    else TextButton(text = "重新加载", onClick = onLoadMore)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QZoneNotificationCard(
    row: QZoneNotification,
    controller: HomeUiController,
    onAvatarClick: () -> Unit,
    onReply: () -> Unit
) {
    val colors = MiuixTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(color = colors.surfaceVariant, contentColor = colors.onSurface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.clip(CircleShape).clickable(onClickLabel = "查看${row.sender}的动态", onClick = onAvatarClick)) {
                    HostAvatar(controller, row.avatar, row.sender.take(1), 40)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(row.sender, color = colors.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    if (row.time.isNotBlank()) {
                        Text(row.time, color = colors.onSurfaceVariantSummary, fontSize = 12.sp)
                    }
                }
                if (row.canReply) {
                    IconButton(onClick = onReply) {
                        Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = "回复", tint = colors.primary)
                    }
                }
            }
            if (row.action.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (row.isLike) {
                        Box(
                            Modifier.size(28.dp).background(colors.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.ThumbUp, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(row.action, color = colors.onSurface, fontSize = 14.sp)
                }
            }
            if (row.originalText.isNotBlank() || row.pictures.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .background(colors.secondaryVariant, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (row.originalText.isNotBlank()) {
                        Text(row.originalText, color = colors.onSurfaceVariantActions, fontSize = 13.sp)
                    }
                    if (row.pictures.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.pictures.forEach { picture ->
                                Box(Modifier.size(90.dp).clip(RoundedCornerShape(8.dp))) {
                                    QZoneMediaImage(picture, Icons.Filled.Image)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
