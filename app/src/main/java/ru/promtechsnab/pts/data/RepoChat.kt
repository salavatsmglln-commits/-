package ru.promtechsnab.pts.data

import android.database.sqlite.SQLiteDatabase
import ru.promtechsnab.pts.util.Fmt
import java.io.File

/** Чат: порт /api/messages, /api/send_message, групп, избранного и очистки из PTSv15.py. */

const val CHAT_LIMIT = 120
const val MAX_FAVORITES = 5000
const val MAX_GROUP_MEMBERS = 500

fun Repo.chatScopeKey(peerId: Long = 0, groupId: Long = 0): String =
    if (groupId > 0) "group:$groupId" else if (peerId > 0) "dm:$peerId" else "general"

fun Repo.chatRevisionKey(userId: Long, peerId: Long = 0, groupId: Long = 0): String =
    if (peerId > 0 && groupId <= 0) "dm:${minOf(userId, peerId)}:${maxOf(userId, peerId)}"
    else chatScopeKey(0, groupId)

fun Repo.bumpChatRevision(db: SQLiteDatabase, userId: Long, peerId: Long = 0, groupId: Long = 0) {
    db.execSQL(
        """INSERT INTO chat_revisions(scope_key,revision) VALUES(?,1)
           ON CONFLICT(scope_key) DO UPDATE SET revision=revision+1""",
        arrayOf(chatRevisionKey(userId, peerId, groupId)),
    )
}

/** chat_where: область видимости сообщений (общий / личный / группа). */
fun Repo.chatWhere(userId: Long, peerId: Long = 0, groupId: Long = 0): Pair<String, List<Any?>> = when {
    groupId > 0 -> "m.group_id=?" to listOf(groupId)
    peerId <= 0 -> "m.group_id IS NULL AND m.recipient_id IS NULL" to emptyList()
    else -> ("m.group_id IS NULL AND ((m.user_id=? AND m.recipient_id=?) OR (m.user_id=? AND m.recipient_id=?))"
        to listOf(userId, peerId, peerId, userId))
}

fun Repo.markChatRead(db: SQLiteDatabase, userId: Long, scopeKey: String, lastId: Long) {
    if (lastId <= 0) return
    val current = db.one("SELECT last_read_id FROM chat_reads WHERE user_id=? AND scope_key=?", userId, scopeKey)?.getLong(0) ?: 0
    if (current >= lastId) return
    db.execSQL(
        """INSERT INTO chat_reads (user_id,scope_key,last_read_id) VALUES (?,?,?)
           ON CONFLICT(user_id,scope_key) DO UPDATE SET last_read_id=excluded.last_read_id
           WHERE COALESCE(chat_reads.last_read_id,0)<excluded.last_read_id""",
        arrayOf(userId, scopeKey, lastId),
    )
}

fun Repo.markChatRead(userId: Long, peerId: Long, groupId: Long, lastId: Long) {
    tx { db -> markChatRead(db, userId, chatScopeKey(peerId, groupId), lastId) }
}

/** chat_unread: непрочитанные в общем, личных и группах. */
fun Repo.chatUnread(userId: Long): ChatUnread = read { db ->
    val lastGeneral = db.one("SELECT last_read_id FROM chat_reads WHERE user_id=? AND scope_key='general'", userId)?.getLong(0) ?: 0
    val general = db.scalar(
        """SELECT COUNT(*) FROM messages
           WHERE recipient_id IS NULL AND group_id IS NULL AND id>?
             AND (user_id IS NULL OR user_id!=?)""",
        lastGeneral, userId,
    ).toInt()
    val dm = db.list(
        """SELECT m.user_id AS peer,COUNT(*) AS n
           FROM messages m
           LEFT JOIN chat_reads cr ON cr.user_id=? AND cr.scope_key='dm:'||m.user_id
           LEFT JOIN chat_hidden_dms hd ON hd.user_id=? AND hd.peer_id=m.user_id
           WHERE m.group_id IS NULL AND m.recipient_id=? AND m.user_id IS NOT NULL AND m.user_id!=?
             AND m.user_id IN (SELECT id FROM users)
             AND m.id>MAX(COALESCE(cr.last_read_id,0),COALESCE(hd.hidden_up_to_id,0))
           GROUP BY m.user_id""",
        listOf(userId, userId, userId, userId),
    ) { it.getLong(0) to it.getInt(1) }.toMap()
    val groups = db.list(
        """SELECT g.group_id,COUNT(*)
           FROM chat_group_members g LEFT JOIN chat_reads cr
             ON cr.user_id=g.user_id AND cr.scope_key='group:'||g.group_id
           JOIN messages m ON m.group_id=g.group_id AND m.id>COALESCE(cr.last_read_id,g.joined_after)
           WHERE g.user_id=? AND (m.user_id IS NULL OR m.user_id!=?) GROUP BY g.group_id""",
        listOf(userId, userId),
    ) { it.getLong(0) to it.getInt(1) }.toMap()
    ChatUnread(general + dm.values.sum() + groups.values.sum(), general, dm, groups)
}

fun Repo.chatExcerpt(msg: ChatMessage): String =
    msg.text.trim().ifEmpty {
        when (msg.kind) {
            "voice" -> "Голосовое сообщение"
            "circle" -> "Видеосообщение"
            "photo" -> "Фото"
            "video" -> "Видео"
            "audio" -> "Аудио"
            "sticker" -> "Стикер"
            "gif" -> "GIF"
            else -> "Вложение"
        }
    }

fun Repo.chatFileKind(fileName: String, kind: String = "message"): String {
    if (kind in listOf("voice", "circle", "photo", "video", "audio", "file", "sticker", "gif")) return kind
    val ext = fileName.substringAfterLast('.', "").lowercase()
    return when {
        ext in setOf("png", "jpg", "jpeg", "webp", "bmp", "ico") -> "photo"
        ext == "gif" -> "gif"
        ext in setOf("mp4", "webm", "mov", "m4v") -> "video"
        ext in setOf("m4a", "weba", "ogg", "opus", "mp3", "wav", "aac", "flac") -> "audio"
        else -> "file"
    }
}

