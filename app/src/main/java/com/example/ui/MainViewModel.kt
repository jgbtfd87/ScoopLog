package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DashboardSummary
import com.example.data.LitterRepository
import com.example.data.model.DeepCleanLog
import com.example.data.model.HistoryEntry
import com.example.data.model.LitterBox
import com.example.data.model.LogSource
import com.example.data.model.PaletteId
import com.example.data.model.ScoopLog
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.garbage.GarbageDayRules
import com.example.util.DateUtils
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HistoryFilter(val label: String) {
    ALL("All"),
    SCOOPS("Scoops"),
    DEEP_CLEANS("Deep Cleans")
}

sealed class UiEvent {
    data class ShowMessage(val message: String) : UiEvent()
    data class ShowScoopUndo(val message: String, val log: ScoopLog) : UiEvent()
    data class ShowCleanUndo(val message: String, val logs: List<DeepCleanLog>) : UiEvent()
    data class ShowGarbageUndo(val message: String) : UiEvent()
}

data class GarbageDayStatus(
    val isGarbageDay: Boolean,
    val isTakenOut: Boolean,
    val takenOutAtEpochMillis: Long,
    val nextReminderLabel: String,
    val scheduleLabel: String
) {
    companion object {
        fun from(prefs: UserPreferences, nowMillis: Long = System.currentTimeMillis()): GarbageDayStatus {
            val isGarbageDay = GarbageDayRules.isWednesday(nowMillis)
            val isTakenOut = GarbageDayRules.isTakenOut(prefs.garbageAcknowledgedDateIso, nowMillis)
            val nextMillis = GarbageDayRules.nextTriggerMillis(prefs.garbageAcknowledgedDateIso, nowMillis)
            val nextTimeLabel = DateUtils.formatTimeMillis(nextMillis)
            val todayIso = DateUtils.todayIso(nowMillis)
            val nextDateIso = DateUtils.toIsoDate(nextMillis)
            val nextDay = DateUtils.formatDisplayDate(nextDateIso, todayIso)
            return GarbageDayStatus(
                isGarbageDay = isGarbageDay,
                isTakenOut = isTakenOut,
                takenOutAtEpochMillis = prefs.garbageAcknowledgedAtEpochMillis,
                nextReminderLabel = if (nextDateIso == todayIso) {
                    "Next reminder · $nextTimeLabel"
                } else {
                    "Next alert · $nextDay $nextTimeLabel"
                },
                scheduleLabel = "Wednesday · 8:00 AM, then 9, 10, and 11 AM if still needed"
            )
        }
    }
}

