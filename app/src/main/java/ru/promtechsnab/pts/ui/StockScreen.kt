package ru.promtechsnab.pts.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.promtechsnab.pts.data.STOCK_HEADER
import ru.promtechsnab.pts.data.StockItem
import ru.promtechsnab.pts.data.addStockItem
import ru.promtechsnab.pts.data.deleteStockItem
import ru.promtechsnab.pts.data.editStockItem
import ru.promtechsnab.pts.data.exportCsv
import ru.promtechsnab.pts.data.exportStock
import ru.promtechsnab.pts.data.shareCsv
import ru.promtechsnab.pts.data.stockItems
import ru.promtechsnab.pts.util.FilesUtil
import ru.promtechsnab.pts.util.Fmt
import ru.promtechsnab.pts.vm.AppVm

/** Склад: остатки, свободное количество, предупреждение о низком остатке. */
@Composable
fun StockScreen(vm: AppVm) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val ctx = LocalContext.current
    val allItems = rememberLoaded(vm.revision) { vm.repo.stockItems() } ?: emptyList()
    val q = vm.sectionQuery
    val items = if (q.isBlank()) allItems else allItems.filter { it.title.contains(q, true) || it.comment.contains(q, true) }
    val settings = rememberLoaded(vm.revision) { vm.repo.settings() } ?: ru.promtechsnab.pts.data.AppSettings()

    PageTitle("Склад")
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Остатки материалов и готовых деталей.", color = pts.subtext, fontSize = 13.sp, modifier = Modifier.weight(1f))
        OutlineBtn("⬇ CSV", {
            vm.io({
                val rows = vm.repo.exportStock()
                vm.repo.exportCsv(ctx, "stock.csv", STOCK_HEADER, rows)
            }) { path -> vm.repo.shareCsv(ctx, path) }
        })
    }

    CollapsibleCard("➕ Добавить на склад") {
        var title by remember { mutableStateOf("") }
        var quantity by remember { mutableStateOf("") }
        var comment by remember { mutableStateOf("") }
        var files by remember { mutableStateOf<List<Uri>>(emptyList()) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files = files + it }
        Field(title, { title = it }, "Наименование")
        Field(quantity, { quantity = it }, "Количество", placeholder = "10 шт.")
        Field(comment, { comment = it }, "Комментарий")
        FilePickerRow(files, { picker.launch(arrayOf("*/*")) }, { files = files - it })
        PtsButton("Добавить", modifier = Modifier.fillMaxWidth(), enabled = title.isNotBlank()) {
            val cTitle = title; val cQty = quantity; val cCmt = comment; val f = files
            vm.act {
                val saved = FilesUtil.saveUploads(ctx, f)
                vm.repo.addStockItem(user, cTitle, cQty, cCmt, saved)
            }
            title = ""; quantity = ""; comment = ""; files = emptyList()
        }
    }

    if (items.isEmpty()) {
        EmptyBox("Склад пуст. Добавьте позиции вручную или завершите заказ с излишком.")
    } else {
        items.forEach { item -> StockCard(vm, item, settings.stockWarningQty) }
    }
}

@Composable
private fun StockCard(vm: AppVm, s: StockItem, warningQty: Double) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    var edit by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val qty = s.qtyNum
    val low = warningQty > 0 && qty <= warningQty

    PtsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.title, color = pts.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                MetaText("Источник: ${s.source.ifEmpty { "Вручную" }} · ${s.createdBy} · ${s.createdAt}")
                if (s.comment.isNotEmpty()) MetaText(s.comment)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    s.quantity.ifEmpty { "${Fmt.fmtNum(qty)} шт." },
                    color = if (low) StatusLate else pts.text, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                )
                Text("свободно: ${Fmt.fmtNum(s.availableQty)}", color = pts.subtext, fontSize = 12.sp)
            }
        }
        if (low) {
            Text("⚠ Мало на складе (порог ${Fmt.fmtNum(warningQty)} шт.)", color = StatusLate, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
        if (s.files.isNotEmpty()) {
            RowChips { s.files.forEach { f -> FileChip(f) { if (user.isAdmin) vm.act { vm.repo.deleteAttachment(f.id, user) } } } }
        }
        SpacerH(6)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlineBtn("✎ Изменить", { edit = !edit })
            if (user.isAdmin) OutlineBtn("✖ Удалить", { confirmDelete = true }, color = DangerRed)
        }
        if (edit) {
            SpacerH(6)
            var title by remember(s.id) { mutableStateOf(s.title) }
            var quantity by remember(s.id) { mutableStateOf(Fmt.fmtNum(s.qtyNum)) }
            var comment by remember(s.id) { mutableStateOf(s.comment) }
            var files by remember { mutableStateOf<List<Uri>>(emptyList()) }
            val ctx = LocalContext.current
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files = files + it }
            Field(title, { title = it }, "Наименование")
            Field(quantity, { quantity = it }, "Количество, шт.", numeric = true)
            Field(comment, { comment = it }, "Комментарий")
            FilePickerRow(files, { picker.launch(arrayOf("*/*")) }, { files = files - it })
            PtsButton("💾 Сохранить", modifier = Modifier.fillMaxWidth()) {
                val cTitle = title; val cQty = quantity; val cCmt = comment; val f = files
                vm.act {
                    val saved = FilesUtil.saveUploads(ctx, f)
                    vm.repo.editStockItem(s.id, cTitle, cQty, cCmt, saved)
                }
                edit = false
            }
        }
    }
    if (confirmDelete) ConfirmDialog(
        "Удалить позицию", "Удалить «${s.title}» со склада?", "Удалить", true,
        { vm.actMsg { vm.repo.deleteStockItem(s.id) }; confirmDelete = false }, { confirmDelete = false },
    )
}
