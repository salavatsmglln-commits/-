package ru.promtechsnab.pts.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import ru.promtechsnab.pts.util.Fmt
import ru.promtechsnab.pts.util.Passwords
import java.io.File

/**
 * Репозиторий: порт серверной логики PTSv15.py на локальную SQLite.
 * Все методы синхронные и вызываются из Dispatchers.IO.
 */
class Repo(val context: Context) {
    val dbh = Db(context)
    val uploadsDir: File = File(context.filesDir, "uploads").apply { mkdirs() }
    private val lock = Any()

    val prefs = context.getSharedPreferences("pts_session", Context.MODE_PRIVATE)

    fun <T> tx(block: (SQLiteDatabase) -> T): T = synchronized(lock) {
        val db = dbh.writableDatabase
        db.beginTransaction()
        try {
            val r = block(db)
            db.setTransactionSuccessful()
            r
        } finally {
            db.endTransaction()
        }
    }

    fun <T> read(block: (SQLiteDatabase) -> T): T = synchronized(lock) {
        block(dbh.readableDatabase)
    }

    // ---------- маппинг строк ----------
    fun userFrom(c: Cursor) = User(
        id = c.lng("id"), username = c.str("username"), password = c.str("password"),
        lastName = c.str("last_name"), firstName = c.str("first_name"), middleName = c.str("middle_name"),
        birthDate = c.str("birth_date"), role = c.str("role"), phone = c.str("phone"),
        position = c.str("position"), skills = c.str("skills"), bio = c.str("bio"),
        avatar = c.str("avatar"), createdAt = c.str("created_at"), lastSeen = c.lng("last_seen"),
    )

    fun taskFrom(c: Cursor) = Task(
        id = c.lng("id"), tabSlug = c.str("tab_slug"), title = c.str("title"),
        quantity = c.str("quantity"), deadline = c.str("deadline"), customer = c.str("customer"),
        comment = c.str("comment"), status = c.str("status"), completedAt = c.str("completed_at"),
        createdBy = c.str("created_by"), createdAt = c.str("created_at"),
        requiredQty = c.dbl("required_qty"), madeQty = c.dbl("made_qty"), debtQty = c.dbl("debt_qty"),
        confirmNote = c.str("confirm_note"), metal = c.str("metal"), availableQty = c.dbl("available_qty"),
        lClean = c.dbl("l_clean"), otpil = c.dbl("otpil"), lTotal = c.dbl("l_total"),
        stockUsedQty = c.dbl("stock_used_qty"), surplusQty = c.dbl("surplus_qty"),
    )

    fun attFrom(c: Cursor) = Attachment(
        c.lng("id"), c.str("owner_type"), c.lng("owner_id"), c.str("orig_name"), c.str("file_name"), c.str("created_at"),
    )

    fun commentFrom(c: Cursor) = TaskComment(c.lng("id"), c.lng("task_id"), c.str("author"), c.str("text"), c.str("created_at"))

    fun needFrom(c: Cursor) = Need(
        c.lng("id"), c.str("title"), c.str("quantity"), c.str("comment"),
        c.str("status"), c.str("created_by"), c.str("created_at"), c.str("completed_at"),
    )

    fun stockFrom(c: Cursor) = StockItem(
        c.lng("id"), c.str("title"), c.str("quantity"), c.dbl("qty_num"),
        c.str("comment"), c.str("source"), c.str("created_by"), c.str("created_at"), c.lngOrNull("task_id"),
    )

    fun productFrom(c: Cursor) = Product(
        c.lng("id"), c.str("title"), c.str("customer"), c.str("metal"),
        c.str("comment"), c.dbl("l_clean"), c.int("orders_count"), c.str("updated_at"),
    )

    fun msgFrom(c: Cursor) = ChatMessage(
        id = c.lng("id"), userId = c.lngOrNull("user_id"), recipientId = c.lngOrNull("recipient_id"),
        groupId = c.lngOrNull("group_id"), senderName = c.str("sender_name"), text = c.str("text"),
        replyToId = c.lngOrNull("reply_to_id"), replyPreview = c.str("reply_preview"),
        createdAt = c.str("created_at"), kind = c.str("kind"), durationMs = c.lng("duration_ms"),
        editedAt = c.str("edited_at"), forwardedFrom = c.str("forwarded_from"),
        pinned = c.int("pinned") != 0,
    )

    // ---------- сессия / пользователи ----------
    var sessionUserId: Long
        get() = prefs.getLong("user_id", 0L)
        set(v) { prefs.edit().putLong("user_id", v).apply() }

