package ru.promtechsnab.pts.data

import org.json.JSONArray
import org.json.JSONObject
import ru.promtechsnab.pts.util.DayCell
import ru.promtechsnab.pts.util.Fmt

/** График смен и табель — порт schedule_meta / timesheet_* из PTSv15.py. */

fun Repo.scheduleMeta(): ScheduleMeta = read { db ->
    val c = db.one("SELECT * FROM schedule_meta WHERE id=1")!!
    ScheduleMeta(
        periodTitle = c.str("period_title"),
        shift1Info = c.str("shift1_info"), shift2Info = c.str("shift2_info"), shift3Info = c.str("shift3_info"),
        shift1Staff = parseIds(c.str("shift1_staff")),
        shift2Staff = parseIds(c.str("shift2_staff")),
        shift3Staff = parseIds(c.str("shift3_staff")),
        tsStartDate = c.str("ts_start_date"),
        tsDays = c.int("ts_days").coerceIn(1, 31).let { if (it == 0) 16 else it },
    )
}

fun Repo.saveScheduleMeta(
    periodTitle: String, shift1Info: String, shift2Info: String, shift3Info: String,
    staff: List<List<Long>>,
) {
    tx { db ->
        db.execSQL(
            """UPDATE schedule_meta SET period_title=?,shift1_info=?,shift2_info=?,
               shift3_info=?,shift1_staff=?,shift2_staff=?,shift3_staff=? WHERE id=1""",
            arrayOf(
                periodTitle, shift1Info, shift2Info, shift3Info,
                JSONArray(staff.getOrElse(0) { emptyList<Long>() }.distinct()).toString(),
                JSONArray(staff.getOrElse(1) { emptyList<Long>() }.distinct()).toString(),
                JSONArray(staff.getOrElse(2) { emptyList<Long>() }.distinct()).toString(),
            ),
        )
    }
}

fun Repo.saveTimesheetConfig(startDate: String, daysRaw: String) {
    val start = Fmt.normDate(startDate)
    val days = (daysRaw.toIntOrNull() ?: 16).coerceIn(1, 31)
    tx { db ->
        db.execSQL("UPDATE schedule_meta SET ts_start_date=?,ts_days=? WHERE id=1", arrayOf(start, days))
    }
}

fun daysFromJson(json: String?): Map<String, DayCell> = try {
    val obj = JSONObject(json ?: "{}")
    val out = LinkedHashMap<String, DayCell>()
    for (key in obj.keys()) {
        val v = obj.optJSONObject(key) ?: continue
        out[key] = DayCell(v.optString("s", ""), v.optString("h", ""))
    }
    out
} catch (_: Exception) {
    emptyMap()
}

fun daysToJson(days: Map<String, DayCell>): String {
    val obj = JSONObject()
    for ((k, v) in days) {
        if (v.s.isEmpty() && v.h.isEmpty()) continue
        obj.put(k, JSONObject().put("s", v.s).put("h", v.h))
    }
    return obj.toString()
}

fun Repo.timesheetWorkers(): List<TimesheetWorker> = read { db ->
    db.list("SELECT * FROM timesheet_workers ORDER BY id") { c ->
        val days = daysFromJson(c.str("days_json"))
        val (shifts, extra) = Fmt.calcTotals(days)
        TimesheetWorker(c.lng("id"), c.str("worker_name"), c.str("position"), days, shifts, extra)
    }
}

fun Repo.addTimesheetWorker(name: String, position: String) {
    val n = name.trim()
    if (n.isEmpty()) return
    tx { db ->
        db.execSQL("INSERT INTO timesheet_workers(worker_name,position,days_json) VALUES (?,?,'{}')", arrayOf(n, position.trim()))
    }
}

fun Repo.editTimesheetWorker(workerId: Long, name: String, position: String) {
    val n = name.trim()
    if (n.isEmpty()) return
    tx { db ->
        db.execSQL("UPDATE timesheet_workers SET worker_name=?,position=? WHERE id=?", arrayOf(n, position.trim(), workerId))
    }
}

fun Repo.deleteTimesheetWorker(workerId: Long) {
    tx { db -> db.execSQL("DELETE FROM timesheet_workers WHERE id=?", arrayOf(workerId)) }
}

