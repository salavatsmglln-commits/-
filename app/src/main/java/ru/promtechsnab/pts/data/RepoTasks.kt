package ru.promtechsnab.pts.data

import android.database.sqlite.SQLiteDatabase
import ru.promtechsnab.pts.util.Fmt
import java.io.File
import java.time.Duration
import java.time.LocalDateTime
import java.util.UUID

/** Заказы, вкладки, изделия, заказчики, закуп — порт маршрутов Flask. */

// ---------- список заказов (build_task_sql) ----------
fun Repo.tasks(filter: TaskFilter): List<Task> = read { db ->
    val today = Fmt.todayStr()
    val where = mutableListOf<String>()
    val params = mutableListOf<Any?>()
    val tab = filter.tab
    if (tab in NON_TASK_TABS) return@read emptyList()

    when (tab) {
        "overdue" -> {
            where += listOf("status='В работе'", "deadline!=''", "deadline<?")
            params.add(today)
        }
        "completed" -> where.add("status='Готово'")
        "debt" -> where.add("status='Долг'")
        else -> {
            where.add("tab_slug=?"); params.add(tab)
            if (filter.status !in STATUSES) where.add("status='В работе'")
        }
    }
    if (filter.status in STATUSES) {
        where.add("status=?"); params.add(filter.status)
    }
    val q = filter.q.trim()
    if (q.isNotEmpty()) {
        val like = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        where.add("(title LIKE ? ESCAPE '\\' OR customer LIKE ? ESCAPE '\\' OR comment LIKE ? ESCAPE '\\' OR quantity LIKE ? ESCAPE '\\' OR metal LIKE ? ESCAPE '\\')")
        repeat(5) { params.add(like) }
    }
    if (filter.customer.trim().isNotEmpty()) {
        where.add("customer=?"); params.add(filter.customer.trim())
    }
    val from = Fmt.normDate(filter.dateFrom)
    val to = Fmt.normDate(filter.dateTo)
    if (from.isNotEmpty()) { where += listOf("deadline!=''", "deadline>=?"); params.add(from) }
    if (to.isNotEmpty()) { where += listOf("deadline!=''", "deadline<=?"); params.add(to) }

    val sortKey = TASK_SORTS[filter.sort]
    val order = if (sortKey != null) {
        "$sortKey ${if (filter.dir == "asc") "ASC" else "DESC"}"
    } else when (tab) {
        "overdue" -> "deadline ASC"
        "completed", "debt" -> "id DESC"
        else -> "id ASC"
    }
    val sql = "SELECT * FROM tasks WHERE ${where.joinToString(" AND ")} ORDER BY $order, id ASC"
    val raw = db.list(sql, params) { taskFrom(it) }
    val ids = raw.map { it.id }
    val atts = attachmentsMap(db, "task", ids)
    val comments = if (ids.isEmpty()) emptyMap() else {
        val ph = ids.joinToString(",") { "?" }
        db.list("SELECT * FROM task_comments WHERE task_id IN ($ph) ORDER BY id", ids) { commentFrom(it) }
            .groupBy { it.taskId }
    }
    val settings = settings()
    val now = LocalDateTime.now()
    raw.map { t ->
        val created = Fmt.parseDt(t.createdAt)
        val isNew = created != null && settings.newHours > 0 &&
            !now.isBefore(created) && Duration.between(created, now).toMinutes() < (settings.newHours * 60).toLong()
        t.copy(
            files = atts[t.id] ?: emptyList(),
            comments = comments[t.id] ?: emptyList(),
            isOverdue = Fmt.isOverdue(t.deadline, today),
            isNew = isNew,
        )
    }
}

fun Repo.taskById(id: Long): Task? = read { db ->
    db.one("SELECT * FROM tasks WHERE id=?", id)?.let { taskFrom(it) }
}

