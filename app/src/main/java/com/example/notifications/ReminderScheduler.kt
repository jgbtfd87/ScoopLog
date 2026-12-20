package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.R
import com.example.data.model.DeepCleanLog
import com.example.data.model.LitterBox
import com.example.data.model.UserPreferences
import com.example.util.DateUtils
import java.util.concurrent.TimeUnit

object ReminderScheduler {

    const val CHANNEL_DAILY_SCOOP = "daily_scoop_channel"
    const val CHANNEL_DEEP_CLEAN = "deep_clean_channel"

    const val ACTION_TRIGGER_DAILY_SCOOP = "com.example.scooplog.ACTION_TRIGGER_DAILY_SCOOP"
    const val ACTION_TRIGGER_SNOOZED_SCOOP = "com.example.scooplog.ACTION_TRIGGER_SNOOZED_SCOOP"
    const val ACTION_TRIGGER_DEEP_CLEAN = "com.example.scooplog.ACTION_TRIGGER_DEEP_CLEAN"

    const val ACTION_MARK_SCOOPED = "com.example.scooplog.ACTION_MARK_SCOOPED"
    const val ACTION_SNOOZE_SCOOP = "com.example.scooplog.ACTION_SNOOZE_SCOOP"
    const val ACTION_MARK_CLEANED = "com.example.scooplog.ACTION_MARK_CLEANED"
    const val ACTION_SNOOZE_CLEAN = "com.example.scooplog.ACTION_SNOOZE_CLEAN"

    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    const val EXTRA_BOX_ID = "extra_box_id"

    const val NOTIF_ID_DAILY_SCOOP = 1001
    private const val NOTIF_ID_DEEP_CLEAN_BASE = 2000

    private const val REQ_DAILY_SCOOP = 3001
    private const val REQ_SNOOZED_SCOOP = 3002
    private const val REQ_DEEP_CLEAN_BASE = 4000

    private const val UNIQUE_PERIODIC_CHECK = "scooplog_periodic_check"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val scoopChannel = NotificationChannel(
                CHANNEL_DAILY_SCOOP,
                context.getString(R.string.channel_scoop_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_scoop_desc)
            }

            val cleanChannel = NotificationChannel(
                CHANNEL_DEEP_CLEAN,
                context.getString(R.string.channel_deep_clean_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_deep_clean_desc)
            }

            manager.createNotificationChannel(scoopChannel)
            manager.createNotificationChannel(cleanChannel)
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

    fun schedulePeriodicSafetyCheck(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReminderCheckWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_CHECK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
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
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, intent)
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
        val safeTrigger = triggerAtEpochMillis.coerceAtLeast(System.currentTimeMillis() + 5_000L)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, intent)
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
        val triggerAt = if (dueMillis <= now + 5_000L) {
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
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, intent)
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

    fun cancelDeepCleanNotification(context: Context, boxId: Long) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_DEEP_CLEAN_BASE + boxId.toInt())
    }

    fun showScoopNotification(
        context: Context,
        boxCount: Int,
        isSnoozed: Boolean
    ) {
        if (!hasNotificationPermission(context)) return
        createChannels(context)

        val openIntent = PendingIntent.getActivity(
            context,
            10,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val scoopedAction = PendingIntent.getBroadcast(
            context,
            11,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_MARK_SCOOPED
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snooze30Action = PendingIntent.getBroadcast(
            context,
            12,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_SNOOZE_SCOOP
                putExtra(EXTRA_SNOOZE_MINUTES, 30)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snooze60Action = PendingIntent.getBroadcast(
            context,
            13,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION_SNOOZE_SCOOP
                putExtra(EXTRA_SNOOZE_MINUTES, 60)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val count = boxCount.coerceAtLeast(1)
        val title = if (isSnoozed) {
            context.getString(R.string.notif_scoop_snoozed_title)
        } else {
            context.getString(R.string.notif_scoop_title, count)
        }
        val body = if (isSnoozed) {
            context.getString(R.string.notif_scoop_snoozed_body, count)
        } else {
            context.getString(R.string.notif_scoop_body)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_DAILY_SCOOP)
            .setSmallIcon(R.drawable.ic_stat_paw)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .addAction(0, context.getString(R.string.notif_action_scooped), scoopedAction)
            .addAction(0, context.getString(R.string.notif_action_snooze_30), snooze30Action)
            .addAction(0, context.getString(R.string.notif_action_snooze_60), snooze60Action)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_DAILY_SCOOP, notification)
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
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .addAction(0, context.getString(R.string.notif_action_cleaned), cleanedAction)
            .addAction(0, context.getString(R.string.notif_action_snooze_tomorrow), snoozeTomorrowAction)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_DEEP_CLEAN_BASE + box.id.toInt(), notification)
        }
    }
}
