package me.padi.qqlite.revived.compose.component.avatar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import me.padi.qqlite.revived.compose.component.state.AppLoadingIndicator
import me.padi.qqlite.revived.compose.screens.home.HomeUiController
import me.padi.qqlite.revived.shared.model.home.AvatarSpec
import me.padi.qqlite.revived.shared.model.home.normalizedImageValue
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

@Composable
internal fun HostAvatar(
    controller: HomeUiController,
    spec: AvatarSpec?,
    fallback: String,
    sizeDp: Int = 44
) {
    val request = rememberImageRequest(spec?.imageUrl, "avatar")
    var imageFailed by remember(request) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(MiuixTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        if (request != null && !imageFailed) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onError = { imageFailed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else if (spec != null && (spec.uid.isNotBlank() || spec.uin > 0L)) {
            AndroidView(
                factory = { controller.createAvatarView(it, spec) },
                update = { controller.reloadAvatar(it, spec) },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = fallback.trim().ifEmpty { "Q" }.take(1),
                fontSize = (sizeDp * 0.46f).sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
internal fun rememberImageRequest(
    value: String?,
    cacheKeyPrefix: String,
    requestVersion: Int = 0
): ImageRequest? {
    val context = LocalContext.current
    return remember(context, value, cacheKeyPrefix, requestVersion) {
        val normalized = value?.normalizedImageValue() ?: return@remember null
        val model = if (normalized.startsWith("/")) File(normalized) else normalized
        val cacheKey = "$cacheKeyPrefix:$normalized"
        ImageRequest.Builder(context)
            .data(model)
            .memoryCacheKey("$cacheKey:$requestVersion")
            .diskCacheKey(cacheKey)
            .build()
    }
}

@Composable
internal fun ImageLoadingIndicator() {
    AppLoadingIndicator(modifier = Modifier.size(36.dp))
}
