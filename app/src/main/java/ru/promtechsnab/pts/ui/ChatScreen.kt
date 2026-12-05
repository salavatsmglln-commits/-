package ru.promtechsnab.pts.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Forward
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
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
import ru.promtechsnab.pts.data.editChatMessage
import ru.promtechsnab.pts.data.forwardChatMessage
import ru.promtechsnab.pts.data.generalLastMessage
import ru.promtechsnab.pts.data.groupAction
import ru.promtechsnab.pts.data.groupDetails
import ru.promtechsnab.pts.data.groupSummaries
import ru.promtechsnab.pts.data.isChatMuted
import ru.promtechsnab.pts.data.profilePhotos
import ru.promtechsnab.pts.data.searchMessages
import ru.promtechsnab.pts.data.sendMessage
import ru.promtechsnab.pts.data.setChatMessagePinned
import ru.promtechsnab.pts.data.setChatMuted
import ru.promtechsnab.pts.data.toggleChatReaction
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
    data class Profile(val userId: Long) : ChatNav()
    data object Favorites : ChatNav()
    data object Search : ChatNav()
    data class GroupInfo(val gid: Long) : ChatNav()
    data object NewGroup : ChatNav()
    data object NewChat : ChatNav()
}

@Composable
fun ChatRoot(vm: AppVm) {
    val user = vm.user ?: return
    val telegramPts = LocalPts.current.telegramDay()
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
    CompositionLocalProvider(LocalPts provides telegramPts) {
        when (val n = nav) {
            is ChatNav.List -> ChatListScreen(vm, tick) { nav = it }
            is ChatNav.Conv -> ConversationScreen(vm, n.peerId, n.groupId, tick, { nav = ChatNav.List }) { nav = it }
            is ChatNav.Profile -> PeerProfileScreen(vm, n.userId, { nav = ChatNav.Conv(peerId = n.userId) }) { nav = ChatNav.Conv(peerId = n.userId) }
            is ChatNav.Favorites -> FavoritesScreen(vm) { nav = ChatNav.List }
            is ChatNav.Search -> ChatSearchScreen(vm, { nav = ChatNav.List }) { nav = it }
            is ChatNav.GroupInfo -> GroupInfoScreen(vm, n.gid) { nav = it }
            is ChatNav.NewGroup -> NewGroupScreen(vm) { nav = it }
            is ChatNav.NewChat -> NewChatScreen(vm) { nav = it }
        }
    }
}

@Composable
private fun TelegramTopBar(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    avatar: (@Composable () -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    val pts = LocalPts.current
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        Row(
            Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = Color(0xFF404E56))
            }
            if (avatar != null) {
                avatar()
                Spacer(Modifier.width(9.dp))
            }
            val titleModifier = if (onTitleClick != null) {
                Modifier.weight(1f).clickable(onClick = onTitleClick)
            } else {
                Modifier.weight(1f)
            }
            Column(titleModifier, verticalArrangement = Arrangement.Center) {
                Text(
                    title,
                    color = Color(0xFF333333),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        color = if (subtitle == "в сети") Color(0xFF1A96E4) else Color(0xFF79817E),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) { actions() }
        }
        Box(Modifier.fillMaxWidth().height(0.7.dp).background(pts.border))
    }
}

