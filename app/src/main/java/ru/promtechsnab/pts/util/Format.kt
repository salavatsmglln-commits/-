package ru.promtechsnab.pts.util

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Точный порт вспомогательных функций из PTSv15.py:
 * norm_date, parse_dt, is_overdue, parse_qty, parse_num, resolve_required,
 * task_required_qty, confirmation_default, fmt_num, fmt_length,
 * display_quantity, fmt_date, calc_lengths, calc_totals, make_ts_dates, period_label.
 */
object Fmt {
    val MONTHS_RU = listOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря",
    )
    val WD_RU = listOf("пн", "вт", "ср", "чт", "пт", "сб", "вс")

    private val ISO = DateTimeFormatter.ISO_LOCAL_DATE
    private val RU_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val RU_SHORT = DateTimeFormatter.ofPattern("dd.MM.yy")
    private val DT_MIN = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
    private val DT_MIN_ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val DT_SEC_ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val TS_NOW = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
    private val TS_CREATED = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val TS_PRODUCT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    fun nowStr(): String = LocalDateTime.now().format(TS_NOW)
    fun nowCreated(): String = LocalDateTime.now().format(TS_CREATED)
    fun nowProduct(): String = LocalDateTime.now().format(TS_PRODUCT)
    fun todayStr(): String = LocalDate.now().format(ISO)

    /** norm_date: принимает ГГГГ-ММ-ДД, ДД.ММ.ГГГГ, ДД.ММ.ГГ → ISO-дата или "". */
    fun normDate(s: String?): String {
        val v = (s ?: "").trim()
        if (v.isEmpty()) return ""
        for (f in listOf(ISO, RU_DATE, RU_SHORT)) {
            try {
                return LocalDate.parse(v, f).format(ISO)
            } catch (_: Exception) {
            }
        }
        return ""
    }

    /** parse_dt: дата/время в нескольких форматах, иначе null. */
    fun parseDt(s: String?): LocalDateTime? {
        val v = (s ?: "").trim()
        for (f in listOf(DT_MIN, DT_MIN_ISO, DT_SEC_ISO)) {
            try {
                return LocalDateTime.parse(v, f)
            } catch (_: Exception) {
            }
        }
        try {
            return LocalDate.parse(v, RU_DATE).atStartOfDay()
        } catch (_: Exception) {
        }
        return null
    }

    fun isOverdue(deadline: String?, today: String): Boolean {
        val nd = normDate(deadline)
        return nd.isNotEmpty() && nd < today
    }

    private val QTY_RE = Regex("""\d[\d\s\u00a0]*(?:[.,]\d+)?""")

    /** parse_qty: первое число в строке («100 шт.» → 100.0), иначе null. */
    fun parseQty(s: String?): Double? {
        val m = QTY_RE.find(s ?: "") ?: return null
        val cleaned = m.value.replace(Regex("\\s+"), "").replace(',', '.')
        val v = cleaned.toDoubleOrNull() ?: return null
        return if (v.isFinite()) v else null
    }

    /** parse_num: число из строки, отрицательные → 0; при неудаче — parse_qty/default. */
    fun parseNum(raw: String?, default: Double = 0.0): Double {
        val s = (raw ?: "").trim().replace(',', '.')
        var v = s.toDoubleOrNull()
        if (v == null) v = parseQty(raw)
        return if (v != null && v.isFinite()) max(0.0, v) else default
    }

    fun parseNumOrNeg(raw: String?, default: Double = -1.0): Double {
        val s = (raw ?: "").trim().replace(',', '.')
        val v = s.toDoubleOrNull()
        return if (v != null && v.isFinite()) v else default
    }

    /** resolve_required: явное число важнее, иначе число из текста количества. */
    fun resolveRequired(qtext: String?, raw: String?): Double {
        val v = parseNumOrNeg(raw, -1.0)
        if (v >= 0) return max(0.0, v)
        return parseQty(qtext) ?: 0.0
    }

    fun taskRequiredQty(requiredQty: Double, quantity: String?): Double {
        val r = parseNum(requiredQty.toString())
        if (r > 0) return r
        return parseQty(quantity) ?: 0.0
    }

    /** fmt_num: целые без дробной части, дробные до 3 знаков без хвостовых нулей. */
    fun fmtNum(v: Double?): String {
        val f = v ?: 0.0
        if (!f.isFinite()) return "0"
        if (abs(f - f.toLong()) < 1e-9) return f.toLong().toString()
        val rounded = Math.round(f * 1000.0) / 1000.0
        var s = String.format(Locale.US, "%.3f", rounded)
        s = s.trimEnd('0').trimEnd('.')
        return s
    }

    fun fmtNum(v: String?): String = fmtNum(parseNum(v))

    /** confirmation_default: значение для поля подтверждения без округления. */
    fun confirmationDefault(madeQty: Double, status: String, requiredQty: Double, quantity: String?): String {
        var value = parseNum(madeQty.toString())
        if (value == 0.0 && status != "Долг") {
            value = taskRequiredQty(requiredQty, quantity)
            if (value == 0.0) return ""
        }
        var text = java.math.BigDecimal(value.toString()).toPlainString()
        if (text.endsWith(".0")) text = text.dropLast(2)
        return if (text.length <= 32) text else ""
    }

    /** fmt_length: от 1000 мм — метры, иначе миллиметры. */
    fun fmtLength(mm: Double?): String {
        val value = max(0.0, mm ?: 0.0)
        return if (value >= 1000) "${fmtNum(value / 1000)} м" else "${fmtNum(value)} мм"
    }

    private val PURE_NUM_RE = Regex("""\d+(?:[.,]\d+)?""")

    /** display_quantity: «100» → «100 шт.», пустое → «—», текст как есть. */
    fun displayQuantity(value: String?): String {
        val s = (value ?: "").trim()
        if (s.isEmpty()) return "—"
        if (PURE_NUM_RE.matches(s)) return "${s.replace(',', '.')} шт."
        return s
    }

    /** fmt_date: ISO/русскую дату → ДД.ММ.ГГГГ, иначе «—». */
    fun fmtDate(value: String?): String {
        val nd = normDate(value)
        if (nd.isEmpty()) return "—"
        return try {
            LocalDate.parse(nd, ISO).format(RU_DATE)
        } catch (_: Exception) {
            "—"
        }
    }

    /** calc_lengths: Отпил = L чист + надбавка; L общ = (Отпил + запас) × деталей к изготовлению. */
    fun calcLengths(lClean: Double?, required: Double?, available: Double?, otpilAdd: Double?, zapas: Double?): Pair<Double, Double> {
        val lc = max(0.0, lClean ?: 0.0)
        if (lc <= 0) return 0.0 to 0.0
        val otpil = lc + (otpilAdd ?: 0.0)
        val need = max(0.0, (required ?: 0.0) - (available ?: 0.0))
        return otpil to (otpil + (zapas ?: 0.0)) * need
    }

    /** calc_totals: смены (1/2/3) и дополнительные часы из карты дней табеля. */
    fun calcTotals(days: Map<String, DayCell>): Pair<Int, Double> {
        var shifts = 0
        var extra = 0.0
        for (v in days.values) {
            if (v.s.trim() in listOf("1", "2", "3")) shifts++
            val h = v.h.replace(',', '.').trim()
            if (h.isNotEmpty()) h.toDoubleOrNull()?.let { extra += it }
        }
        val out = if (extra == extra.roundToInt().toDouble()) extra.roundToInt().toDouble()
        else Math.round(extra * 10.0) / 10.0
        return shifts to out
    }

    data class TsDate(val n: Int, val label: String, val wd: String)

    /** make_ts_dates: подписи дней табеля от стартовой даты. */
    fun makeTsDates(start: String?, days: Int): List<TsDate> {
        val d0 = try {
            if (start.isNullOrEmpty()) null else LocalDate.parse(start, ISO)
        } catch (_: Exception) {
            null
        }
        return (1..days).map { n ->
            if (d0 != null) {
                val d = d0.plusDays((n - 1).toLong())
                TsDate(n, d.format(DateTimeFormatter.ofPattern("dd.MM")), WD_RU[d.dayOfWeek.value - 1])
            } else TsDate(n, n.toString(), "")
        }
    }

    /** period_label: «1–16 декабря 2026» либо «Табель на N дн. (даты не заданы)». */
    fun periodLabel(start: String?, days: Int): String {
        if (start.isNullOrEmpty()) return "Табель на $days дн. (даты не заданы)"
        val d0 = try {
            LocalDate.parse(start, ISO)
        } catch (_: Exception) {
            return "Табель на $days дн."
        }
        val d1 = d0.plusDays((days - 1).toLong())
        return if (d0.month == d1.month && d0.year == d1.year) {
            "${d0.dayOfMonth}–${d1.dayOfMonth} ${MONTHS_RU[d0.monthValue - 1]} ${d0.year}"
        } else {
            "${d0.dayOfMonth} ${MONTHS_RU[d0.monthValue - 1]} ${d0.year} – " +
                "${d1.dayOfMonth} ${MONTHS_RU[d1.monthValue - 1]} ${d1.year}"
        }
    }

    fun searchCasefold(value: String?): String =
        (value ?: "").lowercase().replace('ё', 'е')
}

/** Ячейка табеля: s — смена (1/2/3/В/О/Б), h — доп. часы (1–8). */
data class DayCell(val s: String = "", val h: String = "")
