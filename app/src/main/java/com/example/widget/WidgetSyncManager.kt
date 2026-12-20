package com.example.widget

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.example.ScoopLogApplication
import com.example.data.model.FreshnessState
import com.example.data.model.LogSource
import com.example.data.model.PaletteId
import com.example.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object WidgetStateKeys {
    val REVISION = longPreferencesKey("widget_revision")
    val IS_SCOOPED_TODAY = booleanPreferencesKey("is_scooped_today")
    val BOX_COUNT = intPreferencesKey("box_count")
    val STREAK = intPreferencesKey("streak")
    val REMINDER_TEXT = stringPreferencesKey("reminder_text")
    val SNOOZED_TEXT = stringPreferencesKey("snoozed_text")
    val LAST_SCOOP_TIME = stringPreferencesKey("last_scoop_time")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val PALETTE_ID = stringPreferencesKey("palette_id")
    val DEFAULT_SNOOZE_MINUTES = intPreferencesKey("default_snooze_minutes")
    val BOXES_JSON = stringPreferencesKey("boxes_json")
}

data class WidgetBoxSnapshot(
    val id: Long,
    val name: String,
    val shortBadge: String,
    val statusLabel: String,
    val stateName: String
)

object WidgetSyncManager {

    suspend fun syncAll(context: Context) {
        withContext(Dispatchers.IO) {
            val app = context.applicationContext as? ScoopLogApplication ?: return@withContext
            val snapshot = app.repository.getWidgetSnapshot()
            val prefs = snapshot.preferences
            val today = DateUtils.todayIso()
            val isSnoozed = prefs.isSnoozeActive(todayIso = today)
            val boxesArray = JSONArray().apply {
                snapshot.boxes.take(4).forEach { status ->
                    put(
                        JSONObject().apply {
                            put("id", status.box.id)
                            put("name", status.box.name)
                            put("shortBadge", status.shortBadge)
                            put("statusLabel", status.countdownLabel)
                            put("stateName", status.state.name)
                        }
                    )
                }
            }
            val nowRev = System.currentTimeMillis()
            val reminderLabel = if (prefs.dailyReminderEnabled) {
                DateUtils.formatTime(prefs.dailyReminderHour, prefs.dailyReminderMinute)
            } else {
                "Alerts off"
            }
            val snoozedLabel = if (isSnoozed) {
                "Snoozed to ${DateUtils.formatTimeMillis(prefs.snoozedUntilEpochMillis)}"
            } else {
                ""
            }
            val lastScoopTime = snapshot.latestTodayScoop?.let {
                DateUtils.formatTimeMillis(it.timestampEpochMillis)
            } ?: ""

            val manager = GlanceAppWidgetManager(context)

            val quickIds = runCatching { manager.getGlanceIds(QuickScoopWidget::class.java) }.getOrDefault(emptyList())
            val quickWidget = QuickScoopWidget()
            for (glanceId in quickIds) {
                updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { state ->
                    state.toMutablePreferences().apply {
                        this[WidgetStateKeys.REVISION] = nowRev
                        this[WidgetStateKeys.IS_SCOOPED_TODAY] = snapshot.isScoopedToday
                        this[WidgetStateKeys.BOX_COUNT] = snapshot.boxCount
                        this[WidgetStateKeys.STREAK] = snapshot.currentStreak
                        this[WidgetStateKeys.REMINDER_TEXT] = reminderLabel
                        this[WidgetStateKeys.SNOOZED_TEXT] = snoozedLabel
                        this[WidgetStateKeys.LAST_SCOOP_TIME] = lastScoopTime
                        this[WidgetStateKeys.DYNAMIC_COLOR] = prefs.dynamicColorEnabled
                        this[WidgetStateKeys.PALETTE_ID] = prefs.selectedPalette.name
                        this[WidgetStateKeys.DEFAULT_SNOOZE_MINUTES] = prefs.defaultSnoozeMinutes
                        this[WidgetStateKeys.BOXES_JSON] = boxesArray.toString()
                    }
                }
                quickWidget.update(context, glanceId)
            }
            if (quickIds.isEmpty()) {
                runCatching { quickWidget.updateAll(context) }
            }

            val overviewIds = runCatching { manager.getGlanceIds(BoxesOverviewWidget::class.java) }.getOrDefault(emptyList())
            val overviewWidget = BoxesOverviewWidget()
            for (glanceId in overviewIds) {
                updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { state ->
                    state.toMutablePreferences().apply {
                        this[WidgetStateKeys.REVISION] = nowRev
                        this[WidgetStateKeys.IS_SCOOPED_TODAY] = snapshot.isScoopedToday
                        this[WidgetStateKeys.BOX_COUNT] = snapshot.boxCount
                        this[WidgetStateKeys.STREAK] = snapshot.currentStreak
                        this[WidgetStateKeys.REMINDER_TEXT] = reminderLabel
                        this[WidgetStateKeys.SNOOZED_TEXT] = snoozedLabel
                        this[WidgetStateKeys.LAST_SCOOP_TIME] = lastScoopTime
                        this[WidgetStateKeys.DYNAMIC_COLOR] = prefs.dynamicColorEnabled
                        this[WidgetStateKeys.PALETTE_ID] = prefs.selectedPalette.name
                        this[WidgetStateKeys.DEFAULT_SNOOZE_MINUTES] = prefs.defaultSnoozeMinutes
                        this[WidgetStateKeys.BOXES_JSON] = boxesArray.toString()
                    }
                }
                overviewWidget.update(context, glanceId)
            }
            if (overviewIds.isEmpty()) {
                runCatching { overviewWidget.updateAll(context) }
            }
        }
    }

    fun parseBoxes(json: String?): List<WidgetBoxSnapshot> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        WidgetBoxSnapshot(
                            id = obj.optLong("id", i.toLong()),
                            name = obj.optString("name", "Box ${i + 1}"),
                            shortBadge = obj.optString("shortBadge", "Set"),
                            statusLabel = obj.optString("statusLabel", "No clean yet"),
                            stateName = obj.optString("stateName", FreshnessState.UNSET.name)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun resolvePalette(paletteName: String?): PaletteId =
        PaletteId.entries.firstOrNull { it.name == paletteName } ?: PaletteId.SAGE
}

/**
 * Zero-argument Glance ActionCallback to mark all boxes scooped from any home screen widget.
 */
class ScoopNowWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val app = context.applicationContext as? ScoopLogApplication ?: return
        app.repository.logScoop(source = LogSource.WIDGET)
    }
}

/**
 * Zero-argument Glance ActionCallback to snooze today's scooping reminder from any widget.
 */
class SnoozeWidgetAction : ActionCallback {
    companion object {
        val KEY_MINUTES = ActionParameters.Key<Int>("snooze_minutes")
    }

    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val app = context.applicationContext as? ScoopLogApplication ?: return
        val minutes = parameters[KEY_MINUTES] ?: app.repository.preferences.getSnapshot().defaultSnoozeMinutes
        app.repository.snoozeDailyScoop(minutes)
    }
}
