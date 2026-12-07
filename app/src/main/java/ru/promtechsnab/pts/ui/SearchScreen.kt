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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.promtechsnab.pts.data.SearchHit
import ru.promtechsnab.pts.data.globalSearch
import ru.promtechsnab.pts.vm.AppVm

/**
 * Сквозной поиск: ищет по всем разделам приложения, кроме чата.
 * Под названием найденного элемента чуть меньшим шрифтом подписан раздел.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(vm: AppVm) {
    val pts = LocalPts.current
    var query by remember { mutableStateOf(vm.sectionQuery) }
    val hits = rememberLoaded(query, vm.revision) {
        if (query.trim().length < 2) emptyList() else vm.repo.globalSearch(query)
    }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }

    Scaffold(
        containerColor = pts.bg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = pts.card, titleContentColor = pts.text,
                ),
                title = { Text("Поиск", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                navigationIcon = {
                    IconButton(onClick = { vm.searchOpen = false }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад", tint = pts.text)
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(28.dp)).background(pts.card)
                    .border(1.dp, pts.border, RoundedCornerShape(28.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, tint = pts.subtext, modifier = Modifier.size(21.dp))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Заказы, склад, закуп, заказчики, сотрудники…", color = pts.subtext, fontSize = 15.sp)
                    BasicTextField(
                        value = query, onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = pts.text),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close, "Очистить", tint = pts.subtext,
                        modifier = Modifier.size(20.dp).clickable { query = "" },
                    )
                }
            }

            when {
                query.trim().length < 2 -> Box(
                    Modifier.fillMaxSize().padding(28.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Text(
                        "Введите минимум два символа. Чат в поиск не входит.",
                        color = pts.subtext, fontSize = 13.sp,
                    )
                }
                hits == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = pts.accent, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                }
                hits.isEmpty() -> Box(
                    Modifier.fillMaxSize().padding(28.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Text("Ничего не найдено", color = pts.subtext, fontSize = 14.sp)
                }
                else -> {
                    keyboard?.hide()
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
                        items(hits, key = { "${it.section}|${it.tab}|${it.title}|${it.detail}" }) { hit ->
                            SearchRow(hit) { vm.openSection(hit.tab, hit.query) }
                        }
                        item { SpacerH(24) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchRow(hit: SearchHit, onClick: () -> Unit) {
    val pts = LocalPts.current
    Column(
        Modifier.fillMaxWidth().padding(vertical = 3.dp)
            .clip(RoundedCornerShape(12.dp)).background(pts.card)
            .border(1.dp, pts.border, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            hit.title.ifEmpty { "Без названия" }, color = pts.text,
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(hit.section, color = pts.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            if (hit.detail.isNotBlank()) {
                Text("·", color = pts.subtext, fontSize = 12.sp)
                Text(
                    hit.detail, color = pts.subtext, fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