// ---------- добавление заказа (add_task) ----------
fun Repo.addTask(
    user: User, tabSlug: String, title: String, quantity: String, availableRaw: String,
    deadline: String, customer: String, metal: String, comment: String, lCleanRaw: String,
    files: List<Pair<String, String>>,
): Long? {
    val t = title.trim(); val q = quantity.trim()
    if (t.isEmpty() || q.isEmpty()) return null
    val required = Fmt.resolveRequired(q, "")
    val available = Fmt.parseNum(availableRaw, 0.0)
    val lClean = Fmt.parseNum(lCleanRaw, 0.0)
    val dl = Fmt.normDate(deadline)
    val cust = customer.trim(); val met = metal.trim(); val cmt = comment.trim()
    val now = Fmt.nowStr()
    val complete = required > 0 && available + 1e-9 >= required
    val status = if (complete) "Готово" else "В работе"
    val completedAt = if (complete) now else ""
    val readyQty = if (required > 0) minOf(available, required) else available
    val note = when {
        available > 0 && required > 0 -> "В наличии: ${Fmt.fmtNum(available)} из ${Fmt.fmtNum(required)} шт."
        available > 0 -> "В наличии: ${Fmt.fmtNum(available)} шт."
        else -> ""
    }
    var taskId: Long = 0
    tx { db ->
        val s = settings()
        val (otpil, lTotal) = Fmt.calcLengths(lClean, required, available, s.otpilAdd, s.zapas)
        val who = "${user.firstName} ${user.lastName}"
        db.execSQL(
            """INSERT INTO tasks
               (tab_slug,title,quantity,deadline,customer,metal,comment,status,
                completed_at,created_by,created_at,required_qty,available_qty,
                made_qty,confirm_note,l_clean,otpil,l_total)
               VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""",
            arrayOf(
                tabSlug, t, q, dl, cust, met, cmt, status, completedAt, who, now,
                required, available, readyQty, note, lClean, otpil, lTotal,
            ),
        )
        taskId = db.scalar("SELECT last_insert_rowid()")
        val reserved = reserveStockForTask(db, taskId, t, if (required > 0) minOf(available, required) else available)
        db.execSQL("UPDATE tasks SET stock_used_qty=? WHERE id=?", arrayOf(reserved, taskId))
        attachFiles(db, "task", taskId, files)
        upsertProduct(db, t, cust, met, cmt, lClean, 1)
        if (complete) applyStockReservations(db, taskId)
    }
    return taskId
}

// ---------- редактирование заказа (edit_task) ----------
fun Repo.editTask(
    taskId: Long, title: String, quantity: String, madeRaw: String, deadline: String,
    customer: String, metal: String, comment: String, lCleanRaw: String,
    files: List<Pair<String, String>>,
): Boolean {
    val t = title.trim(); val q = quantity.trim()
    if (t.isEmpty() || q.isEmpty()) return false
    val required = Fmt.resolveRequired(q, "")
    val made = Fmt.parseNum(madeRaw, 0.0)
    val lClean = Fmt.parseNum(lCleanRaw, 0.0)
    var ok = false
    tx { db ->
        val task = db.one("SELECT * FROM tasks WHERE id=?", taskId)?.let { taskFrom(it) } ?: return@tx
        ok = true
        val s = settings()
        val available = task.availableQty
        val (otpil, lTotal) = Fmt.calcLengths(lClean, required, available, s.otpilAdd, s.zapas)
        var stockUsed = task.stockUsedQty
        if (task.status != "Готово") {
            stockUsed = reserveStockForTask(db, taskId, t, if (required > 0) minOf(available, required) else available)
        }
        val debt = made - required
        db.execSQL(
            """UPDATE tasks SET title=?,quantity=?,required_qty=?,deadline=?,customer=?,
               metal=?,comment=?,made_qty=?,l_clean=?,otpil=?,l_total=?,stock_used_qty=?,
               debt_qty=CASE WHEN status='Долг' THEN ? ELSE debt_qty END
               WHERE id=?""",
            arrayOf(
                t, q, required, Fmt.normDate(deadline), customer.trim(), metal.trim(), comment.trim(),
                made, lClean, otpil, lTotal, stockUsed, debt, taskId,
            ),
        )
        attachFiles(db, "task", taskId, files)
        upsertProduct(db, t, customer.trim(), metal.trim(), comment.trim(), lClean, 0)
    }
    return ok
}