// ---------------- Список чатов ----------------
@Composable
private fun ChatListScreen(vm: AppVm, tick: Long, go: (ChatNav) -> Unit) {
    val user = vm.user ?: return
    val unread = rememberLoaded(vm.revision, tick) { vm.repo.chatUnread(user.id) }
    val general = rememberLoaded(vm.revision, tick) { vm.repo.generalLastMessage() }
    val groups = rememberLoaded(vm.revision, tick) { vm.repo.groupSummaries(user.id) } ?: emptyList()
    val peers = rememberLoaded(vm.revision, tick) { vm.repo.chatPeers(user.id) } ?: emptyList()

    Column(Modifier.fillMaxSize().background(Color.White)) {
        TelegramTopBar(
            title = "Чаты",
            onBack = { vm.chatOpen = false },
            actions = {
                IconButton(onClick = { go(ChatNav.Search) }) {
                    Icon(Icons.Default.Search, "Поиск", tint = Color(0xFF404E56))
                }
                IconButton(onClick = { go(ChatNav.NewGroup) }) {
                    Icon(Icons.Default.Group, "Новая группа", tint = Color(0xFF404E56))
                }
                IconButton(onClick = { go(ChatNav.NewChat) }) {
                    Icon(Icons.Default.Edit, "Новый чат", tint = Color(0xFF404E56))
                }
            },
        )
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                ChatListRow(
                    title = "Избранное", subtitle = "Сохранённые сообщения",
                    time = "", unread = 0,
                    avatarContent = {
                        Box(
                            Modifier.size(54.dp).clip(CircleShape).background(Color(0xFF229AF0)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Default.Star, null, tint = Color.White, modifier = Modifier.size(25.dp)) }
                    },
                ) { go(ChatNav.Favorites) }
            }
            item {
                ChatListRow(
                    title = "Общий чат",
                    subtitle = general?.let { vm.repo.chatExcerpt(it) } ?: "Сообщения всего цеха",
                    time = general?.createdAt ?: "", unread = unread?.general ?: 0,
                    avatarContent = {
                        Box(
                            Modifier.size(54.dp).clip(CircleShape).background(Color(0xFF667781)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Default.Group, null, tint = Color.White, modifier = Modifier.size(25.dp)) }
                    },
                ) { go(ChatNav.Conv()) }
            }
            items(groups, key = { "g${it.id}" }) { g ->
                ChatListRow(
                    title = g.name,
                    subtitle = g.lastMessage?.let { "${it.senderName}: ${vm.repo.chatExcerpt(it)}" } ?: "Группа · ${g.memberIds.size}",
                    time = g.lastMessage?.createdAt ?: "", unread = g.unread, muted = g.muted,
                    avatarContent = { AvatarName(g.name, g.id, g.avatar, 54) },
                ) { go(ChatNav.Conv(groupId = g.id)) }
            }
            if (peers.isEmpty()) item { Text("Начните переписку с коллегой.", color = Color(0xFF999999), fontSize = 13.sp, modifier = Modifier.padding(8.dp)) }
            items(peers, key = { "p${it.user.id}" }) { p ->
                ChatListRow(
                    title = p.user.fullName, subtitle = p.lastMessage?.let { vm.repo.chatExcerpt(it) } ?: p.user.position,
                    time = p.lastMessage?.createdAt ?: "", unread = p.unread, muted = p.muted,
                    avatarContent = { Avatar(p.user, 54) },
                ) { go(ChatNav.Conv(peerId = p.user.id)) }
            }
            item { SpacerH(16) }
        }
    }
}

