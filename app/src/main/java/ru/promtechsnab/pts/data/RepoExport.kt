package ru.promtechsnab.pts.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import ru.promtechsnab.pts.util.Fmt
import java.io.File

/** CSV-экспорт: тот же формат, что csv_response() — BOM + разделитель «;». */

private fun csvEscape(v: Any?): String {
    val s = v?.toString() ?: ""
    return if (s.contains(';') || s.contains('"') || s.contains('\n') || s.contains('\r'))
        "\"" + s.replace("\"", "\"\"") + "\"" else s
}

private fun csvText(header: List<String>, rows: List<List<Any?>>): String {
    val sb = StringBuilder("\uFEFF")
    sb.append(header.joinToString(";") { csvEscape(it) }).append("\r\n")
    for (row in rows) sb.append(row.joinToString(";") { csvEscape(it) }).append("\r\n")
    return sb.toString()
}

/** Сохраняет CSV в «Загрузки» (Android 10+) и возвращает текст для шаринга. */
fun Repo.exportCsv(context: Context, fileName: String, header: List<String>, rows: List<List<Any?>>): String {
    val text = csvText(header, rows)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        try {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "text/csv")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            }
        } catch (_: Exception) {
        }
    }
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val f = File(dir, fileName)
    f.writeText(text, Charsets.UTF_8)
    return f.absolutePath
}

fun Repo.shareCsv(context: Context, path: String) {
    val f = File(path)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Экспорт CSV").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun Repo.exportOrders(filter: TaskFilter): List<List<Any?>> =
    tasks(filter).map { t ->
        listOf(
            t.id, t.title, t.quantity,
            Fmt.fmtNum(t.requiredQty), Fmt.fmtNum(t.availableQty),
            Fmt.fmtNum(t.madeQty), Fmt.fmtNum(t.debtQty),
            Fmt.fmtNum(t.lClean), Fmt.fmtNum(t.otpil), Fmt.fmtNum(t.lTotal),
            t.customer, t.metal, t.deadline, t.status,
            t.createdAt, t.completedAt, t.comment, t.tabSlug,
        )
    }

val ORDERS_HEADER = listOf(
    "№", "Наименование", "Кол-во", "Требуется числом",
    "В наличии", "Готово", "Долг/излишек",
    "L чист, мм", "Отпил, мм", "L общ, мм",
    "Заказчик", "Металл", "Срок", "Статус",
    "Добавлен", "Готовность", "Комментарий", "Вкладка",
)

fun Repo.exportNeeds(): List<List<Any?>> = read { db ->
    db.list("SELECT * FROM workshop_needs ORDER BY id") { needFrom(it) }.map { n ->
        listOf(n.id, n.title, n.quantity, n.comment, n.status, n.createdBy, n.createdAt, n.completedAt)
    }
}

val NEEDS_HEADER = listOf("№", "Наименование", "Кол-во", "Комментарий", "Статус", "Добавил", "Дата", "Выполнено")

fun Repo.exportStock(): List<List<Any?>> = read { db ->
    db.list("SELECT * FROM stock_items ORDER BY id DESC") { stockFrom(it) }.map { s ->
        listOf(s.id, cleanStockTitle(s.title), s.quantity, Fmt.fmtNum(s.qtyNum), s.comment, s.source, s.createdBy, s.createdAt)
    }
}

val STOCK_HEADER = listOf("№", "Наименование", "Кол-во", "Числом", "Комментарий", "Источник", "Добавил", "Дата")

/** _ts_rows: строки табеля для CSV. */
fun tsRows(workers: List<TimesheetWorker>, days: Int): Pair<List<String>, List<List<Any?>>> {
    val header = mutableListOf("№", "ФИО", "Должность")
    header.addAll((1..days).map { it.toString() })
    header.addAll(listOf("Смен", "+Часов"))
    val rows = workers.mapIndexed { i, w ->
        val row = mutableListOf<Any?>(i + 1, w.workerName, w.position)
        for (d in 1..days) {
            val cell = w.days[d.toString()]
            row.add(if (cell == null) "" else listOf(cell.s, if (cell.h.isNotEmpty()) "+${cell.h}ч" else "").filter { it.isNotEmpty() }.joinToString(" "))
        }
        row.add(w.totalShifts)
        row.add("+${Fmt.fmtNum(w.totalExtra)}ч")
        row
    }
    return header to rows
}
