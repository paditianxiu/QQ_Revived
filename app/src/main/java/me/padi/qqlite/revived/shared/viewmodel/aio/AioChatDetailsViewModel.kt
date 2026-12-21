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
import me.padi.qqlite.revived.shared.model.aio.AioPersonProfile
import me.padi.qqlite.revived.shared.model.aio.AioFriendRequestResult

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

internal class AioPersonProfileViewModel : ViewModel() {
    private val _state = MutableStateFlow<LoadState<AioPersonProfile>>(LoadState.Loading)
    private val _application = MutableStateFlow<FriendApplication>(FriendApplication.Idle)
    val state = _state.asStateFlow()
    val application = _application.asStateFlow()

    suspend fun load(request: suspend () -> AioPersonProfile) {
        _state.value = LoadState.Loading
        _state.value = try {
            LoadState.Ready(request())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(ModuleMainKt.TAG, "Unable to load QQ avatar profile", error)
            LoadState.Failed
        }
    }

    suspend fun apply(request: suspend () -> AioFriendRequestResult) {
        if (_application.value in listOf(FriendApplication.Sending, FriendApplication.Sent)) return
        val profile = (_state.value as? LoadState.Ready)?.value ?: return
        _application.value = FriendApplication.Sending
        _application.value = try {
            when (val result = request()) {
                AioFriendRequestResult.Added -> {
                    _state.value = LoadState.Ready(profile.copy(isFriend = true))
                    FriendApplication.Idle
                }
                AioFriendRequestResult.Sent -> FriendApplication.Sent
                is AioFriendRequestResult.Failed -> FriendApplication.Failed(result.reason)
            }
        } catch (error: CancellationException) {
            _application.value = FriendApplication.Idle
            throw error
        } catch (error: Exception) {
            Log.w(ModuleMainKt.TAG, "Unable to submit QQ friend application", error)
            FriendApplication.Failed("好友申请失败，请重试")
        }
    }
}

internal sealed interface FriendApplication {
    data object Idle : FriendApplication
    data object Sending : FriendApplication
    data object Sent : FriendApplication
    data class Failed(val reason: String) : FriendApplication
}
