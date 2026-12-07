package ru.promtechsnab.pts.ui

import android.content.Context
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import ru.promtechsnab.pts.util.Fmt
import java.text.Normalizer
import java.util.Locale

/** Один эмодзи каталога: сам символ, русское название и ключевые слова для поиска. */
data class EmojiRow(val char: String, val label: String, val keywords: String)

/** Категория эмодзи: название, иконка категории и список символов. */
data class EmojiGroup(val label: String, val icon: String, val rows: List<EmojiRow>)

/**
 * Полный набор эмодзи Telegram (Unicode 17 + русские аннотации CLDR) —
 * тот же каталог, что веб-версия отдаёт по /assets/pts-emoji-17.json.
 */
object EmojiCatalog {
    @Volatile
    private var cached: List<EmojiGroup>? = null

    fun load(context: Context): List<EmojiGroup> {
        cached?.let { return it }
        val groups = ArrayList<EmojiGroup>()
        try {
            val raw = context.assets.open("emoji.json").bufferedReader().use { it.readText() }
            val root = org.json.JSONObject(raw)
            val arr = root.optJSONArray("groups") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val g = arr.optJSONArray(i) ?: continue
                val label = g.optString(0)
                val icon = g.optString(1)
                val inner = g.optJSONArray(2) ?: JSONArray()
                val rows = ArrayList<EmojiRow>(inner.length())
                for (j in 0 until inner.length()) {
                    val r = inner.optJSONArray(j) ?: continue
                    rows.add(EmojiRow(r.optString(0), r.optString(1), r.optString(2)))
                }
                groups.add(EmojiGroup(label, icon, rows))
            }
        } catch (_: Exception) {
        }
        if (groups.isEmpty()) groups.add(fallbackGroup())
        cached = groups
        return groups
    }

    private fun fallbackGroup() = EmojiGroup(
        "Смайлы", "😀",
        listOf(
            EmojiRow("😀", "радостное лицо", "улыбка"),
            EmojiRow("😂", "слёзы радости", "смех"),
            EmojiRow("🙂", "улыбка", "привет"),
            EmojiRow("😉", "подмигивает", "шутка"),
            EmojiRow("😍", "глаза-сердечки", "любовь"),
            EmojiRow("😎", "круто", "очки"),
            EmojiRow("🤔", "задумался", "мысль"),
            EmojiRow("👍", "палец вверх", "согласен"),
            EmojiRow("🙏", "сложенные ладони", "спасибо"),
            EmojiRow("❤️", "красное сердце", "любовь"),
            EmojiRow("🔥", "огонь", "пламя"),
            EmojiRow("✅", "галочка", "готово"),
        ),
    )
}

/** Тоны кожи — как в веб-версии (msEmojiTone). */
private val TONES = listOf(
    "" to "Все тона",
    "base" to "Без тона",
    "\uD83C\uDFFB" to "\uD83C\uDFFB Светлый",
    "\uD83C\uDFFC" to "\uD83C\uDFFC Тёплый",
    "\uD83C\uDFFD" to "\uD83C\uDFFD Средний",
    "\uD83C\uDFFE" to "\uD83C\uDFFE Смуглый",
    "\uD83C\uDFFF" to "\uD83C\uDFFF Тёмный",
)

private fun hasTone(s: String): Boolean {
    var i = 0
    while (i < s.length) {
        val cp = s.codePointAt(i)
        if (cp in 0x1F3FB..0x1F3FF) return true
        i += Character.charCount(cp)
    }
    return false
}

private fun normalizeFind(s: String): String =
    Normalizer.normalize(s.lowercase(Locale("ru")), Normalizer.Form.NFKD)
        .replace("ё", "е")
        .replace(Regex("\\p{M}+"), "")

/** Недавние эмодзи хранятся в тех же SharedPreferences, что остальные настройки. */
object EmojiRecent {
    private const val KEY = "pts_recent_emoji"

    fun load(context: Context): List<String> {
        val raw = context.getSharedPreferences("pts_session", Context.MODE_PRIVATE).getString(KEY, null)
            ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotEmpty() } }.take(36)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun push(context: Context, mark: String): List<String> {
        val next = (listOf(mark) + load(context).filter { it != mark }).take(36)
        context.getSharedPreferences("pts_session", Context.MODE_PRIVATE)
            .edit().putString(KEY, JSONArray(next).toString()).apply()
        return next
    }
}

