package me.padi.qqlite.revived.shared.model.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal data class QavWindowInfo(
    val horizontalPadding: Dp,
    val verticalPadding: Dp,
    val voiceAvatarSize: Dp,
    val videoIdentityAvatarSize: Dp,
    val peerNameSize: Dp,
    val statusTextSize: Dp,
    val controlButtonSize: Dp,
    val controlIconSize: Dp,
    val controlSpacing: Dp,
    val controlLabelTopPadding: Dp
) {
    companion object {
        fun create(width: Dp, height: Dp): QavWindowInfo {
            val adaptive = RevivedAdaptiveInfo.create(width, height)
            val narrow = width > 0.dp && width < 360.dp
            val short = adaptive.isLandscape && height < 480.dp
            return QavWindowInfo(
                horizontalPadding = if (narrow) 12.dp else 18.dp,
                verticalPadding = if (short) 12.dp else 20.dp,
                voiceAvatarSize = if (short) 64.dp else 88.dp,
                videoIdentityAvatarSize = 42.dp,
                peerNameSize = 24.dp,
                statusTextSize = 13.dp,
                controlButtonSize = if (narrow || short) 48.dp else 58.dp,
                controlIconSize = if (narrow || short) 24.dp else 28.dp,
                controlSpacing = if (narrow) 12.dp else 20.dp,
                controlLabelTopPadding = 8.dp
            )
        }
    }
}