    fun currentUser(): User? = read { db ->
        val id = sessionUserId
        if (id <= 0) null else db.one("SELECT * FROM users WHERE id=?", id)?.let { userFrom(it) }
    }

    fun touchPresence(userId: Long) {
        tx { db -> db.execSQL("UPDATE users SET last_seen=? WHERE id=?", arrayOf(System.currentTimeMillis() / 1000, userId)) }
    }

    fun login(username: String, password: String): String? {
        val user = read { db -> db.one("SELECT * FROM users WHERE username=?", username.trim())?.let { userFrom(it) } }
        if (user != null && Passwords.check(user.password, password.trim())) {
            sessionUserId = user.id
            touchPresence(user.id)
            return null
        }
        return "Неверный логин или пароль!"
    }

    /** Регистрация: первый пользователь становится администратором (как в register()). */
    fun register(
        username: String, password: String, lastName: String, firstName: String,
        middleName: String, birthDate: String,
    ): String? {
        val u = username.trim(); val p = password.trim()
        val ln = lastName.trim(); val fn = firstName.trim(); val mn = middleName.trim()
        if (u.isEmpty() || p.isEmpty() || ln.isEmpty() || fn.isEmpty() || mn.isEmpty())
            return "Заполните все обязательные поля."
        return tx { db ->
            if (db.scalar("SELECT id FROM users WHERE username=?", u) > 0)
                return@tx "Пользователь с таким ником уже существует!"
            val total = db.scalar("SELECT COUNT(*) FROM users")
            val role = if (total == 0L) "Администратор" else "Оператор"
            db.execSQL(
                """INSERT INTO users
                   (username,password,last_name,first_name,middle_name,birth_date,role,created_at)
                   VALUES (?,?,?,?,?,?,?,?)""",
                arrayOf(u, Passwords.generate(p), ln, fn, mn, Fmt.normDate(birthDate), role, Fmt.nowCreated()),
            )
            val newId = db.scalar("SELECT last_insert_rowid()")
            val latestGeneral = db.scalar(
                "SELECT COALESCE(MAX(id),0) FROM messages WHERE recipient_id IS NULL AND group_id IS NULL"
            )
            markChatRead(db, newId, "general", latestGeneral)
            sessionUserId = newId
            null
        }
    }

    fun logout() {
        sessionUserId = 0L
    }

    fun allUsers(): List<User> = read { db ->
        db.list("SELECT * FROM users ORDER BY last_name,first_name") { userFrom(it) }
    }

    fun userById(id: Long): User? = read { db ->
        db.one("SELECT * FROM users WHERE id=?", id)?.let { userFrom(it) }
    }

    fun saveProfile(
        userId: Long, lastName: String, firstName: String, middleName: String, birthDate: String,
        phone: String, position: String, skills: String, bio: String,
    ): String? {
        val ln = lastName.trim().take(80); val fn = firstName.trim().take(80)
        if (ln.isEmpty() || fn.isEmpty()) return "Укажите имя и фамилию."
        tx { db ->
            db.execSQL(
                """UPDATE users SET last_name=?,first_name=?,middle_name=?,birth_date=?,
                   phone=?,position=?,skills=?,bio=? WHERE id=?""",
                arrayOf(
                    ln, fn, middleName.trim().take(80), Fmt.normDate(birthDate).take(24),
                    phone.trim().take(64), position.trim().take(120), skills.trim().take(1500), bio.trim().take(1500), userId,
                ),
            )
        }
        return null
    }

    fun updateRole(targetId: Long, role: String): String? {
        if (role !in ALLOWED_ROLES) return null
        return tx { db ->
            val target = db.one("SELECT role FROM users WHERE id=?", targetId) ?: return@tx null
            val oldRole = target.str("role")
            if (oldRole == "Администратор" && role != "Администратор" &&
                db.scalar("SELECT COUNT(*) FROM users WHERE role='Администратор'") <= 1
            ) return@tx "Нельзя понизить последнего администратора."
            db.execSQL("UPDATE users SET role=? WHERE id=?", arrayOf(role, targetId))
            null
        }
    }

