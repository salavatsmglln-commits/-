package ru.promtechsnab.pts.ui

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteOrder
import kotlin.math.abs
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Pause
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import ru.promtechsnab.pts.data.ChatReaction
import ru.promtechsnab.pts.data.chatScopeKey
import ru.promtechsnab.pts.data.chatDisplayState
import ru.promtechsnab.pts.data.toggleChatReaction
import ru.promtechsnab.pts.data.setChatMessagePinned
import ru.promtechsnab.pts.data.pinnedChats
import ru.promtechsnab.pts.data.toggleChatPin
import androidx.compose.foundation.text.BasicTextField
import java.time.LocalDateTime
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import ru.promtechsnab.pts.data.ChatGroup
import ru.promtechsnab.pts.data.ChatMessage
import ru.promtechsnab.pts.data.ChatPeer
import ru.promtechsnab.pts.data.User
import ru.promtechsnab.pts.data.addFavorites
import ru.promtechsnab.pts.data.chatExcerpt
import ru.promtechsnab.pts.data.chatFileKind
import ru.promtechsnab.pts.data.chatMedia
import ru.promtechsnab.pts.data.chatMessages
import ru.promtechsnab.pts.data.chatPeers
import ru.promtechsnab.pts.data.chatUnread
import ru.promtechsnab.pts.data.canDeleteChatMessagePublic
import ru.promtechsnab.pts.data.clearChat
import ru.promtechsnab.pts.data.createGroup
import ru.promtechsnab.pts.data.deleteDm
import ru.promtechsnab.pts.data.deleteFavorites
import ru.promtechsnab.pts.data.deleteMessages
import ru.promtechsnab.pts.data.editGroup
import ru.promtechsnab.pts.data.favorites
import ru.promtechsnab.pts.data.generalLastMessage
import ru.promtechsnab.pts.data.groupAction
import ru.promtechsnab.pts.data.groupDetails
import ru.promtechsnab.pts.data.groupSummaries
import ru.promtechsnab.pts.data.isChatMuted
import ru.promtechsnab.pts.data.searchMessages
import ru.promtechsnab.pts.data.sendMessage
import ru.promtechsnab.pts.data.setChatMuted
import ru.promtechsnab.pts.data.toggleFavorite
import ru.promtechsnab.pts.util.FilesUtil
import ru.promtechsnab.pts.util.Fmt
import ru.promtechsnab.pts.vm.AppVm
import java.io.File
import java.util.UUID

/** Навигация мессенджера. */
sealed class ChatNav {
    data object List : ChatNav()
    data class Conv(val peerId: Long = 0, val groupId: Long = 0) : ChatNav()
    data object Favorites : ChatNav()
    data object Search : ChatNav()
    data class GroupInfo(val gid: Long) : ChatNav()
    data object NewGroup : ChatNav()
    data object NewChat : ChatNav()
}

@Composable
fun ChatRoot(vm: AppVm) {
    val user = vm.user ?: return
    var nav by remember { mutableStateOf<ChatNav>(ChatNav.List) }
    LaunchedEffect(Unit) {
        if (chatTargetPeer > 0) {
            nav = ChatNav.Conv(peerId = chatTargetPeer)
            chatTargetPeer = 0
        }
    }
    // Периодическое обновление (chat_poll_seconds) — локальная БД.
    var tick by remember { mutableLongStateOf(0L) }
    val pollSeconds = rememberLoaded(vm.revision) { vm.repo.settings().chatPollSeconds } ?: 3.0
    LaunchedEffect(pollSeconds) {
        while (true) {
            delay((pollSeconds * 1000).toLong().coerceIn(2000, 30000))
            tick++
        }
    }
    when (val n = nav) {
        is ChatNav.List -> ChatListScreen(vm, tick) { nav = it }
        is ChatNav.Conv -> ConversationScreen(vm, n.peerId, n.groupId, tick, { nav = ChatNav.List }) { nav = it }
        is ChatNav.Favorites -> FavoritesScreen(vm) { nav = ChatNav.List }
        is ChatNav.Search -> ChatSearchScreen(vm, { nav = ChatNav.List }) { nav = it }
        is ChatNav.GroupInfo -> GroupInfoScreen(vm, n.gid) { nav = it }
        is ChatNav.NewGroup -> NewGroupScreen(vm) { nav = it }
        is ChatNav.NewChat -> NewChatScreen(vm) { nav = it }
    }
}

// ---------------- Список чатов ----------------
private data class ChatListItem(val key: String, val title: String, val subtitle: String, val time: String,
    val unread: Int, val muted: Boolean, val peer: ChatPeer? = null, val group: ChatGroup? = null)
