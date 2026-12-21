package me.padi.qqlite.revived.shared.model.home

internal data class QZoneNotification(
    val key: String,
    val sender: String,
    val time: String,
    val avatar: AvatarSpec,
    val action: String,
    val isLike: Boolean,
    val originalText: String,
    val pictures: List<PictureSpec>,
    val canReply: Boolean
)

internal data class QZoneNotificationsUiState(
    val rows: List<QZoneNotification> = emptyList(),
    val loading: Boolean = true,
    val hasMore: Boolean = false,
    val error: String? = null
)
