package ru.promtechsnab.pts.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** Работа с файлами: порт save_one / remove_disk_file + открытие вложений. */
object FilesUtil {

    fun uploadsDir(context: Context): File = File(context.filesDir, "uploads").apply { mkdirs() }

    fun displayName(context: Context, uri: Uri): String {
        var name = ""
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx) ?: ""
            }
        } catch (_: Exception) {
        }
        if (name.isEmpty()) name = uri.lastPathSegment ?: "file"
        return name.substringAfterLast('/').take(256).ifEmpty { "file" }
    }

    /** Копирует выбранный файл в uploads/<uuid>.<ext> — как save_one() в Python. */
    fun saveUpload(context: Context, uri: Uri): Pair<String, String>? {
        val orig = displayName(context, uri)
        var ext = orig.substringAfterLast('.', "").lowercase().filter { it.isLetterOrDigit() }.take(12)
        if (ext.isNotEmpty()) ext = ".$ext"
        val disk = UUID.randomUUID().toString().replace("-", "") + ext
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { src -> FileOutputStream(File(uploadsDir(context), disk)).use { dst -> src.copyTo(dst) } }
            orig to disk
        } catch (_: Exception) {
            File(uploadsDir(context), disk).delete()
            null
        }
    }

    fun saveUploads(context: Context, uris: List<Uri>): List<Pair<String, String>> =
        uris.mapNotNull { saveUpload(context, it) }

    /** Нормализует фото профиля: квадрат по центру, до 512px, JPEG — как save_normalized_photo. */
    fun saveNormalizedPhoto(context: Context, uri: Uri): Pair<String, String>? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val bmp = input.use { BitmapFactory.decodeStream(it) } ?: return null
            val size = minOf(bmp.width, bmp.height)
            val x = (bmp.width - size) / 2
            val y = (bmp.height - size) / 2
            val square = Bitmap.createBitmap(bmp, x, y, size, size)
            val scaled = if (size > 512) Bitmap.createScaledBitmap(square, 512, 512, true) else square
            val orig = displayName(context, uri)
            val disk = UUID.randomUUID().toString().replace("-", "") + ".jpg"
            FileOutputStream(File(uploadsDir(context), disk)).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (scaled != bmp) scaled.recycle()
            if (square != bmp && square != scaled) square.recycle()
            bmp.recycle()
            orig to disk
        } catch (_: Exception) {
            null
        }
    }

    fun file(context: Context, name: String): File = File(uploadsDir(context), name)

    fun openFile(context: Context, name: String, origName: String) {
        val f = file(context, name)
        if (!f.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
        val ext = name.substringAfterLast('.', "").lowercase()
        val mime = when (ext) {
            "png" -> "image/png"; "jpg", "jpeg" -> "image/jpeg"; "gif" -> "image/gif"
            "webp" -> "image/webp"; "bmp" -> "image/bmp"
            "mp4", "m4v" -> "video/mp4"; "webm" -> "video/webm"; "mov" -> "video/quicktime"
            "mp3" -> "audio/mpeg"; "m4a" -> "audio/mp4"; "ogg", "opus" -> "audio/ogg"
            "wav" -> "audio/wav"; "aac" -> "audio/aac"; "flac" -> "audio/flac"
            "pdf" -> "application/pdf"; "txt" -> "text/plain"; "csv" -> "text/csv"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "zip" -> "application/zip"
            else -> "*/*"
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(intent, origName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }

    fun isImage(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "ico")
}