private fun chatTimeKey(value: String): LocalDateTime = try {
    LocalDateTime.parse(value, DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
} catch (_: Exception) { try { LocalDateTime.parse(value.replace(' ', 'T')) } catch (_: Exception) { LocalDateTime.MIN } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatListScreen(vm: AppVm, tick: Long, go: (ChatNav) -> Unit) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val unread = rememberLoaded(vm.revision, tick) { vm.repo.chatUnread(user.id) }
    val general = rememberLoaded(vm.revision, tick) { vm.repo.generalLastMessage() }
    val groups = rememberLoaded(vm.revision, tick) { vm.repo.groupSummaries(user.id) } ?: emptyList()
    val peers = rememberLoaded(vm.revision, tick) { vm.repo.chatPeers(user.id) } ?: emptyList()

    val pins = rememberLoaded(vm.revision, tick) { vm.repo.pinnedChats(user.id) } ?: emptySet()
    var query by remember { mutableStateOf("") }
    val rows = buildList {
        add(ChatListItem("general", "Общий чат", general?.let { vm.repo.chatExcerpt(it) } ?: "Сообщения всего цеха", general?.createdAt ?: "", unread?.general ?: 0, false))
        groups.forEach { g -> add(ChatListItem("group:${g.id}", g.name, g.lastMessage?.let { "${it.senderName}: ${vm.repo.chatExcerpt(it)}" } ?: "Группа · ${g.memberIds.size}", g.lastMessage?.createdAt ?: "", g.unread, g.muted, group = g)) }
        peers.forEach { p -> add(ChatListItem("dm:${p.user.id}", p.user.fullName, p.lastMessage?.let { vm.repo.chatExcerpt(it) } ?: p.user.position, p.lastMessage?.createdAt ?: "", p.unread, p.muted, peer = p)) }
    }.filter { it.title.contains(query.trim(), ignoreCase = true) || it.subtitle.contains(query.trim(), ignoreCase = true) }
        .sortedWith(compareByDescending<ChatListItem> { it.key in pins }.thenByDescending { chatTimeKey(it.time) })
    Column(Modifier.fillMaxSize().background(pts.chatBg)) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = pts.chatPane, titleContentColor = pts.chatText),
            title = { Text("Чаты", fontWeight = FontWeight.Bold, fontSize = 20.sp) },
            navigationIcon = { IconButton(onClick = { vm.chatOpen = false }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText) } },
            actions = {
                IconButton(onClick = { go(ChatNav.Favorites) }) { Icon(Icons.Default.Star, "Избранное", tint = pts.chatText) }
                IconButton(onClick = { go(ChatNav.NewChat) }) { Icon(Icons.AutoMirrored.Filled.Send, "Новый чат", tint = pts.chatText) }
                IconButton(onClick = { go(ChatNav.NewGroup) }) { Icon(Icons.Default.Group, "Новая группа", tint = pts.chatText) }
            },
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).clip(RoundedCornerShape(28.dp)).background(pts.chatControls).padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, null, tint = pts.subtext, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Поиск чатов", color = pts.subtext, fontSize = 16.sp)
                BasicTextField(query, { query = it }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = pts.chatText), modifier = Modifier.fillMaxWidth())
            }
            if (query.isNotEmpty()) Icon(Icons.Default.Close, "Очистить", tint = pts.subtext, modifier = Modifier.size(20.dp).clickable { query = "" })
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Все чаты", color = pts.accent, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(pts.chatControls).padding(horizontal = 18.dp, vertical = 8.dp))
            Spacer(Modifier.weight(1f))
            Text("Поиск сообщений", color = pts.accent, fontSize = 13.sp, modifier = Modifier.clickable { go(ChatNav.Search) }.padding(8.dp))
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(rows, key = { it.key }) { row ->
                ChatListRow(title = row.title, subtitle = row.subtitle, time = row.time, unread = row.unread, muted = row.muted, pinned = row.key in pins,
                    avatarContent = {
                        when {
                            row.peer != null -> Avatar(row.peer.user, 54)
                            row.group != null -> AvatarName(row.group.name, row.group.id, row.group.avatar, 54)
                            else -> Box(Modifier.size(54.dp).clip(CircleShape).background(Brush.linearGradient(listOf(pts.menuFrom, pts.menuTo))), contentAlignment = Alignment.Center) { Icon(Icons.Default.Group, null, tint = Color.White) }
                        }
                    }) { go(if (row.peer != null) ChatNav.Conv(peerId = row.peer.user.id) else if (row.group != null) ChatNav.Conv(groupId = row.group.id) else ChatNav.Conv()) }
            }
            if (rows.isEmpty()) item { Text("Ничего не найдено", color = pts.subtext, modifier = Modifier.padding(24.dp)) }
        }
    }
}

