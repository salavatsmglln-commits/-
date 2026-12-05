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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.promtechsnab.pts.data.AppSettings
import ru.promtechsnab.pts.util.Fmt
import ru.promtechsnab.pts.vm.AppVm

/** Настройки: Оформление / Производство и склад / Уведомления. */
@Composable
fun SettingsScreen(vm: AppVm) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    var section by remember { mutableStateOf("appearance") }

    PageTitle("Настройки")
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("appearance" to "Оформление", "production" to "Производство", "notifications" to "Уведомления").forEach { (key, label) ->
            val active = section == key
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                    .background(if (active) pts.accent else pts.card)
                    .border(1.dp, if (active) pts.accent else pts.border, RoundedCornerShape(10.dp))
                    .clickable { section = key }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, color = if (active) inkOn(pts.accent) else pts.subtext, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
    when (section) {
        "appearance" -> AppearanceSettings(vm)
        "production" -> ProductionSettings(vm)
        "notifications" -> NotificationSettings(vm)
    }
}

@Composable
private fun AppearanceSettings(vm: AppVm) {
    val pts = LocalPts.current
    val a = vm.appearance
    var pickKey by remember { mutableStateOf<String?>(null) }

    PtsCard {
        Text("Оформление", fontWeight = FontWeight.Bold, color = pts.text)
        Text(
            "Цвета рабочей области, меню и переписки — как в веб-версии. Настройки сохраняются на этом устройстве.",
            color = pts.subtext, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp),
        )
        SectionLabel("Рабочая область и меню")
        ColorRow("Фон страницы", "work", a) { pickKey = it }
        ColorRow("Текст приложения", "workText", a) { pickKey = it }
        ColorRow("Карточки", "workCard", a) { pickKey = it }
        ColorRow("Фон меню", "menu", a) { pickKey = it }
        ColorRow("Выбор вкладки · 1", "menuStart", a) { pickKey = it }
        ColorRow("Выбор вкладки · 2", "menuEnd", a) { pickKey = it }
        SectionLabel("Чаты и профили")
        ColorRow("Список чатов", "list", a) { pickKey = it }
        ColorRow("Шапка и профиль", "pane", a) { pickKey = it }
        ColorRow("Фон переписки", "chat", a) { pickKey = it }
        ColorRow("Панели и кнопки", "controls", a) { pickKey = it }
        ColorRow("Текст в чатах", "chatText", a) { pickKey = it }
        ColorRow("Акценты в чатах", "accent", a) { pickKey = it }
        ColorRow("Входящие", "incoming", a) { pickKey = it }
        ColorRow("Исходящие · 1", "outStart", a) { pickKey = it }
        ColorRow("Исходящие · 2", "outEnd", a) { pickKey = it }
        SectionLabel("Размер шрифта")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = a.fontSize.toFloat(), onValueChange = { vm.updateAppearance(a.copy(fontSize = it.toInt())) },
                valueRange = 12f..24f, steps = 11, modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = pts.accent, activeTrackColor = pts.accent),
            )
            Text("${a.fontSize}px", color = pts.text, fontSize = 13.sp, modifier = Modifier.width(48.dp))
        }
        SpacerH(6)
        OutlineBtn("Сбросить оформление", { vm.updateAppearance(Appearance()) }, color = DangerRed)
    }

    pickKey?.let { key ->
        ColorPickerDialog(
            title = key, initial = a.color(key),
            onPick = { hex -> vm.updateAppearance(a.with(key, hex)) },
            onDismiss = { pickKey = null },
        )
    }
}

@Composable
private fun ColorRow(label: String, key: String, a: Appearance, onPick: (String) -> Unit) {
    val pts = LocalPts.current
    Row(
        Modifier.fillMaxWidth().clickable { onPick(key) }.padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(parseColor(a.color(key))).border(1.dp, pts.border, CircleShape))
        Spacer(Modifier.width(10.dp))
        Text(label, color = pts.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(a.color(key), color = pts.subtext, fontSize = 12.sp)
    }
}

