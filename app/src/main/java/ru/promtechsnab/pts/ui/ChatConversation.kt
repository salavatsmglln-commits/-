package ru.promtechsnab.pts.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.promtechsnab.pts.data.ChatMessage
import ru.promtechsnab.pts.data.User
import ru.promtechsnab.pts.data.canDeleteChatMessagePublic
import ru.promtechsnab.pts.data.chatDisplayState
import ru.promtechsnab.pts.data.chatExcerpt
import ru.promtechsnab.pts.data.chatFileKind
import ru.promtechsnab.pts.data.chatMedia
import ru.promtechsnab.pts.data.chatMessages
import ru.promtechsnab.pts.data.chatScopeKey
import ru.promtechsnab.pts.data.clearChat
import ru.promtechsnab.pts.data.deleteDm
import ru.promtechsnab.pts.data.deleteMessages
import ru.promtechsnab.pts.data.isChatMuted
import ru.promtechsnab.pts.data.pinnedChats
import ru.promtechsnab.pts.data.sendMessage
import ru.promtechsnab.pts.data.setChatMessagePinned
import ru.promtechsnab.pts.data.setChatMuted
import ru.promtechsnab.pts.data.toggleChatPin
import ru.promtechsnab.pts.data.toggleChatReaction
import ru.promtechsnab.pts.data.toggleFavorite
import ru.promtechsnab.pts.util.FilesUtil
import ru.promtechsnab.pts.util.Fmt
import ru.promtechsnab.pts.vm.AppVm
import java.io.File
import java.nio.ByteOrder
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max