@Composable
private fun ChatListRow(
    title: String, subtitle: String, time: String, unread: Int, muted: Boolean = false, pinned: Boolean = false,
    avatarContent: @Composable () -> Unit, onClick: () -> Unit,
) {
    val pts = LocalPts.current
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        avatarContent()
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = pts.chatText, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (muted) Icon(Icons.Default.VolumeOff, null, tint = pts.subtext, modifier = Modifier.size(14.dp).padding(start = 4.dp))
            }
            Text(subtitle, color = pts.subtext, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(6.dp))
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (pinned) Icon(Icons.Default.PushPin, "Закреплён", tint = pts.subtext, modifier = Modifier.size(13.dp))
                Text(time.takeLast(5), color = pts.subtext, fontSize = 11.sp)
            }
            if (unread > 0) {
                SpacerH(3)
                Box(Modifier.clip(CircleShape).background(pts.accent).padding(horizontal = 7.dp, vertical = 2.dp)) {
                    Text(if (unread > 99) "99+" else unread.toString(), color = inkOn(pts.accent), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ---------------- Переписка ----------------
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun ConversationScreen(
    vm: AppVm, peerId: Long, groupId: Long, tick: Long,
    back: () -> Unit, go: (ChatNav) -> Unit,
) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val ctx = LocalContext.current
    val window = rememberLoaded(vm.revision, tick, peerId, groupId) {
        vm.repo.chatMessages(user.id, peerId, groupId)
    }
    val messages = window?.messages ?: emptyList()
    val peer = window?.peer
    val group = window?.group
    val muted = rememberLoaded(vm.revision, tick) { vm.repo.isChatMuted(user.id, peerId, groupId) } ?: false
    val extras = rememberLoaded(vm.revision, tick, peerId, groupId) { vm.repo.chatDisplayState(user.id, peerId, groupId) }
    val pinnedChats = rememberLoaded(vm.revision, tick) { vm.repo.pinnedChats(user.id) } ?: emptySet()
    val scope = vm.repo.chatScopeKey(peerId, groupId)
    var reply by remember { mutableStateOf<ChatMessage?>(null) }
    var text by remember { mutableStateOf("") }
    var attach by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var menu by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmDeleteChat by remember { mutableStateOf(false) }
    var msgMenu by remember { mutableStateOf<ChatMessage?>(null) }
    val listState = rememberLazyListState()
    val chatScope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { attach = attach + it }

    // Голосовые сообщения
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recFile by remember { mutableStateOf<File?>(null) }
    var recStart by remember { mutableLongStateOf(0L) }
    val audioPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording(ctx) { rec, f -> recorder = rec; recFile = f; recStart = System.currentTimeMillis() }
        else vm.notify("Нет разрешения на запись аудио.")
    }
    DisposableEffect(Unit) {
        onDispose {
            recorder?.let { try { it.stop(); it.release() } catch (_: Exception) {} }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size)
    }

    val title = when {
        group != null -> group.name
        peer != null -> peer.fullName
        else -> "Общий чат"
    }
    val subtitle = when {
        group != null -> "Группа · ${group.memberIds.size} уч."
        peer != null -> if (peer.lastSeen > 0 && System.currentTimeMillis() / 1000 - peer.lastSeen < 120) "в сети" else "был(а) недавно"
        else -> "Сообщения всего цеха"
    }

    Column(Modifier.fillMaxSize().background(pts.chatBg).imePadding()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = pts.chatPane, titleContentColor = pts.chatText),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(enabled = groupId > 0) { go(ChatNav.GroupInfo(groupId)) }) {
                    when {
                        group != null -> AvatarName(group.name, group.id, group.avatar, 36)
                        peer != null -> Avatar(peer, 36)
                        else -> Box(Modifier.size(36.dp).clip(CircleShape).background(pts.accent), contentAlignment = Alignment.Center) { Icon(Icons.Default.Group, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subtitle, fontSize = 11.sp, color = pts.subtext)
                    }
                }
            },
            navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText) } },
            actions = {
                IconButton(onClick = { vm.act { vm.repo.setChatMuted(user.id, peerId, groupId, !muted) } }) {
                    Icon(Icons.Default.VolumeOff, "Без звука", tint = if (muted) pts.accent else pts.subtext)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Ещё", tint = pts.chatText) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = pts.chatPane) {
                        if (groupId > 0) DropdownMenuItem(text = { Text("О группе", color = pts.chatText) }, onClick = { menu = false; go(ChatNav.GroupInfo(groupId)) })
                        DropdownMenuItem(text = { Text(if (scope in pinnedChats) "Открепить чат" else "Закрепить чат", color = pts.chatText) }, onClick = { menu = false; vm.act { vm.repo.toggleChatPin(user.id, peerId, groupId) } })
                        DropdownMenuItem(text = { Text("Очистить историю", color = pts.chatText) }, onClick = { menu = false; confirmClear = true })
                        if (peerId > 0) DropdownMenuItem(text = { Text("Удалить чат", color = DangerRed) }, onClick = { menu = false; confirmDeleteChat = true })
                        if (peerId > 0) DropdownMenuItem(text = { Text("Файлы чата", color = pts.chatText) }, onClick = {
                            menu = false
                            vm.io({ vm.repo.chatMedia(peerId, user.id) }) { files ->
                                files.firstOrNull()?.let { FilesUtil.openFile(ctx, it.fileName, it.origName) }
                                if (files.isEmpty()) vm.notify("В чате пока нет файлов.")
                            }
                        })
                    }
                }
            },
        )

        val pinned = extras?.pinnedMessage
        if (pinned != null) {
            Row(Modifier.fillMaxWidth().background(pts.chatPane).clickable {
                val index = messages.indexOfFirst { it.id == pinned.id }
                if (index >= 0) chatScope.launch { listState.animateScrollToItem(index) } else vm.notify("Закреплённое сообщение находится вне загруженной истории.")
            }.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.PushPin, null, tint = pts.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Закреплённое сообщение", color = pts.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(vm.repo.chatExcerpt(pinned), color = pts.chatText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { vm.actMsg { vm.repo.setChatMessagePinned(user, pinned.id, false, peerId, groupId) } }) { Icon(Icons.Default.Close, "Открепить", tint = pts.subtext) }
            }
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp)) {
            items(messages.size, key = { messages[it].id }) { index ->
                val m = messages[index]
                val day = m.createdAt.take(10)
                if (index == 0 || messages[index - 1].createdAt.take(10) != day) {
                    ChatDayLabel(day)
                }
                MessageBubble(
                    vm, m, user, showSender = peerId == 0L,
                    readState = if (m.userId == user.id && extras != null) when {
                        peerId > 0 -> extras.peerReadId >= m.id
                        groupId > 0 -> m.id in extras.groupReadIds
                        else -> null
                    } else null,
                    reactions = m.reactions, myReaction = m.myReaction,
                    onReaction = { emoji -> vm.actMsg { vm.repo.toggleChatReaction(user, m.id, emoji, peerId, groupId) } },
                    onClick = { msgMenu = m }, onReply = { reply = m },
                )
            }
            item { SpacerH(8) }
        }

        // Цитата
        reply?.let { r ->
            Row(
                Modifier.fillMaxWidth().background(pts.chatControls).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.Reply, null, tint = pts.accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(r.replyPreview.ifEmpty { "${r.senderName}: ${vm.repo.chatExcerpt(r)}" }, color = pts.chatText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Icon(Icons.Default.Close, null, tint = pts.subtext, modifier = Modifier.size(18.dp).clickable { reply = null })
            }
        }
        // Прикреплённые файлы
        if (attach.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().background(pts.chatControls).padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("📎 ${attach.size} файл(ов)", color = pts.chatText, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Icon(Icons.Default.Close, null, tint = pts.subtext, modifier = Modifier.size(18.dp).clickable { attach = emptyList() })
            }
        }
        // Запись голоса
        if (recorder != null) {
            Row(
                Modifier.fillMaxWidth().background(DangerRed.copy(alpha = 0.15f)).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(DangerRed))
                Spacer(Modifier.width(8.dp))
                Text("Идёт запись…", color = DangerRed, fontSize = 13.sp, modifier = Modifier.weight(1f))
                OutlineBtn("Отмена", {
                    recorder?.let { try { it.stop(); it.release() } catch (_: Exception) {} }
                    recFile?.delete(); recorder = null; recFile = null
                }, color = pts.subtext)
                PtsButton("⏹ Отправить", onClick = {
                    val rec = recorder; val f = recFile
                    val duration = System.currentTimeMillis() - recStart
                    recorder = null; recFile = null
                    if (rec != null && f != null) {
                        try { rec.stop(); rec.release() } catch (_: Exception) {}
                        vm.actMsg {
                            vm.repo.sendMessage(user, "", peerId, groupId, reply?.id ?: 0, "voice", duration, listOf("Голосовое сообщение.m4a" to f.name))
                        }
                        reply = null
                    }
                })
            }
        } else {
            Row(
                Modifier.fillMaxWidth().background(pts.chatBg).padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { picker.launch(arrayOf("*/*")) }) { Icon(Icons.Default.AttachFile, "Файл", tint = pts.subtext) }
                OutlinedTextField(
                    value = text, onValueChange = { text = it },
                    placeholder = { Text("Сообщение…", color = pts.subtext, fontSize = 14.sp) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = pts.chatText),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                        cursorColor = pts.accent, focusedTextColor = pts.chatText, unfocusedTextColor = pts.chatText,
                        focusedContainerColor = pts.chatControls, unfocusedContainerColor = pts.chatControls,
                    ),
                    shape = RoundedCornerShape(20.dp),
                    maxLines = 4,
                    modifier = Modifier.weight(1f),
                )
                if (text.isBlank() && attach.isEmpty()) {
                    IconButton(onClick = {
                        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            startRecording(ctx) { rec, f -> recorder = rec; recFile = f; recStart = System.currentTimeMillis() }
                        } else audioPerm.launch(Manifest.permission.RECORD_AUDIO)
                    }, modifier = Modifier.padding(start = 4.dp).size(48.dp).clip(CircleShape).background(pts.accent)) { Icon(Icons.Default.Mic, "Голосовое", tint = Color.White) }
                } else {
                    IconButton(onClick = {
                        val t = text; val f = attach; val r = reply?.id ?: 0
                        text = ""; attach = emptyList(); reply = null
                        vm.actMsg {
                            val saved = FilesUtil.saveUploads(ctx, f)
                            vm.repo.sendMessage(user, t, peerId, groupId, r, "message", 0, saved)
                        }
                    }, modifier = Modifier.padding(start = 4.dp).size(48.dp).clip(CircleShape).background(pts.accent)) { Icon(Icons.AutoMirrored.Filled.Send, "Отправить", tint = Color.White) }
                }
            }
        }
    }

    // Меню сообщения
    msgMenu?.let { m ->
        val canDelete = rememberLoaded(m.id, vm.revision) { vm.repo.canDeleteChatMessagePublic(m, user) } ?: false
        AlertDialog(
            onDismissRequest = { msgMenu = null },
            containerColor = pts.chatPane,
            title = { Text(m.senderName, color = pts.chatText, fontSize = 15.sp) },
            text = {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        listOf("👍", "❤️", "🔥", "😂", "😮", "👎").forEach { emoji ->
                            Text(emoji, fontSize = 23.sp, modifier = Modifier.clickable {
                                vm.actMsg { vm.repo.toggleChatReaction(user, m.id, emoji, peerId, groupId) }; msgMenu = null
                            }.padding(4.dp))
                        }
                    }
                    DropdownMenuItem(text = { Text(if (m.pinned) "📌 Открепить сообщение" else "📌 Закрепить сообщение", color = pts.chatText) }, onClick = {
                        vm.actMsg { vm.repo.setChatMessagePinned(user, m.id, !m.pinned, peerId, groupId) }; msgMenu = null
                    })
                    DropdownMenuItem(text = { Text("↩ Ответить", color = pts.chatText) }, onClick = { reply = m; msgMenu = null })
                    DropdownMenuItem(
                        text = { Text(if (m.favorite) "★ Убрать из избранного" else "☆ В избранное", color = pts.chatText) },
                        onClick = { vm.act { vm.repo.toggleFavorite(user, m.id) }; msgMenu = null },
                    )
                    if (m.text.isNotEmpty()) DropdownMenuItem(text = { Text("⧉ Копировать текст", color = pts.chatText) }, onClick = {
                        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("pts", m.text))
                        msgMenu = null
                    })
                    if (canDelete) DropdownMenuItem(text = { Text("🗑 Удалить", color = DangerRed) }, onClick = {
                        vm.actMsg { vm.repo.deleteMessages(user, listOf(m.id), peerId, groupId) }
                        msgMenu = null
                    })
                }
            },
            confirmButton = { OutlineBtn("Закрыть", { msgMenu = null }) },
        )
    }
    if (confirmClear) ConfirmDialog(
        "Очистить историю", "Удалить все сообщения этого чата?", "Очистить", true,
        { vm.actMsg { vm.repo.clearChat(user, peerId, groupId) }; confirmClear = false }, { confirmClear = false },
    )
    if (confirmDeleteChat) ConfirmDialog(
        "Удалить чат", "Удалить переписку для всех участников?", "Удалить", true,
        { vm.actMsg { vm.repo.deleteDm(user, peerId, true) }; confirmDeleteChat = false; back() }, { confirmDeleteChat = false },
    )
}