/** HSV-палитра: тон, насыщенность, яркость + HEX. */
@Composable
private fun ColorPickerDialog(title: String, initial: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val pts = LocalPts.current
    val hsv = remember(initial) {
        val f = FloatArray(3)
        android.graphics.Color.colorToHSV(android.graphics.Color.parseColor(initial), f)
        mutableStateOf(f)
    }
    fun hex(): String = String.format("#%06x", 0xFFFFFF and android.graphics.Color.HSVToColor(hsv.value))
    val presets = listOf("#0e1621", "#17212b", "#232e3c", "#182533", "#2b5278", "#3390ec", "#2aabee", "#4f46e5", "#7c3aed", "#10b981", "#f59e0b", "#ef4444", "#f5f7fa", "#8b95a5")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = pts.card,
        title = { Text("Цвет", color = pts.text) },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(8.dp)).background(parseColor(hex())))
                SpacerH(8)
                Text("Тон", color = pts.subtext, fontSize = 12.sp)
                Slider(
                    value = hsv.value[0],
                    onValueChange = { v -> hsv.value = hsv.value.copyOf().also { it[0] = v }; onPick(hex()) },
                    valueRange = 0f..360f,
                )
                Text("Насыщенность", color = pts.subtext, fontSize = 12.sp)
                Slider(
                    value = hsv.value[1],
                    onValueChange = { v -> hsv.value = hsv.value.copyOf().also { it[1] = v }; onPick(hex()) },
                    valueRange = 0f..1f,
                )
                Text("Яркость", color = pts.subtext, fontSize = 12.sp)
                Slider(
                    value = hsv.value[2],
                    onValueChange = { v -> hsv.value = hsv.value.copyOf().also { it[2] = v }; onPick(hex()) },
                    valueRange = 0f..1f,
                )
                SpacerH(6)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.take(7).forEach { p ->
                        Box(Modifier.size(28.dp).clip(CircleShape).background(parseColor(p)).border(1.dp, pts.border, CircleShape)
                            .clickable { onPick(p); onDismiss() })
                    }
                }
                SpacerH(6)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.drop(7).forEach { p ->
                        Box(Modifier.size(28.dp).clip(CircleShape).background(parseColor(p)).border(1.dp, pts.border, CircleShape)
                            .clickable { onPick(p); onDismiss() })
                    }
                }
                SpacerH(6)
                Text(hex(), color = pts.text, fontSize = 13.sp)
            }
        },
        confirmButton = { PtsButton("Готово", onClick = onDismiss) },
    )
}

