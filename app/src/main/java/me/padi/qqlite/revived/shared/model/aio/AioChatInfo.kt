package me.padi.qqlite.revived.shared.model.aio

import me.padi.qqlite.revived.shared.model.home.AvatarSpec

internal enum class AioChatDetailsPage { Info, Members, Announcements }

internal enum class AioChatSetting { Pinned, Muted }

internal data class AioChatInfo(
    val name: String? = null,
    val number: Long? = null,
    val description: String? = null,
    val groupNotice: String? = null,
    val memberCount: Int? = null,
    val pinned: Boolean? = null,
    val muted: Boolean? = null
)

internal data class AioGroupMember(
    val avatar: AvatarSpec,
    val name: String,
    val role: String?
)
