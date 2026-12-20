package me.padi.qqlite.revived.shared.model.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal data class AioWindowInfo(
    val topBarHeight: Dp,
    val topBarHorizontalPadding: Dp,
    val titleMaxWidth: Dp,
    val listHorizontalPadding: Dp,
    val listVerticalPadding: Dp,
    val listItemSpacing: Dp,
    val bubbleMaxWidth: Dp,
    val inputHorizontalPadding: Dp,
    val inputVerticalPadding: Dp,
    val inputMaxHeight: Dp,
    val emojiSheetMaxWidth: Dp,
    val emojiSystemColumns: Int,
    val emojiPackColumns: Int
) {
    companion object {
        fun create(width: Dp, height: Dp): AioWindowInfo {
            val adaptive = RevivedAdaptiveInfo.create(width, height)
            val wide = adaptive.isTablet
            return AioWindowInfo(
                topBarHeight = if (adaptive.isLandscape && height < 480.dp) 52.dp else 58.dp,
                topBarHorizontalPadding = if (wide) 18.dp else 10.dp,
                titleMaxWidth = if (wide) 300.dp else 172.dp,
                listHorizontalPadding = if (wide) 20.dp else 12.dp,
                listVerticalPadding = 12.dp,
                listItemSpacing = 10.dp,
                bubbleMaxWidth = if (wide) 420.dp else 292.dp,
                inputHorizontalPadding = if (wide) 16.dp else 10.dp,
                inputVerticalPadding = 8.dp,
                inputMaxHeight = 112.dp,
                emojiSheetMaxWidth = 640.dp,
                emojiSystemColumns = if (wide) 8 else 5,
                emojiPackColumns = if (wide) 5 else 3
            )
        }
    }
}
