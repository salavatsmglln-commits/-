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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.promtechsnab.pts.data.Attachment
import ru.promtechsnab.pts.data.User
import ru.promtechsnab.pts.util.FilesUtil
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Загрузка данных из БД в фоне с перезагрузкой по ключам. */
@Composable
fun <T> rememberLoaded(vararg keys: Any?, loader: () -> T): T? {
    var data by remember { mutableStateOf<T?>(null) }
    LaunchedEffect(*keys) {
        data = withContext(Dispatchers.IO) { loader() }
    }
    return data
}

/** custom-card из оригинала: скругление 14, рамка, тень. */
@Composable
fun PtsCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val pts = LocalPts.current
    Column(
        modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(pts.card)
            .border(1.dp, pts.border, RoundedCornerShape(14.dp))
            .padding(16.dp),
    ) { content() }
}

/**
 * Название раздела теперь показывается только в верхней панели приложения,
 * поэтому внутри раздела заголовок не дублируется.
 */
@Composable
fun PageTitle(@Suppress("UNUSED_PARAMETER") text: String) {
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(), style = MaterialTheme.typography.labelSmall,
        color = LocalPts.current.subtext, fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
    )
}

@Composable
fun MetaText(text: String, color: Color? = null) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color ?: LocalPts.current.subtext, modifier = Modifier.padding(top = 2.dp))
}

@Composable
fun StatusBadge(status: String, isOverdue: Boolean = false) {
    val (label, fg, bg) = when {
        status == "Готово" -> Triple("Готово", StatusDone, StatusDoneBg)
        status == "Долг" -> Triple("Долг", StatusWork, StatusWorkBg)
        isOverdue -> Triple("Просрочено", StatusLate, StatusLateBg)
        else -> Triple("В работе", StatusWork, StatusWorkBg)
    }
    Box(
        Modifier.clip(RoundedCornerShape(6.dp)).background(bg)
            .border(1.dp, fg.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) { Text(label, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun NewBadge() {
    // .badge-new: linear-gradient(135deg,#10b981,#06b6d4), белый текст, uppercase
    Box(
        Modifier.clip(RoundedCornerShape(6.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF06B6D4))))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) { Text("НОВОЕ", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
}

private val avatarTones = listOf(
    Color(0xFFE17076), Color(0xFF7BC862), Color(0xFFE5CA77), Color(0xFF65AADD),
    Color(0xFFA695E7), Color(0xFFEE7AE6), Color(0xFF6EC9CB),
)

/** Аватар: фото или инициалы на цветном фоне (avatar-tone-N из оригинала). */
@Composable
fun Avatar(user: User?, size: Int = 40, modifier: Modifier = Modifier) {
    val pts = LocalPts.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    if (user != null && user.avatar.isNotEmpty()) {
        val f = File(FilesUtil.uploadsDir(ctx), user.avatar)
        if (f.exists()) {
            AsyncImage(
                model = f, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = modifier.size(size.dp).clip(CircleShape).border(1.dp, pts.border, CircleShape),
            )
            return
        }
    }
    val tone = avatarTones[((user?.id ?: 0) % 7).toInt()]
    Box(
        modifier.size(size.dp).clip(CircleShape)
            .background(Brush.linearGradient(listOf(pts.menuFrom, pts.menuTo)))
            .border(1.dp, pts.border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            user?.initials ?: "?", color = Color.White, fontWeight = FontWeight.Bold,
            fontSize = (size * 0.38f).sp,
        )
    }
}

@Composable
fun AvatarName(name: String, id: Long, avatarFile: String?, size: Int = 40) {
    val pts = LocalPts.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    if (!avatarFile.isNullOrEmpty()) {
        val f = File(FilesUtil.uploadsDir(ctx), avatarFile)
        if (f.exists()) {
            AsyncImage(
                model = f, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(size.dp).clip(CircleShape).border(1.dp, pts.border, CircleShape),
            )
            return
        }
    }
    val tone = avatarTones[(id % 7).toInt()]
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(tone).border(1.dp, pts.border, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size * 0.4f).sp)
    }
}

@Composable
fun Field(
    value: String, onValue: (String) -> Unit, label: String,
    modifier: Modifier = Modifier, singleLine: Boolean = true, numeric: Boolean = false,
    placeholder: String = "", readOnly: Boolean = false, minLines: Int = 1,
) {
    val pts = LocalPts.current
    OutlinedTextField(
        value = value, onValueChange = onValue,
        label = { Text(label, fontSize = 13.sp) },
        placeholder = if (placeholder.isNotEmpty()) ({ Text(placeholder, color = pts.subtext, fontSize = 14.sp) }) else null,
        singleLine = singleLine, minLines = minLines, readOnly = readOnly,
        keyboardOptions = if (numeric) androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
        else androidx.compose.foundation.text.KeyboardOptions.Default,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = pts.text),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = pts.accent, unfocusedBorderColor = pts.border,
            focusedLabelColor = pts.accent, unfocusedLabelColor = pts.subtext,
            cursorColor = pts.accent, focusedTextColor = pts.text, unfocusedTextColor = pts.text,
        ),
        modifier = modifier.fillMaxWidth().padding(bottom = 8.dp),
    )
}