@Composable
private fun ProductionSettings(vm: AppVm) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val s = rememberLoaded(vm.revision) { vm.repo.settings() } ?: AppSettings()
    PtsCard {
        Text("Производство и склад", fontWeight = FontWeight.Bold, color = pts.text, modifier = Modifier.padding(bottom = 8.dp))
        if (user.isAdmin) {
            var newHours by remember(s) { mutableStateOf(Fmt.fmtNum(s.newHours)) }
            var otpil by remember(s) { mutableStateOf(Fmt.fmtNum(s.otpilAdd)) }
            var zapas by remember(s) { mutableStateOf(Fmt.fmtNum(s.zapas)) }
            var poll by remember(s) { mutableStateOf(Fmt.fmtNum(s.chatPollSeconds)) }
            var warn by remember(s) { mutableStateOf(Fmt.fmtNum(s.stockWarningQty)) }
            Field(newHours, { newHours = it }, "Пометка «Новое», часов", numeric = true)
            MetaText("0 — отключить пометку.")
            Field(otpil, { otpil = it }, "Добавка на отпил, мм", numeric = true)
            Field(zapas, { zapas = it }, "Запас на чистовую, мм", numeric = true)
            Field(poll, { poll = it }, "Обновление чата, секунд", numeric = true)
            Field(warn, { warn = it }, "Порог предупреждения об остатке, шт.", numeric = true)
            MetaText("0 — не показывать предупреждение.")
            SpacerH(6)
            Text(
                "Отпил = L чист + ${Fmt.fmtNum(s.otpilAdd)} мм.\nL общ = (Отпил + ${Fmt.fmtNum(s.zapas)} мм) × (количество − в наличии).",
                color = pts.subtext, fontSize = 12.sp,
            )
            SpacerH(8)
            PtsButton("💾 Сохранить", modifier = Modifier.fillMaxWidth()) {
                val values = mapOf(
                    "new_hours" to newHours, "otpil_add" to otpil, "zapas" to zapas,
                    "chat_poll_seconds" to poll, "stock_warning_qty" to warn,
                )
                vm.actMsg("✔ Настройки сохранены.") { vm.repo.saveSettings(values); null }
            }
        } else {
            Text(
                "Пометка «Новое»: ${Fmt.fmtNum(s.newHours)} ч.\nДобавка на отпил: ${Fmt.fmtNum(s.otpilAdd)} мм; запас между деталями: ${Fmt.fmtNum(s.zapas)} мм.",
                color = pts.subtext, fontSize = 13.sp,
            )
        }
    }
    PtsCard {
        Text("Полезно знать", fontWeight = FontWeight.Bold, color = pts.text, modifier = Modifier.padding(bottom = 6.dp))
        Text(
            "Остаток со склада резервируется для заказа и списывается при его завершении.\nОдинаковые названия складских позиций и излишки объединяются.",
            color = pts.subtext, fontSize = 13.sp,
        )
    }
}

@Composable
private fun NotificationSettings(vm: AppVm) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val prefs = rememberLoaded(vm.revision, user.id) { vm.repo.notificationPrefs(user.id) }
        ?: ru.promtechsnab.pts.data.NotificationPrefs()
    PtsCard {
        Text("Уведомления", fontWeight = FontWeight.Bold, color = pts.text)
        Text("Выберите, о каких событиях сообщать на этом устройстве.", color = pts.subtext, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
        SectionLabel("Чаты")
        NotifRow("Общий чат", "Важные сообщения общего чата · включено всегда", true, locked = true) {}
        NotifRow("Личные чаты", "Новые сообщения от коллег", prefs.personalChat) { vm.act { vm.repo.setNotificationPref(user.id, "personal_chat", it) } }
        NotifRow("Групповые чаты", "Новые сообщения в рабочих группах", prefs.groupChat) { vm.act { vm.repo.setNotificationPref(user.id, "group_chat", it) } }
        SectionLabel("Рабочие события")
        NotifRow("Новый заказ", "Когда коллега добавляет заказ", prefs.workNewOrder) { vm.act { vm.repo.setNotificationPref(user.id, "work_new_order", it) } }
        NotifRow("Просроченный заказ", "Когда срок заказа истёк, а он ещё не завершён", prefs.workOverdue) { vm.act { vm.repo.setNotificationPref(user.id, "work_overdue", it) } }
        NotifRow("Завершённый заказ", "Когда заказ отмечен как выполненный", prefs.workCompleted) { vm.act { vm.repo.setNotificationPref(user.id, "work_completed", it) } }
        NotifRow("Закуп", "Когда добавлен новый пункт закупки", prefs.workNeeds) { vm.act { vm.repo.setNotificationPref(user.id, "work_needs", it) } }
        NotifRow("График и табель", "Когда обновлён график работы", prefs.workSchedule) { vm.act { vm.repo.setNotificationPref(user.id, "work_schedule", it) } }
    }
}

@Composable
private fun NotifRow(title: String, subtitle: String, checked: Boolean, locked: Boolean = false, onChange: (Boolean) -> Unit) {
    val pts = LocalPts.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = pts.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(subtitle, color = pts.subtext, fontSize = 12.sp)
        }
        Switch(
            checked = checked, onCheckedChange = if (locked) null else onChange, enabled = !locked,
            colors = SwitchDefaults.colors(checkedTrackColor = pts.accent),
        )
    }
}
