package me.padi.qqlite.revived.compose.component.bottombar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon as MaterialIcon
import androidx.compose.material3.NavigationBar as MaterialNavigationBar
import androidx.compose.material3.NavigationBarItem as MaterialNavigationBarItem
import androidx.compose.material3.NavigationRail as MaterialNavigationRail
import androidx.compose.material3.NavigationRailItem as MaterialNavigationRailItem
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.blurEffect
import dev.chrisbanes.haze.hazeEffect
import me.padi.qqlite.revived.compose.theme.RevivedUiMode
import me.padi.qqlite.revived.compose.theme.currentRevivedThemePreference
import me.padi.qqlite.revived.compose.theme.currentUiMode
import me.padi.qqlite.revived.utils.hostNavigationBarsPadding
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem

@Immutable
internal data class BottomBarItemSpec(
    val key: String,
    val label: String,
    val icon: ImageVector
)

@Composable
internal fun BottomBar(
    items: List<BottomBarItemSpec>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState,
    surfaceColor: Color,
    backdrop: Backdrop?
) {
    if (items.isEmpty()) return
    val glassEnabled = currentRevivedThemePreference().enableLiquidGlass
    val shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    val base = Modifier
        .fillMaxWidth()
        .clip(shape)
    val surface = when {
        !glassEnabled -> base.background(surfaceColor)
        backdrop != null -> base.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(18.dp.toPx())
                lens(28.dp.toPx(), 18.dp.toPx())
            },
            onDrawSurface = { drawRect(surfaceColor.copy(alpha = 0.42f)) }
        )
        else -> base.hazeEffect(hazeState) { blurEffect {} }
            .background(surfaceColor.copy(alpha = 0.72f))
    }
    Box(
        modifier = surface
            .hostNavigationBarsPadding()
            .padding(top = 8.dp)
    ) {
        when (currentUiMode()) {
            RevivedUiMode.Miuix -> NavigationBar(
                color = Color.Transparent,
                showDivider = false,
                defaultWindowInsetsPadding = false
            ) {
                items.forEachIndexed { index, item ->
                    key(item.key) {
                        NavigationBarItem(
                            selected = index == selectedIndex,
                            onClick = { onSelect(index) },
                            icon = item.icon,
                            label = item.label
                        )
                    }
                }
            }

            RevivedUiMode.Material -> MaterialNavigationBar(
                containerColor = Color.Transparent,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0)
            ) {
                items.forEachIndexed { index, item ->
                    key(item.key) {
                        MaterialNavigationBarItem(
                            selected = index == selectedIndex,
                            onClick = { onSelect(index) },
                            icon = { MaterialIcon(item.icon, contentDescription = null) },
                            label = { MaterialNavigationLabel(item.label) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SideRail(
    items: List<BottomBarItemSpec>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState,
    surfaceColor: Color,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val glassEnabled = currentRevivedThemePreference().enableLiquidGlass
    val surface = if (glassEnabled) {
        Modifier.hazeEffect(hazeState) { blurEffect {} }
            .background(surfaceColor.copy(alpha = 0.72f))
    } else {
        Modifier.background(surfaceColor)
    }
    Box(modifier = modifier.fillMaxHeight().then(surface).hostNavigationBarsPadding()) {
        when (currentUiMode()) {
            RevivedUiMode.Miuix -> NavigationRail(
                color = Color.Transparent,
                showDivider = false,
                defaultWindowInsetsPadding = false
            ) {
                items.forEachIndexed { index, item ->
                    key(item.key) {
                        NavigationRailItem(
                            selected = index == selectedIndex,
                            onClick = { onSelect(index) },
                            icon = item.icon,
                            label = item.label
                        )
                    }
                }
            }

            RevivedUiMode.Material -> MaterialNavigationRail(
                containerColor = Color.Transparent,
                windowInsets = WindowInsets(0)
            ) {
                items.forEachIndexed { index, item ->
                    key(item.key) {
                        MaterialNavigationRailItem(
                            selected = index == selectedIndex,
                            onClick = { onSelect(index) },
                            icon = { MaterialIcon(item.icon, contentDescription = null) },
                            label = { MaterialNavigationLabel(item.label) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialNavigationLabel(label: String) {
    MaterialText(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
