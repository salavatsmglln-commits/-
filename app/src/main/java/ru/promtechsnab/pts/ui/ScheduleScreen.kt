package ru.promtechsnab.pts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.promtechsnab.pts.data.ScheduleMeta
import ru.promtechsnab.pts.data.TimesheetArchive
import ru.promtechsnab.pts.data.TimesheetWorker
import ru.promtechsnab.pts.data.addTimesheetWorker
import ru.promtechsnab.pts.data.clearTimesheetNow
import ru.promtechsnab.pts.data.createTab
import ru.promtechsnab.pts.data.clearTimesheetToArchive
import ru.promtechsnab.pts.data.deleteTimesheetArchive
import ru.promtechsnab.pts.data.deleteTimesheetWorker
import ru.promtechsnab.pts.data.editTimesheetWorker
import ru.promtechsnab.pts.data.exportCsv
import ru.promtechsnab.pts.data.restoreTimesheet
import ru.promtechsnab.pts.data.saveScheduleMeta
import ru.promtechsnab.pts.data.saveTimesheet
import ru.promtechsnab.pts.data.saveTimesheetConfig
import ru.promtechsnab.pts.data.scheduleMeta
import ru.promtechsnab.pts.data.shareCsv
import ru.promtechsnab.pts.data.timesheetArchives
import ru.promtechsnab.pts.data.timesheetWorkers
import ru.promtechsnab.pts.data.tsRows
import ru.promtechsnab.pts.util.DayCell
import ru.promtechsnab.pts.util.Fmt
import ru.promtechsnab.pts.util.Notify
import ru.promtechsnab.pts.vm.AppVm

