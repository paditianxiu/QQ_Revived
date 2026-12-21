package me.padi.qqlite.revived.compose.screens.login

import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import me.padi.qqlite.revived.R
import me.padi.qqlite.revived.compose.component.state.AppLoadingIndicator
import me.padi.qqlite.revived.compose.theme.ApplyTransparentSystemBars
import me.padi.qqlite.revived.compose.theme.RevivedTheme
import me.padi.qqlite.revived.shared.viewmodel.login.QrLoginViewModel
import me.padi.qqlite.revived.shared.viewmodel.login.QrLoginViewModel.Status
import me.padi.qqlite.revived.utils.hostNavigationBarsPadding
import me.padi.qqlite.revived.utils.hostStatusBarsPadding
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun QrLoginScreen(
    model: QrLoginViewModel,
    qr: View,
    registrationLabel: String?,
    onRegister: () -> Unit,
    onRefresh: () -> Unit
) {
    val state by model.state.collectAsState()
    RevivedTheme {
        val background = MiuixTheme.colorScheme.secondaryVariant
        ApplyTransparentSystemBars(background)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(background)
                .hostStatusBarsPadding()
                .hostNavigationBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.qq_revived_logo),
                    contentDescription = null,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(18.dp))
                )
                Text(
                    text = "欢迎使用 QQ Revived",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Box(
                    Modifier.widthIn(max = 272.dp).fillMaxWidth().aspectRatio(1f)
                        .clip(RoundedCornerShape(22.dp)).background(Color.White).padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // QQ updates this view in place as it generates and refreshes the code.
                    AndroidView(
                        factory = {
                            (qr.parent as? ViewGroup)?.removeView(qr)
                            qr
                        },
                        modifier = Modifier.fillMaxSize().semantics { contentDescription = "QQ 登录二维码" },
                        update = {
                            it.visibility = if (state.status == Status.Ready) View.VISIBLE else View.INVISIBLE
                        }
                    )
                    when (state.status) {
                        Status.Loading, Status.Scanned, Status.Success -> AppLoadingIndicator()
                        Status.Failed -> Button(onClick = onRefresh) { Text("刷新二维码") }
                        Status.Ready -> Unit
                    }
                }
                Text(
                    text = state.message,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center
                )
                if (!registrationLabel.isNullOrBlank()) {
                    TextButton(text = registrationLabel, onClick = onRegister)
                }
            }
        }
    }
}
