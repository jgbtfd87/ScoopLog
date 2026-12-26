package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.util.DateUtils

enum class LogSource {
    APP,
    WIDGET,
    NOTIFICATION,
    MANUAL
}

enum class PaletteId(val displayName: String, val seedHex: Long) {
    // Row 1 (warm -> green/aqua)
    CRIMSON("Crimson", 0xFFE53935),
    ROSE("Rose", 0xFFDF226C),
    CORAL("Coral", 0xFFFF6B2B),
    TERRACOTTA("Terracotta", 0xFFB8522C),
    HONEY("Honey", 0xFFF5B800),
    SAGE("Sage", 0xFF28B86A),
    TEAL("Teal", 0xFF00C8D7),

    // Row 2 (cool -> neutral)
    OCEAN("Ocean", 0xFF1677AA),
    COBALT("Cobalt", 0xFF2F6BFF),
    INDIGO("Indigo", 0xFF6B4EFF),
    LAVENDER("Lavender", 0xFFC4A7FF),
    PLUM("Plum", 0xFFAE24A4),
    SLATE("Slate", 0xFF6E8CA6),
    MONOCHROME("Monochrome", 0xFFE4E7EB);

    companion object {
        fun fromStorageName(raw: String?): PaletteId = when (raw) {
            "EMERALD" -> SAGE
            "AMBER" -> HONEY
            null -> SAGE
            else -> entries.firstOrNull { it.name == raw } ?: SAGE
        }
    }
}