@Composable
fun PtsButton(text: String, modifier: Modifier = Modifier, danger: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val pts = LocalPts.current
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (danger) DangerRed.copy(alpha = 0.16f) else pts.accent,
            contentColor = if (danger) DangerRed else inkOn(pts.accent),
        ),
    ) { Text(text, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun OutlineBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color? = null) {
    val pts = LocalPts.current
    val c = color ?: pts.accent
    TextButton(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(8.dp)) {
        Text(text, color = c, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ConfirmDialog(
    title: String, text: String, confirmLabel: String = "Подтвердить",
    danger: Boolean = false, onConfirm: () -> Unit, onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalPts.current.card,
        title = { Text(title, color = LocalPts.current.text) },
        text = { Text(text, color = LocalPts.current.subtext) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel, color = if (danger) DangerRed else LocalPts.current.accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = LocalPts.current.subtext) } },
    )
}

@Composable
fun EmptyBox(text: String) {
    PtsCard {
        Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
            Text(text, color = LocalPts.current.subtext, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Раскрывающаяся панель — аналог <details class="collapsible-panel">. */
@Composable
fun CollapsibleCard(title: String, startOpen: Boolean = false, content: @Composable () -> Unit) {
    var open by remember { mutableStateOf(startOpen) }
    val pts = LocalPts.current
    Column(
        Modifier.fillMaxWidth().padding(bottom = 14.dp)
            .clip(RoundedCornerShape(14.dp)).background(pts.card)
            .border(1.dp, pts.border, RoundedCornerShape(14.dp)),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, color = pts.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(if (open) "▴" else "▾", color = pts.subtext)
        }
        if (open) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) { content() }
    }
}

/** Чип вложения: 📎 имя файла, открытие по тапу. */
@Composable
fun FileChip(att: Attachment, onDelete: (() -> Unit)? = null) {
    val pts = LocalPts.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Row(
        Modifier.padding(end = 6.dp, top = 4.dp)
            .clip(RoundedCornerShape(8.dp)).background(pts.bg)
            .border(1.dp, pts.border, RoundedCornerShape(8.dp))
            .clickable { FilesUtil.openFile(ctx, att.fileName, att.origName) }
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.InsertDriveFile, null, tint = pts.accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            att.origName, color = pts.accent, fontSize = 12.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 180.dp),
        )
        if (onDelete != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Default.Close, "Удалить вложение", tint = DangerRed,
                modifier = Modifier.size(14.dp).clickable { onDelete() },
            )
        }
    }
}

/** Выпадающий список (аналог form-select). */
@Composable
fun DropdownField(
    label: String, options: List<String>, selected: String,
    modifier: Modifier = Modifier, onSelect: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val pts = LocalPts.current
    Box(modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        OutlinedTextField(
            value = selected, onValueChange = {}, readOnly = true,
            label = { Text(label, fontSize = 13.sp) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, null, tint = pts.subtext) },
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = pts.text),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = pts.accent, unfocusedBorderColor = pts.border,
                focusedLabelColor = pts.accent, unfocusedLabelColor = pts.subtext,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.matchParentSize().clickable { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = pts.card) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(opt, color = if (opt == selected) pts.accent else pts.text) },
                    onClick = { onSelect(opt); open = false },
                )
            }
        }
    }
}

/** Поле даты с календарём (аналог input type=date). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(value: String, onValue: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    var show by remember { mutableStateOf(false) }
    val pts = LocalPts.current
    Box(modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        OutlinedTextField(
            value = ru.promtechsnab.pts.util.Fmt.fmtDate(value).let { if (it == "—") "" else it },
            onValueChange = {}, readOnly = true,
            label = { Text(label, fontSize = 13.sp) },
            placeholder = { Text("ДД.ММ.ГГГГ", color = pts.subtext, fontSize = 14.sp) },
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = pts.text),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = pts.accent, unfocusedBorderColor = pts.border,
                focusedLabelColor = pts.accent, unfocusedLabelColor = pts.subtext,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.matchParentSize().clickable { show = true })
    }
    if (show) {
        val initial = ru.promtechsnab.pts.util.Fmt.normDate(value)
        val millis = try {
            if (initial.isNotEmpty()) LocalDate.parse(initial).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            else System.currentTimeMillis()
        } catch (_: Exception) { System.currentTimeMillis() }
        val state = rememberDatePickerState(initialSelectedDateMillis = millis)
        DatePickerDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                TextButton(onClick = {
                    val sel = state.selectedDateMillis
                    if (sel != null) {
                        val d = Instant.ofEpochMilli(sel).atZone(ZoneOffset.UTC).toLocalDate()
                        onValue(d.format(DateTimeFormatter.ISO_LOCAL_DATE))
                    }
                    show = false
                }) { Text("ОК", color = pts.accent) }
            },
            dismissButton = { TextButton(onClick = { show = false }) { Text("Отмена", color = pts.subtext) } },
        ) { DatePicker(state = state) }
    }
}

@Composable
fun SpacerH(h: Int = 8) = Spacer(Modifier.height(h.dp))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RowChips(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) { content() }
}
