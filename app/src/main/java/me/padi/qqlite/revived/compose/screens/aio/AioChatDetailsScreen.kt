package me.padi.qqlite.revived.compose.screens.aio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import me.padi.qqlite.revived.compose.component.state.AppLoadingIndicator
import me.padi.qqlite.revived.compose.theme.ApplyTransparentSystemBars
import me.padi.qqlite.revived.shared.model.aio.AioChatDetailsPage
import me.padi.qqlite.revived.shared.model.aio.AioChatSetting
import me.padi.qqlite.revived.shared.model.aio.AioGroupAnnouncement
import me.padi.qqlite.revived.shared.model.aio.AioGroupMember
import me.padi.qqlite.revived.shared.model.aio.AioPeer
import me.padi.qqlite.revived.shared.model.aio.withGroupNotice
import me.padi.qqlite.revived.shared.model.home.AvatarSpec
import me.padi.qqlite.revived.shared.viewmodel.aio.AioChatDetailsViewModel
import me.padi.qqlite.revived.shared.viewmodel.aio.LoadState
import me.padi.qqlite.revived.utils.hostNavigationBarsPadding
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun AioChatDetailsScreen(
    page: AioChatDetailsPage,
    peer: AioPeer,
    resolvedNumber: Long?,
    avatar: AvatarSpec?,
    controller: AioUiController
) {
    val model = remember(peer.stableKey()) { AioChatDetailsViewModel() }
    val info by model.info.collectAsState()
    val members by model.members.collectAsState()
    val announcements by model.announcements.collectAsState()
    val settingBusy by model.settingBusy.collectAsState()
    val settingError by model.settingError.collectAsState()
    val scope = rememberCoroutineScope()
    var infoAttempt by remember { mutableIntStateOf(0) }
    var membersAttempt by remember { mutableIntStateOf(0) }
    var noticesAttempt by remember { mutableIntStateOf(0) }
    val group = peer.chatType == 2
    val data = (info as? LoadState.Ready)?.value
    val announcementRows = remember(announcements, data?.groupNotice) {
        (announcements as? LoadState.Ready)?.value.orEmpty().withGroupNotice(data?.groupNotice)
    }

    LaunchedEffect(model, infoAttempt) { model.loadInfo(controller::loadChatInfo) }
    LaunchedEffect(model, membersAttempt) { if (group) model.loadMembers(controller::loadGroupMembers) }
    LaunchedEffect(model, noticesAttempt) { if (group) model.loadAnnouncements(controller::loadGroupAnnouncements) }

    val title = when (page) {
        AioChatDetailsPage.Info -> "聊天信息"
        AioChatDetailsPage.Members -> "群成员"
        AioChatDetailsPage.Announcements -> "群公告"
    }
    val colors = MiuixTheme.colorScheme
    val savedPages = rememberSaveableStateHolder()
    ApplyTransparentSystemBars(colors.secondaryVariant)
    Scaffold(
        containerColor = colors.secondaryVariant,
        topBar = {
            SmallTopAppBar(title = title, color = colors.secondaryVariant, navigationIcon = {
                IconButton(onClick = controller::navigateBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
            })
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).hostNavigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
            AioPageTransition(page = page, pageDepth = { it.ordinal }) { destination ->
                savedPages.SaveableStateProvider(destination.name) {
                    LazyColumn(
                        modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (destination) {
                            AioChatDetailsPage.Info -> {
                                val people = (members as? LoadState.Ready)?.value
                                val name = if (!group && !peer.chatNick.isNullOrBlank()) peer.displayName else data?.name ?: peer.displayName
                                val number = data?.number ?: peer.chatUin.takeIf { it > 0L } ?: resolvedNumber
                                val numberLabel = if (group) "群号" else "QQ号"
                                val count = data?.memberCount ?: people?.size
                                item {
                                    DetailsCard {
                                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            AioAvatar(controller, spec = avatar, fallback = name, size = 56)
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(name, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                                                val subtitle = if (group) count?.let { "$it 位成员" } else number?.let { "QQ号：$it" }
                                                subtitle?.let { SecondaryText(it) }
                                            }
                                        }
                                    }
                                }
                                item {
                                    DetailsCard {
                                        Text("$numberLabel：${number ?: "暂未获取"}")
                                        SectionLabel(if (group) "群简介" else "个性签名")
                                        when (info) {
                                            LoadState.Loading -> AppLoadingIndicator()
                                            LoadState.Failed -> Retry("资料加载失败") { infoAttempt++ }
                                            is LoadState.Ready -> SecondaryText(data?.description ?: if (group) "暂无简介" else "暂无签名")
                                        }
                                    }
                                }
                                if (group) {
                                    item {
                                        Card(Modifier.fillMaxWidth()) {
                                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                SectionLabel(count?.let { "群成员（$it）" } ?: "群成员")
                                                when (members) {
                                                    LoadState.Loading -> AppLoadingIndicator()
                                                    LoadState.Failed -> Retry("群成员加载失败") { membersAttempt++ }
                                                    is LoadState.Ready -> MemberPreview(people.orEmpty(), controller)
                                                }
                                            }
                                            DetailLink(count?.let { "查看全部 $it 位成员" } ?: "查看全部成员") {
                                                controller.showChatDetailsPage(AioChatDetailsPage.Members)
                                            }
                                        }
                                    }
                                    item {
                                        Card(Modifier.fillMaxWidth()) {
                                            val latest = announcementRows.firstOrNull()
                                            val summary = latest?.let { notice ->
                                                notice.title.ifBlank {
                                                    notice.text.lineSequence().firstOrNull(String::isNotBlank) ?: "图片公告"
                                                }
                                            } ?: when (announcements) {
                                                LoadState.Loading -> "正在加载"
                                                LoadState.Failed -> "加载失败，点击查看并重试"
                                                is LoadState.Ready -> if (info == LoadState.Loading) "正在加载" else "暂无群公告"
                                            }
                                            DetailLink("群公告", summary) {
                                                controller.showChatDetailsPage(AioChatDetailsPage.Announcements)
                                            }
                                        }
                                    }
                                }
                                if (data?.pinned != null || data?.muted != null) item {
                                    Card(Modifier.fillMaxWidth()) {
                                        data.pinned?.let { pinned ->
                                            SettingRow("置顶聊天", Icons.Filled.PushPin, pinned, !settingBusy) {
                                                scope.launch { model.updateSetting(AioChatSetting.Pinned, it) { controller.updateChatSetting(AioChatSetting.Pinned, it) } }
                                            }
                                        }
                                        data.muted?.let { muted ->
                                            SettingRow("消息免打扰", Icons.Filled.NotificationsOff, muted, !settingBusy) {
                                                scope.launch { model.updateSetting(AioChatSetting.Muted, it) { controller.updateChatSetting(AioChatSetting.Muted, it) } }
                                            }
                                        }
                                        if (settingError) Text("设置失败，请重试", Modifier.padding(14.dp), color = colors.error)
                                    }
                                }
                            }
                            AioChatDetailsPage.Members -> memberItems(members, controller) { membersAttempt++ }
                            AioChatDetailsPage.Announcements -> announcementItems(
                                announcements, announcementRows, info == LoadState.Loading
                            ) { noticesAttempt++ }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberPreview(people: List<AioGroupMember>, controller: AioUiController) {
    if (people.isEmpty()) SecondaryText("暂无群成员")
    people.take(12).chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEach { member ->
                Column(
                    Modifier.weight(1f).padding(horizontal = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    AioAvatar(controller, spec = member.avatar, fallback = member.name, size = 40)
                    Text(member.name, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    member.roleLabel()?.let { Text(it, color = MiuixTheme.colorScheme.primary, fontSize = 11.sp) }
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private fun LazyListScope.memberItems(state: LoadState<List<AioGroupMember>>, controller: AioUiController, retry: () -> Unit) {
    when (state) {
        LoadState.Loading -> item { DetailsCard { AppLoadingIndicator() } }
        LoadState.Failed -> item { DetailsCard { Retry("群成员加载失败", retry) } }
        is LoadState.Ready -> {
            if (state.value.isEmpty()) item { DetailsCard { SecondaryText("暂无群成员") } }
            items(state.value, key = { it.avatar.uid }) { member ->
                DetailsCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        AioAvatar(controller, spec = member.avatar, fallback = member.name, size = 42)
                        Column(Modifier.weight(1f)) {
                            Text(member.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            member.avatar.uin.takeIf { it > 0 }?.let { SecondaryText("QQ号：$it") }
                        }
                        member.roleLabel()?.let { SectionLabel(it) }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.announcementItems(
    state: LoadState<List<AioGroupAnnouncement>>,
    rows: List<AioGroupAnnouncement>,
    infoLoading: Boolean,
    retry: () -> Unit
) {
    items(rows) { notice ->
        DetailsCard {
            if (notice.pinned) SectionLabel("置顶")
            if (notice.title.isNotBlank()) Text(notice.title, fontWeight = FontWeight.SemiBold)
            if (notice.text.isNotBlank()) Text(notice.text)
            if (notice.imageCount > 0) SecondaryText("含图片（${notice.imageCount} 张）")
            if (notice.publishedAtSeconds > 0) {
                val date = Instant.ofEpochSecond(notice.publishedAtSeconds).atZone(ZoneId.systemDefault())
                SecondaryText(announcementTimeFormat.format(date))
            }
        }
    }
    when {
        state == LoadState.Failed -> item { DetailsCard { Retry("群公告加载失败", retry) } }
        state == LoadState.Loading || (rows.isEmpty() && infoLoading) ->
            item { DetailsCard { AppLoadingIndicator() } }
        rows.isEmpty() -> item { DetailsCard { SecondaryText("暂无群公告") } }
    }
}

@Composable
private fun DetailsCard(content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { content() }
    }
}

@Composable
private fun DetailLink(title: String, summary: String? = null, onClick: () -> Unit) {
    BasicComponent(
        title = title,
        summary = summary,
        role = Role.Button,
        endActions = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        onClick = onClick
    )
}

@Composable
private fun SettingRow(title: String, icon: ImageVector, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null)
        Text(title, Modifier.weight(1f))
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = MiuixTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
}

@Composable
private fun SecondaryText(text: String) {
    Text(text, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, fontSize = 13.sp)
}

@Composable
private fun Retry(text: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        SecondaryText(text)
        TextButton(text = "重试", onClick = onClick)
    }
}

private fun AioGroupMember.roleLabel(): String? = when (role) {
    "OWNER" -> "群主"
    "ADMIN" -> "管理员"
    else -> null
}

private val announcementTimeFormat = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")
