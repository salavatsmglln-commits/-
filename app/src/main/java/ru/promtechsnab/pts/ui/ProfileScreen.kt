package ru.promtechsnab.pts.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ru.promtechsnab.pts.data.ProfilePhoto
import ru.promtechsnab.pts.data.addProfilePhotos
import ru.promtechsnab.pts.data.changeProfilePhoto
import ru.promtechsnab.pts.data.profilePhotos
import ru.promtechsnab.pts.util.FilesUtil
import ru.promtechsnab.pts.util.Fmt
import ru.promtechsnab.pts.vm.AppVm
import java.io.File

/** Мой профиль: фото, данные, навыки. */
@Composable
fun ProfileScreen(vm: AppVm) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val ctx = LocalContext.current
    val photos = rememberLoaded(vm.revision, user.id) { vm.repo.profilePhotos(user.id) } ?: emptyList()

    PageTitle("Мой профиль")

    PtsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(user, 84)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(user.fullName, color = pts.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("@${user.username}", color = pts.subtext, fontSize = 13.sp)
                SpacerH(4)
                RoleBadge(user.role)
                if (user.position.isNotEmpty()) MetaText(user.position)
            }
        }
        SpacerH(10)
        Text("Фото профиля (до 5)", color = pts.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        SpacerH(6)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            photos.forEach { p -> PhotoThumb(vm, p, user.avatar) }
            if (photos.size < 5) {
                val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                    if (uri != null) {
                        vm.actMsg {
                            val saved = FilesUtil.saveNormalizedPhoto(ctx, uri)
                            if (saved == null) "Не удалось прочитать фото."
                            else vm.repo.addProfilePhotos(user.id, listOf(saved))
                        }
                    }
                }
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(10.dp))
                        .background(pts.bg).border(1.dp, pts.accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    contentAlignment = Alignment.Center,
                ) { Text("＋", color = pts.accent, fontSize = 24.sp) }
            }
        }
        if (user.avatar.isNotEmpty()) {
            OutlineBtn("Удалить текущий аватар", { vm.act { vm.repo.changeProfilePhoto(user.id, null, delete = true) } }, color = DangerRed)
        }
    }

    PtsCard {
        Text("Личные данные", color = pts.text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        var lastName by remember(user.id, vm.revision) { mutableStateOf(user.lastName) }
        var firstName by remember(user.id, vm.revision) { mutableStateOf(user.firstName) }
        var middleName by remember(user.id, vm.revision) { mutableStateOf(user.middleName) }
        var birthDate by remember(user.id, vm.revision) { mutableStateOf(user.birthDate) }
        var phone by remember(user.id, vm.revision) { mutableStateOf(user.phone) }
        var position by remember(user.id, vm.revision) { mutableStateOf(user.position) }
        var skills by remember(user.id, vm.revision) { mutableStateOf(user.skills) }
        var bio by remember(user.id, vm.revision) { mutableStateOf(user.bio) }
        Field(lastName, { lastName = it }, "Фамилия")
        Field(firstName, { firstName = it }, "Имя")
        Field(middleName, { middleName = it }, "Отчество")
        DateField(birthDate, { birthDate = it }, "Дата рождения")
        Field(phone, { phone = it }, "Телефон")
        Field(position, { position = it }, "Должность")
        Field(skills, { skills = it }, "Навыки", singleLine = false, minLines = 2)
        Field(bio, { bio = it }, "О себе", singleLine = false, minLines = 2)
        PtsButton("💾 Сохранить профиль", modifier = Modifier.fillMaxWidth()) {
            val cL = lastName; val cF = firstName; val cM = middleName; val cB = birthDate
            val cP = phone; val cPos = position; val cS = skills; val cBio = bio
            vm.actMsg("✔ Профиль сохранён.") {
                vm.repo.saveProfile(user.id, cL, cF, cM, cB, cP, cPos, cS, cBio)
            }
        }
    }
}

@Composable
private fun PhotoThumb(vm: AppVm, p: ProfilePhoto, currentAvatar: String) {
    val pts = LocalPts.current
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val f = File(FilesUtil.uploadsDir(ctx), p.fileName)
    Box {
        Box(
            Modifier.size(64.dp).clip(RoundedCornerShape(10.dp))
                .border(if (p.fileName == currentAvatar) 2.dp else 1.dp, if (p.fileName == currentAvatar) pts.accent else pts.border, RoundedCornerShape(10.dp))
                .clickable { menu = true },
        ) {
            if (f.exists()) {
                AsyncImage(model = f, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp))
            }
        }
        androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = pts.card) {
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("Сделать основным", color = pts.text) },
                onClick = { vm.act { vm.repo.changeProfilePhoto(vm.user!!.id, p.id, delete = false) }; menu = false },
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("Удалить фото", color = DangerRed) },
                onClick = { vm.act { vm.repo.changeProfilePhoto(vm.user!!.id, p.id, delete = true) }; menu = false },
            )
        }
    }
}
