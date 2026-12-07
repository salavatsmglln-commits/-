package ru.promtechsnab.pts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.promtechsnab.pts.data.deleteFavorites
import ru.promtechsnab.pts.data.editGroup
import ru.promtechsnab.pts.data.createGroup
import ru.promtechsnab.pts.data.favorites
import ru.promtechsnab.pts.data.groupAction
import ru.promtechsnab.pts.data.groupDetails
import ru.promtechsnab.pts.data.searchMessages
import ru.promtechsnab.pts.util.FilesUtil
import ru.promtechsnab.pts.vm.AppVm

// ==================== Избранное ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(vm: AppVm, back: () -> Unit) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    val items = rememberLoaded(vm.revision, query) { vm.repo.favorites(user.id, query) } ?: emptyList()
    Column(Modifier.fillMaxSize().background(pts.chatBg)) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = pts.chatPane, titleContentColor = pts.chatText),
            title = { Text("Избранное", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = back) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText)
                }
            },
        )
        Column(Modifier.padding(horizontal = 12.dp)) {
            Field(query, { query = it }, "Поиск в избранном…")
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
            if (items.isEmpty()) {
                item {
                    Text(
                        "Сохраняйте важные сообщения через меню сообщения.",
                        color = pts.subtext, fontSize = 13.sp, modifier = Modifier.padding(10.dp),
                    )
                }
            }
            items(items, key = { it.id }) { fav ->
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp))
                        .background(pts.chatList).padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, null, tint = StatusWork, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            fav.senderName, color = pts.chatText, fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp, modifier = Modifier.weight(1f),
                        )
                        Text(fav.createdAt, color = pts.subtext, fontSize = 10.sp)
                        Icon(
                            Icons.Default.Delete, "Убрать", tint = DangerRed,
                            modifier = Modifier.size(18.dp)
                                .clickable { vm.act { vm.repo.deleteFavorites(user, listOf(fav.id)) } },
                        )
                    }
                    if (fav.text.isNotEmpty()) {
                        Text(fav.text, color = pts.chatText, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    fav.files.forEach { f ->
                        Text(
                            "📎 ${f.origName}", color = pts.accent, fontSize = 12.sp,
                            modifier = Modifier.clickable { FilesUtil.openFile(ctx, f.fileName, f.origName) }
                                .padding(top = 3.dp),
                        )
                    }
                    if (fav.kind == "voice") {
                        Text("🎤 Голосовое сообщение", color = pts.subtext, fontSize = 12.sp)
                    }
                }
            }
            item { SpacerH(20) }
        }
    }
}

// ==================== Поиск сообщений ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatSearchScreen(vm: AppVm, back: () -> Unit, go: (ChatNav) -> Unit) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    var query by remember { mutableStateOf("") }
    val results = rememberLoaded(query, vm.revision) {
        if (query.isBlank()) emptyList() else vm.repo.searchMessages(user.id, query)
    } ?: emptyList()
    Column(Modifier.fillMaxSize().background(pts.chatBg)) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = pts.chatPane, titleContentColor = pts.chatText),
            title = { Text("Поиск сообщений", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = back) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText)
                }
            },
        )
        Column(Modifier.padding(horizontal = 12.dp)) {
            Field(query, { query = it }, "Текст сообщения…")
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
            items(results, key = { it.id }) { m ->
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp))
                        .background(pts.chatList)
                        .clickable {
                            go(
                                when {
                                    m.groupId != null && m.groupId > 0 ->
                                        ChatNav.Conv(groupId = m.groupId, tab = CHAT_TAB_GROUPS)
                                    m.recipientId != null -> ChatNav.Conv(
                                        peerId = if (m.userId == user.id) m.recipientId else m.userId ?: 0,
                                        tab = CHAT_TAB_PERSONAL,
                                    )
                                    else -> ChatNav.Conv(tab = CHAT_TAB_GROUPS)
                                },
                            )
                        }.padding(10.dp),
                ) {
                    Row {
                        Text(
                            m.senderName, color = pts.accent, fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                        )
                        Text(m.createdAt, color = pts.subtext, fontSize = 10.sp)
                    }
                    Text(
                        m.text, color = pts.chatText, fontSize = 13.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            item { SpacerH(20) }
        }
    }
}

