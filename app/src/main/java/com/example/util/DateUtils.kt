package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * API-24-safe date and time utilities (avoids java.time API 26 requirement without desugaring).
 */
object DateUtils {

    private fun isoFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun displayDateFormat(): SimpleDateFormat =
        SimpleDateFormat("EEE, MMM d", Locale.getDefault())

    private fun shortDateFormat(): SimpleDateFormat =
        SimpleDateFormat("MMM d", Locale.getDefault())

    private fun monthYearFormat(): SimpleDateFormat =
        SimpleDateFormat("MMMM yyyy", Locale.getDefault())

    private fun timeFormat(): SimpleDateFormat =
        SimpleDateFormat("h:mm a", Locale.getDefault())

    fun todayIso(nowMillis: Long = System.currentTimeMillis()): String =
        isoFormat().format(Date(nowMillis))

    fun toIsoDate(epochMillis: Long): String =
        isoFormat().format(Date(epochMillis))

    fun isoToEpochMillis(iso: String, hour: Int = 12, minute: Int = 0): Long {
        val parsed = runCatching { isoFormat().parse(iso) }.getOrNull() ?: return System.currentTimeMillis()
        return Calendar.getInstance().apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun startOfDayMillis(epochMillis: Long = System.currentTimeMillis()): Long =
        Calendar.getInstance().apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    fun addDaysIso(baseIso: String, days: Int): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = isoToEpochMillis(baseIso)
            add(Calendar.DAY_OF_YEAR, days)
        }
        return isoFormat().format(cal.time)
    }

    fun daysBetween(fromIso: String, toIso: String): Int {
        val from = startOfDayMillis(isoToEpochMillis(fromIso))
        val to = startOfDayMillis(isoToEpochMillis(toIso))
        val diff = to - from
        return Math.round(diff.toDouble() / MILLIS_PER_DAY).toInt()
    }

    fun formatTime(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
        }
        return timeFormat().format(cal.time)
    }

    fun formatTimeMillis(epochMillis: Long): String =
        timeFormat().format(Date(epochMillis))

    fun formatDisplayDate(iso: String, today: String = todayIso()): String {
        return when (daysBetween(iso, today)) {
            0 -> "Today"
            1 -> "Yesterday"
            -1 -> "Tomorrow"
            else -> displayDateFormat().format(Date(isoToEpochMillis(iso)))
        }
    }

    fun formatShortDate(iso: String): String =
        shortDateFormat().format(Date(isoToEpochMillis(iso)))

    fun formatMonthYear(epochMillis: Long = System.currentTimeMillis()): String =
        monthYearFormat().format(Date(epochMillis))

    fun currentYearMonthPrefix(epochMillis: Long = System.currentTimeMillis()): String =
        todayIso(epochMillis).substring(0, 7)

    fun formatRelativeDays(daysAgo: Int): String = when {
        daysAgo < 0 -> "In ${abs(daysAgo)}d"
        daysAgo == 0 -> "Today"
        daysAgo == 1 -> "Yesterday"
        else -> "$daysAgo days ago"
    }

    /**
     * Calculates current daily scoop streak from a set of ISO date strings (YYYY-MM-DD).
     * Keeps streak alive if today isn't scooped yet as long as yesterday was scooped.
     */
    fun calculateCurrentStreak(scoopedDates: Set<String>, today: String = todayIso()): Int {
        if (scoopedDates.isEmpty()) return 0
        var cursor = if (today in scoopedDates) today else addDaysIso(today, -1)
        if (cursor !in scoopedDates) return 0
        var streak = 0
        while (cursor in scoopedDates) {
            streak++
            cursor = addDaysIso(cursor, -1)
        }
        return streak
    }

    /**
     * Returns the next occurrence timestamp for the given daily hour & minute.
     * If [forceTomorrow] is true or today's slot has already passed, schedules for tomorrow.
     */
    fun nextDailyTriggerMillis(
        hour: Int,
        minute: Int,
        forceTomorrow: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (forceTomorrow || cal.timeInMillis <= nowMillis + 5_000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    /**
     * Returns the last [count] ISO dates ending with [today] (oldest first).
     */
    fun recentDaysIso(count: Int, today: String = todayIso()): List<String> =
        (count - 1 downTo 0).map { offset -> addDaysIso(today, -offset) }

    const val MILLIS_PER_DAY = 86_400_000L
}
