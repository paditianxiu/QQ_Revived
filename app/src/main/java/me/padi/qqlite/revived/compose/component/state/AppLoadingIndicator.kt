package me.padi.qqlite.revived.compose.component.state

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import me.padi.qqlite.revived.compose.theme.RevivedUiMode
import me.padi.qqlite.revived.compose.theme.currentUiMode
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AppLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = when (currentUiMode()) {
        RevivedUiMode.Miuix -> MiuixTheme.colorScheme.primary
        RevivedUiMode.Material -> MaterialTheme.colorScheme.primary
    }
) {
    LoadingIndicator(modifier = modifier, color = color)
}
