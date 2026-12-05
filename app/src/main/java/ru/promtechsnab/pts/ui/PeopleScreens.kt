package ru.promtechsnab.pts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.promtechsnab.pts.data.ALLOWED_ROLES
import ru.promtechsnab.pts.data.User
import ru.promtechsnab.pts.data.list
import ru.promtechsnab.pts.util.Fmt
import ru.promtechsnab.pts.vm.AppVm

/** Сотрудники цеха. */
@Composable
fun EmployeesScreen(vm: AppVm) {
    val pts = LocalPts.current
    val users = rememberLoaded(vm.revision) { vm.repo.allUsers() } ?: emptyList()
    var profileUser by remember { mutableStateOf<User?>(null) }
    PageTitle("Сотрудники цеха")
    if (users.isEmpty()) EmptyBox("Сотрудников пока нет.")
    users.forEach { u ->
        PtsCard {
            Row(
                Modifier.fillMaxWidth().clickable { profileUser = u },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    Avatar(u, 52)
                    val online = u.lastSeen > 0 && (System.currentTimeMillis() / 1000 - u.lastSeen) < 120
                    if (online) {
                        Box(
                            Modifier.size(12.dp).clip(CircleShape).background(StatusDone)
                                .border(2.dp, pts.card, CircleShape).align(Alignment.BottomEnd),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(u.fullName, color = pts.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(u.position.ifEmpty { "Должность не указана" }, color = pts.subtext, fontSize = 12.sp)
                    SpacerH(4)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RoleBadge(u.role)
                        if (u.id == vm.user?.id) {
                            Box(
                                Modifier.clip(RoundedCornerShape(6.dp)).background(pts.accent.copy(alpha = 0.2f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) { Text("это вы", color = pts.accent, fontSize = 11.sp) }
                        }
                    }
                    SpacerH(4)
                    Text("📞 ${u.phone.ifEmpty { "—" }}", color = pts.subtext, fontSize = 13.sp)
                }
            }
        }
    }
    profileUser?.let { u -> UserProfileDialog(vm, u) { profileUser = null } }
}

@Composable
fun RoleBadge(role: String) {
    val pts = LocalPts.current
    val color = when (role) {
        "Администратор" -> pts.accent
        "Наладчик" -> StatusWork
        else -> pts.subtext
    }
    Box(
        Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.16f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) { Text(role, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
}

/** Просмотр профиля сотрудника. */
@Composable
fun UserProfileDialog(vm: AppVm, u: User, onDismiss: () -> Unit) {
    val pts = LocalPts.current
    val photos = rememberLoaded(u.id, vm.revision) {
        vm.repo.read { db ->
            db.list("SELECT file_name FROM profile_photos WHERE user_id=? ORDER BY id DESC", listOf(u.id)) { it.getString(0) }
        }
    } ?: emptyList()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = pts.card,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(u, 52)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(u.fullName, color = pts.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(u.position.ifEmpty { u.role }, color = pts.subtext, fontSize = 12.sp)
                }
            }
        },
        text = {
            Column {
                RoleBadge(u.role)
                SpacerH(8)
                if (u.phone.isNotEmpty()) MetaText("📞 ${u.phone}")
                if (u.birthDate.isNotEmpty()) MetaText("🎂 ${Fmt.fmtDate(u.birthDate)}")
                if (u.skills.isNotEmpty()) { MetaText("Навыки:", color = pts.accent); Text(u.skills, color = pts.text, fontSize = 13.sp) }
                if (u.bio.isNotEmpty()) { MetaText("О себе:", color = pts.accent); Text(u.bio, color = pts.text, fontSize = 13.sp) }
                MetaText("В системе с ${u.createdAt}")
                if (photos.isNotEmpty()) {
                    SpacerH(8)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        photos.take(4).forEach { name ->
                            val ctx = LocalContext.current
                            val f = java.io.File(ru.promtechsnab.pts.util.FilesUtil.uploadsDir(ctx), name)
                            if (f.exists()) {
                                coil.compose.AsyncImage(
                                    model = f, contentDescription = null,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)),
                                )
                            }
                        }
                    }
                }
                SpacerH(10)
                PtsButton("💬 Написать", modifier = Modifier.fillMaxWidth()) {
                    vm.chatOpen = true
                    chatTargetPeer = u.id
                    onDismiss()
                }
            }
        },
        confirmButton = { OutlineBtn("Закрыть", onDismiss) },
    )
}

/** Целевой собеседник при открытии чата из профиля (сбрасывается после открытия). */
var chatTargetPeer by mutableStateOf(0L)

/** Права и доступ: роли и удаление пользователей. */
@Composable
fun UsersScreen(vm: AppVm) {
    val admin = vm.user ?: return
    if (!admin.isAdmin) {
        EmptyBox("Раздел доступен только администратору.")
        return
    }
    val pts = LocalPts.current
    val users = rememberLoaded(vm.revision) { vm.repo.allUsers() } ?: emptyList()
    PageTitle("👥 Права и доступ")
    Text(
        "Администратор управляет заказами и настройками. Наладчик и Оператор работают со списками и чатом.",
        color = pts.subtext, fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp),
    )
    users.forEach { u ->
        var confirmDelete by remember { mutableStateOf(false) }
        PtsCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(u, 40)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(u.fullName, color = pts.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("@${u.username}", color = pts.subtext, fontSize = 12.sp)
                }
                if (u.id != admin.id) {
                    OutlineBtn("✖", { confirmDelete = true }, color = DangerRed)
                }
            }
            SpacerH(8)
            DropdownField("Роль", ALLOWED_ROLES, u.role) { newRole ->
                if (newRole != u.role) vm.actMsg { vm.repo.updateRole(u.id, newRole) }
            }
        }
        if (confirmDelete) ConfirmDialog(
            "Удалить пользователя", "Удалить «${u.fullName}»? Его сообщения и файлы профиля будут удалены.", "Удалить", true,
            { vm.actMsg { vm.repo.deleteUser(u.id, admin.id) }; confirmDelete = false }, { confirmDelete = false },
        )
    }
}
