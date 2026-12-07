package ru.promtechsnab.pts.data

/**
 * Настройки чатов, которых нет в исходной схеме: черновики сообщений и архив чатов.
 * Хранятся в таблице app_settings (ключ-значение), поэтому миграция БД не нужна.
 */

private fun Repo.rawSetting(key: String): String =
    read { db -> db.one("SELECT value FROM app_settings WHERE key=?", key)?.getString(0) ?: "" }

private fun Repo.putSetting(key: String, value: String) = tx { db ->
    if (value.isEmpty()) {
        db.execSQL("DELETE FROM app_settings WHERE key=?", arrayOf<Any?>(key))
    } else {
        db.execSQL("INSERT OR REPLACE INTO app_settings(key,value) VALUES (?,?)", arrayOf<Any?>(key, value))
    }
}

// ---------- черновики ----------
fun Repo.chatDraft(userId: Long, scopeKey: String): String =
    rawSetting("chat_draft:$userId:$scopeKey")

fun Repo.setChatDraft(userId: Long, scopeKey: String, text: String) {
    putSetting("chat_draft:$userId:$scopeKey", text.trim().take(2000))
}

// ---------- архив чатов ----------
fun Repo.archivedChats(userId: Long): Set<String> =
    rawSetting("chat_archive:$userId").split(',').filter { it.isNotBlank() }.toSet()

fun Repo.setChatArchived(userId: Long, scopeKey: String, archived: Boolean) {
    val current = archivedChats(userId).toMutableSet()
    if (archived) current.add(scopeKey) else current.remove(scopeKey)
    putSetting("chat_archive:$userId", current.joinToString(","))
}

// ---------- «избранное» / закреплённые сообщения ----------
fun Repo.pinnedInChat(userId: Long, peerId: Long, groupId: Long): List<ChatMessage> = read { db ->
    val (where, args) = chatWhere(userId, peerId, groupId)
    db.list("SELECT m.* FROM messages m WHERE m.pinned=1 AND $where ORDER BY m.id DESC LIMIT 20", args) { msgFrom(it) }
}