fun Repo.canDeleteChatMessagePublic(msg: ChatMessage, user: User): Boolean = read { db -> canDeleteChatMessage(db, msg, user) }

fun Repo.canDeleteChatMessage(db: SQLiteDatabase, msg: ChatMessage, user: User): Boolean {
    if (msg.groupId != null && msg.groupId > 0) {
        val group = groupPayload(db, msg.groupId, user.id)
        return group != null && (msg.userId == user.id || group.ownerId == user.id)
    }
    if (msg.recipientId != null) return user.id == msg.userId || user.id == msg.recipientId
    return user.isAdmin || msg.userId == user.id
}

// ---------- список сообщений ----------
data class ChatWindow(
    val messages: List<ChatMessage>, val hasMore: Boolean, val latestId: Long,
    val peer: User?, val group: ChatGroup?,
)

fun Repo.chatMessages(userId: Long, peerId: Long = 0, groupId: Long = 0, before: Long = 0, markRead: Boolean = true): ChatWindow? = read { db ->
    if (groupId > 0 && groupPayload(db, groupId, userId) == null) return@read null
    val peer = if (peerId > 0) db.one("SELECT * FROM users WHERE id=?", peerId)?.let { userFrom(it) } else null
    if (peerId > 0 && peer == null) return@read null
    var (where, params) = chatWhere(userId, peerId, groupId)
    val p = params.toMutableList()
    if (peerId > 0) {
        val hidden = db.one("SELECT hidden_up_to_id FROM chat_hidden_dms WHERE user_id=? AND peer_id=?", userId, peerId)?.getLong(0) ?: 0
        if (hidden > 0) { where += " AND m.id>?"; p.add(hidden) }
    }
    if (before > 0) { where += " AND m.id<?"; p.add(before) }
    val rows = db.list("SELECT m.* FROM messages m WHERE $where ORDER BY m.id DESC LIMIT ${CHAT_LIMIT + 1}", p) { msgFrom(it) }
    val window = rows.take(CHAT_LIMIT).reversed()
    val ids = window.map { it.id }
    if (markRead && ids.isNotEmpty() && before <= 0) markChatRead(db, userId, chatScopeKey(peerId, groupId), ids.last())
    val files = attachmentsMap(db, "message", ids)
    val saved = if (ids.isEmpty()) emptySet() else {
        val ph = ids.joinToString(",") { "?" }
        db.list("SELECT message_id FROM chat_favorites WHERE owner_id=? AND message_id IN ($ph)", listOf(userId) + ids) { it.getLong(0) }.toSet()
    }
    val reactionState = chatReactionState(db, ids, userId)
    val messages = window.map { m ->
        m.copy(
            files = files[m.id] ?: emptyList(),
            favorite = m.id in saved,
            reactions = reactionState[m.id]?.first ?: emptyList(),
            myReaction = reactionState[m.id]?.second.orEmpty(),
        )
    }
    ChatWindow(messages, rows.size > CHAT_LIMIT, ids.lastOrNull() ?: 0, peer, if (groupId > 0) groupDetails(db, groupId, userId) else null)
}

private fun Repo.chatReactionState(
    db: SQLiteDatabase,
    ids: List<Long>,
    userId: Long,
): Map<Long, Pair<List<ChatReaction>, String>> {
    if (ids.isEmpty()) return emptyMap()
    val ph = ids.joinToString(",") { "?" }
    val rows = db.list(
        "SELECT message_id,user_id,reaction FROM message_reactions WHERE message_id IN ($ph) ORDER BY created_at",
        ids,
    ) { Triple(it.getLong(0), it.getLong(1), it.getString(2)) }
    return rows.groupBy { it.first }.mapValues { (_, values) ->
        val counts = values.groupingBy { it.third }.eachCount()
            .map { (emoji, count) -> ChatReaction(emoji, count) }
            .sortedByDescending { it.count }
        counts to values.firstOrNull { it.second == userId }?.third.orEmpty()
    }
}

// ---------- отправка (api_send_message) ----------
fun Repo.sendMessage(
    user: User, text: String, peerId: Long = 0, groupId: Long = 0, replyId: Long = 0,
    kind: String = "message", durationMs: Long = 0, files: List<Pair<String, String>> = emptyList(),
    forwardedFrom: String = "",
): String? {
    val t = text.trim().take(2000)
    val knownKinds = listOf("message", "voice", "circle", "photo", "video", "audio", "file", "sticker", "gif")
    if (kind !in knownKinds) return "Неизвестный тип сообщения."
    if (peerId > 0 && peerId == user.id) return "Получатель не найден."
    if (peerId > 0 && groupId > 0) return "Укажите только один чат для отправки."
    if (files.size > 12) return "В одном сообщении можно отправить до 12 файлов."
    if (t.isEmpty() && files.isEmpty()) return "Напишите сообщение или прикрепите файл."
    if (kind in listOf("voice", "circle") && (durationMs < 350 || durationMs > (if (kind == "circle") 60_500 else 300_500)))
        return "Запись слишком короткая или превышает допустимую длину."
    val inferredKinds = files.map { chatFileKind(it.second) }.distinct()
    val effectiveKind = when {
        kind != "message" -> kind
        inferredKinds.size == 1 -> inferredKinds.first()
        else -> "message"
    }
    val now = Fmt.nowStr()
    val sender = "${user.lastName} ${user.firstName}".trim()
    return tx { db ->
        if (peerId > 0 && db.scalar("SELECT COUNT(*) FROM users WHERE id=?", peerId) <= 0) return@tx "Получатель не найден."
        if (groupId > 0 && !groupMember(db, groupId, user.id)) return@tx "Группа недоступна."
        var replyPreview = ""
        var replyTo: Long? = null
        if (replyId > 0) {
            val (where, params) = chatWhere(user.id, peerId, groupId)
            val original = db.one("SELECT m.* FROM messages m WHERE m.id=? AND $where", *(listOf(replyId) + params).toTypedArray())?.let { msgFrom(it) }
                ?: return@tx "Исходное сообщение уже недоступно. Снимите цитату и повторите."
            replyTo = replyId
            val preview = chatExcerpt(original)
            replyPreview = "${original.senderName}: ${preview.take(90)}${if (preview.length > 90) "…" else ""}"
        }
        db.execSQL(
            """INSERT INTO messages
               (user_id,recipient_id,group_id,sender_name,text,reply_to_id,reply_preview,created_at,kind,duration_ms,forwarded_from)
               VALUES (?,?,?,?,?,?,?,?,?,?,?)""",
            arrayOf(
                user.id, if (peerId > 0) peerId else null, if (groupId > 0) groupId else null,
                sender, t, replyTo, replyPreview, now, effectiveKind, durationMs, forwardedFrom.take(160),
            ),
        )
        val messageId = db.scalar("SELECT last_insert_rowid()")
        attachFiles(db, "message", messageId, files)
        if (peerId > 0) {
            db.execSQL(
                "UPDATE chat_hidden_dms SET hidden_contact=0 WHERE (user_id=? AND peer_id=?) OR (user_id=? AND peer_id=?)",
                arrayOf(user.id, peerId, peerId, user.id),
            )
        }
        markChatRead(db, user.id, chatScopeKey(peerId, groupId), messageId)
        bumpChatRevision(db, user.id, peerId, groupId)
        null
    }
}