private fun startRecording(ctx: android.content.Context, done: (MediaRecorder, File) -> Unit) {
    try {
        val f = File(FilesUtil.uploadsDir(ctx), UUID.randomUUID().toString().replace("-", "") + ".m4a")
        val rec = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else @Suppress("DEPRECATION") MediaRecorder()
        rec.setAudioSource(MediaRecorder.AudioSource.MIC)
        rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        rec.setAudioEncodingBitRate(96_000)
        rec.setAudioSamplingRate(44_100)
        rec.setOutputFile(f.absolutePath)
        rec.prepare()
        rec.start()
        done(rec, f)
    } catch (_: Exception) {
    }
}

@Composable
private fun ChatDayLabel(day: String) {
    val pts = LocalPts.current
    val title = remember(day) {
        try {
            val format = if (day.contains('.')) DateTimeFormatter.ofPattern("dd.MM.yyyy") else DateTimeFormatter.ISO_LOCAL_DATE
            val date = LocalDate.parse(day, format)
            when (date) {
                LocalDate.now() -> "Сегодня"
                LocalDate.now().minusDays(1) -> "Вчера"
                else -> date.format(DateTimeFormatter.ofPattern(if (date.year == LocalDate.now().year) "d MMMM" else "d MMMM yyyy", Locale("ru")))
            }
        } catch (_: Exception) { day }
    }
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
        Text(title, color = pts.chatText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(pts.chatControls).padding(horizontal = 12.dp, vertical = 4.dp))
    }
}

