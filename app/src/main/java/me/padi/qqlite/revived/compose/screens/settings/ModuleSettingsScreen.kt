package me.padi.qqlite.revived.compose.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import me.padi.qqlite.revived.compose.theme.RevivedThemeMode
import me.padi.qqlite.revived.compose.theme.RevivedThemePreference
import me.padi.qqlite.revived.compose.theme.RevivedThemePreset
import me.padi.qqlite.revived.compose.theme.RevivedUiMode
import me.padi.qqlite.revived.shared.model.module.MainUiState
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.window.WindowBottomSheet

@Composable
internal fun ModuleSettingsScreen(
    uiState: MainUiState,
    themePreference: RevivedThemePreference,
    onRequestScopeClick: () -> Unit,
    onReloadClick: () -> Unit,
    onUiModeChange: (RevivedUiMode) -> Unit,
    onThemeModeChange: (RevivedThemeMode) -> Unit,
    onThemePresetChange: (RevivedThemePreset) -> Unit,
    onLiquidGlassChange: (Boolean) -> Unit,
) {
    Scaffold(topBar = { SmallTopAppBar(title = "模块设置") }) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            SmallTitle(text = "外观")
            ThemePreferences(
                preference = themePreference,
                onUiModeChange = onUiModeChange,
                onThemeModeChange = onThemeModeChange,
                onThemePresetChange = onThemePresetChange,
                onLiquidGlassChange = onLiquidGlassChange,
            )
            SmallTitle(text = "框架状态")
            FrameworkStatus(
                uiState = uiState,
                onRequestScopeClick = onRequestScopeClick,
                onReloadClick = onReloadClick,
            )
        }
    }
}

@Composable
internal fun ModuleThemeSettingsSheet(
    show: Boolean,
    themePreference: RevivedThemePreference,
    onDismissRequest: () -> Unit,
    onUiModeChange: (RevivedUiMode) -> Unit,
    onThemeModeChange: (RevivedThemeMode) -> Unit,
    onThemePresetChange: (RevivedThemePreset) -> Unit,
    onLiquidGlassChange: (Boolean) -> Unit,
) {
    WindowBottomSheet(
        show = show,
        title = "外观设置",
        onDismissRequest = onDismissRequest,
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            ThemePreferences(
                preference = themePreference,
                onUiModeChange = onUiModeChange,
                onThemeModeChange = onThemeModeChange,
                onThemePresetChange = onThemePresetChange,
                onLiquidGlassChange = onLiquidGlassChange,
            )
        }
    }
}

@Composable
private fun ThemePreferences(
    preference: RevivedThemePreference,
    onUiModeChange: (RevivedUiMode) -> Unit,
    onThemeModeChange: (RevivedThemeMode) -> Unit,
    onThemePresetChange: (RevivedThemePreset) -> Unit,
    onLiquidGlassChange: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(vertical = 4.dp),
    ) {
        WindowDropdownPreference(
            title = "界面风格",
            items = RevivedUiMode.entries.map { it.label },
            selectedIndex = preference.uiMode.ordinal,
            onSelectedIndexChange = { onUiModeChange(RevivedUiMode.entries[it]) },
        )
        WindowDropdownPreference(
            title = "深色模式",
            items = RevivedThemeMode.entries.map { it.label },
            selectedIndex = preference.mode.ordinal,
            onSelectedIndexChange = { onThemeModeChange(RevivedThemeMode.entries[it]) },
        )
        WindowDropdownPreference(
            title = "主题配色",
            items = RevivedThemePreset.entries.map { it.label },
            selectedIndex = preference.preset.ordinal,
            onSelectedIndexChange = { onThemePresetChange(RevivedThemePreset.entries[it]) },
        )
        SwitchPreference(
            title = "液态玻璃效果",
            checked = preference.enableLiquidGlass,
            onCheckedChange = onLiquidGlassChange,
        )
    }
}

@Composable
private fun FrameworkStatus(
    uiState: MainUiState,
    onRequestScopeClick: () -> Unit,
    onReloadClick: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val statusLines = listOf(
                uiState.binderText,
                uiState.apiText,
                uiState.frameworkText,
                uiState.frameworkVersionText,
                uiState.frameworkVersionCodeText,
                uiState.frameworkPropertiesText,
                uiState.scopeText,
                uiState.processText,
            )
            for (line in statusLines) {
                if (line.isNotBlank()) {
                    Text(text = line)
                }
            }
            TextButton(
                text = "申请作用域",
                onClick = onRequestScopeClick,
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                text = "热重载模块",
                onClick = onReloadClick,
                modifier = Modifier.fillMaxWidth(),
                enabled = uiState.reloadEnabled,
            )
        }
    }
}