fun Repo.editChatMessage(
    user: User,
    messageId: Long,
    text: String,
    peerId: Long = 0,
    groupId: Long = 0,
): String? {
    val t = text.trim().take(2000)
    return tx { db ->
        val (where, params) = chatWhere(user.id, peerId, groupId)
        val msg = db.one("SELECT m.* FROM messages m WHERE m.id=? AND $where", *(listOf(messageId) + params).toTypedArray())?.let { msgFrom(it) }
            ?: return@tx "Сообщение недоступно."
        if (msg.userId != user.id) return@tx "Редактировать можно только свои сообщения."
        val hasFiles = db.scalar(
            "SELECT COUNT(*) FROM attachments WHERE owner_type='message' AND owner_id=?",
            messageId,
        ) > 0
        if (t.isEmpty() && !hasFiles) return@tx "Сообщение не может быть пустым."
        db.execSQL(
            "UPDATE messages SET text=?,edited_at=? WHERE id=?",
            arrayOf(t, Fmt.nowStr(), messageId),
        )
        bumpChatRevision(db, user.id, peerId, groupId)
        null
    }
}

fun Repo.toggleChatReaction(
    user: User,
    messageId: Long,
    reaction: String,
    peerId: Long = 0,
    groupId: Long = 0,
): String? {
    if (reaction.isEmpty() || reaction.length > 8) return "Недоступная реакция."
    return tx { db ->
        if (groupId > 0 && groupPayload(db, groupId, user.id) == null) return@tx "Группа недоступна."
        val (where, params) = chatWhere(user.id, peerId, groupId)
        val queryArgs = listOf(messageId) + params
        val exists = db.scalar(
            "SELECT COUNT(*) FROM messages m WHERE m.id=? AND $where",
            *queryArgs.toTypedArray(),
        ) > 0
        if (!exists) return@tx "Сообщение недоступно."
        val current = db.one(
            "SELECT reaction FROM message_reactions WHERE message_id=? AND user_id=?",
            messageId, user.id,
        )?.getString(0)
        if (current == reaction) {
            db.execSQL("DELETE FROM message_reactions WHERE message_id=? AND user_id=?", arrayOf(messageId, user.id))
        } else {
            db.execSQL(
                """INSERT INTO message_reactions(message_id,user_id,reaction,created_at) VALUES(?,?,?,?)
                   ON CONFLICT(message_id,user_id) DO UPDATE SET reaction=excluded.reaction,created_at=excluded.created_at""",
                arrayOf(messageId, user.id, reaction, Fmt.nowStr()),
            )
        }
        bumpChatRevision(db, user.id, peerId, groupId)
        null
    }
}

fun Repo.setChatMessagePinned(
    user: User,
    messageId: Long,
    pinned: Boolean,
    peerId: Long = 0,
    groupId: Long = 0,
): String? = tx { db ->
    val (where, params) = chatWhere(user.id, peerId, groupId)
    val msg = db.one("SELECT m.* FROM messages m WHERE m.id=? AND $where", *(listOf(messageId) + params).toTypedArray())?.let { msgFrom(it) }
        ?: return@tx "Сообщение недоступно."
    val allowed = when {
        groupId > 0 -> {
            val group = groupPayload(db, groupId, user.id)
            group != null && (group.ownerId == user.id || user.isAdmin || msg.userId == user.id)
        }
        peerId > 0 -> msg.userId == user.id
        else -> user.isAdmin || msg.userId == user.id
    }
    if (!allowed) return@tx "Закреплять сообщения может владелец чата или автор."
    db.execSQL("UPDATE messages SET pinned=? WHERE id=?", arrayOf(if (pinned) 1 else 0, messageId))
    bumpChatRevision(db, user.id, peerId, groupId)
    null
}

fun Repo.forwardChatMessage(
    user: User,
    source: ChatMessage,
    peerId: Long = 0,
    groupId: Long = 0,
): String? {
    val files = source.files.map { it.origName to it.fileName }
    return sendMessage(
        user = user,
        text = source.text,
        peerId = peerId,
        groupId = groupId,
        kind = source.kind,
        durationMs = source.durationMs,
        files = files,
        forwardedFrom = source.senderName,
    )
}