fun Repo.setMadeQty(taskId: Long, madeRaw: String) {
    val made = Fmt.parseNum(madeRaw, 0.0)
    tx { db ->
        db.execSQL(
            """UPDATE tasks SET made_qty=?,
               debt_qty=CASE WHEN status='Долг' THEN ?-required_qty ELSE debt_qty END
               WHERE id=?""",
            arrayOf(made, made, taskId),
        )
    }
}

// ---------- подтверждение количества (confirm_task) ----------
fun Repo.confirmTask(user: User, taskId: Long, producedRaw: String): String? {
    val raw = producedRaw.trim()
    if (raw.length > 32 || !Regex("[0-9]+(?:[.,][0-9]+)?").matches(raw))
        return "Количество не сохранено. Укажите число от нуля и нажмите «Подтвердить»."
    val produced = raw.replace(',', '.').toDouble()
    val now = Fmt.nowStr()
    val who = "${user.firstName} ${user.lastName}"
    var completed = false
    tx { db ->
        val task = db.one("SELECT * FROM tasks WHERE id=?", taskId)?.let { taskFrom(it) } ?: return@tx
        if (task.status == "Готово") return@tx
        val required = Fmt.taskRequiredQty(task.requiredQty, task.quantity)
        val complete = required <= 0 || produced + 1e-9 >= required
        val surplus = if (required > 0) maxOf(0.0, produced - required) else 0.0
        val status: String; val savedMade: Double; val debt: Double; val completedAt: String; val note: String
        if (complete) {
            status = "Готово"
            savedMade = if (required > 0) minOf(produced, required) else produced
            debt = 0.0
            completedAt = now
            note = if (required > 0) {
                var n = "Изготовлено ${Fmt.fmtNum(produced)} из ${Fmt.fmtNum(required)} шт. → Готово"
                if (surplus > 1e-9) n += " · +${Fmt.fmtNum(surplus)} шт. → Склад"
                n
            } else "Подтверждено: ${Fmt.fmtNum(produced)} шт. → Готово"
            applyStockReservations(db, taskId)
            updateTaskSurplus(db, task, surplus, who, now)
            completed = true
        } else {
            status = "Долг"
            savedMade = produced
            debt = produced - required
            completedAt = ""
            note = "Изготовлено ${Fmt.fmtNum(produced)} из ${Fmt.fmtNum(required)} шт. → Долг"
        }
        db.execSQL(
            "UPDATE tasks SET made_qty=?,debt_qty=?,status=?,completed_at=?,confirm_note=? WHERE id=?",
            arrayOf(savedMade, debt, status, completedAt, note, taskId),
        )
    }
    return null
}

// ---------- закрытие долга вручную (settle_debt) ----------
fun Repo.settleDebt(taskId: Long) {
    tx { db ->
        val task = db.one("SELECT * FROM tasks WHERE id=?", taskId)?.let { taskFrom(it) } ?: return@tx
        if (task.status != "Долг") return@tx
        applyStockReservations(db, taskId)
        val now = Fmt.nowStr()
        var note = task.confirmNote.replace("→ Долг", "→ Готово (долг закрыт вручную)")
        if (note.isEmpty()) note = "Долг закрыт вручную → Готово"
        db.execSQL(
            "UPDATE tasks SET status='Готово',debt_qty=0,completed_at=?,confirm_note=? WHERE id=?",
            arrayOf(now, note, taskId),
        )
    }
}

// ---------- смена статуса (change_status) ----------
fun Repo.changeStatus(taskId: Long, newStatusRaw: String) {
    val newStatus = if (newStatusRaw in STATUSES) newStatusRaw else "В работе"
    val completedAt = if (newStatus == "Готово") Fmt.nowStr() else ""
    tx { db ->
        val task = db.one("SELECT * FROM tasks WHERE id=?", taskId)?.let { taskFrom(it) } ?: return@tx
        if (newStatus == "Готово") {
            applyStockReservations(db, taskId)
        } else if (task.status == "Готово" && newStatus == "В работе") {
            restoreStockReservations(db, taskId)
            updateTaskSurplus(db, task, 0.0, "Система", Fmt.nowStr())
        }
        db.execSQL(
            """UPDATE tasks SET status=?,completed_at=?,
               debt_qty=CASE WHEN ?='В работе' THEN 0 ELSE debt_qty END,
               confirm_note=CASE WHEN ?='В работе' THEN '' ELSE confirm_note END
               WHERE id=?""",
            arrayOf(newStatus, completedAt, newStatus, newStatus, taskId),
        )
    }
}

