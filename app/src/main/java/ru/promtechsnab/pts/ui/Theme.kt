package ru.promtechsnab.pts.ui

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.json.JSONObject

/**
 * Оформление — те же цвета и настройки, что pts_appearance_v3 в PTSv15.py:
 * рабочая область, меню, чаты, акценты, размер шрифта.
 */
data class Appearance(
    val work: String = "#0e1621",
    val workText: String = "#f5f7fa",
    val workCard: String = "#17212b",
    val menu: String = "#17212b",
    val menuStart: String = "#3390ec",
    val menuEnd: String = "#2aabee",
    val list: String = "#17212b",
    val pane: String = "#17212b",
    val chat: String = "#0e1621",
    val controls: String = "#232e3c",
    val chatText: String = "#f5f7fa",
    val accent: String = "#3390ec",
    val incoming: String = "#182533",
    val outStart: String = "#2b5278",
    val outEnd: String = "#2b5278",
    val fontSize: Int = 15,
) {
    fun color(key: String): String = when (key) {
        "work" -> work; "workText" -> workText; "workCard" -> workCard
        "menu" -> menu; "menuStart" -> menuStart; "menuEnd" -> menuEnd
        "list" -> list; "pane" -> pane; "chat" -> chat; "controls" -> controls
        "chatText" -> chatText; "accent" -> accent; "incoming" -> incoming
        "outStart" -> outStart; "outEnd" -> outEnd
        else -> work
    }

    fun with(key: String, value: String): Appearance = when (key) {
        "work" -> copy(work = value); "workText" -> copy(workText = value); "workCard" -> copy(workCard = value)
        "menu" -> copy(menu = value); "menuStart" -> copy(menuStart = value); "menuEnd" -> copy(menuEnd = value)
        "list" -> copy(list = value); "pane" -> copy(pane = value); "chat" -> copy(chat = value)
        "controls" -> copy(controls = value); "chatText" -> copy(chatText = value); "accent" -> copy(accent = value)
        "incoming" -> copy(incoming = value); "outStart" -> copy(outStart = value); "outEnd" -> copy(outEnd = value)
        else -> this
    }

    fun toJson(): String = JSONObject().apply {
        put("work", work); put("workText", workText); put("workCard", workCard)
        put("menu", menu); put("menuStart", menuStart); put("menuEnd", menuEnd)
        put("list", list); put("pane", pane); put("chat", chat); put("controls", controls)
        put("chatText", chatText); put("accent", accent); put("incoming", incoming)
        put("outStart", outStart); put("outEnd", outEnd); put("fontSize", fontSize)
    }.toString()

    companion object {
        fun load(context: Context): Appearance {
            val raw = context.getSharedPreferences("pts_session", Context.MODE_PRIVATE)
                .getString("appearance_v3", null) ?: return Appearance()
            return try {
                val j = JSONObject(raw)
                val d = Appearance()
                Appearance(
                    work = j.optString("work", d.work), workText = j.optString("workText", d.workText),
                    workCard = j.optString("workCard", d.workCard), menu = j.optString("menu", d.menu),
                    menuStart = j.optString("menuStart", d.menuStart), menuEnd = j.optString("menuEnd", d.menuEnd),
                    list = j.optString("list", d.list), pane = j.optString("pane", d.pane),
                    chat = j.optString("chat", d.chat), controls = j.optString("controls", d.controls),
                    chatText = j.optString("chatText", d.chatText), accent = j.optString("accent", d.accent),
                    incoming = j.optString("incoming", d.incoming), outStart = j.optString("outStart", d.outStart),
                    outEnd = j.optString("outEnd", d.outEnd),
                    fontSize = j.optInt("fontSize", d.fontSize).coerceIn(12, 24),
                )
            } catch (_: Exception) {
                Appearance()
            }
        }

        fun save(context: Context, a: Appearance) {
            context.getSharedPreferences("pts_session", Context.MODE_PRIVATE)
                .edit().putString("appearance_v3", a.toJson()).apply()
        }
    }
}

fun parseColor(hex: String, fallback: Color = Color(0xFF3390EC)): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    fallback
}