// ---------- удаление сообщений ----------
fun Repo.unreferencedChatFiles(db: SQLiteDatabase, names: List<String>): List<String> {
    val out = mutableListOf<String>()
    for (name in names.distinct()) {
        if (name.isEmpty()) continue
        val used = db.scalar(
            """SELECT (SELECT COUNT(*) FROM attachments WHERE file_name=?)
               + (SELECT COUNT(*) FROM chat_favorite_files WHERE file_name=?)
               + (SELECT COUNT(*) FROM users WHERE avatar=?)
               + (SELECT COUNT(*) FROM profile_photos WHERE file_name=?)
               + (SELECT COUNT(*) FROM chat_groups WHERE avatar=?)""",
            name, name, name, name, name,
        )
        if (used <= 0) out.add(name)
    }
    return out
}

fun Repo.deleteChatItems(db: SQLiteDatabase, ids: List<Long>, keepFiles: Boolean = false): List<String> {
    val removedFiles = mutableListOf<String>()
    val batch = ids.distinct()
    if (batch.isEmpty()) return removedFiles
    val ph = batch.joinToString(",") { "?" }
    val removed: List<Long>
    if (keepFiles) {
        val withFiles = db.list("SELECT DISTINCT owner_id FROM attachments WHERE owner_type='message' AND owner_id IN ($ph)", batch) { it.getLong(0) }.toSet()
        if (withFiles.isNotEmpty()) {
            val keep = withFiles.joinToString(",") { "?" }
            db.execSQL("UPDATE messages SET text='',reply_to_id=NULL,reply_preview='' WHERE id IN ($keep)", withFiles.toTypedArray())
        }
        removed = batch.filter { it !in withFiles }
    } else {
        removed = batch
        removedFiles.addAll(db.list("SELECT file_name FROM attachments WHERE owner_type='message' AND owner_id IN ($ph)", batch) { it.getString(0) })
        db.execSQL("DELETE FROM attachments WHERE owner_type='message' AND owner_id IN ($ph)", batch.toTypedArray())
    }
    db.execSQL("UPDATE messages SET reply_preview='',reply_to_id=NULL WHERE reply_to_id IN ($ph)", batch.toTypedArray())
    db.execSQL("DELETE FROM message_reactions WHERE message_id IN ($ph)", batch.toTypedArray())
    if (removed.isNotEmpty()) {
        val drop = removed.joinToString(",") { "?" }
        db.execSQL("DELETE FROM messages WHERE id IN ($drop)", removed.toTypedArray())
    }
    return unreferencedChatFiles(db, removedFiles)
}

fun Repo.deleteMessages(user: User, ids: List<Long>, peerId: Long = 0, groupId: Long = 0): String? {
    if (ids.isEmpty() || ids.size > 200) return "Выберите от одного до 200 сообщений."
    val files = mutableListOf<String>()
    val err = tx { db ->
        val (where, params) = chatWhere(user.id, peerId, groupId)
        val ph = ids.joinToString(",") { "?" }
        val matched = db.list("SELECT m.* FROM messages m WHERE $where AND m.id IN ($ph)", params + ids) { msgFrom(it) }
        if (matched.size != ids.distinct().size || matched.any { !canDeleteChatMessage(db, it, user) })
            return@tx "Часть сообщений уже удалена или вам недоступна."
        files.addAll(deleteChatItems(db, ids))
        val first = matched[0]
        val other = if (first.recipientId != null) (if (first.userId == user.id) first.recipientId else first.userId) ?: 0L else 0L
        bumpChatRevision(db, user.id, other, first.groupId ?: 0L)
        null
    }
    files.forEach { File(uploadsDir, it).delete() }
    return err
}

/** Очистка чата: full — удалить всё, keep_files — оставить файлы. */
fun Repo.clearChat(user: User, peerId: Long = 0, groupId: Long = 0, keepFiles: Boolean = false): String? {
    if (peerId <= 0 && groupId <= 0 && !user.isAdmin) return "Очистка общего чата доступна администратору."
    val files = mutableListOf<String>()
    val err = tx { db ->
        if (groupId > 0) {
            val group = groupPayload(db, groupId, user.id) ?: return@tx "Группа недоступна."
            if (group.ownerId != user.id) return@tx "Очистка группы доступна владельцу."
        }
        val (where, params) = chatWhere(user.id, peerId, groupId)
        val ids = db.list("SELECT m.id FROM messages m WHERE $where", params) { it.getLong(0) }
        files.addAll(deleteChatItems(db, ids, keepFiles))
        if (ids.isNotEmpty()) bumpChatRevision(db, user.id, peerId, groupId)
        null
    }
    files.forEach { File(uploadsDir, it).delete() }
    return err
}

// ---------- группы ----------
fun Repo.groupMember(db: SQLiteDatabase, gid: Long, uid: Long): Boolean =
    db.scalar("SELECT COUNT(*) FROM chat_group_members WHERE group_id=? AND user_id=?", gid, uid) > 0

fun Repo.groupPayload(db: SQLiteDatabase, gid: Long, uid: Long): ChatGroup? {
    val c = db.one(
        """SELECT g.id,g.name,g.avatar,g.owner_id,g.created_at,me.muted
           FROM chat_groups g JOIN chat_group_members me ON me.group_id=g.id
           WHERE g.id=? AND me.user_id=?""", gid, uid,
    ) ?: return null
    return ChatGroup(c.lng("id"), c.str("name"), c.str("avatar"), c.lng("owner_id"), c.str("created_at"), muted = c.int("muted") != 0)
}

fun Repo.groupDetails(db: SQLiteDatabase, gid: Long, uid: Long): ChatGroup? {
    val group = groupPayload(db, gid, uid) ?: return null
    val members = db.list("SELECT user_id FROM chat_group_members WHERE group_id=?", listOf(gid)) { it.getLong(0) }
    return group.copy(memberIds = members)
}

fun Repo.groupDetails(gid: Long, uid: Long): ChatGroup? = read { db -> groupDetails(db, gid, uid) }

