package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.HistoryEntry
import com.example.data.model.LitterBox
import com.example.data.model.LogSource
import com.example.notifications.ReminderScheduler
import com.example.drawer.OverlayHost
import com.example.ui.KeithPages
import com.example.ui.MainViewModel
import com.example.ui.UiEvent
import com.example.ui.components.AddPastLogSheet
import com.example.ui.components.DeepCleanSheet
import com.example.ui.components.EditBoxSheet
import com.example.ui.components.EditHistoryEntrySheet
import com.example.ui.components.ReminderTimePickerDialog
import com.example.ui.components.ScoopNoteSheet
import com.example.ui.screens.ComingSoonScreen
import com.example.ui.screens.GarbageDayScreen
import com.example.ui.screens.HistorySheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.ScoopLogTheme
import com.example.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as ScoopLogApplication
        OverlayHost.start(this)
        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(app.repository))
            ScoopLogApp(
                viewModel = viewModel,
                openDrawerSettings = intent?.getBooleanExtra(EXTRA_OPEN_DRAWER_SETTINGS, false) == true
            )
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_DRAWER_SETTINGS, false)) {
            recreate()
        }
    }

    override fun onResume() {
        super.onResume()
        OverlayHost.start(this)
    }

    companion object {
        const val EXTRA_OPEN_DRAWER_SETTINGS = "open_drawer_settings"
    }
}

@Composable
private fun ScoopLogApp(
    viewModel: MainViewModel,
    openDrawerSettings: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val pagerState = rememberPagerState(
        initialPage = if (openDrawerSettings) KeithPages.COMING_SOON else KeithPages.SCOOPLOG,
        pageCount = { KeithPages.COUNT }
    )
    var showSettings by remember { mutableStateOf(false) }
    var settingsReturnPage by remember { mutableStateOf(KeithPages.SCOOPLOG) }

    val preferences by viewModel.preferencesState.collectAsStateWithLifecycle()
    val dashboard by viewModel.dashboardState.collectAsStateWithLifecycle()
    val garbageDay by viewModel.garbageDayState.collectAsStateWithLifecycle()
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
                snackbarHostState.showSnackbar("Alerts enabled")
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
    var showDeepCleanSheet by remember { mutableStateOf(false) }
    var deepCleanInitialBox by remember { mutableStateOf<LitterBox?>(null) }
    var editBoxTarget by remember { mutableStateOf<Pair<Boolean, LitterBox?>>(false to null) }
    var editHistoryTarget by remember { mutableStateOf<HistoryEntry?>(null) }
    var showAddPastLogSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }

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
                        if (isDelete) viewModel.restoreCleanEntry(event.logs)
                        else viewModel.undoDeepClean(event.logs)
                    }
                }
                is UiEvent.ShowGarbageUndo -> {
                    val res = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = context.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.undoGarbageOut()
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
        BackHandler(enabled = showSettings) {
            showSettings = false
        }

        BackHandler(enabled = showHistorySheet && !showSettings) {
            showHistorySheet = false
        }

        LaunchedEffect(openDrawerSettings) {
            pagerState.scrollToPage(
                if (openDrawerSettings) KeithPages.COMING_SOON else KeithPages.SCOOPLOG
            )
        }

        var settingsWasOpen by remember { mutableStateOf(false) }
        LaunchedEffect(showSettings) {
            if (showSettings) {
                settingsWasOpen = true
            } else if (settingsWasOpen) {
                pagerState.scrollToPage(settingsReturnPage)
                settingsWasOpen = false
            }
        }

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            if (showSettings) {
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
                        exportLauncher.launch("keith-backup-${DateUtils.todayIso()}.json")
                    },
                    onImportBackup = {
                        importLauncher.launch(arrayOf("application/json", "text/plain"))
                    },
                    onShowMessage = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                    onClose = { showSettings = false },
                    modifier = Modifier.padding(innerPadding)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(KeithPages.COUNT) { index ->
                                    val selected = pagerState.currentPage == index
                                    Box(
                                        modifier = Modifier
                                            .size(if (selected) 9.dp else 7.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outlineVariant
                                            )
                                    )
                                }
                            }
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("keith_pager")
                    ) { page ->
                        when (page) {
                            KeithPages.COMING_SOON -> ComingSoonScreen(
                                onOpenSettings = {
                                    settingsReturnPage = pagerState.currentPage
                                    showSettings = true
                                }
                            )
                            KeithPages.SCOOPLOG -> {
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
                                        onCleanBox = {
                                            deepCleanInitialBox = it
                                            showDeepCleanSheet = true
                                        },
                                        onEditBox = { editBoxTarget = true to it },
                                        onOpenHistory = { showHistorySheet = true },
                                        onOpenSettings = {
                                            settingsReturnPage = pagerState.currentPage
                                            showSettings = true
                                        }
                                    )
                                }
                            }
                            else -> GarbageDayScreen(
                                status = garbageDay,
                                hasNotificationPermission = hasNotifPermission,
                                bannerDismissed = preferences.onboardingBannerDismissed,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onDismissBanner = { viewModel.dismissBanner() },
                                onMarkGarbageOut = { viewModel.markGarbageOut() },
                                onOpenSettings = {
                                    settingsReturnPage = pagerState.currentPage
                                    showSettings = true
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
                onConfirm = { note, dateIso, ts ->
                    showScoopNoteSheet = false
                    viewModel.scoopAll(note = note, timestampMillis = ts, dateIso = dateIso)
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

        if (showDeepCleanSheet) {
            DeepCleanSheet(
                boxes = boxes,
                initialBox = deepCleanInitialBox,
                onDismiss = {
                    showDeepCleanSheet = false
                    deepCleanInitialBox = null
                },
                onConfirm = { selected ->
                    showDeepCleanSheet = false
                    deepCleanInitialBox = null
                    viewModel.cleanBoxes(selected)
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
                        is HistoryEntry.DeepClean -> viewModel.updateCleanEntry(entry.logs, newNote)
                    }
                },
                onDelete = {
                    editHistoryTarget = null
                    when (entry) {
                        is HistoryEntry.Scoop -> viewModel.deleteScoopEntry(entry.log)
                        is HistoryEntry.DeepClean -> viewModel.deleteCleanEntry(entry.logs)
                    }
                }
            )
        }

        if (showHistorySheet) {
            HistorySheet(
                entries = historyEntries,
                boxes = boxes,
                filter = historyFilter,
                selectedBoxId = selectedBoxFilterId,
                searchQuery = searchQuery,
                onFilterChange = { viewModel.historyFilter.value = it },
                onBoxFilterChange = { viewModel.selectedBoxFilterId.value = it },
                onSearchChange = { viewModel.searchQuery.value = it },
                onEntryClick = { editHistoryTarget = it },
                onAddPastLog = { showAddPastLogSheet = true },
                onDismiss = { showHistorySheet = false }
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
