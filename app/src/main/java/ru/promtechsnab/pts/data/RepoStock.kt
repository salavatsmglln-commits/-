package ru.promtechsnab.pts.data

import android.database.sqlite.SQLiteDatabase
import ru.promtechsnab.pts.util.Fmt

/**
 * Склад: точный порт функций склада из PTSv15.py —
 * объединение дублей, резервирование, списание при готовности,
 * возврат при возврате заказа в работу, излишки.
 */

fun Repo.stockTitleKey(title: String?): String {
    var value = (title ?: "").replace(Regex("\\s+"), " ").trim()
    if (value.lowercase().startsWith("излишек:")) value = value.substringAfter(":").trim()
    return value.lowercase()
}

fun Repo.cleanStockTitle(title: String?): String {
    var value = (title ?: "").replace(Regex("\\s+"), " ").trim()
    if (value.lowercase().startsWith("излишек:")) value = value.substringAfter(":").trim()
    return value
}

fun Repo.stockQtyFromRow(item: StockItem): Double {
    val qty = Fmt.parseNum(item.qtyNum.toString())
    return if (qty > 0) qty else (Fmt.parseQty(item.quantity) ?: 0.0)
}

fun Repo.matchingStockRows(db: SQLiteDatabase, title: String): List<StockItem> {
    val key = stockTitleKey(title)
    if (key.isEmpty()) return emptyList()
    return db.list("SELECT * FROM stock_items ORDER BY id ASC") { stockFrom(it) }
        .filter { stockTitleKey(it.title) == key }
}

/** merge_stock_rows: объединяет позиции с одинаковым названием, сохраняя файлы и резервации. */
fun Repo.mergeStockRows(db: SQLiteDatabase, title: String): Pair<Long?, Double> {
    val rows = matchingStockRows(db, title)
    if (rows.isEmpty()) return null to 0.0
    val keeper = rows[0]
    val keeperId = keeper.id
    val total = rows.sumOf { stockQtyFromRow(it) }
    val comments = mutableListOf<String>()
    val sources = mutableListOf<String>()
    for (row in rows) {
        if (row.comment.isNotEmpty() && row.comment !in comments) comments.add(row.comment)
        if (row.source.isNotEmpty() && row.source !in sources) sources.add(row.source)
    }
    for (row in rows.drop(1)) {
        db.execSQL("UPDATE attachments SET owner_id=? WHERE owner_type='stock' AND owner_id=?", arrayOf(keeperId, row.id))
        db.execSQL("UPDATE stock_reservations SET stock_item_id=? WHERE stock_item_id=?", arrayOf(keeperId, row.id))
        db.execSQL("DELETE FROM stock_items WHERE id=?", arrayOf(row.id))
    }
    db.execSQL(
        "UPDATE stock_items SET title=?,qty_num=?,quantity=?,comment=?,task_id=NULL WHERE id=?",
        arrayOf(
            cleanStockTitle(title), total,
            if (total > 0) "${Fmt.fmtNum(total)} шт." else "0 шт.",
            comments.joinToString(" · "), keeperId,
        ),
    )
    if (sources.size > 1) db.execSQL("UPDATE stock_items SET source='Склад' WHERE id=?", arrayOf(keeperId))
    return keeperId to total
}

fun Repo.ensureStockItem(db: SQLiteDatabase, title: String, source: String = "Склад", who: String = "", now: String = ""): Pair<Long, Double> {
    val (itemId, total) = mergeStockRows(db, title)
    if (itemId != null) return itemId to total
    db.execSQL(
        """INSERT INTO stock_items
           (title,quantity,qty_num,comment,source,created_by,created_at,task_id)
           VALUES (?, '0 шт.', 0, '', ?, ?, ?, NULL)""",
        arrayOf(cleanStockTitle(title), source, who, now),
    )
    return db.scalar("SELECT last_insert_rowid()") to 0.0
}

fun Repo.pendingStockQuantities(db: SQLiteDatabase): Map<Long, Double> =
    db.list("SELECT stock_item_id,SUM(qty) AS n FROM stock_reservations WHERE applied=0 GROUP BY stock_item_id") {
        it.getLong(0) to it.getDouble(1)
    }.toMap()

/** get_stock_suggestions: остатки одним проходом, включая старые дубликаты. */
fun Repo.stockSuggestions(): List<StockSuggestion> = read { db ->
    val suggestions = LinkedHashMap<String, Triple<String, Double, Double>>()
    db.list("SELECT title FROM stock_items WHERE title IS NOT NULL AND title!='' ORDER BY id DESC LIMIT 500") { it.getString(0) }
        .forEach { title ->
            val key = stockTitleKey(title)
            if (key.isNotEmpty() && key !in suggestions) suggestions[key] = Triple(cleanStockTitle(title), 0.0, 0.0)
        }
    if (suggestions.isEmpty()) return@read emptyList()
    val pending = pendingStockQuantities(db)
    db.list("SELECT id,title,qty_num,quantity FROM stock_items ORDER BY id") { stockFrom(it) }.forEach { row ->
        val key = stockTitleKey(row.title)
        val match = suggestions[key] ?: return@forEach
        val qty = stockQtyFromRow(row)
        suggestions[key] = Triple(
            match.first,
            match.second + qty,
            match.third + maxOf(0.0, qty - (pending[row.id] ?: 0.0)),
        )
    }
    suggestions.values.map { StockSuggestion(it.first, it.second, it.third) }
}