fun Repo.groupSummaries(userId: Long): List<ChatGroup> = read { db ->
    val unread = chatUnread(userId)
    db.list(
        """SELECT g.id,g.name,g.avatar,g.owner_id,g.created_at,gm.muted,
                  (SELECT MAX(id) FROM messages WHERE group_id=g.id) AS mid
           FROM chat_group_members gm JOIN chat_groups g ON g.id=gm.group_id
           WHERE gm.user_id=? ORDER BY COALESCE(mid,0) DESC, g.id DESC""",
        listOf(userId),
    ) { c ->
        val gid = c.lng("id")
        val mid = c.lng("mid")
        val last = if (mid > 0) db.one("SELECT * FROM messages WHERE id=?", mid)?.let { msgFrom(it) } else null
        ChatGroup(
            gid, c.str("name"), c.str("avatar"), c.lng("owner_id"), c.str("created_at"),
            muted = c.int("muted") != 0, lastMessage = last, unread = unread.groups[gid] ?: 0,
        )
    }
}

fun Repo.createGroup(user: User, name: String, memberIds: List<Long>, avatar: String = ""): String? {
    val n = name.trim().replace(Regex("\\s+"), " ")
    if (n.isEmpty() || n.length > 80) return "Укажите название группы (до 80 символов)."
    val ids = (listOf(user.id) + memberIds).distinct()
    if (ids.size > MAX_GROUP_MEMBERS) return "Выберите участников (не более 500 в группе)."
    return tx { db ->
        for (id in ids) if (db.scalar("SELECT COUNT(*) FROM users WHERE id=?", id) <= 0) return@tx "Участник не найден."
        db.execSQL(
            "INSERT INTO chat_groups(name,avatar,owner_id,created_at) VALUES(?,?,?,?)",
            arrayOf(n, avatar, user.id, Fmt.nowStr()),
        )
        val gid = db.scalar("SELECT last_insert_rowid()")
        for (p in ids) db.execSQL("INSERT INTO chat_group_members(group_id,user_id) VALUES(?,?)", arrayOf(gid, p))
        null
    }
}

fun Repo.editGroup(user: User, gid: Long, name: String, avatar: String?, removePhoto: Boolean): String? {
    val n = name.trim().replace(Regex("\\s+"), " ")
    if (n.isEmpty() || n.length > 80) return "Укажите название группы (до 80 символов)."
    var previous = ""
    val err = tx { db ->
        val group = groupPayload(db, gid, user.id) ?: return@tx "Группа недоступна."
        if (group.ownerId != user.id) return@tx "Настройки группы меняет владелец."
        previous = group.avatar
        val newAvatar = avatar ?: if (removePhoto) "" else previous
        db.execSQL("UPDATE chat_groups SET name=?,avatar=? WHERE id=?", arrayOf(n, newAvatar, gid))
        if (previous.isNotEmpty() && previous != newAvatar) {
            val used = db.scalar(
                """SELECT (SELECT COUNT(*) FROM chat_groups WHERE avatar=?)
                   + (SELECT COUNT(*) FROM users WHERE avatar=?)
                   + (SELECT COUNT(*) FROM profile_photos WHERE file_name=?)
                   + (SELECT COUNT(*) FROM attachments WHERE file_name=?)""",
                previous, previous, previous, previous,
            )
            if (used <= 0) File(uploadsDir, previous).delete()
        }
        null
    }
    return err
}

fun Repo.deleteGroupCompletely(db: SQLiteDatabase, gid: Long): List<String> {
    val avatar = db.one("SELECT avatar FROM chat_groups WHERE id=?", gid)?.getString(0) ?: ""
    val msgIds = db.list("SELECT id FROM messages WHERE group_id=?", listOf(gid)) { it.getLong(0) }
    val diskFiles = mutableListOf<String>()
    if (msgIds.isNotEmpty()) diskFiles.addAll(deleteChatItems(db, msgIds))
    db.execSQL("DELETE FROM chat_group_members WHERE group_id=?", arrayOf(gid))
    db.execSQL("DELETE FROM chat_reads WHERE scope_key=?", arrayOf("group:$gid"))
    db.execSQL("DELETE FROM chat_revisions WHERE scope_key=?", arrayOf("group:$gid"))
    db.execSQL("DELETE FROM chat_groups WHERE id=?", arrayOf(gid))
    if (avatar.isNotEmpty()) {
        val used = db.scalar(
            """SELECT (SELECT COUNT(*) FROM chat_groups WHERE avatar=?)
               + (SELECT COUNT(*) FROM users WHERE avatar=?)
               + (SELECT COUNT(*) FROM profile_photos WHERE file_name=?)
               + (SELECT COUNT(*) FROM attachments WHERE file_name=?)""",
            avatar, avatar, avatar, avatar,
        )
        if (used <= 0) diskFiles.add(avatar)
    }
    return diskFiles
}

fun Repo.removeGroupMember(db: SQLiteDatabase, gid: Long, uid: Long): List<String> {
    db.execSQL("DELETE FROM chat_group_members WHERE group_id=? AND user_id=?", arrayOf(gid, uid))
    db.execSQL("DELETE FROM chat_reads WHERE user_id=? AND scope_key=?", arrayOf(uid, "group:$gid"))
    val remaining = db.one("SELECT MIN(user_id) FROM chat_group_members WHERE group_id=?", gid)?.getLong(0) ?: 0
    if (remaining <= 0) return deleteGroupCompletely(db, gid)
    db.execSQL("UPDATE chat_groups SET owner_id=? WHERE id=? AND owner_id=?", arrayOf(remaining, gid, uid))
    return emptyList()
}

