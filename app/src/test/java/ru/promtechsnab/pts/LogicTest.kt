package ru.promtechsnab.pts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.promtechsnab.pts.util.DayCell
import ru.promtechsnab.pts.util.Fmt
import ru.promtechsnab.pts.util.Passwords

/** Проверка порта бизнес-логики PTSv15.py. Запуск: ./gradlew testDebugUnitTest */
class LogicTest {

    @Test
    fun fmtNum() {
        assertEquals("100", Fmt.fmtNum(100.0))
        assertEquals("0", Fmt.fmtNum(0.0))
        assertEquals("2.5", Fmt.fmtNum(2.5))
        assertEquals("2.5", Fmt.fmtNum(2.50001))
        assertEquals("1.235", Fmt.fmtNum(1.23456))
        assertEquals("-3", Fmt.fmtNum(-3.0))
    }

    @Test
    fun parseQty() {
        assertEquals(100.0, Fmt.parseQty("100 шт.")!!, 1e-9)
        assertEquals(2.5, Fmt.parseQty("2,5 кг")!!, 1e-9)
        assertEquals(1000.0, Fmt.parseQty("1 000 шт")!!, 1e-9)
        assertNull(Fmt.parseQty("abc"))
        assertNull(Fmt.parseQty(""))
    }

    @Test
    fun parseNum() {
        assertEquals(0.0, Fmt.parseNum("-5"), 1e-9)
        assertEquals(2.5, Fmt.parseNum("2,5"), 1e-9)
        assertEquals(7.0, Fmt.parseNum("7 шт."), 1e-9)
        assertEquals(0.0, Fmt.parseNum("abc"), 1e-9)
        assertEquals(9.0, Fmt.parseNum("abc", 9.0), 1e-9)
    }

    @Test
    fun resolveRequired() {
        assertEquals(100.0, Fmt.resolveRequired("100 шт.", ""), 1e-9)
        assertEquals(5.0, Fmt.resolveRequired("abc", "5"), 1e-9)
        assertEquals(0.0, Fmt.resolveRequired("abc", ""), 1e-9)
    }

    @Test
    fun calcLengths() {
        val (otpil, total) = Fmt.calcLengths(100.0, 10.0, 2.0, 3.0, 2.0)
        assertEquals(103.0, otpil, 1e-9)
        assertEquals(840.0, total, 1e-9) // (103 + 2) * (10 - 2)
        val (o2, t2) = Fmt.calcLengths(0.0, 10.0, 0.0, 3.0, 2.0)
        assertEquals(0.0, o2, 1e-9)
        assertEquals(0.0, t2, 1e-9)
    }

    @Test
    fun fmtLength() {
        assertEquals("1.5 м", Fmt.fmtLength(1500.0))
        assertEquals("999 мм", Fmt.fmtLength(999.0))
        assertEquals("0 мм", Fmt.fmtLength(0.0))
    }

    @Test
    fun dates() {
        assertEquals("2026-12-04", Fmt.normDate("04.12.2026"))
        assertEquals("2026-12-04", Fmt.normDate("2026-12-04"))
        assertEquals("", Fmt.normDate("мусор"))
        assertEquals("04.12.2026", Fmt.fmtDate("2026-12-04"))
        assertEquals("—", Fmt.fmtDate(""))
        assertTrue(Fmt.isOverdue("2026-12-01", "2026-12-04"))
        assertFalse(Fmt.isOverdue("2026-12-04", "2026-12-04"))
        assertFalse(Fmt.isOverdue("", "2026-12-04"))
    }

    @Test
    fun displayQuantity() {
        assertEquals("100 шт.", Fmt.displayQuantity("100"))
        assertEquals("2.5 шт.", Fmt.displayQuantity("2,5"))
        assertEquals("—", Fmt.displayQuantity(""))
        assertEquals("комплект", Fmt.displayQuantity("комплект"))
    }

    @Test
    fun confirmationDefault() {
        assertEquals("10", Fmt.confirmationDefault(0.0, "В работе", 10.0, "10 шт."))
        assertEquals("4", Fmt.confirmationDefault(4.0, "Долг", 10.0, "10 шт."))
        // Python: format(Decimal("0.0"), "f") -> "0.0" -> срез ".0" -> "0"
        assertEquals("0", Fmt.confirmationDefault(0.0, "Долг", 10.0, "10 шт."))
    }

    @Test
    fun calcTotals() {
        val (shifts, extra) = Fmt.calcTotals(
            mapOf("1" to DayCell("1", "2"), "2" to DayCell("В", ""), "3" to DayCell("2", "1.5")),
        )
        assertEquals(2, shifts)
        assertEquals(3.5, extra, 1e-9)
    }

    @Test
    fun periodLabel() {
        assertEquals("1–16 декабря 2026", Fmt.periodLabel("2026-12-01", 16))
        assertEquals("Табель на 16 дн. (даты не заданы)", Fmt.periodLabel("", 16))
    }

    @Test
    fun tsDates() {
        val dates = Fmt.makeTsDates("2026-12-01", 3)
        assertEquals("01.12", dates[0].label)
        assertEquals("вт", dates[0].wd) // 1 декабря 2026 — вторник
        assertEquals("03.12", dates[2].label)
    }

    @Test
    fun passwordsRoundtrip() {
        val hash = Passwords.generate("секрет123")
        assertTrue(hash.startsWith("pbkdf2:sha256:600000$"))
        assertTrue(Passwords.check(hash, "секрет123"))
        assertFalse(Passwords.check(hash, "неверный"))
    }

    @Test
    fun werkzeugPbkdf2Compatible() {
        // Хеш, сгенерированный hashlib.pbkdf2_hmac в формате werkzeug
        val stored = "pbkdf2:sha256:600000\$abcdef0123456789\$44a688444f54163317bb292d58fd8b46fe3867ce38f7509fb3a2d3f3ae55310e"
        assertTrue(Passwords.check(stored, "test123"))
        assertFalse(Passwords.check(stored, "wrong"))
    }

    @Test
    fun werkzeugScryptCompatible() {
        // Хеш, сгенерированный hashlib.scrypt (n=32768, r=8, p=1) в формате werkzeug
        val stored = "scrypt:32768:8:1\$0123456789abcdef\$d8b9376ad1ed7826b50eb91c55c2142d5f34e1f19e6c50ba5f822a93847ff596"
        assertTrue(Passwords.check(stored, "test123"))
        assertFalse(Passwords.check(stored, "wrong"))
    }
}
