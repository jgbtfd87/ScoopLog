package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.DeepCleanLog
import com.example.data.model.LitterBox
import com.example.data.model.UserPreferences
import com.example.garbage.GarbageDayRules
import com.example.util.DateUtils
import java.util.Calendar

object ReminderScheduler {

    const val CHANNEL_DAILY_SCOOP = "daily_scoop_channel"
    const val CHANNEL_DEEP_CLEAN = "deep_clean_channel"
    const val CHANNEL_GARBAGE_DAY = "garbage_day_channel"

    const val ACTION_TRIGGER_DAILY_SCOOP = "com.example.scooplog.ACTION_TRIGGER_DAILY_SCOOP"
    const val ACTION_TRIGGER_SNOOZED_SCOOP = "com.example.scooplog.ACTION_TRIGGER_SNOOZED_SCOOP"
    const val ACTION_TRIGGER_DEEP_CLEAN = "com.example.scooplog.ACTION_TRIGGER_DEEP_CLEAN"

    const val ACTION_MARK_SCOOPED = "com.example.scooplog.ACTION_MARK_SCOOPED"
    const val ACTION_SNOOZE_SCOOP = "com.example.scooplog.ACTION_SNOOZE_SCOOP"
    const val ACTION_MARK_CLEANED = "com.example.scooplog.ACTION_MARK_CLEANED"
    const val ACTION_SNOOZE_CLEAN = "com.example.scooplog.ACTION_SNOOZE_CLEAN"
    const val ACTION_TRIGGER_GARBAGE = "com.example.keith.ACTION_TRIGGER_GARBAGE"
    const val ACTION_MARK_GARBAGE_OUT = "com.example.keith.ACTION_MARK_GARBAGE_OUT"

    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    const val EXTRA_BOX_ID = "extra_box_id"

    const val SNOOZE_1H_MINUTES = 60
    const val SNOOZE_6H_MINUTES = 360

    const val NOTIF_ID_DAILY_SCOOP = 1001
    private const val NOTIF_ID_DEEP_CLEAN_BASE = 2000
    const val NOTIF_ID_GARBAGE = 3001

    private const val REQ_SCOOP_CONTENT = 11
    private const val REQ_SNOOZE_1H = 13
    private const val REQ_SNOOZE_6H = 14

    private const val REQ_DAILY_SCOOP = 3001
    private const val REQ_SNOOZED_SCOOP = 3002
    private const val REQ_DEEP_CLEAN_BASE = 4000
    private const val REQ_GARBAGE = 5001
    private const val REQ_GARBAGE_CONTENT = 21

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val scoopChannel = NotificationChannel(
                CHANNEL_DAILY_SCOOP,
                context.getString(R.string.channel_scoop_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_scoop_desc)
                enableVibration(true)
            }

            val cleanChannel = NotificationChannel(
                CHANNEL_DEEP_CLEAN,
                context.getString(R.string.channel_deep_clean_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_deep_clean_desc)
            }

            val garbageChannel = NotificationChannel(
                CHANNEL_GARBAGE_DAY,
                context.getString(R.string.channel_garbage_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_garbage_desc)
                enableVibration(true)
            }

            manager.createNotificationChannel(scoopChannel)
            manager.createNotificationChannel(cleanChannel)
            manager.createNotificationChannel(garbageChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarms()
    }

    fun createExactAlarmSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    private fun scheduleAlarmExactOrFallback(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        operation: PendingIntent
    ) {
        if (canScheduleExactAlarms(context)) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
                return
            } catch (_: SecurityException) {
                // Fall back cleanly if exact alarm permission was revoked between check and call
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
    }