// ==================== Переписка ====================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ConversationScreen(
    vm: AppVm,
    peerId: Long,
    groupId: Long,
    listTab: Int,
    tick: Long,
    back: () -> Unit,
    go: (ChatNav) -> Unit,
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
    val muted = rememberLoaded(vm.revision, tick, peerId, groupId) { vm.repo.isChatMuted(user.id, peerId, groupId) } ?: false
    val extras = rememberLoaded(vm.revision, tick, peerId, groupId) { vm.repo.chatDisplayState(user.id, peerId, groupId) }
    val pinnedChats = rememberLoaded(vm.revision, tick) { vm.repo.pinnedChats(user.id) } ?: emptySet()
    val scopeKey = vm.repo.chatScopeKey(peerId, groupId)
    val swipePx = with(androidx.compose.ui.platform.LocalDensity.current) { 80.dp.toPx() }
    val flags = remember(messages) { groupFlags(messages) }

    var reply by remember { mutableStateOf<ChatMessage?>(null) }
    var text by remember { mutableStateOf("") }
    var attach by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var emojiOpen by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmDeleteChat by remember { mutableStateOf(false) }
    var msgMenu by remember { mutableStateOf<ChatMessage?>(null) }
    val listState = rememberLazyListState()
    val chatScope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        attach = (attach + it).take(12)
    }

    // Голосовые сообщения
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recFile by remember { mutableStateOf<File?>(null) }
    var recStart by remember { mutableLongStateOf(0L) }
    var recElapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(recorder) {
        while (recorder != null) {
            recElapsed = System.currentTimeMillis() - recStart
            delay(200)
        }
    }
    val audioPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording(ctx) { rec, f -> recorder = rec; recFile = f; recStart = System.currentTimeMillis() }
        else vm.notify("Нет разрешения на запись аудио.")
    }
    DisposableEffect(Unit) {
        onDispose { recorder?.let { try { it.stop(); it.release() } catch (_: Exception) {} } }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size)
    }

    val title = when {
        group != null -> group.name
        peer != null -> peer.fullName
        else -> "Общий чат"
    }
    val presence = peer?.let { presenceLabel(it) } ?: ("Статус неизвестен" to false)
    val subtitle = when {
        group != null -> "Группа · ${group.memberIds.size} участников"
        peer != null -> presence.first
        else -> "Сообщения всего цеха"
    }
    val subtitleOnline = peer != null && presence.second

    Column(
        Modifier.fillMaxSize().background(pts.chatBg).imePadding()
            .swipeObserver(swipePx, onRight = { back() }),
    ) {
        // Шапка комнаты — ms-room-head + ms-contact-pill
        Row(
            Modifier.fillMaxWidth().background(pts.chatPane).padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = back, modifier = Modifier.size(40.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText)
            }
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(32.dp)).background(pts.chatList)
                    .border(1.dp, pts.border, RoundedCornerShape(32.dp))
                    .clickable(enabled = groupId > 0) { if (groupId > 0) go(ChatNav.GroupInfo(groupId, listTab)) }
                    .padding(start = 4.dp, end = 11.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    when {
                        group != null -> AvatarName(group.name, group.id, group.avatar, 36)
                        peer != null -> Avatar(peer, 36)
                        else -> Box(
                            Modifier.size(36.dp).clip(CircleShape).background(pts.accent),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Default.Group, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    }
                    if (subtitleOnline) {
                        Box(
                            Modifier.align(Alignment.BottomEnd).size(11.dp).clip(CircleShape)
                                .background(Color(0xFF38D078)).border(2.dp, pts.chatList, CircleShape),
                        )
                    }
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pts.chatText,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subtitle, fontSize = 11.sp,
                        color = if (subtitleOnline) Color(0xFF65DC98) else pts.subtext,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = { vm.act { vm.repo.setChatMuted(user.id, peerId, groupId, !muted) } }) {
                Icon(Icons.Default.VolumeOff, "Без звука", tint = if (muted) pts.accent else pts.subtext)
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Default.MoreVert, "Ещё", tint = pts.chatText)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = pts.chatPane) {
                    if (groupId > 0) DropdownMenuItem(
                        text = { Text("О группе", color = pts.chatText) },
                        onClick = { menu = false; go(ChatNav.GroupInfo(groupId, listTab)) },
                    )
                    DropdownMenuItem(
                        text = { Text(if (scopeKey in pinnedChats) "Открепить чат" else "Закрепить чат", color = pts.chatText) },
                        onClick = { menu = false; vm.act { vm.repo.toggleChatPin(user.id, peerId, groupId) } },
                    )
                    DropdownMenuItem(
                        text = { Text("Очистить историю", color = pts.chatText) },
                        onClick = { menu = false; confirmClear = true },
                    )
                    if (peerId > 0) DropdownMenuItem(
                        text = { Text("Удалить чат", color = DangerRed) },
                        onClick = { menu = false; confirmDeleteChat = true },
                    )
                    if (peerId > 0) DropdownMenuItem(
                        text = { Text("Файлы чата", color = pts.chatText) },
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

        val pinned = extras?.pinnedMessage
        if (pinned != null) {
            Row(
                Modifier.fillMaxWidth().background(pts.chatPane).clickable {
                    val index = messages.indexOfFirst { it.id == pinned.id }
                    if (index >= 0) chatScope.launch { listState.animateScrollToItem(index) }
                    else vm.notify("Закреплённое сообщение находится вне загруженной истории.")
                }.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.PushPin, null, tint = pts.accent, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Закреплённое сообщение", color = pts.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        vm.repo.chatExcerpt(pinned), color = pts.chatText, fontSize = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = {
                    vm.actMsg { vm.repo.setChatMessagePinned(user, pinned.id, false, peerId, groupId) }
                }) {
                    Icon(Icons.Default.Close, "Открепить", tint = pts.subtext)
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp),
        ) {
            items(messages.size, key = { messages[it].id }) { index ->
                val m = messages[index]
                val day = m.createdAt.take(10)
                if (index == 0 || messages[index - 1].createdAt.take(10) != day) {
                    ChatDayLabel(day)
                }
                val f = flags.getOrElse(index) { MsgFlags(false, true) }
                val sender = if (m.userId == user.id) user else peer
                MessageRow(
                    vm = vm,
                    m = m,
                    me = user,
                    sender = sender,
                    showAuthor = peerId == 0L && f.showAuthor,
                    continued = f.continued,
                    ending = f.ending,
                    colorShift = bubbleShift(index, messages.size),
                    readState = if (m.userId == user.id && extras != null) when {
                        peerId > 0 -> extras.peerReadId >= m.id
                        groupId > 0 -> m.id in extras.groupReadIds
                        else -> null
                    } else null,
                    onClick = { msgMenu = m },
                    onProfile = { sender?.let { go(ChatNav.Conv(peerId = it.id, tab = CHAT_TAB_PERSONAL)) } },
                )
            }
            item { SpacerH(8) }
        }

        // Панель эмодзи — ms-emoji из веб-версии
        if (emojiOpen) {
            EmojiPanel(
                onPick = { mark -> text = (text + mark).take(2000) },
                onClose = { emojiOpen = false },
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        // Цитата — ms-reply-bar
        reply?.let { r ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp)
                    .clip(RoundedCornerShape(16.dp)).background(pts.card)
                    .border(1.dp, pts.border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(3.dp).height(28.dp).clip(RoundedCornerShape(2.dp)).background(pts.accent))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Ответ для ${r.senderName}", color = pts.accent, fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1,
                    )
                    Text(
                        r.replyPreview.ifEmpty { vm.repo.chatExcerpt(r) }, color = pts.chatText,
                        fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    Icons.Default.Close, "Снять ответ", tint = pts.subtext,
                    modifier = Modifier.size(18.dp).clickable { reply = null },
                )
            }
        }

        // Прикреплённые файлы — ms-attach-strip
        if (attach.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                attach.forEachIndexed { index, uri ->
                    Row(
                        Modifier.clip(RoundedCornerShape(13.dp)).background(pts.chatPane)
                            .padding(start = 9.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            fileLabel(ctx, uri), color = pts.chatText, fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 150.dp),
                        )
                        Icon(
                            Icons.Default.Close, "Убрать", tint = pts.subtext,
                            modifier = Modifier.size(15.dp).clickable {
                                attach = attach.filterIndexed { i, _ -> i != index }
                            },
                        )
                    }
                }
            }
        }

        // Запись голосового — ms-record-bar
        if (recorder != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp)
                    .clip(RoundedCornerShape(16.dp)).background(pts.card)
                    .border(1.dp, pts.border, RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFFF6B82)))
                Spacer(Modifier.width(7.dp))
                Text(
                    "%d:%02d".format(recElapsed / 1000 / 60, recElapsed / 1000 % 60),
                    color = Color(0xFFFF9CA8), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Голосовое сообщение", color = pts.chatText, fontSize = 12.sp,
                    modifier = Modifier.weight(1f), maxLines = 1,
                )
                TextButton(onClick = {
                    recorder?.let { try { it.stop(); it.release() } catch (_: Exception) {} }
                    recFile?.delete()
                    recorder = null
                    recFile = null
                }) { Text("Отмена", color = pts.subtext, fontSize = 12.sp) }
                TextButton(onClick = {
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
                }) { Text("Отправить", color = pts.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
        } else {
            // Строка ввода — ms-compose-bar
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(32.dp)).background(pts.chatPane)
                        .border(1.dp, pts.border, RoundedCornerShape(32.dp))
                        .padding(4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    IconButton(onClick = { emojiOpen = !emojiOpen }, modifier = Modifier.size(33.dp)) {
                        Icon(
                            Icons.Default.EmojiEmotions, "Эмодзи",
                            tint = if (emojiOpen) pts.accent else pts.subtext,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Box(Modifier.weight(1f).padding(horizontal = 3.dp, vertical = 8.dp)) {
                        if (text.isEmpty()) Text("Сообщение", color = pts.subtext, fontSize = 16.sp)
                        BasicTextField(
                            value = text,
                            onValueChange = { text = it.take(2000) },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = pts.chatText, fontSize = 16.sp),
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    IconButton(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.size(38.dp)) {
                        Icon(
                            Icons.Default.AttachFile, "Прикрепить файлы", tint = pts.subtext,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    val hasPayload = text.isNotBlank() || attach.isNotEmpty()
                    if (hasPayload) {
                        IconButton(
                            onClick = {
                                val t = text
                                val f = attach
                                val r = reply?.id ?: 0
                                text = ""
                                attach = emptyList()
                                reply = null
                                emojiOpen = false
                                vm.actMsg {
                                    val saved = FilesUtil.saveUploads(ctx, f)
                                    vm.repo.sendMessage(user, t, peerId, groupId, r, "message", 0, saved)
                                }
                            },
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(pts.accent),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send, "Отправить",
                                tint = inkOn(pts.accent), modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
                                    PackageManager.PERMISSION_GRANTED
                                ) {
                                    startRecording(ctx) { rec, f ->
                                        recorder = rec
                                        recFile = f
                                        recStart = System.currentTimeMillis()
                                    }
                                } else {
                                    audioPerm.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(pts.accent),
                        ) {
                            Icon(
                                Icons.Default.Mic, "Голосовое сообщение",
                                tint = inkOn(pts.accent), modifier = Modifier.size(20.dp),
                            )
                        }
                    }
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
                            Text(
                                emoji, fontSize = 23.sp,
                                modifier = Modifier.clickable {
                                    vm.actMsg { vm.repo.toggleChatReaction(user, m.id, emoji, peerId, groupId) }
                                    msgMenu = null
                                }.padding(4.dp),
                            )
                        }
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (m.pinned) "📌 Открепить сообщение" else "📌 Закрепить сообщение",
                                color = pts.chatText,
                            )
                        },
                        onClick = {
                            vm.actMsg { vm.repo.setChatMessagePinned(user, m.id, !m.pinned, peerId, groupId) }
                            msgMenu = null
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("↩ Ответить", color = pts.chatText) },
                        onClick = { reply = m; msgMenu = null },
                    )
                    DropdownMenuItem(
                        text = { Text(if (m.favorite) "★ Убрать из избранного" else "☆ В избранное", color = pts.chatText) },
                        onClick = { vm.act { vm.repo.toggleFavorite(user, m.id) }; msgMenu = null },
                    )
                    if (m.text.isNotEmpty()) DropdownMenuItem(
                        text = { Text("⧉ Копировать текст", color = pts.chatText) },
                        onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("pts", m.text))
                            msgMenu = null
                        },
                    )
                    if (canDelete) DropdownMenuItem(
                        text = { Text("🗑 Удалить", color = DangerRed) },
                        onClick = {
                            vm.actMsg { vm.repo.deleteMessages(user, listOf(m.id), peerId, groupId) }
                            msgMenu = null
                        },
                    )
                }
            },
            confirmButton = { OutlineBtn("Закрыть", { msgMenu = null }) },
        )
    }
    if (confirmClear) ConfirmDialog(
        "Очистить историю", "Удалить все сообщения этого чата?", "Очистить", true,
        { vm.actMsg { vm.repo.clearChat(user, peerId, groupId) }; confirmClear = false },
        { confirmClear = false },
    )
    if (confirmDeleteChat) ConfirmDialog(
        "Удалить чат", "Удалить переписку для всех участников?", "Удалить", true,
        { vm.actMsg { vm.repo.deleteDm(user, peerId, true) }; confirmDeleteChat = false; back() },
        { confirmDeleteChat = false },
    )
}