/** save_timesheet: отметки «1/2/3/В/О/Б» и доп. часы 1–8. */
fun Repo.saveTimesheet(cells: Map<Long, Map<String, DayCell>>) {
    val allowedShifts = setOf("", "1", "2", "3", "В", "О", "Б")
    val allowedExtra = setOf("") + (1..8).map { it.toString() }.toSet()
    tx { db ->
        val daysCount = db.one("SELECT ts_days FROM schedule_meta WHERE id=1")?.int("ts_days")?.coerceIn(1, 31) ?: 16
        for (w in db.list("SELECT id FROM timesheet_workers") { it.getLong(0) }) {
            val data = LinkedHashMap<String, DayCell>()
            for (day in 1..daysCount) {
                val cell = cells[w]?.get(day.toString()) ?: DayCell()
                var shift = cell.s.trim().uppercase().replace('B', 'В')
                var extra = cell.h.trim()
                if (shift !in allowedShifts) shift = ""
                if (extra !in allowedExtra) extra = ""
                if (shift.isNotEmpty() || extra.isNotEmpty()) data[day.toString()] = DayCell(shift, extra)
            }
            db.execSQL("UPDATE timesheet_workers SET days_json=? WHERE id=?", arrayOf(daysToJson(data), w))
        }
    }
}

fun Repo.clearTimesheetNow() {
    tx { db -> db.execSQL("UPDATE timesheet_workers SET days_json='{}'") }
}

/** clear_timesheet: архивирует текущий табель и очищает его. */
fun Repo.clearTimesheetToArchive() {
    tx { db ->
        val meta = scheduleMeta()
        val days = meta.tsDays
        val workers = db.list("SELECT * FROM timesheet_workers ORDER BY id") { c ->
            val dayMap = daysFromJson(c.str("days_json"))
            val (shifts, extra) = Fmt.calcTotals(dayMap)
            JSONObject()
                .put("worker_name", c.str("worker_name"))
                .put("position", c.str("position"))
                .put("days", JSONObject(daysToJson(dayMap)))
                .put("total_shifts", shifts)
                .put("total_extra", extra)
        }
        val arr = JSONArray()
        workers.forEach { arr.put(it) }
        db.execSQL(
            """INSERT INTO timesheet_archives
               (period_title,start_date,days_count,label,data_json,created_at)
               VALUES (?,?,?,?,?,?)""",
            arrayOf(meta.periodTitle, meta.tsStartDate, days, Fmt.periodLabel(meta.tsStartDate, days), arr.toString(), Fmt.nowStr()),
        )
        db.execSQL("DELETE FROM timesheet_workers")
    }
}

fun Repo.timesheetArchives(): List<TimesheetArchive> = read { db ->
    db.list("SELECT * FROM timesheet_archives ORDER BY id DESC") { c ->
        val workers = mutableListOf<TimesheetWorker>()
        try {
            val arr = JSONArray(c.str("data_json"))
            for (i in 0 until arr.length()) {
                val w = arr.optJSONObject(i) ?: continue
                val days = daysFromJson(w.optJSONObject("days")?.toString() ?: "{}")
                val (shifts, extra) = Fmt.calcTotals(days)
                workers.add(TimesheetWorker(0, w.optString("worker_name"), w.optString("position"), days, shifts, extra))
            }
        } catch (_: Exception) {
        }
        TimesheetArchive(
            c.lng("id"), c.str("period_title"), c.str("start_date"),
            c.int("days_count").coerceIn(1, 31).let { if (it == 0) 16 else it },
            c.str("label"), c.str("created_at"), workers,
        )
    }
}

fun Repo.restoreTimesheet(archId: Long) {
    tx { db ->
        val archive = db.one("SELECT * FROM timesheet_archives WHERE id=?", archId) ?: return@tx
        val workers = try {
            JSONArray(archive.str("data_json"))
        } catch (_: Exception) {
            JSONArray()
        }
        db.execSQL("DELETE FROM timesheet_workers")
        for (i in 0 until workers.length()) {
            val w = workers.optJSONObject(i) ?: continue
            db.execSQL(
                "INSERT INTO timesheet_workers(worker_name,position,days_json) VALUES (?,?,?)",
                arrayOf(w.optString("worker_name"), w.optString("position"), (w.optJSONObject("days") ?: JSONObject()).toString()),
            )
        }
        val days = archive.int("days_count").coerceIn(1, 31).let { if (it == 0) 16 else it }
        db.execSQL(
            "UPDATE schedule_meta SET ts_start_date=?,ts_days=? WHERE id=1",
            arrayOf(archive.str("start_date"), days),
        )
    }
}

fun Repo.deleteTimesheetArchive(archId: Long) {
    tx { db -> db.execSQL("DELETE FROM timesheet_archives WHERE id=?", arrayOf(archId)) }
}