/**
 * Панель эмодзи в оформлении веб-версии: поиск, категории снизу-сверху,
 * сетка 7 колонок, выбор тона кожи, недавние.
 */
@Composable
fun EmojiPanel(
    onPick: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pts = LocalPts.current
    val ctx = LocalContext.current
    val groups = remember { EmojiCatalog.load(ctx) }
    var recent by remember { mutableStateOf(EmojiRecent.load(ctx)) }
    var query by remember { mutableStateOf("") }
    var groupIndex by remember { mutableStateOf(0) }   // -1 — недавние
    var tone by remember { mutableStateOf("") }
    var toneMenu by remember { mutableStateOf(false) }

    val rows = remember(groups, query, groupIndex, tone, recent) {
        val terms = normalizeFind(query).split(' ', 'ё', '.', ',', '!', '?').filter { it.isNotBlank() }
        val source: List<EmojiRow> = if (terms.isNotEmpty()) {
            groups.flatMap { it.rows }.filter { row ->
                val hay = normalizeFind("${row.char} ${row.label} ${row.keywords}")
                terms.all { hay.contains(it) }
            }
        } else if (groupIndex < 0) {
            val flat = groups.flatMap { it.rows }.associateBy { it.char }
            recent.map { mark -> flat[mark] ?: EmojiRow(mark, mark, "") }
        } else {
            groups.getOrNull(groupIndex)?.rows ?: groups.first().rows
        }
        when (tone) {
            "base" -> source.filter { !hasTone(it.char) }
            "" -> source.filter { !hasTone(it.char) }
            else -> source.filter { it.char.contains(tone) }
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(pts.card)
            .border(1.dp, pts.border, RoundedCornerShape(15.dp)),
    ) {
        // Поиск + тон кожи
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 6.dp, top = 7.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(pts.chatControls)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, tint = pts.subtext, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(7.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Найти эмодзи", color = pts.subtext, fontSize = 13.sp)
                    BasicTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(color = pts.chatText, fontSize = 13.sp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close, "Очистить", tint = pts.subtext,
                        modifier = Modifier.size(15.dp).clickable { query = "" },
                    )
                }
            }
            Box {
                Text(
                    if (tone.isEmpty()) "\uD83D\uDC4D" else tone,
                    fontSize = 17.sp,
                    modifier = Modifier.padding(start = 6.dp).size(30.dp)
                        .clip(CircleShape).clickable { toneMenu = true }.padding(6.dp),
                )
                DropdownMenu(expanded = toneMenu, onDismissRequest = { toneMenu = false }, containerColor = pts.card) {
                    TONES.forEach { (value, label) ->
                        DropdownMenuItem(
                            text = { Text(label, color = if (value == tone) pts.accent else pts.text, fontSize = 13.sp) },
                            onClick = { tone = value; toneMenu = false },
                        )
                    }
                }
            }
        }

        // Категории
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryChip("🕘", groupIndex < 0 && query.isEmpty()) { groupIndex = -1; query = "" }
            groups.forEachIndexed { index, g ->
                CategoryChip(g.icon, groupIndex == index && query.isEmpty()) { groupIndex = index; query = "" }
            }
        }

        Text(
            when {
                query.isNotBlank() -> "Результаты поиска · ${rows.size}"
                groupIndex < 0 -> "Недавние"
                else -> groups.getOrNull(groupIndex)?.label ?: "Смайлы"
            },
            color = pts.subtext, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 12.dp, top = 5.dp, bottom = 3.dp),
        )

        if (rows.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (query.isNotBlank()) "Таких эмодзи нет." else "Здесь появятся часто используемые эмодзи.",
                    color = pts.subtext, fontSize = 12.sp,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            ) {
                items(rows.size) { index ->
                    val row = rows[index]
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).clickable {
                            recent = EmojiRecent.push(ctx, row.char)
                            onPick(row.char)
                        },
                        contentAlignment = Alignment.Center,
                    ) { Text(row.char, fontSize = 22.sp) }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun CategoryChip(icon: String, active: Boolean, onClick: () -> Unit) {
    val pts = LocalPts.current
    Box(
        Modifier.padding(horizontal = 2.dp, vertical = 4.dp).size(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) pts.accent.copy(alpha = 0.18f) else Color.Transparent)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(icon, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Clip)
    }
}
