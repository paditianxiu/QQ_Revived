package me.padi.qqlite.revived.utils

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.ViewTreeObserver
import android.view.Window
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

internal data class HostWindowMetrics(
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val statusBarInsets: Insets? = null,
    val navigationBarInsets: Insets? = null
)

internal val LocalHostWindowMetrics = compositionLocalOf { HostWindowMetrics() }

@Composable
internal fun ProvideHostWindowMetrics(sourceView: View, content: @Composable () -> Unit) {
    val windowRoot = sourceView.rootView
    var metrics by remember(windowRoot) { mutableStateOf(windowRoot.readHostWindowMetrics()) }

    DisposableEffect(windowRoot) {
        val observer = windowRoot.viewTreeObserver
        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            metrics = windowRoot.readHostWindowMetrics()
        }
        observer.addOnGlobalLayoutListener(listener)
        listener.onGlobalLayout()
        onDispose {
            if (observer.isAlive) {
                observer.removeOnGlobalLayoutListener(listener)
            } else {
                windowRoot.viewTreeObserver.removeOnGlobalLayoutListener(listener)
            }
        }
    }

    CompositionLocalProvider(LocalHostWindowMetrics provides metrics, content = content)
}

@Composable
internal fun Modifier.hostStatusBarsPadding(): Modifier {
    val insets = LocalHostWindowMetrics.current.statusBarInsets ?: return statusBarsPadding()
    return windowInsetsPadding(insets.asWindowInsets())
}

@Composable
internal fun Modifier.hostNavigationBarsPadding(): Modifier {
    val insets = LocalHostWindowMetrics.current.navigationBarInsets ?: return navigationBarsPadding()
    return windowInsetsPadding(insets.asWindowInsets())
}

private fun View.readHostWindowMetrics(): HostWindowMetrics {
    val insets = ViewCompat.getRootWindowInsets(this)
    return HostWindowMetrics(
        widthPx = width,
        heightPx = height,
        statusBarInsets = insets?.getInsets(WindowInsetsCompat.Type.statusBars()),
        navigationBarInsets = insets?.getInsets(WindowInsetsCompat.Type.navigationBars())
    )
}

private fun Insets.asWindowInsets() = WindowInsets(left, top, right, bottom)

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext?.takeUnless { it === this }?.findActivity()
    else -> null
}

internal fun Context.findActivityWindow(): Window? = findActivity()?.window
