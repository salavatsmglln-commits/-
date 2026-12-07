package ru.promtechsnab.pts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import ru.promtechsnab.pts.data.NEEDS_HEADER
import ru.promtechsnab.pts.data.Need
import ru.promtechsnab.pts.data.addNeed
import ru.promtechsnab.pts.data.deleteNeed
import ru.promtechsnab.pts.data.editNeed
import ru.promtechsnab.pts.data.exportCsv
import ru.promtechsnab.pts.data.exportNeeds
import ru.promtechsnab.pts.data.needs
import ru.promtechsnab.pts.data.shareCsv
import ru.promtechsnab.pts.data.toggleNeed
import ru.promtechsnab.pts.util.Notify
import ru.promtechsnab.pts.vm.AppVm

/** Закупки: актуальный список и архив выполненных. */
@Composable
fun NeedsScreen(vm: AppVm) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val ctx = LocalContext.current
    val activeAll = rememberLoaded(vm.revision) { vm.repo.needs(true) } ?: emptyList()
    val archivedAll = rememberLoaded(vm.revision) { vm.repo.needs(false) } ?: emptyList()
    val q = vm.sectionQuery
    val active = if (q.isBlank()) activeAll else activeAll.filter { it.title.contains(q, true) || it.comment.contains(q, true) }
    val archived = if (q.isBlank()) archivedAll else archivedAll.filter { it.title.contains(q, true) || it.comment.contains(q, true) }

    PageTitle("Закупки")
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Список материалов и деталей, которые нужно приобрести.", color = pts.subtext, fontSize = 13.sp, modifier = Modifier.weight(1f))
        OutlineBtn("⬇ CSV", {
            vm.io({
                val rows = vm.repo.exportNeeds()
                vm.repo.exportCsv(ctx, "needs.csv", NEEDS_HEADER, rows)
            }) { path -> vm.repo.shareCsv(ctx, path) }
        })
    }

    CollapsibleCard("➕ Добавить закупку") {
        var title by remember { mutableStateOf("") }
        var quantity by remember { mutableStateOf("") }
        var comment by remember { mutableStateOf("") }
        Field(title, { title = it }, "Наименование")
        Field(quantity, { quantity = it }, "Количество")
        Field(comment, { comment = it }, "Комментарий")
        PtsButton("Добавить", modifier = Modifier.fillMaxWidth(), enabled = title.isNotBlank()) {
            val cTitle = title; val cQty = quantity; val cCmt = comment
            vm.act {
                val id = vm.repo.addNeed(user, cTitle, cQty, cCmt)
                if (id != null) Notify.workEvent(vm.repo, "work_needs", "Новая закупка", "«$cTitle» добавлен в список закупа", "need:$id")
            }
            title = ""; quantity = ""; comment = ""
        }
    }

    PtsCard {
        Text("Актуальный список", fontWeight = FontWeight.Bold, color = pts.text, modifier = Modifier.padding(bottom = 8.dp))
        if (active.isEmpty()) Text("Пока пусто.", color = pts.subtext, fontSize = 13.sp)
        active.forEachIndexed { i, n -> NeedRow(vm, n, i + 1, false) }
    }
    PtsCard {
        Text("🗄 Архив", fontWeight = FontWeight.Bold, color = pts.subtext, modifier = Modifier.padding(bottom = 8.dp))
        if (archived.isEmpty()) Text("Архив пуст.", color = pts.subtext, fontSize = 13.sp)
        archived.forEachIndexed { i, n -> NeedRow(vm, n, i + 1, true) }
    }
}

@Composable
private fun NeedRow(vm: AppVm, n: Need, number: Int, archived: Boolean) {
    val pts = LocalPts.current
    var edit by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$number.", color = pts.subtext, fontSize = 12.sp)
            androidx.compose.foundation.layout.Spacer(Modifier.padding(horizontal = 3.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    n.title, color = if (archived) pts.subtext else pts.text, fontWeight = FontWeight.SemiBold,
                    textDecoration = if (archived) TextDecoration.LineThrough else TextDecoration.None,
                )
                MetaText(
                    buildString {
                        if (n.quantity.isNotEmpty()) append(n.quantity)
                        if (n.comment.isNotEmpty()) { if (isNotEmpty()) append(" · "); append(n.comment) }
                    },
                )
                MetaText(
                    if (archived) "Выполнено: ${n.completedAt}"
                    else "${n.createdBy} · ${n.createdAt}",
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (archived) {
                OutlineBtn("↩ Вернуть", { vm.act { vm.repo.toggleNeed(n.id, "Активно") } })
            } else {
                OutlineBtn("✔ Выполнено", { vm.act { vm.repo.toggleNeed(n.id, "Выполнено") } }, color = StatusDone)
                OutlineBtn("✎", { edit = !edit })
            }
            OutlineBtn("✖", { confirmDelete = true }, color = DangerRed)
        }
        if (edit) {
            var title by remember(n.id) { mutableStateOf(n.title) }
            var quantity by remember(n.id) { mutableStateOf(n.quantity) }
            var comment by remember(n.id) { mutableStateOf(n.comment) }
            Field(title, { title = it }, "Наименование")
            Field(quantity, { quantity = it }, "Количество")
            Field(comment, { comment = it }, "Комментарий")
            PtsButton("Сохранить", onClick = {
                val cT = title; val cQ = quantity; val cC = comment
                vm.act { vm.repo.editNeed(n.id, cT, cQ, cC) }
                edit = false
            })
        }
        Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(1.dp).background(pts.border))
    }
    if (confirmDelete) ConfirmDialog(
        "Удалить закупку", "Удалить «${n.title}» из списка?", "Удалить", true,
        { vm.act { vm.repo.deleteNeed(n.id) }; confirmDelete = false }, { confirmDelete = false },
    )
}