    /** Удаление пользователя с чисткой связанных данных — порт delete_user(). */
    fun deleteUser(targetId: Long, adminId: Long): String? {
        if (targetId == adminId) return "Нельзя удалить самого себя."
        val files = mutableListOf<String>()
        val err = tx { db ->
            val target = db.one("SELECT role,avatar FROM users WHERE id=?", targetId) ?: return@tx null
            if (target.str("role") == "Администратор" &&
                db.scalar("SELECT COUNT(*) FROM users WHERE role='Администратор'") <= 1
            ) return@tx "Нельзя удалить последнего администратора."
            files.add(target.str("avatar"))
            files.addAll(db.list("SELECT file_name FROM profile_photos WHERE user_id=?", listOf(targetId)) { it.getString(0) })
            db.execSQL("DELETE FROM profile_photos WHERE user_id=?", arrayOf(targetId))
            db.execSQL("DELETE FROM chat_mutes WHERE user_id=? OR peer_id=?", arrayOf(targetId, targetId))
            db.execSQL("DELETE FROM chat_hidden_dms WHERE user_id=? OR peer_id=?", arrayOf(targetId, targetId))
            db.execSQL("DELETE FROM presence_sessions WHERE user_id=?", arrayOf(targetId))
            for (g in db.list("SELECT group_id FROM chat_group_members WHERE user_id=?", listOf(targetId)) { it.getLong(0) }) {
                removeGroupMember(db, g, targetId)
            }
            val sm = db.one("SELECT shift1_staff,shift2_staff,shift3_staff FROM schedule_meta WHERE id=1")
            if (sm != null) {
                for (i in 1..3) {
                    val ids = parseIds(sm.str("shift${i}_staff")).filter { it != targetId }
                    db.execSQL("UPDATE schedule_meta SET shift${i}_staff=? WHERE id=1", arrayOf(org.json.JSONArray(ids).toString()))
                }
            }
            db.execSQL("DELETE FROM chat_reads WHERE user_id=? OR scope_key=?", arrayOf(targetId, "dm:$targetId"))
            val favIds = db.list("SELECT id FROM chat_favorites WHERE owner_id=?", listOf(targetId)) { it.getLong(0) }
            files.addAll(deleteFavoriteEntries(db, favIds))
            db.execSQL("DELETE FROM users WHERE id=?", arrayOf(targetId))
            null
        }
        files.filter { it.isNotEmpty() }.forEach { File(uploadsDir, it).delete() }
        return err
    }

    // ---------- настройки ----------
    fun settings(): AppSettings = read { db ->
        val out = AppSettings()
        val map = HashMap<String, Double>()
        db.list("SELECT key,value FROM app_settings") { it.getString(0) to it.getString(1) }.forEach { (k, v) ->
            val d = v.toDoubleOrNull()
            if (d != null && d.isFinite()) map[k] = d
        }
        fun lim(key: String, def: Double): Double {
            val (lo, hi) = SETTING_LIMITS[key] ?: return def
            return (map[key] ?: def).coerceIn(lo, hi)
        }
        out.copy(
            newHours = lim("new_hours", out.newHours),
            otpilAdd = lim("otpil_add", out.otpilAdd),
            zapas = lim("zapas", out.zapas),
            chatPollSeconds = lim("chat_poll_seconds", out.chatPollSeconds),
            stockWarningQty = lim("stock_warning_qty", out.stockWarningQty),
        )
    }

    fun saveSettings(values: Map<String, String>) {
        tx { db ->
            for ((key, limits) in SETTING_LIMITS) {
                val raw = values[key]?.trim()?.replace(',', '.') ?: continue
                if (raw.isEmpty()) continue
                val v = raw.toDoubleOrNull() ?: continue
                if (!v.isFinite()) continue
                val clamped = v.coerceIn(limits.first, limits.second)
                db.execSQL(
                    "INSERT INTO app_settings(key,value) VALUES (?,?) ON CONFLICT(key) DO UPDATE SET value=excluded.value",
                    arrayOf(key, clamped.toString()),
                )
            }
        }
    }

    fun notificationPrefs(userId: Long): NotificationPrefs = read { db ->
        val map = db.list("SELECT category,enabled FROM user_notification_prefs WHERE user_id=?", listOf(userId)) {
            it.getString(0) to (it.getInt(1) != 0)
        }.toMap()
        val def = NotificationPrefs()
        NotificationPrefs(
            generalChat = true,
            personalChat = map["personal_chat"] ?: def.personalChat,
            groupChat = map["group_chat"] ?: def.groupChat,
            workNewOrder = map["work_new_order"] ?: def.workNewOrder,
            workOverdue = map["work_overdue"] ?: def.workOverdue,
            workCompleted = map["work_completed"] ?: def.workCompleted,
            workNeeds = map["work_needs"] ?: def.workNeeds,
            workSchedule = map["work_schedule"] ?: def.workSchedule,
        )
    }

    fun setNotificationPref(userId: Long, category: String, enabled: Boolean) {
        if (category == "general_chat") return
        tx { db ->
            db.execSQL(
                """INSERT INTO user_notification_prefs(user_id,category,enabled) VALUES (?,?,?)
                   ON CONFLICT(user_id,category) DO UPDATE SET enabled=excluded.enabled""",
                arrayOf(userId, category, if (enabled) 1 else 0),
            )
        }
    }

