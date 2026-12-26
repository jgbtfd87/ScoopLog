package com.example.garbage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class GarbageDayRulesTest {

    @Test
    fun wednesdayBeforeEightSchedulesEightAm() {
        val now = millis(2026, Calendar.DECEMBER, 23, 7, 30)
        assertTrue(GarbageDayRules.isWednesday(now))
        assertEquals(
            millis(2026, Calendar.DECEMBER, 23, 8, 0),
            GarbageDayRules.nextTriggerMillis("", now)
        )
    }

    @Test
    fun afterEightAmFollowsUpAtNine() {
        val now = millis(2026, Calendar.DECEMBER, 23, 8, 1)
        assertEquals(
            millis(2026, Calendar.DECEMBER, 23, 9, 0),
            GarbageDayRules.nextTriggerMillis("", now)
        )
        assertTrue(GarbageDayRules.shouldShowReminder("", now))
        assertEquals(8, GarbageDayRules.latestDueHour(now))
    }

    @Test
    fun followUpsContinueThroughElevenThenStop() {
        val afterTen = millis(2026, Calendar.DECEMBER, 23, 10, 5)
        assertEquals(
            millis(2026, Calendar.DECEMBER, 23, 11, 0),
            GarbageDayRules.nextTriggerMillis("", afterTen)
        )

        val afterEleven = millis(2026, Calendar.DECEMBER, 23, 11, 1)
        assertEquals(
            millis(2026, Calendar.DECEMBER, 30, 8, 0),
            GarbageDayRules.nextTriggerMillis("", afterEleven)
        )
        assertFalse(GarbageDayRules.shouldShowReminder("", millis(2026, Calendar.DECEMBER, 23, 12, 0)))
        assertNull(GarbageDayRules.latestDueHour(millis(2026, Calendar.DECEMBER, 23, 12, 0)))
    }

    @Test
    fun acknowledgeStopsRemainingWednesdayAlerts() {
        val now = millis(2026, Calendar.DECEMBER, 23, 8, 15)
        val acknowledged = "2026-12-23"
        assertTrue(GarbageDayRules.isTakenOut(acknowledged, now))
        assertFalse(GarbageDayRules.shouldShowReminder(acknowledged, now))
        assertEquals(
            millis(2026, Calendar.DECEMBER, 30, 8, 0),
            GarbageDayRules.nextTriggerMillis(acknowledged, now)
        )
    }

    @Test
    fun nonWednesdaySchedulesNextWednesdayMorning() {
        val friday = millis(2026, Calendar.DECEMBER, 25, 9, 0)
        assertFalse(GarbageDayRules.isWednesday(friday))
        assertFalse(GarbageDayRules.shouldShowReminder("", friday))
        assertEquals(
            millis(2026, Calendar.DECEMBER, 30, 8, 0),
            GarbageDayRules.nextTriggerMillis("", friday)
        )
    }

    @Test
    fun catchUpOnlyWhenADueSlotHasNotAlertedYet() {
        val now = millis(2026, Calendar.DECEMBER, 23, 9, 20)
        assertTrue(GarbageDayRules.shouldCatchUpReminder("", "", 0, now))
        assertFalse(GarbageDayRules.shouldCatchUpReminder("", "2026-12-23", 9, now))
        assertTrue(GarbageDayRules.shouldCatchUpReminder("", "2026-12-23", 8, now))
        assertFalse(GarbageDayRules.shouldCatchUpReminder("2026-12-23", "", 0, now))
    }

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