    private fun truncateToMinuteBoundary(epochMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = epochMillis
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun scheduleNextDailyScoop(
        context: Context,
        prefs: UserPreferences,
        forceTomorrow: Boolean = false
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = PendingIntent.getBroadcast(
            context,
            REQ_DAILY_SCOOP,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_TRIGGER_DAILY_SCOOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (!prefs.dailyReminderEnabled) {
            alarmManager.cancel(intent)
            return
        }
        val triggerAt = DateUtils.nextDailyTriggerMillis(
            hour = prefs.dailyReminderHour,
            minute = prefs.dailyReminderMinute,
            forceTomorrow = forceTomorrow
        )
        scheduleAlarmExactOrFallback(context, alarmManager, triggerAt, intent)
    }

    fun cancelDailyScoopAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = PendingIntent.getBroadcast(
            context,
            REQ_DAILY_SCOOP,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_TRIGGER_DAILY_SCOOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(intent)
    }

    fun scheduleSnoozedScoop(context: Context, triggerAtEpochMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = PendingIntent.getBroadcast(
            context,
            REQ_SNOOZED_SCOOP,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_TRIGGER_SNOOZED_SCOOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // Preserve exact relative snooze offset (now + 1h / now + 6h) without rounding to :00
        val safeTrigger = triggerAtEpochMillis.coerceAtLeast(System.currentTimeMillis() + 5_000L)
        scheduleAlarmExactOrFallback(context, alarmManager, safeTrigger, intent)
    }

    fun cancelSnoozedScoopAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = PendingIntent.getBroadcast(
            context,
            REQ_SNOOZED_SCOOP,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_TRIGGER_SNOOZED_SCOOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(intent)
    }

    fun scheduleBoxDeepClean(
        context: Context,
        box: LitterBox,
        latestClean: DeepCleanLog?,
        prefs: UserPreferences
    ) {
        if (!box.remindersEnabled || latestClean == null) {
            cancelDeepCleanAlarm(context, box.id)
            return
        }
        val dueDateIso = DateUtils.addDaysIso(latestClean.localDateIso, box.deepCleanIntervalDays)
        val now = System.currentTimeMillis()
        val dueMillis = DateUtils.isoToEpochMillis(dueDateIso, prefs.deepCleanReminderHour, 0)
        val triggerAt = if (dueMillis <= now) {
            DateUtils.nextDailyTriggerMillis(prefs.deepCleanReminderHour, 0, forceTomorrow = false, nowMillis = now)
        } else {
            dueMillis
        }
        scheduleDeepCleanAt(context, box.id, triggerAt)
    }

    fun scheduleDeepCleanAt(context: Context, boxId: Long, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = PendingIntent.getBroadcast(
            context,
            REQ_DEEP_CLEAN_BASE + boxId.toInt(),
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_TRIGGER_DEEP_CLEAN
                putExtra(EXTRA_BOX_ID, boxId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmExactOrFallback(context, alarmManager, truncateToMinuteBoundary(triggerAtMillis), intent)
    }

    fun cancelDeepCleanAlarm(context: Context, boxId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = PendingIntent.getBroadcast(
            context,
            REQ_DEEP_CLEAN_BASE + boxId.toInt(),
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_TRIGGER_DEEP_CLEAN
                putExtra(EXTRA_BOX_ID, boxId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(intent)
    }

    fun cancelScoopNotifications(context: Context) {
        cancelSnoozedScoopAlarm(context)
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_DAILY_SCOOP)
    }

    fun dismissActiveScoopNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_DAILY_SCOOP)
    }

    fun cancelDeepCleanNotification(context: Context, boxId: Long) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_DEEP_CLEAN_BASE + boxId.toInt())
    }

    fun showScoopNotification(
        context: Context,
        @Suppress("UNUSED_PARAMETER") boxCount: Int,
        isSnoozed: Boolean
    ) {
        if (!hasNotificationPermission(context)) return
        createChannels(context)

        val scoopAllContentIntent = PendingIntent.getBroadcast(
            context,
            REQ_SCOOP_CONTENT,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_MARK_SCOOPED
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snooze1hAction = PendingIntent.getBroadcast(
            context,
            REQ_SNOOZE_1H,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_SNOOZE_SCOOP
                putExtra(EXTRA_SNOOZE_MINUTES, SNOOZE_1H_MINUTES)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snooze6hAction = PendingIntent.getBroadcast(
            context,
            REQ_SNOOZE_6H,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_SNOOZE_SCOOP
                putExtra(EXTRA_SNOOZE_MINUTES, SNOOZE_6H_MINUTES)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isSnoozed) {
            context.getString(R.string.notif_scoop_snoozed_title)
        } else {
            context.getString(R.string.notif_scoop_title)
        }
        val body = context.getString(R.string.notif_scoop_body)

        val notification = NotificationCompat.Builder(context, CHANNEL_DAILY_SCOOP)
            .setSmallIcon(R.drawable.ic_stat_paw)
            .setContentTitle(title)
            .setContentText(body)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setOnlyAlertOnce(false)
            .setSilent(false)
            .setAutoCancel(true)
            .setContentIntent(scoopAllContentIntent)
            .addAction(0, context.getString(R.string.notif_action_snooze_1h), snooze1hAction)
            .addAction(0, context.getString(R.string.notif_action_snooze_6h), snooze6hAction)
            .build()

        runCatching {
            val manager = NotificationManagerCompat.from(context)
            // Cancel any stale instance first so the alert fires fresh sound/vibration on the channel
            manager.cancel(NOTIF_ID_DAILY_SCOOP)
            manager.notify(NOTIF_ID_DAILY_SCOOP, notification)
        }
    }

    fun showDeepCleanNotification(
        context: Context,
        box: LitterBox,
        daysSinceClean: Int
    ) {
        if (!hasNotificationPermission(context)) return
        createChannels(context)

        val openIntent = PendingIntent.getActivity(
            context,
            200 + box.id.toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cleanedAction = PendingIntent.getBroadcast(
            context,
            300 + box.id.toInt(),
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_MARK_CLEANED
                putExtra(EXTRA_BOX_ID, box.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeTomorrowAction = PendingIntent.getBroadcast(
            context,
            400 + box.id.toInt(),
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_SNOOZE_CLEAN
                putExtra(EXTRA_BOX_ID, box.id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_DEEP_CLEAN)
            .setSmallIcon(R.drawable.ic_stat_paw)
            .setContentTitle(context.getString(R.string.notif_clean_title, box.name))
            .setContentText(context.getString(R.string.notif_clean_body, daysSinceClean))
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setOnlyAlertOnce(false)
            .setSilent(false)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .addAction(0, context.getString(R.string.notif_action_cleaned), cleanedAction)
            .addAction(0, context.getString(R.string.notif_action_snooze_tomorrow), snoozeTomorrowAction)
            .build()

        runCatching {
            val notifId = NOTIF_ID_DEEP_CLEAN_BASE + box.id.toInt()
            val manager = NotificationManagerCompat.from(context)
            manager.cancel(notifId)
            manager.notify(notifId, notification)
        }
    }

    fun scheduleNextGarbageReminder(
        context: Context,
        prefs: UserPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = garbageAlarmIntent(context)
        val triggerAt = GarbageDayRules.nextTriggerMillis(prefs.garbageAcknowledgedDateIso, nowMillis)
        scheduleAlarmExactOrFallback(context, alarmManager, triggerAt, intent)
    }

    fun cancelGarbageAlarm(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(garbageAlarmIntent(context))
    }

    fun cancelGarbageNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_GARBAGE)
    }

    fun showGarbageNotification(context: Context, isFollowUp: Boolean) {
        if (!hasNotificationPermission(context)) return
        createChannels(context)

        val markOutIntent = PendingIntent.getBroadcast(
            context,
            REQ_GARBAGE_CONTENT,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_MARK_GARBAGE_OUT
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isFollowUp) {
            context.getString(R.string.notif_garbage_followup_title)
        } else {
            context.getString(R.string.notif_garbage_title)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_GARBAGE_DAY)
            .setSmallIcon(R.drawable.ic_stat_trash)
            .setContentTitle(title)
            .setContentText(context.getString(R.string.notif_garbage_body))
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setOnlyAlertOnce(false)
            .setSilent(false)
            .setAutoCancel(true)
            .setContentIntent(markOutIntent)
            .addAction(0, context.getString(R.string.notif_action_garbage_out), markOutIntent)
            .build()

        runCatching {
            val manager = NotificationManagerCompat.from(context)
            manager.cancel(NOTIF_ID_GARBAGE)
            manager.notify(NOTIF_ID_GARBAGE, notification)
        }
    }

    private fun garbageAlarmIntent(context: Context): PendingIntent {
        return PendingIntent.getBroadcast(
            context,
            REQ_GARBAGE,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_TRIGGER_GARBAGE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
