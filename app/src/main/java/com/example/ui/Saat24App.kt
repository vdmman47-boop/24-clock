package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.WorldZone
import com.example.ui.components.AddZoneBottomSheet
import com.example.ui.components.ZoneEditorDialog
import com.example.ui.screens.AlarmsScreen
import com.example.ui.screens.DialStyleScreen
import com.example.ui.screens.MainClockScreen
import com.example.ui.screens.PersianCalendarScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.screens.WorldZonesScreen
import com.example.ui.theme.Saat24Theme
import com.example.widget.WidgetSize

@Composable
fun Saat24App(
    openVoiceRequestId: Int = 0,
    viewModel: ClockViewModel = viewModel(),
    voiceViewModel: VoiceAssistantViewModel = viewModel()
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val calendarNotes by viewModel.calendarNotes.collectAsStateWithLifecycle()
    val ringingLabel by viewModel.ringingAlarmLabel.collectAsStateWithLifecycle()
    val epochMillis by viewModel.currentTimeMillis.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val hourlyChimeExactAllowed by viewModel.hourlyChimeExactAllowed.collectAsStateWithLifecycle()
    val voiceState by voiceViewModel.uiState.collectAsStateWithLifecycle()
    val smartState by voiceViewModel.smartState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showControls by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    var editingZone by remember { mutableStateOf<WorldZone?>(null) }
    var pendingMicAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importCustomPhoto(uri)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Gracefully continue whether granted or denied */ }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingMicAction
        pendingMicAction = null
        if (granted) {
            action?.invoke()
        } else {
            voiceViewModel.onPermissionDenied()
        }
    }

    val ensureMicPermission: (() -> Unit) -> Unit = { onGranted ->
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onGranted()
        } else {
            pendingMicAction = onGranted
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val exportProfileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            voiceViewModel.exportActiveProfile(uri)
        }
    }

    val importProfileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            voiceViewModel.importProfile(uri)
        }
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(prefs.zones) {
        voiceViewModel.updateZones(prefs.zones)
    }

    LaunchedEffect(alarms) {
        voiceViewModel.updateAlarms(alarms)
    }

    LaunchedEffect(openVoiceRequestId) {
        if (openVoiceRequestId > 0) {
            viewModel.selectTab(AppTab.VOICE)
            if (voiceState.assistantEnabled) {
                ensureMicPermission { voiceViewModel.triggerSingleVoiceListen() }
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshExactAlarmStatus()
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }
    LaunchedEffect(Unit) {
        voiceViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = currentTab != AppTab.CLOCK || showControls || prefs.isNightstandMode) {
        when {
            currentTab != AppTab.CLOCK -> viewModel.selectTab(AppTab.CLOCK)
            prefs.isNightstandMode -> viewModel.setNightstandMode(false)
            else -> showControls = false
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Saat24Theme(darkTheme = prefs.isDarkTheme) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 700.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = if (currentTab == AppTab.CLOCK && prefs.isNightstandMode) {
                        androidx.compose.ui.graphics.Color.Black
                    } else {
                        MaterialTheme.colorScheme.background
                    },
                    bottomBar = {
                        if (!useRail) {
                            AnimatedVisibility(
                                visible = currentTab != AppTab.CLOCK || (showControls && !prefs.isNightstandMode),
                                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
                            ) {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                                NavigationBarItem(
                                    selected = currentTab == AppTab.CLOCK,
                                    onClick = { viewModel.selectTab(AppTab.CLOCK) },
                                    icon = {
                                        Icon(
                                            if (currentTab == AppTab.CLOCK) Icons.Rounded.Schedule else Icons.Outlined.Schedule,
                                            contentDescription = "ساعت"
                                        )
                                    },
                                    label = { Text("ساعت") },
                                    modifier = Modifier.testTag("nav_tab_clock")
                                )
                                NavigationBarItem(
                                    selected = currentTab == AppTab.CALENDAR,
                                    onClick = { viewModel.selectTab(AppTab.CALENDAR) },
                                    icon = {
                                        Icon(
                                            if (currentTab == AppTab.CALENDAR) Icons.Rounded.CalendarMonth else Icons.Outlined.CalendarMonth,
                                            contentDescription = "تقویم"
                                        )
                                    },
                                    label = { Text("تقویم") },
                                    modifier = Modifier.testTag("nav_tab_calendar")
                                )
                                NavigationBarItem(
                                    selected = currentTab == AppTab.ZONES,
                                    onClick = { viewModel.selectTab(AppTab.ZONES) },
                                    icon = {
                                        Icon(
                                            if (currentTab == AppTab.ZONES) Icons.Rounded.Public else Icons.Outlined.Public,
                                            contentDescription = "مناطق"
                                        )
                                    },
                                    label = { Text("مناطق") },
                                    modifier = Modifier.testTag("nav_tab_zones")
                                )
                                NavigationBarItem(
                                    selected = currentTab == AppTab.VOICE,
                                    onClick = { viewModel.selectTab(AppTab.VOICE) },
                                    icon = {
                                        Icon(
                                            if (currentTab == AppTab.VOICE) Icons.Rounded.Mic else Icons.Outlined.Mic,
                                            contentDescription = "دستیار"
                                        )
                                    },
                                    label = { Text("دستیار") },
                                    modifier = Modifier.testTag("nav_tab_voice")
                                )
                                NavigationBarItem(
                                    selected = currentTab == AppTab.ALARMS,
                                    onClick = { viewModel.selectTab(AppTab.ALARMS) },
                                    icon = {
                                        Icon(
                                            if (currentTab == AppTab.ALARMS) Icons.Rounded.Alarm else Icons.Outlined.Alarm,
                                            contentDescription = "زنگ"
                                        )
                                    },
                                    label = { Text("زنگ") },
                                    modifier = Modifier.testTag("nav_tab_alarms")
                                )
                                NavigationBarItem(
                                    selected = currentTab == AppTab.STYLE,
                                    onClick = { viewModel.selectTab(AppTab.STYLE) },
                                    icon = {
                                        Icon(
                                            if (currentTab == AppTab.STYLE) Icons.Rounded.Palette else Icons.Outlined.Palette,
                                            contentDescription = "ظاهر"
                                        )
                                    },
                                    label = { Text("ظاهر") },
                                    modifier = Modifier.testTag("nav_tab_style")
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
                            AnimatedVisibility(
                                visible = currentTab != AppTab.CLOCK || (showControls && !prefs.isNightstandMode),
                                enter = fadeIn() + expandHorizontally(),
                                exit = fadeOut() + shrinkHorizontally()
                            ) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                NavigationRailItem(
                                    selected = currentTab == AppTab.CLOCK,
                                    onClick = { viewModel.selectTab(AppTab.CLOCK) },
                                    icon = {
                                        Icon(
                                            if (currentTab == AppTab.CLOCK) Icons.Rounded.Schedule else Icons.Outlined.Schedule,
                                            contentDescription = "ساعت"
                                        )
                                    },
                                    label = { Text("ساعت") }
                                )
                                NavigationRailItem(
                                    selected = currentTab == AppTab.CALENDAR,
                                    onClick = { viewModel.selectTab(AppTab.CALENDAR) },
                                    icon = {
                                        Icon(
                                            if (currentTab == AppTab.CALENDAR) Icons.Rounded.CalendarMonth else Icons.Outlined.CalendarMonth,
                                            contentDescription = "تقویم"
                                        )
                                    },
                                    label = { Text("تقویم") }
                                )
                                NavigationRailItem(
                                    selected = currentTab == AppTab.ZONES,
                                    onClick = { viewModel.selectTab(AppTab.ZONES) },
                                    icon = {
                                        Icon(
                                            if (currentTab == AppTab.ZONES) Icons.Rounded.Public else Icons.Outlined.Public,
                                            contentDescription = "مناطق"
                                        )
                                    },
                                    label = { Text("مناطق") }
                                )
                                NavigationRailItem(
                                    selected = currentTab == AppTab.VOICE,
                                    onClick = { viewModel.selectTab(AppTab.VOICE) },
                                    icon = {
                                        Icon(
                                            if (currentTab == AppTab.VOICE) Icons.Rounded.Mic else Icons.Outlined.Mic,
                                            contentDescription = "دستیار"
                                        )
                                    },
                                    label = { Text("دستیار") }
                                )
                                NavigationRailItem(
                                    selected = currentTab == AppTab.ALARMS,
                                    onClick = { viewModel.selectTab(AppTab.ALARMS) },
                                    icon = {
                                        Icon(
                                            if (currentTab == AppTab.ALARMS) Icons.Rounded.Alarm else Icons.Outlined.Alarm,
                                            contentDescription = "زنگ"
                                        )
                                    },
                                    label = { Text("زنگ") }
                                )
                                NavigationRailItem(
                                    selected = currentTab == AppTab.STYLE,
                                    onClick = { viewModel.selectTab(AppTab.STYLE) },
                                    icon = {
                                        Icon(
                                            if (currentTab == AppTab.STYLE) Icons.Rounded.Palette else Icons.Outlined.Palette,
                                            contentDescription = "ظاهر"
                                        )
                                    },
                                    label = { Text("ظاهر") }
                                )
                            }
                            }
                        }

                        when (currentTab) {
                            AppTab.CLOCK -> MainClockScreen(
                                epochMillis = epochMillis,
                                preferences = prefs,
                                alarms = alarms,
                                ringingAlarmLabel = ringingLabel,
                                controlsVisible = showControls && !prefs.isNightstandMode,
                                onToggleControls = {
                                    if (prefs.isNightstandMode) {
                                        viewModel.setNightstandMode(false)
                                    } else {
                                        showControls = !showControls
                                    }
                                },
                                onToggleTheme = { viewModel.setDarkTheme(!prefs.isDarkTheme) },
                                onToggle12HourMode = { viewModel.toggle12HourMode() },
                                onToggleReverseHands = { viewModel.toggleReverseHands() },
                                onToggleHourlyChime = { viewModel.toggleHourlyChime() },
                                onToggleNightstandMode = { viewModel.toggleNightstandMode() },
                                onToggleZoneVisibility = { viewModel.toggleZoneVisibility(it.id) },
                                onAddZoneClick = { showAddSheet = true },
                                onOpenAlarmsTab = { viewModel.selectTab(AppTab.ALARMS) },
                                onDismissRingingAlarm = { viewModel.dismissRingingAlarm() },
                                onOpenStyleTab = { viewModel.selectTab(AppTab.STYLE) },
                                onPinWidgetClick = { viewModel.requestPinWidget() },
                                 onToggleForexHalos = { viewModel.toggleShowForexHalos() },
                                onVoiceAssistantClick = {
                                    if (voiceState.assistantEnabled) {
                                        ensureMicPermission { voiceViewModel.triggerSingleVoiceListen() }
                                    } else {
                                        viewModel.selectTab(AppTab.VOICE)
                                    }
                                },
                                onOpenVoiceTab = { viewModel.selectTab(AppTab.VOICE) },
                                isAssistantEnabled = voiceState.assistantEnabled,
                                isVoiceListening = voiceState.isListening,
                                isVoiceSpeaking = voiceState.isSpeakingTime,
                                modifier = Modifier.weight(1f)
                            )

                            AppTab.CALENDAR -> PersianCalendarScreen(
                                epochMillis = epochMillis,
                                isDarkTheme = prefs.isDarkTheme,
                                usePersianDigits = prefs.showPersianDigits,
                                notes = calendarNotes,
                                onAddNote = { y, m, d, text -> viewModel.addCalendarNote(y, m, d, text) },
                                onDeleteNote = { id -> viewModel.deleteCalendarNote(id) },
                                modifier = Modifier.weight(1f)
                            )

                            AppTab.ZONES -> WorldZonesScreen(
                                epochMillis = epochMillis,
                                preferences = prefs,
                                onAddZoneClick = { showAddSheet = true },
                                onToggleZoneVisibility = { viewModel.toggleZoneVisibility(it.id) },
                                onEditZone = { editingZone = it },
                                onDeleteZone = { viewModel.removeZone(it.id) },
                                modifier = Modifier.weight(1f)
                            )

                            AppTab.VOICE -> VoiceAssistantScreen(
                                uiState = voiceState,
                                smartState = smartState,
                                epochMillis = epochMillis,
                                usePersianDigits = prefs.showPersianDigits,
                                hourlyChimeEnabled = prefs.hourlyChimeEnabled,
                                hourlyChimeStyle = prefs.hourlyChimeStyle,
                                hourlyChimeVolume = prefs.hourlyChimeVolume,
                                hourlyChimeExactAllowed = hourlyChimeExactAllowed,
                                onToggleHourlyChime = { viewModel.toggleHourlyChime() },
                                onSelectHourlyChimeStyle = { viewModel.setHourlyChimeStyle(it) },
                                onHourlyChimeVolumeChange = { viewModel.setHourlyChimeVolume(it) },
                                onPreviewHourlyChime = { viewModel.previewHourlyChime() },
                                onAssistantVolumeChange = { voiceViewModel.setAssistantVolume(it) },
                                onPinVoiceWidgetClick = { viewModel.requestPinWidget(WidgetSize.VOICE_MIC) },
                                onRequestExactAlarmRefresh = { viewModel.refreshExactAlarmStatus() },
                                onToggleAssistantEnabled = { voiceViewModel.setAssistantEnabled(it) },
                                onToggleSmartQueries = { voiceViewModel.setSmartQueriesEnabled(it) },
                                onToggleSmartAi = { voiceViewModel.setSmartAiEnabled(it) },
                                onToggleAutoSpeakAi = { voiceViewModel.setAutoSpeakAiReplies(it) },
                                onSelectAiPersona = { voiceViewModel.selectAiPersona(it) },
                                onPreviewAiPersona = { voiceViewModel.previewAiPersona(it) },
                                onAskSmartAssistant = { voiceViewModel.askSmartAssistant(it) },
                                onSpeakAiMessage = { id, text -> voiceViewModel.speakAiMessage(id, text) },
                                onStopAiSpeech = { voiceViewModel.stopAiSpeech() },
                                onClearAiChat = { voiceViewModel.clearAiChat() },
                                onDownloadAiVoicePack = { voiceViewModel.downloadAiVoicePack(it) },
                                onCancelVoicePackDownload = { voiceViewModel.cancelVoicePackDownload() },
                                onSpeakCurrentTime = { voiceViewModel.speakCurrentTimeNow() },
                                onSpeakDate = { voiceViewModel.speakDateNow() },
                                onSpeakMarketStatus = { voiceViewModel.speakMarketStatusNow() },
                                onStartVoiceQuery = { voiceViewModel.triggerSingleVoiceListen() },
                                onToggleWakeWord = { voiceViewModel.setWakeWordEnabled(it) },
                                onToggleSpeakOnHour = { voiceViewModel.setSpeakOnHourEnabled(it) },
                                onSelectProfile = { voiceViewModel.selectProfile(it) },
                                onCreateProfile = { voiceViewModel.createProfile(it) },
                                onRenameProfile = { id, name -> voiceViewModel.renameProfile(id, name) },
                                onDeleteProfile = { voiceViewModel.deleteProfile(it) },
                                onExportProfile = {
                                    val activeName = voiceState.profiles
                                        .firstOrNull { it.id == voiceState.activeProfileId }
                                        ?.name?.replace(Regex("\\s+"), "_") ?: "voice"
                                    exportProfileLauncher.launch("saat24_voice_${activeName}.zip")
                                },
                                onImportProfile = {
                                    importProfileLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                                },
                                onStartRecording = { voiceViewModel.startRecordingClip(it) },
                                onStopRecording = { voiceViewModel.stopRecordingClip(it) },
                                onPlayClip = { voiceViewModel.playClip(it) },
                                onDeleteClip = { voiceViewModel.deleteClip(it) },
                                onEnsureMicPermission = ensureMicPermission,
                                modifier = Modifier.weight(1f)
                            )

                            AppTab.ALARMS -> AlarmsScreen(
                                alarms = alarms,
                                ringingLabel = ringingLabel,
                                usePersianDigits = prefs.showPersianDigits,
                                is12HourMode = prefs.is12HourMode,
                                voiceAssistantEnabled = voiceState.assistantEnabled,
                                activeVoiceProfileName = voiceState.profiles
                                    .firstOrNull { it.id == voiceState.activeProfileId }?.name ?: "خودم",
                                onSaveAlarm = { viewModel.saveAlarm(it) },
                                onToggleAlarm = { id, enabled -> viewModel.toggleAlarm(id, enabled) },
                                onDeleteAlarm = { viewModel.deleteAlarm(it) },
                                onDismissRinging = { viewModel.dismissRingingAlarm() },
                                onRequestNotificationPermission = requestNotificationPermission,
                                modifier = Modifier.weight(1f)
                            )

                            AppTab.STYLE -> DialStyleScreen(
                                epochMillis = epochMillis,
                                preferences = prefs,
                                onSelectBackground = { viewModel.setBackground(it) },
                                onPickPhoto = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onRemovePhoto = { viewModel.removeCustomPhoto() },
                                onDarkThemeChange = { viewModel.setDarkTheme(it) },
                                on12HourModeChange = { viewModel.set12HourMode(it) },
                                onReverseHandsChange = { viewModel.setReverseHands(it) },
                                onBezelColorChange = { viewModel.setBezelColor(it) },
                                onShowSunArcChange = { viewModel.setShowSunArc(it) },
                                onHourlyChimeChange = { viewModel.setHourlyChimeEnabled(it) },
                                onHourlyChimeStyleChange = { viewModel.setHourlyChimeStyle(it) },
                                onHourlyChimeVolumeChange = { viewModel.setHourlyChimeVolume(it) },
                                onPreviewHourlyChime = { viewModel.previewHourlyChime() },
                                onMarketAlertsChange = { enabled ->
                                    if (enabled) requestNotificationPermission()
                                    viewModel.setMarketAlertsEnabled(enabled)
                                },
                                onQuietHoursEnabledChange = { viewModel.setQuietHoursEnabled(it) },
                                onQuietStartHourChange = { viewModel.setQuietStartHour(it) },
                                onQuietEndHourChange = { viewModel.setQuietEndHour(it) },
                                onNightstandModeChange = { viewModel.setNightstandMode(it) },
                                onWidgetGlassChange = { viewModel.setWidgetGlassBackground(it) },
                                onPersianDigitsChange = { viewModel.setShowPersianDigits(it) },
                                onMinuteTicksChange = { viewModel.setShowMinuteTicks(it) },
                                onPinWidgetClick = { size -> viewModel.requestPinWidget(size) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (showAddSheet) {
                    AddZoneBottomSheet(
                        epochMillis = epochMillis,
                        usePersianDigits = prefs.showPersianDigits,
                        existingTimeZoneIds = prefs.zones.map { it.timeZoneId }.toSet(),
                        onDismiss = { showAddSheet = false },
                        onSelectCity = { city, chosenColor ->
                            viewModel.addZoneFromPreset(city, chosenColor)
                            showAddSheet = false
                        }
                    )
                }

                editingZone?.let { zone ->
                    ZoneEditorDialog(
                        zone = zone,
                        onDismiss = { editingZone = null },
                        onSave = { name, code, color ->
                            viewModel.updateZone(zone.id, name, code, color)
                            editingZone = null
                        },
                        onDelete = {
                            viewModel.removeZone(zone.id)
                            editingZone = null
                        }
                    )
                }
            }
        }
    }
}