private class MessageTailShape(private val mine: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width; val h = size.height
        val r = minOf(with(density) { 16.dp.toPx() }, w / 4, h / 4)
        val t = minOf(with(density) { 6.dp.toPx() }, w / 8)
        val left = if (mine) 0f else t
        val right = if (mine) w - t else w
        val p = Path().apply {
            moveTo(left + r, 0f); lineTo(right - r, 0f); quadraticTo(right, 0f, right, r)
            lineTo(right, h - r)
            if (mine) { quadraticTo(right, h - t, w, h); lineTo(right - r, h) }
            else quadraticTo(right, h, right - r, h)
            lineTo(left + r, h)
            if (!mine) { lineTo(0f, h); quadraticTo(left, h - t, left, h - r) }
            else quadraticTo(left, h, left, h - r)
            lineTo(left, r); quadraticTo(left, 0f, left + r, 0f); close()
        }
        return Outline.Generic(p)
    }
}

/** Пузырь сообщения: входящие слева, исходящие справа с градиентом. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(vm: AppVm, m: ChatMessage, user: User, showSender: Boolean, readState: Boolean?, reactions: List<ChatReaction>, myReaction: String, onReaction: (String) -> Unit, onClick: () -> Unit, onReply: () -> Unit) {
    val pts = LocalPts.current
    val threshold = with(LocalDensity.current) { 64.dp.toPx() }
    var drag by remember(m.id) { mutableStateOf(0f) }
    val ctx = LocalContext.current
    val animatedDrag by animateFloatAsState(drag.coerceAtMost(threshold * 1.3f), label = "reply swipe")
    val mine = m.userId == user.id
    val bubbleBg = if (mine) Brush.linearGradient(listOf(pts.chatOutFrom, pts.chatOutTo))
    else Brush.linearGradient(listOf(pts.chatIncoming, pts.chatIncoming))
    val textColor = if (mine) pts.chatOutText else pts.chatText
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 310.dp).offset { IntOffset(animatedDrag.roundToInt(), 0) }.animateContentSize()
                .pointerInput(m.id, threshold) {
                    detectHorizontalDragGestures(
                        onDragEnd = { if (drag > threshold) onReply(); drag = 0f },
                        onDragCancel = { drag = 0f },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            drag = (drag + amount).coerceAtLeast(0f)
                        },
                    )
                }
                .clip(MessageTailShape(mine)).background(bubbleBg)
                .combinedClickable(onClick = onClick, onLongClick = onClick, onDoubleClick = { onReaction("👍") })
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (!mine && showSender) Text(m.senderName, color = pts.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            if (m.replyPreview.isNotEmpty()) {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(6.dp))
                        .background(textColor.copy(alpha = 0.08f)).padding(6.dp),
                ) { Text(m.replyPreview, color = textColor.copy(alpha = 0.75f), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
            // Вложения
            m.files.forEach { f ->
                val kind = vm.repo.chatFileKind(f.fileName, m.kind)
                when (kind) {
                    "photo", "gif" -> AsyncImage(
                        model = File(FilesUtil.uploadsDir(ctx), f.fileName), contentDescription = f.origName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(10.dp))
                            .clickable { FilesUtil.openFile(ctx, f.fileName, f.origName) },
                    )
                    "voice", "audio" -> VoicePlayer(f.fileName, m.durationMs, textColor, pts.accent)
                    else -> Row(
                        Modifier.padding(vertical = 3.dp).clip(RoundedCornerShape(8.dp))
                            .background(textColor.copy(alpha = 0.08f)).clickable { FilesUtil.openFile(ctx, f.fileName, f.origName) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.AttachFile, null, tint = textColor, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(f.origName, color = textColor, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (m.text.isNotEmpty()) Text(m.text, color = textColor, fontSize = 14.sp)
            if (reactions.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 5.dp)) {
                    reactions.forEach { reaction ->
                        Text("${reaction.emoji} ${reaction.count}", fontSize = 12.sp, color = textColor,
                            modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (reaction.emoji == myReaction) pts.accent.copy(alpha = .5f) else textColor.copy(alpha = .12f))
                                .clickable { onReaction(reaction.emoji) }.padding(horizontal = 7.dp, vertical = 3.dp))
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End, modifier = Modifier.align(Alignment.End)) {
                if (m.favorite) Icon(Icons.Default.Star, null, tint = StatusWork, modifier = Modifier.size(12.dp))
                Text(m.createdAt.takeLast(5), color = textColor.copy(alpha = 0.6f), fontSize = 10.sp)
                if (readState != null) {
                    Spacer(Modifier.width(3.dp))
                    Icon(if (readState) Icons.Default.DoneAll else Icons.Default.Check, if (readState) "Прочитано" else "Отправлено", tint = textColor.copy(alpha = .8f), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/** Пики вычисляются из декодированного аудио, а не генерируются случайно. */