/** Действия с группой: invite / remove / leave / delete. */
fun Repo.groupAction(user: User, gid: Long, action: String, memberIds: List<Long> = emptyList(), userId: Long = 0): String? {
    val files = mutableListOf<String>()
    val err = tx { db ->
        val group = groupPayload(db, gid, user.id) ?: return@tx "Группа недоступна."
        when (action) {
            "delete" -> {
                if (group.ownerId != user.id && !user.isAdmin) return@tx "Удалить группу для всех может владелец или администратор."
                files.addAll(deleteGroupCompletely(db, gid))
            }
            "leave" -> files.addAll(removeGroupMember(db, gid, user.id))
            "remove" -> {
                if (group.ownerId != user.id) return@tx "Приглашать и удалять участников может владелец группы."
                if (userId <= 0 || userId == user.id || !groupMember(db, gid, userId)) return@tx "Участник не найден."
                files.addAll(removeGroupMember(db, gid, userId))
            }
            "invite" -> {
                if (group.ownerId != user.id) return@tx "Приглашать и удалять участников может владелец группы."
                val ids = memberIds.distinct()
                if (ids.isEmpty()) return@tx "Выберите сотрудников для приглашения."
                for (id in ids) if (db.scalar("SELECT COUNT(*) FROM users WHERE id=?", id) <= 0) return@tx "Участник не найден."
                val previous = db.list("SELECT user_id FROM chat_group_members WHERE group_id=?", listOf(gid)) { it.getLong(0) }.toSet()
                val fresh = ids.filter { it !in previous }
                if (previous.size + fresh.size > MAX_GROUP_MEMBERS) return@tx "В группе может быть не более 500 участников."
                val latest = db.scalar("SELECT COALESCE(MAX(id),0) FROM messages WHERE group_id=?", gid)
                for (p in fresh) db.execSQL("INSERT INTO chat_group_members(group_id,user_id,joined_after) VALUES(?,?,?)", arrayOf(gid, p, latest))
            }
            else -> return@tx "Неизвестное действие."
        }
        null
    }
    files.forEach { File(uploadsDir, it).delete() }
    return err
}

// ---------- личные чаты: список, скрытие, mute ----------
fun Repo.chatPeers(userId: Long): List<ChatPeer> = read { db ->
    val unread = chatUnread(userId)
    val muted = db.list("SELECT peer_id FROM chat_mutes WHERE user_id=? AND peer_id<>0", listOf(userId)) { it.getLong(0) }.toSet()
    val hidden = db.list("SELECT peer_id,hidden_up_to_id,hidden_contact FROM chat_hidden_dms WHERE user_id=?", listOf(userId)) {
        Triple(it.getLong(0), it.getLong(1), it.getInt(2) != 0)
    }
    val hiddenMap = hidden.associate { it.first to (it.second to it.third) }
    val peers = LinkedHashMap<Long, ChatMessage>()
    val rows = db.list(
        """SELECT m.* FROM messages m JOIN (
             SELECT sub.other_id, MAX(sub.id) AS max_id FROM (
               SELECT m1.id, m1.recipient_id AS other_id FROM messages m1
               LEFT JOIN chat_hidden_dms hd ON hd.user_id=? AND hd.peer_id=m1.recipient_id
               WHERE m1.user_id=? AND m1.recipient_id IS NOT NULL AND m1.group_id IS NULL
                 AND m1.id > COALESCE(hd.hidden_up_to_id, 0)
               UNION ALL
               SELECT m2.id, m2.user_id AS other_id FROM messages m2
               LEFT JOIN chat_hidden_dms hd ON hd.user_id=? AND hd.peer_id=m2.user_id
               WHERE m2.recipient_id=? AND m2.user_id IS NOT NULL AND m2.group_id IS NULL
                 AND m2.id > COALESCE(hd.hidden_up_to_id, 0)
             ) sub GROUP BY sub.other_id
           ) latest ON m.id=latest.max_id ORDER BY m.id DESC""",
        listOf(userId, userId, userId, userId),
    ) { msgFrom(it) }
    for (row in rows) {
        val other = if (row.userId == userId) row.recipientId else row.userId
        if (other != null && other != userId && other !in peers) peers[other] = row
    }
    // Скрытые контакты (hidden_contact=1) тоже показываем в списке.
    for ((pid, pair) in hiddenMap) {
        if (pair.second && pid !in peers && pid != userId) peers[pid] = ChatMessage(0, null, null, null, "", "", null, "", "", "message", 0)
    }
    peers.mapNotNull { (pid, last) ->
        val u = db.one("SELECT * FROM users WHERE id=?", pid)?.let { userFrom(it) } ?: return@mapNotNull null
        ChatPeer(u, if (last.id > 0) last else null, unread.dm[pid] ?: 0, pid in muted)
    }.sortedByDescending { it.lastMessage?.id ?: 0 }
}

fun Repo.generalLastMessage(): ChatMessage? = read { db ->
    db.one("SELECT * FROM messages WHERE recipient_id IS NULL AND group_id IS NULL ORDER BY id DESC LIMIT 1")?.let { msgFrom(it) }
}

fun Repo.setChatMuted(userId: Long, peerId: Long, groupId: Long, muted: Boolean) {
    tx { db ->
        if (groupId > 0) {
            db.execSQL("UPDATE chat_group_members SET muted=? WHERE group_id=? AND user_id=?", arrayOf(if (muted) 1 else 0, groupId, userId))
        } else {
            if (muted) db.execSQL("INSERT OR IGNORE INTO chat_mutes(user_id,peer_id) VALUES(?,?)", arrayOf(userId, peerId))
            else db.execSQL("DELETE FROM chat_mutes WHERE user_id=? AND peer_id=?", arrayOf(userId, peerId))
        }
    }
}

fun Repo.isChatMuted(userId: Long, peerId: Long, groupId: Long): Boolean = read { db ->
    if (groupId > 0) db.scalar("SELECT muted FROM chat_group_members WHERE group_id=? AND user_id=?", groupId, userId) > 0
    else db.scalar("SELECT COUNT(*) FROM chat_mutes WHERE user_id=? AND peer_id=?", userId, peerId) > 0
}

