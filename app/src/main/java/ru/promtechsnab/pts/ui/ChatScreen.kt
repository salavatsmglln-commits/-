package ru.promtechsnab.pts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.promtechsnab.pts.data.ChatGroup
import ru.promtechsnab.pts.data.ChatPeer
import ru.promtechsnab.pts.data.User
import ru.promtechsnab.pts.data.chatExcerpt
import ru.promtechsnab.pts.data.chatPeers
import ru.promtechsnab.pts.data.chatUnread
import ru.promtechsnab.pts.data.deleteFavorites
import ru.promtechsnab.pts.data.favorites
import ru.promtechsnab.pts.data.generalLastMessage
import ru.promtechsnab.pts.data.groupSummaries
import ru.promtechsnab.pts.data.pinnedChats
import ru.promtechsnab.pts.util.FilesUtil
import ru.promtechsnab.pts.util.Fmt
import ru.promtechsnab.pts.vm.AppVm
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Вкладки мессенджера — .ms-switch из веб-версии: Группы / Личные / Избранное. */
const val CHAT_TAB_GROUPS = 0
const val CHAT_TAB_PERSONAL = 1
const val CHAT_TAB_FAVORITES = 2

/** Навигация мессенджера. */
sealed class ChatNav {
    data class List(val tab: Int = CHAT_TAB_GROUPS) : ChatNav()
    data class Conv(val peerId: Long = 0, val groupId: Long = 0, val tab: Int = CHAT_TAB_GROUPS) : ChatNav()
    data class GroupInfo(val gid: Long, val tab: Int = CHAT_TAB_GROUPS) : ChatNav()
    data class NewGroup(val tab: Int = CHAT_TAB_GROUPS) : ChatNav()
    data class NewChat(val tab: Int = CHAT_TAB_PERSONAL) : ChatNav()
}

@Composable
fun ChatRoot(vm: AppVm) {
    vm.user ?: return
    var nav by remember { mutableStateOf<ChatNav>(ChatNav.List(CHAT_TAB_GROUPS)) }
    LaunchedEffect(Unit) {
        if (chatTargetPeer > 0) {
            nav = ChatNav.Conv(peerId = chatTargetPeer, tab = CHAT_TAB_PERSONAL)
            chatTargetPeer = 0
        }
    }
    var tick by remember { mutableLongStateOf(0L) }
    val pollSeconds = rememberLoaded(vm.revision) { vm.repo.settings().chatPollSeconds } ?: 3.0
    LaunchedEffect(pollSeconds) {
        while (true) {
            delay((pollSeconds * 1000).toLong().coerceIn(2000, 30000))
            tick++
        }
    }
    when (val n = nav) {
        is ChatNav.List -> ChatListScreen(vm, n.tab, tick, go = { nav = it }, close = { vm.chatOpen = false })
        is ChatNav.Conv -> ConversationScreen(
            vm, n.peerId, n.groupId, n.tab, tick,
            back = { nav = ChatNav.List(n.tab) },
            go = { nav = it },
        )
        is ChatNav.GroupInfo -> GroupInfoScreen(vm, n.gid, n.tab) { nav = it }
        is ChatNav.NewGroup -> NewGroupScreen(vm, n.tab) { nav = it }
        is ChatNav.NewChat -> NewChatScreen(vm, n.tab) { nav = it }
    }
}

/**
 * Наблюдатель свайпа без перехвата жеста: прокрутка, пейджер и шторка меню
 * продолжают работать, а мы только измеряем смещение.
 */
fun Modifier.swipeObserver(
    thresholdPx: Float,
    edgeStartPx: Float = 0f,
    pageProvider: (() -> Int)? = null,
    onLeft: (() -> Unit)? = null,
    onRight: ((Int) -> Unit)? = null,
): Modifier = this.pointerInput(thresholdPx, edgeStartPx) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val startX = down.position.x
        val startY = down.position.y
        val pageAtStart = pageProvider?.invoke() ?: 0
        var dx = 0f
        var dy = 0f
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id }
            if (change != null) {
                dx = change.position.x - startX
                dy = change.position.y - startY
            }
            if (event.changes.none { it.pressed }) break
        }
        if (kotlin.math.abs(dx) > thresholdPx && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.4f) {
            if (dx < 0) {
                onLeft?.invoke()
            } else if (startX <= edgeStartPx || edgeStartPx <= 0f) {
                onRight?.invoke(pageAtStart)
            }
        }
    }
}

// ==================== Список чатов: Группы / Личные / Избранное ====================

private data class ChatListItem(
    val key: String, val title: String, val subtitle: String, val time: String,
    val unread: Int, val muted: Boolean,
    val peer: ChatPeer? = null, val group: ChatGroup? = null,
)