/** Контрастный текст поверх цвета (как ink() в теме Python-версии). */
fun inkOn(first: Color, second: Color = first): Color {
    val colors = listOf(first, second)
    fun lum(c: Color): Double {
        fun ch(v: Float): Double = if (v <= 0.04045) v / 12.92 else Math.pow(((v + 0.055) / 1.055).toDouble(), 2.4)
        return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
    }
    val avg = colors.map { lum(it) }.average()
    val white = 1.0; val dark = lum(Color(0xFF081722))
    fun ratio(a: Double, b: Double) = (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    val whiteScore = minOf(ratio(white, avg), ratio(white, avg))
    val darkScore = minOf(ratio(dark, avg), ratio(dark, avg))
    return if (whiteScore >= darkScore) Color.White else Color(0xFF081722)
}

data class PtsColors(
    val appearance: Appearance,
    val bg: Color, val card: Color, val text: Color, val subtext: Color,
    val border: Color, val accent: Color, val menuBg: Color,
    val menuFrom: Color, val menuTo: Color, val menuSelectedText: Color,
    val chatBg: Color, val chatText: Color, val chatIncoming: Color,
    val chatOutFrom: Color, val chatOutTo: Color, val chatOutText: Color,
    val chatControls: Color, val chatList: Color, val chatPane: Color,
)

fun PtsColors.telegramDay(): PtsColors = copy(
    bg = Color.White,
    card = Color.White,
    text = Color(0xFF333333),
    subtext = Color(0xFF808384),
    border = Color(0xFFE6E6E6),
    accent = Color(0xFF229AF0),
    menuBg = Color.White,
    menuFrom = Color(0xFF229AF0),
    menuTo = Color(0xFF229AF0),
    chatBg = Color(0xFFE6EBEF),
    chatText = Color(0xFF333333),
    chatIncoming = Color.White,
    chatOutFrom = Color(0xFF2D7ED5),
    chatOutTo = Color(0xFF2D7ED5),
    chatOutText = Color.White,
    chatControls = Color.White,
    chatList = Color(0xFFF7F8FA),
    chatPane = Color.White,
)

val LocalPts = staticCompositionLocalOf {
    val a = Appearance()
    PtsColors(
        a, parseColor(a.work), parseColor(a.workCard), parseColor(a.workText),
        Color(0xFF8E9FAD), Color(0xFF243140), parseColor(a.accent), parseColor(a.menu),
        parseColor(a.menuStart), parseColor(a.menuEnd), Color.White,
        parseColor(a.chat), parseColor(a.chatText), parseColor(a.incoming),
        parseColor(a.outStart), parseColor(a.outEnd), Color.White,
        parseColor(a.controls), parseColor(a.list), parseColor(a.pane),
    )
}

// Статусы и сводка — цвета из CSS оригинала
val StatusLate = Color(0xFFF87171)
val StatusLateBg = Color(0x33EF4444)
val StatusWork = Color(0xFFFBBF24)
val StatusWorkBg = Color(0x33F59E0B)
val StatusDone = Color(0xFF34D399)
val StatusDoneBg = Color(0x3310B981)
val StatusNew = Color(0xFF10B981)
val MadeBlue = Color(0xFF38BDF8)
val SummaryActive = Color(0xFFF5A623)
val SummaryOverdue = Color(0xFFFF595A)
val SummaryDebt = Color(0xFFFF9500)
val SummaryCompleted = Color(0xFF4CD964)
val SummaryStock = Color(0xFF5EB5F7)
val SummaryNeeds = Color(0xFF64B5F6)
val DangerRed = Color(0xFFF87171)

@Composable
fun PtsTheme(appearance: Appearance, content: @Composable () -> Unit) {
    val bg = parseColor(appearance.work)
    val card = parseColor(appearance.workCard)
    val text = parseColor(appearance.workText)
    val accent = parseColor(appearance.accent)
    val menuFrom = parseColor(appearance.menuStart)
    val menuTo = parseColor(appearance.menuEnd)
    val outFrom = parseColor(appearance.outStart)
    val outTo = parseColor(appearance.outEnd)
    val pts = PtsColors(
        appearance = appearance,
        bg = bg, card = card, text = text,
        // Фиксированные цвета из CSS оригинала (:root, строка 6076 PTSv15.py) —
        // они не настраиваются пользователем, в отличие от 15 ключей оформления.
        subtext = Color(0xFF8E9FAD),
        border = Color(0xFF243140),
        accent = accent,
        menuBg = parseColor(appearance.menu),
        menuFrom = menuFrom, menuTo = menuTo,
        menuSelectedText = inkOn(menuFrom, menuTo),
        chatBg = parseColor(appearance.chat),
        chatText = parseColor(appearance.chatText),
        chatIncoming = parseColor(appearance.incoming),
        chatOutFrom = outFrom, chatOutTo = outTo,
        chatOutText = inkOn(outFrom, outTo),
        chatControls = parseColor(appearance.controls),
        chatList = parseColor(appearance.list),
        chatPane = parseColor(appearance.pane),
    )
    val fs = appearance.fontSize.toFloat()
    val typo = Typography(
        bodyLarge = TextStyle(fontSize = fs.sp, fontFamily = FontFamily.SansSerif),
        bodyMedium = TextStyle(fontSize = (fs - 1).sp, fontFamily = FontFamily.SansSerif),
        bodySmall = TextStyle(fontSize = (fs - 2).sp, fontFamily = FontFamily.SansSerif),
        titleLarge = TextStyle(fontSize = (fs + 5).sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif),
        titleMedium = TextStyle(fontSize = (fs + 2).sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.SansSerif),
        titleSmall = TextStyle(fontSize = fs.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.SansSerif),
        labelLarge = TextStyle(fontSize = fs.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.SansSerif),
        labelMedium = TextStyle(fontSize = (fs - 1).sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.SansSerif),
        labelSmall = TextStyle(fontSize = (fs - 3).sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.SansSerif),
    )
    val scheme = darkColorScheme(
        primary = accent,
        onPrimary = inkOn(accent),
        primaryContainer = accent.copy(alpha = 0.22f),
        onPrimaryContainer = text,
        secondary = menuTo,
        background = bg,
        onBackground = text,
        surface = card,
        onSurface = text,
        surfaceVariant = parseColor(appearance.controls),
        onSurfaceVariant = text.copy(alpha = 0.7f),
        outline = text.copy(alpha = 0.25f),
        error = DangerRed,
        onError = Color.White,
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalPts provides pts) {
        MaterialTheme(colorScheme = scheme, typography = typo, content = content)
    }
}
