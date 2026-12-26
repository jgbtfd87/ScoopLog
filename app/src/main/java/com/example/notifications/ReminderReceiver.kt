package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.example.R
import com.example.ScoopLogApplication
import com.example.data.model.LogSource
import com.example.util.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
                        ReminderScheduler.cancelScoopNotifications(context)
                        repo.logScoop(source = LogSource.NOTIFICATION)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                context.applicationContext,
                                context.getString(R.string.notif_scoop_logged_toast),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }

                    ReminderScheduler.ACTION_SNOOZE_SCOOP -> {
                        ReminderScheduler.dismissActiveScoopNotification(context)
                        val rawMinutes = intent.getIntExtra(
                            ReminderScheduler.EXTRA_SNOOZE_MINUTES,
                            ReminderScheduler.SNOOZE_1H_MINUTES
                        )
                        val minutes = if (rawMinutes == ReminderScheduler.SNOOZE_6H_MINUTES) {
                            ReminderScheduler.SNOOZE_6H_MINUTES
                        } else {
                            ReminderScheduler.SNOOZE_1H_MINUTES
                        }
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

                    ReminderScheduler.ACTION_TRIGGER_GARBAGE -> {
                        repo.handleGarbageReminderTrigger()
                    }

                    ReminderScheduler.ACTION_MARK_GARBAGE_OUT -> {
                        repo.acknowledgeGarbageOut(sourceFromNotification = true)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(
                                context.applicationContext,
                                context.getString(R.string.notif_garbage_logged_toast),
                                Toast.LENGTH_SHORT
                            ).show()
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
        val action = intent.action
        val isSupported = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == android.app.AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        if (!isSupported) return

        val pendingResult = goAsync()
        val app = context.applicationContext as ScoopLogApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderScheduler.createChannels(context)
                app.repository.rescheduleAllReminders()
                com.example.widget.WidgetSyncManager.syncAll(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
