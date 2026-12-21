package me.padi.qqlite.revived.shared.viewmodel.home

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import me.padi.qqlite.revived.shared.model.home.QZoneNotification
import me.padi.qqlite.revived.shared.model.home.QZoneNotificationsUiState

internal class QZoneNotificationsViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(QZoneNotificationsUiState())
    val state = mutableState.asStateFlow()

    fun loading() = mutableState.update { it.copy(loading = true, error = null) }

    fun loaded(rows: List<QZoneNotification>, hasMore: Boolean) {
        mutableState.value = QZoneNotificationsUiState(rows = rows, loading = false, hasMore = hasMore)
    }

    fun failed() = mutableState.update { it.copy(loading = false, error = "动态消息加载失败") }
}