/** Удаление личного чата: для себя (скрыть) или для всех. */
fun Repo.deleteDm(user: User, peerId: Long, forAll: Boolean): String? {
    if (peerId <= 0 || peerId == user.id) return "Чат не найден."
    val files = mutableListOf<String>()
    val err = tx { db ->
        if (db.scalar("SELECT COUNT(*) FROM users WHERE id=?", peerId) <= 0) return@tx "Сотрудник не найден."
        val (where, params) = chatWhere(user.id, peerId, 0)
        val maxId = db.scalarD("SELECT COALESCE(MAX(m.id),0) FROM messages m WHERE $where", *params.toTypedArray()).toLong()
        if (forAll) {
            val ids = db.list("SELECT m.id FROM messages m WHERE $where", params) { it.getLong(0) }
            if (ids.isNotEmpty()) {
                files.addAll(deleteChatItems(db, ids))
                bumpChatRevision(db, user.id, peerId, 0)
            }
            db.execSQL(
                "DELETE FROM chat_reads WHERE (user_id=? AND scope_key=?) OR (user_id=? AND scope_key=?)",
                arrayOf(user.id, "dm:$peerId", peerId, "dm:${user.id}"),
            )
            for ((a, b) in listOf(user.id to peerId, peerId to user.id)) {
                db.execSQL(
                    """INSERT INTO chat_hidden_dms(user_id,peer_id,hidden_up_to_id,hidden_contact)
                       VALUES(?,?,0,1)
                       ON CONFLICT(user_id,peer_id) DO UPDATE SET hidden_up_to_id=0, hidden_contact=1""",
                    arrayOf(a, b),
                )
            }
        } else {
            db.execSQL(
                """INSERT INTO chat_hidden_dms(user_id,peer_id,hidden_up_to_id,hidden_contact)
                   VALUES(?,?,?,1)
                   ON CONFLICT(user_id,peer_id) DO UPDATE
                   SET hidden_up_to_id=MAX(chat_hidden_dms.hidden_up_to_id, excluded.hidden_up_to_id),
                       hidden_contact=1""",
                arrayOf(user.id, peerId, maxId),
            )
            if (maxId > 0) markChatRead(db, user.id, "dm:$peerId", maxId)
        }
        null
    }
    files.forEach { File(uploadsDir, it).delete() }
    return err
}

// ---------- избранное ----------
fun Repo.favorites(userId: Long, query: String = ""): List<Favorite> = read { db ->
    val q = Fmt.searchCasefold(query.trim())
    db.list(
        """SELECT f.* FROM chat_favorites f
           WHERE f.owner_id=? AND (f.group_id IS NULL OR EXISTS
             (SELECT 1 FROM chat_group_members acl WHERE acl.group_id=f.group_id AND acl.user_id=?))
           ORDER BY f.id DESC LIMIT 500""",
        listOf(userId, userId),
    ) { c ->
        Favorite(
            c.lng("id"), c.lng("owner_id"), c.lng("message_id"), c.str("sender_name"), c.str("text"),
            c.str("kind"), c.lng("duration_ms"), c.str("created_at"), c.str("saved_at"),
            c.lngOrNull("group_id"), c.lngOrNull("peer_id"), c.int("file_count"),
        )
    }.filter { q.isEmpty() || Fmt.searchCasefold(it.text).contains(q) || Fmt.searchCasefold(it.senderName).contains(q) }
        .map { fav ->
            fav.copy(files = db.list(
                "SELECT source_id,orig_name,file_name FROM chat_favorite_files WHERE favorite_id=? ORDER BY source_id",
                listOf(fav.id),
            ) { Attachment(it.getLong(0), "favorite", fav.id, it.getString(1), it.getString(2), "") })
        }
}

fun Repo.addFavorites(user: User, messageIds: List<Long>): String? {
    val ids = messageIds.distinct()
    if (ids.isEmpty() || ids.size > 200) return "Выберите от одного до 200 сообщений."
    return tx { db ->
        val ph = ids.joinToString(",") { "?" }
        val messages = db.list(
            """SELECT m.* FROM messages m WHERE m.id IN ($ph)
               AND (m.group_id IS NOT NULL OR m.recipient_id IS NULL OR ? IN (m.user_id,m.recipient_id))
               AND (m.group_id IS NULL OR EXISTS (SELECT 1 FROM chat_group_members acl WHERE acl.group_id=m.group_id AND acl.user_id=?))
               ORDER BY m.id""",
            ids + listOf(user.id, user.id),
        ) { msgFrom(it) }
        if (messages.size != ids.size) return@tx "Часть сообщений удалена или вам недоступна."
        val previous = db.list("SELECT message_id FROM chat_favorites WHERE owner_id=? AND message_id IN ($ph)", listOf(user.id) + ids) { it.getLong(0) }.toSet()
        val fresh = messages.filter { it.id !in previous }
        val total = db.scalar("SELECT COUNT(*) FROM chat_favorites WHERE owner_id=?", user.id)
        if (total + fresh.size > MAX_FAVORITES) return@tx "В избранном уже 5000 сообщений."
        val filesByMsg = attachmentsMap(db, "message", fresh.map { it.id })
        val now = Fmt.nowStr()
        for (m in fresh) {
            val others = if (m.userId == user.id) m.recipientId else m.userId
            val peerId = if (m.recipientId != null && m.groupId == null) others else null
            val files = filesByMsg[m.id] ?: emptyList()
            db.execSQL(
                """INSERT INTO chat_favorites(owner_id,message_id,sender_name,text,
                   kind,duration_ms,created_at,saved_at,group_id,peer_id,file_count)
                   VALUES (?,?,?,?,?,?,?,?,?,?,?)""",
                arrayOf(user.id, m.id, m.senderName, m.text, m.kind, m.durationMs, m.createdAt, now, m.groupId, peerId, files.size),
            )
            val fid = db.scalar("SELECT last_insert_rowid()")
            for (f in files) {
                db.execSQL(
                    "INSERT INTO chat_favorite_files(favorite_id,source_id,orig_name,file_name) VALUES(?,?,?,?)",
                    arrayOf(fid, f.id, f.origName, f.fileName),
                )
            }
        }
        null
    }
}