    // ---------- вложения ----------
    fun attachmentsMap(db: SQLiteDatabase, ownerType: String, ids: List<Long>): Map<Long, List<Attachment>> {
        if (ids.isEmpty()) return emptyMap()
        val ph = ids.joinToString(",") { "?" }
        return db.list(
            "SELECT * FROM attachments WHERE owner_type=? AND owner_id IN ($ph) ORDER BY id ASC",
            listOf(ownerType) + ids,
        ) { attFrom(it) }.groupBy { it.ownerId }
    }

    fun deleteAttachmentsFor(db: SQLiteDatabase, ownerType: String, ownerIds: List<Long>) {
        val ids = ownerIds.distinct()
        if (ids.isEmpty()) return
        val ph = ids.joinToString(",") { "?" }
        val names = db.list(
            "SELECT file_name FROM attachments WHERE owner_type=? AND owner_id IN ($ph)",
            listOf(ownerType) + ids,
        ) { it.getString(0) }
        names.forEach { File(uploadsDir, it).delete() }
        db.execSQL("DELETE FROM attachments WHERE owner_type=? AND owner_id IN ($ph)", (listOf(ownerType) + ids).toTypedArray())
    }

    fun attachFiles(db: SQLiteDatabase, ownerType: String, ownerId: Long, files: List<Pair<String, String>>) {
        if (files.isEmpty()) return
        val now = Fmt.nowStr()
        for ((orig, disk) in files) {
            db.execSQL(
                "INSERT INTO attachments (owner_type,owner_id,orig_name,file_name,created_at) VALUES (?,?,?,?,?)",
                arrayOf(ownerType, ownerId, orig, disk, now),
            )
        }
    }

    fun deleteAttachment(attId: Long, user: User): Boolean {
        val toDelete = mutableListOf<String>()
        tx { db ->
            val att = db.one("SELECT * FROM attachments WHERE id=?", attId)?.let { attFrom(it) } ?: return@tx
            when {
                att.ownerType in listOf("task", "stock") && user.isAdmin -> {
                    db.execSQL("DELETE FROM attachments WHERE id=?", arrayOf(attId))
                    toDelete.add(att.fileName)
                }
                att.ownerType == "message" -> {
                    val msg = db.one("SELECT * FROM messages WHERE id=?", att.ownerId)?.let { msgFrom(it) }
                    if (msg != null && canDeleteChatMessage(db, msg, user)) {
                        val other = if (msg.recipientId != null) (if (msg.userId == user.id) msg.recipientId else msg.userId) else null
                        val hasOther = db.scalar(
                            "SELECT COUNT(*) FROM attachments WHERE owner_type='message' AND owner_id=? AND id<>?",
                            att.ownerId, attId,
                        ) > 0
                        if (msg.kind in listOf("voice", "circle") || (msg.text.isEmpty() && !hasOther)) {
                            toDelete.addAll(deleteChatItems(db, listOf(msg.id)))
                        } else {
                            db.execSQL("DELETE FROM attachments WHERE id=?", arrayOf(attId))
                            toDelete.add(att.fileName)
                        }
                        bumpChatRevision(db, user.id, other ?: 0L, msg.groupId ?: 0L)
                    }
                }
            }
        }
        toDelete.forEach { File(uploadsDir, it).delete() }
        return true
    }

    fun parseIds(json: String?): List<Long> = try {
        val arr = org.json.JSONArray(json ?: "[]")
        (0 until arr.length()).mapNotNull { arr.optLong(it).takeIf { v -> v > 0 } }
    } catch (_: Exception) {
        emptyList()
    }

    fun counts(): Counts = read { db ->
        val today = Fmt.todayStr()
        Counts(
            active = db.scalar("SELECT COUNT(*) FROM tasks WHERE status='В работе'").toInt(),
            overdue = db.scalar("SELECT COUNT(*) FROM tasks WHERE status='В работе' AND deadline!='' AND deadline<?", today).toInt(),
            completed = db.scalar("SELECT COUNT(*) FROM tasks WHERE status='Готово'").toInt(),
            debt = db.scalar("SELECT COUNT(*) FROM tasks WHERE status='Долг'").toInt(),
            needs = db.scalar("SELECT COUNT(*) FROM workshop_needs WHERE status='Активно'").toInt(),
            stock = db.scalar("SELECT COUNT(*) FROM stock_items").toInt(),
            customers = db.scalar("SELECT COUNT(DISTINCT customer) FROM products WHERE customer!=''").toInt(),
        )
    }
}