private fun audioPeaks(path: String): List<Float> {
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null
    try {
        extractor.setDataSource(path)
        val track = (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        } ?: return emptyList()
        extractor.selectTrack(track)
        val format = extractor.getTrackFormat(track)
        val duration = if (format.containsKey(MediaFormat.KEY_DURATION)) format.getLong(MediaFormat.KEY_DURATION) else 0L
        if (duration <= 0) return emptyList()
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return emptyList()
        val decoder = MediaCodec.createDecoderByType(mime)
        codec = decoder
        decoder.configure(format, null, null, 0)
        decoder.start()
        val peaks = FloatArray(48)
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var idle = 0
        while (!outputDone && idle < 500) {
            if (!inputDone) {
                val index = decoder.dequeueInputBuffer(10_000)
                if (index >= 0) {
                    val input = decoder.getInputBuffer(index)!!
                    val n = extractor.readSampleData(input, 0)
                    if (n < 0) {
                        decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        decoder.queueInputBuffer(index, 0, n, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val out = decoder.dequeueOutputBuffer(info, 10_000)
            if (out >= 0) {
                idle = 0
                val buffer = decoder.getOutputBuffer(out)
                if (buffer != null && info.size > 1) {
                    buffer.position(info.offset); buffer.limit(info.offset + info.size)
                    buffer.order(ByteOrder.nativeOrder())
                    val shorts = buffer.asShortBuffer()
                    var peak = 0f
                    while (shorts.hasRemaining()) peak = maxOf(peak, abs(shorts.get().toInt()) / 32768f)
                    val bin = ((info.presentationTimeUs.coerceAtLeast(0) * peaks.size) / duration).toInt().coerceIn(0, peaks.lastIndex)
                    peaks[bin] = maxOf(peaks[bin], peak)
                }
                decoder.releaseOutputBuffer(out, false)
                outputDone = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            } else idle++
        }
        val max = peaks.maxOrNull()?.takeIf { it > 0f } ?: 1f
        return peaks.map { (it / max).coerceIn(.08f, 1f) }
    } catch (_: Exception) { return emptyList() }
    finally { try { codec?.stop() } catch (_: Exception) {}; try { codec?.release() } catch (_: Exception) {}; extractor.release() }
}

@Composable
private fun VoicePlayer(fileName: String, durationMs: Long, textColor: Color, accent: Color) {
    val ctx = LocalContext.current
    val file = remember(fileName) { File(FilesUtil.uploadsDir(ctx), fileName) }
    val peaks by produceState(initialValue = emptyList<Float>(), fileName) {
        value = withContext(Dispatchers.IO) { audioPeaks(file.absolutePath) }
    }
    var playing by remember(fileName) { mutableStateOf(false) }
    var progress by remember(fileName) { mutableStateOf(0f) }
    val player = remember(fileName) { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(fileName) { onDispose { player.value?.release(); player.value = null } }
    LaunchedEffect(playing) {
        while (playing) {
            val p = player.value
            if (p != null) progress = try { p.currentPosition.toFloat() / p.duration.coerceAtLeast(1) } catch (_: Exception) { 0f }
            delay(100)
        }
    }
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = {
            if (playing) { player.value?.pause(); playing = false }
            else try {
                if (player.value == null) player.value = MediaPlayer().apply {
                    setDataSource(file.absolutePath); prepare()
                    setOnCompletionListener { playing = false; progress = 0f; it.seekTo(0) }
                }
                player.value?.start(); playing = true
            } catch (_: Exception) { playing = false }
        }, modifier = Modifier.size(40.dp).clip(CircleShape).background(accent)) {
            Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playing) "Пауза" else "Воспроизвести", tint = Color.White)
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            if (peaks.isNotEmpty()) Canvas(Modifier.fillMaxWidth().height(26.dp).pointerInput(fileName) {
                detectTapGestures { pos ->
                    val fraction = (pos.x / size.width).coerceIn(0f, 1f)
                    player.value?.let { p -> try { p.seekTo((p.duration * fraction).toInt()); progress = fraction } catch (_: Exception) {} }
                }
            }) {
                val step = size.width / peaks.size
                peaks.forEachIndexed { i, v ->
                    val h = (v * size.height).coerceAtLeast(3.dp.toPx())
                    drawLine(if (i.toFloat() / peaks.size < progress) accent else textColor.copy(alpha = .5f), Offset(step * (i + .5f), (size.height - h) / 2), Offset(step * (i + .5f), (size.height + h) / 2), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                }
            } else Text("Аудиозапись", color = textColor, fontSize = 12.sp)
            val seconds = (durationMs / 1000).coerceAtLeast(0)
            Text("%d:%02d".format(seconds / 60, seconds % 60), color = textColor.copy(alpha = .7f), fontSize = 11.sp)
        }
    }
}

// ---------------- Избранное ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FavoritesScreen(vm: AppVm, back: () -> Unit) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    val items = rememberLoaded(vm.revision, query) { vm.repo.favorites(user.id, query) } ?: emptyList()
    Column(Modifier.fillMaxSize().background(pts.chatBg)) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = pts.chatPane, titleContentColor = pts.chatText),
            title = { Text("Избранное", fontWeight = FontWeight.Bold) },
            navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText) } },
        )
        Column(Modifier.padding(horizontal = 12.dp)) {
            Field(query, { query = it }, "Поиск в избранном…")
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
            if (items.isEmpty()) item { Text("Сохраняйте важные сообщения через меню сообщения.", color = pts.subtext, fontSize = 13.sp, modifier = Modifier.padding(10.dp)) }
            items(items, key = { it.id }) { fav ->
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp))
                        .background(pts.chatList).padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, null, tint = StatusWork, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(fav.senderName, color = pts.chatText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(fav.createdAt, color = pts.subtext, fontSize = 10.sp)
                        Icon(Icons.Default.Delete, "Убрать", tint = DangerRed, modifier = Modifier.size(18.dp).clickable { vm.act { vm.repo.deleteFavorites(user, listOf(fav.id)) } })
                    }
                    if (fav.text.isNotEmpty()) Text(fav.text, color = pts.chatText, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                    fav.files.forEach { f ->
                        Text("📎 ${f.origName}", color = pts.accent, fontSize = 12.sp, modifier = Modifier.clickable { FilesUtil.openFile(ctx, f.fileName, f.origName) }.padding(top = 3.dp))
                    }
                    if (fav.kind == "voice") Text("🎤 Голосовое сообщение", color = pts.subtext, fontSize = 12.sp)
                }
            }
            item { SpacerH(20) }
        }
    }
}

