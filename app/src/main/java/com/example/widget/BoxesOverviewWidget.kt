package com.example.widget

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.MainActivity
import com.example.ScoopLogApplication
import com.example.data.model.FreshnessState
import com.example.ui.theme.colorSchemeForPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BoxesOverviewWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    companion object {
        private val MEDIUM = DpSize(250.dp, 130.dp)
        private val TALL = DpSize(250.dp, 200.dp)
    }

    override val sizeMode = SizeMode.Responsive(setOf(MEDIUM, TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val prefs = currentState<Preferences>()
            val dynamic = prefs[WidgetStateKeys.DYNAMIC_COLOR] ?: true
            val palette = WidgetSyncManager.resolvePalette(prefs[WidgetStateKeys.PALETTE_ID])
            val colorProviders = if (dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                GlanceTheme.colors
            } else {
                ColorProviders(
                    light = colorSchemeForPalette(palette, darkTheme = false),
                    dark = colorSchemeForPalette(palette, darkTheme = true)
                )
            }

            GlanceTheme(colors = colorProviders) {
                BoxesOverviewContent(prefs = prefs)
            }
        }
    }

    @Composable
    private fun BoxesOverviewContent(prefs: Preferences) {
        val scooped = prefs[WidgetStateKeys.IS_SCOOPED_TODAY] ?: false
        val boxCount = (prefs[WidgetStateKeys.BOX_COUNT] ?: 4).coerceAtLeast(1)
        val streak = prefs[WidgetStateKeys.STREAK] ?: 0
        val reminderText = prefs[WidgetStateKeys.REMINDER_TEXT] ?: "6:00 PM"
        val snoozedText = prefs[WidgetStateKeys.SNOOZED_TEXT] ?: ""
        val boxes = WidgetSyncManager.parseBoxes(prefs[WidgetStateKeys.BOXES_JSON]).ifEmpty {
            listOf(
                WidgetBoxSnapshot(1, "Main Bath", "Set", "No clean yet", FreshnessState.UNSET.name),
                WidgetBoxSnapshot(2, "Hallway", "Set", "No clean yet", FreshnessState.UNSET.name),
                WidgetBoxSnapshot(3, "Guest Room", "Set", "No clean yet", FreshnessState.UNSET.name),
                WidgetBoxSnapshot(4, "Sunroom", "Set", "No clean yet", FreshnessState.UNSET.name)
            )
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.widgetBackground)
                .cornerRadius(24.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(14.dp)
        ) {
            // Header row: Unified Daily Scoop status
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = if (scooped) "All $boxCount boxes scooped" else "Daily scoop pending",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = when {
                            snoozedText.isNotBlank() && !scooped -> "$snoozedText · ${streak}d streak"
                            scooped -> "${streak}-day streak · Fresh today"
                            else -> "Alert $reminderText · ${streak}d streak"
                        },
                        maxLines = 1,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Button(
                    text = if (scooped) "Done" else "Scoop",
                    onClick = actionRunCallback<ScoopNowWidgetAction>(),
                    colors = ButtonDefaults.buttonColors(
                        backgroundColor = if (scooped) {
                            GlanceTheme.colors.primaryContainer
                        } else {
                            GlanceTheme.colors.primary
                        },
                        contentColor = if (scooped) {
                            GlanceTheme.colors.onPrimaryContainer
                        } else {
                            GlanceTheme.colors.onPrimary
                        }
                    )
                )
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            // 2x2 grid of individual box deep-clean countdowns
            val rows = boxes.take(4).chunked(2)
            rows.forEachIndexed { rowIndex, rowItems ->
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    rowItems.forEachIndexed { colIndex, item ->
                        BoxTile(
                            item = item,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        if (colIndex == 0 && rowItems.size > 1) {
                            Spacer(modifier = GlanceModifier.width(8.dp))
                        }
                    }
                }
                if (rowIndex == 0 && rows.size > 1) {
                    Spacer(modifier = GlanceModifier.height(8.dp))
                }
            }
        }
    }

    @Composable
    private fun BoxTile(item: WidgetBoxSnapshot, modifier: GlanceModifier) {
        val bg = when (item.stateName) {
            FreshnessState.OVERDUE.name -> GlanceTheme.colors.errorContainer
            FreshnessState.DUE_TODAY.name, FreshnessState.DUE_SOON.name -> GlanceTheme.colors.tertiaryContainer
            else -> GlanceTheme.colors.secondaryContainer
        }
        val fg = when (item.stateName) {
            FreshnessState.OVERDUE.name -> GlanceTheme.colors.onErrorContainer
            FreshnessState.DUE_TODAY.name, FreshnessState.DUE_SOON.name -> GlanceTheme.colors.onTertiaryContainer
            else -> GlanceTheme.colors.onSecondaryContainer
        }
        Box(
            modifier = modifier
                .background(bg)
                .cornerRadius(14.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.name,
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(
                        color = fg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                Text(
                    text = item.shortBadge,
                    style = TextStyle(
                        color = fg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

class BoxesOverviewWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BoxesOverviewWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val app = context.applicationContext as? ScoopLogApplication ?: return
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { app.repository.ensureDefaultBoxes() }
            WidgetSyncManager.syncAll(context)
        }
    }
}
