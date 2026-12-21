package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.HistoryEntry
import com.example.data.model.LitterBox
import com.example.data.model.LogSource
import com.example.notifications.ReminderScheduler
import com.example.ui.MainViewModel
import com.example.ui.UiEvent
import com.example.ui.components.AddPastLogSheet
import com.example.ui.components.CleanBoxSheet
import com.example.ui.components.EditBoxSheet
import com.example.ui.components.EditHistoryEntrySheet
import com.example.ui.components.ReminderTimePickerDialog
import com.example.ui.components.ScoopNoteSheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.ScoopLogTheme
import com.example.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object Routes {
    const val TODAY = "today"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
}

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val DESTINATIONS = listOf(
    NavDestination(Routes.TODAY, R.string.nav_today, Icons.Rounded.Today, Icons.Outlined.Today),
    NavDestination(Routes.HISTORY, R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History),
    NavDestination(Routes.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as ScoopLogApplication
        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(app.repository))
            ScoopLogApp(viewModel = viewModel)
        }
    }
}

@Composable
private fun ScoopLogApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val preferences by viewModel.preferencesState.collectAsStateWithLifecycle()
    val dashboard by viewModel.dashboardState.collectAsStateWithLifecycle()
    val boxes by viewModel.boxesState.collectAsStateWithLifecycle()
    val historyEntries by viewModel.filteredHistory.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val selectedBoxFilterId by viewModel.selectedBoxFilterId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    var hasNotifPermission by remember {
        mutableStateOf(ReminderScheduler.hasNotificationPermission(context))
    }
    var canScheduleExactAlarms by remember {
        mutableStateOf(ReminderScheduler.canScheduleExactAlarms(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = ReminderScheduler.hasNotificationPermission(context)
                val exactNow = ReminderScheduler.canScheduleExactAlarms(context)
                if (exactNow && !canScheduleExactAlarms) {
                    viewModel.rescheduleReminders()
                }
                canScheduleExactAlarms = exactNow
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || ReminderScheduler.hasNotificationPermission(context)
        if (granted) {
            scope.launch {
                snackbarHostState.showSnackbar("Daily scoop alerts enabled")
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = viewModel.exportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar("Backup exported to device")
                }.onFailure {
                    snackbarHostState.showSnackbar("Export failed")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (text != null) {
                    viewModel.importBackupJson(text)
                } else {
                    snackbarHostState.showSnackbar("Could not open backup file")
                }
            }
        }
    }

    // Active modal sheet / dialog state
    var showScoopNoteSheet by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var cleanTargetBox by remember { mutableStateOf<LitterBox?>(null) }
    var editBoxTarget by remember { mutableStateOf<Pair<Boolean, LitterBox?>>(false to null) }
    var editHistoryTarget by remember { mutableStateOf<HistoryEntry?>(null) }
    var showAddPastLogSheet by remember { mutableStateOf(false) }

    // Undo / toast events
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is UiEvent.ShowScoopUndo -> {
                    val isDelete = event.message.contains("deleted", ignoreCase = true)
                    val res = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = context.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        if (isDelete) viewModel.restoreScoopEntry(event.log)
                        else viewModel.undoScoop(event.log)
                    }
                }
                is UiEvent.ShowCleanUndo -> {
                    val isDelete = event.message.contains("deleted", ignoreCase = true)
                    val res = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = context.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        if (isDelete) viewModel.restoreCleanEntry(event.log)
                        else viewModel.undoDeepClean(event.log)
                    }
                }
            }
        }
    }

    ScoopLogTheme(
        palette = preferences.selectedPalette,
        dynamicColor = preferences.dynamicColorEnabled,
        themeMode = preferences.themeMode
    ) {
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: Routes.TODAY

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            DESTINATIONS.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(dest.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            DESTINATIONS.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(dest.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag("rail_${dest.route}")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Routes.TODAY,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(Routes.TODAY) {
                            val summary = dashboard
                            if (summary == null) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            } else {
                                TodayScreen(
                                    summary = summary,
                                    hasNotificationPermission = hasNotifPermission,
                                    onRequestNotificationPermission = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    },
                                    onDismissBanner = { viewModel.dismissBanner() },
                                    onQuickScoop = { viewModel.scoopAll() },
                                    onOpenScoopNote = { showScoopNoteSheet = true },
                                    onCancelSnooze = { viewModel.cancelSnooze() },
                                    onOpenTimePicker = { showTimePicker = true },
                                    onCleanBox = { cleanTargetBox = it },
                                    onEditBox = { editBoxTarget = true to it }
                                )
                            }
                        }

                        composable(Routes.HISTORY) {
                            HistoryScreen(
                                entries = historyEntries,
                                boxes = boxes,
                                filter = historyFilter,
                                selectedBoxId = selectedBoxFilterId,
                                searchQuery = searchQuery,
                                currentStreak = dashboard?.currentStreak ?: 0,
                                monthScoopCount = dashboard?.monthScoopCount ?: 0,
                                onFilterChange = { viewModel.historyFilter.value = it },
                                onBoxFilterChange = { viewModel.selectedBoxFilterId.value = it },
                                onSearchChange = { viewModel.searchQuery.value = it },
                                onEntryClick = { editHistoryTarget = it },
                                onAddPastLog = { showAddPastLogSheet = true }
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                preferences = preferences,
                                boxes = boxes,
                                hasNotificationPermission = hasNotifPermission,
                                canScheduleExactAlarms = canScheduleExactAlarms,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onOpenExactAlarmSettings = {
                                    runCatching {
                                        context.startActivity(
                                            ReminderScheduler.createExactAlarmSettingsIntent(context)
                                        )
                                    }
                                },
                                onToggleDynamicColor = { viewModel.setDynamicColor(it) },
                                onSelectPalette = { viewModel.setPalette(it) },
                                onSelectThemeMode = { viewModel.setThemeMode(it) },
                                onToggleDailyReminder = { enabled ->
                                    viewModel.setDailyReminder(
                                        enabled,
                                        preferences.dailyReminderHour,
                                        preferences.dailyReminderMinute
                                    )
                                },
                                onOpenTimePicker = { showTimePicker = true },
                                onSelectDeepCleanHour = { viewModel.setDeepCleanReminderHour(it) },
                                onEditBox = { editBoxTarget = true to it },
                                onAddBox = { editBoxTarget = true to null },
                                onExportBackup = {
                                    exportLauncher.launch("scooplog-backup-${DateUtils.todayIso()}.json")
                                },
                                onImportBackup = {
                                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                                },
                                onShowMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }
                    }
                }
            }
        }

        // Modal Sheets & Dialogs
        if (showScoopNoteSheet) {
            ScoopNoteSheet(
                boxCount = boxes.size.coerceAtLeast(1),
                onDismiss = { showScoopNoteSheet = false },
                onConfirm = { note, tags, dateIso, ts ->
                    showScoopNoteSheet = false
                    viewModel.scoopAll(note = note, tags = tags, timestampMillis = ts, dateIso = dateIso)
                }
            )
        }

        if (showTimePicker) {
            ReminderTimePickerDialog(
                initialHour = preferences.dailyReminderHour,
                initialMinute = preferences.dailyReminderMinute,
                onDismiss = { showTimePicker = false },
                onConfirm = { hour, minute ->
                    showTimePicker = false
                    viewModel.setDailyReminder(true, hour, minute)
                    scope.launch {
                        snackbarHostState.showSnackbar("Daily alert set for ${DateUtils.formatTime(hour, minute)}")
                    }
                }
            )
        }

        cleanTargetBox?.let { target ->
            CleanBoxSheet(
                box = target,
                onDismiss = { cleanTargetBox = null },
                onConfirm = { note, tags, dateIso, ts ->
                    cleanTargetBox = null
                    viewModel.cleanBox(box = target, note = note, tags = tags, timestampMillis = ts, dateIso = dateIso)
                }
            )
        }

        if (editBoxTarget.first) {
            EditBoxSheet(
                box = editBoxTarget.second,
                canDelete = boxes.size > 1,
                onDismiss = { editBoxTarget = false to null },
                onSave = { updated ->
                    editBoxTarget = false to null
                    viewModel.saveBox(updated)
                },
                onDelete = { toDelete ->
                    editBoxTarget = false to null
                    viewModel.deleteBox(toDelete)
                }
            )
        }

        editHistoryTarget?.let { entry ->
            EditHistoryEntrySheet(
                entry = entry,
                onDismiss = { editHistoryTarget = null },
                onSaveNote = { newNote ->
                    editHistoryTarget = null
                    when (entry) {
                        is HistoryEntry.Scoop -> viewModel.updateScoopEntry(entry.log.copy(note = newNote))
                        is HistoryEntry.DeepClean -> viewModel.updateCleanEntry(entry.log.copy(note = newNote))
                    }
                },
                onDelete = {
                    editHistoryTarget = null
                    when (entry) {
                        is HistoryEntry.Scoop -> viewModel.deleteScoopEntry(entry.log)
                        is HistoryEntry.DeepClean -> viewModel.deleteCleanEntry(entry.log)
                    }
                }
            )
        }

        if (showAddPastLogSheet) {
            AddPastLogSheet(
                boxes = boxes,
                onDismiss = { showAddPastLogSheet = false },
                onAddScoop = { dateIso, note ->
                    showAddPastLogSheet = false
                    viewModel.scoopAll(
                        note = note,
                        timestampMillis = DateUtils.isoToEpochMillis(dateIso, 18, 0),
                        dateIso = dateIso,
                        source = LogSource.MANUAL
                    )
                },
                onAddClean = { box, dateIso, note ->
                    showAddPastLogSheet = false
                    viewModel.cleanBox(
                        box = box,
                        note = note,
                        timestampMillis = DateUtils.isoToEpochMillis(dateIso, 11, 0),
                        dateIso = dateIso,
                        source = LogSource.MANUAL
                    )
                }
            )
        }
    }
}
