package me.padi.qqlite.revived.shared.viewmodel.login

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class QrLoginViewModel : ViewModel() {
    private val _state = MutableStateFlow(State(Status.Loading, "二维码加载中"))
    val state = _state.asStateFlow()

    fun update(status: Status, message: String) {
        _state.value = State(status, message)
    }

    data class State(val status: Status, val message: String)

    enum class Status { Loading, Ready, Scanned, Success, Failed }
}
