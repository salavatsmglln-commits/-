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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import ru.promtechsnab.pts.data.generalLastMessage
import ru.promtechsnab.pts.data.groupSummaries
import ru.promtechsnab.pts.data.pinnedChats
import ru.promtechsnab.pts.util.Fmt
import ru.promtechsnab.pts.vm.AppVm
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Вкладки мессенджера: 0 — группы, 1 — личные. */
const val CHAT_TAB_GROUPS = 0
const val CHAT_TAB_PERSONAL = 1

/** Навигация мессенджера. */
sealed class ChatNav {
    data class List(val tab: Int = CHAT_TAB_GROUPS) : ChatNav()
    data class Conv(val peerId: Long = 0, val groupId: Long = 0, val tab: Int = CHAT_TAB_GROUPS) : ChatNav()
    data object Favorites : ChatNav()
    data object Search : ChatNav()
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
        is ChatNav.List -> ChatListScreen(
            vm, n.tab, tick,
            go = { nav = it },
            close = { vm.chatOpen = false },
        )
        is ChatNav.Conv -> ConversationScreen(
            vm, n.peerId, n.groupId, n.tab, tick,
            back = { nav = ChatNav.List(n.tab) },
            go = { nav = it },
        )
        is ChatNav.Favorites -> FavoritesScreen(vm) { nav = ChatNav.List(navTab(nav)) }
        is ChatNav.Search -> ChatSearchScreen(vm, { nav = ChatNav.List(navTab(nav)) }) { nav = it }
        is ChatNav.GroupInfo -> GroupInfoScreen(vm, n.gid, n.tab) { nav = it }
        is ChatNav.NewGroup -> NewGroupScreen(vm, n.tab) { nav = it }
        is ChatNav.NewChat -> NewChatScreen(vm, n.tab) { nav = it }
    }
}

private fun navTab(nav: ChatNav): Int = when (nav) {
    is ChatNav.List -> nav.tab
    is ChatNav.Conv -> nav.tab
    is ChatNav.GroupInfo -> nav.tab
    is ChatNav.NewGroup -> nav.tab
    is ChatNav.NewChat -> nav.tab
    else -> CHAT_TAB_GROUPS
}

/**
 * Наблюдатель свайпа, который ничего не перехватывает: жест доходит и до
 * прокрутки/пейджера, а мы только измеряем смещение.
 */
fun Modifier.swipeObserver(
    thresholdPx: Float,
    pageProvider: (() -> Int)? = null,
    onLeft: (() -> Unit)? = null,
    onRight: ((Int) -> Unit)? = null,
): Modifier = this.pointerInput(thresholdPx) {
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
                if (dx < 0) onLeft?.invoke() else onRight?.invoke(pageAtStart)
            }
        }
}

// ==================== Список чатов: Группы / Личные ====================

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