private fun fileLabel(ctx: Context, uri: Uri): String {
    val name = try {
        ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
        }
    } catch (_: Exception) {
        null
    }
    return name ?: "Файл"
}

/** Признаки склейки сообщений подряд: continued / ending / показывать имя. */
data class MsgFlags(val continued: Boolean, val ending: Boolean, val showAuthor: Boolean = true)

fun groupFlags(messages: List<ChatMessage>): List<MsgFlags> {
    fun sameAuthor(a: ChatMessage, b: ChatMessage): Boolean {
        if (a.userId != b.userId) return false
        val da = Fmt.parseDt(a.createdAt) ?: return false
        val db = Fmt.parseDt(b.createdAt) ?: return false
        if (da.toLocalDate() != db.toLocalDate()) return false
        return abs(Duration.between(da, db).toMillis()) < 300_000L
    }
    return messages.indices.map { i ->
        val m = messages[i]
        val prev = messages.getOrNull(i - 1)
        val next = messages.getOrNull(i + 1)
        val continued = prev != null && sameAuthor(prev, m)
        val ending = next == null || !sameAuthor(m, next)
        MsgFlags(continued = continued, ending = ending, showAuthor = !continued)
    }
}

/** Градиент исходящих пузырей: старые темнее, как --bubble-color в веб-версии. */
private fun bubbleShift(index: Int, count: Int): Float {
    if (count <= 1) return 0f
    val span = max(1, minOf(14, count - 1))
    val balance = ((count - 1 - index) * 100.0 / span).coerceIn(0.0, 100.0)
    return (balance / 100.0).toFloat()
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
                else -> date.format(
                    DateTimeFormatter.ofPattern(
                        if (date.year == LocalDate.now().year) "d MMMM" else "d MMMM yyyy",
                        Locale("ru"),
                    ),
                )
            }
        } catch (_: Exception) {
            day
        }
    }
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(
            title, color = pts.chatText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(13.dp)).background(pts.chatPane.copy(alpha = 0.9f))
                .padding(horizontal = 11.dp, vertical = 3.dp),
        )
    }
}

