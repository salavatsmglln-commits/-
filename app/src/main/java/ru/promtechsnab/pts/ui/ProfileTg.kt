package ru.promtechsnab.pts.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ru.promtechsnab.pts.data.MAX_PROFILE_PHOTOS
import ru.promtechsnab.pts.data.ProfilePhoto
import ru.promtechsnab.pts.data.User
import ru.promtechsnab.pts.data.addProfilePhotos
import ru.promtechsnab.pts.data.changeProfilePhoto
import ru.promtechsnab.pts.data.profilePhotos
import ru.promtechsnab.pts.util.FilesUtil
import ru.promtechsnab.pts.vm.AppVm
import java.io.File

/**
 * Профиль в стиле Telegram (Android, тёмная тема):
 * аватар 104, имя 24sp, статус, три кнопки действий, карточка с данными,
 * вкладки «Публикации / Архив публикаций», сетка фото 3×N и кнопка «Добавить».
 */
@Composable
fun ProfileTg(
    vm: AppVm,
    onTab: (Int) -> Unit,
    onCloseApp: () -> Unit,
) {
    val me = vm.user ?: return
    val ctx = LocalContext.current
    val photos = rememberLoaded(vm.revision, me.id) { vm.repo.profilePhotos(me.id) } ?: emptyList()
    var tab by remember { mutableStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var editOpen by remember { mutableStateOf(false) }
    var pickerFor by remember { mutableStateOf("photo") }   // "photo" | "avatar"
    var preview by remember { mutableStateOf<ProfilePhoto?>(null) }

    val pickPhotos = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNullOrEmpty()) return@rememberLauncherForActivityResult
        vm.io({
            val saved = uris.mapNotNull { FilesUtil.saveNormalizedPhoto(ctx, it) }
            if (saved.isEmpty()) "Не удалось прочитать выбранные фото." else vm.repo.addProfilePhotos(me.id, saved)
        }) { err -> vm.notify(err ?: "Фото добавлено") }
    }
    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        vm.io({
            val saved = FilesUtil.saveNormalizedPhoto(ctx, uri)
            if (saved == null) "Не удалось прочитать фото." else vm.repo.addProfilePhotos(me.id, listOf(saved))
        }) { err -> vm.notify(err ?: "Фото профиля обновлено") }
    }

    Column(Modifier.fillMaxSize().background(Tg.profileBg)) {
        Box(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                // ---------- верхняя панель ----------
                Row(
                    Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TgIconButton(Icons.Default.Apps, "Меню приложения", onClick = onCloseApp)
                    Spacer(Modifier.weight(1f))
                    Box {
                        TgIconButton(Icons.Default.MoreVert, "Ещё", onClick = { menu = true })
                        DropdownMenu(
                            expanded = menu, onDismissRequest = { menu = false },
                            containerColor = Tg.card,
                        ) {
                            TgMenuItem("Изменить профиль") { menu = false; editOpen = true }
                            TgMenuItem("Настройки приложения") {
                                menu = false; onCloseApp(); vm.goSection("settings")
                            }
                            TgMenuItem("Обновить фото") { menu = false; pickerFor = "avatar"; pickAvatar.launch("image/*") }
                        }
                    }
                }

                // ---------- аватар, имя, статус ----------
                Column(
                    Modifier.fillMaxWidth().padding(top = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        TgAvatar(me.fullName, me.id, me.avatar, size = 104)
                        Box(
                            Modifier.align(Alignment.BottomEnd).size(30.dp).clip(CircleShape)
                                .background(Tg.accent).clickable {
                                    pickerFor = "avatar"; pickAvatar.launch("image/*")
                                },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Default.PhotoCamera, "Сменить фото", tint = Color.White, modifier = Modifier.size(16.dp)) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        me.shortName, color = Tg.text, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(Tg.online))
                        Spacer(Modifier.width(5.dp))
                        Text(tgPresence(me.lastSeen), color = Tg.sub, fontSize = 14.sp)
                    }
                    Text(
                        me.position.ifBlank { me.role }, color = Tg.sub, fontSize = 13.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }

                // ---------- три кнопки действий ----------
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TgActionButton("Выбрать фото", Icons.Default.PhotoCamera, Modifier.weight(1f)) {
                        pickerFor = "photo"; pickPhotos.launch("image/*")
                    }
                    TgActionButton("Изменить", Icons.Default.Edit, Modifier.weight(1f)) { editOpen = true }
                    TgActionButton("Настройки", Icons.Default.Settings, Modifier.weight(1f)) {
                        onCloseApp(); vm.goSection("settings")
                    }
                }

                // ---------- карточка с данными ----------
                Spacer(Modifier.height(16.dp))
                Column(Modifier.padding(horizontal = 16.dp)) {
                    TgCard {
                        TgInfoRow("Телефон", me.phone.ifBlank { "не указан" })
                        Spacer(Modifier.height(14.dp))
                        TgInfoRow("Имя пользователя", "@" + me.username.ifBlank { "—" })
                        Spacer(Modifier.height(14.dp))
                        TgInfoRow("День рождения", birthLine(me.birthDate))
                        if (me.bio.isNotBlank()) {
                            Spacer(Modifier.height(14.dp))
                            TgInfoRow("О себе", me.bio)
                        }
                        if (me.skills.isNotBlank()) {
                            Spacer(Modifier.height(14.dp))
                            TgInfoRow("Навыки", me.skills)
                        }
                    }
                }

                // ---------- вкладки публикаций ----------
                Row(
                    Modifier.fillMaxWidth().padding(top = 20.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    TgProfileTab("Публикации", tab == 0) { tab = 0 }
                    Spacer(Modifier.width(16.dp))
                    TgProfileTab("Архив публикаций", tab == 1) { tab = 1 }
                }
                Box(Modifier.fillMaxWidth().height(0.6.dp).background(Tg.divider))

                if (tab == 0) {
                    // ---------- сетка фото ----------
                    val cells = photos.size.coerceAtLeast(9)
                    val rows = (cells + 2) / 3
                    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                        for (r in 0 until rows) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (c in 0 until 3) {
                                    val index = r * 3 + c
                                    val photo = photos.getOrNull(index)
                                    Box(
                                        Modifier.weight(1f).aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Tg.card.copy(alpha = if (photo == null) 0.35f else 1f))
                                            .clickable { if (photo != null) preview = photo },
                                    ) {
                                        if (photo != null) {
                                            AsyncImage(
                                                model = File(FilesUtil.uploadsDir(ctx), photo.fileName),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }

                        // ---------- кнопка «Добавить» ----------
                        if (photos.size < MAX_PROFILE_PHOTOS) {
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Row(
                                    Modifier.width(172.dp).height(48.dp)
                                        .clip(RoundedCornerShape(24.dp)).background(Tg.accent)
                                        .clickable { pickerFor = "photo"; pickPhotos.launch("image/*") },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Default.CameraAlt, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Добавить", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                        if (photos.isEmpty()) {
                            Text(
                                "Добавьте до $MAX_PROFILE_PHOTOS фото — они появятся в сетке публикаций.",
                                color = Tg.sub, fontSize = 12.5.sp, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
                            )
                        }
                    }
                } else {
                    Column(
                        Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Default.AddAPhoto, null, tint = Tg.sub, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("Архив пуст", color = Tg.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "Сюда попадут публикации, которые вы уберёте из профиля.",
                            color = Tg.sub, fontSize = 12.5.sp, textAlign = TextAlign.Center,
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }

        TgBottomBar(active = TG_TAB_PROFILE, onSelect = onTab)
    }

    // ---------- просмотр фото ----------
    preview?.let { photo ->
        AlertDialog(
            onDismissRequest = { preview = null },
            containerColor = Tg.card,
            confirmButton = {
                TextButton(onClick = {
                    vm.io({ vm.repo.changeProfilePhoto(me.id, photo.id, false); null }) {
                        preview = null; vm.notify("Фото сделано основным")
                    }
                }) { Text("Основное", color = Tg.accent) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        vm.io({ vm.repo.changeProfilePhoto(me.id, photo.id, true); null }) {
                            preview = null; vm.notify("Фото удалено")
                        }
                    }) { Text("Удалить", color = Tg.danger) }
                    TextButton(onClick = { preview = null }) { Text("Закрыть", color = Tg.sub) }
                }
            },
            title = { Text("Фото профиля", color = Tg.text, fontSize = 16.sp) },
            text = {
                AsyncImage(
                    model = File(FilesUtil.uploadsDir(ctx), photo.fileName),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(12.dp)),
                )
            },
        )
    }

    if (editOpen) EditProfileDialog(vm, me) { editOpen = false }
}

@Composable
private fun TgActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).background(Tg.card)
            .clickable { onClick() }.padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TgInfoRow(label: String, value: String) {
    Column {
        Text(value, color = Tg.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(2.dp))
        Text(label, color = Tg.sub, fontSize = 12.sp)
    }
}