@Composable
private fun ChatListRow(
    title: String, subtitle: String, time: String, unread: Int, muted: Boolean = false,
    avatarContent: @Composable () -> Unit, onClick: () -> Unit,
) {
    val pts = LocalPts.current
    Row(
        Modifier.fillMaxWidth().height(74.dp)
            .background(Color.White).clickable { onClick() }
            .padding(start = 13.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        avatarContent()
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    color = Color(0xFF212121),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (muted) {
                    Icon(Icons.Default.VolumeOff, null, tint = Color(0xFF999999), modifier = Modifier.size(15.dp).padding(start = 4.dp))
                }
            }
            SpacerH(3)
            Text(subtitle, color = Color(0xFF777777), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(6.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(time.takeLast(5), color = Color(0xFF999999), fontSize = 12.sp)
            if (unread > 0) {
                SpacerH(3)
                Box(
                    Modifier.defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                        .clip(RoundedCornerShape(11.dp)).background(Color(0xFF24AEF7))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (unread > 99) "99+" else unread.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
    val usersById = rememberLoaded(vm.revision) { vm.repo.allUsers().associateBy { it.id } } ?: emptyMap()
    val peer = window?.peer
    val group = window?.group
    val muted = rememberLoaded(vm.revision, tick) { vm.repo.isChatMuted(user.id, peerId, groupId) } ?: false
    var reply by remember { mutableStateOf<ChatMessage?>(null) }
    var editing by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardSource by remember { mutableStateOf<ChatMessage?>(null) }
    var text by remember { mutableStateOf("") }
    var attach by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var menu by remember { mutableStateOf(false) }
    var emojiMenu by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmDeleteChat by remember { mutableStateOf(false) }
    var msgMenu by remember { mutableStateOf<ChatMessage?>(null) }
    val listState = rememberLazyListState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { attach = attach + it }

    // Голосовые сообщения
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recFile by remember { mutableStateOf<File?>(null) }
    var recStart by remember { mutableLongStateOf(0L) }
    var recElapsed by remember { mutableStateOf(0L) }
    val pinnedMessage = messages.lastOrNull { it.pinned }
    val audioPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording(ctx) { rec, f -> recorder = rec; recFile = f; recStart = System.currentTimeMillis(); recElapsed = 0L }
        else vm.notify("Нет разрешения на запись аудио.")
    }
    DisposableEffect(Unit) {
        onDispose {
            recorder?.let { try { it.stop(); it.release() } catch (_: Exception) {} }
        }
    }

    LaunchedEffect(recorder != null) {
        while (recorder != null) {
            recElapsed = ((System.currentTimeMillis() - recStart) / 1000L) * 1000L
            delay(500)
        }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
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

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFF2F6F8), Color(0xFFDCE7ED))))
            .imePadding(),
    ) {
        TelegramTopBar(
            title = title,
            subtitle = subtitle,
            onBack = back,
            avatar = {
                when {
                    group != null -> AvatarName(group.name, group.id, group.avatar, 38)
                    peer != null -> Avatar(peer, 38)
                    else -> Box(
                        Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF229AF0)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Default.Group, null, tint = Color.White, modifier = Modifier.size(21.dp)) }
                }
            },
            onTitleClick = if (groupId > 0 || peerId > 0) {
                {
                    if (groupId > 0) go(ChatNav.GroupInfo(groupId))
                    else go(ChatNav.Profile(peerId))
                }
            } else null,
            actions = {
                IconButton(onClick = { go(ChatNav.Search) }) {
                    Icon(Icons.Default.Search, "Поиск", tint = Color(0xFF404E56))
                }
                IconButton(onClick = { vm.act { vm.repo.setChatMuted(user.id, peerId, groupId, !muted) } }) {
                    Icon(
                        Icons.Default.VolumeOff,
                        "Без звука",
                        tint = if (muted) pts.accent else Color(0xFF404E56),
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Default.MoreVert, "Ещё", tint = Color(0xFF404E56))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Color.White) {
                        if (groupId > 0) {
                            DropdownMenuItem(
                                text = { Text("О группе", color = Color(0xFF333333)) },
                                onClick = { menu = false; go(ChatNav.GroupInfo(groupId)) },
                            )
                        }
                        if (peerId > 0) {
                            DropdownMenuItem(
                                text = { Text("Профиль", color = Color(0xFF333333)) },
                                onClick = { menu = false; go(ChatNav.Profile(peerId)) },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Очистить историю", color = Color(0xFF333333)) },
                            onClick = { menu = false; confirmClear = true },
                        )
                        if (peerId > 0) {
                            DropdownMenuItem(
                                text = { Text("Удалить чат", color = DangerRed) },
                                onClick = { menu = false; confirmDeleteChat = true },
                            )
                        }
                        if (peerId > 0) {
                            DropdownMenuItem(
                                text = { Text("Файлы чата", color = Color(0xFF333333)) },
                                onClick = {
                                    menu = false
                                    vm.io({ vm.repo.chatMedia(peerId, user.id) }) { files ->
                                        files.firstOrNull()?.let { FilesUtil.openFile(ctx, it.fileName, it.origName) }
                                        if (files.isEmpty()) vm.notify("В чате пока нет файлов.")
                                    }
                                },
                            )
                        }
                    }
                }
            },
        )

        pinnedMessage?.let { pinned ->
            Row(
                Modifier.fillMaxWidth().background(Color.White).clickable { msgMenu = pinned }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.PushPin, null, tint = pts.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text("Закреплённое сообщение", color = pts.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(vm.repo.chatExcerpt(pinned), color = Color(0xFF6E7478), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Box(Modifier.fillMaxWidth().height(0.7.dp).background(pts.border))
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp),
        ) {
            itemsIndexed(messages, key = { _, m -> m.id }) { index, m ->
                val previous = messages.getOrNull(index - 1)
                val next = messages.getOrNull(index + 1)
                val samePrevious = previous?.userId == m.userId && previous?.createdAt?.take(10) == m.createdAt.take(10)
                val sameNext = next?.userId == m.userId && next?.createdAt?.take(10) == m.createdAt.take(10)
                MessageBubble(
                    vm = vm,
                    m = m,
                    user = user,
                    sender = m.userId?.let { usersById[it] },
                    showDate = index == 0 || previous?.createdAt?.take(10) != m.createdAt.take(10),
                    groupedWithPrevious = samePrevious,
                    groupedWithNext = sameNext,
                    showIncomingAvatar = peerId <= 0,
                    onLongClick = { msgMenu = m },
                    onReact = { emoji ->
                        vm.act { vm.repo.toggleChatReaction(user, m.id, emoji, peerId, groupId) }
                    },
                )
            }
            item { SpacerH(10) }
        }
        editing?.let { edited ->
            TelegramReplyBar(
                icon = Icons.Default.Edit,
                iconTint = pts.accent,
                title = "Редактирование",
                preview = vm.repo.chatExcerpt(edited),
                onClose = {
                    editing = null
                    text = ""
                },
            )
        }
        reply?.let { r ->
            TelegramReplyBar(
                icon = Icons.AutoMirrored.Filled.Reply,
                iconTint = pts.accent,
                title = r.senderName,
                preview = vm.repo.chatExcerpt(r),
                onClose = { reply = null },
            )
        }
        if (attach.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.AttachFile, null, tint = pts.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("${attach.size} файл(ов)", color = Color(0xFF333333), fontSize = 13.sp, modifier = Modifier.weight(1f))
                Icon(
                    Icons.Default.Close,
                    "Убрать вложения",
                    tint = Color(0xFF808384),
                    modifier = Modifier.size(20.dp).clickable { attach = emptyList() },
                )
            }
        }
        // Запись голоса
        if (recorder != null) {
            Row(
                Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(DangerRed))
                Spacer(Modifier.width(9.dp))
                Text("Запись ${formatVoiceDuration(recElapsed)}", color = DangerRed, fontSize = 14.sp, modifier = Modifier.weight(1f))
                OutlineBtn(
                    "Отмена",
                    {
                        recorder?.let { try { it.stop(); it.release() } catch (_: Exception) {} }
                        recFile?.delete()
                        recorder = null
                        recFile = null
                    },
                    color = Color(0xFF808384),
                )
                Spacer(Modifier.width(4.dp))
                TelegramCircleButton(
                    icon = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Отправить голосовое",
                ) {
                    val rec = recorder
                    val f = recFile
                    val duration = System.currentTimeMillis() - recStart
                    recorder = null
                    recFile = null
                    if (rec != null && f != null) {
                        try { rec.stop(); rec.release() } catch (_: Exception) {}
                        vm.actMsg {
                            vm.repo.sendMessage(
                                user, "", peerId, groupId, reply?.id ?: 0, "voice", duration,
                                listOf("Голосовое сообщение.m4a" to f.name),
                            )
                        }
                        reply = null
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().background(Color.White)
                    .padding(start = 3.dp, end = 7.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Box {
                    IconButton(onClick = { emojiMenu = true }) {
                        Icon(Icons.Default.EmojiEmotions, "Эмодзи", tint = Color(0xFF808384), modifier = Modifier.size(25.dp))
                    }
                    DropdownMenu(expanded = emojiMenu, onDismissRequest = { emojiMenu = false }, containerColor = Color.White) {
                        Row(
                            Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            listOf("😀", "😁", "😂", "👍", "❤️", "🔥", "🎉").forEach { emoji ->
                                Text(
                                    emoji,
                                    fontSize = 22.sp,
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            text += emoji
                                            emojiMenu = false
                                        }
                                        .padding(5.dp),
                                )
                            }
                        }
                    }
                }
                Box(
                    Modifier.weight(1f).heightIn(min = 38.dp, max = 116.dp)
                        .clip(RoundedCornerShape(20.dp)).background(Color(0xFFF2F3F5))
                        .padding(horizontal = 13.dp, vertical = 9.dp),
                ) {
                    if (text.isEmpty()) {
                        Text(
                            if (editing != null) "Редактировать сообщение…" else "Сообщение…",
                            color = Color(0xFF8A8A8A),
                            fontSize = 15.sp,
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        textStyle = TextStyle(color = Color(0xFF222222), fontSize = 15.sp, lineHeight = 20.sp),
                        cursorBrush = SolidColor(pts.accent),
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                IconButton(
                    enabled = editing == null,
                    onClick = { picker.launch(arrayOf("*/*")) },
                ) {
                    Icon(Icons.Default.AttachFile, "Файл", tint = Color(0xFF808384), modifier = Modifier.size(25.dp))
                }
                if (editing == null && text.isBlank() && attach.isEmpty()) {
                    IconButton(onClick = {
                        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            startRecording(ctx) { rec, f ->
                                recorder = rec
                                recFile = f
                                recStart = System.currentTimeMillis()
                                recElapsed = 0L
                            }
                        } else {
                            audioPerm.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }) {
                        Icon(Icons.Default.Mic, "Голосовое", tint = pts.accent, modifier = Modifier.size(26.dp))
                    }
                } else {
                    TelegramCircleButton(
                        icon = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Отправить",
                    ) {
                        val t = text
                        val f = attach
                        val r = reply?.id ?: 0
                        val edited = editing
                        text = ""
                        attach = emptyList()
                        reply = null
                        editing = null
                        if (edited != null) {
                            vm.actMsg { vm.repo.editChatMessage(user, edited.id, t, peerId, groupId) }
                        } else {
                            vm.actMsg {
                                val saved = FilesUtil.saveUploads(ctx, f)
                                vm.repo.sendMessage(user, t, peerId, groupId, r, "message", 0, saved)
                            }
                        }
                    }
                }
            }
        }
    }

    // Меню сообщения
    msgMenu?.let { m ->
        val canDelete = rememberLoaded(m.id, vm.revision) { vm.repo.canDeleteChatMessagePublic(m, user) } ?: false
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { msgMenu = null },
            sheetState = sheetState,
            containerColor = Color.White,
            dragHandle = {
                Box(
                    Modifier.padding(top = 8.dp).size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp)).background(Color(0xFFD5D8DC)),
                )
            },
        ) {
            Column(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                Text(
                    m.senderName,
                    color = Color(0xFF222222),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
                )
                Text(
                    "Реакция",
                    color = Color(0xFF8A8A8A),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf("👍", "❤️", "🔥", "😁", "🎉", "👌").forEach { emoji ->
                        Box(
                            Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (m.myReaction == emoji) pts.accent.copy(alpha = 0.18f) else Color(0xFFF2F3F5))
                                .clickable {
                                    vm.act { vm.repo.toggleChatReaction(user, m.id, emoji, peerId, groupId) }
                                    msgMenu = null
                                },
                            contentAlignment = Alignment.Center,
                        ) { Text(emoji, fontSize = 21.sp) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                TelegramMessageAction(Icons.AutoMirrored.Filled.Reply, "Ответить") {
                    reply = m
                    msgMenu = null
                }
                TelegramMessageAction(Icons.Default.Forward, "Переслать") {
                    forwardSource = m
                    msgMenu = null
                }
                if (m.userId == user.id && m.text.isNotEmpty()) {
                    TelegramMessageAction(Icons.Default.Edit, "Редактировать") {
                        editing = m
                        reply = null
                        text = m.text
                        msgMenu = null
                    }
                }
                TelegramMessageAction(
                    Icons.Default.Star,
                    if (m.favorite) "Убрать из избранного" else "В избранное",
                ) {
                    vm.act { vm.repo.toggleFavorite(user, m.id) }
                    msgMenu = null
                }
                TelegramMessageAction(
                    Icons.Default.PushPin,
                    if (m.pinned) "Открепить" else "Закрепить",
                ) {
                    vm.actMsg { vm.repo.setChatMessagePinned(user, m.id, !m.pinned, peerId, groupId) }
                    msgMenu = null
                }
                if (m.text.isNotEmpty()) {
                    TelegramMessageAction(Icons.Default.ContentCopy, "Копировать текст") {
                        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("pts", m.text))
                        msgMenu = null
                    }
                }
                if (canDelete) {
                    TelegramMessageAction(Icons.Default.Delete, "Удалить", danger = true) {
                        vm.actMsg { vm.repo.deleteMessages(user, listOf(m.id), peerId, groupId) }
                        msgMenu = null
                    }
                }
            }
        }
    }
    if (confirmClear) ConfirmDialog(
        "Очистить историю", "Удалить все сообщения этого чата?", "Очистить", true,
        { vm.actMsg { vm.repo.clearChat(user, peerId, groupId) }; confirmClear = false }, { confirmClear = false },
    )
    if (confirmDeleteChat) ConfirmDialog(
        "Удалить чат", "Удалить переписку для всех участников?", "Удалить", true,
        { vm.actMsg { vm.repo.deleteDm(user, peerId, true) }; confirmDeleteChat = false; back() }, { confirmDeleteChat = false },
    )
    forwardSource?.let { source ->
        ForwardPickerDialog(
            vm = vm,
            source = source,
            onDismiss = { forwardSource = null },
            onForward = { targetPeerId, targetGroupId ->
                vm.actMsg { vm.repo.forwardChatMessage(user, source, targetPeerId, targetGroupId) }
                forwardSource = null
            },
        )
    }
}
@Composable
private fun TelegramReplyBar(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    preview: String,
    onClose: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(3.dp).height(38.dp).clip(RoundedCornerShape(2.dp)).background(iconTint))
        Spacer(Modifier.width(9.dp))
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = iconTint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(preview, color = Color(0xFF6E7478), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            Icons.Default.Close,
            "Закрыть",
            tint = Color(0xFF8A8A8A),
            modifier = Modifier.size(20.dp).clickable(onClick = onClose),
        )
    }
}