private fun bubbleShape(mine: Boolean, continued: Boolean) = RoundedCornerShape(
    topStart = if (!mine && continued) 7.dp else 17.dp,
    topEnd = if (mine && continued) 7.dp else 17.dp,
    bottomEnd = if (mine) 7.dp else 17.dp,
    bottomStart = if (mine) 17.dp else 7.dp,
)

/**
 * Строка сообщения: аватар показывается только на последнем сообщении серии,
 * имя — только на первом; место под аватар зарезервировано всегда,
 * поэтому текст не смещается.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(
    vm: AppVm,
    m: ChatMessage,
    me: User,
    sender: User?,
    showAuthor: Boolean,
    continued: Boolean,
    ending: Boolean,
    colorShift: Float,
    readState: Boolean?,
    onClick: () -> Unit,
    onProfile: () -> Unit,
) {
    val pts = LocalPts.current
    val ctx = LocalContext.current
    val mine = m.userId == me.id
    val incomingBg = pts.chatIncoming
    val outgoingBg = lerp(pts.chatOutFrom, pts.chatOutTo, 1f - colorShift)
    val textColor = if (mine) pts.chatOutText else pts.chatText
    val chatPeerId = if (mine) (m.recipientId ?: 0L) else (m.userId ?: 0L)
    val chatGroupId = m.groupId ?: 0L

    Row(
        Modifier.fillMaxWidth().padding(top = if (continued) 1.dp else 6.dp, bottom = 1.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!mine) AvatarSlot(sender, ending, onProfile)
        Column(
            Modifier
                .widthIn(max = 300.dp)
                .clip(bubbleShape(mine, continued))
                .background(if (mine) outgoingBg else incomingBg)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onClick,
                    onDoubleClick = {
                        vm.actMsg { vm.repo.toggleChatReaction(me, m.id, "👍", chatPeerId, chatGroupId) }
                    },
                )
                .padding(horizontal = 9.dp, vertical = 6.dp),
        ) {
            if (!mine && showAuthor) {
                Text(
                    m.senderName, color = Color(0xFF7DC9FF), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            if (m.replyPreview.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 4.dp).clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.18f)),
                ) {
                    Box(Modifier.width(3.dp).height(28.dp).background(Color(0xFF7CC5F6)))
                    Text(
                        m.replyPreview, color = textColor.copy(alpha = 0.9f), fontSize = 12.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                    )
                }
            }
            m.files.forEach { f ->
                when (vm.repo.chatFileKind(f.fileName, m.kind)) {
                    "photo", "gif" -> AsyncImage(
                        model = File(FilesUtil.uploadsDir(ctx), f.fileName),
                        contentDescription = f.origName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp).padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { FilesUtil.openFile(ctx, f.fileName, f.origName) },
                    )
                    "voice", "audio" -> VoicePlayer(f.fileName, m.durationMs, textColor, pts.accent)
                    else -> Row(
                        Modifier.padding(vertical = 3.dp).clip(RoundedCornerShape(11.dp))
                            .background(Color.Black.copy(alpha = 0.18f))
                            .clickable { FilesUtil.openFile(ctx, f.fileName, f.origName) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.AttachFile, null, tint = textColor, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            f.origName, color = textColor, fontSize = 13.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (m.text.isNotEmpty()) {
                Text(m.text, color = textColor, fontSize = 14.sp, lineHeight = 19.sp)
            }
            if (m.reactions.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 5.dp)) {
                    m.reactions.forEach { reaction ->
                        Text(
                            "${reaction.emoji} ${reaction.count}", fontSize = 12.sp, color = textColor,
                            modifier = Modifier.clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (reaction.emoji == m.myReaction) pts.accent.copy(alpha = .5f)
                                    else Color.Black.copy(alpha = .18f),
                                )
                                .clickable {
                                    vm.actMsg {
                                        vm.repo.toggleChatReaction(me, m.id, reaction.emoji, chatPeerId, chatGroupId)
                                    }
                                }
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.align(Alignment.End).padding(top = 2.dp),
            ) {
                if (m.favorite) Icon(Icons.Default.Star, null, tint = StatusWork, modifier = Modifier.size(12.dp))
                Text(
                    m.createdAt.takeLast(5), color = textColor.copy(alpha = 0.66f),
                    fontSize = 10.sp, modifier = Modifier.padding(start = 6.dp),
                )
                if (readState != null) {
                    Spacer(Modifier.width(3.dp))
                    Icon(
                        if (readState) Icons.Default.DoneAll else Icons.Default.Check,
                        if (readState) "Прочитано" else "Отправлено",
                        tint = textColor.copy(alpha = .8f), modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
        if (mine) AvatarSlot(me, ending, null)
    }
}

/** Место под аватар: заполняется только на последнем сообщении серии. */
@Composable
private fun AvatarSlot(user: User?, visible: Boolean, onProfile: (() -> Unit)?) {
    Box(Modifier.width(38.dp).padding(end = 6.dp), contentAlignment = Alignment.TopCenter) {
        if (visible && user != null) {
            Box(Modifier.clip(CircleShape).clickable(enabled = onProfile != null) { onProfile?.invoke() }) {
                Avatar(user, 32)
            }
        }
    }
}

