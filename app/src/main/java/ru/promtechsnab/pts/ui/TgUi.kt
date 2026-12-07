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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ru.promtechsnab.pts.util.FilesUtil
import java.io.File

/**
 * Палитра и метрики экранов в стиле Telegram (тёмная тема).
 * Значения взяты из технического задания: профиль #1C1C1E, список чатов #121214,
 * переписка #0D0D10, карточки #2C2C2E, акцент #3390FF, подписи #AAAAAA.
 */
object Tg {
    val profileBg = Color(0xFF1C1C1E)
    val listBg = Color(0xFF121214)
    val chatBg = Color(0xFF0D0D10)
    val card = Color(0xFF2C2C2E)
    val cardLight = Color(0xFF333336)
    val divider = Color(0xFF242426)
    val text = Color(0xFFFFFFFF)
    val sub = Color(0xFFAAAAAA)
    val accent = Color(0xFF3390FF)
    val accentSoft = Color(0x263390FF)
    val online = Color(0xFF39C46E)
    val danger = Color(0xFFFF5A5F)
    val bubbleIn = Color(0xFF2C2C2E)
    val bubbleOutFrom = Color(0xFF3A8BFF)
    val bubbleOutTo = Color(0xFF3390FF)
    val tick = Color(0xFFBFD9FF)

    /** Тона аватаров как в Telegram: 7 цветов, выбор по id. */
    val avatarTones = listOf(
        Color(0xFFE17076), Color(0xFF7BC862), Color(0xFFE5CA77), Color(0xFF65AADD),
        Color(0xFFA695E7), Color(0xFFEE7AE6), Color(0xFF6EC9CB),
    )
    fun tone(id: Long): Color = avatarTones[((id % 7 + 7) % 7).toInt()]
}

// ---------- нижние вкладки ----------
const val TG_TAB_CHATS = 0
const val TG_TAB_CONTACTS = 1
const val TG_TAB_SETTINGS = 2
const val TG_TAB_PROFILE = 3

private data class TgTab(val title: String, val icon: ImageVector)

private val tgTabs = listOf(
    TgTab("Чаты", Icons.AutoMirrored.Filled.Chat),
    TgTab("Контакты", Icons.Default.Person),
    TgTab("Настройки", Icons.Default.Settings),
    TgTab("Профиль", Icons.Default.AccountCircle),
)

/** Нижняя навигация Telegram: 56dp, активная вкладка — акцент. */
@Composable
fun TgBottomBar(active: Int, unread: Int = 0, onSelect: (Int) -> Unit) {
    Column {
        Box(Modifier.fillMaxWidth().height(0.6.dp).background(Tg.divider))
        Row(
            Modifier.fillMaxWidth().height(56.dp).background(Tg.profileBg)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tgTabs.forEachIndexed { index, tab ->
                val on = index == active
                Column(
                    Modifier.weight(1f).fillMaxWidth().height(56.dp)
                        .clickable { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box {
                        Icon(
                            tab.icon, tab.title,
                            tint = if (on) Tg.accent else Color.White,
                            modifier = Modifier.size(23.dp),
                        )
                        if (index == TG_TAB_CHATS && unread > 0) {
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(start = 14.dp)
                                    .size(15.dp).clip(CircleShape).background(Tg.danger),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    if (unread > 9) "9+" else "$unread", color = Color.White,
                                    fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        tab.title, color = if (on) Tg.accent else Tg.sub,
                        fontSize = 11.sp, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Круглая кнопка-иконка в шапке (40dp область нажатия, иконка 22). */
@Composable
fun TgIconButton(
    icon: ImageVector,
    description: String,
    tint: Color = Color.White,
    size: Int = 40,
    iconSize: Int = 22,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint, modifier = Modifier.size(iconSize.dp)) }
}

/** Аватар: фото из uploads или инициал на цветном круге, без рамки (как в Telegram). */
@Composable
fun TgAvatar(name: String, id: Long, avatarFile: String?, size: Int = 48, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    if (!avatarFile.isNullOrEmpty()) {
        val f = File(FilesUtil.uploadsDir(ctx), avatarFile)
        if (f.exists()) {
            AsyncImage(
                model = f, contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = modifier.size(size.dp).clip(CircleShape),
            )
            return
        }
    }
    Box(
        modifier.size(size.dp).clip(CircleShape).background(Tg.tone(id)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().take(1).uppercase().ifEmpty { "?" },
            color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = (size * 0.4f).sp,
        )
    }
}

/** Аватар-градиент для «Избранного» (значок закладки). */
@Composable
fun TgSavedAvatar(size: Int = 48) {
    Box(
        Modifier.size(size.dp).clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFF5CA8FF), Color(0xFF2F7BE0)))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            androidx.compose.material.icons.Icons.Default.AccountCircle, null,
            tint = Color.White, modifier = Modifier.size((size * 0.58f).dp),
        )
    }
}

/** Вкладки-«пилюли» списка чатов: высота 40, радиус 12, активная — синяя. */
@Composable
fun TgPills(
    items: List<Pair<String, Int>>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEachIndexed { index, (label, count) ->
            val on = index == selected
            val text = if (count > 0) "$label ($count)" else label
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) Tg.accent else Color(0xFF2C2C2E).copy(alpha = .8f))
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text, color = if (on) Color.White else Tg.sub,
                    fontSize = 13.sp, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Строка-поле поиска (тёмная «пилюля»). */
@Composable
fun TgSearchBar(
    value: String,
    onValue: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
) {
    Row(
        modifier.height(40.dp).clip(RoundedCornerShape(12.dp)).background(Tg.card)
            .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, null, tint = Tg.sub, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, color = Tg.sub, fontSize = 15.sp, maxLines = 1)
            BasicTextField(
                value = value, onValueChange = onValue, singleLine = true,
                textStyle = TextStyle(color = Tg.text, fontSize = 15.sp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty() || onClose != null) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).clickable {
                    if (value.isNotEmpty()) onValue("") else onClose?.invoke()
                },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Close, "Очистить", tint = Tg.sub, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** Карточка-контейнер Telegram: радиус 16, фон #2C2C2E. */
@Composable
fun TgCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tg.card)
            .padding(16.dp),
    ) { content() }
}

