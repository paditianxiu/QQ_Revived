package me.padi.qqlite.revived.shared.viewmodel.home

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import me.padi.qqlite.revived.shared.model.home.ContactNotificationListState
import me.padi.qqlite.revived.shared.model.home.ContactNotificationRow
import me.padi.qqlite.revived.shared.model.home.ContactNotificationTab
import me.padi.qqlite.revived.shared.model.home.ContactNotificationsUiState

internal class ContactNotificationsViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(ContactNotificationsUiState())
    val state = mutableState.asStateFlow()

    fun loading(tab: ContactNotificationTab) {
        updateList(tab) { it.copy(loading = true, error = null) }
    }

    fun loaded(tab: ContactNotificationTab, rows: List<ContactNotificationRow>, hasMore: Boolean = false) {
        updateList(tab) { ContactNotificationListState(rows = rows, loading = false, hasMore = hasMore) }
    }

    fun failed(tab: ContactNotificationTab, message: String) {
        updateList(tab) { it.copy(loading = false, error = message) }
    }

    fun reset() {
        mutableState.value = ContactNotificationsUiState()
    }

    private fun updateList(
        tab: ContactNotificationTab,
        update: (ContactNotificationListState) -> ContactNotificationListState
    ) {
        mutableState.update { state ->
            when (tab) {
                ContactNotificationTab.Friend -> state.copy(friend = update(state.friend))
                ContactNotificationTab.Group -> state.copy(group = update(state.group))
            }
        }
    }
}