private fun startRecording(ctx: Context, done: (MediaRecorder, File) -> Unit) {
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
                    buffer.position(info.offset)
                    buffer.limit(info.offset + info.size)
                    buffer.order(ByteOrder.nativeOrder())
                    val shorts = buffer.asShortBuffer()
                    var peak = 0f
                    while (shorts.hasRemaining()) peak = maxOf(peak, abs(shorts.get().toInt()) / 32768f)
                    val bin = ((info.presentationTimeUs.coerceAtLeast(0) * peaks.size) / duration)
                        .toInt().coerceIn(0, peaks.lastIndex)
                    peaks[bin] = maxOf(peaks[bin], peak)
                }
                decoder.releaseOutputBuffer(out, false)
                outputDone = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            } else {
                idle++
            }
        }
        val peak = peaks.maxOrNull()?.takeIf { it > 0f } ?: 1f
        return peaks.map { (it / peak).coerceIn(.08f, 1f) }
    } catch (_: Exception) {
        return emptyList()
    } finally {
        try { codec?.stop() } catch (_: Exception) {}
        try { codec?.release() } catch (_: Exception) {}
        extractor.release()
    }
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
    DisposableEffect(fileName) {
        onDispose { player.value?.release(); player.value = null }
    }
    LaunchedEffect(playing) {
        while (playing) {
            val p = player.value
            if (p != null) progress = try {
                p.currentPosition.toFloat() / p.duration.coerceAtLeast(1)
            } catch (_: Exception) {
                0f
            }
            delay(100)
        }
    }
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = {
                if (playing) {
                    player.value?.pause()
                    playing = false
                } else {
                    try {
                        if (player.value == null) player.value = MediaPlayer().apply {
                            setDataSource(file.absolutePath)
                            prepare()
                            setOnCompletionListener { playing = false; progress = 0f; it.seekTo(0) }
                        }
                        player.value?.start()
                        playing = true
                    } catch (_: Exception) {
                        playing = false
                    }
                }
            },
            modifier = Modifier.size(34.dp).clip(CircleShape).background(accent),
        ) {
            Icon(
                if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                if (playing) "Пауза" else "Воспроизвести",
                tint = Color.White, modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            if (peaks.isNotEmpty()) {
                Canvas(
                    Modifier.fillMaxWidth().height(25.dp).pointerInput(fileName) {
                        detectTapGestures { pos ->
                            val fraction = (pos.x / size.width).coerceIn(0f, 1f)
                            player.value?.let { p ->
                                try {
                                    p.seekTo((p.duration * fraction).toInt())
                                    progress = fraction
                                } catch (_: Exception) {
                                }
                            }
                        }
                    },
                ) {
                    val step = size.width / peaks.size
                    peaks.forEachIndexed { i, v ->
                        val h = (v * size.height).coerceAtLeast(3.dp.toPx())
                        drawLine(
                            if (i.toFloat() / peaks.size < progress) accent else textColor.copy(alpha = .5f),
                            androidx.compose.ui.geometry.Offset(step * (i + .5f), (size.height - h) / 2),
                            androidx.compose.ui.geometry.Offset(step * (i + .5f), (size.height + h) / 2),
                            strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round,
                        )
                    }
                }
            } else {
                Text("Аудиозапись", color = textColor, fontSize = 12.sp)
            }
            val seconds = (durationMs / 1000).coerceAtLeast(0)
            Text(
                "%d:%02d".format(seconds / 60, seconds % 60),
                color = textColor.copy(alpha = .7f), fontSize = 11.sp,
            )
        }
    }
}
