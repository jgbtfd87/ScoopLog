package com.example.garbage

import com.example.util.DateUtils
import java.util.Calendar

/**
 * Baked-in garbage-day reminder rules.
 * Garbage day is Wednesday. Alerts start at 8:00 AM and follow up hourly through 11:00 AM.
 */
object GarbageDayRules {

    const val REMINDER_START_HOUR = 8
    const val REMINDER_LAST_HOUR = 11
    val REMINDER_HOURS: List<Int> = listOf(8, 9, 10, 11)

    fun isWednesday(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return calendar(nowMillis).get(Calendar.DAY_OF_WEEK) == Calendar.WEDNESDAY
    }

    fun isTakenOut(
        acknowledgedDateIso: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        return isWednesday(nowMillis) && acknowledgedDateIso == DateUtils.todayIso(nowMillis)
    }

    fun isInReminderWindow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!isWednesday(nowMillis)) return false
        val hour = calendar(nowMillis).get(Calendar.HOUR_OF_DAY)
        return hour in REMINDER_START_HOUR..REMINDER_LAST_HOUR
    }

    fun latestDueHour(nowMillis: Long = System.currentTimeMillis()): Int? {
        if (!isInReminderWindow(nowMillis)) return null
        val hour = calendar(nowMillis).get(Calendar.HOUR_OF_DAY)
        return REMINDER_HOURS.lastOrNull { it <= hour }
    }

    fun shouldShowReminder(
        acknowledgedDateIso: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        return isWednesday(nowMillis) &&
            !isTakenOut(acknowledgedDateIso, nowMillis) &&
            isInReminderWindow(nowMillis)
    }

    fun shouldCatchUpReminder(
        acknowledgedDateIso: String,
        lastAlertDateIso: String,
        lastAlertHour: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!shouldShowReminder(acknowledgedDateIso, nowMillis)) return false
        val dueHour = latestDueHour(nowMillis) ?: return false
        val today = DateUtils.todayIso(nowMillis)
        return lastAlertDateIso != today || lastAlertHour < dueHour
    }

    fun nextTriggerMillis(
        acknowledgedDateIso: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        if (isWednesday(nowMillis) && !isTakenOut(acknowledgedDateIso, nowMillis)) {
            for (hour in REMINDER_HOURS) {
                val slot = slotMillis(nowMillis, hour)
                if (slot > nowMillis) return slot
            }
        }
        return nextWednesdayStartMillis(nowMillis)
    }

    fun nextWednesdayStartMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = calendar(nowMillis).apply {
            set(Calendar.HOUR_OF_DAY, REMINDER_START_HOUR)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val daysUntilWednesday = (Calendar.WEDNESDAY - cal.get(Calendar.DAY_OF_WEEK) + 7) % 7
        if (daysUntilWednesday == 0 && cal.timeInMillis <= nowMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 7)
        } else if (daysUntilWednesday > 0) {
            cal.add(Calendar.DAY_OF_YEAR, daysUntilWednesday)
        }
        return cal.timeInMillis
    }

    fun slotMillis(nowMillis: Long, hour: Int): Long {
        return calendar(nowMillis).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun calendar(nowMillis: Long): Calendar =
        Calendar.getInstance().apply { timeInMillis = nowMillis }
}