private fun chatTimeKey(value: String): LocalDateTime = Fmt.parseDt(value) ?: LocalDateTime.MIN

private fun ChatListItem.matches(query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return title.contains(q, true) || subtitle.contains(q, true)
}

@Composable
fun ChatListScreen(
    vm: AppVm,
    tab: Int,
    tick: Long,
    go: (ChatNav) -> Unit,
    close: () -> Unit,
) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = tab.coerceIn(0, 2)) { 3 }
    val density = LocalDensity.current
    val edgePx = with(density) { 24.dp.toPx() }
    val swipePx = with(density) { 80.dp.toPx() }

    val unread = rememberLoaded(vm.revision, tick) { vm.repo.chatUnread(user.id) }
    val general = rememberLoaded(vm.revision, tick) { vm.repo.generalLastMessage() }
    val groups = rememberLoaded(vm.revision, tick) { vm.repo.groupSummaries(user.id) } ?: emptyList()
    val peers = rememberLoaded(vm.revision, tick) { vm.repo.chatPeers(user.id) } ?: emptyList()
    val pins = rememberLoaded(vm.revision, tick) { vm.repo.pinnedChats(user.id) } ?: emptySet()
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }

    val groupRows = remember(general, groups, pins, query, unread, vm.revision, tick) {
        buildList {
            add(
                ChatListItem(
                    "general", "Общий чат",
                    general?.let { vm.repo.chatExcerpt(it) } ?: "Сообщения всего цеха",
                    general?.createdAt ?: "", unread?.general ?: 0, false,
                ),
            )
            groups.forEach { g ->
                add(
                    ChatListItem(
                        "group:${g.id}", g.name,
                        g.lastMessage?.let { "${it.senderName}: ${vm.repo.chatExcerpt(it)}" }
                            ?: "Группа · ${g.memberIds.size} участников",
                        g.lastMessage?.createdAt ?: "", g.unread, g.muted, group = g,
                    ),
                )
            }
        }.filter { it.matches(query) }
            .sortedWith(compareByDescending<ChatListItem> { it.key in pins }.thenByDescending { chatTimeKey(it.time) })
    }
    val peerRows = remember(peers, pins, query, vm.revision, tick) {
        peers.map { p ->
            ChatListItem(
                "dm:${p.user.id}", p.user.fullName,
                p.lastMessage?.let { vm.repo.chatExcerpt(it) } ?: presenceLabel(p.user).first,
                p.lastMessage?.createdAt ?: "", p.unread, p.muted, peer = p,
            )
        }.filter { it.matches(query) }
            .sortedWith(compareByDescending<ChatListItem> { it.key in pins }.thenByDescending { chatTimeKey(it.time) })
    }

    val titles = listOf("Группы", "Личные", "Избранное")

    Column(Modifier.fillMaxSize().background(Tg.listBg)) {
        // Заголовок списка чатов в Telegram-стиле.
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { close() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText, modifier = Modifier.size(21.dp)) }
            Text(
                "Соединение", color = Tg.text,
                fontSize = 20.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable {
                    searchOpen = !searchOpen
                    if (!searchOpen) query = ""
                },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Search, "Поиск",
                    tint = if (searchOpen) pts.accent else pts.chatText, modifier = Modifier.size(21.dp),
                )
            }
            Box {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).clickable { menuOpen = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.MoreVert, "Меню", tint = pts.chatText, modifier = Modifier.size(21.dp)) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = pts.card) {
                    DropdownMenuItem(
                        text = { Text("Открыть общий чат", color = pts.chatText) },
                        onClick = { menuOpen = false; go(ChatNav.Conv(tab = CHAT_TAB_GROUPS)) },
                    )
                    DropdownMenuItem(
                        text = { Text("Создать группу", color = pts.chatText) },
                        onClick = { menuOpen = false; go(ChatNav.NewGroup(CHAT_TAB_GROUPS)) },
                    )
                    DropdownMenuItem(
                        text = { Text("Новый личный чат", color = pts.chatText) },
                        onClick = { menuOpen = false; go(ChatNav.NewChat(CHAT_TAB_PERSONAL)) },
                    )
                    DropdownMenuItem(
                        text = { Text("Вернуться в приложение", color = pts.chatText) },
                        onClick = { menuOpen = false; close() },
                    )
                }
            }
        }

        // ---------- .ms-switch ----------
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 3.dp, bottom = 8.dp)
                .clip(RoundedCornerShape(30.dp)).background(pts.chatControls)
                .border(1.dp, LineColor, RoundedCornerShape(30.dp)).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SwitchPill(
                "Группы", pager.currentPage == CHAT_TAB_GROUPS,
                unread?.let { u -> u.general + u.groups.values.sum() } ?: 0,
                Modifier.weight(1f),
            ) { scope.launch { pager.animateScrollToPage(CHAT_TAB_GROUPS) } }
            SwitchPill(
                "Личные", pager.currentPage == CHAT_TAB_PERSONAL,
                unread?.dm?.values?.sum() ?: 0,
                Modifier.weight(1f),
            ) { scope.launch { pager.animateScrollToPage(CHAT_TAB_PERSONAL) } }
            SwitchPill("Избранное", pager.currentPage == CHAT_TAB_FAVORITES, 0, Modifier.weight(1f)) {
                scope.launch { pager.animateScrollToPage(CHAT_TAB_FAVORITES) }
            }
        }

        // ---------- .ms-list-search (открывается иконкой) ----------
        if (searchOpen) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            Row(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(30.dp)).background(pts.chatControls)
                    .border(1.dp, LineColor, RoundedCornerShape(30.dp))
                    .padding(start = 12.dp, end = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, tint = pts.subtext, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f).padding(vertical = 9.dp)) {
                    if (query.isEmpty()) Text("Чаты и сообщения", color = pts.subtext, fontSize = 16.sp)
                    BasicTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(color = pts.chatText, fontSize = 16.sp),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                Box(
                    Modifier.size(33.dp).clip(CircleShape).clickable {
                        query = ""
                        searchOpen = false
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Close, "Закрыть поиск", tint = pts.subtext, modifier = Modifier.size(17.dp)) }
            }
        }

        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth()
                .swipeObserver(
                    swipePx,
                    edgeStartPx = edgePx,
                    pageProvider = { pager.currentPage },
                    onRight = { page -> if (page == CHAT_TAB_GROUPS) close() },
                ),
        ) { page ->
            when (page) {
                CHAT_TAB_GROUPS -> DirectoryList(
                    rows = groupRows,
                    emptyText = if (query.isBlank()) "Пока нет групп" else "Ничего не найдено",
                    pins = pins,
                ) { row ->
                    go(
                        when {
                            row.peer != null -> ChatNav.Conv(peerId = row.peer.user.id, tab = CHAT_TAB_PERSONAL)
                            row.group != null -> ChatNav.Conv(groupId = row.group.id, tab = CHAT_TAB_GROUPS)
                            else -> ChatNav.Conv(tab = CHAT_TAB_GROUPS)
                        },
                    )
                }
                CHAT_TAB_PERSONAL -> DirectoryList(
                    rows = peerRows,
                    emptyText = if (query.isBlank()) "Пока нет личных переписок" else "Ничего не найдено",
                    pins = pins,
                ) { row ->
                    go(
                        if (row.peer != null) ChatNav.Conv(peerId = row.peer.user.id, tab = CHAT_TAB_PERSONAL)
                        else ChatNav.Conv(tab = CHAT_TAB_PERSONAL),
                    )
                }
                else -> FavoritesPage(vm, query)
            }
        }
        TgBottomBar(active = TG_TAB_CHATS) { selected ->
            when (selected) {
                TG_TAB_CHATS -> Unit
                TG_TAB_CONTACTS -> { close(); vm.goSection("employees") }
                TG_TAB_SETTINGS -> { close(); vm.goSection("settings") }
                TG_TAB_PROFILE -> { close(); vm.goSection("profile") }
            }
        }
    }
}

