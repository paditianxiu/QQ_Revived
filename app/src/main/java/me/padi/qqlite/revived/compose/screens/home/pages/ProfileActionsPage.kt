package me.padi.qqlite.revived.compose.screens.home.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.padi.qqlite.revived.compose.component.card.MiuixFeatureCard
import me.padi.qqlite.revived.compose.screens.home.HomeProfileAvatar
import me.padi.qqlite.revived.compose.screens.home.HomeUiController
import me.padi.qqlite.revived.compose.screens.settings.ModuleThemeSettingsSheet
import me.padi.qqlite.revived.compose.theme.RevivedThemeState
import me.padi.qqlite.revived.shared.model.home.HomeProfile
import me.padi.qqlite.revived.shared.model.home.HomeProfileDetail
import me.padi.qqlite.revived.shared.model.home.HomeUiState
import me.padi.qqlite.revived.shared.model.home.HomeWindowInfo
import me.padi.qqlite.revived.shared.model.home.SelfActionRow
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
internal fun ProfileActionsPage(
    controller: HomeUiController,
    uiState: HomeUiState,
    windowInfo: HomeWindowInfo,
    barPadding: PaddingValues,
) {
    val context = LocalContext.current
    val actions = uiState.visibleSelfActions
    var showModuleSettings by remember { mutableStateOf(false) }
    var pendingLogout by remember { mutableStateOf<SelfActionRow?>(null) }
    val gridPadding = if (windowInfo.useNavigationRail) 20.dp else 16.dp

    LazyVerticalGrid(
        columns = GridCells.Fixed(windowInfo.profileGridColumns),
        modifier = Modifier
            .fillMaxSize()
            .overScrollVertical(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(
            start = gridPadding,
            top = barPadding.calculateTopPadding() + gridPadding + 16.dp,
            end = gridPadding,
            bottom = barPadding.calculateBottomPadding() + gridPadding
        )
    ) {
        item(key = "profile-details", span = { GridItemSpan(maxLineSpan) }) {
            ProfileDetailsCard(controller, uiState.profile)
        }
        item(key = MODULE_SETTINGS_TITLE) {
            GridItem(
                title = MODULE_SETTINGS_TITLE,
                subtitle = "打开主题与模块配置",
                icon = Icons.Filled.Settings,
                iconColor = MiuixTheme.colorScheme.primary,
                onClick = {
                    showModuleSettings = true
                },
                onLongClick = {
                    showModuleSettings = true
                }
            )
        }

        items(actions, key = { it.title }) { row ->
            val visual = profileActionVisual(row.title)
            val onClick = {
                if (row.title == LOGOUT_TITLE) pendingLogout = row else controller.clickSelfAction(row, null)
            }

            GridItem(
                title = row.title,
                subtitle = visual.subtitle,
                icon = visual.icon,
                iconColor = visual.iconColor,
                onClick = onClick,
                onLongClick = onClick
            )
        }
    }

    ModuleThemeSettingsSheet(
        show = showModuleSettings,
        themePreference = RevivedThemeState.preference,
        onDismissRequest = { showModuleSettings = false },
        onUiModeChange = { uiMode ->
            RevivedThemeState.updateUiMode(context, uiMode)
        },
        onThemeModeChange = { mode ->
            RevivedThemeState.updateMode(context, mode)
        },
        onThemePresetChange = { preset ->
            RevivedThemeState.updatePreset(context, preset)
        },
        onLiquidGlassChange = { enabled ->
            RevivedThemeState.updateLiquidGlassEnabled(context, enabled)
        }
    )

    WindowDialog(
        title = "退出登录？",
        summary = "退出当前账号后，将进入扫码登录页面。",
        show = pendingLogout != null,
        onDismissRequest = { pendingLogout = null }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TextButton(text = "取消", onClick = { pendingLogout = null }, modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    val row = pendingLogout ?: return@Button
                    pendingLogout = null
                    controller.confirmLogout(row)
                },
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.weight(1f)
            ) {
                Text("确认退出", color = MiuixTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
private fun ProfileDetailsCard(controller: HomeUiController, profile: HomeProfile) {
    val colors = MiuixTheme.colorScheme
    val details = profile.basicDetails + profile.extendedDetails +
        listOfNotNull(profile.uid?.takeIf { it != profile.qqNumber }?.let { HomeProfileDetail("UID", it) })
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(color = colors.surfaceVariant, contentColor = colors.onSurface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HomeProfileAvatar(controller = controller, profile = profile, sizeDp = 56)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(profile.nickName ?: "个人资料", fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
                    profile.qqNumber?.let {
                        Text("QQ 号 $it", color = colors.onSurfaceVariantSummary, fontSize = 13.sp)
                    }
                }
            }
            profile.signature?.let { Text(it, color = colors.onSurfaceVariantActions, fontSize = 14.sp) }
            if (details.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    details.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEach { detail ->
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(detail.label, color = colors.onSurfaceVariantSummary, fontSize = 12.sp)
                                    Text(detail.value, color = colors.onSurface, fontSize = 14.sp)
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GridItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    MiuixFeatureCard(
        title = title,
        subtitle = subtitle,
        icon = icon,
        iconColor = iconColor,
        modifier = Modifier.fillMaxWidth(),
        minHeight = 150,
        onClick = onClick,
        onLongClick = onLongClick
    )
}

private data class ProfileActionVisual(
    val icon: ImageVector,
    val iconColor: Color,
    val subtitle: String
)

@Composable
private fun profileActionVisual(title: String): ProfileActionVisual {
    val colors = MiuixTheme.colorScheme
    return when (title) {
        "我" -> ProfileActionVisual(Icons.Filled.AccountCircle, colors.primary, "查看个人信息")
        "修改资料" -> ProfileActionVisual(Icons.Filled.Edit, colors.error, "修改账号资料")
        LOGOUT_TITLE -> ProfileActionVisual(
            Icons.AutoMirrored.Filled.Logout,
            colors.onSurfaceVariantSummary,
            "退出当前登录"
        )

        else -> ProfileActionVisual(Icons.Filled.Settings, colors.outline, "")
    }
}

private const val MODULE_SETTINGS_TITLE = "模块设置"
private const val LOGOUT_TITLE = "退出账号"


