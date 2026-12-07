package ru.promtechsnab.pts.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Схема базы один в один как init_db() в PTSv15.py (workshop_pro.db).
 * Файл БД совместим с Python-версией: те же таблицы, колонки и индексы.
 */
class Db(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        const val DB_NAME = "workshop_pro.db"
        const val DB_VERSION = 3
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        setWriteAheadLoggingEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        createSchema(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        createSchema(db)
    }

    private fun addColumn(db: SQLiteDatabase, table: String, name: String, ddl: String) {
        val cur = db.rawQuery("PRAGMA table_info($table)", null)
        var exists = false
        cur.use {
            while (it.moveToNext()) if (it.getString(1) == name) exists = true
        }
        if (!exists) db.execSQL("ALTER TABLE $table ADD COLUMN $name $ddl")
    }

    private fun createSchema(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS pts_chat_pins (user_id INTEGER NOT NULL, scope_key TEXT NOT NULL, PRIMARY KEY(user_id,scope_key))")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS users (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            username TEXT UNIQUE NOT NULL, password TEXT NOT NULL,
            last_name TEXT NOT NULL, first_name TEXT NOT NULL, middle_name TEXT NOT NULL,
            birth_date TEXT DEFAULT '', role TEXT DEFAULT 'Оператор',
            phone TEXT DEFAULT '', position TEXT DEFAULT '', skills TEXT DEFAULT '',
            bio TEXT DEFAULT '', avatar TEXT DEFAULT '', created_at TEXT)"""
        )
        addColumn(db, "users", "birth_date", "TEXT DEFAULT ''")
        addColumn(db, "users", "avatar", "TEXT DEFAULT ''")
        addColumn(db, "users", "last_seen", "INTEGER DEFAULT 0")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS presence_sessions (
            user_id INTEGER NOT NULL, session_key TEXT NOT NULL, client TEXT NOT NULL,
            seq INTEGER NOT NULL, touched_at INTEGER NOT NULL, active INTEGER NOT NULL,
            PRIMARY KEY(user_id,session_key,client))"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_presence_touched ON presence_sessions(touched_at)")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS chat_groups (
            id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, avatar TEXT NOT NULL DEFAULT '',
            owner_id INTEGER NOT NULL, created_at TEXT NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS chat_group_members (
            group_id INTEGER NOT NULL, user_id INTEGER NOT NULL, muted INTEGER NOT NULL DEFAULT 0,
            joined_after INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(group_id,user_id))"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_group_members_user ON chat_group_members(user_id,group_id)")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS profile_photos (
            id INTEGER PRIMARY KEY AUTOINCREMENT, user_id INTEGER NOT NULL,
            file_name TEXT UNIQUE NOT NULL, created_at TEXT DEFAULT '')"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_profile_photos_user ON profile_photos(user_id,id)")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS chat_mutes (
            user_id INTEGER NOT NULL, peer_id INTEGER NOT NULL, PRIMARY KEY(user_id,peer_id))"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS chat_hidden_dms (
            user_id INTEGER NOT NULL, peer_id INTEGER NOT NULL,
            hidden_up_to_id INTEGER NOT NULL DEFAULT 0,
            hidden_contact INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY(user_id,peer_id))"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS chat_revisions (
            scope_key TEXT PRIMARY KEY, revision INTEGER NOT NULL DEFAULT 0)"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS messages (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            user_id INTEGER, sender_name TEXT NOT NULL, text TEXT NOT NULL,
            reply_to_id INTEGER DEFAULT NULL, reply_preview TEXT DEFAULT '', created_at TEXT)"""
        )
        addColumn(db, "messages", "recipient_id", "INTEGER DEFAULT NULL")
        addColumn(db, "messages", "group_id", "INTEGER DEFAULT NULL")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_messages_group ON messages(group_id,id)")
        addColumn(db, "messages", "kind", "TEXT NOT NULL DEFAULT 'message'")
        addColumn(db, "messages", "duration_ms", "INTEGER NOT NULL DEFAULT 0")
        addColumn(db, "messages", "edited_at", "TEXT DEFAULT ''")
        addColumn(db, "messages", "forwarded_from", "TEXT DEFAULT ''")
        addColumn(db, "messages", "pinned", "INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS message_reactions (
            message_id INTEGER NOT NULL, user_id INTEGER NOT NULL,
            reaction TEXT NOT NULL, created_at TEXT NOT NULL,
            PRIMARY KEY(message_id,user_id))"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_messages_recipient ON messages(recipient_id,id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_messages_dialog ON messages(user_id,recipient_id,id)")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS chat_favorites (
            id INTEGER PRIMARY KEY AUTOINCREMENT, owner_id INTEGER NOT NULL, message_id INTEGER NOT NULL,
            sender_name TEXT NOT NULL, text TEXT NOT NULL, kind TEXT NOT NULL, duration_ms INTEGER NOT NULL,
            created_at TEXT, saved_at TEXT NOT NULL, group_id INTEGER, peer_id INTEGER, file_count INTEGER NOT NULL,
            UNIQUE(owner_id,message_id))"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_favorite_owner ON chat_favorites(owner_id,id)")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS chat_favorite_files (
            favorite_id INTEGER NOT NULL, source_id INTEGER NOT NULL, orig_name TEXT NOT NULL, file_name TEXT NOT NULL,
            PRIMARY KEY(favorite_id,source_id))"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_favorite_file_name ON chat_favorite_files(file_name)")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS custom_tabs (
            id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, slug TEXT UNIQUE NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS tasks (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            tab_slug TEXT DEFAULT 'tasks', title TEXT NOT NULL, quantity TEXT NOT NULL,
            deadline TEXT NOT NULL, customer TEXT NOT NULL, comment TEXT DEFAULT '',
            file_path TEXT DEFAULT '', status TEXT DEFAULT 'В работе',
            completed_at TEXT DEFAULT '', created_by TEXT, created_at TEXT)"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS task_comments (
            id INTEGER PRIMARY KEY AUTOINCREMENT, task_id INTEGER NOT NULL,
            author TEXT NOT NULL, text TEXT NOT NULL, created_at TEXT NOT NULL)"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_task_comments_task ON task_comments(task_id,id)")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS workshop_needs (
            id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL,
            quantity TEXT DEFAULT '', comment TEXT DEFAULT '', status TEXT DEFAULT 'Активно',
            created_by TEXT, created_at TEXT, completed_at TEXT DEFAULT '')"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS schedule_meta (
            id INTEGER PRIMARY KEY CHECK (id=1),
            period_title TEXT DEFAULT 'Текущая неделя',
            shift1_info TEXT DEFAULT '1 смена (07:45 - 16:00)',
            shift2_info TEXT DEFAULT '2 смена (15:45 - 00:00)',
            shift3_info TEXT DEFAULT '3 смена (23:45 - 08:00)')"""
        )
        db.execSQL("INSERT OR IGNORE INTO schedule_meta (id) VALUES (1)")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS timesheet_workers (
            id INTEGER PRIMARY KEY AUTOINCREMENT, worker_name TEXT NOT NULL,
            position TEXT DEFAULT '', days_json TEXT DEFAULT '{}')"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS attachments (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            owner_type TEXT NOT NULL, owner_id INTEGER NOT NULL,
            orig_name TEXT NOT NULL, file_name TEXT NOT NULL, created_at TEXT)"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_att_owner ON attachments(owner_type,owner_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_att_file_name ON attachments(file_name)")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS stock_items (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL, quantity TEXT DEFAULT '', qty_num REAL DEFAULT 0,
            comment TEXT DEFAULT '', source TEXT DEFAULT '', created_by TEXT, created_at TEXT)"""
        )
        addColumn(db, "stock_items", "task_id", "INTEGER DEFAULT NULL")
        addColumn(db, "stock_items", "qty_num", "REAL DEFAULT 0")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS timesheet_archives (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            period_title TEXT DEFAULT '', start_date TEXT DEFAULT '',
            days_count INTEGER DEFAULT 16, label TEXT NOT NULL,
            data_json TEXT NOT NULL, created_at TEXT)"""
        )
        db.execSQL("CREATE TABLE IF NOT EXISTS app_settings (key TEXT PRIMARY KEY, value TEXT)")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS user_notification_prefs (
            user_id INTEGER NOT NULL, category TEXT NOT NULL, enabled INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY(user_id,category))"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS notification_events (
            event_key TEXT PRIMARY KEY, created_at TEXT NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS products (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL, customer TEXT DEFAULT '', metal TEXT DEFAULT '',
            comment TEXT DEFAULT '', l_clean REAL DEFAULT 0,
            orders_count INTEGER DEFAULT 0, updated_at TEXT,
            UNIQUE(title,customer))"""
        )
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS stock_reservations (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            task_id INTEGER NOT NULL, stock_item_id INTEGER,
            stock_title TEXT NOT NULL, qty REAL NOT NULL DEFAULT 0,
            applied INTEGER NOT NULL DEFAULT 0)"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_stock_res_task ON stock_reservations(task_id)")
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS chat_reads (
            user_id INTEGER NOT NULL, scope_key TEXT NOT NULL,
            last_read_id INTEGER DEFAULT 0,
            PRIMARY KEY(user_id,scope_key))"""
        )

        for ((key, value) in DEFAULT_SETTINGS) {
            db.execSQL("INSERT OR IGNORE INTO app_settings(key,value) VALUES (?,?)", arrayOf(key, value.toString()))
        }

        for ((col, ddl) in listOf(
            "completed_at" to "TEXT DEFAULT ''",
            "required_qty" to "REAL DEFAULT 0",
            "made_qty" to "REAL DEFAULT 0",
            "debt_qty" to "REAL DEFAULT 0",
            "confirm_note" to "TEXT DEFAULT ''",
            "metal" to "TEXT DEFAULT ''",
            "available_qty" to "REAL DEFAULT 0",
            "l_clean" to "REAL DEFAULT 0",
            "otpil" to "REAL DEFAULT 0",
            "l_total" to "REAL DEFAULT 0",
            "stock_used_qty" to "REAL DEFAULT 0",
            "surplus_qty" to "REAL DEFAULT 0",
        )) addColumn(db, "tasks", col, ddl)
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tasks_status_deadline ON tasks(status,deadline)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_tasks_tab_status ON tasks(tab_slug,status)")

        for ((col, ddl) in listOf(
            "shift1_staff" to "TEXT DEFAULT '[]'",
            "shift2_staff" to "TEXT DEFAULT '[]'",
            "shift3_staff" to "TEXT DEFAULT '[]'",
            "ts_start_date" to "TEXT DEFAULT ''",
            "ts_days" to "INTEGER DEFAULT 16",
        )) addColumn(db, "schedule_meta", col, ddl)

        db.execSQL("UPDATE schedule_meta SET ts_days=16 WHERE ts_days IS NULL OR ts_days<1 OR ts_days>31")
        for (i in 1..3) {
            db.execSQL("UPDATE schedule_meta SET shift${i}_staff='[]' WHERE shift${i}_staff IS NULL")
        }
        db.execSQL(
            """CREATE UNIQUE INDEX IF NOT EXISTS idx_stock_task_unique
               ON stock_items(task_id) WHERE task_id IS NOT NULL"""
        )
    }
}

val DEFAULT_SETTINGS = linkedMapOf(
    "new_hours" to 24.0,
    "otpil_add" to 3.0,
    "zapas" to 2.0,
    "chat_poll_seconds" to 3.0,
    "stock_warning_qty" to 5.0,
)

val SETTING_LIMITS = mapOf(
    "new_hours" to (0.0 to 720.0),
    "otpil_add" to (0.0 to 1000.0),
    "zapas" to (0.0 to 1000.0),
    "chat_poll_seconds" to (2.0 to 30.0),
    "stock_warning_qty" to (0.0 to 100000.0),
)

val ALLOWED_ROLES = listOf("Оператор", "Наладчик", "Администратор")
val STATUSES = listOf("В работе", "Готово", "Долг")
val NON_TASK_TABS = setOf(
    "profile", "settings", "new_tab", "users", "employees", "needs",
    "schedule", "stock", "customers",
)
val TASK_SORTS = mapOf(
    "id" to "id", "title" to "title", "customer" to "customer",
    "deadline" to "deadline", "created_at" to "id",
    "quantity" to "quantity", "made_qty" to "made_qty",
)