@Composable
private fun DirectoryList(
    rows: List<ChatListItem>,
    emptyText: String,
    pins: Set<String>,
    onClick: (ChatListItem) -> Unit,
) {
    val pts = LocalPts.current
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
        if (rows.isEmpty()) {
            item {
                Text(emptyText, color = pts.subtext, fontSize = 14.sp, modifier = Modifier.padding(24.dp))
            }
        }
        items(rows, key = { it.key }) { row ->
            DirRow(
                title = row.title, preview = row.subtitle, time = row.time,
                unread = row.unread, online = row.peer?.let { presenceLabel(it.user).second } ?: false,
                pinned = row.key in pins, muted = row.muted,
                avatar = {
                    when {
                        row.peer != null -> Avatar(row.peer.user, 48)
                        row.group != null -> AvatarName(row.group.name, row.group.id, row.group.avatar, 48)
                        else -> Box(
                            Modifier.size(48.dp).clip(CircleShape)
                                .background(Brush.linearGradient(listOf(pts.menuFrom, pts.menuTo))),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Default.Group, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
                    }
                },
            ) { onClick(row) }
        }
    }
}

/** .ms-dir-row — строка списка чатов. */
@Composable
private fun DirRow(
    title: String,
    preview: String,
    time: String,
    unread: Int,
    online: Boolean,
    pinned: Boolean,
    muted: Boolean,
    avatar: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val pts = LocalPts.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 69.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            avatar()
            if (online) {
                Box(
                    Modifier.align(Alignment.BottomEnd).size(13.dp).clip(CircleShape)
                        .background(Color(0xFF38D078)).border(2.dp, pts.card, CircleShape),
                )
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title, color = pts.chatText, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.weight(1f))
                if (pinned) {
                    Icon(
                        Icons.Default.PushPin, "Закреплён", tint = pts.subtext,
                        modifier = Modifier.size(13.dp).padding(end = 3.dp),
                    )
                }
                if (muted) {
                    Icon(
                        Icons.Default.VolumeOff, "Без звука", tint = Color(0xFF72808D),
                        modifier = Modifier.size(14.dp).padding(end = 3.dp),
                    )
                }
                if (time.isNotBlank()) {
                    Text(time.takeLast(5), color = pts.subtext, fontSize = 13.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                Text(
                    preview, color = pts.subtext, fontSize = 13.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                if (unread > 0) {
                    Box(
                        Modifier.heightIn(min = 17.dp).clip(CircleShape).background(pts.accent)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (unread > 99) "99+" else unread.toString(),
                            color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchPill(
    label: String, selected: Boolean, badge: Int,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    val pts = LocalPts.current
    Row(
        modifier.clip(RoundedCornerShape(24.dp))
            .background(if (selected) pts.accent.copy(alpha = 0.16f) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            label, color = if (selected) pts.accent else pts.subtext,
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        )
        if (badge > 0) {
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier.heightIn(min = 17.dp).clip(CircleShape).background(pts.accent)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (badge > 99) "99+" else badge.toString(),
                    color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** Вкладка «Избранное» — сохранённые сообщения. */
@Composable
private fun FavoritesPage(vm: AppVm, query: String) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val items = rememberLoaded(vm.revision, query) { vm.repo.favorites(user.id, query) } ?: emptyList()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        if (items.isEmpty()) {
            item {
                Text(
                    "Сохраняйте сообщения через меню сообщения — они появятся здесь.",
                    color = pts.subtext, fontSize = 13.sp, modifier = Modifier.padding(20.dp),
                )
            }
        }
        items(items, key = { it.id }) { fav ->
            Column(
                Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(13.dp))
                    .background(pts.chatControls).padding(start = 12.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, tint = StatusWork, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        fav.senderName, color = pts.chatText, fontSize = 13.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                    )
                    Text(fav.createdAt, color = pts.subtext, fontSize = 11.sp)
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).clickable {
                            vm.act { vm.repo.deleteFavorites(user, listOf(fav.id)) }
                        },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Default.Delete, "Убрать", tint = DangerRed, modifier = Modifier.size(16.dp)) }
                }
                if (fav.text.isNotEmpty()) {
                    Text(
                        fav.text, color = pts.chatText, fontSize = 13.sp,
                        modifier = Modifier.padding(top = 3.dp, end = 6.dp),
                    )
                }
                fav.files.forEach { f ->
                    Text(
                        "📎 ${f.origName}", color = pts.accent, fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { FilesUtil.openFile(ctx, f.fileName, f.origName) }
                            .padding(top = 3.dp, end = 6.dp),
                    )
                }
                if (fav.kind == "voice") {
                    Text("🎤 Голосовое сообщение", color = pts.subtext, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

/** «В сети» / «Был(а) сегодня в 12:34» — как seenLabel в веб-версии. */
fun presenceLabel(user: User): Pair<String, Boolean> {
    val now = System.currentTimeMillis() / 1000
    if (user.lastSeen > 0 && now - user.lastSeen < 120) return "В сети" to true
    if (user.lastSeen <= 0) return "Статус неизвестен" to false
    val dt = try {
        Instant.ofEpochSecond(user.lastSeen).atZone(ZoneId.systemDefault())
    } catch (_: Exception) {
        return "Статус неизвестен" to false
    }
    val today = LocalDate.now()
    val day = when (dt.toLocalDate()) {
        today -> "сегодня"
        today.minusDays(1) -> "вчера"
        else -> dt.format(
            DateTimeFormatter.ofPattern(if (dt.year == today.year) "d MMM" else "d MMM yyyy", Locale("ru")),
        )
    }
    return "Был(а) $day в ${dt.format(DateTimeFormatter.ofPattern("HH:mm"))}" to false
}