@OptIn(ExperimentalMaterial3Api::class)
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
    val pager = rememberPagerState(initialPage = tab.coerceIn(0, 1)) { 2 }
    val swipePx = with(LocalDensity.current) { 80.dp.toPx() }

    val unread = rememberLoaded(vm.revision, tick) { vm.repo.chatUnread(user.id) }
    val general = rememberLoaded(vm.revision, tick) { vm.repo.generalLastMessage() }
    val groups = rememberLoaded(vm.revision, tick) { vm.repo.groupSummaries(user.id) } ?: emptyList()
    val peers = rememberLoaded(vm.revision, tick) { vm.repo.chatPeers(user.id) } ?: emptyList()
    val pins = rememberLoaded(vm.revision, tick) { vm.repo.pinnedChats(user.id) } ?: emptySet()
    var query by remember { mutableStateOf("") }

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

    Column(Modifier.fillMaxSize().background(pts.chatBg)) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = pts.chatPane, titleContentColor = pts.chatText),
            title = {
                Text(
                    if (pager.currentPage == CHAT_TAB_GROUPS) "Группы" else "Личные",
                    fontWeight = FontWeight.Bold, fontSize = 20.sp,
                )
            },
            navigationIcon = {
                IconButton(onClick = close) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText)
                }
            },
            actions = {
                IconButton(onClick = { go(ChatNav.Favorites) }) {
                    Icon(Icons.Default.Star, "Избранное", tint = pts.chatText)
                }
                IconButton(onClick = { go(ChatNav.Search) }) {
                    Icon(Icons.Default.Search, "Поиск сообщений", tint = pts.chatText)
                }
                IconButton(onClick = {
                    if (pager.currentPage == CHAT_TAB_GROUPS) go(ChatNav.NewGroup(CHAT_TAB_GROUPS))
                    else go(ChatNav.NewChat(CHAT_TAB_PERSONAL))
                }) {
                    Icon(
                        if (pager.currentPage == CHAT_TAB_GROUPS) Icons.Default.Group else Icons.Default.PersonAdd,
                        if (pager.currentPage == CHAT_TAB_GROUPS) "Новая группа" else "Новый личный чат",
                        tint = pts.chatText,
                    )
                }
            },
        )

        // Сегментированный переключатель — ms-switch из веб-версии
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(30.dp)).background(pts.card)
                .border(1.dp, pts.border, RoundedCornerShape(30.dp)).padding(4.dp),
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
        }

        // Поиск по списку чатов — ms-list-search
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(30.dp)).background(pts.card)
                .border(1.dp, pts.border, RoundedCornerShape(30.dp))
                .padding(start = 12.dp, end = 5.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Search, null, tint = pts.subtext, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text("Поиск", color = pts.subtext, fontSize = 16.sp)
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = pts.chatText),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Default.Close, "Очистить", tint = pts.subtext,
                    modifier = Modifier.size(20.dp).clickable { query = "" },
                )
            }
        }

        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth()
                .swipeObserver(
                    swipePx,
                    pageProvider = { pager.currentPage },
                    onRight = { pageAtStart -> if (pageAtStart == CHAT_TAB_GROUPS) close() },
                ),
        ) { page ->
            val rows = if (page == CHAT_TAB_GROUPS) groupRows else peerRows
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
                if (rows.isEmpty()) {
                    item {
                        Text(
                            if (query.isBlank()) "Пока пусто" else "Ничего не найдено",
                            color = pts.subtext, fontSize = 14.sp,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                }
                items(rows, key = { it.key }) { row ->
                    ChatListRow(
                        title = row.title, subtitle = row.subtitle, time = row.time,
                        unread = row.unread, muted = row.muted, pinned = row.key in pins,
                        online = row.peer?.let { presenceLabel(it.user).second } ?: false,
                        avatarContent = {
                            when {
                                row.peer != null -> Avatar(row.peer.user, 54)
                                row.group != null -> AvatarName(row.group.name, row.group.id, row.group.avatar, 54)
                                else -> Box(
                                    Modifier.size(54.dp).clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(pts.menuFrom, pts.menuTo))),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Default.Group, null, tint = Color.White) }
                            }
                        },
                    ) {
                        go(
                            when {
                                row.peer != null -> ChatNav.Conv(peerId = row.peer.user.id, tab = CHAT_TAB_PERSONAL)
                                row.group != null -> ChatNav.Conv(groupId = row.group.id, tab = CHAT_TAB_GROUPS)
                                else -> ChatNav.Conv(tab = CHAT_TAB_GROUPS)
                            },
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
        modifier.padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(24.dp))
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
            Spacer(Modifier.width(5.dp))
            Box(Modifier.clip(CircleShape).background(pts.accent).padding(horizontal = 6.dp, vertical = 1.dp)) {
                Text(
                    if (badge > 99) "99+" else badge.toString(), color = Color.White,
                    fontSize = 10.sp, fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ChatListRow(
    title: String, subtitle: String, time: String, unread: Int,
    muted: Boolean = false, pinned: Boolean = false, online: Boolean = false,
    avatarContent: @Composable () -> Unit, onClick: () -> Unit,
) {
    val pts = LocalPts.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            avatarContent()
            if (online) {
                Box(
                    Modifier.align(Alignment.BottomEnd).size(13.dp).clip(CircleShape)
                        .background(Color(0xFF38D078)).border(2.dp, pts.chatBg, CircleShape),
                )
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title, color = pts.chatText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                if (muted) {
                    Icon(
                        Icons.Default.VolumeOff, null, tint = pts.subtext,
                        modifier = Modifier.size(14.dp).padding(start = 4.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                if (pinned) Icon(Icons.Default.PushPin, "Закреплён", tint = pts.subtext, modifier = Modifier.size(13.dp))
                if (time.isNotBlank()) {
                    Text(
                        time.takeLast(5), color = pts.subtext, fontSize = 11.sp,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    subtitle, color = pts.subtext, fontSize = 13.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                if (unread > 0) {
                    Box(
                        Modifier.clip(CircleShape).background(pts.accent)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            if (unread > 99) "99+" else unread.toString(), color = inkOn(pts.accent),
                            fontSize = 10.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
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
            DateTimeFormatter.ofPattern(
                if (dt.year == today.year) "d MMM" else "d MMM yyyy", Locale("ru"),
            ),
        )
    }
    return "Был(а) $day в ${dt.format(DateTimeFormatter.ofPattern("HH:mm"))}" to false
}
