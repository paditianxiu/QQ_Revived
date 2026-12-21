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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.github.panpf.zoomimage.CoilZoomAsyncImage
import me.padi.qqlite.revived.compose.component.avatar.HostAvatar
import me.padi.qqlite.revived.compose.component.avatar.ImageLoadingIndicator
import me.padi.qqlite.revived.compose.component.avatar.rememberImageRequest
import me.padi.qqlite.revived.compose.component.state.AppLoadingIndicator
import me.padi.qqlite.revived.compose.screens.home.*
import me.padi.qqlite.revived.shared.model.home.HomeWindowInfo
import me.padi.qqlite.revived.shared.model.home.HomeUiState
import me.padi.qqlite.revived.shared.model.home.PictureSpec
import me.padi.qqlite.revived.shared.model.home.QZoneFeedRow
import me.padi.qqlite.revived.shared.model.home.QZoneVideoSpec
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.window.WindowDialog

private data class QZonePictureSelection(val pictures: List<PictureSpec>, val index: Int)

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
    var pictureSelection by remember { mutableStateOf<QZonePictureSelection?>(null) }
    var commentTarget by remember { mutableStateOf<QZoneFeedRow?>(null) }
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
            QZoneFeedCard(
                controller = controller,
                row = row,
                onCommentClick = { commentTarget = row },
                onPictureClick = { index -> pictureSelection = QZonePictureSelection(row.pictures, index) }
            )
        }
        item(key = "qzone-bottom-spacer") {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
    pictureSelection?.let { selection ->
        QZonePictureViewer(selection) { pictureSelection = null }
    }
    commentTarget?.let { target ->
        QZoneCommentDialog(
            row = target,
            onDismiss = { commentTarget = null },
            onSend = { controller.sendQZoneComment(target, it) }
        )
    }
}

@Composable
private fun QZoneFeedCard(
    controller: HomeUiController,
    row: QZoneFeedRow,
    onCommentClick: () -> Unit,
    onPictureClick: (Int) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = onCommentClick,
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
                QZonePictures(row, onPictureClick)
            }
            row.video?.let { video ->
                QZoneVideoPreview(controller, row, video)
            }
            QZoneFeedEngagement(row)
        }
    }
}

@Composable
private fun QZoneCommentDialog(row: QZoneFeedRow, onDismiss: () -> Unit, onSend: suspend (String) -> String?) {
    val scope = rememberCoroutineScope()
    var draft by rememberSaveable(row.key) { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val sendEnabled = draft.isNotBlank() && !sending

    WindowDialog(
        title = "评论动态",
        summary = row.title,
        show = true,
        onDismissRequest = { if (!sending) onDismiss() }
    ) {
        val focusRequester = remember { FocusRequester() }
        val dismiss = LocalDismissState.current ?: onDismiss
        LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TextField(
                value = draft,
                onValueChange = {
                    draft = it
                    error = null
                },
                label = "评论内容",
                enabled = !sending,
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).focusRequester(focusRequester)
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(text = "取消", onClick = dismiss, enabled = !sending, modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        if (sending) return@Button
                        val text = draft.trim().takeIf(String::isNotEmpty) ?: return@Button
                        sending = true
                        error = null
                        scope.launch {
                            val failure = onSend(text)
                            sending = false
                            if (failure == null) dismiss() else error = failure
                        }
                    },
                    enabled = sendEnabled,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (sending) "正在发送" else "发送",
                        color = if (sendEnabled) MiuixTheme.colorScheme.onPrimary
                        else MiuixTheme.colorScheme.disabledOnPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun QZoneFeedEngagement(row: QZoneFeedRow) {
    var expanded by rememberSaveable(row.key) { mutableStateOf(false) }
    val previewCount = 4
    val hiddenComments = (row.comments.size - previewCount).coerceAtLeast(0)
    val visibleComments = if (expanded) row.comments else row.comments.take(previewCount)
    val secondaryColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val likeColor = if (row.isLiked) MiuixTheme.colorScheme.primary else secondaryColor

    Column(
        modifier = Modifier.padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            QZoneEngagementCount(Icons.Outlined.ChatBubbleOutline, row.commentCount, "评论", secondaryColor)
            QZoneEngagementCount(
                if (row.isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                row.likeCount,
                "点赞",
                likeColor
            )
        }
        for (comment in visibleComments) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                        append(comment.author.ifBlank { "用户" })
                        if (comment.replyTo != null) append(" 回复 ${comment.replyTo}")
                        append("：")
                    }
                    append(comment.text)
                },
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions
            )
        }
        if (hiddenComments > 0) {
            TextButton(
                text = if (expanded) "收起评论" else "展开其余 $hiddenComments 条评论",
                onClick = { expanded = !expanded }
            )
        }
    }
}

@Composable
private fun QZoneEngagementCount(icon: ImageVector, count: Int, label: String, color: Color) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$label $count" },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(count.toString(), color = color, fontSize = 13.sp)
    }
}

@Composable
private fun QZonePictures(row: QZoneFeedRow, onPictureClick: (Int) -> Unit) {
    val pictures = row.pictures
    val declaredPictureCount = maxOf(row.totalPictureCount, pictures.size)
    val gridPictures = remember(pictures) { pictures.take(9) }
    val remainingCount = pictures.size - gridPictures.size

    if (gridPictures.isEmpty()) {
        Text(
            text = "图片暂不可用（共 ${declaredPictureCount} 张）",
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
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
                        onClick = { onPictureClick(index) }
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

}

@Composable
private fun QZonePictureViewer(selection: QZonePictureSelection, onDismiss: () -> Unit) {
    val pictures = selection.pictures
    val pagerState = rememberPagerState(initialPage = selection.index) { pictures.size }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(modifier = Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
            Box(
                modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${pictures.size}",
                    color = Color.White,
                    fontSize = 14.sp
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterEnd),
                    minWidth = 44.dp,
                    minHeight = 44.dp,
                    backgroundColor = Color.Transparent
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "关闭大图", tint = Color.White)
                }
            }
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                pageSpacing = 12.dp,
                userScrollEnabled = pictures.size > 1
            ) { page ->
                QZoneLargePicture(pictures[page], page)
            }
        }
    }
}

@Composable
private fun QZoneLargePicture(picture: PictureSpec, page: Int) {
    val sources = remember(picture) {
        (picture.largeImageValues + picture.value + picture.alternateValues)
            .filter(String::isNotBlank).distinct()
    }
    var sourceIndex by remember(sources) { mutableIntStateOf(0) }
    val request = rememberImageRequest(sources.getOrNull(sourceIndex), "qzone-large-picture")
    var loaded by remember(request) { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (request == null) {
            Text("图片加载失败", color = Color.White, fontSize = 14.sp)
        } else {
            if (!loaded) AppLoadingIndicator(modifier = Modifier.size(36.dp), color = Color.White)
            CoilZoomAsyncImage(
                model = request,
                contentDescription = "第 ${page + 1} 张图片",
                contentScale = ContentScale.Fit,
                onSuccess = { loaded = true },
                onError = { sourceIndex += 1 },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun QZonePictureThumb(
    picture: PictureSpec,
    modifier: Modifier,
    remainingCount: Int,
    onClick: () -> Unit
) {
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
internal fun QZoneMediaImage(picture: PictureSpec?, placeholderIcon: ImageVector) {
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