@Composable
private fun TelegramCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF229AF0)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = Color.White, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun TelegramMessageAction(
    icon: ImageVector,
    label: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val color = if (danger) DangerRed else Color(0xFF333333)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (danger) DangerRed else Color(0xFF5E6A72), modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(17.dp))
        Text(label, color = color, fontSize = 15.sp)
    }
}

@Composable
private fun ChatDateSeparator(date: String) {
    val formatted = Fmt.fmtDate(date)
    val label = if (formatted == "—" || formatted.isBlank()) date else formatted
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalArrangement = Arrangement.Center) {
        Box(
            Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x73000000))
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun formatVoiceDuration(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val hours = total / 3600L
    val minutes = (total % 3600L) / 60L
    val seconds = total % 60L
    val minuteText = if (hours > 0) minutes.toString().padStart(2, '0') else minutes.toString()
    val secondText = seconds.toString().padStart(2, '0')
    return if (hours > 0) "$hours:$minuteText:$secondText" else "$minuteText:$secondText"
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

/** Пузырь сообщения в стиле Telegram: медиа, ответы, реакции, статусы. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    vm: AppVm,
    m: ChatMessage,
    user: User,
    sender: User?,
    showDate: Boolean,
    groupedWithPrevious: Boolean,
    groupedWithNext: Boolean,
    showIncomingAvatar: Boolean,
    onLongClick: () -> Unit,
    onReact: (String) -> Unit,
) {
    val pts = LocalPts.current
    val ctx = LocalContext.current
    val mine = m.userId == user.id
    if (showDate) ChatDateSeparator(m.createdAt.take(10))
    val bubbleBg = if (mine) {
        Brush.linearGradient(listOf(pts.chatOutFrom, pts.chatOutTo))
    } else {
        Brush.linearGradient(listOf(pts.chatIncoming, pts.chatIncoming))
    }
    val textColor = if (mine) pts.chatOutText else pts.chatText
    val bubbleShape = RoundedCornerShape(
        topStart = if (mine) 13.dp else if (groupedWithPrevious) 13.dp else 5.dp,
        topEnd = if (mine) if (groupedWithPrevious) 13.dp else 5.dp else 13.dp,
        bottomStart = if (mine) 13.dp else if (groupedWithNext) 13.dp else 5.dp,
        bottomEnd = if (mine) if (groupedWithNext) 13.dp else 5.dp else 13.dp,
    )
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!mine && showIncomingAvatar) {
            if (groupedWithNext) {
                Spacer(Modifier.width(37.dp))
            } else {
                sender?.let { Avatar(it, 30) } ?: AvatarName(m.senderName, m.userId ?: m.id, null, 30)
                Spacer(Modifier.width(7.dp))
            }
        }
        Column(
            Modifier.fillMaxWidth(if (m.files.isNotEmpty()) 0.86f else 0.78f)
                .shadow(1.dp, bubbleShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.12f))
                .clip(bubbleShape)
                .background(bubbleBg)
                .combinedClickable(onClick = {}, onLongClick = onLongClick),
        ) {
            if (m.forwardedFrom.isNotEmpty() || (!mine && showIncomingAvatar && !groupedWithPrevious) || m.replyPreview.isNotEmpty()) {
                Column(Modifier.padding(start = 11.dp, top = 8.dp, end = 11.dp)) {
                    if (m.forwardedFrom.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Forward,
                                null,
                                tint = if (mine) Color.White.copy(alpha = 0.82f) else Color(0xFF5E91C7),
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Переслано от ${m.forwardedFrom}",
                                color = if (mine) Color.White.copy(alpha = 0.82f) else Color(0xFF5E91C7),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (!mine && showIncomingAvatar && !groupedWithPrevious) {
                        Text(m.senderName, color = pts.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (m.replyPreview.isNotEmpty()) {
                        Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.width(2.dp).height(31.dp).clip(RoundedCornerShape(1.dp))
                                    .background(if (mine) Color.White else pts.accent),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                m.replyPreview,
                                color = textColor.copy(alpha = 0.86f),
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            m.files.forEach { f ->
                when (vm.repo.chatFileKind(f.fileName, m.kind)) {
                    "photo", "gif", "sticker" -> AsyncImage(
                        model = File(FilesUtil.uploadsDir(ctx), f.fileName),
                        contentDescription = f.origName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(220.dp)
                            .clickable { FilesUtil.openFile(ctx, f.fileName, f.origName) },
                    )
                    "video", "circle" -> VideoMessagePreview(
                        fileName = f.fileName,
                        circle = m.kind == "circle",
                        onClick = { FilesUtil.openFile(ctx, f.fileName, f.origName) },
                    )
                    "voice", "audio" -> Box(Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
                        VoicePlayer(f.fileName, m.durationMs, textColor, if (mine) Color.White else pts.accent)
                    }
                    else -> Row(
                        Modifier.padding(horizontal = 9.dp, vertical = 7.dp).clip(RoundedCornerShape(9.dp))
                            .background(textColor.copy(alpha = 0.10f))
                            .clickable { FilesUtil.openFile(ctx, f.fileName, f.origName) }
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.AttachFile, null, tint = textColor, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(f.origName, color = textColor, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (m.text.isNotEmpty()) {
                Text(
                    m.text,
                    color = textColor,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                )
            }
            if (m.reactions.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(start = 9.dp, end = 9.dp, top = 3.dp),
                ) {
                    m.reactions.forEach { reaction ->
                        val selected = m.myReaction == reaction.emoji
                        Row(
                            Modifier.clip(RoundedCornerShape(11.dp))
                                .background(if (selected) pts.accent.copy(alpha = 0.28f) else textColor.copy(alpha = 0.10f))
                                .clickable { onReact(reaction.emoji) }
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(reaction.emoji, fontSize = 13.sp)
                            Spacer(Modifier.width(3.dp))
                            Text(reaction.count.toString(), color = textColor.copy(alpha = 0.82f), fontSize = 11.sp)
                        }
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth().padding(start = 11.dp, end = 8.dp, top = 2.dp, bottom = 5.dp),
            ) {
                if (m.pinned) Icon(Icons.Default.PushPin, null, tint = textColor.copy(alpha = 0.65f), modifier = Modifier.size(11.dp))
                if (m.favorite) Icon(Icons.Default.Star, null, tint = if (mine) Color.White.copy(alpha = 0.8f) else StatusWork, modifier = Modifier.size(11.dp))
                if (m.editedAt.isNotEmpty()) Text("изм.", color = textColor.copy(alpha = 0.58f), fontSize = 9.sp)
                Spacer(Modifier.width(3.dp))
                Text(m.createdAt.takeLast(5), color = if (mine) Color(0xFFC7E6FF) else Color(0xFF939599), fontSize = 10.sp)
                if (mine) {
                    Spacer(Modifier.width(3.dp))
                    Icon(Icons.Default.DoneAll, null, tint = Color(0xFFC7E6FF), modifier = Modifier.size(13.dp))
                }
            }
        }
    }
}

@Composable
private fun VideoMessagePreview(fileName: String, circle: Boolean, onClick: () -> Unit) {
    val ctx = LocalContext.current
    var frame by remember(fileName) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(fileName) {
        frame = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(File(FilesUtil.uploadsDir(ctx), fileName).absolutePath)
                retriever.getFrameAtTime(0)
            } catch (_: Exception) {
                null
            } finally {
                try { retriever.release() } catch (_: Exception) {}
            }
        }
    }
    Box(
        Modifier.padding(if (circle) 7.dp else 0.dp)
            .size(if (circle) 204.dp else 286.dp)
            .clip(if (circle) CircleShape else RoundedCornerShape(9.dp))
            .background(Color(0xFF17212B))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        frame?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = if (circle) "Видеосообщение" else "Видео",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        if (circle) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.38f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.PlayArrow, "Воспроизвести", tint = Color.White, modifier = Modifier.size(30.dp))
            }
        } else {
            Icon(Icons.Default.PlayCircle, "Воспроизвести", tint = Color.White.copy(alpha = 0.94f), modifier = Modifier.size(52.dp))
        }
    }
}

/** Плеер голосового сообщения с волной и плавным переключением play/pause. */
@Composable
private fun VoicePlayer(fileName: String, durationMs: Long, textColor: Color, accent: Color) {
    val ctx = LocalContext.current
    var playing by remember { mutableStateOf(false) }
    val player = remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(fileName) {
        onDispose { player.value?.release(); player.value = null }
    }
    Row(
        Modifier.width(216.dp).clip(RoundedCornerShape(19.dp))
            .clickable {
                if (playing) {
                    player.value?.pause()
                    playing = false
                } else {
                    try {
                        if (player.value == null) {
                            player.value = MediaPlayer().apply {
                                setDataSource(File(FilesUtil.uploadsDir(ctx), fileName).absolutePath)
                                prepare()
                                setOnCompletionListener { playing = false }
                            }
                        }
                        player.value?.start()
                        playing = true
                    } catch (_: Exception) {}
                }
            }.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(25.dp),
            ) {
                listOf(7, 13, 19, 11, 22, 16, 25, 12, 18, 9, 23, 15, 20, 10, 17, 8).forEach { h ->
                    Box(
                        Modifier.width(2.dp).height(h.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (playing) accent else textColor.copy(alpha = if (textColor == Color.White) 0.72f else 0.38f)),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(formatVoiceDuration(durationMs), color = textColor.copy(alpha = 0.72f), fontSize = 11.sp)
        }
    }
}

@Composable
private fun ForwardPickerDialog(
    vm: AppVm,
    source: ChatMessage,
    onDismiss: () -> Unit,
    onForward: (peerId: Long, groupId: Long) -> Unit,
) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val users = rememberLoaded(vm.revision) {
        vm.repo.allUsers().filter { it.id != user.id }
    } ?: emptyList()
    val groups = rememberLoaded(vm.revision) { vm.repo.groupSummaries(user.id) } ?: emptyList()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = pts.chatPane,
        title = { Text("Переслать сообщение", color = pts.chatText) },
        text = {
            Column(Modifier.heightIn(max = 360.dp)) {
                Text(
                    vm.repo.chatExcerpt(source),
                    color = pts.subtext,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                LazyColumn {
                    item {
                        ForwardTargetRow(
                            title = "Общий чат",
                            subtitle = "Сообщения всего цеха",
                            avatar = { Box(Modifier.size(38.dp).clip(CircleShape).background(pts.accent), contentAlignment = Alignment.Center) { Icon(Icons.Default.Group, null, tint = Color.White) } },
                        ) { onForward(0, 0) }
                    }
                    if (groups.isNotEmpty()) item { SectionLabel("Группы") }
                    items(groups, key = { "fg${it.id}" }) { group ->
                        ForwardTargetRow(
                            title = group.name,
                            subtitle = "${group.memberIds.size} участников",
                            avatar = { AvatarName(group.name, group.id, group.avatar, 38) },
                        ) { onForward(0, group.id) }
                    }
                    item { SectionLabel("Личные") }
                    items(users, key = { "fu${it.id}" }) { target ->
                        ForwardTargetRow(
                            title = target.fullName,
                            subtitle = target.position.ifEmpty { target.role },
                            avatar = { Avatar(target, 38) },
                        ) { onForward(target.id, 0) }
                    }
                }
            }
        },
        confirmButton = { OutlineBtn("Отмена", onDismiss) },
    )
}

@Composable
private fun ForwardTargetRow(
    title: String,
    subtitle: String,
    avatar: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val pts = LocalPts.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(vertical = 7.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        avatar()
        Spacer(Modifier.width(9.dp))
        Column {
            Text(title, color = pts.chatText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = pts.subtext, fontSize = 11.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeerProfileScreen(
    vm: AppVm,
    userId: Long,
    back: () -> Unit,
    onMessage: () -> Unit,
) {
    val pts = LocalPts.current
    val ctx = LocalContext.current
    val profile = rememberLoaded(vm.revision, userId) {
        vm.repo.allUsers().find { it.id == userId }
    }
    val photos = rememberLoaded(vm.revision, userId) { vm.repo.profilePhotos(userId) } ?: emptyList()
    val user = profile ?: return

    Column(Modifier.fillMaxSize().background(pts.chatBg)) {
        TelegramTopBar(title = "Профиль", onBack = back)
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
            item {
                SpacerH(18)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Avatar(user, 112, Modifier.shadow(8.dp, CircleShape))
                }
                SpacerH(12)
                Text(user.fullName, color = pts.chatText, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text("@${user.username}", color = pts.subtext, fontSize = 14.sp, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                SpacerH(16)
                PtsButton("✉ Написать сообщение", modifier = Modifier.fillMaxWidth(), onClick = onMessage)
                SpacerH(14)
                PtsCard {
                    Text("О пользователе", color = pts.text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                    if (user.position.isNotEmpty()) ProfileInfoRow("Должность", user.position)
                    if (user.phone.isNotEmpty()) ProfileInfoRow("Телефон", user.phone)
                    if (user.skills.isNotEmpty()) ProfileInfoRow("Навыки", user.skills)
                    if (user.bio.isNotEmpty()) ProfileInfoRow("О себе", user.bio)
                }
                if (photos.isNotEmpty()) {
                    PtsCard {
                        Text("Фото профиля", color = pts.text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            photos.take(5).forEach { photo ->
                                val file = File(FilesUtil.uploadsDir(ctx), photo.fileName)
                                AsyncImage(
                                    model = file,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp))
                                        .clickable { FilesUtil.openFile(ctx, photo.fileName, photo.fileName) },
                                )
                            }
                        }
                    }
                }
                SpacerH(24)
            }
        }
    }
}

@Composable
private fun ProfileInfoRow(label: String, value: String) {
    val pts = LocalPts.current
    Column(Modifier.padding(bottom = 8.dp)) {
        Text(label, color = pts.subtext, fontSize = 11.sp)
        Text(value, color = pts.text, fontSize = 14.sp)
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
        TelegramTopBar(title = "Избранное", onBack = back)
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
        TelegramTopBar(title = "Поиск сообщений", onBack = back)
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
        TelegramTopBar(title = "О группе", onBack = { go(ChatNav.Conv(groupId = gid)) })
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
        TelegramTopBar(title = "Новая группа", onBack = { go(ChatNav.List) })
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
        TelegramTopBar(title = "Кому написать", onBack = { go(ChatNav.List) })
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
