package ru.promtechsnab.pts.ui

import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import ru.promtechsnab.pts.data.NON_TASK_TABS
import ru.promtechsnab.pts.data.ORDERS_HEADER
import ru.promtechsnab.pts.data.Product
import ru.promtechsnab.pts.data.STATUSES
import ru.promtechsnab.pts.data.Task
import ru.promtechsnab.pts.data.TaskFilter
import ru.promtechsnab.pts.data.addTask
import ru.promtechsnab.pts.data.addTaskComment
import ru.promtechsnab.pts.data.changeStatus
import ru.promtechsnab.pts.data.clearCompletedTasks
import ru.promtechsnab.pts.data.confirmTask
import ru.promtechsnab.pts.data.customTabs
import ru.promtechsnab.pts.data.deleteTab
import ru.promtechsnab.pts.data.deleteTask
import ru.promtechsnab.pts.data.editTask
import ru.promtechsnab.pts.data.exportCsv
import ru.promtechsnab.pts.data.exportOrders
import ru.promtechsnab.pts.data.productCatalog
import ru.promtechsnab.pts.data.setMadeQty
import ru.promtechsnab.pts.data.settleDebt
import ru.promtechsnab.pts.data.shareCsv
import ru.promtechsnab.pts.data.stockSuggestions
import ru.promtechsnab.pts.data.taskCustomers
import ru.promtechsnab.pts.data.tasks
import ru.promtechsnab.pts.util.FilesUtil
import ru.promtechsnab.pts.util.Fmt
import ru.promtechsnab.pts.vm.AppVm

