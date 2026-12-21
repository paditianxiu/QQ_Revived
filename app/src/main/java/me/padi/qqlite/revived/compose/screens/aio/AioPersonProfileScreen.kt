package me.padi.qqlite.revived.compose.screens.aio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import me.padi.qqlite.revived.compose.component.state.AppLoadingIndicator
import me.padi.qqlite.revived.compose.theme.ApplyTransparentSystemBars
import me.padi.qqlite.revived.shared.model.aio.AioProfileTarget
import me.padi.qqlite.revived.shared.viewmodel.aio.AioPersonProfileViewModel
import me.padi.qqlite.revived.shared.viewmodel.aio.FriendApplication
import me.padi.qqlite.revived.shared.viewmodel.aio.LoadState
import me.padi.qqlite.revived.utils.hostNavigationBarsPadding
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
internal fun AioPersonProfileScreen(target: AioProfileTarget, controller: AioUiController) {
    val model = remember(target) { AioPersonProfileViewModel() }
    val state by model.state.collectAsState()
    val application by model.application.collectAsState()
    val scope = rememberCoroutineScope()
    var attempt by remember(model) { mutableIntStateOf(0) }
    var showApplication by remember(model) { mutableStateOf(false) }
    var verification by remember(model) { mutableStateOf("") }
    LaunchedEffect(model, attempt) { model.load { controller.loadAvatarProfile(target) } }

    val profile = (state as? LoadState.Ready)?.value
    val name = profile?.nickname ?: target.displayName
    val number = profile?.number ?: target.avatar.uin.takeIf { it > 0L }
    val colors = MiuixTheme.colorScheme
    if (showApplication && profile != null) {
        FriendApplicationDialog(
            verification = verification,
            onVerificationChanged = { verification = it },
            application = application,
            onDismiss = { showApplication = false },
            onApply = {
                scope.launch {
                    model.apply { controller.requestAvatarFriend(profile, verification.trim()) }
                    if (model.application.value in listOf(FriendApplication.Idle, FriendApplication.Sent)) {
                        showApplication = false
                    }
                }
            }
        )
    }
    ApplyTransparentSystemBars(colors.secondaryVariant)
    Scaffold(
        containerColor = colors.secondaryVariant,
        topBar = {
            SmallTopAppBar(
                title = "个人资料",
                color = colors.secondaryVariant,
                navigationIcon = {
                    IconButton(onClick = controller::navigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).hostNavigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    ProfileCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            AioAvatar(controller, spec = target.avatar, fallback = name, size = 64)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(name, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                                number?.let { Text("QQ号：$it", color = colors.onSurfaceVariantSummary) }
                            }
                        }
                    }
                }
                when (val current = state) {
                    LoadState.Loading -> item { ProfileCard { AppLoadingIndicator() } }
                    LoadState.Failed -> item {
                        ProfileCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("个人资料加载失败", Modifier.weight(1f))
                                TextButton(text = "重试", onClick = { attempt++ })
                            }
                        }
                    }
                    is LoadState.Ready -> {
                        val person = current.value
                        item {
                            ProfileCard {
                                ProfileField("个性签名", person.signature ?: "暂无签名")
                                ProfileField("QID", person.qid)
                                ProfileField("生日", person.birthday)
                                ProfileField("所在地", person.location)
                            }
                        }
                        if (target.groupCode != null) item {
                            ProfileCard {
                                Text("群内资料", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                ProfileField("群聊", target.groupName ?: target.groupCode.toString())
                                ProfileField("群名片", person.groupCard)
                                ProfileField("身份", when (person.groupRole) {
                                    "OWNER" -> "群主"
                                    "ADMIN" -> "管理员"
                                    "MEMBER" -> "成员"
                                    else -> null
                                })
                                ProfileField("专属头衔", person.groupTitle)
                            }
                        }
                        if (!target.isSelf && target.groupCode != null && person.isFriend != null) item {
                            val sent = application == FriendApplication.Sent
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                enabled = person.isFriend || (!sent && person.number != null),
                                colors = ButtonDefaults.buttonColorsPrimary(),
                                onClick = {
                                    if (person.isFriend) controller.openAvatarChat(person)
                                    else showApplication = true
                                }
                            ) {
                                Text(when {
                                    person.isFriend -> "去聊天"
                                    sent -> "申请已发送"
                                    else -> "加好友"
                                })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendApplicationDialog(
    verification: String,
    onVerificationChanged: (String) -> Unit,
    application: FriendApplication,
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    val sending = application == FriendApplication.Sending
    WindowDialog(
        title = "加好友",
        show = true,
        onDismissRequest = { if (!sending) onDismiss() }
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TextField(
                value = verification,
                onValueChange = onVerificationChanged,
                label = "验证消息（可选）",
                enabled = !sending,
                modifier = Modifier.fillMaxWidth()
            )
            if (application is FriendApplication.Failed) {
                Text(application.reason, color = MiuixTheme.colorScheme.error)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(text = "取消", enabled = !sending, onClick = onDismiss, modifier = Modifier.weight(1f))
                Button(
                    onClick = onApply,
                    enabled = !sending,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary()
                ) {
                    if (sending) AppLoadingIndicator() else Text("发送申请")
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

@Composable
private fun ProfileField(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, fontSize = 12.sp, color = MiuixTheme.colorScheme.primary)
        Text(value)
    }
}
