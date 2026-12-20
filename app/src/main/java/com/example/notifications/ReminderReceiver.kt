package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.ScoopLogApplication
import com.example.data.model.LogSource
import com.example.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as ScoopLogApplication
        val repo = app.repository

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ReminderScheduler.ACTION_TRIGGER_DAILY_SCOOP -> {
                        val prefs = repo.preferences.getSnapshot()
                        val boxes = repo.boxesFlow.first()
                        val scoopedToday = repo.isScoopedToday()
                        if (prefs.dailyReminderEnabled && !scoopedToday) {
                            ReminderScheduler.showScoopNotification(
                                context = context,
                                boxCount = boxes.size,
                                isSnoozed = false
                            )
                        }
                        ReminderScheduler.scheduleNextDailyScoop(context, prefs, forceTomorrow = true)
                    }

                    ReminderScheduler.ACTION_TRIGGER_SNOOZED_SCOOP -> {
                        val boxes = repo.boxesFlow.first()
                        val scoopedToday = repo.isScoopedToday()
                        repo.preferences.clearSnooze()
                        if (!scoopedToday) {
                            ReminderScheduler.showScoopNotification(
                                context = context,
                                boxCount = boxes.size,
                                isSnoozed = true
                            )
                        }
                        com.example.widget.WidgetSyncManager.syncAll(context)
                    }

                    ReminderScheduler.ACTION_MARK_SCOOPED -> {
                        repo.logScoop(source = LogSource.NOTIFICATION)
                    }

                    ReminderScheduler.ACTION_SNOOZE_SCOOP -> {
                        val minutes = intent.getIntExtra(ReminderScheduler.EXTRA_SNOOZE_MINUTES, 30)
                        repo.snoozeDailyScoop(minutes)
                    }

                    ReminderScheduler.ACTION_TRIGGER_DEEP_CLEAN -> {
                        val boxId = intent.getLongExtra(ReminderScheduler.EXTRA_BOX_ID, -1L)
                        if (boxId > 0L) {
                            val summary = repo.getWidgetSnapshot()
                            val status = summary.boxes.firstOrNull { it.box.id == boxId }
                            if (status != null && status.box.remindersEnabled) {
                                val daysSince = status.daysSinceLastClean ?: status.box.deepCleanIntervalDays
                                if (daysSince >= status.box.deepCleanIntervalDays) {
                                    ReminderScheduler.showDeepCleanNotification(context, status.box, daysSince)
                                    // Gentle follow-up next day if not yet cleaned
                                    ReminderScheduler.scheduleDeepCleanAt(
                                        context,
                                        boxId,
                                        DateUtils.nextDailyTriggerMillis(summary.preferences.deepCleanReminderHour, 0, forceTomorrow = true)
                                    )
                                }
                            }
                        }
                    }

                    ReminderScheduler.ACTION_MARK_CLEANED -> {
                        val boxId = intent.getLongExtra(ReminderScheduler.EXTRA_BOX_ID, -1L)
                        if (boxId > 0L) {
                            repo.logDeepClean(boxId = boxId, source = LogSource.NOTIFICATION)
                        }
                    }

                    ReminderScheduler.ACTION_SNOOZE_CLEAN -> {
                        val boxId = intent.getLongExtra(ReminderScheduler.EXTRA_BOX_ID, -1L)
                        if (boxId > 0L) {
                            repo.snoozeDeepClean(boxId = boxId, days = 1)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val pendingResult = goAsync()
        val app = context.applicationContext as ScoopLogApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderScheduler.createChannels(context)
                app.repository.rescheduleAllReminders()
                ReminderScheduler.schedulePeriodicSafetyCheck(context)
                com.example.widget.WidgetSyncManager.syncAll(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
