package me.padi.qqlite.revived.compose.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

internal enum class RevivedUiMode(val label: String) {
    Miuix("Miuix"),
    Material("Material 3")
}

internal enum class RevivedThemeMode(val label: String) {
    System("跟随系统"),
    Light("浅色"),
    Dark("深色")
}

internal enum class RevivedThemePreset(val label: String, val seed: Color? = null) {
    Default("默认"),
    Dynamic("系统动态配色"),
    Blue("蓝色", Color(0xFF2979D6)),
    Green("绿色", Color(0xFF41805C)),
    Purple("紫色", Color(0xFF7652AF)),
    Pink("粉色", Color(0xFFAD4772)),
    Orange("橙色", Color(0xFFB75C24))
}

internal data class RevivedThemePreference(
    val uiMode: RevivedUiMode = RevivedUiMode.Miuix,
    val mode: RevivedThemeMode = RevivedThemeMode.System,
    val preset: RevivedThemePreset = RevivedThemePreset.Default,
    val enableLiquidGlass: Boolean = true
)

internal object RevivedThemeState {
    private const val FILE_NAME = "qq_revived_theme"
    private const val UI_MODE = "ui_mode"
    private const val THEME_MODE = "theme_mode"
    private const val THEME_PRESET = "theme_preset"
    private const val LIQUID_GLASS = "liquid_glass"

    private var storage: SharedPreferences? = null
    var preference by mutableStateOf(RevivedThemePreference())
        private set

    @Synchronized
    fun load(context: Context) {
        val preferences = (context.applicationContext ?: context)
            .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        if (storage === preferences) return

        val values = preferences.all
        val defaults = RevivedThemePreference()
        preference = RevivedThemePreference(
            uiMode = RevivedUiMode.entries.firstOrNull { it.name == values[UI_MODE] }
                ?: defaults.uiMode,
            mode = RevivedThemeMode.entries.firstOrNull { it.name == values[THEME_MODE] }
                ?: defaults.mode,
            preset = RevivedThemePreset.entries.firstOrNull { it.name == values[THEME_PRESET] }
                ?: defaults.preset,
            enableLiquidGlass = values[LIQUID_GLASS] as? Boolean ?: defaults.enableLiquidGlass
        )
        storage = preferences
    }

    fun updateUiMode(context: Context, uiMode: RevivedUiMode) =
        update(context) { it.copy(uiMode = uiMode) }

    fun updateMode(context: Context, mode: RevivedThemeMode) =
        update(context) { it.copy(mode = mode) }

    fun updatePreset(context: Context, preset: RevivedThemePreset) =
        update(context) { it.copy(preset = preset) }

    fun updateLiquidGlassEnabled(context: Context, enabled: Boolean) =
        update(context) { it.copy(enableLiquidGlass = enabled) }

    @Synchronized
    private fun update(
        context: Context,
        transform: (RevivedThemePreference) -> RevivedThemePreference
    ) {
        load(context)
        val next = transform(preference)
        if (next == preference) return

        checkNotNull(storage).edit()
            .putString(UI_MODE, next.uiMode.name)
            .putString(THEME_MODE, next.mode.name)
            .putString(THEME_PRESET, next.preset.name)
            .putBoolean(LIQUID_GLASS, next.enableLiquidGlass)
            .apply()
        preference = next
    }
}