fun Repo.deleteTaskReservations(db: SQLiteDatabase, taskIds: List<Long>) {
    val ids = taskIds.distinct()
    if (ids.isEmpty()) return
    val ph = ids.joinToString(",") { "?" }
    db.execSQL("DELETE FROM stock_reservations WHERE task_id IN ($ph)", ids.toTypedArray())
}

fun Repo.deleteTask(taskId: Long) {
    tx { db ->
        deleteAttachmentsFor(db, "task", listOf(taskId))
        deleteTaskReservations(db, listOf(taskId))
        db.execSQL("DELETE FROM task_comments WHERE task_id=?", arrayOf(taskId))
        db.execSQL("DELETE FROM tasks WHERE id=?", arrayOf(taskId))
    }
}

fun Repo.clearCompletedTasks() {
    tx { db ->
        val ids = db.list("SELECT id FROM tasks WHERE status='Готово'") { it.getLong(0) }
        if (ids.isNotEmpty()) {
            deleteAttachmentsFor(db, "task", ids)
            deleteTaskReservations(db, ids)
            val ph = ids.joinToString(",") { "?" }
            db.execSQL("DELETE FROM task_comments WHERE task_id IN ($ph)", ids.toTypedArray())
            db.execSQL("DELETE FROM tasks WHERE id IN ($ph)", ids.toTypedArray())
        }
    }
}

fun Repo.addTaskComment(user: User, taskId: Long, text: String) {
    val t = text.trim()
    if (t.isEmpty()) return
    tx { db ->
        db.execSQL(
            "INSERT INTO task_comments(task_id,author,text,created_at) VALUES (?,?,?,?)",
            arrayOf(taskId, "${user.firstName} ${user.lastName}", t, Fmt.nowStr()),
        )
    }
}

// ---------- вкладки ----------
fun Repo.customTabs(): List<CustomTab> = read { db ->
    db.list("SELECT * FROM custom_tabs ORDER BY id") { CustomTab(it.lng("id"), it.str("name"), it.str("slug")) }
}

fun Repo.createTab(name: String): String? {
    val n = name.trim()
    if (n.isEmpty()) return null
    val slug = "tab_" + UUID.randomUUID().toString().replace("-", "").take(10)
    tx { db -> db.execSQL("INSERT INTO custom_tabs(name,slug) VALUES (?,?)", arrayOf(n, slug)) }
    return slug
}

fun Repo.editTab(tabId: Long, name: String) {
    val n = name.trim()
    if (n.isEmpty()) return
    tx { db -> db.execSQL("UPDATE custom_tabs SET name=? WHERE id=?", arrayOf(n, tabId)) }
}

fun Repo.deleteTab(tabId: Long) {
    tx { db ->
        val row = db.one("SELECT slug FROM custom_tabs WHERE id=?", tabId) ?: return@tx
        val slug = row.str("slug")
        val ids = db.list("SELECT id FROM tasks WHERE tab_slug=?", listOf(slug)) { it.getLong(0) }
        if (ids.isNotEmpty()) {
            deleteAttachmentsFor(db, "task", ids)
            deleteTaskReservations(db, ids)
            val ph = ids.joinToString(",") { "?" }
            db.execSQL("DELETE FROM task_comments WHERE task_id IN ($ph)", ids.toTypedArray())
            db.execSQL("DELETE FROM tasks WHERE id IN ($ph)", ids.toTypedArray())
        }
        db.execSQL("DELETE FROM custom_tabs WHERE id=?", arrayOf(tabId))
    }
}