// ---------------- Поиск ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatSearchScreen(vm: AppVm, back: () -> Unit, go: (ChatNav) -> Unit) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    var query by remember { mutableStateOf("") }
    val results = rememberLoaded(query, vm.revision) { if (query.isBlank()) emptyList() else vm.repo.searchMessages(user.id, query) } ?: emptyList()
    Column(Modifier.fillMaxSize().background(pts.chatBg)) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = pts.chatPane, titleContentColor = pts.chatText),
            title = { Text("Поиск сообщений", fontWeight = FontWeight.Bold) },
            navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText) } },
        )
        Column(Modifier.padding(horizontal = 12.dp)) { Field(query, { query = it }, "Текст сообщения…") }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
            items(results, key = { it.id }) { m ->
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp))
                        .background(pts.chatList)
                        .clickable {
                            go(
                                when {
                                    m.groupId != null && m.groupId > 0 -> ChatNav.Conv(groupId = m.groupId)
                                    m.recipientId != null -> ChatNav.Conv(peerId = if (m.userId == user.id) m.recipientId else m.userId ?: 0)
                                    else -> ChatNav.Conv()
                                },
                            )
                        }.padding(10.dp),
                ) {
                    Row {
                        Text(m.senderName, color = pts.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(m.createdAt, color = pts.subtext, fontSize = 10.sp)
                    }
                    Text(m.text, color = pts.chatText, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            item { SpacerH(20) }
        }
    }
}

