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
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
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
import com.example.ui.theme.colorSchemeForPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class QuickScoopWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    companion object {
        private val COMPACT = DpSize(120.dp, 110.dp)
        private val WIDE = DpSize(240.dp, 110.dp)
    }

    override val sizeMode = SizeMode.Responsive(setOf(COMPACT, WIDE))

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
                QuickScoopContent(prefs = prefs)
            }
        }
    }

    @Composable
    private fun QuickScoopContent(prefs: Preferences) {
        val size = LocalSize.current
        val isWide = size.width >= 200.dp

        val scooped = prefs[WidgetStateKeys.IS_SCOOPED_TODAY] ?: false
        val boxCount = (prefs[WidgetStateKeys.BOX_COUNT] ?: 4).coerceAtLeast(1)
        val streak = prefs[WidgetStateKeys.STREAK] ?: 0
        val reminderText = prefs[WidgetStateKeys.REMINDER_TEXT] ?: "6:00 PM"
        val snoozedText = prefs[WidgetStateKeys.SNOOZED_TEXT] ?: ""
        val lastScoopTime = prefs[WidgetStateKeys.LAST_SCOOP_TIME] ?: ""
        val snoozeMins = prefs[WidgetStateKeys.DEFAULT_SNOOZE_MINUTES] ?: 30

        val containerColor = if (scooped) {
            GlanceTheme.colors.primaryContainer
        } else {
            GlanceTheme.colors.widgetBackground
        }
        val titleColor = if (scooped) {
            GlanceTheme.colors.onPrimaryContainer
        } else {
            GlanceTheme.colors.onSurface
        }
        val subColor = if (scooped) {
            GlanceTheme.colors.onPrimaryContainer
        } else {
            GlanceTheme.colors.onSurfaceVariant
        }

        val statusLine = when {
            scooped && lastScoopTime.isNotBlank() -> "Scooped at $lastScoopTime"
            scooped -> "All $boxCount fresh today"
            snoozedText.isNotBlank() -> snoozedText
            else -> "Due $reminderText"
        }

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(containerColor)
                .cornerRadius(24.dp)
                .clickable(actionStartActivity<MainActivity>())
                .padding(14.dp)
        ) {
            if (isWide) {
                Row(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = GlanceModifier.defaultWeight(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (scooped) "All Done" else "Scoop All $boxCount",
                            style = TextStyle(
                                color = titleColor,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = statusLine,
                            style = TextStyle(color = subColor, fontSize = 12.sp)
                        )
                        Spacer(modifier = GlanceModifier.height(6.dp))
                        Text(
                            text = "$streak-day streak",
                            style = TextStyle(
                                color = GlanceTheme.colors.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            text = if (scooped) "Again" else "Scoop",
                            onClick = actionRunCallback<ScoopNowWidgetAction>(),
                            colors = ButtonDefaults.buttonColors(
                                backgroundColor = GlanceTheme.colors.primary,
                                contentColor = GlanceTheme.colors.onPrimary
                            )
                        )
                        if (!scooped) {
                            Spacer(modifier = GlanceModifier.height(6.dp))
                            Button(
                                text = "+${snoozeMins}m",
                                onClick = actionRunCallback<SnoozeWidgetAction>(
                                    actionParametersOf(SnoozeWidgetAction.KEY_MINUTES to snoozeMins)
                                ),
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = GlanceTheme.colors.secondaryContainer,
                                    contentColor = GlanceTheme.colors.onSecondaryContainer
                                )
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ScoopLog",
                            style = TextStyle(
                                color = GlanceTheme.colors.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = GlanceModifier.defaultWeight())
                        Text(
                            text = "${streak}d",
                            style = TextStyle(
                                color = subColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Column {
                        Text(
                            text = if (scooped) "Fresh!" else "Scoop $boxCount",
                            style = TextStyle(
                                color = titleColor,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = statusLine,
                            maxLines = 1,
                            style = TextStyle(color = subColor, fontSize = 11.sp)
                        )
                    }
                    Spacer(modifier = GlanceModifier.defaultWeight())
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Button(
                            text = if (scooped) "Done" else "Scoop",
                            onClick = actionRunCallback<ScoopNowWidgetAction>(),
                            modifier = GlanceModifier.defaultWeight(),
                            colors = ButtonDefaults.buttonColors(
                                backgroundColor = GlanceTheme.colors.primary,
                                contentColor = GlanceTheme.colors.onPrimary
                            )
                        )
                        if (!scooped) {
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            Button(
                                text = "+${snoozeMins}m",
                                onClick = actionRunCallback<SnoozeWidgetAction>(
                                    actionParametersOf(SnoozeWidgetAction.KEY_MINUTES to snoozeMins)
                                ),
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = GlanceTheme.colors.secondaryContainer,
                                    contentColor = GlanceTheme.colors.onSecondaryContainer
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

class QuickScoopWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickScoopWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val app = context.applicationContext as? ScoopLogApplication ?: return
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { app.repository.ensureDefaultBoxes() }
            WidgetSyncManager.syncAll(context)
        }
    }
}