fun Repo.deleteFavoriteEntries(db: SQLiteDatabase, ids: List<Long>): List<String> {
    if (ids.isEmpty()) return emptyList()
    val ph = ids.joinToString(",") { "?" }
    // Файлы избранного ссылаются на файлы сообщений — удаляем только записи избранного.
    db.execSQL("DELETE FROM chat_favorite_files WHERE favorite_id IN ($ph)", ids.toTypedArray())
    db.execSQL("DELETE FROM chat_favorites WHERE id IN ($ph)", ids.toTypedArray())
    return emptyList()
}

fun Repo.deleteFavorites(user: User, ids: List<Long>): String? {
    if (ids.isEmpty()) return "Выделите сообщения, которые хотите удалить из избранного."
    return tx { db ->
        val ph = ids.joinToString(",") { "?" }
        val count = db.scalar("SELECT COUNT(*) FROM chat_favorites WHERE id IN ($ph) AND owner_id=?", *ids.toTypedArray(), user.id)
        if (count.toInt() != ids.distinct().size) return@tx "Часть избранного уже недоступна."
        deleteFavoriteEntries(db, ids)
        null
    }
}

fun Repo.toggleFavorite(user: User, messageId: Long): Boolean {
    val existing = read { db -> db.scalar("SELECT id FROM chat_favorites WHERE owner_id=? AND message_id=?", user.id, messageId) }
    return if (existing > 0) {
        deleteFavorites(user, listOf(existing))
        false
    } else {
        addFavorites(user, listOf(messageId)) == null
    }
}

// ---------- поиск по сообщениям ----------
fun Repo.searchMessages(userId: Long, query: String, peerId: Long = 0, groupId: Long = 0): List<ChatMessage> = read { db ->
    val q = Fmt.searchCasefold(query.trim())
    if (q.isEmpty()) return@read emptyList()
    val terms = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val (scopeWhere, scopeParams) = if (peerId > 0 || groupId > 0) chatWhere(userId, peerId, groupId)
    else ("""(m.group_id IS NULL AND m.recipient_id IS NULL)
             OR (m.recipient_id IS NOT NULL AND ? IN (m.user_id,m.recipient_id))
             OR (m.group_id IS NOT NULL AND EXISTS (SELECT 1 FROM chat_group_members acl WHERE acl.group_id=m.group_id AND acl.user_id=?))""")
        .let { it to listOf(userId, userId) }
    val rows = db.list("SELECT m.* FROM messages m WHERE $scopeWhere ORDER BY m.id DESC LIMIT 2000", scopeParams) { msgFrom(it) }
    rows.filter { m ->
        val body = Fmt.searchCasefold(m.text)
        terms.all { body.contains(it) }
    }.take(100)
}

// ---------- медиа чата ----------
fun Repo.chatMedia(peerId: Long, userId: Long): List<Attachment> = read { db ->
    val (where, params) = chatWhere(userId, peerId, 0)
    val ids = db.list("SELECT m.id FROM messages m WHERE $where ORDER BY m.id DESC LIMIT 500", params) { it.getLong(0) }
    if (ids.isEmpty()) return@read emptyList()
    val ph = ids.joinToString(",") { "?" }
    db.list("SELECT * FROM attachments WHERE owner_type='message' AND owner_id IN ($ph) ORDER BY id DESC", ids) { attFrom(it) }
}

// Личные закреплённые чаты; сообщения и реакции используют существующую схему PTS.
data class ChatDisplayState(val pinnedMessage: ChatMessage?, val peerReadId: Long, val groupReadIds: Set<Long>)
fun Repo.chatDisplayState(uid: Long, peerId: Long, groupId: Long): ChatDisplayState = read { db ->
    if (groupId > 0 && groupPayload(db, groupId, uid) == null) return@read ChatDisplayState(null, 0, emptySet())
    val (where, args) = chatWhere(uid, peerId, groupId)
    val pin = db.one("SELECT m.* FROM messages m WHERE m.pinned=1 AND $where ORDER BY m.id DESC LIMIT 1", *args.toTypedArray())?.let { msgFrom(it) }
    val read = if (peerId > 0) db.one("SELECT last_read_id FROM chat_reads WHERE user_id=? AND scope_key=?", peerId, "dm:$uid")?.getLong(0) ?: 0L else 0L
    val groupReadIds = if (groupId > 0) db.list("""SELECT m.id FROM messages m
        WHERE m.group_id=? AND m.user_id=? AND EXISTS (
          SELECT 1 FROM chat_group_members gm JOIN chat_reads cr ON cr.user_id=gm.user_id AND cr.scope_key=?
          WHERE gm.group_id=? AND gm.user_id!=? AND gm.joined_after<m.id AND cr.last_read_id>=m.id
        )""", listOf(groupId, uid, "group:$groupId", groupId, uid)) { it.getLong(0) }.toSet() else emptySet()
    ChatDisplayState(pin, read, groupReadIds)
}
fun Repo.pinnedChats(uid: Long): Set<String> = read { db ->
    db.list("SELECT scope_key FROM pts_chat_pins WHERE user_id=?", listOf(uid)) { it.getString(0) }.toSet()
}
fun Repo.toggleChatPin(uid: Long, peerId: Long, groupId: Long) = tx { db ->
    if (groupId > 0 && groupPayload(db, groupId, uid) == null) return@tx
    val scope = chatScopeKey(peerId, groupId)
    val old = db.one("SELECT scope_key FROM pts_chat_pins WHERE user_id=? AND scope_key=?", uid, scope)
    if (old == null) db.execSQL("INSERT INTO pts_chat_pins(user_id,scope_key) VALUES(?,?)", arrayOf(uid, scope))
    else db.execSQL("DELETE FROM pts_chat_pins WHERE user_id=? AND scope_key=?", arrayOf(uid, scope))
}
