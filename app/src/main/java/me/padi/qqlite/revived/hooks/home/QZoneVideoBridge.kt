package me.padi.qqlite.revived.hooks.home

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageView
import me.padi.qqlite.revived.ModuleMainKt
import me.padi.qqlite.revived.shared.model.home.PictureSpec
import me.padi.qqlite.revived.shared.model.home.QZoneFeedRow
import me.padi.qqlite.revived.shared.model.home.QZoneVideoSpec
import me.padi.qqlite.revived.shared.model.home.normalizedImageValue
import me.padi.qqlite.revived.utils.findActivity
import java.io.File
import kotlin.math.roundToInt

internal fun Any.extractQZoneVideo(): QZoneVideoSpec? {
    val video = qZoneVideoInfo() ?: return null
    val duration = (video.findFieldValue("videoTime") as? Number)?.toLong()
        ?.takeIf { it > 0L }
        ?.let { (it / 1000.0).roundToInt().coerceAtLeast(1) }
    return QZoneVideoSpec(cover = video.qZoneVideoCover(), durationSeconds = duration)
}

internal fun openQZoneVideo(context: Context, row: QZoneFeedRow, anchor: View): Boolean {
    val fragment = row.fragmentRef.get() ?: return false
    val video = row.rawFeed.qZoneVideoInfo() ?: return false
    val url = video.qZoneVideoUrl()?.takeIf(String::isNotBlank) ?: return false
    val playbackUrl = when {
        url.startsWith("//") -> "https:$url"
        url.startsWith("/") -> url.takeIf { File(it).isFile }
        url.startsWith("file:", ignoreCase = true) ->
            url.takeIf { Uri.parse(it).path?.let { path -> File(path).isFile } == true }
        else -> url
    } ?: return false

    val fragmentContext = fragment.invokeNoArg("getContext") as? Context
    val hostContext = fragmentContext ?: anchor.context.findActivity() ?: context
    return runCatching {
        val loader = requireNotNull(fragment.javaClass.classLoader)
        val fragmentType = loader.loadClass(FRAGMENT_CLASS)
        val mediaType = loader.loadClass("$GALLERY_BEAN_PACKAGE.RFWLayerItemMediaInfo")
        val videoType = loader.loadClass("$GALLERY_BEAN_PACKAGE.RFWLayerVideoInfo")
        val pictureType = loader.loadClass("$GALLERY_BEAN_PACKAGE.RFWLayerPicInfo")
        val pictureItemType = loader.loadClass("$GALLERY_BEAN_PACKAGE.RFWLayerPicInfo\$RFWPicInfo")
        val hostVideo = videoType.getConstructor().newInstance().also {
            videoType.getField("b").set(it, video.findFieldValue("videoId") as? String)
            videoType.getField("d").set(it, playbackUrl)
            videoType.getMethod("b", String::class.java).invoke(it, playbackUrl)
        }
        val poster = row.video?.cover?.value.orEmpty()
        val hostPictureItem = pictureItemType.getConstructor().newInstance().also {
            pictureItemType.getField("c").set(it, poster)
        }
        val hostPicture = pictureType.getConstructor().newInstance().also {
            pictureType.getMethod("b", pictureItemType).invoke(it, hostPictureItem)
            pictureType.getField("b").set(it, poster)
        }
        val media = mediaType.getConstructor().newInstance().also {
            mediaType.getField("b").set(it, hostVideo)
            mediaType.getField("c").set(it, hostPicture)
        }
        val launch = loader.loadClass(GALLERY_LAUNCHER).getMethod(
            "d",
            Context::class.java,
            fragmentType,
            ImageView::class.java,
            List::class.java,
            Integer.TYPE,
            Bundle::class.java
        )
        launch.invoke(null, hostContext, fragment, null, arrayListOf(media), 0, Bundle())
        true
    }.onFailure {
        Log.w(ModuleMainKt.TAG, "Unable to open QZone video", it)
    }.getOrDefault(false)
}

private fun Any.qZoneVideoInfo(): Any? {
    val direct = invokeNoArg("getVideoInfo")
    if (!direct?.qZoneVideoUrl().isNullOrBlank()) return direct

    val original = invokeNoArg("getOriginalInfo")?.invokeNoArg("getVideoInfo")
    return original ?: direct
}

private fun Any.qZoneVideoUrl(): String? = findFieldValue("videoUrl")
    ?.findFieldValue("url") as? String

private fun Any.qZoneVideoCover(): PictureSpec? {
    val videoUrl = qZoneVideoUrl()
    for (key in listOf("currentUrl", "bigUrl", "originUrl", "coverUrl")) {
        val picture = findFieldValue(key) ?: continue
        val rawUrl = picture.findFieldValue("url") as? String ?: continue
        if (rawUrl == videoUrl) continue
        val url = rawUrl.normalizedImageValue() ?: continue
        val file = when {
            url.startsWith("/") -> File(url)
            url.startsWith("file:", ignoreCase = true) -> Uri.parse(url).path?.let(::File)
            else -> null
        }
        if (file != null && !file.isFile) continue
        return PictureSpec(
            value = file?.path ?: url,
            isLocalFile = file != null,
            width = (picture.findFieldValue("width") as? Number)?.toInt() ?: 0,
            height = (picture.findFieldValue("height") as? Number)?.toInt() ?: 0
        )
    }
    return null
}

private const val GALLERY_BEAN_PACKAGE = "com.tencent.richframework.gallery.bean"
private const val GALLERY_LAUNCHER = "com.tencent.qqnt.watch.gallery.preview.RFWLayerLaunchUtilKt"
