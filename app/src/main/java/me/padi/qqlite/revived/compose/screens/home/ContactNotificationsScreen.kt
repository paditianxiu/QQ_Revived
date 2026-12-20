package me.padi.qqlite.revived.compose.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.padi.qqlite.revived.compose.component.avatar.HostAvatar
import me.padi.qqlite.revived.compose.component.state.AppLoadingIndicator
import me.padi.qqlite.revived.compose.component.state.MiuixEmptyState
import me.padi.qqlite.revived.compose.component.state.MiuixLoadingState
import me.padi.qqlite.revived.compose.theme.ApplyTransparentSystemBars
import me.padi.qqlite.revived.compose.theme.RevivedTheme
import me.padi.qqlite.revived.shared.model.home.ContactNotificationRow
import me.padi.qqlite.revived.shared.model.home.ContactNotificationTab
import me.padi.qqlite.revived.shared.model.home.ContactNotificationsUiState
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ContactNotificationsScreen(
    state: ContactNotificationsUiState,
    controller: HomeUiController,
    onBack: () -> Unit,
    onRetry: (ContactNotificationTab) -> Unit,
    onOpen: (ContactNotificationRow) -> Unit,
    onGroupAction: (ContactNotificationRow, Boolean) -> Unit,
    onTabSelected: (ContactNotificationTab) -> Unit,
    onLoadMore: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(ContactNotificationTab.Friend) }
    var pendingGroupAction by remember { mutableStateOf<ContactNotificationRow?>(null) }
    val friendListState = rememberLazyListState()
    val groupListState = rememberLazyListState()
    val tab = selectedTab
    val list = when (tab) {
        ContactNotificationTab.Friend -> state.friend
        ContactNotificationTab.Group -> state.group
    }
    LaunchedEffect(tab) { onTabSelected(tab) }

    RevivedTheme {
        ApplyTransparentSystemBars(MiuixTheme.colorScheme.surface)
        Scaffold(
            containerColor = MiuixTheme.colorScheme.secondaryVariant,
            topBar = {
                SmallTopAppBar(
                    title = "我的通知",
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                ) {
                    TabRowWithContour(
                        tabs = notificationTabTitles,
                        selectedTabIndex = tab.ordinal,
                        onTabSelected = { selectedTab = ContactNotificationTab.entries[it] },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        maxWidth = 320.dp
                    )

                    val error = list.error
                    when {
                        list.rows.isNotEmpty() -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                state = if (tab == ContactNotificationTab.Friend) {
                                    friendListState
                                } else {
                                    groupListState
                                },
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (error != null) {
                                    item { NotificationLoadError(error) { onRetry(tab) } }
                                }
                                items(list.rows, key = { it.key }) { row ->
                                    val handleClick = {
                                        when (tab) {
                                            ContactNotificationTab.Friend -> onOpen(row)
                                            ContactNotificationTab.Group -> pendingGroupAction = row
                                        }
                                    }
                                    NotificationListItem(
                                        row = row,
                                        controller = controller,
                                        onOpen = handleClick,
                                        onAction = handleClick
                                    )
                                }
                                if (list.hasMore && error == null) {
                                    item(key = "load-more") {
                                        if (list.loading) {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                AppLoadingIndicator(Modifier.size(24.dp))
                                            }
                                        } else {
                                            TextButton(
                                                text = "加载更多",
                                                onClick = onLoadMore,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        list.loading -> MiuixLoadingState("正在加载通知")
                        error != null -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            NotificationLoadError(error) { onRetry(tab) }
                        }

                        else -> MiuixEmptyState("暂无${notificationTabTitles[tab.ordinal]}")
                    }
                }
            }
            pendingGroupAction?.let { row ->
                OverlayDialog(
                    show = true,
                    title = row.title,
                    summary = listOf(row.subtitle, row.detail).filter(String::isNotBlank)
                        .joinToString("\n").ifBlank { null },
                    onDismissRequest = { pendingGroupAction = null }
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            text = "拒绝",
                            onClick = {
                                pendingGroupAction = null
                                onGroupAction(row, false)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            text = "同意",
                            onClick = {
                                pendingGroupAction = null
                                onGroupAction(row, true)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationListItem(
    row: ContactNotificationRow,
    controller: HomeUiController,
    onOpen: () -> Unit,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(12.dp),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surface,
            contentColor = MiuixTheme.colorScheme.onSurface
        ),
        showIndication = row.clickable,
        onClick = onOpen.takeIf { row.clickable }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HostAvatar(controller = controller, spec = row.avatar, fallback = row.title)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(text = row.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                for (text in listOf(row.subtitle, row.detail)) {
                    if (text.isNotBlank()) {
                        Text(
                            text = text,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            row.actionLabel?.takeIf(String::isNotBlank)?.let { label ->
                TextButton(
                    text = label,
                    onClick = onAction,
                    minWidth = 48.dp,
                    insideMargin = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationLoadError(error: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = error.ifBlank { "通知加载失败" },
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center
        )
        TextButton(text = "重试", onClick = onRetry)
    }
}

private val notificationTabTitles = listOf("好友通知", "群通知")