// ---------- изделия / заказчики ----------
fun Repo.upsertProduct(db: SQLiteDatabase, title: String, customer: String, metal: String, comment: String, lClean: Double, inc: Int) {
    val t = title.trim()
    if (t.isEmpty()) return
    val now = Fmt.nowProduct()
    db.execSQL(
        """INSERT INTO products
           (title,customer,metal,comment,l_clean,orders_count,updated_at)
           VALUES (?,?,?,?,?,?,?)
           ON CONFLICT(title,customer) DO UPDATE SET
             metal=excluded.metal, comment=excluded.comment, l_clean=excluded.l_clean,
             orders_count=products.orders_count+?, updated_at=excluded.updated_at""",
        arrayOf(t, customer.trim(), metal.trim(), comment.trim(), lClean, maxOf(1, inc), now, inc),
    )
}

fun Repo.productCatalog(): List<Product> = read { db ->
    db.list("SELECT * FROM products ORDER BY updated_at DESC,id DESC LIMIT 1500") { productFrom(it) }
}

fun Repo.editProduct(productId: Long, title: String, metal: String, lClean: String, comment: String) {
    val t = title.trim()
    if (t.isEmpty()) return
    tx { db ->
        db.execSQL(
            "UPDATE products SET title=?,metal=?,l_clean=?,comment=? WHERE id=?",
            arrayOf(t, metal.trim(), lClean.trim(), comment.trim(), productId),
        )
    }
}

fun Repo.deleteProduct(productId: Long) {
    tx { db -> db.execSQL("DELETE FROM products WHERE id=?", arrayOf(productId)) }
}

fun Repo.customersList(): List<CustomerGroup> = read { db ->
    val activeMap = db.list(
        "SELECT customer,COUNT(*) AS n FROM tasks WHERE status!='Готово' AND customer!='' GROUP BY customer"
    ) { it.getString(0) to it.getInt(1) }.toMap()
    val groups = LinkedHashMap<String, MutableList<Product>>()
    db.list("SELECT * FROM products WHERE customer!='' ORDER BY customer COLLATE NOCASE,title COLLATE NOCASE") { productFrom(it) }
        .forEach { groups.getOrPut(it.customer) { mutableListOf() }.add(it) }
    groups.map { (name, products) ->
        CustomerGroup(name, products, activeMap[name] ?: 0, products.sumOf { it.ordersCount })
    }
}

fun Repo.taskCustomers(): List<String> = read { db ->
    db.list("SELECT DISTINCT customer FROM tasks WHERE customer IS NOT NULL AND customer!='' ORDER BY customer") { it.getString(0) }
}

// ---------- закуп (needs) ----------
fun Repo.needs(active: Boolean): List<Need> = read { db ->
    if (active) db.list("SELECT * FROM workshop_needs WHERE status='Активно' ORDER BY id") { needFrom(it) }
    else db.list("SELECT * FROM workshop_needs WHERE status!='Активно' ORDER BY id DESC") { needFrom(it) }
}

fun Repo.addNeed(user: User, title: String, quantity: String, comment: String): Long? {
    val t = title.trim()
    if (t.isEmpty()) return null
    return tx { db ->
        db.execSQL(
            """INSERT INTO workshop_needs (title,quantity,comment,status,created_by,created_at)
               VALUES (?,?,?,'Активно',?,?)""",
            arrayOf(t, quantity.trim(), comment.trim(), "${user.firstName} ${user.lastName}", Fmt.nowStr()),
        )
        db.scalar("SELECT last_insert_rowid()")
    }
}

fun Repo.toggleNeed(needId: Long, status: String) {
    val st = if (status in listOf("Активно", "Выполнено")) status else "Активно"
    val completed = if (st == "Выполнено") Fmt.nowStr() else ""
    tx { db ->
        db.execSQL("UPDATE workshop_needs SET status=?,completed_at=? WHERE id=?", arrayOf(st, completed, needId))
    }
}

fun Repo.editNeed(needId: Long, title: String, quantity: String, comment: String) {
    val t = title.trim()
    if (t.isEmpty()) return
    tx { db ->
        db.execSQL(
            "UPDATE workshop_needs SET title=?,quantity=?,comment=? WHERE id=?",
            arrayOf(t, quantity.trim(), comment.trim(), needId),
        )
    }
}

fun Repo.deleteNeed(needId: Long) {
    tx { db -> db.execSQL("DELETE FROM workshop_needs WHERE id=?", arrayOf(needId)) }
}
