package me.padi.qqlite.revived.compose.screens.home.pages

import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import me.padi.qqlite.revived.compose.component.avatar.HostAvatar
import me.padi.qqlite.revived.compose.component.avatar.ImageLoadingIndicator
import me.padi.qqlite.revived.compose.component.avatar.rememberImageRequest
import me.padi.qqlite.revived.compose.screens.home.*
import me.padi.qqlite.revived.shared.model.home.HomeWindowInfo
import me.padi.qqlite.revived.shared.model.home.HomeUiState
import me.padi.qqlite.revived.shared.model.home.PictureSpec
import me.padi.qqlite.revived.shared.model.home.QZoneFeedRow
import me.padi.qqlite.revived.shared.model.home.QZoneVideoSpec
import kotlinx.coroutines.flow.distinctUntilChanged
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.window.WindowBottomSheet

@Composable
internal fun QZoneFeedPage(
    controller: HomeUiController,
    uiState: HomeUiState,
    windowInfo: HomeWindowInfo,
    barPadding: PaddingValues,
) {
    val rows = uiState.qzoneFeeds
    if (rows.isEmpty()) {
        EmptyHomePage("等待动态数据")
        return
    }
    val listState = rememberHomeListState(uiState.qzoneScroll)
    PersistListScroll(listState, controller::updateQZoneScroll)
    LaunchedEffect(listState, rows.size) {
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible to layoutInfo.totalItemsCount
        }.distinctUntilChanged().collect { (lastVisible, totalItems) ->
            if (totalItems > 0 && lastVisible >= totalItems - 4) {
                controller.requestQZoneLoadMore()
            }
        }
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .overScrollVertical(),
        state = listState,
        contentPadding = PaddingValues(
            top = barPadding.calculateTopPadding() + 16.dp,
            bottom = barPadding.calculateBottomPadding() + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(windowInfo.listItemSpacing)
    ) {
        item(key = "qzone-top-spacer") {
            Spacer(modifier = Modifier.height(8.dp))
        }
        items(rows, key = { it.key }) { row ->
            QZoneFeedCard(controller, row)
        }
        item(key = "qzone-bottom-spacer") {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun QZoneFeedCard(
    controller: HomeUiController,
    row: QZoneFeedRow
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = { controller.clickQZone(row, null) },
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surfaceVariant,
            contentColor = MiuixTheme.colorScheme.onSurface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HostAvatar(controller, row.avatar, row.title.take(1), 40)
                Column(
                    modifier = Modifier
                        .padding(start = 10.dp)
                        .weight(1f)
                ) {
                    Text(
                        row.title,
                        color = MiuixTheme.colorScheme.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        row.time.ifBlank { "动态" },
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        fontSize = 11.sp
                    )
                }
                Icon(
                    Icons.Filled.DynamicFeed,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary
                )
            }
            if (row.summary.isNotBlank()) {
                Text(
                    text = row.summary,
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    fontSize = 13.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            if (row.pictures.isNotEmpty() || row.totalPictureCount > 0) {
                QZonePictures(row)
            }
            row.video?.let { video ->
                QZoneVideoPreview(controller, row, video)
            }
        }
    }
}

@Composable
private fun QZonePictures(row: QZoneFeedRow) {
    val pictures = row.pictures
    val declaredPictureCount = maxOf(row.totalPictureCount, pictures.size)
    val gridPictures = remember(pictures) { pictures.take(9) }
    val remainingCount = (declaredPictureCount - gridPictures.size).coerceAtLeast(0)
    val gridState = rememberLazyGridState()
    var showBottomSheet by remember(row.key) { mutableStateOf(false) }

    if (gridPictures.isEmpty()) {
        TextButton(
            text = "查看全部图片",
            onClick = { showBottomSheet = true },
            modifier = Modifier.padding(top = 10.dp)
        )
    } else Column(
        modifier = Modifier
            .padding(top = 10.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        gridPictures.chunked(3).forEachIndexed { rowIndex, rowPictures ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowPictures.forEachIndexed { columnIndex, picture ->
                    val index = rowIndex * 3 + columnIndex
                    QZonePictureThumb(
                        picture = picture,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f),
                        remainingCount = if (remainingCount > 0 && index == gridPictures.lastIndex) {
                            remainingCount
                        } else {
                            0
                        },
                        onClick = { showBottomSheet = true }
                    )
                }
                repeat(3 - rowPictures.size) {
                    Spacer(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                    )
                }
            }
        }
    }

    WindowBottomSheet(
        show = showBottomSheet,
        title = "全部图片",
        endAction = {
            IconButton(
                onClick = { showBottomSheet = false },
                minWidth = 36.dp,
                minHeight = 36.dp,
                cornerRadius = 18.dp,
                backgroundColor = MiuixTheme.colorScheme.surfaceVariant
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "关闭",
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        },
        onDismissRequest = { showBottomSheet = false }
    ) {
        QZonePictureSheetContent(
            pictures = pictures,
            gridState = gridState,
            totalPictureCount = declaredPictureCount
        )
    }
}

@Composable
private fun QZonePictureSheetContent(
    pictures: List<PictureSpec>,
    gridState: LazyGridState,
    totalPictureCount: Int
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        modifier = Modifier
            .fillMaxWidth()
            .height(480.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        gridItemsIndexed(pictures, key = { index, picture -> "$index:${picture.value}" }) { _, picture ->
            QZonePictureThumb(
                picture = picture,
                modifier = Modifier.aspectRatio(1f),
                remainingCount = 0,
                onClick = null
            )
        }
        if (pictures.size < totalPictureCount) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "已显示 ${pictures.size} / $totalPictureCount 张",
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    textAlign = TextAlign.Center,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        }
    }
}

@Composable
private fun QZonePictureThumb(
    picture: PictureSpec,
    modifier: Modifier,
    remainingCount: Int,
    onClick: (() -> Unit)?
) {
    val content: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            QZoneMediaImage(picture, Icons.Filled.Image)
            if (remainingCount > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.46f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "+$remainingCount",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (onClick != null) {
        Card(
            modifier = modifier,
            pressFeedbackType = PressFeedbackType.Sink,
            showIndication = true,
            onClick = onClick,
            colors = CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.surfaceVariant,
                contentColor = MiuixTheme.colorScheme.onSurface
            )
        ) {
            content()
        }
    } else {
        Card(
            modifier = modifier,
            colors = CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.surfaceVariant,
                contentColor = MiuixTheme.colorScheme.onSurface
            )
        ) {
            content()
        }
    }
}

