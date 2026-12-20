package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.ScoopLogApplication
import com.example.widget.WidgetSyncManager

class ReminderCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as ScoopLogApplication
        return runCatching {
            app.repository.ensureDefaultBoxes()
            app.repository.rescheduleAllReminders()
            WidgetSyncManager.syncAll(applicationContext)
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}