// ---------------- Группа ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupInfoScreen(vm: AppVm, gid: Long, go: (ChatNav) -> Unit) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val group = rememberLoaded(vm.revision, gid) { vm.repo.groupDetails(gid, user.id) }
    val allUsers = rememberLoaded(vm.revision) { vm.repo.allUsers() } ?: emptyList()
    val g = group ?: return
    val isOwner = g.ownerId == user.id
    var editName by remember { mutableStateOf(false) }
    var invite by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(pts.chatBg)) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = pts.chatPane, titleContentColor = pts.chatText),
            title = { Text("О группе", fontWeight = FontWeight.Bold) },
            navigationIcon = { IconButton(onClick = { go(ChatNav.Conv(groupId = gid)) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText) } },
        )
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            item {
                PtsCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarName(g.name, g.id, g.avatar, 60)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.name, color = pts.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text("${g.memberIds.size} участников · создана ${g.createdAt}", color = pts.subtext, fontSize = 12.sp)
                        }
                    }
                    if (isOwner) {
                        SpacerH(8)
                        OutlineBtn("✎ Изменить название", { editName = true })
                    }
                }
            }
            item { SectionLabel("Участники") }
            items(g.memberIds, key = { it }) { uid ->
                val u = allUsers.find { it.id == uid } ?: return@items
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp))
                        .background(pts.chatList).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(u, 38)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(u.fullName, color = pts.chatText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (uid == g.ownerId) "Владелец" else u.position.ifEmpty { u.role }, color = pts.subtext, fontSize = 11.sp)
                    }
                    if (isOwner && uid != user.id) {
                        Icon(Icons.Default.Close, "Убрать", tint = DangerRed, modifier = Modifier.size(20.dp).clickable {
                            vm.actMsg { vm.repo.groupAction(user, gid, "remove", userId = uid) }
                        })
                    }
                }
            }
            item {
                SpacerH(10)
                if (isOwner) PtsButton("＋ Пригласить участников", onClick = { invite = true }, modifier = Modifier.fillMaxWidth())
                SpacerH(8)
                OutlineBtn(if (isOwner || user.isAdmin) "🗑 Удалить группу" else "↩ Покинуть группу", {
                    if (isOwner || user.isAdmin) confirmDelete = true else confirmLeave = true
                }, color = DangerRed)
                SpacerH(24)
            }
        }
    }
    if (editName) {
        var name by remember(g.id) { mutableStateOf(g.name) }
        AlertDialog(
            onDismissRequest = { editName = false }, containerColor = pts.card,
            title = { Text("Название группы", color = pts.text) },
            text = { Field(name, { name = it }, "Название") },
            confirmButton = { PtsButton("Сохранить", onClick = { val cN = name; vm.actMsg { vm.repo.editGroup(user, gid, cN, null, false) }; editName = false }) },
            dismissButton = { OutlineBtn("Отмена", { editName = false }) },
        )
    }
    if (invite) {
        val candidates = allUsers.filter { it.id !in g.memberIds }
        val selected = remember { mutableStateOf(setOf<Long>()) }
        AlertDialog(
            onDismissRequest = { invite = false }, containerColor = pts.card,
            title = { Text("Пригласить", color = pts.text) },
            text = {
                Column(Modifier.height(300.dp)) {
                    LazyColumn {
                        items(candidates, key = { it.id }) { u ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    selected.value = if (u.id in selected.value) selected.value - u.id else selected.value + u.id
                                }.padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = u.id in selected.value, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = pts.accent))
                                Avatar(u, 30); Spacer(Modifier.width(8.dp))
                                Text(u.fullName, color = pts.text, fontSize = 13.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                PtsButton("Пригласить", onClick = {
                    val ids = selected.value.toList()
                    vm.actMsg { vm.repo.groupAction(user, gid, "invite", memberIds = ids) }
                    invite = false
                })
            },
            dismissButton = { OutlineBtn("Отмена", { invite = false }) },
        )
    }
    if (confirmLeave) ConfirmDialog(
        "Покинуть группу", "Покинуть группу «${g.name}»?", "Покинуть", true,
        { vm.actMsg { vm.repo.groupAction(user, gid, "leave") }; confirmLeave = false; go(ChatNav.List) }, { confirmLeave = false },
    )
    if (confirmDelete) ConfirmDialog(
        "Удалить группу", "Удалить группу и все её сообщения для всех участников?", "Удалить", true,
        { vm.actMsg { vm.repo.groupAction(user, gid, "delete") }; confirmDelete = false; go(ChatNav.List) }, { confirmDelete = false },
    )
}

// ---------------- Новая группа / новый чат ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewGroupScreen(vm: AppVm, go: (ChatNav) -> Unit) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val allUsers = rememberLoaded(vm.revision) { vm.repo.allUsers() } ?: emptyList()
    var name by remember { mutableStateOf("") }
    val selected = remember { mutableStateOf(setOf<Long>()) }
    Column(Modifier.fillMaxSize().background(pts.chatBg)) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = pts.chatPane, titleContentColor = pts.chatText),
            title = { Text("Новая группа", fontWeight = FontWeight.Bold) },
            navigationIcon = { IconButton(onClick = { go(ChatNav.List) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText) } },
        )
        Column(Modifier.padding(horizontal = 12.dp)) {
            Field(name, { name = it }, "Название группы")
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            items(allUsers.filter { it.id != user.id }, key = { it.id }) { u ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        selected.value = if (u.id in selected.value) selected.value - u.id else selected.value + u.id
                    }.padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = u.id in selected.value, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = pts.accent))
                    Avatar(u, 34); Spacer(Modifier.width(8.dp))
                    Column {
                        Text(u.fullName, color = pts.chatText, fontSize = 14.sp)
                        Text(u.position.ifEmpty { u.role }, color = pts.subtext, fontSize = 11.sp)
                    }
                }
            }
        }
        Box(Modifier.padding(12.dp)) {
            PtsButton("Создать группу", modifier = Modifier.fillMaxWidth(), enabled = name.isNotBlank()) {
                val cN = name; val ids = selected.value.toList()
                vm.actMsg { vm.repo.createGroup(user, cN, ids) }
                go(ChatNav.List)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewChatScreen(vm: AppVm, go: (ChatNav) -> Unit) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val allUsers = rememberLoaded(vm.revision) { vm.repo.allUsers() } ?: emptyList()
    Column(Modifier.fillMaxSize().background(pts.chatBg)) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = pts.chatPane, titleContentColor = pts.chatText),
            title = { Text("Кому написать", fontWeight = FontWeight.Bold) },
            navigationIcon = { IconButton(onClick = { go(ChatNav.List) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText) } },
        )
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            items(allUsers.filter { it.id != user.id }, key = { it.id }) { u ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp))
                        .background(pts.chatList).clickable { go(ChatNav.Conv(peerId = u.id)) }.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(u, 40); Spacer(Modifier.width(10.dp))
                    Column {
                        Text(u.fullName, color = pts.chatText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(u.position.ifEmpty { u.role }, color = pts.subtext, fontSize = 11.sp)
                    }
                }
            }
            item { SpacerH(20) }
        }
    }
}
