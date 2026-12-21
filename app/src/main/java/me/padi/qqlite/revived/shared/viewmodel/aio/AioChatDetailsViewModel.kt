package me.padi.qqlite.revived.shared.viewmodel.aio

import android.util.Log
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.shared.model.aio.AioChatInfo
import me.padi.qqlite.revived.shared.model.aio.AioChatSetting
import me.padi.qqlite.revived.shared.model.aio.AioGroupAnnouncement
import me.padi.qqlite.revived.shared.model.aio.AioGroupMember

internal class AioChatDetailsViewModel : ViewModel() {
    private val _info = MutableStateFlow<LoadState<AioChatInfo>>(LoadState.Loading)
    private val _members = MutableStateFlow<LoadState<List<AioGroupMember>>>(LoadState.Loading)
    private val _announcements = MutableStateFlow<LoadState<List<AioGroupAnnouncement>>>(LoadState.Loading)
    private val _settingBusy = MutableStateFlow(false)
    private val _settingError = MutableStateFlow(false)
    val info = _info.asStateFlow()
    val members = _members.asStateFlow()
    val announcements = _announcements.asStateFlow()
    val settingBusy = _settingBusy.asStateFlow()
    val settingError = _settingError.asStateFlow()

    suspend fun loadInfo(request: suspend () -> AioChatInfo) = load(_info, request)
    suspend fun loadMembers(request: suspend () -> List<AioGroupMember>) = load(_members, request)
    suspend fun loadAnnouncements(request: suspend () -> List<AioGroupAnnouncement>) = load(_announcements, request)

    suspend fun updateSetting(setting: AioChatSetting, enabled: Boolean, request: suspend () -> Unit) {
        val current = (_info.value as? LoadState.Ready)?.value ?: return
        if (_settingBusy.value) return
        _settingBusy.value = true
        _settingError.value = false
        try {
            request()
            _info.value = LoadState.Ready(when (setting) {
                AioChatSetting.Pinned -> current.copy(pinned = enabled)
                AioChatSetting.Muted -> current.copy(muted = enabled)
            })
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(ModuleMainKt.TAG, "Unable to update QQ chat setting", error)
            _settingError.value = true
        } finally {
            _settingBusy.value = false
        }
    }

    private suspend fun <T> load(target: MutableStateFlow<LoadState<T>>, request: suspend () -> T) {
        target.value = LoadState.Loading
        target.value = try {
            LoadState.Ready(request())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(ModuleMainKt.TAG, "Unable to load QQ chat information", error)
            LoadState.Failed
        }
    }
}

internal sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data object Failed : LoadState<Nothing>
    data class Ready<T>(val value: T) : LoadState<T>
}