// ==================== О группе ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupInfoScreen(vm: AppVm, gid: Long, tab: Int, go: (ChatNav) -> Unit) {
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
            navigationIcon = {
                IconButton(onClick = { go(ChatNav.Conv(groupId = gid, tab = tab)) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText)
                }
            },
        )
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            item {
                PtsCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarName(g.name, g.id, g.avatar, 60)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.name, color = pts.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(
                                "${g.memberIds.size} участников · создана ${g.createdAt}",
                                color = pts.subtext, fontSize = 12.sp,
                            )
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
                        Text(
                            if (uid == g.ownerId) "Владелец" else u.position.ifEmpty { u.role },
                            color = pts.subtext, fontSize = 11.sp,
                        )
                    }
                    if (isOwner && uid != user.id) {
                        Icon(
                            Icons.Default.Close, "Убрать", tint = DangerRed,
                            modifier = Modifier.size(20.dp).clickable {
                                vm.actMsg { vm.repo.groupAction(user, gid, "remove", userId = uid) }
                            },
                        )
                    }
                }
            }
            item {
                SpacerH(10)
                if (isOwner) {
                    PtsButton("＋ Пригласить участников", onClick = { invite = true }, modifier = Modifier.fillMaxWidth())
                }
                SpacerH(8)
                OutlineBtn(
                    if (isOwner || user.isAdmin) "🗑 Удалить группу" else "↩ Покинуть группу",
                    { if (isOwner || user.isAdmin) confirmDelete = true else confirmLeave = true },
                    color = DangerRed,
                )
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
            confirmButton = {
                PtsButton("Сохранить", onClick = {
                    val newName = name
                    vm.actMsg { vm.repo.editGroup(user, gid, newName, null, false) }
                    editName = false
                })
            },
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
                                    selected.value = if (u.id in selected.value) {
                                        selected.value - u.id
                                    } else {
                                        selected.value + u.id
                                    }
                                }.padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = u.id in selected.value, onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(checkedColor = pts.accent),
                                )
                                Avatar(u, 30)
                                Spacer(Modifier.width(8.dp))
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
        {
            vm.actMsg { vm.repo.groupAction(user, gid, "leave") }
            confirmLeave = false
            go(ChatNav.List(tab))
        },
        { confirmLeave = false },
    )
    if (confirmDelete) ConfirmDialog(
        "Удалить группу", "Удалить группу и все её сообщения для всех участников?", "Удалить", true,
        {
            vm.actMsg { vm.repo.groupAction(user, gid, "delete") }
            confirmDelete = false
            go(ChatNav.List(tab))
        },
        { confirmDelete = false },
    )
}

// ==================== Новая группа / новый личный чат ====================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGroupScreen(vm: AppVm, tab: Int, go: (ChatNav) -> Unit) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val allUsers = rememberLoaded(vm.revision) { vm.repo.allUsers() } ?: emptyList()
    var name by remember { mutableStateOf("") }
    val selected = remember { mutableStateOf(setOf<Long>()) }
    Column(Modifier.fillMaxSize().background(pts.chatBg)) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = pts.chatPane, titleContentColor = pts.chatText),
            title = { Text("Новая группа", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = { go(ChatNav.List(tab)) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText)
                }
            },
        )
        Column(Modifier.padding(horizontal = 12.dp)) { Field(name, { name = it }, "Название группы") }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            items(allUsers.filter { it.id != user.id }, key = { it.id }) { u ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        selected.value = if (u.id in selected.value) selected.value - u.id else selected.value + u.id
                    }.padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = u.id in selected.value, onCheckedChange = null,
                        colors = CheckboxDefaults.colors(checkedColor = pts.accent),
                    )
                    Avatar(u, 34)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(u.fullName, color = pts.chatText, fontSize = 14.sp)
                        Text(u.position.ifEmpty { u.role }, color = pts.subtext, fontSize = 11.sp)
                    }
                }
            }
        }
        Box(Modifier.padding(12.dp)) {
            PtsButton("Создать группу", modifier = Modifier.fillMaxWidth(), enabled = name.isNotBlank()) {
                val groupName = name
                val ids = selected.value.toList()
                vm.actMsg { vm.repo.createGroup(user, groupName, ids) }
                go(ChatNav.List(CHAT_TAB_GROUPS))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatScreen(vm: AppVm, tab: Int, go: (ChatNav) -> Unit) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val allUsers = rememberLoaded(vm.revision) { vm.repo.allUsers() } ?: emptyList()
    Column(Modifier.fillMaxSize().background(pts.chatBg)) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = pts.chatPane, titleContentColor = pts.chatText),
            title = { Text("Кому написать", fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = { go(ChatNav.List(tab)) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.chatText)
                }
            },
        )
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            items(allUsers.filter { it.id != user.id }, key = { it.id }) { u ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp))
                        .background(pts.chatList)
                        .clickable { go(ChatNav.Conv(peerId = u.id, tab = CHAT_TAB_PERSONAL)) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(u, 40)
                    Spacer(Modifier.width(10.dp))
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