/** Раздел заказов: списки «Заказы / Просроченные / Долг / Завершённые / вкладки». */
@Composable
fun TasksScreen(vm: AppVm, tab: String) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val ctx = LocalContext.current
    if (tab in NON_TASK_TABS) return

    var filter by remember(tab) { mutableStateOf(TaskFilter(tab = tab)) }
    val tasks = rememberLoaded(vm.revision, filter) { vm.repo.tasks(filter) } ?: emptyList()
    val customers = rememberLoaded(vm.revision) { vm.repo.taskCustomers() } ?: emptyList()
    val tabObj = rememberLoaded(vm.revision) { vm.repo.customTabs() }.orEmpty().find { it.slug == tab }
    val canAdd = user.isAdmin && tab !in listOf("overdue", "completed", "debt")

    val title = when (tab) {
        "overdue" -> "Просроченные заказы"
        "completed" -> "Завершённые заказы"
        "debt" -> "Долги"
        else -> tabObj?.name?.let { "📁 $it" } ?: "Заказы"
    }
    PageTitle(title)

    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.End) {
        if (tab == "completed" && user.isAdmin && tasks.isNotEmpty()) {
            var confirm by remember { mutableStateOf(false) }
            OutlineBtn("🗑 Очистить архив", { confirm = true }, color = DangerRed)
            if (confirm) ConfirmDialog(
                "Очистить архив", "Удалить все завершённые заказы из архива?", "Удалить", true,
                { vm.act { vm.repo.clearCompletedTasks() }; confirm = false }, { confirm = false },
            )
        }
        if (tabObj != null && user.isAdmin) {
            var confirm by remember { mutableStateOf(false) }
            OutlineBtn("🗑 Удалить вкладку", { confirm = true }, color = DangerRed)
            if (confirm) ConfirmDialog(
                "Удалить вкладку", "Удалить эту вкладку и все её заказы?", "Удалить", true,
                { vm.act { vm.repo.deleteTab(tabObj.id) }; vm.tab = "tasks"; confirm = false }, { confirm = false },
            )
        }
    }

    // ---- Поиск и фильтры ----
    CollapsibleCard("🔎 Поиск и фильтры") {
        var q by remember(filter) { mutableStateOf(filter.q) }
        var customer by remember(filter) { mutableStateOf(filter.customer) }
        var status by remember(filter) { mutableStateOf(filter.status) }
        var from by remember(filter) { mutableStateOf(filter.dateFrom) }
        var to by remember(filter) { mutableStateOf(filter.dateTo) }
        Field(q, { q = it }, "Поиск", placeholder = "Название / заказчик / металл…")
        DropdownField("Заказчик", listOf("Все") + customers, if (customer.isEmpty()) "Все" else customer) {
            customer = if (it == "Все") "" else it
        }
        DropdownField("Статус", listOf("Раздел целиком") + STATUSES, if (status.isEmpty()) "Раздел целиком" else status) {
            status = if (it == "Раздел целиком") "" else it
        }
        DateField(from, { from = it }, "Срок с")
        DateField(to, { to = it }, "Срок по")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PtsButton("Найти", onClick = { filter = filter.copy(q = q, customer = customer, status = status, dateFrom = from, dateTo = to) })
            OutlineBtn("Сбросить", { filter = TaskFilter(tab = tab) })
        }
        SpacerH(6)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlineBtn("⬇ CSV", {
                vm.io({
                    val rows = vm.repo.exportOrders(filter)
                    vm.repo.exportCsv(ctx, "orders.csv", ORDERS_HEADER, rows)
                }) { path -> vm.repo.shareCsv(ctx, path) }
            })
            Text("Найдено: ${tasks.size}", color = pts.subtext, fontSize = 13.sp)
        }
        SpacerH(6)
        // Сортировка
        val sortOptions = listOf("По умолчанию", "№", "Изделие", "Кол-во", "Изготовлено", "Заказчик", "Срок сдачи")
        val sortKeys = listOf("", "id", "title", "quantity", "made_qty", "customer", "deadline")
        val currentIdx = sortKeys.indexOf(filter.sort).coerceAtLeast(0)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                DropdownField("Сортировка", sortOptions, sortOptions[currentIdx]) { label ->
                    val key = sortKeys[sortOptions.indexOf(label)]
                    filter = filter.copy(sort = key, dir = "asc")
                }
            }
            OutlineBtn(if (filter.dir == "asc") "↑ По возрастанию" else "↓ По убыванию", {
                filter = filter.copy(dir = if (filter.dir == "asc") "desc" else "asc")
            })
        }
    }

    // ---- Добавление заказа ----
    if (canAdd) {
        AddTaskPanel(vm, tab)
    }

    // ---- Список заказов ----
    if (tasks.isEmpty()) {
        EmptyBox("Заказов в этом разделе пока нет.")
    } else {
        tasks.forEachIndexed { index, task ->
            TaskCard(vm, task, index + 1, tab)
        }
    }
}

