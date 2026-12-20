package me.padi.qqlite.revived.compose.theme

import android.os.Build
import android.view.View
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import me.padi.qqlite.revived.utils.findActivityWindow
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

@Composable
internal fun RevivedTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    DisposableEffect(context) {
        RevivedThemeState.load(context)
        onDispose {}
    }

    val preference = currentRevivedThemePreference()
    val dark = when (preference.mode) {
        RevivedThemeMode.System -> isSystemInDarkTheme()
        RevivedThemeMode.Light -> false
        RevivedThemeMode.Dark -> true
    }
    val preset = preference.preset
    val dynamic = preset == RevivedThemePreset.Dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val miuixMode = if (dynamic || preset.seed != null) {
        if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight
    } else {
        if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light
    }
    val controller = remember(miuixMode, preset) {
        ThemeController(colorSchemeMode = miuixMode, keyColor = preset.seed)
    }
    val materialColors = remember(dark) { if (dark) darkColorScheme() else lightColorScheme() }
    val colorScheme = when {
        preset == RevivedThemePreset.Dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        preset.seed != null -> {
            val palette = controller.currentColors()
            remember(materialColors, palette) {
                materialColors.copy(
                    primary = palette.primary,
                    onPrimary = palette.onPrimary,
                    primaryContainer = palette.primaryContainer,
                    onPrimaryContainer = palette.onPrimaryContainer,
                    secondaryContainer = palette.secondaryContainer,
                    onSecondaryContainer = palette.onSecondaryContainer,
                    tertiaryContainer = palette.tertiaryContainer,
                    onTertiaryContainer = palette.onTertiaryContainer,
                    inversePrimary = palette.primaryVariant,
                    surfaceTint = palette.primary
                )
            }
        }

        else -> materialColors
    }

    MaterialTheme(colorScheme = colorScheme) {
        val materialIndication = LocalIndication.current
        val materialOverscrollFactory = LocalOverscrollFactory.current
        MiuixTheme(controller = controller) {
            val useMaterial = preference.uiMode == RevivedUiMode.Material
            CompositionLocalProvider(
                LocalIndication provides
                    (if (useMaterial) materialIndication else LocalIndication.current),
                LocalOverscrollFactory provides
                    (if (useMaterial) materialOverscrollFactory else LocalOverscrollFactory.current),
                content = content
            )
        }
    }
}

@Composable
@ReadOnlyComposable
internal fun currentRevivedThemePreference(): RevivedThemePreference = RevivedThemeState.preference

@Composable
@ReadOnlyComposable
internal fun currentUiMode(): RevivedUiMode = currentRevivedThemePreference().uiMode

@Composable
@Suppress("DEPRECATION")
internal fun ApplyTransparentSystemBars(background: Color) {
    val view = LocalView.current
    if (view.isInEditMode) return

    val window = (view.parent as? DialogWindowProvider)?.window
        ?: view.context.findActivityWindow()?.takeIf { it.decorView === view.rootView }
    val darkIcons = background.luminance() > 0.179f
    SideEffect {
        window?.let {
            WindowCompat.setDecorFitsSystemWindows(it, false)
            it.statusBarColor = android.graphics.Color.TRANSPARENT
            it.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                it.isStatusBarContrastEnforced = false
                it.isNavigationBarContrastEnforced = false
            }
        }
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            ?: ViewCompat.getWindowInsetsController(view)
        if (controller != null) {
            controller.isAppearanceLightStatusBars = darkIcons
            controller.isAppearanceLightNavigationBars = darkIcons
        } else {
            val decor = view.rootView
            val lightBarFlags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
                View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            decor.systemUiVisibility = if (darkIcons) {
                decor.systemUiVisibility or lightBarFlags
            } else {
                decor.systemUiVisibility and lightBarFlags.inv()
            }
        }
    }
}
