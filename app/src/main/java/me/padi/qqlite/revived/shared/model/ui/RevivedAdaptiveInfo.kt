package me.padi.qqlite.revived.shared.model.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class RevivedWidthSizeClass {
    Compact,
    Medium,
    Expanded
}

data class RevivedAdaptiveInfo(
    val widthClass: RevivedWidthSizeClass,
    val isTablet: Boolean,
    val isLandscape: Boolean
) {
    companion object {
        fun create(width: Dp, height: Dp): RevivedAdaptiveInfo {
            val widthClass = when {
                width >= 840.dp -> RevivedWidthSizeClass.Expanded
                width >= 600.dp -> RevivedWidthSizeClass.Medium
                else -> RevivedWidthSizeClass.Compact
            }
            return RevivedAdaptiveInfo(
                widthClass = widthClass,
                isTablet = minOf(width, height) >= 600.dp || width >= 720.dp,
                isLandscape = width > height
            )
        }
    }
}