/** Панель «➕ Добавить заказ» с авторасчётом отпила и L общ. */
@Composable
private fun AddTaskPanel(vm: AppVm, tab: String) {
    val pts = LocalPts.current
    val ctx = LocalContext.current
    val prefill = vm.prefill
    val catalog = rememberLoaded(vm.revision) { vm.repo.productCatalog() } ?: emptyList()
    val stock = rememberLoaded(vm.revision) { vm.repo.stockSuggestions() } ?: emptyList()
    val settings = rememberLoaded(vm.revision) { vm.repo.settings() } ?: ru.promtechsnab.pts.data.AppSettings()

    var title by remember(prefill) { mutableStateOf(prefill?.title ?: "") }
    var quantity by remember { mutableStateOf("") }
    var available by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf("") }
    var customer by remember(prefill) { mutableStateOf(prefill?.customer ?: "") }
    var metal by remember(prefill) { mutableStateOf(prefill?.metal ?: "") }
    var lClean by remember(prefill) { mutableStateOf(prefill?.lClean?.let { if (it > 0) Fmt.fmtNum(it) else "" } ?: "") }
    var comment by remember(prefill) { mutableStateOf(prefill?.comment ?: "") }
    var files by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        files = files + uris
    }

    val required = Fmt.resolveRequired(quantity, "")
    val avail = Fmt.parseNum(available)
    val lc = Fmt.parseNum(lClean)
    val (otpil, lTotal) = Fmt.calcLengths(lc, required, avail, settings.otpilAdd, settings.zapas)
    val stockMatch = stock.find { it.title.equals(title.trim(), ignoreCase = true) }
    val productMatches = if (title.length >= 2) catalog.filter { it.title.contains(title.trim(), ignoreCase = true) }.take(4) else emptyList()

    CollapsibleCard("➕ Добавить заказ", startOpen = prefill != null) {
        if (prefill != null) {
            Box(
                Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(8.dp))
                    .background(pts.accent.copy(alpha = 0.12f)).padding(10.dp),
            ) { Text("Данные изделия «${prefill.title}» заполнены из базы. Количество укажите вручную.", color = pts.accent, fontSize = 12.sp) }
        }
        Field(title, { title = it }, "Наименование *")
        if (productMatches.isNotEmpty() && productMatches.any { !it.title.equals(title.trim(), true) }) {
            Column(Modifier.padding(bottom = 6.dp)) {
                productMatches.forEach { p ->
                    Text(
                        "📋 ${p.title} · ${p.customer.ifEmpty { "без заказчика" }}${if (p.metal.isNotEmpty()) " · ${p.metal}" else ""}",
                        color = pts.accent, fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth().clickable {
                            title = p.title; customer = p.customer; metal = p.metal; comment = p.comment
                            lClean = if (p.lClean > 0) Fmt.fmtNum(p.lClean) else ""
                        }.padding(vertical = 3.dp),
                    )
                }
            }
        }
        Field(quantity, { quantity = it }, "Количество *", placeholder = "100 шт.")
        Field(available, { available = it }, "В наличии, шт.", numeric = true, placeholder = "0")
        if (stockMatch != null) {
            Text(
                "📦 На складе: ${stockMatch.quantity} (свободно ${Fmt.fmtNum(stockMatch.availableQty)})",
                color = pts.accent, fontSize = 12.sp,
                modifier = Modifier.clickable {
                    val need = if (required > 0) minOf(required, stockMatch.availableQty) else stockMatch.availableQty
                    available = Fmt.fmtNum(need)
                }.padding(bottom = 6.dp),
            )
        }
        DateField(deadline, { deadline = it }, "Изготовить до")
        Field(customer, { customer = it }, "Заказчик")
        Field(metal, { metal = it }, "Металл / материал", placeholder = "Например: сталь 45")
        Field(lClean, { lClean = it }, "L чист, мм", numeric = true, placeholder = "0")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { Field(if (otpil > 0) Fmt.fmtNum(otpil) else "", {}, "Отпил, мм", readOnly = true) }
            Box(Modifier.weight(1f)) { Field(if (lTotal > 0) Fmt.fmtLength(lTotal) else "", {}, "L общ", readOnly = true) }
        }
        Field(comment, { comment = it }, "Описание / примечание")
        FilePickerRow(files, { picker.launch(arrayOf("*/*")) }, { files = files - it })
        SpacerH(4)
        PtsButton("В производство", modifier = Modifier.fillMaxWidth().height(46.dp), enabled = title.isNotBlank() && quantity.isNotBlank()) {
            val f = files
            val cTitle = title; val cQty = quantity; val cAvail = available; val cDeadline = deadline
            val cCustomer = customer; val cMetal = metal; val cComment = comment; val cLClean = lClean
            val u = vm.user!!
            vm.act {
                val saved = FilesUtil.saveUploads(ctx, f)
                vm.repo.addTask(u, tab, cTitle, cQty, cAvail, cDeadline, cCustomer, cMetal, cComment, cLClean, saved)
            }
            title = ""; quantity = ""; available = ""; deadline = ""; customer = ""; metal = ""; lClean = ""; comment = ""
            files = emptyList()
            vm.prefill = null
        }
        SpacerH(6)
        Text(
            "Отпил = L чист + ${Fmt.fmtNum(settings.otpilAdd)} мм. L общ = (Отпил + ${Fmt.fmtNum(settings.zapas)} мм) × количество деталей к изготовлению. Значение L общ от 1000 мм отображается в метрах.",
            color = pts.subtext, fontSize = 12.sp,
        )
    }
}

