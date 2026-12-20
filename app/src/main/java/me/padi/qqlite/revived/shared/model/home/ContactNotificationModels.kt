package me.padi.qqlite.revived.shared.model.home

enum class ContactNotificationTab {
    Friend,
    Group
}

data class ContactNotificationsUiState(
    val friend: ContactNotificationListState = ContactNotificationListState(),
    val group: ContactNotificationListState = ContactNotificationListState()
)

data class ContactNotificationListState(
    val rows: List<ContactNotificationRow> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val hasMore: Boolean = false
)

data class ContactNotificationRow(
    val key: String,
    val title: String,
    val subtitle: String = "",
    val detail: String = "",
    val avatar: AvatarSpec? = null,
    val actionLabel: String? = null,
    val clickable: Boolean = false
)