/** График смен и табель: смены 1/2/3/В/О/Б, доп. часы 1–8, архивы. */
@Composable
fun ScheduleScreen(vm: AppVm) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val ctx = LocalContext.current
    val meta = rememberLoaded(vm.revision) { vm.repo.scheduleMeta() }
    val workers = rememberLoaded(vm.revision) { vm.repo.timesheetWorkers() } ?: emptyList()
    val archives = rememberLoaded(vm.revision) { vm.repo.timesheetArchives() } ?: emptyList()
    val allUsers = rememberLoaded(vm.revision) { vm.repo.allUsers() } ?: emptyList()
    val m = meta ?: return

    PageTitle("График и табель")

    // ---- Смены ----
    PtsCard {
        Text("График смен", fontWeight = FontWeight.Bold, color = pts.text, modifier = Modifier.padding(bottom = 6.dp))
        if (user.isAdmin) {
            var periodTitle by remember(m.periodTitle) { mutableStateOf(m.periodTitle) }
            var s1 by remember(m.shift1Info) { mutableStateOf(m.shift1Info) }
            var s2 by remember(m.shift2Info) { mutableStateOf(m.shift2Info) }
            var s3 by remember(m.shift3Info) { mutableStateOf(m.shift3Info) }
            val staff = remember(m) {
                mutableStateOf(listOf(m.shift1Staff.toSet(), m.shift2Staff.toSet(), m.shift3Staff.toSet()))
            }
            Field(periodTitle, { periodTitle = it }, "Период")
            Field(s1, { s1 = it }, "1 смена")
            Field(s2, { s2 = it }, "2 смена")
            Field(s3, { s3 = it }, "3 смена")
            listOf(s1, s2, s3).forEachIndexed { i, info ->
                SectionLabel("Сотрудники · ${i + 1} смена")
                allUsers.forEach { u ->
                    val picked = u.id in staff.value[i]
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .background(if (picked) pts.accent.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable {
                                val cur = staff.value.toMutableList()
                                cur[i] = if (picked) cur[i] - u.id else cur[i] + u.id
                                staff.value = cur
                            }.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = picked, onCheckedChange = null,
                            colors = CheckboxDefaults.colors(checkedColor = pts.accent),
                        )
                        Avatar(u, 26)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("${u.lastName} ${u.firstName}", color = pts.text, fontSize = 13.sp)
                            Text(u.position.ifEmpty { u.role }, color = pts.subtext, fontSize = 11.sp)
                        }
                    }
                }
            }
            SpacerH(8)
            PtsButton("💾 Сохранить график", modifier = Modifier.fillMaxWidth()) {
                val cP = periodTitle; val c1 = s1; val c2 = s2; val c3 = s3
                val st = staff.value.map { it.toList() }
                vm.act {
                    vm.repo.saveScheduleMeta(cP, c1, c2, c3, st)
                    Notify.workEvent(vm.repo, "work_schedule", "График обновлён", "Изменён график смен", "schedule")
                }
            }
        } else {
            Text("Период: ${m.periodTitle}", color = pts.text, fontWeight = FontWeight.SemiBold)
            listOf(m.shift1Info to m.shift1Staff, m.shift2Info to m.shift2Staff, m.shift3Info to m.shift3Staff).forEachIndexed { i, (info, ids) ->
                SpacerH(8)
                Text("${i + 1}. $info", color = pts.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                val staffUsers = allUsers.filter { it.id in ids }
                if (staffUsers.isEmpty()) MetaText("не назначены")
                staffUsers.forEach { u ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                        Avatar(u, 22); Spacer(Modifier.width(6.dp))
                        Text("${u.lastName} ${u.firstName}", color = pts.text, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    // ---- Настройка периода табеля ----
    if (user.isAdmin) {
        PtsCard {
            Text("Период табеля", fontWeight = FontWeight.Bold, color = pts.text, modifier = Modifier.padding(bottom = 6.dp))
            var start by remember(m.tsStartDate) { mutableStateOf(m.tsStartDate) }
            var days by remember(m.tsDays) { mutableStateOf(m.tsDays.toString()) }
            DateField(start, { start = it }, "Дата начала")
            Field(days, { days = it }, "Количество дней (1–31)", numeric = true)
            Text(Fmt.periodLabel(Fmt.normDate(start), days.toIntOrNull() ?: 16), color = pts.subtext, fontSize = 12.sp)
            SpacerH(6)
            PtsButton("Применить", onClick = {
                val cS = start; val cD = days
                vm.act {
                    vm.repo.saveTimesheetConfig(cS, cD)
                    Notify.workEvent(vm.repo, "work_schedule", "Табель обновлён", "Изменён период табеля", "tsconfig")
                }
            })
        }
        CollapsibleCard("➕ Сотрудник в табель") {
            var name by remember { mutableStateOf("") }
            var position by remember { mutableStateOf("") }
            Field(name, { name = it }, "ФИО…")
            Field(position, { position = it }, "Должность / разряд…")
            PtsButton("Добавить строку", modifier = Modifier.fillMaxWidth(), enabled = name.isNotBlank()) {
                val cN = name; val cP = position
                vm.act { vm.repo.addTimesheetWorker(cN, cP) }
                name = ""; position = ""
            }
        }
    }

    // ---- Табель ----
    TimesheetCard(vm, m, workers)

    // ---- Архивы ----
    if (archives.isNotEmpty()) {
        PtsCard {
            Text("Архив табелей", fontWeight = FontWeight.Bold, color = pts.text, modifier = Modifier.padding(bottom = 8.dp))
            archives.forEach { a -> ArchiveRow(vm, a) }
        }
    }
}

@Composable
private fun TimesheetCard(vm: AppVm, m: ScheduleMeta, workers: List<TimesheetWorker>) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val ctx = LocalContext.current
    val dates = remember(m.tsStartDate, m.tsDays) { Fmt.makeTsDates(m.tsStartDate, m.tsDays) }
    // Редактируемая копия отметок
    val cells = remember(workers, m.tsDays) {
        mutableStateOf(workers.associate { w -> w.id to w.days.mapValues { it.value.copy() }.toMutableMap() })
    }
    var pick by remember { mutableStateOf<Triple<Long, Int, String>?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmArchive by remember { mutableStateOf(false) }
    var editWorkerDialogState by remember { mutableStateOf<TimesheetWorker?>(null) }
    var deleteWorkerState by remember { mutableStateOf<Long?>(null) }

    PtsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Табель смен (${m.tsDays} дн.)", fontWeight = FontWeight.Bold, color = pts.text)
                Text(Fmt.periodLabel(m.tsStartDate, m.tsDays), color = pts.subtext, fontSize = 12.sp)
            }
            OutlineBtn("⬇ CSV", {
                vm.io({
                    val ws = vm.repo.timesheetWorkers()
                    val (header, rows) = tsRows(ws, m.tsDays)
                    val first = listOf<Any?>(m.periodTitle, Fmt.periodLabel(m.tsStartDate, m.tsDays)) + List(header.size - 2) { "" }
                    vm.repo.exportCsv(ctx, "timesheet.csv", first.map { it.toString() }, listOf(header.map { it as Any? }) + rows)
                }) { path -> vm.repo.shareCsv(ctx, path) }
            })
        }
        Text("Смена: 1/2/3/В/О/Б. Дополнительные часы: 1–8. Нажмите на ячейку, чтобы выбрать значение.", color = pts.subtext, fontSize = 11.sp, modifier = Modifier.padding(vertical = 6.dp))

        if (workers.isEmpty()) {
            Text("В табеле пока нет сотрудников.", color = pts.subtext, fontSize = 13.sp)
        } else {
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                // Шапка
                Row {
                    TsHeadCell("ФИО", 150)
                    dates.forEach { d -> TsHeadCell("${d.label}\n${d.wd}", 52) }
                    TsHeadCell("Смен", 46)
                    TsHeadCell("+Часов", 52)
                }
                workers.forEach { w ->
                    val wCells = cells.value[w.id] ?: mutableMapOf()
                    val (totalShifts, totalExtra) = Fmt.calcTotals(wCells)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.width(150.dp).padding(vertical = 4.dp, horizontal = 4.dp)) {
                            Text(w.workerName, color = pts.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            if (w.position.isNotEmpty()) Text(w.position, color = pts.subtext, fontSize = 10.sp, maxLines = 1)
                            if (user.isAdmin) {
                                Row {
                                    Text("✎", color = pts.accent, fontSize = 12.sp, modifier = Modifier.clickable { editWorkerDialogState = w }.padding(end = 8.dp))
                                    Text("✖", color = DangerRed, fontSize = 12.sp, modifier = Modifier.clickable { deleteWorkerState = w.id })
                                }
                            }
                        }
                        dates.forEach { d ->
                            val cell = wCells[d.n.toString()] ?: DayCell()
                            Column(
                                Modifier.width(52.dp).padding(2.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(pts.bg)
                                    .border(1.dp, pts.border, RoundedCornerShape(6.dp))
                                    .clickable(enabled = user.isAdmin) { pick = Triple(w.id, d.n, "s") }
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(cell.s.ifEmpty { "—" }, color = if (cell.s.isNotEmpty()) pts.text else pts.subtext, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    if (cell.h.isNotEmpty()) "+${cell.h}" else "+ч",
                                    color = if (cell.h.isNotEmpty()) MadeBlue else pts.subtext.copy(alpha = 0.5f), fontSize = 10.sp,
                                    modifier = Modifier.clickable(enabled = user.isAdmin) { pick = Triple(w.id, d.n, "h") },
                                )
                            }
                        }
                        TsValueCell(totalShifts.toString(), 46, pts.text)
                        TsValueCell("+${Fmt.fmtNum(totalExtra)}ч", 52, MadeBlue)
                    }
                }
                // Итого
                val totalShifts = workers.sumOf { Fmt.calcTotals(cells.value[it.id] ?: emptyMap()).first }
                val totalExtra = workers.sumOf { Fmt.calcTotals(cells.value[it.id] ?: emptyMap()).second }
                Row(
                    Modifier.background(pts.accent.copy(alpha = 0.1f)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(150.dp).padding(6.dp)) { Text("ИТОГО по цеху", color = pts.text, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    dates.forEach { Box(Modifier.width(52.dp)) }
                    TsValueCell(totalShifts.toString(), 46, pts.text)
                    TsValueCell("+${Fmt.fmtNum(totalExtra)}ч", 52, MadeBlue)
                }
            }
            if (user.isAdmin) {
                SpacerH(10)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlineBtn("Очистить", { confirmClear = true }, color = DangerRed)
                    OutlineBtn("В архив", { confirmArchive = true }, color = StatusWork)
                    PtsButton("💾 Сохранить", onClick = {
                        val snapshot = cells.value.mapValues { (_, days) -> days.mapValues { it.value.copy() } }
                        vm.act { vm.repo.saveTimesheet(snapshot) }
                    })
                }
            }
        }
    }

    // Диалог выбора значения ячейки
    pick?.let { (wid, day, kind) ->
        val options = if (kind == "s") listOf("—", "1", "2", "3", "В", "О", "Б") else listOf("—", "1", "2", "3", "4", "5", "6", "7", "8")
        AlertDialog(
            onDismissRequest = { pick = null },
            containerColor = pts.card,
            title = { Text(if (kind == "s") "Смена" else "Дополнительные часы", color = pts.text) },
            text = {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.forEach { opt ->
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(pts.bg)
                                .border(1.dp, pts.accent.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .clickable {
                                    val map = cells.value.toMutableMap()
                                    val days = (map[wid] ?: mutableMapOf()).toMutableMap()
                                    val cur = days[day.toString()] ?: DayCell()
                                    val v = if (opt == "—") "" else opt
                                    days[day.toString()] = if (kind == "s") cur.copy(s = v) else cur.copy(h = v)
                                    map[wid] = days
                                    cells.value = map
                                    pick = null
                                },
                            contentAlignment = Alignment.Center,
                        ) { Text(opt, color = pts.text, fontWeight = FontWeight.Bold) }
                    }
                }
            },
            confirmButton = { OutlineBtn("Закрыть", { pick = null }) },
        )
    }

    // Диалоги редактирования/удаления сотрудника
    editWorkerDialogState?.let { w ->
        var name by remember(w.id) { mutableStateOf(w.workerName) }
        var position by remember(w.id) { mutableStateOf(w.position) }
        AlertDialog(
            onDismissRequest = { editWorkerDialogState = null },
            containerColor = pts.card,
            title = { Text("Изменить сотрудника табеля", color = pts.text) },
            text = {
                Column {
                    Field(name, { name = it }, "ФИО")
                    Field(position, { position = it }, "Должность")
                }
            },
            confirmButton = {
                PtsButton("Сохранить", onClick = {
                    val cN = name; val cP = position
                    vm.act { vm.repo.editTimesheetWorker(w.id, cN, cP) }
                    editWorkerDialogState = null
                })
            },
            dismissButton = { OutlineBtn("Отмена", { editWorkerDialogState = null }) },
        )
    }
    deleteWorkerState?.let { id ->
        ConfirmDialog(
            "Убрать сотрудника", "Убрать сотрудника из табеля?", "Убрать", true,
            { vm.act { vm.repo.deleteTimesheetWorker(id) }; deleteWorkerState = null },
            { deleteWorkerState = null },
        )
    }
    if (confirmClear) ConfirmDialog(
        "Очистить табель", "Очистить все отметки табеля без создания архива? Сотрудники останутся в табеле.", "Очистить", true,
        { vm.act { vm.repo.clearTimesheetNow() }; confirmClear = false }, { confirmClear = false },
    )
    if (confirmArchive) ConfirmDialog(
        "Сохранить в архив", "Очистить табель и сохранить его текущие данные в архив?", "В архив", false,
        { vm.act { vm.repo.clearTimesheetToArchive() }; confirmArchive = false }, { confirmArchive = false },
    )
}