@Composable
fun FilePickerRow(files: List<Uri>, onPick: () -> Unit, onRemove: (Uri) -> Unit) {
    val pts = LocalPts.current
    val ctx = LocalContext.current
    Column(Modifier.padding(bottom = 8.dp)) {
        Row(
            Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, pts.border, RoundedCornerShape(8.dp))
                .clickable { onPick() }.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.AttachFile, null, tint = pts.accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (files.isEmpty()) "Прикрепить файлы" else "Файлов: ${files.size} · добавить ещё", color = pts.accent, fontSize = 13.sp)
        }
        files.forEach { uri ->
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(FilesUtil.displayName(ctx, uri), color = pts.subtext, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Icon(Icons.Default.Close, "Убрать", tint = DangerRed, modifier = Modifier.size(16.dp).clickable { onRemove(uri) })
            }
        }
    }
}

/** Карточка заказа — порт строки таблицы tasks-table. */
@Composable
private fun TaskCard(vm: AppVm, t: Task, number: Int, tab: String) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    var expanded by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmSettle by remember { mutableStateOf(false) }

    val accentBar = when {
        t.status == "Долг" -> StatusWork
        t.isNew -> StatusNew
        else -> Color.Transparent
    }
    Column(
        Modifier.fillMaxWidth().padding(bottom = 10.dp)
            .clip(RoundedCornerShape(12.dp)).background(pts.card)
            .border(1.dp, if (t.isNew) StatusNew.copy(alpha = 0.5f) else pts.border, RoundedCornerShape(12.dp)),
    ) {
        Row {
            Column(Modifier.weight(1f).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$number", color = pts.subtext, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text(t.title, color = pts.text, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    if (t.isNew) { Spacer(Modifier.width(6.dp)); NewBadge() }
                }
                if (t.metal.isNotEmpty()) MetaText("Металл: ${t.metal}")
                if (t.lClean > 0) MetaText("L чист: ${Fmt.fmtNum(t.lClean)} мм · L общ: ${Fmt.fmtLength(t.lTotal)}")
                if (t.availableQty > 0) MetaText(
                    "В наличии: ${Fmt.fmtNum(t.availableQty)} шт." +
                        if (t.stockUsedQty > 0) " · со склада: ${Fmt.fmtNum(t.stockUsedQty)}" else "",
                )
                if (t.comment.isNotEmpty()) MetaText("Примечание: ${t.comment}")
                if (t.confirmNote.isNotEmpty()) MetaText(t.confirmNote, color = MadeBlue)

                SpacerH(6)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Text("Кол-во", fontSize = 10.sp, color = pts.subtext)
                        Text(Fmt.displayQuantity(t.quantity), color = pts.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Column {
                        Text("Изготовлено", fontSize = 10.sp, color = pts.subtext)
                        Row {
                            Text(Fmt.fmtNum(t.madeQty), color = MadeBlue, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(" / ${Fmt.fmtNum(t.requiredQty)}", color = pts.subtext, fontSize = 12.sp)
                        }
                    }
                    if (tab == "debt") {
                        Column {
                            Text("Долг / излишек", fontSize = 10.sp, color = pts.subtext)
                            Text(
                                (if (t.debtQty > 0) "+" else "") + Fmt.fmtNum(t.debtQty),
                                color = StatusWork, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    StatusBadge(t.status, t.isOverdue)
                }
                SpacerH(4)
                MetaText(
                    buildString {
                        if (t.customer.isNotEmpty()) append(t.customer).append(" · ")
                        append("добавлен ").append(t.createdAt)
                        if (t.deadline.isNotEmpty()) append(" · срок ").append(Fmt.fmtDate(t.deadline))
                        if (tab == "completed" && t.completedAt.isNotEmpty()) append(" · готово ").append(t.completedAt)
                    },
                )
                if (t.files.isNotEmpty()) {
                    RowChips { t.files.forEach { f -> FileChip(f) } }
                }

                SpacerH(6)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlineBtn("💬 ${t.comments.size}", { expanded = !expanded })
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        null, tint = pts.subtext, modifier = Modifier.size(18.dp).clickable { expanded = !expanded },
                    )
                    Spacer(Modifier.weight(1f))
                    if (user.isAdmin) {
                        if (t.status != "Готово") {
                            Icon(
                                Icons.Default.Check, "Подтвердить количество", tint = StatusDone,
                                modifier = Modifier.size(26.dp).clip(RoundedCornerShape(6.dp))
                                    .clickable { showConfirm = true }.padding(3.dp),
                            )
                        } else {
                            OutlineBtn("↩ Вернуть", { vm.act { vm.repo.changeStatus(t.id, "В работе") } }, color = StatusWork)
                        }
                        if (t.status == "Долг") {
                            OutlineBtn("Закрыть долг", { confirmSettle = true }, color = MadeBlue)
                        }
                        Icon(
                            Icons.Default.Delete, "Удалить заказ", tint = DangerRed,
                            modifier = Modifier.size(24.dp).clickable { confirmDelete = true }.padding(3.dp),
                        )
                    }
                }

                if (expanded) {
                    SpacerH(8)
                    Box(Modifier.fillMaxWidth().height(1.dp).background(pts.border))
                    SpacerH(8)
                    Text("Комментарии к заказу «${t.title}»:", color = pts.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    if (t.comments.isEmpty()) MetaText("Комментариев пока нет.")
                    t.comments.forEach { c ->
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Row {
                                Text(c.author, color = pts.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.width(6.dp))
                                Text(c.createdAt, color = pts.subtext, fontSize = 11.sp)
                            }
                            Text(c.text, color = pts.text, fontSize = 13.sp)
                        }
                    }
                    var commentText by remember { mutableStateOf("") }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.weight(1f)) { Field(commentText, { commentText = it }, "Написать комментарий…") }
                        PtsButton("→", onClick = {
                            if (commentText.isNotBlank()) {
                                val txt = commentText
                                vm.act { vm.repo.addTaskComment(user, t.id, txt) }
                                commentText = ""
                            }
                        })
                    }
                    if (user.isAdmin) {
                        var made by remember(t.id, t.madeQty) { mutableStateOf(Fmt.fmtNum(t.madeQty)) }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Изготовлено всего:", color = pts.subtext, fontSize = 12.sp)
                            Box(Modifier.width(100.dp)) { Field(made, { made = it }, "", numeric = true) }
                            OutlineBtn("💾", { vm.act { vm.repo.setMadeQty(t.id, made) } })
                        }
                        EditTaskPanel(vm, t)
                        if (t.files.isNotEmpty()) {
                            SpacerH(4)
                            RowChips {
                                t.files.forEach { f ->
                                    FileChip(f) { vm.act { vm.repo.deleteAttachment(f.id, user) } }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (accentBar != Color.Transparent) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(accentBar.copy(alpha = 0.6f)))
        }
    }

    if (showConfirm) {
        ConfirmQuantityDialog(vm, t) { showConfirm = false }
    }
    if (confirmDelete) ConfirmDialog(
        "Удалить заказ", "Удалить этот заказ?", "Удалить", true,
        { vm.act { vm.repo.deleteTask(t.id) }; confirmDelete = false }, { confirmDelete = false },
    )
    if (confirmSettle) ConfirmDialog(
        "Закрыть долг", "Закрыть долг и отправить заказ в завершённые?", "Закрыть долг", false,
        { vm.act { vm.repo.settleDebt(t.id) }; confirmSettle = false }, { confirmSettle = false },
    )
}

/** Диалог подтверждения количества (taskConfirmDialog). */
@Composable
private fun ConfirmQuantityDialog(vm: AppVm, t: Task, onDismiss: () -> Unit) {
    val pts = LocalPts.current
    var produced by remember {
        mutableStateOf(Fmt.confirmationDefault(t.madeQty, t.status, t.requiredQty, t.quantity))
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = pts.card,
        title = { Text("Подтвердить количество", color = pts.text) },
        text = {
            Column {
                Text(t.title, color = pts.text, fontWeight = FontWeight.Bold)
                Text("По заказу: ${Fmt.displayQuantity(t.quantity)}", color = pts.subtext, fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp))
                Field(produced, { produced = it }, "Изготовлено всего, шт.", numeric = true)
                Text("Меньше заказа — в «Долг», излишек — на склад.", color = pts.subtext, fontSize = 12.sp)
            }
        },
        confirmButton = {
            PtsButton("Подтвердить", onClick = {
                vm.actMsg { vm.repo.confirmTask(vm.user!!, t.id, produced) }
                onDismiss()
            })
        },
        dismissButton = { OutlineBtn("Отмена", onDismiss, color = pts.subtext) },
    )
}

/** Редактирование заказа внутри комментариев (edit_task). */
@Composable
private fun EditTaskPanel(vm: AppVm, t: Task) {
    val ctx = LocalContext.current
    val settings = rememberLoaded(vm.revision) { vm.repo.settings() } ?: ru.promtechsnab.pts.data.AppSettings()
    var open by remember { mutableStateOf(false) }
    val pts = LocalPts.current
    Text(
        if (open) "▴ Редактировать заказ / файлы" else "▾ Редактировать заказ / файлы",
        color = pts.accent, fontSize = 13.sp,
        modifier = Modifier.clickable { open = !open }.padding(vertical = 6.dp),
    )
    if (!open) return
    var title by remember(t.id) { mutableStateOf(t.title) }
    var quantity by remember(t.id) { mutableStateOf(t.quantity) }
    var deadline by remember(t.id) { mutableStateOf(t.deadline) }
    var metal by remember(t.id) { mutableStateOf(t.metal) }
    var customer by remember(t.id) { mutableStateOf(t.customer) }
    var comment by remember(t.id) { mutableStateOf(t.comment) }
    var made by remember(t.id) { mutableStateOf(Fmt.fmtNum(t.madeQty)) }
    var lClean by remember(t.id) { mutableStateOf(if (t.lClean > 0) Fmt.fmtNum(t.lClean) else "") }
    var files by remember { mutableStateOf<List<Uri>>(emptyList()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files = files + it }

    val required = Fmt.resolveRequired(quantity, "")
    val (otpil, lTotal) = Fmt.calcLengths(Fmt.parseNum(lClean), required, t.availableQty, settings.otpilAdd, settings.zapas)

    Field(title, { title = it }, "Наименование *")
    Field(quantity, { quantity = it }, "Количество *")
    DateField(deadline, { deadline = it }, "Срок")
    Field(metal, { metal = it }, "Металл / материал")
    Field(customer, { customer = it }, "Заказчик")
    Field(comment, { comment = it }, "Комментарий")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { Field(Fmt.fmtNum(t.availableQty), {}, "В наличии", readOnly = true) }
        Box(Modifier.weight(1f)) { Field(made, { made = it }, "Изготовлено", numeric = true) }
    }
    Field(lClean, { lClean = it }, "L чист, мм", numeric = true)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { Field(if (otpil > 0) Fmt.fmtNum(otpil) else "", {}, "Отпил, мм", readOnly = true) }
        Box(Modifier.weight(1f)) { Field(if (lTotal > 0) Fmt.fmtLength(lTotal) else "", {}, "L общ", readOnly = true) }
    }
    FilePickerRow(files, { picker.launch(arrayOf("*/*")) }, { files = files - it })
    PtsButton("💾 Сохранить", modifier = Modifier.fillMaxWidth(), enabled = title.isNotBlank() && quantity.isNotBlank()) {
        val f = files
        vm.act {
            val saved = FilesUtil.saveUploads(ctx, f)
            vm.repo.editTask(t.id, title, quantity, made, deadline, customer, metal, comment, lClean, saved)
        }
        files = emptyList()
        open = false
    }
}
