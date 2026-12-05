package ru.promtechsnab.pts.data

import ru.promtechsnab.pts.util.Fmt
import java.io.File

const val MAX_PROFILE_PHOTOS = 5

fun Repo.profilePhotos(userId: Long): List<ProfilePhoto> = read { db ->
    val avatar = db.one("SELECT avatar FROM users WHERE id=?", userId)?.getString(0) ?: ""
    db.list(
        "SELECT id,file_name,created_at FROM profile_photos WHERE user_id=? ORDER BY (file_name=?) DESC, id DESC",
        listOf(userId, avatar),
    ) { ProfilePhoto(it.lng("id"), userId, it.str("file_name"), it.str("created_at")) }
}

/** add_profile_photos: до 5 фото, последнее загруженное становится аватаром. */
fun Repo.addProfilePhotos(userId: Long, saved: List<Pair<String, String>>): String? {
    if (saved.isEmpty() || saved.size > MAX_PROFILE_PHOTOS) return "Выберите от одного до пяти фото."
    return tx { db ->
        if (db.scalar("SELECT COUNT(*) FROM users WHERE id=?", userId) <= 0) return@tx "Профиль не найден."
        val count = db.scalar("SELECT COUNT(*) FROM profile_photos WHERE user_id=?", userId)
        if (count + saved.size > MAX_PROFILE_PHOTOS)
            return@tx "В профиле может быть до 5 фото. Удалите одно из имеющихся и повторите загрузку."
        val now = Fmt.nowStr()
        for ((_, disk) in saved) {
            db.execSQL("INSERT INTO profile_photos(user_id,file_name,created_at) VALUES (?,?,?)", arrayOf(userId, disk, now))
        }
        db.execSQL("UPDATE users SET avatar=? WHERE id=?", arrayOf(saved.last().second, userId))
        null
    }
}

/** change_profile_photo: сделать фото основным или удалить. */
fun Repo.changeProfilePhoto(userId: Long, photoId: Long?, delete: Boolean): Boolean {
    var removed: String? = null
    val ok = tx { db ->
        val user = db.one("SELECT * FROM users WHERE id=?", userId)?.let { userFrom(it) } ?: return@tx false
        val photo = if (photoId == null) {
            db.one("SELECT id,file_name FROM profile_photos WHERE user_id=? AND file_name=?", userId, user.avatar)
        } else {
            db.one("SELECT id,file_name FROM profile_photos WHERE user_id=? AND id=?", userId, photoId)
        } ?: return@tx false
        val fileName = photo.str("file_name")
        val pid = photo.lng("id")
        if (delete) {
            removed = fileName
            db.execSQL("DELETE FROM profile_photos WHERE id=?", arrayOf(pid))
            if (fileName == user.avatar) {
                val replacement = db.one("SELECT file_name FROM profile_photos WHERE user_id=? ORDER BY id DESC LIMIT 1", userId)?.getString(0) ?: ""
                db.execSQL("UPDATE users SET avatar=? WHERE id=?", arrayOf(replacement, userId))
            }
        } else {
            db.execSQL("UPDATE users SET avatar=? WHERE id=?", arrayOf(fileName, userId))
        }
        true
    }
    removed?.let { File(uploadsDir, it).delete() }
    return ok
}
