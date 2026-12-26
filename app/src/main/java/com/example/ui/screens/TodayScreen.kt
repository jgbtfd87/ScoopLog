package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DashboardSummary
import com.example.data.model.BoxFreshnessStatus
import com.example.data.model.FreshnessState
import com.example.data.model.LitterBox
import com.example.ui.components.FreshnessRing
import com.example.ui.components.boxIconVector
import com.example.ui.components.cardHairlineBorder
import com.example.ui.components.freshnessAccentColor
import com.example.util.DateUtils

@Composable
fun TodayScreen(
    summary: DashboardSummary,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onDismissBanner: () -> Unit,
    onQuickScoop: () -> Unit,
    onOpenScoopNote: () -> Unit,
    onCancelSnooze: () -> Unit,
    onOpenTimePicker: () -> Unit,
    onCleanBox: (LitterBox) -> Unit,
    onEditBox: (LitterBox) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = summary.preferences
    val isSnoozed = prefs.isSnoozeActive() && !summary.isScoopedToday
    val snoozedLabel = if (isSnoozed) DateUtils.formatTimeMillis(prefs.snoozedUntilEpochMillis) else ""
    val reminderLabel = DateUtils.formatTime(prefs.dailyReminderHour, prefs.dailyReminderMinute)
    val boxCount = summary.boxCount.coerceAtLeast(1)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useTwoColumns = maxWidth >= 340.dp
        val maxContentWidth = 760.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = maxContentWidth)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.page_title_keith),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.page_job_scooplog),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (summary.isScoopedToday) {
                                stringResource(R.string.today_subtitle_all_done, boxCount)
                            } else {
                                stringResource(R.string.today_subtitle_due, boxCount)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("scoop_open_settings")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.nav_settings)
                        )
                    }
                }
            }

            item {
                AnimatedVisibility(visible = !hasNotificationPermission && !prefs.onboardingBannerDismissed) {
                    NotificationPromptBanner(
                        reminderTime = reminderLabel,
                        onEnable = onRequestNotificationPermission,
                        onDismiss = onDismissBanner
                    )
                }
            }

            item {
                DailyScoopHeroCard(
                    boxCount = boxCount,
                    isScoopedToday = summary.isScoopedToday,
                    latestScoopTime = summary.latestTodayScoop?.let {
                        DateUtils.formatTimeMillis(it.timestampEpochMillis)
                    },
                    reminderEnabled = prefs.dailyReminderEnabled,
                    reminderLabel = reminderLabel,
                    isSnoozed = isSnoozed,
                    snoozedLabel = snoozedLabel,
                    onQuickScoop = onQuickScoop,
                    onOpenScoopNote = onOpenScoopNote,
                    onCancelSnooze = onCancelSnooze,
                    onOpenTimePicker = onOpenTimePicker
                )
            }

            item {
                ScoopRhythmCard(
                    recentDates = summary.recentScoopDates,
                    monthScoopCount = summary.monthScoopCount,
                    currentStreak = summary.currentStreak,
                    onOpenHistory = onOpenHistory
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.section_deep_cleans),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val dueCount = summary.boxes.count {
                        it.state == FreshnessState.OVERDUE || it.state == FreshnessState.DUE_TODAY
                    }
                    if (dueCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = "$dueCount due",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            val rows = if (useTwoColumns) summary.boxes.chunked(2) else summary.boxes.map { listOf(it) }
            items(rows.size) { rowIndex ->
                val rowItems = rows[rowIndex]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { status ->
                        BoxStatusCard(
                            status = status,
                            onClean = { onCleanBox(status.box) },
                            onEdit = { onEditBox(status.box) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (useTwoColumns && rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationPromptBanner(
    reminderTime: String,
    onEnable: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.notif_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.notif_banner_body, reminderTime),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onEnable,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("enable_notifications_button")
                ) {
                    Text(stringResource(R.string.action_enable_notifications))
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_dismiss),
                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
    }
}

@Composable
private fun DailyScoopHeroCard(
    boxCount: Int,
    isScoopedToday: Boolean,
    latestScoopTime: String?,
    reminderEnabled: Boolean,
    reminderLabel: String,
    isSnoozed: Boolean,
    snoozedLabel: String,
    onQuickScoop: () -> Unit,
    onOpenScoopNote: () -> Unit,
    onCancelSnooze: () -> Unit,
    onOpenTimePicker: () -> Unit
) {
    val startColor = if (isScoopedToday) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val endColor = MaterialTheme.colorScheme.surfaceContainerLow
    val contentColor = if (isScoopedToday) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subColor = if (isScoopedToday) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        border = cardHairlineBorder(accentHighlight = isScoopedToday),
        tonalElevation = if (isScoopedToday) 2.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(startColor, endColor)))
                .padding(18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (isSnoozed) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else if (isScoopedToday) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                isSnoozed -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                                isScoopedToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
                                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                            }
                        ),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.clickable(onClick = onOpenTimePicker)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when {
                                    isSnoozed -> Icons.Rounded.Snooze
                                    !reminderEnabled -> Icons.Rounded.NotificationsOff
                                    else -> Icons.Outlined.Schedule
                                },
                                contentDescription = "Adjust daily reminder time",
                                tint = when {
                                    isSnoozed -> MaterialTheme.colorScheme.onTertiaryContainer
                                    isScoopedToday -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    isSnoozed -> "Snoozed · $snoozedLabel"
                                    !reminderEnabled -> "Daily alert off"
                                    isScoopedToday -> "Next · Tomorrow $reminderLabel"
                                    else -> "Daily alert · $reminderLabel"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSnoozed) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    contentColor
                                }
                            )
                        }
                    }

                    if (isSnoozed) {
                        TextButton(
                            onClick = onCancelSnooze,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.action_cancel_snooze),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = isScoopedToday,
                            transitionSpec = {
                                (fadeIn() + scaleIn(initialScale = 0.94f)) togetherWith fadeOut()
                            },
                            label = "hero_title"
                        ) { done ->
                            Column {
                                Text(
                                    text = if (done) "All $boxCount Fresh!" else "Ready to Scoop",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = contentColor
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = when {
                                        done && latestScoopTime != null -> "Logged today at $latestScoopTime"
                                        done -> "Today's daily scoop is complete"
                                        else -> "One quick tap clears all $boxCount boxes"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = subColor
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    FreshnessRing(
                        progress = if (isScoopedToday) 1f else 0.12f,
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                        size = 62.dp,
                        strokeWidth = 6.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isScoopedToday) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerLowest
                                )
                                .border(
                                    width = if (isScoopedToday) 0.dp else 1.dp,
                                    color = if (isScoopedToday) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isScoopedToday) Icons.Rounded.Check else Icons.Outlined.Pets,
                                contentDescription = if (isScoopedToday) "Scooped today" else "Not scooped yet",
                                tint = if (isScoopedToday) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onQuickScoop,
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(vertical = 12.dp, horizontal = 18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scoop_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isScoopedToday) {
                                stringResource(R.string.action_scoop_again)
                            } else {
                                stringResource(R.string.action_scoop_all, boxCount)
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenScoopNote,
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier.testTag("scoop_with_note_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EditNote,
                            contentDescription = stringResource(R.string.action_add_note),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoopRhythmCard(
    recentDates: Map<String, Boolean>,
    monthScoopCount: Int,
    currentStreak: Int,
    onOpenHistory: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        border = cardHairlineBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenHistory)
            .testTag("open_history_rhythm")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.history_last_14_days),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${currentStreak}d",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$monthScoopCount this month",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.history_open),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val today = DateUtils.todayIso()
                recentDates.entries.forEach { (dateIso, scooped) ->
                    val isToday = dateIso == today
                    Box(
                        modifier = Modifier
                            .size(if (isToday) 18.dp else 14.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    scooped -> MaterialTheme.colorScheme.primary
                                    isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (scooped && isToday) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxStatusCard(
    status: BoxFreshnessStatus,
    onClean: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = freshnessAccentColor(status.state)
    val trackColor = accent.copy(alpha = 0.24f)
    val location = status.box.locationHint.trim()
    val showLocation = location.isNotBlank() &&
        !status.box.name.contains(location, ignoreCase = true)

    Card(
        shape = RoundedCornerShape(20.dp),
        border = cardHairlineBorder(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier
            .clickable(onClick = onEdit)
            .testTag("box_card_${status.box.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FreshnessRing(
                    progress = status.progressFraction,
                    color = accent,
                    trackColor = trackColor,
                    size = 40.dp,
                    strokeWidth = 4.dp
                ) {
                    Icon(
                        imageVector = boxIconVector(status.box.iconKey),
                        contentDescription = status.box.name,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Surface(
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.36f)),
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        text = status.shortBadge,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = status.box.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showLocation) {
                Text(
                    text = location,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = status.countdownLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (status.state == FreshnessState.OVERDUE) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onClean,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clean_box_button_${status.box.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CleaningServices,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_clean_box))
            }
        }
    }
}
