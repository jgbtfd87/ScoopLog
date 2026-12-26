package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PaletteId
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.scoopLogDataStore: DataStore<Preferences> by preferencesDataStore(name = "scooplog_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        val SELECTED_PALETTE = stringPreferencesKey("selected_palette")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val DAILY_REMINDER_HOUR = intPreferencesKey("daily_reminder_hour")
        val DAILY_REMINDER_MINUTE = intPreferencesKey("daily_reminder_minute")
        val SNOOZED_UNTIL = longPreferencesKey("snoozed_until_epoch")
        val ACTIVE_SNOOZE_DATE = stringPreferencesKey("active_snooze_date")
        val DEEP_CLEAN_HOUR = intPreferencesKey("deep_clean_reminder_hour")
        val BANNER_DISMISSED = booleanPreferencesKey("onboarding_banner_dismissed")
        val GARBAGE_ACKNOWLEDGED_DATE = stringPreferencesKey("garbage_acknowledged_date")
        val GARBAGE_ACKNOWLEDGED_AT = longPreferencesKey("garbage_acknowledged_at")
        val GARBAGE_LAST_ALERT_DATE = stringPreferencesKey("garbage_last_alert_date")
        val GARBAGE_LAST_ALERT_HOUR = intPreferencesKey("garbage_last_alert_hour")
    }

    val preferencesFlow: Flow<UserPreferences> = context.scoopLogDataStore.data.map { prefs ->
        UserPreferences(
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: true,
            selectedPalette = PaletteId.fromStorageName(prefs[Keys.SELECTED_PALETTE]),
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { raw -> ThemeMode.entries.firstOrNull { it.name == raw } }
                ?: ThemeMode.SYSTEM,
            dailyReminderEnabled = prefs[Keys.DAILY_REMINDER_ENABLED] ?: true,
            dailyReminderHour = prefs[Keys.DAILY_REMINDER_HOUR] ?: 18,
            dailyReminderMinute = prefs[Keys.DAILY_REMINDER_MINUTE] ?: 0,
            snoozedUntilEpochMillis = prefs[Keys.SNOOZED_UNTIL] ?: 0L,
            activeSnoozeDateIso = prefs[Keys.ACTIVE_SNOOZE_DATE] ?: "",
            deepCleanReminderHour = prefs[Keys.DEEP_CLEAN_HOUR] ?: 10,
            onboardingBannerDismissed = prefs[Keys.BANNER_DISMISSED] ?: false,
            garbageAcknowledgedDateIso = prefs[Keys.GARBAGE_ACKNOWLEDGED_DATE] ?: "",
            garbageAcknowledgedAtEpochMillis = prefs[Keys.GARBAGE_ACKNOWLEDGED_AT] ?: 0L,
            garbageLastAlertDateIso = prefs[Keys.GARBAGE_LAST_ALERT_DATE] ?: "",
            garbageLastAlertHour = prefs[Keys.GARBAGE_LAST_ALERT_HOUR] ?: 0
        )
    }

    suspend fun getSnapshot(): UserPreferences = preferencesFlow.first()

    suspend fun setDynamicColor(enabled: Boolean) {
        context.scoopLogDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setSelectedPalette(palette: PaletteId) {
        context.scoopLogDataStore.edit { it[Keys.SELECTED_PALETTE] = palette.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.scoopLogDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.scoopLogDataStore.edit {
            it[Keys.DAILY_REMINDER_ENABLED] = enabled
            it[Keys.DAILY_REMINDER_HOUR] = hour
            it[Keys.DAILY_REMINDER_MINUTE] = minute
        }
    }

    suspend fun setActiveSnooze(untilEpochMillis: Long, dateIso: String) {
        context.scoopLogDataStore.edit {
            it[Keys.SNOOZED_UNTIL] = untilEpochMillis
            it[Keys.ACTIVE_SNOOZE_DATE] = dateIso
        }
    }

    suspend fun clearSnooze() {
        context.scoopLogDataStore.edit {
            it[Keys.SNOOZED_UNTIL] = 0L
            it[Keys.ACTIVE_SNOOZE_DATE] = ""
        }
    }

    suspend fun setDeepCleanReminderHour(hour: Int) {
        context.scoopLogDataStore.edit { it[Keys.DEEP_CLEAN_HOUR] = hour }
    }

    suspend fun dismissBanner() {
        context.scoopLogDataStore.edit { it[Keys.BANNER_DISMISSED] = true }
    }

    suspend fun setGarbageAcknowledged(dateIso: String, atEpochMillis: Long) {
        context.scoopLogDataStore.edit {
            it[Keys.GARBAGE_ACKNOWLEDGED_DATE] = dateIso
            it[Keys.GARBAGE_ACKNOWLEDGED_AT] = atEpochMillis
        }
    }

    suspend fun clearGarbageAcknowledged() {
        context.scoopLogDataStore.edit {
            it[Keys.GARBAGE_ACKNOWLEDGED_DATE] = ""
            it[Keys.GARBAGE_ACKNOWLEDGED_AT] = 0L
        }
    }

    suspend fun setGarbageLastAlert(dateIso: String, hour: Int) {
        context.scoopLogDataStore.edit {
            it[Keys.GARBAGE_LAST_ALERT_DATE] = dateIso
            it[Keys.GARBAGE_LAST_ALERT_HOUR] = hour
        }
    }

    suspend fun applyImported(prefs: UserPreferences) {
        context.scoopLogDataStore.edit {
            it[Keys.DYNAMIC_COLOR] = prefs.dynamicColorEnabled
            it[Keys.SELECTED_PALETTE] = prefs.selectedPalette.name
            it[Keys.THEME_MODE] = prefs.themeMode.name
            it[Keys.DAILY_REMINDER_ENABLED] = prefs.dailyReminderEnabled
            it[Keys.DAILY_REMINDER_HOUR] = prefs.dailyReminderHour
            it[Keys.DAILY_REMINDER_MINUTE] = prefs.dailyReminderMinute
            it[Keys.DEEP_CLEAN_HOUR] = prefs.deepCleanReminderHour
        }
    }
}
