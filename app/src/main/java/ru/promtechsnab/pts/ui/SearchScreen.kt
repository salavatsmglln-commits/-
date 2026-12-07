package ru.promtechsnab.pts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.promtechsnab.pts.data.SearchHit
import ru.promtechsnab.pts.data.globalSearch
import ru.promtechsnab.pts.vm.AppVm

private fun sectionIcon(section: String): ImageVector = when {
    section.startsWith("Заказ") || section.startsWith("Заверш") || section == "Долг" -> Icons.Default.ShoppingCart
    section == "Склад" -> Icons.Default.Inventory2
    section == "Закуп" -> Icons.Default.LocalShipping
    section == "Сотрудники" -> Icons.Default.Person
    section == "График и табель" -> Icons.Default.Group
    else -> Icons.Default.Storefront
}

/**
 * Сквозной поиск: по всем разделам, кроме чата.
 * Результаты сгруппированы по разделам, под названием — раздел меньшим шрифтом.
 */
@Composable
fun SearchScreen(vm: AppVm) {
    val pts = LocalPts.current
    var query by remember { mutableStateOf(vm.sectionQuery) }
    val hits = rememberLoaded(query, vm.revision) {
        if (query.trim().length < 2) emptyList() else vm.repo.globalSearch(query)
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(Modifier.fillMaxSize().background(pts.bg)) {
        // ---------- шапка с полем поиска ----------
        Row(
            Modifier.fillMaxWidth().background(pts.card)
                .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(20.dp))
                    .clickable { vm.searchOpen = false },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.text, modifier = Modifier.size(20.dp)) }
            Row(
                Modifier.weight(1f).heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(22.dp)).background(pts.chatControls)
                    .border(1.dp, pts.border, RoundedCornerShape(22.dp))
                    .padding(start = 12.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, tint = pts.subtext, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    if (query.isEmpty()) {
                        Text("Заказы, склад, закуп, заказчики…", color = pts.subtext, fontSize = 15.sp)
                    }
                    BasicTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        textStyle = TextStyle(color = pts.text, fontSize = 15.sp),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                if (query.isNotEmpty()) {
                    Box(
                        Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).clickable { query = "" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Default.Close, "Очистить", tint = pts.subtext, modifier = Modifier.size(16.dp)) }
                }
            }
        }

        when {
            query.trim().length < 2 -> EmptySearchHint()
            hits == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = pts.accent, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
            }
            hits.isEmpty() -> Box(
                Modifier.fillMaxSize().padding(28.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Search, null, tint = pts.subtext, modifier = Modifier.size(38.dp))
                    Spacer(Modifier.size(10.dp))
                    Text("Ничего не найдено", color = pts.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Попробуйте другое слово — поиск идёт по названиям, заказчикам и комментариям.",
                        color = pts.subtext, fontSize = 12.5.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            else -> {
                val grouped = remember(hits) { hits.groupBy { it.section } }
                LazyColumn(Modifier.fillMaxSize()) {
                    grouped.forEach { (section, rows) ->
                        item(key = "head-$section") {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    sectionIcon(section), null, tint = pts.subtext,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    section.uppercase(), color = pts.subtext, fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp,
                                )
                            }
                        }
                        items(rows, key = { "$section|${it.tab}|${it.title}|${it.detail}|${it.query}" }) { hit ->
                            SearchRow(hit) { vm.openSection(hit.tab, hit.query) }
                        }
                    }
                    item { Spacer(Modifier.size(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun EmptySearchHint() {
    val pts = LocalPts.current
    val sections = listOf(
        "Заказы" to Icons.Default.ShoppingCart,
        "Заказчики и изделия" to Icons.Default.Storefront,
        "Склад" to Icons.Default.Inventory2,
        "Закуп" to Icons.Default.LocalShipping,
        "Сотрудники" to Icons.Default.Person,
        "График и табель" to Icons.Default.Group,
    )
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 26.dp)) {
        Text(
            "Введите минимум два символа", color = pts.text,
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
        )
        Text(
            "Чат в общий поиск не входит — для него есть отдельный поиск внутри мессенджера.",
            color = pts.subtext, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp, bottom = 18.dp),
        )
        sections.forEach { (label, icon) ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))
                        .background(pts.card).border(1.dp, pts.border, RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, null, tint = pts.subtext, modifier = Modifier.size(16.dp)) }
                Spacer(Modifier.width(10.dp))
                Text(label, color = pts.subtext, fontSize = 13.5.sp)
            }
        }
    }
}

@Composable
private fun SearchRow(hit: SearchHit, onClick: () -> Unit) {
    val pts = LocalPts.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                .background(pts.card).border(1.dp, pts.border, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(sectionIcon(hit.section), null, tint = pts.accent, modifier = Modifier.size(19.dp)) }
        Column(Modifier.weight(1f)) {
            Text(
                hit.title.ifEmpty { "Без названия" }, color = pts.text,
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(hit.section, color = pts.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                if (hit.detail.isNotBlank()) {
                    Text(" · ", color = pts.subtext, fontSize = 12.sp)
                    Text(
                        hit.detail, color = pts.subtext, fontSize = 12.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
