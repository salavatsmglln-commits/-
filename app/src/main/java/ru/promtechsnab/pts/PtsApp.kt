package ru.promtechsnab.pts

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import ru.promtechsnab.pts.data.Repo
import ru.promtechsnab.pts.util.Notify
import java.util.concurrent.TimeUnit

class PtsApp : Application() {
    lateinit var repo: Repo
        private set

    override fun onCreate() {
        super.onCreate()
        repo = Repo(this)
        Notify.init(this)
        // Периодическая проверка просроченных заказов (порт _overdue_monitor_loop).
        val request = PeriodicWorkRequestBuilder<OverdueWorker>(1, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "pts_overdue", ExistingPeriodicWorkPolicy.KEEP, request,
        )
    }
}

class OverdueWorker(context: android.content.Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val repo = (applicationContext as PtsApp).repo
        if (repo.sessionUserId > 0) Notify.checkOverdue(repo)
        return Result.success()
    }
}