@Composable
private fun TsHeadCell(text: String, width: Int) {
    Box(
        Modifier.width(width.dp).padding(2.dp).height(40.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = LocalPts.current.subtext, fontSize = 10.sp, textAlign = TextAlign.Center, lineHeight = 12.sp) }
}

@Composable
private fun TsValueCell(text: String, width: Int, color: androidx.compose.ui.graphics.Color) {
    Box(Modifier.width(width.dp).padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
        Text(text, color = color, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
private fun ArchiveRow(vm: AppVm, a: TimesheetArchive) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(a.label, color = pts.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        MetaText("${a.periodTitle} · ${a.daysCount} дн. · сохранён ${a.createdAt}")
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlineBtn("⬇ CSV", {
                vm.io({
                    val (header, rows) = tsRows(a.workers, a.daysCount)
                    val first = listOf<Any?>(a.label, a.periodTitle) + List(header.size - 2) { "" }
                    vm.repo.exportCsv(ctx, "timesheet_archive_${a.id}.csv", first.map { it.toString() }, listOf(header.map { it as Any? }) + rows)
                }) { path -> vm.repo.shareCsv(ctx, path) }
            })
            OutlineBtn(if (open) "▴ Свернуть" else "▾ Открыть", { open = !open })
            if (user.isAdmin) {
                OutlineBtn("↩ В текущий", { confirmRestore = true }, color = StatusDone)
                OutlineBtn("✖", { confirmDelete = true }, color = DangerRed)
            }
        }
        if (open) {
            val dates = Fmt.makeTsDates(a.startDate, a.daysCount)
            Column(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp)) {
                Row {
                    TsHeadCell("ФИО", 140)
                    dates.forEach { d -> TsHeadCell("${d.label}\n${d.wd}", 48) }
                    TsHeadCell("Смен", 44)
                    TsHeadCell("+Часов", 50)
                }
                a.workers.forEach { w ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(140.dp).padding(4.dp)) {
                            Text(w.workerName, color = pts.text, fontSize = 11.sp, maxLines = 2)
                        }
                        dates.forEach { d ->
                            val cell = w.days[d.n.toString()] ?: DayCell()
                            Box(Modifier.width(48.dp).padding(2.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(cell.s.ifEmpty { "—" }, color = pts.text, fontSize = 11.sp)
                                    if (cell.h.isNotEmpty()) Text("+${cell.h}ч", color = MadeBlue, fontSize = 9.sp)
                                }
                            }
                        }
                        TsValueCell(w.totalShifts.toString(), 44, pts.text)
                        TsValueCell("+${Fmt.fmtNum(w.totalExtra)}ч", 50, MadeBlue)
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(1.dp).background(pts.border))
    }
    if (confirmRestore) ConfirmDialog(
        "Восстановить табель", "Заменить текущий табель этим архивом?", "Восстановить", false,
        { vm.act { vm.repo.restoreTimesheet(a.id) }; confirmRestore = false }, { confirmRestore = false },
    )
    if (confirmDelete) ConfirmDialog(
        "Удалить архив", "Удалить этот табель из архива?", "Удалить", true,
        { vm.act { vm.repo.deleteTimesheetArchive(a.id) }; confirmDelete = false }, { confirmDelete = false },
    )
}

/** Экран создания вкладки. */
@Composable
fun NewTabScreen(vm: AppVm) {
    val pts = LocalPts.current
    PageTitle("➕ Новая вкладка")
    PtsCard {
        var name by remember { mutableStateOf("") }
        Field(name, { name = it }, "Название вкладки")
        PtsButton("Создать вкладку", modifier = Modifier.fillMaxWidth(), enabled = name.isNotBlank()) {
            val cN = name
            vm.io({ vm.repo.createTab(cN) }) { slug ->
                if (slug != null) vm.tab = slug
                vm.refresh()
            }
            name = ""
        }
    }
}
