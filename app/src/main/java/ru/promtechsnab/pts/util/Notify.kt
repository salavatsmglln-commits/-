package ru.promtechsnab.pts.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ru.promtechsnab.pts.MainActivity
import ru.promtechsnab.pts.R
import ru.promtechsnab.pts.data.Repo
import ru.promtechsnab.pts.data.list
import ru.promtechsnab.pts.data.scalar

/**
 * Локальные уведомления вместо Web Push из Python-версии.
 * Категории и настройки — те же: general_chat / personal_chat / group_chat /
 * work_new_order / work_overdue / work_completed / work_needs / work_schedule.
 */
object Notify {
    const val CHANNEL = "pts_events"

    fun init(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(CHANNEL, "ПромТехСнаб", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Заказы, закуп, график и чаты"
        }
        nm.createNotificationChannel(channel)
    }

    fun post(context: Context, title: String, body: String, tag: String) {
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(
            context, tag.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_pts)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(tag, tag.hashCode(), n)
        } catch (_: SecurityException) {
        }
    }

    /** Уведомление о событии, если категория включена у текущего пользователя. */
    fun workEvent(repo: Repo, category: String, title: String, body: String, tag: String) {
        val user = repo.currentUser() ?: return
        val prefs = repo.notificationPrefs(user.id)
        val enabled = when (category) {
            "work_new_order" -> prefs.workNewOrder
            "work_overdue" -> prefs.workOverdue
            "work_completed" -> prefs.workCompleted
            "work_needs" -> prefs.workNeeds
            "work_schedule" -> prefs.workSchedule
            else -> false
        }
        if (enabled) post(repo.context, title, body, tag)
    }

    /** Порт maybe_notify_overdue(): просроченные заказы, дедупликация через notification_events. */
    fun checkOverdue(repo: Repo) {
        val user = repo.currentUser() ?: return
        val prefs = repo.notificationPrefs(user.id)
        if (!prefs.workOverdue) return
        val today = Fmt.todayStr()
        val overdue = repo.read { db ->
            db.list(
                "SELECT id,title,deadline FROM tasks WHERE status='В работе' AND deadline!='' AND deadline<?",
                listOf(today),
            ) { Triple(it.getLong(0), it.getString(1), it.getString(2)) }
        }
        for ((id, title, deadline) in overdue) {
            val key = "overdue:$id:$deadline"
            val fresh = repo.tx { db ->
                val exists = db.scalar("SELECT COUNT(*) FROM notification_events WHERE event_key=?", key) > 0
                if (!exists) db.execSQL("INSERT INTO notification_events(event_key,created_at) VALUES(?,?)", arrayOf(key, Fmt.nowStr()))
                !exists
            }
            if (fresh) post(repo.context, "Просроченный заказ", "«$title» — срок ${Fmt.fmtDate(deadline)} истёк", key)
        }
    }
}