enum class ThemeMode(val displayName: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

@Entity(tableName = "litter_boxes")
data class LitterBox(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val locationHint: String = "",
    val iconKey: String = "foyer",
    val deepCleanIntervalDays: Int = 28,
    val sortOrder: Int = 0,
    val remindersEnabled: Boolean = true,
    val isArchived: Boolean = false
)

@Entity(
    tableName = "scoop_logs",
    indices = [Index(value = ["localDateIso"]), Index(value = ["timestampEpochMillis"])]
)
data class ScoopLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampEpochMillis: Long,
    val localDateIso: String,
    val note: String = "",
    val quickTags: String = "",
    val source: String = LogSource.APP.name
) {
    fun tagList(): List<String> =
        quickTags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(
    tableName = "deep_clean_logs",
    foreignKeys = [
        ForeignKey(
            entity = LitterBox::class,
            parentColumns = ["id"],
            childColumns = ["boxId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["boxId"]), Index(value = ["localDateIso"])]
)
data class DeepCleanLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val boxId: Long,
    val timestampEpochMillis: Long,
    val localDateIso: String,
    val note: String = "",
    val source: String = LogSource.APP.name,
    val batchId: String = ""
)

enum class FreshnessState {
    FRESH,
    DUE_SOON,
    DUE_TODAY,
    OVERDUE,
    UNSET
}

data class BoxFreshnessStatus(
    val box: LitterBox,
    val lastCleanDateIso: String?,
    val lastCleanNote: String?,
    val daysSinceLastClean: Int?,
    val daysRemaining: Int?,
    val progressFraction: Float, // 0f = freshly cleaned, 1f = due or overdue
    val state: FreshnessState
) {
    val countdownLabel: String
        get() = when (state) {
            FreshnessState.UNSET -> "No clean logged yet"
            FreshnessState.OVERDUE -> {
                val overdue = -(daysRemaining ?: 0)
                if (overdue == 1) "Overdue by 1 day" else "Overdue by $overdue days"
            }
            FreshnessState.DUE_TODAY -> "Due today"
            FreshnessState.DUE_SOON, FreshnessState.FRESH -> {
                val left = daysRemaining ?: box.deepCleanIntervalDays
                if (left == 1) "Due in 1 day" else "Due in $left days"
            }
        }

    val shortBadge: String
        get() = when (state) {
            FreshnessState.UNSET -> "Set"
            FreshnessState.OVERDUE -> "+${-(daysRemaining ?: 0)}d"
            FreshnessState.DUE_TODAY -> "Due"
            else -> "${daysRemaining ?: box.deepCleanIntervalDays}d"
        }

    companion object {
        fun compute(
            box: LitterBox,
            latestClean: DeepCleanLog?,
            todayIso: String = DateUtils.todayIso()
        ): BoxFreshnessStatus {
            if (latestClean == null) {
                return BoxFreshnessStatus(
                    box = box,
                    lastCleanDateIso = null,
                    lastCleanNote = null,
                    daysSinceLastClean = null,
                    daysRemaining = null,
                    progressFraction = 0.0f,
                    state = FreshnessState.UNSET
                )
            }
            val since = DateUtils.daysBetween(latestClean.localDateIso, todayIso).coerceAtLeast(0)
            val interval = box.deepCleanIntervalDays.coerceAtLeast(1)
            val remaining = interval - since
            val progress = (since.toFloat() / interval.toFloat()).coerceIn(0f, 1f)
            val state = when {
                remaining < 0 -> FreshnessState.OVERDUE
                remaining == 0 -> FreshnessState.DUE_TODAY
                remaining <= 3 -> FreshnessState.DUE_SOON
                else -> FreshnessState.FRESH
            }
            return BoxFreshnessStatus(
                box = box,
                lastCleanDateIso = latestClean.localDateIso,
                lastCleanNote = latestClean.note.takeIf { it.isNotBlank() },
                daysSinceLastClean = since,
                daysRemaining = remaining,
                progressFraction = progress,
                state = state
            )
        }
    }
}

sealed class HistoryEntry {
    abstract val uniqueKey: String
    abstract val id: Long
    abstract val timestampEpochMillis: Long
    abstract val localDateIso: String
    abstract val note: String
    abstract val source: String

    data class Scoop(
        val log: ScoopLog,
        val boxCountSnapshot: Int
    ) : HistoryEntry() {
        override val uniqueKey: String = "scoop_${log.id}"
        override val id: Long = log.id
        override val timestampEpochMillis: Long = log.timestampEpochMillis
        override val localDateIso: String = log.localDateIso
        override val note: String = log.note
        override val source: String = log.source
    }

    data class DeepClean(
        val logs: List<DeepCleanLog>,
        val cleanedBoxIds: Set<Long>,
        val boxNames: List<String>
    ) : HistoryEntry() {
        val log: DeepCleanLog get() = logs.first()
        override val uniqueKey: String = "clean_${logs.joinToString("_") { it.id.toString() }}"
        override val id: Long = log.id
        override val timestampEpochMillis: Long = log.timestampEpochMillis
        override val localDateIso: String = log.localDateIso
        override val note: String = log.note
        override val source: String = log.source
        val title: String
            get() = when (cleanedBoxIds.size) {
                0 -> "Deep clean"
                1 -> "Deep cleaned ${boxNames.firstOrNull() ?: "1 box"}"
                else -> "Deep cleaned ${cleanedBoxIds.size} boxes"
            }
    }
}

data class UserPreferences(
    val dynamicColorEnabled: Boolean = true,
    val selectedPalette: PaletteId = PaletteId.SAGE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dailyReminderEnabled: Boolean = true,
    val dailyReminderHour: Int = 18,
    val dailyReminderMinute: Int = 0,
    val snoozedUntilEpochMillis: Long = 0L,
    val activeSnoozeDateIso: String = "",
    val deepCleanReminderHour: Int = 10,
    val onboardingBannerDismissed: Boolean = false,
    val garbageAcknowledgedDateIso: String = "",
    val garbageAcknowledgedAtEpochMillis: Long = 0L,
    val garbageLastAlertDateIso: String = "",
    val garbageLastAlertHour: Int = 0
) {
    fun isSnoozeActive(
        nowMillis: Long = System.currentTimeMillis(),
        @Suppress("UNUSED_PARAMETER") todayIso: String = DateUtils.todayIso()
    ): Boolean = snoozedUntilEpochMillis > nowMillis
}