@Composable
private fun QZoneVideoPreview(
    controller: HomeUiController,
    row: QZoneFeedRow,
    video: QZoneVideoSpec
) {
    val anchor = LocalView.current
    Card(
        modifier = Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .semantics { contentDescription = "播放视频" },
        insideMargin = PaddingValues(0.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = {
            if (!controller.openQZoneVideo(row, anchor)) {
                Toast.makeText(anchor.context, "暂时无法播放视频", Toast.LENGTH_SHORT).show()
            }
        },
        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.surface)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            QZoneMediaImage(video.cover, Icons.Filled.Videocam)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White)
            }
            video.durationSeconds?.takeIf { it > 0 }?.let { seconds ->
                Text(
                    text = DateUtils.formatElapsedTime(seconds.toLong()),
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.66f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun QZoneMediaImage(picture: PictureSpec?, placeholderIcon: ImageVector) {
    val sources = remember(picture) {
        picture?.let { (listOf(it.value) + it.alternateValues).filter(String::isNotBlank).distinct() }
            .orEmpty()
    }
    var sourceIndex by remember(sources) { mutableIntStateOf(0) }
    val source = sources.getOrNull(sourceIndex)
    val request = rememberImageRequest(value = source, cacheKeyPrefix = "qzone-picture")
    var loaded by remember(request) { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (request == null) {
            Icon(
                placeholderIcon,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        } else {
            if (!loaded) ImageLoadingIndicator()
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { loaded = true },
                onError = { sourceIndex += 1 },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

