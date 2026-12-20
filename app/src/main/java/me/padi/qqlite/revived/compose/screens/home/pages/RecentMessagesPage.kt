package me.padi.qqlite.revived.compose.screens.home.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import me.padi.qqlite.revived.compose.component.state.AppLoadingIndicator
import me.padi.qqlite.revived.compose.screens.home.*
import me.padi.qqlite.revived.shared.model.home.HomeWindowInfo
import me.padi.qqlite.revived.shared.model.home.HomeUiState
import me.padi.qqlite.revived.shared.model.home.RecentPagination
import me.padi.qqlite.revived.shared.model.home.RecentRow
import me.padi.qqlite.revived.shared.model.home.coerceInHome
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
internal fun RecentMessagesPage(
    controller: HomeUiController,
    uiState: HomeUiState,
    windowInfo: HomeWindowInfo,
    barPadding: PaddingValues,
) {
    val rows = uiState.recentRows
    if (rows.isEmpty()) {
        EmptyHomePage("等待消息数据")
        return
    }
    val pinnedRows = rows.filter { it.pinned }
    val recentRows = rows.filterNot { it.pinned }
    var pinnedExpanded by remember { mutableStateOf(true) }
    val listState = rememberHomeListState(uiState.recentScroll)
    PersistListScroll(listState, controller::updateRecentScroll)
    val canRequestMore = {
        val state = controller.uiState.value
        val selectedPage = state.pages.getOrNull(state.currentIndex.coerceInHome(state.pages))
        selectedPage?.title == "消息" && state.recentPagination == RecentPagination.Idle
    }
    LaunchedEffect(controller, listState) {
        snapshotFlow {
            listState.isScrollInProgress && listState.lastScrolledForward && !listState.canScrollForward
        }.collect { reachedEnd ->
            if (reachedEnd && canRequestMore()) controller.requestRecentLoadMore()
        }
    }
    val loadMoreOnScroll = remember(controller, listState) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput &&
                    (consumed.y < 0f || available.y < 0f)
                ) {
                    requestIfNearEnd()
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (consumed.y < 0f || available.y < 0f) {
                    requestIfNearEnd()
                }
                return Velocity.Zero
            }

            private fun requestIfNearEnd() {
                if (!canRequestMore()) return

                val layout = listState.layoutInfo
                val lastVisible = layout.visibleItemsInfo.lastOrNull() ?: return
                val nearEnd = lastVisible.index >= layout.totalItemsCount - 3 &&
                    lastVisible.offset + lastVisible.size <= layout.viewportEndOffset
                if (!listState.canScrollForward || nearEnd) {
                    controller.requestRecentLoadMore()
                }
            }
        }
    }
    val pagination = uiState.recentPagination
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .overScrollVertical()
            .nestedScroll(loadMoreOnScroll),
        state = listState,
        contentPadding = PaddingValues(
            top = barPadding.calculateTopPadding() + 16.dp,
            bottom = barPadding.calculateBottomPadding() + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(windowInfo.listItemSpacing)
    ) {
        item(key = "recent-top-spacer") {
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (pinnedRows.isNotEmpty()) {
            item(key = "pinned-title") {
                PinnedMessagesHeader(
                    expanded = pinnedExpanded,
                    onToggle = { pinnedExpanded = !pinnedExpanded }
                )
            }
            item(key = "pinned-content") {
                    AnimatedVisibility(
                        visible = pinnedExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(windowInfo.listItemSpacing)) {
                            pinnedRows.forEach { row ->
                                RecentMessageRow(
                                    controller = controller,
                                row = row,
                                icon = Icons.Filled.PushPin
                            )
                        }
                    }
                }
            }
        }
        if (recentRows.isNotEmpty()) {
            item(key = "recent-title") {
                SmallTitle(text = "最近消息")
            }
        }
        items(recentRows, key = { it.key }) { row ->
            RecentMessageRow(
                controller = controller,
                row = row,
                icon = Icons.AutoMirrored.Filled.Chat
            )
        }
        if (pagination != RecentPagination.Idle) {
            item(key = "recent-pagination") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (pagination) {
                        RecentPagination.Loading -> AppLoadingIndicator(Modifier.size(24.dp))
                        RecentPagination.Failed -> TextButton(
                            text = "加载失败，重试",
                            onClick = controller::requestRecentLoadMore
                        )
                        RecentPagination.End -> Text(
                            text = "已加载全部会话",
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                        RecentPagination.Idle -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnedMessagesHeader(
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            SmallTitle(text = "置顶消息")
        }
        IconButton(
            onClick = onToggle,
            minWidth = 36.dp,
            minHeight = 36.dp,
            cornerRadius = 18.dp,
            backgroundColor = MiuixTheme.colorScheme.surfaceVariant
        ) {
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "折叠置顶消息" else "展开置顶消息",
                tint = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun RecentMessageRow(
    controller: HomeUiController,
    row: RecentRow,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    HomeListRow(
        controller = controller,
        title = row.title,
        subtitle = row.summary,
        meta = row.time,
        badge = row.unread.takeIf { it > 0 }?.toString(),
        leading = row.title.take(1),
        avatar = row.avatar,
        icon = icon,
        onClick = { controller.clickRecent(row) },
        onLongClick = { controller.longClickRecent(row) }
    )
}


