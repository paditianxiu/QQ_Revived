package me.padi.qqlite.revived.shared.model.aio

import me.padi.qqlite.revived.shared.model.home.AvatarSpec

internal data class AioProfileTarget(
    val avatar: AvatarSpec,
    val displayName: String,
    val isSelf: Boolean,
    val groupCode: Long?,
    val groupName: String?
)

internal data class AioPersonProfile(
    val nickname: String? = null,
    val number: Long? = null,
    val signature: String? = null,
    val qid: String? = null,
    val birthday: String? = null,
    val location: String? = null,
    val groupCard: String? = null,
    val groupRole: String? = null,
    val groupTitle: String? = null,
    val friendUid: String? = null,
    val isFriend: Boolean? = null
)

internal sealed interface AioFriendRequestResult {
    data object Added : AioFriendRequestResult
    data object Sent : AioFriendRequestResult
    data class Failed(val reason: String) : AioFriendRequestResult
}