class MainViewModel(
    private val repository: LitterRepository
) : ViewModel() {

    val preferencesState: StateFlow<UserPreferences> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val dashboardState: StateFlow<DashboardSummary?> = repository.dashboardFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val garbageDayState: StateFlow<GarbageDayStatus> = repository.preferencesFlow
        .map { GarbageDayStatus.from(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GarbageDayStatus.from(UserPreferences()))

    val boxesState: StateFlow<List<LitterBox>> = repository.boxesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historyFilter = MutableStateFlow(HistoryFilter.ALL)
    val selectedBoxFilterId = MutableStateFlow<Long?>(null)
    val searchQuery = MutableStateFlow("")

    val filteredHistory: StateFlow<List<HistoryEntry>> = combine(
        repository.historyFlow,
        historyFilter,
        selectedBoxFilterId,
        searchQuery
    ) { entries, filter, boxFilterId, query ->
        val trimmed = query.trim().lowercase()
        entries.filter { entry ->
            val typeOk = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.SCOOPS -> entry is HistoryEntry.Scoop
                HistoryFilter.DEEP_CLEANS -> entry is HistoryEntry.DeepClean
            }
            val boxOk = if (boxFilterId == null) {
                true
            } else {
                entry is HistoryEntry.DeepClean && boxFilterId in entry.cleanedBoxIds
            }
            val queryOk = if (trimmed.isEmpty()) {
                true
            } else {
                val noteMatch = entry.note.lowercase().contains(trimmed)
                val extraMatch = when (entry) {
                    is HistoryEntry.Scoop -> entry.log.quickTags.lowercase().contains(trimmed) || "scoop".contains(trimmed)
                    is HistoryEntry.DeepClean -> entry.boxNames.any { it.lowercase().contains(trimmed) } || "clean".contains(trimmed)
                }
                noteMatch || extraMatch
            }
            typeOk && boxOk && queryOk
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHistoryDates: StateFlow<Set<String>> = repository.scoopLogsFlow
        .combine(repository.deepCleanLogsFlow) { scoops, cleans ->
            (scoops.map { it.localDateIso } + cleans.map { it.localDateIso }).toSet()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _events = MutableSharedFlow<UiEvent>()
    val events = _events.asSharedFlow()

    fun scoopAll(
        note: String = "",
        tags: List<String> = emptyList(),
        timestampMillis: Long = System.currentTimeMillis(),
        dateIso: String? = null,
        source: LogSource = LogSource.APP
    ) {
        viewModelScope.launch {
            val saved = if (dateIso != null) {
                repository.logScoop(note, tags, timestampMillis, dateIso, source)
            } else {
                repository.logScoop(note, tags, timestampMillis, source = source)
            }
            val count = boxesState.value.size.coerceAtLeast(1)
            val msg = if (note.isNotBlank() || tags.isNotEmpty()) {
                "All $count boxes scooped with note"
            } else {
                "All $count boxes scooped!"
            }
            _events.emit(UiEvent.ShowScoopUndo(msg, saved))
        }
    }

    fun undoScoop(log: ScoopLog) {
        viewModelScope.launch { repository.undoScoop(log) }
    }

    fun cleanBox(
        box: LitterBox,
        note: String = "",
        tags: List<String> = emptyList(),
        timestampMillis: Long = System.currentTimeMillis(),
        dateIso: String? = null,
        source: LogSource = LogSource.APP
    ) {
        viewModelScope.launch {
            val saved = if (dateIso != null) {
                repository.logDeepClean(box.id, note, tags, timestampMillis, dateIso, source)
            } else {
                repository.logDeepClean(box.id, note, tags, timestampMillis, source = source)
            }
            _events.emit(UiEvent.ShowCleanUndo("${box.name} deep clean logged", listOf(saved)))
        }
    }

    fun cleanBoxes(
        boxes: List<LitterBox>,
        note: String = "",
        timestampMillis: Long = System.currentTimeMillis(),
        dateIso: String? = null,
        source: LogSource = LogSource.APP
    ) {
        viewModelScope.launch {
            val saved = if (dateIso != null) {
                repository.logDeepCleanBatch(boxes.map { it.id }, note, timestampMillis, dateIso, source)
            } else {
                repository.logDeepCleanBatch(boxes.map { it.id }, note, timestampMillis, source = source)
            }
            val message = if (boxes.size == 1) {
                "${boxes.first().name} deep clean logged"
            } else {
                "Deep cleaned ${boxes.size} boxes"
            }
            _events.emit(UiEvent.ShowCleanUndo(message, saved))
        }
    }

    fun undoDeepClean(logs: List<DeepCleanLog>) {
        viewModelScope.launch { logs.forEach { repository.undoDeepClean(it) } }
    }

    fun updateScoopEntry(log: ScoopLog) {
        viewModelScope.launch {
            repository.updateScoop(log)
            _events.emit(UiEvent.ShowMessage("Scoop note updated"))
        }
    }

    fun deleteScoopEntry(log: ScoopLog) {
        viewModelScope.launch {
            repository.deleteScoop(log)
            _events.emit(UiEvent.ShowScoopUndo("Scoop log deleted", log))
        }
    }

    fun restoreScoopEntry(log: ScoopLog) {
        viewModelScope.launch {
            repository.logScoop(
                note = log.note,
                tags = log.tagList(),
                timestampMillis = log.timestampEpochMillis,
                dateIso = log.localDateIso,
                source = LogSource.entries.firstOrNull { it.name == log.source } ?: LogSource.MANUAL
            )
        }
    }

    fun updateCleanEntry(logs: List<DeepCleanLog>, note: String) {
        viewModelScope.launch {
            logs.forEach { repository.updateDeepClean(it.copy(note = note)) }
            _events.emit(UiEvent.ShowMessage("Deep-clean note updated"))
        }
    }

    fun deleteCleanEntry(logs: List<DeepCleanLog>) {
        viewModelScope.launch {
            logs.forEach { repository.deleteDeepClean(it) }
            _events.emit(UiEvent.ShowCleanUndo("Deep-clean log deleted", logs))
        }
    }

    fun restoreCleanEntry(logs: List<DeepCleanLog>) {
        viewModelScope.launch {
            val batchId = logs.firstOrNull()?.batchId?.ifBlank { java.util.UUID.randomUUID().toString() }
                ?: java.util.UUID.randomUUID().toString()
            logs.forEach { log ->
                repository.logDeepClean(
                    boxId = log.boxId,
                    note = log.note,
                    timestampMillis = log.timestampEpochMillis,
                    dateIso = log.localDateIso,
                    source = LogSource.entries.firstOrNull { it.name == log.source } ?: LogSource.MANUAL,
                    batchId = batchId
                )
            }
        }
    }

    fun cancelSnooze() {
        viewModelScope.launch {
            repository.cancelSnooze()
            _events.emit(UiEvent.ShowMessage("Snooze canceled"))
        }
    }

    fun rescheduleReminders() {
        viewModelScope.launch {
            repository.rescheduleAllReminders()
        }
    }

    fun saveBox(box: LitterBox) {
        viewModelScope.launch {
            repository.saveBox(box)
            _events.emit(UiEvent.ShowMessage("${box.name} saved"))
        }
    }

    fun deleteBox(box: LitterBox) {
        viewModelScope.launch {
            repository.deleteBox(box)
            _events.emit(UiEvent.ShowMessage("${box.name} removed"))
        }
    }

    fun setDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch { repository.updateDailyReminder(enabled, hour, minute) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repository.updateDynamicColor(enabled) }
    }

    fun setPalette(palette: PaletteId) {
        viewModelScope.launch { repository.updatePalette(palette) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.updateThemeMode(mode) }
    }

    fun setDeepCleanReminderHour(hour: Int) {
        viewModelScope.launch { repository.updateDeepCleanReminderHour(hour) }
    }

    fun dismissBanner() {
        viewModelScope.launch { repository.dismissOnboardingBanner() }
    }

    fun markGarbageOut() {
        viewModelScope.launch {
            val marked = repository.acknowledgeGarbageOut()
            if (marked) {
                _events.emit(UiEvent.ShowGarbageUndo("Trash marked as out"))
            } else {
                _events.emit(UiEvent.ShowMessage("Garbage day is Wednesday"))
            }
        }
    }

    fun undoGarbageOut() {
        viewModelScope.launch { repository.undoGarbageOut() }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun importBackupJson(content: String) {
        viewModelScope.launch {
            val result = repository.importBackupJson(content)
            result.onSuccess { count ->
                _events.emit(UiEvent.ShowMessage("Imported $count log entries"))
            }.onFailure {
                _events.emit(UiEvent.ShowMessage("Could not read backup file"))
            }
        }
    }

    class Factory(private val repository: LitterRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
