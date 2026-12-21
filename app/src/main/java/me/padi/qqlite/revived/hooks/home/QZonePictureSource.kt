package me.padi.qqlite.revived.hooks.home

import me.padi.qqlite.revived.shared.model.home.PictureSpec
import me.padi.qqlite.revived.shared.model.home.PictureUrlSpec
import me.padi.qqlite.revived.shared.model.home.normalizedImageValue
import java.io.File

internal fun Any.extractQZonePictures(): List<PictureSpec> {
    val pictures = findFieldValue("pics") as? List<*> ?: return emptyList()
    return pictures.mapNotNull { it?.toQZonePicture() }
}

internal fun Any.toQZonePicture(): PictureSpec? {
    val local = (findFieldValue("localFileUrl") as? String)
        ?.takeIf { it.isNotBlank() && File(it).isFile }
    val largeUrls = listOfNotNull(
        (findFieldValue("originUrl") ?: invokeNoArg("getOriginUrl"))?.toPictureUrlSpec(),
        (findFieldValue("bigUrl") ?: invokeNoArg("getBigUrl"))?.toPictureUrlSpec()
    )
    val urls = listOfNotNull(findFieldValue("currentUrl"), invokeNoArg("getCurrentUrl"))
        .mapNotNull { it.toPictureUrlSpec() } + largeUrls.asReversed() +
        listOfNotNull(invokeNoArg("getPicUrlDec")?.toPictureUrlSpec())
    val available = (listOfNotNull(local) + urls.mapNotNull { it.value.normalizedImageValue() }).distinct()
    val first = available.firstOrNull() ?: return null
    return PictureSpec(
        value = first,
        isLocalFile = first == local,
        width = urls.firstOrNull()?.width ?: 0,
        height = urls.firstOrNull()?.height ?: 0,
        alternateValues = available.drop(1),
        largeImageValues = largeUrls.mapNotNull { it.value.normalizedImageValue() }.distinct()
    )
}

private fun Any.toPictureUrlSpec(): PictureUrlSpec? {
    val url = (findFieldValue("url") as? String)?.takeIf(String::isNotBlank) ?: return null
    return PictureUrlSpec(
        value = url,
        width = (findFieldValue("width") as? Number)?.toInt() ?: 0,
        height = (findFieldValue("height") as? Number)?.toInt() ?: 0
    )
}
