package com.example.data

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.model.BoxFreshnessStatus
import com.example.data.model.DeepCleanLog
import com.example.data.model.HistoryEntry
import com.example.data.model.LitterBox
import com.example.data.model.LogSource
import com.example.data.model.PaletteId
import com.example.data.model.ScoopLog
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.garbage.GarbageDayRules
import com.example.notifications.ReminderScheduler
import com.example.util.DateUtils
import com.example.widget.WidgetSyncManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

data class DashboardSummary(
    val boxes: List<BoxFreshnessStatus>,
    val todayScoopLogs: List<ScoopLog>,
    val currentStreak: Int,
    val monthScoopCount: Int,
    val recentScoopDates: Map<String, Boolean>,
    val preferences: UserPreferences
) {
    val isScoopedToday: Boolean get() = todayScoopLogs.isNotEmpty()
    val latestTodayScoop: ScoopLog? get() = todayScoopLogs.maxByOrNull { it.timestampEpochMillis }
    val boxCount: Int get() = boxes.size
}

class LitterRepository(
    private val context: Context,
    private val database: AppDatabase,
    val preferences: PreferencesRepository
) {
    private val boxDao = database.litterBoxDao()
    private val scoopDao = database.scoopLogDao()
    private val cleanDao = database.deepCleanLogDao()

    val boxesFlow: Flow<List<LitterBox>> = boxDao.observeActiveBoxes()
    val scoopLogsFlow: Flow<List<ScoopLog>> = scoopDao.observeAll()
    val deepCleanLogsFlow: Flow<List<DeepCleanLog>> = cleanDao.observeAll()
    val preferencesFlow: Flow<UserPreferences> = preferences.preferencesFlow

    val dashboardFlow: Flow<DashboardSummary> = combine(
        boxesFlow,
        scoopLogsFlow,
        deepCleanLogsFlow,
        preferencesFlow
    ) { boxes, scoops, cleans, prefs ->
        val today = DateUtils.todayIso()
        val cleansByBox = cleans.groupBy { it.boxId }
        val boxStatuses = boxes.map { box ->
            val latest = cleansByBox[box.id]?.maxByOrNull { it.timestampEpochMillis }
            BoxFreshnessStatus.compute(box, latest, today)
        }
        val todayScoops = scoops.filter { it.localDateIso == today }
        val scoopedDates = scoops.map { it.localDateIso }.toSet()
        val monthPrefix = DateUtils.currentYearMonthPrefix()
        val monthCount = scoops.count { it.localDateIso.startsWith(monthPrefix) }
        val recentDates = DateUtils.recentDaysIso(14, today).associateWith { it in scoopedDates }

        DashboardSummary(
            boxes = boxStatuses,
            todayScoopLogs = todayScoops,
            currentStreak = DateUtils.calculateCurrentStreak(scoopedDates, today),
            monthScoopCount = monthCount,
            recentScoopDates = recentDates,
            preferences = prefs
        )
    }

    val historyFlow: Flow<List<HistoryEntry>> = combine(
        boxesFlow,
        scoopLogsFlow,
        deepCleanLogsFlow
    ) { boxes, scoops, cleans ->
        val boxLookup = boxes.associateBy { it.id }
        val scoopEntries = scoops.map { HistoryEntry.Scoop(it, boxes.size.coerceAtLeast(1)) }
        val cleanEntries = cleans
            .groupBy { log -> log.batchId.ifBlank { "legacy_${log.id}" } }
            .values
            .map { logs ->
                val ordered = logs.sortedBy { it.boxId }
                val cleanedIds = ordered.map { it.boxId }.toSet()
                HistoryEntry.DeepClean(
                    logs = ordered,
                    cleanedBoxIds = cleanedIds,
                    boxNames = ordered.map { boxLookup[it.boxId]?.name ?: "Litter Box" }
                )
            }
        (scoopEntries + cleanEntries).sortedByDescending { it.timestampEpochMillis }
    }

    suspend fun ensureDefaultBoxes() {
        if (boxDao.countAll() == 0) {
            boxDao.insertAll(AppDatabase.DEFAULT_BOXES)
            return
        }
        migrateLegacyDefaultBoxes()
    }

    private suspend fun migrateLegacyDefaultBoxes() {
        val boxes = boxDao.getActiveBoxesOnce()
        boxes.forEach { box ->
            val replacement = AppDatabase.LEGACY_DEFAULT_RENAMES[box.name] ?: return@forEach
            boxDao.update(
                box.copy(
                    name = replacement.name,
                    locationHint = replacement.locationHint,
                    iconKey = replacement.iconKey,
                    sortOrder = replacement.sortOrder
                )
            )
        }

        val keepNames = AppDatabase.DEFAULT_BOXES.map { it.name }.toSet()
        boxDao.getActiveBoxesOnce()
            .groupBy { it.name }
            .forEach { (name, group) ->
                if (name in keepNames && group.size > 1) {
                    group.sortedBy { it.id }.drop(1).forEach { extra ->
                        ReminderScheduler.cancelDeepCleanNotification(context, extra.id)
                        ReminderScheduler.cancelDeepCleanAlarm(context, extra.id)
                        boxDao.delete(extra)
                    }
                }
            }
        WidgetSyncManager.syncAll(context)
    }

    suspend fun logScoop(
        note: String = "",
        tags: List<String> = emptyList(),
        timestampMillis: Long = System.currentTimeMillis(),
        dateIso: String = DateUtils.toIsoDate(timestampMillis),
        source: LogSource = LogSource.APP
    ): ScoopLog {
        val log = ScoopLog(
            timestampEpochMillis = timestampMillis,
            localDateIso = dateIso,
            note = note.trim(),
            quickTags = tags.joinToString(","),
            source = source.name
        )
        val id = scoopDao.insert(log)
        val saved = log.copy(id = id)

        if (dateIso == DateUtils.todayIso()) {
            preferences.clearSnooze()
            ReminderScheduler.cancelScoopNotifications(context)
            ReminderScheduler.scheduleNextDailyScoop(context, preferences.getSnapshot(), forceTomorrow = true)
        }
        WidgetSyncManager.syncAll(context)
        return saved
    }

    suspend fun undoScoop(log: ScoopLog) {
        scoopDao.deleteById(log.id)
        if (log.localDateIso == DateUtils.todayIso()) {
            val remainingToday = scoopDao.getByDate(log.localDateIso)
            if (remainingToday.isEmpty()) {
                ReminderScheduler.scheduleNextDailyScoop(context, preferences.getSnapshot(), forceTomorrow = false)
            }
        }
        WidgetSyncManager.syncAll(context)
    }

    suspend fun updateScoop(log: ScoopLog) {
        scoopDao.update(log)
        WidgetSyncManager.syncAll(context)
    }

    suspend fun deleteScoop(log: ScoopLog) {
        scoopDao.deleteById(log.id)
        val prefs = preferences.getSnapshot()
        if (log.localDateIso == DateUtils.todayIso() && scoopDao.getByDate(log.localDateIso).isEmpty()) {
            ReminderScheduler.scheduleNextDailyScoop(context, prefs, forceTomorrow = false)
        }
        WidgetSyncManager.syncAll(context)
    }

    suspend fun logDeepClean(
        boxId: Long,
        note: String = "",
        tags: List<String> = emptyList(),
        timestampMillis: Long = System.currentTimeMillis(),
        dateIso: String = DateUtils.toIsoDate(timestampMillis),
        source: LogSource = LogSource.APP,
        batchId: String = java.util.UUID.randomUUID().toString()
    ): DeepCleanLog {
        val combinedNote = buildString {
            if (tags.isNotEmpty()) append(tags.joinToString(", "))
            if (note.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(note.trim())
            }
        }
        val log = DeepCleanLog(
            boxId = boxId,
            timestampEpochMillis = timestampMillis,
            localDateIso = dateIso,
            note = combinedNote,
            source = source.name,
            batchId = batchId
        )
        val id = cleanDao.insert(log)
        val saved = log.copy(id = id)

        ReminderScheduler.cancelDeepCleanNotification(context, boxId)
        val box = boxDao.getBoxById(boxId)
        if (box != null) {
            ReminderScheduler.scheduleBoxDeepClean(context, box, cleanDao.getLatestForBox(boxId), preferences.getSnapshot())
        }
        WidgetSyncManager.syncAll(context)
        return saved
    }

    suspend fun logDeepCleanBatch(
        boxIds: List<Long>,
        note: String = "",
        timestampMillis: Long = System.currentTimeMillis(),
        dateIso: String = DateUtils.toIsoDate(timestampMillis),
        source: LogSource = LogSource.APP
    ): List<DeepCleanLog> {
        val batchId = java.util.UUID.randomUUID().toString()
        return boxIds.distinct().map { boxId ->
            logDeepClean(
                boxId = boxId,
                note = note,
                timestampMillis = timestampMillis,
                dateIso = dateIso,
                source = source,
                batchId = batchId
            )
        }
    }

    suspend fun undoDeepClean(log: DeepCleanLog) {
        cleanDao.deleteById(log.id)
        val box = boxDao.getBoxById(log.boxId)
        if (box != null) {
            ReminderScheduler.scheduleBoxDeepClean(context, box, cleanDao.getLatestForBox(log.boxId), preferences.getSnapshot())
        }
        WidgetSyncManager.syncAll(context)
    }

    suspend fun updateDeepClean(log: DeepCleanLog) {
        cleanDao.update(log)
        val box = boxDao.getBoxById(log.boxId)
        if (box != null) {
            ReminderScheduler.scheduleBoxDeepClean(context, box, cleanDao.getLatestForBox(log.boxId), preferences.getSnapshot())
        }
        WidgetSyncManager.syncAll(context)
    }

    suspend fun deleteDeepClean(log: DeepCleanLog) {
        cleanDao.deleteById(log.id)
        val box = boxDao.getBoxById(log.boxId)
        if (box != null) {
            ReminderScheduler.scheduleBoxDeepClean(context, box, cleanDao.getLatestForBox(log.boxId), preferences.getSnapshot())
        }
        WidgetSyncManager.syncAll(context)
    }

    suspend fun snoozeDailyScoop(minutes: Int) {
        val now = System.currentTimeMillis()
        val target = now + minutes * 60_000L
        val today = DateUtils.todayIso(now)
        preferences.setActiveSnooze(target, today)
        ReminderScheduler.cancelScoopNotifications(context)
        ReminderScheduler.scheduleSnoozedScoop(context, target)
        WidgetSyncManager.syncAll(context)
    }

    suspend fun cancelSnooze() {
        preferences.clearSnooze()
        ReminderScheduler.cancelSnoozedScoopAlarm(context)
        ReminderScheduler.scheduleNextDailyScoop(context, preferences.getSnapshot(), forceTomorrow = isScoopedToday())
        WidgetSyncManager.syncAll(context)
    }

    suspend fun isScoopedToday(): Boolean =
        scoopDao.getByDate(DateUtils.todayIso()).isNotEmpty()

    suspend fun snoozeDeepClean(boxId: Long, days: Int = 1) {
        ReminderScheduler.cancelDeepCleanNotification(context, boxId)
        val prefs = preferences.getSnapshot()
        val target = DateUtils.nextDailyTriggerMillis(prefs.deepCleanReminderHour, 0, forceTomorrow = true) +
            ((days - 1).coerceAtLeast(0)) * DateUtils.MILLIS_PER_DAY
        ReminderScheduler.scheduleDeepCleanAt(context, boxId, target)
    }

    suspend fun saveBox(box: LitterBox) {
        val savedId = if (box.id == 0L) boxDao.insert(box) else {
            boxDao.update(box)
            box.id
        }
        val persisted = box.copy(id = savedId)
        val latest = cleanDao.getLatestForBox(savedId)
        ReminderScheduler.scheduleBoxDeepClean(context, persisted, latest, preferences.getSnapshot())
        WidgetSyncManager.syncAll(context)
    }

    suspend fun deleteBox(box: LitterBox) {
        ReminderScheduler.cancelDeepCleanNotification(context, box.id)
        ReminderScheduler.cancelDeepCleanAlarm(context, box.id)
        boxDao.delete(box)
        WidgetSyncManager.syncAll(context)
    }

    suspend fun updateDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        preferences.setDailyReminder(enabled, hour, minute)
        val prefs = preferences.getSnapshot()
        if (enabled) {
            ReminderScheduler.scheduleNextDailyScoop(context, prefs, forceTomorrow = isScoopedToday())
        } else {
            ReminderScheduler.cancelDailyScoopAlarm(context)
        }
        WidgetSyncManager.syncAll(context)
    }

    suspend fun updateDynamicColor(enabled: Boolean) {
        preferences.setDynamicColor(enabled)
        WidgetSyncManager.syncAll(context)
    }

    suspend fun updatePalette(palette: PaletteId) {
        preferences.setSelectedPalette(palette)
        WidgetSyncManager.syncAll(context)
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
        WidgetSyncManager.syncAll(context)
    }

    suspend fun updateDeepCleanReminderHour(hour: Int) {
        preferences.setDeepCleanReminderHour(hour)
        rescheduleAllReminders()
    }

    suspend fun dismissOnboardingBanner() {
        preferences.dismissBanner()
    }

    suspend fun rescheduleAllReminders() {
        val prefs = preferences.getSnapshot()
        val today = DateUtils.todayIso()
        val scoopedToday = scoopDao.getByDate(today).isNotEmpty()
        if (prefs.dailyReminderEnabled) {
            ReminderScheduler.scheduleNextDailyScoop(context, prefs, forceTomorrow = scoopedToday)
        } else {
            ReminderScheduler.cancelDailyScoopAlarm(context)
        }
        if (prefs.isSnoozeActive() && !scoopedToday) {
            ReminderScheduler.scheduleSnoozedScoop(context, prefs.snoozedUntilEpochMillis)
        } else {
            ReminderScheduler.cancelSnoozedScoopAlarm(context)
        }
        val boxes = boxDao.getActiveBoxesOnce()
        boxes.forEach { box ->
            ReminderScheduler.scheduleBoxDeepClean(context, box, cleanDao.getLatestForBox(box.id), prefs)
        }
        maybeCatchUpGarbageReminder(prefs)
        ReminderScheduler.scheduleNextGarbageReminder(context, preferences.getSnapshot())
    }

    suspend fun handleGarbageReminderTrigger(nowMillis: Long = System.currentTimeMillis()) {
        val prefs = preferences.getSnapshot()
        if (GarbageDayRules.shouldShowReminder(prefs.garbageAcknowledgedDateIso, nowMillis)) {
            val hour = GarbageDayRules.latestDueHour(nowMillis) ?: GarbageDayRules.REMINDER_START_HOUR
            val isFollowUp = hour > GarbageDayRules.REMINDER_START_HOUR
            ReminderScheduler.showGarbageNotification(context, isFollowUp = isFollowUp)
            preferences.setGarbageLastAlert(DateUtils.todayIso(nowMillis), hour)
        }
        ReminderScheduler.scheduleNextGarbageReminder(context, preferences.getSnapshot(), nowMillis)
    }

    suspend fun maybeCatchUpGarbageReminder(
        prefs: UserPreferences? = null,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val snapshot = prefs ?: preferences.getSnapshot()
        if (
            GarbageDayRules.shouldCatchUpReminder(
                acknowledgedDateIso = snapshot.garbageAcknowledgedDateIso,
                lastAlertDateIso = snapshot.garbageLastAlertDateIso,
                lastAlertHour = snapshot.garbageLastAlertHour,
                nowMillis = nowMillis
            )
        ) {
            val hour = GarbageDayRules.latestDueHour(nowMillis) ?: return
            ReminderScheduler.showGarbageNotification(
                context,
                isFollowUp = hour > GarbageDayRules.REMINDER_START_HOUR
            )
            preferences.setGarbageLastAlert(DateUtils.todayIso(nowMillis), hour)
        }
    }

    suspend fun acknowledgeGarbageOut(
        sourceFromNotification: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!GarbageDayRules.isWednesday(nowMillis)) return false
        val today = DateUtils.todayIso(nowMillis)
        preferences.setGarbageAcknowledged(today, nowMillis)
        ReminderScheduler.cancelGarbageNotification(context)
        ReminderScheduler.scheduleNextGarbageReminder(context, preferences.getSnapshot(), nowMillis)
        return true
    }

    suspend fun undoGarbageOut(nowMillis: Long = System.currentTimeMillis()) {
        preferences.clearGarbageAcknowledged()
        val prefs = preferences.getSnapshot()
        maybeCatchUpGarbageReminder(prefs, nowMillis)
        ReminderScheduler.scheduleNextGarbageReminder(context, preferences.getSnapshot(), nowMillis)
    }

    suspend fun exportBackupJson(): String {
        val boxes = boxDao.getActiveBoxesOnce()
        val scoops = scoopDao.getAllOnce()
        val cleans = cleanDao.getAllOnce()
        val prefs = preferences.getSnapshot()

        return JSONObject().apply {
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("preferences", JSONObject().apply {
                put("dynamicColorEnabled", prefs.dynamicColorEnabled)
                put("selectedPalette", prefs.selectedPalette.name)
                put("themeMode", prefs.themeMode.name)
                put("dailyReminderEnabled", prefs.dailyReminderEnabled)
                put("dailyReminderHour", prefs.dailyReminderHour)
                put("dailyReminderMinute", prefs.dailyReminderMinute)
                put("deepCleanReminderHour", prefs.deepCleanReminderHour)
            })
            put("boxes", JSONArray().apply {
                boxes.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("name", b.name)
                        put("locationHint", b.locationHint)
                        put("iconKey", b.iconKey)
                        put("deepCleanIntervalDays", b.deepCleanIntervalDays)
                        put("sortOrder", b.sortOrder)
                        put("remindersEnabled", b.remindersEnabled)
                    })
                }
            })
            put("scoopLogs", JSONArray().apply {
                scoops.forEach { s ->
                    put(JSONObject().apply {
                        put("timestampEpochMillis", s.timestampEpochMillis)
                        put("localDateIso", s.localDateIso)
                        put("note", s.note)
                        put("quickTags", s.quickTags)
                        put("source", s.source)
                    })
                }
            })
            put("deepCleanLogs", JSONArray().apply {
                cleans.forEach { c ->
                    put(JSONObject().apply {
                        put("boxId", c.boxId)
                        put("timestampEpochMillis", c.timestampEpochMillis)
                        put("localDateIso", c.localDateIso)
                        put("note", c.note)
                        put("source", c.source)
                        put("batchId", c.batchId)
                    })
                }
            })
        }.toString(2)
    }

    suspend fun importBackupJson(jsonText: String): Result<Int> = runCatching {
        val root = JSONObject(jsonText)
        val boxesArr = root.optJSONArray("boxes") ?: JSONArray()
        val idMap = mutableMapOf<Long, Long>()

        if (boxesArr.length() > 0) {
            val existingBoxes = boxDao.getActiveBoxesOnce()
            val byName = existingBoxes.associateBy { it.name.lowercase() }
            for (i in 0 until boxesArr.length()) {
                val obj = boxesArr.getJSONObject(i)
                val oldId = obj.optLong("id", (i + 1).toLong())
                val name = obj.getString("name")
                val match = byName[name.lowercase()]
                if (match != null) {
                    boxDao.update(
                        match.copy(
                            locationHint = obj.optString("locationHint", match.locationHint),
                            iconKey = obj.optString("iconKey", match.iconKey),
                            deepCleanIntervalDays = obj.optInt("deepCleanIntervalDays", match.deepCleanIntervalDays),
                            sortOrder = obj.optInt("sortOrder", match.sortOrder),
                            remindersEnabled = obj.optBoolean("remindersEnabled", match.remindersEnabled)
                        )
                    )
                    idMap[oldId] = match.id
                } else {
                    val newId = boxDao.insert(
                        LitterBox(
                            name = name,
                            locationHint = obj.optString("locationHint", ""),
                            iconKey = obj.optString("iconKey", "foyer"),
                            deepCleanIntervalDays = obj.optInt("deepCleanIntervalDays", 28),
                            sortOrder = obj.optInt("sortOrder", i),
                            remindersEnabled = obj.optBoolean("remindersEnabled", true)
                        )
                    )
                    idMap[oldId] = newId
                }
            }
        }

        var importedCount = 0
        val existingScoops = scoopDao.getAllOnce().map { it.timestampEpochMillis }.toHashSet()
        val scoopsArr = root.optJSONArray("scoopLogs") ?: JSONArray()
        for (i in 0 until scoopsArr.length()) {
            val obj = scoopsArr.getJSONObject(i)
            val ts = obj.getLong("timestampEpochMillis")
            if (ts !in existingScoops) {
                scoopDao.insert(
                    ScoopLog(
                        timestampEpochMillis = ts,
                        localDateIso = obj.getString("localDateIso"),
                        note = obj.optString("note", ""),
                        quickTags = obj.optString("quickTags", ""),
                        source = obj.optString("source", LogSource.MANUAL.name)
                    )
                )
                importedCount++
            }
        }

        val existingCleans = cleanDao.getAllOnce().map { it.boxId to it.timestampEpochMillis }.toHashSet()
        val cleansArr = root.optJSONArray("deepCleanLogs") ?: JSONArray()
        for (i in 0 until cleansArr.length()) {
            val obj = cleansArr.getJSONObject(i)
            val mappedBoxId = idMap[obj.getLong("boxId")] ?: continue
            val ts = obj.getLong("timestampEpochMillis")
            if ((mappedBoxId to ts) !in existingCleans) {
                cleanDao.insert(
                    DeepCleanLog(
                        boxId = mappedBoxId,
                        timestampEpochMillis = ts,
                        localDateIso = obj.getString("localDateIso"),
                        note = obj.optString("note", ""),
                        source = obj.optString("source", LogSource.MANUAL.name),
                        batchId = obj.optString("batchId", "")
                    )
                )
                importedCount++
            }
        }

        root.optJSONObject("preferences")?.let { p ->
            preferences.applyImported(
                UserPreferences(
                    dynamicColorEnabled = p.optBoolean("dynamicColorEnabled", true),
                    selectedPalette = PaletteId.fromStorageName(p.optString("selectedPalette", null)),
                    themeMode = ThemeMode.entries.firstOrNull { it.name == p.optString("themeMode") } ?: ThemeMode.SYSTEM,
                    dailyReminderEnabled = p.optBoolean("dailyReminderEnabled", true),
                    dailyReminderHour = p.optInt("dailyReminderHour", 18),
                    dailyReminderMinute = p.optInt("dailyReminderMinute", 0),
                    deepCleanReminderHour = p.optInt("deepCleanReminderHour", 10)
                )
            )
        }

        rescheduleAllReminders()
        WidgetSyncManager.syncAll(context)
        importedCount
    }

    suspend fun getWidgetSnapshot() = dashboardFlow.first()
}
