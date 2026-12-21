package me.padi.qqlite.revived.compose.screens.aio

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

@Composable
internal fun <Page> AioPageTransition(
    page: Page,
    pageDepth: (Page) -> Int,
    contentKey: (Page) -> Any? = { it },
    content: @Composable (Page) -> Unit
) {
    val startToEnd = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    AnimatedContent(
        targetState = page,
        modifier = Modifier.fillMaxSize().clipToBounds(),
        contentKey = contentKey,
        transitionSpec = {
            val forward = pageDepth(targetState) >= pageDepth(initialState)
            val direction = if (forward) startToEnd else -startToEnd
            val enter = slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { direction * it / 6 } +
                fadeIn(tween(190))
            val exit = slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -direction * it / 12 } +
                fadeOut(tween(180, delayMillis = 60))
            (enter togetherWith exit).apply { targetContentZIndex = if (forward) 1f else -1f }
        },
        label = "AIO page transition"
    ) { destination ->
        content(destination)
    }
}
