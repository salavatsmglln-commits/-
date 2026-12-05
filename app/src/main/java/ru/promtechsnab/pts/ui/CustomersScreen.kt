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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.promtechsnab.pts.data.CustomerGroup
import ru.promtechsnab.pts.data.Product
import ru.promtechsnab.pts.data.customersList
import ru.promtechsnab.pts.data.deleteProduct
import ru.promtechsnab.pts.data.editProduct
import ru.promtechsnab.pts.util.Fmt
import ru.promtechsnab.pts.vm.AppVm

/** Заказчики: изделия по каждому заказчику, быстрое создание заказа. */
@Composable
fun CustomersScreen(vm: AppVm) {
    val user = vm.user ?: return
    val pts = LocalPts.current
    val groups = rememberLoaded(vm.revision) { vm.repo.customersList() } ?: emptyList()
    var search by remember { mutableStateOf("") }

    PageTitle("Заказчики")
    Text(
        "Откройте заказчика, чтобы посмотреть его изделия и быстро создать заказ.",
        color = pts.subtext, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp),
    )
    Field(search, { search = it }, "Поиск заказчика или изделия…")

    val filtered = groups.filter { g ->
        search.isBlank() || g.name.contains(search, true) || g.products.any { it.title.contains(search, true) }
    }
    if (filtered.isEmpty()) {
        EmptyBox("Заказчики появятся автоматически, когда в заказе будет указано их имя.")
    } else {
        filtered.forEach { g -> CustomerCard(vm, g, user.isAdmin) }
    }
}

@Composable
private fun CustomerCard(vm: AppVm, g: CustomerGroup, isAdmin: Boolean) {
    val pts = LocalPts.current
    var open by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(bottom = 12.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .background(pts.card)
            .border(1.dp, pts.border, androidx.compose.foundation.shape.RoundedCornerShape(14.dp)),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(pts.accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) { Text(g.name.take(1).uppercase(), color = pts.accent, fontWeight = FontWeight.Bold, fontSize = 17.sp) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(g.name, color = pts.text, fontWeight = FontWeight.SemiBold)
                Text(
                    "Изделий: ${g.products.size} · заказов: ${g.orders}" + if (g.active > 0) " · в работе: ${g.active}" else "",
                    color = pts.subtext, fontSize = 12.sp,
                )
            }
            Text(if (open) "▴" else "▾", color = pts.subtext)
        }
        if (open) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                g.products.forEach { p -> ProductRow(vm, p, isAdmin) }
            }
        }
    }
}

@Composable
private fun ProductRow(vm: AppVm, p: Product, isAdmin: Boolean) {
    val pts = LocalPts.current
    var edit by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.title, color = pts.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                MetaText(
                    buildString {
                        if (p.metal.isNotEmpty()) append("Металл: ${p.metal} · ")
                        if (p.lClean > 0) append("L чист: ${Fmt.fmtNum(p.lClean)} мм · ")
                        append("заказывали: ${p.ordersCount} раз")
                    },
                )
                if (p.comment.isNotEmpty()) MetaText("Примечание: ${p.comment}")
            }
            if (isAdmin) {
                Box(
                    Modifier.size(32.dp).clip(CircleShape).background(StatusDone.copy(alpha = 0.18f))
                        .clickable { vm.prefill = p; vm.tab = "tasks" },
                    contentAlignment = Alignment.Center,
                ) { Text("＋", color = StatusDone, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            }
        }
        if (isAdmin) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlineBtn("Изменить", { edit = !edit })
                OutlineBtn("✖", { confirmDelete = true }, color = DangerRed)
            }
        }
        if (edit) {
            var title by remember(p.id) { mutableStateOf(p.title) }
            var metal by remember(p.id) { mutableStateOf(p.metal) }
            var lClean by remember(p.id) { mutableStateOf(if (p.lClean > 0) Fmt.fmtNum(p.lClean) else "") }
            var comment by remember(p.id) { mutableStateOf(p.comment) }
            Field(title, { title = it }, "Наименование")
            Field(metal, { metal = it }, "Металл")
            Field(lClean, { lClean = it }, "L чист, мм", numeric = true)
            Field(comment, { comment = it }, "Примечание")
            PtsButton("Сохранить", onClick = {
                val cT = title; val cM = metal; val cL = lClean; val cC = comment
                vm.act { vm.repo.editProduct(p.id, cT, cM, cL, cC) }
                edit = false
            })
        }
        Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(1.dp).background(pts.border))
    }
    if (confirmDelete) ConfirmDialog(
        "Убрать изделие", "Убрать изделие из базы заказчика? Сами заказы не удалятся.", "Убрать", true,
        { vm.act { vm.repo.deleteProduct(p.id) }; confirmDelete = false }, { confirmDelete = false },
    )
}