/** reserve_stock_for_task: резервирует только фактически имеющееся; остаток не списывается до готовности. */
fun Repo.reserveStockForTask(db: SQLiteDatabase, taskId: Long, title: String, requested: Double): Double {
    db.execSQL("DELETE FROM stock_reservations WHERE task_id=? AND applied=0", arrayOf(taskId))
    var remaining = maxOf(0.0, requested)
    if (remaining <= 0) return 0.0
    val pending = pendingStockQuantities(db).toMutableMap()
    var reserved = 0.0
    for (row in matchingStockRows(db, title)) {
        val qty = stockQtyFromRow(row)
        val free = maxOf(0.0, qty - (pending[row.id] ?: 0.0))
        val take = minOf(remaining, free)
        if (take > 1e-9) {
            db.execSQL(
                "INSERT INTO stock_reservations (task_id,stock_item_id,stock_title,qty,applied) VALUES (?,?,?,?,0)",
                arrayOf(taskId, row.id, cleanStockTitle(title), take),
            )
            reserved += take
            remaining -= take
            pending[row.id] = (pending[row.id] ?: 0.0) + take
        }
        if (remaining <= 1e-9) break
    }
    return reserved
}

/** apply_stock_reservations: списание при завершении заказа. */
fun Repo.applyStockReservations(db: SQLiteDatabase, taskId: Long) {
    val rows = db.list("SELECT * FROM stock_reservations WHERE task_id=? AND applied=0", listOf(taskId)) { c ->
        Triple(c.lng("id"), c.lng("stock_item_id"), c.dbl("qty"))
    }
    for ((resId, itemId, qty) in rows) {
        val item = db.one("SELECT * FROM stock_items WHERE id=?", itemId)?.let { stockFrom(it) }
        if (item != null) {
            val newQty = maxOf(0.0, stockQtyFromRow(item) - qty)
            db.execSQL(
                "UPDATE stock_items SET qty_num=?,quantity=? WHERE id=?",
                arrayOf(newQty, if (newQty > 0) "${Fmt.fmtNum(newQty)} шт." else "0 шт.", item.id),
            )
        }
        db.execSQL("UPDATE stock_reservations SET applied=1 WHERE id=?", arrayOf(resId))
        val stillReserved = db.scalarD("SELECT COALESCE(SUM(qty),0) FROM stock_reservations WHERE stock_item_id=? AND applied=0", itemId)
        val current = db.one("SELECT qty_num FROM stock_items WHERE id=?", itemId)?.dbl("qty_num") ?: 0.0
        if (current <= 1e-9 && stillReserved <= 1e-9) {
            deleteAttachmentsFor(db, "stock", listOf(itemId))
            db.execSQL("DELETE FROM stock_items WHERE id=?", arrayOf(itemId))
        }
    }
}

/** adjust_stock_qty: добавляет излишек либо уменьшает остаток, не списывая чужие резервации. */
fun Repo.adjustStockQty(db: SQLiteDatabase, title: String, delta: Double, who: String = "", now: String = ""): Pair<Long?, Double> {
    var (itemId, total) = mergeStockRows(db, title)
    if (delta > 1e-9) {
        if (itemId == null) {
            val ensured = ensureStockItem(db, title, "Излишек по заказу", who, now)
            itemId = ensured.first; total = ensured.second
        }
        val newQty = total + delta
        db.execSQL(
            "UPDATE stock_items SET title=?,qty_num=?,quantity=?,created_by=?,created_at=? WHERE id=?",
            arrayOf(cleanStockTitle(title), newQty, "${Fmt.fmtNum(newQty)} шт.", who, now, itemId),
        )
        return itemId to newQty
    }
    if (itemId == null) return null to 0.0
    val pending = db.scalarD("SELECT COALESCE(SUM(qty),0) FROM stock_reservations WHERE stock_item_id=? AND applied=0", itemId)
    val removable = minOf(-delta, maxOf(0.0, total - pending))
    val newQty = maxOf(0.0, total - removable)
    if (newQty <= 1e-9 && pending <= 1e-9) {
        deleteAttachmentsFor(db, "stock", listOf(itemId))
        db.execSQL("DELETE FROM stock_items WHERE id=?", arrayOf(itemId))
        return null to 0.0
    }
    db.execSQL(
        "UPDATE stock_items SET qty_num=?,quantity=? WHERE id=?",
        arrayOf(newQty, if (newQty > 0) "${Fmt.fmtNum(newQty)} шт." else "0 шт.", itemId),
    )
    return itemId to newQty
}

