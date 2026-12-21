package me.padi.qqlite.revived.shared.model.aio

internal data class AioGroupAnnouncement(
    val title: String,
    val text: String,
    val publishedAtSeconds: Long,
    val pinned: Boolean,
    val imageCount: Int,
    val id: String? = null,
    val isSummary: Boolean = false
)

internal fun List<AioGroupAnnouncement>.withGroupNotice(notice: String?): List<AioGroupAnnouncement> {
    if (notice.isNullOrBlank()) return this
    val normalized = notice.normalizedNotice()
    if (any {
        val body = it.text.normalizedNotice()
        val fullText = listOf(it.title, it.text).joinToString(" ").normalizedNotice()
        normalized == body || normalized == fullText ||
            (!it.isSummary && (body.startsWith(normalized) || fullText.startsWith(normalized)))
    }) return this
    return this + AioGroupAnnouncement(
        title = "",
        text = notice,
        publishedAtSeconds = 0L,
        pinned = false,
        imageCount = 0,
        isSummary = true
    )
}

private fun String.normalizedNotice(): String = trim().replace(noticeWhitespace, " ")

private val noticeWhitespace = Regex("\\s+")
