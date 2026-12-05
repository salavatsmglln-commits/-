package ru.promtechsnab.pts.data

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase

/** Расширения курсора и БД — общие для репозитория и утилит. */
// ---------- курсоры ----------
fun Cursor.str(col: String): String {
    val i = getColumnIndex(col)
    return if (i >= 0 && !isNull(i)) getString(i) else ""
}

fun Cursor.strOrNull(col: String): String? {
    val i = getColumnIndex(col)
    return if (i >= 0 && !isNull(i)) getString(i) else null
}

fun Cursor.lng(col: String): Long {
    val i = getColumnIndex(col)
    return if (i >= 0 && !isNull(i)) getLong(i) else 0L
}

fun Cursor.lngOrNull(col: String): Long? {
    val i = getColumnIndex(col)
    return if (i >= 0 && !isNull(i)) getLong(i) else null
}

fun Cursor.dbl(col: String): Double {
    val i = getColumnIndex(col)
    return if (i >= 0 && !isNull(i)) getDouble(i) else 0.0
}

fun Cursor.int(col: String): Int = lng(col).toInt()

/**
 * Первая строка запроса. Возвращает снимок строки в MatrixCursor —
 * его не нужно закрывать, нативный курсор закрывается сразу (без утечек).
 */
fun SQLiteDatabase.one(sql: String, vararg args: Any?): Cursor? {
    rawQuery(sql, args.map { it?.toString() }.toTypedArray()).use { c ->
        if (!c.moveToFirst()) return null
        val m = android.database.MatrixCursor(c.columnNames)
        val row = arrayOfNulls<Any>(c.columnCount)
        for (i in 0 until c.columnCount) {
            row[i] = when (c.getType(i)) {
                Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                Cursor.FIELD_TYPE_BLOB -> c.getBlob(i)
                Cursor.FIELD_TYPE_NULL -> null
                else -> c.getString(i)
            }
        }
        m.addRow(row)
        m.moveToFirst()
        return m
    }
}

fun SQLiteDatabase.scalar(sql: String, vararg args: Any?): Long =
    rawQuery(sql, args.map { it?.toString() }.toTypedArray()).use {
        if (it.moveToFirst()) it.getLong(0) else 0L
    }

fun SQLiteDatabase.scalarD(sql: String, vararg args: Any?): Double =
    rawQuery(sql, args.map { it?.toString() }.toTypedArray()).use {
        if (it.moveToFirst()) it.getDouble(0) else 0.0
    }

fun <T> SQLiteDatabase.list(sql: String, args: List<Any?> = emptyList(), map: (Cursor) -> T): List<T> =
    rawQuery(sql, args.map { it?.toString() }.toTypedArray()).use { c ->
        val out = ArrayList<T>()
        while (c.moveToNext()) out.add(map(c))
        out
    }