/** restore_stock_reservations: возврат списанного материала при возврате заказа в работу. */
fun Repo.restoreStockReservations(db: SQLiteDatabase, taskId: Long) {
    val rows = db.list("SELECT * FROM stock_reservations WHERE task_id=? AND applied=1", listOf(taskId)) { c ->
        Triple(c.lng("id"), c.str("stock_title"), c.dbl("qty"))
    }
    for ((resId, stockTitle, qty) in rows) {
        val title = stockTitle.ifEmpty { "Материал" }
        val (itemId, total) = ensureStockItem(db, title, "Возврат из заказа", "Система", Fmt.nowStr())
        val newQty = total + qty
        db.execSQL(
            "UPDATE stock_items SET qty_num=?,quantity=? WHERE id=?",
            arrayOf(newQty, "${Fmt.fmtNum(newQty)} шт.", itemId),
        )
        db.execSQL("UPDATE stock_reservations SET stock_item_id=?,applied=0 WHERE id=?", arrayOf(itemId, resId))
    }
}

fun Repo.updateTaskSurplus(db: SQLiteDatabase, task: Task, newSurplus: Double, who: String, now: String) {
    val oldSurplus = maxOf(0.0, task.surplusQty)
    val ns = maxOf(0.0, newSurplus)
    val delta = ns - oldSurplus
    if (kotlin.math.abs(delta) > 1e-9) adjustStockQty(db, task.title, delta, who, now)
    db.execSQL("UPDATE tasks SET surplus_qty=? WHERE id=?", arrayOf(ns, task.id))
}

// ---------- экран склада ----------
fun Repo.stockItems(): List<StockItem> = read { db ->
    val rows = db.list("SELECT * FROM stock_items ORDER BY id DESC") { stockFrom(it) }
    val atts = attachmentsMap(db, "stock", rows.map { it.id })
    val pending = pendingStockQuantities(db)
    rows.map { row ->
        val qty = stockQtyFromRow(row)
        row.copy(
            files = atts[row.id] ?: emptyList(),
            availableQty = maxOf(0.0, qty - (pending[row.id] ?: 0.0)),
        )
    }
}

fun Repo.addStockItem(user: User, title: String, quantityRaw: String, comment: String, files: List<Pair<String, String>>) {
    val t = title.trim()
    if (t.isEmpty()) return
    val qty = Fmt.parseQty(quantityRaw) ?: 0.0
    val cmt = comment.trim()
    val now = Fmt.nowStr()
    val who = "${user.lastName} ${user.firstName}".trim()
    tx { db ->
        val (itemId, total) = ensureStockItem(db, t, "Вручную", who, now)
        val newTotal = total + qty
        val newComment = when {
            cmt.isEmpty() -> null
            else -> cmt
        }
        if (newComment == null) {
            db.execSQL(
                """UPDATE stock_items SET title=?,quantity=?,qty_num=?,source='Вручную',
                   created_by=?,created_at=? WHERE id=?""",
                arrayOf(cleanStockTitle(t), "${Fmt.fmtNum(newTotal)} шт.", newTotal, who, now, itemId),
            )
        } else {
            db.execSQL(
                """UPDATE stock_items SET title=?,quantity=?,qty_num=?,source='Вручную',
                   created_by=?,created_at=?,
                   comment=CASE WHEN comment='' THEN ? WHEN ?='' THEN comment ELSE comment||' · '||? END
                   WHERE id=?""",
                arrayOf(cleanStockTitle(t), "${Fmt.fmtNum(newTotal)} шт.", newTotal, who, now, newComment, newComment, newComment, itemId),
            )
        }
        attachFiles(db, "stock", itemId, files)
    }
}

fun Repo.editStockItem(itemId: Long, title: String, quantityRaw: String, comment: String, files: List<Pair<String, String>>) {
    val t = cleanStockTitle(title)
    if (t.isEmpty()) return
    val parsed = Fmt.parseQty(quantityRaw.trim())
    val cmt = comment.trim()
    tx { db ->
        val cur = db.one("SELECT id,qty_num FROM stock_items WHERE id=?", itemId) ?: return@tx
        val pending = db.scalarD("SELECT COALESCE(SUM(qty),0) FROM stock_reservations WHERE stock_item_id=? AND applied=0", itemId)
        val newQty = if (parsed == null) cur.dbl("qty_num") else maxOf(pending.toDouble(), parsed)
        db.execSQL(
            "UPDATE stock_items SET title=?,quantity=?,qty_num=?,comment=? WHERE id=?",
            arrayOf(t, "${Fmt.fmtNum(newQty)} шт.", newQty, cmt, itemId),
        )
        attachFiles(db, "stock", itemId, files)
    }
}

fun Repo.deleteStockItem(itemId: Long): String? = tx { db ->
    val pending = db.scalarD("SELECT COALESCE(SUM(qty),0) FROM stock_reservations WHERE stock_item_id=? AND applied=0", itemId)
    if (pending > 1e-9) return@tx "Позиция зарезервирована заказами — сначала завершите или удалите их."
    deleteAttachmentsFor(db, "stock", listOf(itemId))
    db.execSQL("DELETE FROM stock_reservations WHERE stock_item_id=?", arrayOf(itemId))
    db.execSQL("DELETE FROM stock_items WHERE id=?", arrayOf(itemId))
    null
}