/** Заголовок группы в списке (например «Архив чатов»). */
@Composable
fun TgSectionRow(
    icon: ImageVector,
    title: String,
    badge: Int = 0,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(Tg.card),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = Tg.sub, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.width(14.dp))
        Text(title, color = Tg.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (badge > 0) {
            Box(
                Modifier.size(20.dp).clip(CircleShape).background(Color(0xFF3A3A3C)),
                contentAlignment = Alignment.Center,
            ) { Text("$badge", color = Tg.sub, fontSize = 11.sp) }
        }
    }
}

/** Пункт меню-выпадашки Telegram. */
@Composable
fun TgMenuItem(text: String, icon: ImageVector? = null, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (danger) Tg.danger else Tg.sub, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(14.dp))
        }
        Text(text, color = if (danger) Tg.danger else Tg.text, fontSize = 15.sp)
    }
}

/** Подпись мелким серым (11–12 sp). */
@Composable
fun TgCaption(text: String, size: Int = 12, color: Color = Tg.sub) {
    Text(text, color = color, fontSize = size.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Тонкая линия-разделитель между строками списка. */
@Composable
fun TgSeparator(startPadding: Int = 78) {
    Box(
        Modifier.fillMaxWidth().padding(start = startPadding.dp).height(0.6.dp)
            .background(Tg.divider),
    )
}

// ---------- форматирование ----------

/** Время сообщения ЧЧ:ММ из строки БД. */
fun tgTime(createdAt: String): String = when {
    createdAt.length >= 16 -> createdAt.substring(11, 16)
    createdAt.length >= 5 -> createdAt.takeLast(5)
    else -> ""
}

/** «в сети», «был(а) недавно», «был(а) 12:34» — как в Telegram. */
fun tgPresence(lastSeen: Long): String {
    if (lastSeen <= 0L) return "недавно"
    val now = System.currentTimeMillis()
    if (now - lastSeen < 120_000L) return "в сети"
    val diff = now - lastSeen
    return when {
        diff < 3_600_000L -> "был(а) ${diff / 60_000} мин назад"
        diff < 86_400_000L -> "был(а) сегодня"
        diff < 172_800_000L -> "был(а) вчера"
        else -> "был(а) давно"
    }
}

/** Короткая дата в списке чатов: время сегодня, иначе дата. */
fun tgListStamp(createdAt: String): String {
    if (createdAt.length < 16) return ""
    val today = java.time.LocalDate.now().toString()
    val day = createdAt.take(10)
    return when {
        day == today -> tgTime(createdAt)
        day.length == 10 && day.substring(0, 4) == today.substring(0, 4) ->
            arrayOf("янв", "фев", "мар", "апр", "мая", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")[
                (day.substring(5, 7).toIntOrNull() ?: 1) - 1
            ] + " " + (day.substring(8, 10).toIntOrNull() ?: 1)
        else -> day
    }
}

/** Заголовок дня в переписке. */
fun tgDayLabel(day: String): String {
    val today = java.time.LocalDate.now()
    val date = try { java.time.LocalDate.parse(day) } catch (_: Exception) { return day }
    return when (date) {
        today -> "Сегодня"
        today.minusDays(1) -> "Вчера"
        else -> "%d %s".format(
            date.dayOfMonth,
            arrayOf("января", "февраля", "марта", "апреля", "мая", "июня", "июля",
                "августа", "сентября", "октября", "ноября", "декабря")[date.monthValue - 1],
        ) + if (date.year != today.year) " ${date.year}" else ""
    }
}

/** День из created_at (ГГГГ-ММ-ДД). */
fun tgDayKey(createdAt: String): String = if (createdAt.length >= 10) createdAt.take(10) else ""