@Composable
private fun TgProfileTab(text: String, active: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text, color = if (active) Color.White else Tg.sub,
            fontSize = 14.sp, fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
        )
        Box(
            Modifier.fillMaxWidth().height(2.dp)
                .background(if (active) Tg.accent else Color.Transparent),
        )
    }
}

/** «29 янв. 1997 (29 лет)» из строки даты. */
fun birthLine(raw: String): String {
    if (raw.length < 10) return raw.ifBlank { "не указан" }
    val date = try { java.time.LocalDate.parse(raw.take(10)) } catch (_: Exception) { return raw }
    val months = arrayOf("янв.", "фев.", "мар.", "апр.", "мая", "июн.", "июл.", "авг.", "сен.", "окт.", "ноя.", "дек.")
    val now = java.time.LocalDate.now()
    var age = now.year - date.year
    if (now.monthValue < date.monthValue || (now.monthValue == date.monthValue && now.dayOfMonth < date.dayOfMonth)) age--
    return "%d %s %d (%d %s)".format(
        date.dayOfMonth, months[date.monthValue - 1], date.year, age,
        if (age % 10 == 1 && age % 100 != 11) "год" else if (age % 10 in 2..4 && age % 100 !in 12..14) "года" else "лет",
    )
}

/** Редактирование профиля (имя, телефон, дата рождения, должность, о себе). */
@Composable
private fun EditProfileDialog(vm: AppVm, me: User, onClose: () -> Unit) {
    var lastName by remember { mutableStateOf(me.lastName) }
    var firstName by remember { mutableStateOf(me.firstName) }
    var middleName by remember { mutableStateOf(me.middleName) }
    var phone by remember { mutableStateOf(me.phone) }
    var birth by remember { mutableStateOf(me.birthDate) }
    var position by remember { mutableStateOf(me.position) }
    var bio by remember { mutableStateOf(me.bio) }
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = Tg.card,
        title = { Text("Изменить профиль", color = Tg.text, fontSize = 17.sp) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Field(firstName, { firstName = it }, "Имя")
                Spacer(Modifier.height(8.dp))
                Field(lastName, { lastName = it }, "Фамилия")
                Spacer(Modifier.height(8.dp))
                Field(middleName, { middleName = it }, "Отчество")
                Spacer(Modifier.height(8.dp))
                Field(phone, { phone = it }, "Телефон")
                Spacer(Modifier.height(8.dp))
                Field(birth, { birth = it }, "Дата рождения (ГГГГ-ММ-ДД)")
                Spacer(Modifier.height(8.dp))
                Field(position, { position = it }, "Должность")
                Spacer(Modifier.height(8.dp))
                Field(bio, { bio = it }, "О себе", singleLine = false)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.io({
                    vm.repo.saveProfile(me.id, lastName, firstName, middleName, birth, phone, position, me.skills, bio)
                }) { err -> vm.notify(err ?: "Профиль обновлён"); onClose() }
            }) { Text("Сохранить", color = Tg.accent) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Отмена", color = Tg.sub) } },
    )
}
