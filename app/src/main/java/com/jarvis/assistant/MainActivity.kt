package com.jarvis.assistant

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvis.assistant.data.JarvisStrings
import com.jarvis.assistant.service.FloatingOrbService
import com.jarvis.assistant.service.JarvisAccessibilityService
import com.jarvis.assistant.service.JarvisNotificationListenerService
import com.jarvis.assistant.service.JarvisTileService
import com.jarvis.assistant.ui.home.HomeScreen
import com.jarvis.assistant.ui.settings.SettingsRoute
import com.jarvis.assistant.ui.settings.SettingsScreen
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.workspace.AlertsScreen
import com.jarvis.assistant.ui.workspace.AutomationScreen
import com.jarvis.assistant.ui.workspace.CalendarScreen
import com.jarvis.assistant.ui.workspace.HistoryScreen
import com.jarvis.assistant.ui.workspace.IntelligenceScreen
import com.jarvis.assistant.ui.workspace.NotesScreen
import com.jarvis.assistant.ui.workspace.RoutinesScreen
import com.jarvis.assistant.ui.workspace.SecurityAndCleanupScreen
import com.jarvis.assistant.service.SecurityNotifications
import com.jarvis.assistant.service.WeeklySecurityScheduler

private enum class AppScreen {
    HOME, SETTINGS, AUTOMATION, ROUTINES, CALENDAR, NOTES, ALERTS, HISTORY, INTELLIGENCE, SECURITY
}

class MainActivity : ComponentActivity() {

    private var pendingStartSession = mutableStateOf(false)
    private var pendingOpenSecurity = mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(JarvisTileService.EXTRA_START_SESSION, false)) {
            pendingStartSession.value = true
        }
        if (intent.getBooleanExtra(SecurityNotifications.EXTRA_OPEN_SECURITY, false)) {
            pendingOpenSecurity.value = true
        }
    }

    @SuppressLint("BatteryLife")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent?.getBooleanExtra(JarvisTileService.EXTRA_START_SESSION, false) == true) {
            pendingStartSession.value = true
        }
        if (intent?.getBooleanExtra(SecurityNotifications.EXTRA_OPEN_SECURITY, false) == true) {
            pendingOpenSecurity.value = true
        }

        val controller = (application as JarvisApplication).controller
        WeeklySecurityScheduler.sync(this, controller.prefs.weeklySecurityCheckEnabled.value)

        setContent {
            val darkTheme by controller.prefs.darkTheme.collectAsStateWithLifecycle()
            val uiLanguage by controller.prefs.uiLanguage.collectAsStateWithLifecycle()
            val replyLanguage by controller.prefs.language.collectAsStateWithLifecycle()
            val userName by controller.prefs.userName.collectAsStateWithLifecycle()
            val orbState by controller.orbState.collectAsStateWithLifecycle()
            val audioLevel by controller.audioLevel.collectAsStateWithLifecycle()
            val hasApiKey by controller.prefs.hasApiKey.collectAsStateWithLifecycle()
            val maskedApiKey by controller.prefs.maskedApiKey.collectAsStateWithLifecycle()
            val voiceName by controller.prefs.voiceName.collectAsStateWithLifecycle()
            val wakeWordEnabled by controller.prefs.wakeWordEnabled.collectAsStateWithLifecycle()
            val bootAutoStart by controller.prefs.bootAutoStart.collectAsStateWithLifecycle()
            val customBlocked by controller.prefs.customBlockedPackages.collectAsStateWithLifecycle()
            val busyMode by controller.prefs.busyModeEnabled.collectAsStateWithLifecycle()
            val busyCallAction by controller.prefs.busyCallAction.collectAsStateWithLifecycle()
            val busyCallMessage by controller.prefs.busyCallMessage.collectAsStateWithLifecycle()
            val autoReplyEnabled by controller.prefs.autoReplyEnabled.collectAsStateWithLifecycle()
            val autoReplyAiMode by controller.prefs.autoReplyAiMode.collectAsStateWithLifecycle()
            val skipGroupChats by controller.prefs.skipGroupChats.collectAsStateWithLifecycle()
            val autoReplyApps by controller.prefs.autoReplyApps.collectAsStateWithLifecycle()
            val autoReplyTemplate by controller.prefs.autoReplyTemplate.collectAsStateWithLifecycle()
            val excludedContacts by controller.prefs.excludedContacts.collectAsStateWithLifecycle()
            val taskStatus by controller.taskStatus.collectAsStateWithLifecycle()
            val transientError by controller.transientError.collectAsStateWithLifecycle()
            val notes by controller.localStore.notes.collectAsStateWithLifecycle()
            val routines by controller.localStore.routines.collectAsStateWithLifecycle()
            val smsTemplates by controller.localStore.smsTemplates.collectAsStateWithLifecycle()
            val automationEvents by controller.localStore.automationEvents.collectAsStateWithLifecycle()
            val schedules by controller.localStore.schedules.collectAsStateWithLifecycle()
            val vipContacts by controller.prefs.vipContacts.collectAsStateWithLifecycle()
            val allowRepeatCalls by controller.prefs.allowRepeatCalls.collectAsStateWithLifecycle()
            val announceNotifications by controller.prefs.announceNotifications.collectAsStateWithLifecycle()
            val floatingOrbEnabled by controller.prefs.floatingOrbEnabled.collectAsStateWithLifecycle()
            val defaultCity by controller.prefs.defaultCity.collectAsStateWithLifecycle()
            val githubRepo by controller.prefs.githubRepo.collectAsStateWithLifecycle()
            val screenVisionEnabled by controller.prefs.screenVisionEnabled.collectAsStateWithLifecycle()
            val keepReplyingContacts by controller.prefs.keepReplyingContacts.collectAsStateWithLifecycle()
            val keepReplyingNote by controller.prefs.keepReplyingNote.collectAsStateWithLifecycle()
            val replyStyle by controller.prefs.replyStyle.collectAsStateWithLifecycle()
            val wakeSensitivity by controller.prefs.wakeSensitivity.collectAsStateWithLifecycle()
            val batterySaverMode by controller.prefs.batterySaverMode.collectAsStateWithLifecycle()
            val conversationHistoryEnabled by controller.prefs.conversationHistoryEnabled.collectAsStateWithLifecycle()
            val apiCallsToday by controller.prefs.apiCallsToday.collectAsStateWithLifecycle()
            val apiCallsTotal by controller.prefs.apiCallsTotal.collectAsStateWithLifecycle()
            val hasVtKey by controller.prefs.hasVirusTotalKey.collectAsStateWithLifecycle()
            val maskedVtKey by controller.prefs.maskedVirusTotalKey.collectAsStateWithLifecycle()
            val newAppAlertEnabled by controller.prefs.newAppAlertEnabled.collectAsStateWithLifecycle()
            val weeklySecurityCheckEnabled by controller.prefs.weeklySecurityCheckEnabled.collectAsStateWithLifecycle()
            val lastSecurityCheckMs by controller.prefs.lastSecurityCheckMs.collectAsStateWithLifecycle()
            val autoCallAnswerEnabled by controller.prefs.autoCallAnswerEnabled.collectAsStateWithLifecycle()
            val allowedAutoContacts by controller.prefs.allowedAutoContacts.collectAsStateWithLifecycle()
            val callAudioProbeStatus by controller.prefs.callAudioProbeStatus.collectAsStateWithLifecycle()
            val callAudioProbeNote by controller.prefs.callAudioProbeNote.collectAsStateWithLifecycle()
            val dictationEnabled by controller.prefs.dictationEnabled.collectAsStateWithLifecycle()
            val dictationSourceLang by controller.prefs.dictationSourceLang.collectAsStateWithLifecycle()
            val dictationTargetLang by controller.prefs.dictationTargetLang.collectAsStateWithLifecycle()
            val dictationCustomLang by controller.prefs.dictationCustomLang.collectAsStateWithLifecycle()
            val dictationSmartCorrect by controller.prefs.dictationSmartCorrect.collectAsStateWithLifecycle()
            val dictationTone by controller.prefs.dictationTone.collectAsStateWithLifecycle()
            val dictationClipboardFallback by controller.prefs.dictationClipboardFallback.collectAsStateWithLifecycle()
            val todos by controller.tasksChatStore.todos.collectAsStateWithLifecycle()
            val shopping by controller.tasksChatStore.shopping.collectAsStateWithLifecycle()
            val chatHistory by controller.tasksChatStore.chatHistory.collectAsStateWithLifecycle()
            val memories by controller.proStore.memories.collectAsStateWithLifecycle()
            val reminders by controller.proStore.reminders.collectAsStateWithLifecycle()
            val triggers by controller.proStore.triggers.collectAsStateWithLifecycle()
            val alerts by JarvisNotificationListenerService.notificationsFlow.collectAsStateWithLifecycle()
            val logs by controller.actionLogs.collectAsStateWithLifecycle()

            val copy = remember(uiLanguage) { JarvisStrings.forLang(uiLanguage) }
            val startFromExternal by pendingStartSession
            val openSecurityExternal by pendingOpenSecurity

            var screen by remember { mutableStateOf(AppScreen.HOME) }
            var settingsStartRoute by remember { mutableStateOf(SettingsRoute.MAIN) }
            var showBatteryPrompt by remember { mutableStateOf(false) }

            val lifecycleOwner = LocalLifecycleOwner.current
            var accessibilityOn by remember { mutableStateOf(JarvisAccessibilityService.isEnabled(this)) }
            var notificationsOn by remember { mutableStateOf(JarvisNotificationListenerService.isEnabled(this)) }
            var batteryIgnored by remember { mutableStateOf(isBatteryIgnored()) }
            var overlayGranted by remember { mutableStateOf(FloatingOrbService.canDrawOverlays(this)) }
            var deviceHealth by remember { mutableStateOf(controller.readDeviceHealth()) }

            DisposableEffect(lifecycleOwner) {
                val obs = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        accessibilityOn = JarvisAccessibilityService.isEnabled(this@MainActivity)
                        notificationsOn = JarvisNotificationListenerService.isEnabled(this@MainActivity)
                        batteryIgnored = isBatteryIgnored()
                        overlayGranted = FloatingOrbService.canDrawOverlays(this@MainActivity)
                        deviceHealth = controller.readDeviceHealth()
                        controller.syncFloatingOrbIfAllowed()
                        controller.syncFloatingDictationIfAllowed()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
            }

            LaunchedEffect(darkTheme) {
                if (darkTheme) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.Black.toArgb()),
                        navigationBarStyle = SystemBarStyle.dark(Color.Black.toArgb())
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.White.toArgb(), Color.White.toArgb()),
                        navigationBarStyle = SystemBarStyle.light(Color.White.toArgb(), Color.White.toArgb())
                    )
                }
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { _ ->
                controller.syncWakeWordService()
                if (controller.hasMicPermission() && shouldAskBatteryOptimization(controller.prefs.wasBatteryPromptShown())) {
                    showBatteryPrompt = true
                }
            }

            var pendingCameraFile by remember { mutableStateOf<java.io.File?>(null) }

            val cameraVisionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.TakePicture()
            ) { saved ->
                val file = pendingCameraFile
                pendingCameraFile = null
                if (saved && file != null && file.exists()) {
                    try {
                        val boundsOpts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        android.graphics.BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
                        var sample = 1
                        while ((boundsOpts.outWidth / sample) > 1024 || (boundsOpts.outHeight / sample) > 1024) {
                            sample *= 2
                        }
                        val decodeOpts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                        val bmp = android.graphics.BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
                        if (bmp != null) {
                            val baos = java.io.ByteArrayOutputStream()
                            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 78, baos)
                            bmp.recycle()
                            val jpeg = baos.toByteArray()
                            val prompt = if (uiLanguage == "bn") {
                                "এই ছবিটা দেখে সংক্ষেপে বলো এখানে কী আছে বা গুরুত্বপূর্ণ লেখা থাকলে পড়ে দাও।"
                            } else {
                                "Describe briefly what you see in this photo and read any important text."
                            }
                            controller.sendVisionImage(jpeg, prompt)
                            screen = AppScreen.HOME
                        } else {
                            controller.showTransientError(if (uiLanguage == "bn") "ছবি পড়া যায়নি" else "Could not decode photo")
                        }
                    } catch (_: Exception) {
                        controller.showTransientError(if (uiLanguage == "bn") "ছবি প্রসেস করা যায়নি" else "Could not process photo")
                    } finally {
                        try { file.delete() } catch (_: Exception) {}
                    }
                } else {
                    try { file?.delete() } catch (_: Exception) {}
                }
            }

            fun launchReliableCamera() {
                try {
                    val dir = java.io.File(cacheDir, "camera").apply { mkdirs() }
                    val photoFile = java.io.File(dir, "vision_${System.currentTimeMillis()}.jpg")
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        this@MainActivity,
                        "$packageName.fileprovider",
                        photoFile
                    )
                    pendingCameraFile = photoFile
                    cameraVisionLauncher.launch(uri)
                } catch (_: Exception) {
                    pendingCameraFile = null
                    controller.showTransientError(if (uiLanguage == "bn") "ক্যামেরা খোলা যায়নি" else "Could not open camera")
                }
            }

            val cameraPermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    launchReliableCamera()
                } else {
                    controller.showTransientError(if (uiLanguage == "bn") "ক্যামেরা পারমিশন দিন (Settings → Apps → Jarvis → Permissions)" else "Camera permission needed in App Settings")
                }
            }

            fun openCameraVision() {
                val ok = androidx.core.content.ContextCompat.checkSelfPermission(
                    this@MainActivity, Manifest.permission.CAMERA
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (ok) {
                    launchReliableCamera()
                } else {
                    cameraPermLauncher.launch(Manifest.permission.CAMERA)
                }
            }

            val wallpaperPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia()
            ) { uri ->
                if (uri != null) {
                    controller.applyWallpaperFromUri(uri)
                }
            }

            LaunchedEffect(Unit) {
                val needed = mutableListOf<String>()
                if (!controller.hasMicPermission()) needed.add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    needed.add(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (needed.isNotEmpty()) {
                    permissionLauncher.launch(needed.toTypedArray())
                } else {
                    controller.syncWakeWordService()
                    if (shouldAskBatteryOptimization(controller.prefs.wasBatteryPromptShown())) {
                        showBatteryPrompt = true
                    }
                }
            }

            LaunchedEffect(startFromExternal) {
                if (startFromExternal) {
                    pendingStartSession.value = false
                    screen = AppScreen.HOME
                    if (controller.hasMicPermission()) {
                        controller.startLiveSession()
                    } else {
                        permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                    }
                }
            }

            LaunchedEffect(openSecurityExternal) {
                if (openSecurityExternal) {
                    pendingOpenSecurity.value = false
                    screen = AppScreen.SECURITY
                }
            }

            fun openSettingsAt(route: SettingsRoute) {
                settingsStartRoute = route
                screen = AppScreen.SETTINGS
            }

            fun toggleDictationWithPermission(wantOn: Boolean) {
                if (wantOn && !FloatingOrbService.canDrawOverlays(this@MainActivity)) {
                    controller.prefs.setDictationEnabled(true)
                    try {
                        startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                "package:$packageName".toUri()
                            )
                        )
                    } catch (_: Exception) {
                    }
                    controller.showTransientError(
                        if (uiLanguage == "bn") "ভাসমান বাটনের জন্য Overlay পারমিশন দিন"
                        else "Allow Overlay permission for floating typing button"
                    )
                } else {
                    controller.setDictationEnabled(wantOn)
                }
            }

            JarvisTheme(darkTheme = darkTheme) {
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "root_screen"
                ) { current ->
                    when (current) {
                        AppScreen.SETTINGS -> SettingsScreen(
                            copy = copy,
                            maskedApiKey = maskedApiKey,
                            savedApiKey = controller.prefs.getApiKey(),
                            initialRoute = settingsStartRoute,
                            voiceName = voiceName,
                            uiLanguage = uiLanguage,
                            replyLanguage = replyLanguage,
                            userName = userName,
                            wakeWordEnabled = wakeWordEnabled,
                            bootAutoStart = bootAutoStart,
                            darkTheme = darkTheme,
                            customBlockedPackages = customBlocked,
                            githubRepo = githubRepo,
                            replyStyle = replyStyle,
                            wakeSensitivity = wakeSensitivity,
                            batterySaverMode = batterySaverMode,
                            conversationHistoryEnabled = conversationHistoryEnabled,
                            apiCallsToday = apiCallsToday,
                            apiCallsTotal = apiCallsTotal,
                            onSaveApiKey = { controller.prefs.setApiKey(it) },
                            onClearApiKey = { controller.prefs.clearApiKey() },
                            onSelectVoice = { controller.prefs.setVoiceName(it) },
                            onPreviewVoice = { name, onState -> controller.previewVoice(name, onState) },
                            onStopPreview = { controller.stopVoicePreview() },
                            onSetUiLanguage = { controller.prefs.setUiLanguage(it) },
                            onSetReplyLanguage = { controller.prefs.setLanguage(it) },
                            onSetReplyStyle = { controller.prefs.setReplyStyle(it) },
                            onSaveUserName = { controller.prefs.setUserName(it) },
                            onToggleWakeWord = { controller.setWakeWordEnabled(it) },
                            onCycleWakeSensitivity = {
                                val next = when (wakeSensitivity) {
                                    "low" -> "normal"
                                    "normal" -> "high"
                                    else -> "low"
                                }
                                controller.prefs.setWakeSensitivity(next)
                                controller.applyWakeWordConfig()
                            },
                            onToggleBatterySaver = {
                                controller.prefs.setBatterySaverMode(it)
                                controller.applyWakeWordConfig()
                            },
                            onToggleConversationHistory = { controller.prefs.setConversationHistoryEnabled(it) },
                            onResetApiCounters = { controller.prefs.resetApiCounters() },
                            onToggleBootAutoStart = { controller.prefs.setBootAutoStart(it) },
                            onToggleTheme = { controller.prefs.setDarkTheme(it) },
                            onToggleBlockedPackage = { controller.prefs.toggleCustomBlockedPackage(it) },
                            onSaveGithubRepo = { controller.prefs.setGithubRepo(it) },
                            dictationEnabled = dictationEnabled,
                            dictationSourceLang = dictationSourceLang,
                            dictationTargetLang = dictationTargetLang,
                            dictationCustomLang = dictationCustomLang,
                            dictationSmartCorrect = dictationSmartCorrect,
                            dictationTone = dictationTone,
                            dictationClipboardFallback = dictationClipboardFallback,
                            onApiCallRecorded = { controller.prefs.recordApiCall() },
                            onToggleDictation = { toggleDictationWithPermission(it) },
                            onSelectDictationSourceLang = { controller.prefs.setDictationSourceLang(it) },
                            onSelectDictationTargetLang = { controller.prefs.setDictationTargetLang(it) },
                            onSaveDictationCustomLang = { controller.prefs.setDictationCustomLang(it) },
                            onToggleDictationSmartCorrect = { controller.prefs.setDictationSmartCorrect(it) },
                            onSelectDictationTone = { controller.prefs.setDictationTone(it) },
                            onToggleDictationClipboardFallback = { controller.prefs.setDictationClipboardFallback(it) },
                            onClose = { screen = AppScreen.HOME }
                        )

                        AppScreen.AUTOMATION -> AutomationScreen(
                            copy = copy,
                            notificationsEnabled = notificationsOn,
                            busyMode = busyMode,
                            busyCallAction = busyCallAction,
                            busyCallMessage = busyCallMessage,
                            autoReplyEnabled = autoReplyEnabled,
                            autoReplyAiMode = autoReplyAiMode,
                            skipGroupChats = skipGroupChats,
                            selectedApps = autoReplyApps,
                            autoReplyTemplate = autoReplyTemplate,
                            excludedContacts = excludedContacts,
                            smsTemplates = smsTemplates,
                            events = automationEvents,
                            schedules = schedules,
                            onAddSchedule = { label, sh, sm, eh, em, msg ->
                                controller.localStore.addSchedule(
                                    label = label,
                                    startHour = sh,
                                    startMinute = sm,
                                    endHour = eh,
                                    endMinute = em,
                                    handleCalls = true,
                                    handleMessages = true,
                                    enableDnd = false,
                                    customMessage = msg
                                )
                            },
                            onToggleSchedule = { controller.localStore.toggleSchedule(it) },
                            onDeleteSchedule = { controller.localStore.deleteSchedule(it) },
                            floatingOrbEnabled = floatingOrbEnabled,
                            overlayPermissionGranted = overlayGranted,
                            vipContacts = vipContacts,
                            allowRepeatCalls = allowRepeatCalls,
                            announceNotifications = announceNotifications,
                            keepReplyingContacts = keepReplyingContacts,
                            keepReplyingNote = keepReplyingNote,
                            onAddKeepReplying = { name, note -> controller.prefs.addKeepReplyingContact(name, note) },
                            onRemoveKeepReplying = { name -> controller.prefs.removeKeepReplyingContact(name) },
                            onToggleFloatingOrb = { wantOn ->
                                if (wantOn && !FloatingOrbService.canDrawOverlays(this@MainActivity)) {
                                    controller.prefs.setFloatingOrbEnabled(true)
                                    try {
                                        startActivity(
                                            Intent(
                                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                "package:$packageName".toUri()
                                            )
                                        )
                                    } catch (_: Exception) {
                                    }
                                } else {
                                    controller.setFloatingOrbEnabled(wantOn)
                                }
                            },
                            onSaveVipContacts = { controller.prefs.setVipContacts(it) },
                            onToggleRepeatCalls = { controller.prefs.setAllowRepeatCalls(it) },
                            onToggleAnnounce = { controller.prefs.setAnnounceNotifications(it) },
                            onToggleBusyMode = { controller.setBusyMode(it) },
                            onSetBusyCallAction = { controller.prefs.setBusyCallAction(it) },
                            onSaveBusyCallMessage = { controller.prefs.setBusyCallMessage(it) },
                            onToggleAutoReply = { controller.setAutoReply(it) },
                            onToggleAiMode = { controller.prefs.setAutoReplyAiMode(it) },
                            onToggleSkipGroups = { controller.prefs.setSkipGroupChats(it) },
                            onToggleApp = { controller.prefs.toggleAutoReplyApp(it) },
                            onSaveReplyTemplate = { controller.prefs.setAutoReplyTemplate(it) },
                            onSaveExcludedContacts = { controller.prefs.setExcludedContacts(it) },
                            onAddSmsTemplate = { controller.localStore.addSmsTemplate(it) },
                            onDeleteSmsTemplate = { controller.localStore.deleteSmsTemplate(it) },
                            onClearEvents = { controller.localStore.clearAutomationEvents() },
                            onOpenNotificationAccess = { openSettingsAt(SettingsRoute.NOTIFICATIONS) },
                            onBack = { screen = AppScreen.HOME },
                            autoCallAnswerEnabled = autoCallAnswerEnabled,
                            allowedAutoContacts = allowedAutoContacts,
                            callAudioProbeStatus = callAudioProbeStatus,
                            callAudioProbeNote = callAudioProbeNote,
                            onKillAllAuto = {
                                JarvisNotificationListenerService.cancelAllPendingAutoCalls()
                                controller.prefs.disableAllAutoModes()
                                controller.recordExternalAction("kill_all_auto", true)
                            },
                            onToggleAutoCallAnswer = { enabled ->
                                if (!enabled) JarvisNotificationListenerService.cancelAllPendingAutoCalls()
                                controller.prefs.setAutoCallAnswerEnabled(enabled)
                            },
                            onAddAllowedContact = { controller.prefs.addAllowedAutoContact(it) },
                            onRemoveAllowedContact = { controller.prefs.removeAllowedAutoContact(it) },
                            onSaveProbeResult = { status, note ->
                                controller.prefs.setCallAudioProbeResult(status, note)
                            }
                        )

                        AppScreen.ROUTINES -> RoutinesScreen(
                            copy = copy,
                            routines = routines,
                            onRun = {
                                controller.runRoutineNow(it)
                                screen = AppScreen.HOME
                            },
                            onAdd = { name, steps -> controller.localStore.addRoutine(name, steps) },
                            onDelete = { controller.localStore.deleteRoutine(it) },
                            onBack = { screen = AppScreen.HOME }
                        )

                        AppScreen.CALENDAR -> CalendarScreen(
                            copy = copy,
                            onLoadEvents = { controller.loadUpcomingCalendarEvents() },
                            onCreateEvent = { title, startMs -> controller.addQuickCalendarEvent(title, startMs) },
                            onBack = { screen = AppScreen.HOME }
                        )

                        AppScreen.NOTES -> NotesScreen(
                            copy = copy,
                            notes = notes,
                            todos = todos,
                            shopping = shopping,
                            onAdd = { controller.localStore.addNote(it) },
                            onDelete = { controller.localStore.deleteNote(it) },
                            onAddTodo = { controller.tasksChatStore.addTodo(it) },
                            onToggleTodo = { controller.tasksChatStore.toggleTodo(it) },
                            onDeleteTodo = { controller.tasksChatStore.deleteTodo(it) },
                            onAddShopping = { controller.tasksChatStore.addShoppingItem(it) },
                            onToggleShopping = { controller.tasksChatStore.toggleShoppingItem(it) },
                            onRemoveShopping = { controller.tasksChatStore.removeShoppingItem(it) },
                            onBack = { screen = AppScreen.HOME }
                        )

                        AppScreen.ALERTS -> AlertsScreen(
                            copy = copy,
                            alerts = alerts,
                            quickTemplates = smsTemplates,
                            onReply = { id, msg ->
                                val ok = JarvisNotificationListenerService.instance?.sendReply(id, msg) == true
                                controller.recordExternalAction("manual_reply", ok)
                                ok
                            },
                            onClear = { JarvisNotificationListenerService.clearAll() },
                            onBack = { screen = AppScreen.HOME }
                        )

                        AppScreen.HISTORY -> HistoryScreen(
                            copy = copy,
                            logs = logs,
                            chatHistoryEnabled = conversationHistoryEnabled,
                            chatHistory = chatHistory,
                            onToggleChatHistory = { controller.prefs.setConversationHistoryEnabled(it) },
                            onClearChatHistory = { controller.tasksChatStore.clearChatHistory() },
                            onBack = { screen = AppScreen.HOME }
                        )

                        AppScreen.INTELLIGENCE -> IntelligenceScreen(
                            copy = copy,
                            health = deviceHealth,
                            defaultCity = defaultCity,
                            memories = memories,
                            reminders = reminders,
                            triggers = triggers,
                            onRefreshHealth = { deviceHealth = controller.readDeviceHealth() },
                            onCameraVision = { openCameraVision() },
                            onPickWallpaper = {
                                wallpaperPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onSaveCity = { controller.prefs.setDefaultCity(it) },
                            onAddMemory = { k, v -> controller.proStore.saveMemory(k, v) },
                            onDeleteMemory = { controller.proStore.deleteMemory(it) },
                            onAddReminder = { text, mins -> controller.scheduleReminderFromUi(text, mins) },
                            onDeleteReminder = { controller.deleteReminderFromUi(it) },
                            onToggleTrigger = { controller.proStore.toggleTrigger(it) },
                            onBack = { screen = AppScreen.HOME }
                        )

                        AppScreen.SECURITY -> SecurityAndCleanupScreen(
                            copy = copy,
                            maskedVtKey = maskedVtKey,
                            hasVtKey = hasVtKey,
                            newAppAlertEnabled = newAppAlertEnabled,
                            weeklyCheckEnabled = weeklySecurityCheckEnabled,
                            lastCheckMs = lastSecurityCheckMs,
                            onSaveVtKey = { controller.prefs.setVirusTotalApiKey(it) },
                            onClearVtKey = { controller.prefs.clearVirusTotalApiKey() },
                            onGetVtKey = { controller.prefs.getVirusTotalApiKey() },
                            onToggleNewAppAlert = { controller.prefs.setNewAppAlertEnabled(it) },
                            onToggleWeeklyCheck = { enabled ->
                                controller.prefs.setWeeklySecurityCheckEnabled(enabled)
                                WeeklySecurityScheduler.sync(this@MainActivity, enabled)
                            },
                            onRecordCheckTime = { controller.prefs.setLastSecurityCheckMs(it) },
                            onBack = { screen = AppScreen.HOME }
                        )

                        AppScreen.HOME -> HomeScreen(
                            copy = copy,
                            orbState = orbState,
                            audioLevel = audioLevel,
                            hasApiKey = hasApiKey,
                            wakeWordEnabled = wakeWordEnabled,
                            busyMode = busyMode,
                            autoReplyEnabled = autoReplyEnabled,
                            screenVisionEnabled = screenVisionEnabled,
                            activeChatCount = keepReplyingContacts.size,
                            accessibilityOn = accessibilityOn,
                            notificationsOn = notificationsOn,
                            batteryIgnored = batteryIgnored,
                            automationCount = automationEvents.size + schedules.count { it.enabled },
                            routinesCount = routines.size,
                            notesCount = notes.size + todos.count { !it.done } + shopping.count { !it.bought },
                            alertsCount = alerts.size,
                            historyCount = logs.size + chatHistory.size,
                            taskStatus = taskStatus,
                            transientError = transientError,
                            onOrbClick = {
                                if (!controller.hasMicPermission()) {
                                    permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                } else {
                                    controller.toggleLiveSession()
                                }
                            },
                            onStopTask = { controller.stopCurrentTaskOnly() },
                            onToggleBusyMode = { controller.setBusyMode(!busyMode) },
                            onToggleAutoReply = { controller.setAutoReply(!autoReplyEnabled) },
                            onToggleScreenVision = {
                                if (!accessibilityOn && !screenVisionEnabled) {
                                    controller.showTransientError(
                                        if (uiLanguage == "bn") "প্রথমে Phone Control (Accessibility) চালু করুন"
                                        else "Enable Phone Control (Accessibility) first"
                                    )
                                    openSettingsAt(SettingsRoute.ACCESSIBILITY)
                                } else {
                                    controller.setScreenVisionEnabled(!screenVisionEnabled)
                                }
                            },
                            onToggleLanguage = {
                                val next = if (uiLanguage == "bn") "en" else "bn"
                                controller.prefs.setUiLanguage(next)
                            },
                            onOpenSettings = { openSettingsAt(SettingsRoute.MAIN) },
                            onOpenApiKey = { openSettingsAt(SettingsRoute.API_KEY) },
                            onOpenPhoneControl = { openSettingsAt(SettingsRoute.ACCESSIBILITY) },
                            onOpenNotifAccess = { openSettingsAt(SettingsRoute.NOTIFICATIONS) },
                            onOpenAutomation = { screen = AppScreen.AUTOMATION },
                            onOpenRoutines = { screen = AppScreen.ROUTINES },
                            onOpenCalendar = { screen = AppScreen.CALENDAR },
                            onOpenNotes = { screen = AppScreen.NOTES },
                            onOpenAlerts = { screen = AppScreen.ALERTS },
                            onOpenHistory = { screen = AppScreen.HISTORY },
                            onOpenIntelligence = {
                                deviceHealth = controller.readDeviceHealth()
                                screen = AppScreen.INTELLIGENCE
                            },
                            onCameraVision = { openCameraVision() },
                            onPickWallpaper = {
                                wallpaperPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onRequestBattery = { openBatteryExemption() },
                            showBatteryPrompt = showBatteryPrompt,
                            onAllowBattery = {
                                controller.prefs.markBatteryPromptShown()
                                showBatteryPrompt = false
                                openBatteryExemption()
                            },
                            onSkipBattery = {
                                controller.prefs.markBatteryPromptShown()
                                showBatteryPrompt = false
                            },
                            onSendTextCommand = { controller.sendTextCommand(it) },
                            onOpenSecurity = { screen = AppScreen.SECURITY },
                            dictationEnabled = dictationEnabled,
                            dictationBadge = com.jarvis.assistant.dictation.SmartDictationEngine.badgeForTarget(
                                dictationTargetLang,
                                dictationCustomLang
                            ),
                            onToggleDictation = { toggleDictationWithPermission(!dictationEnabled) },
                            onOpenDictationSettings = { openSettingsAt(SettingsRoute.DICTATION) }
                        )
                    }
                }
            }
        }
    }

    @SuppressLint("BatteryLife")
    private fun openBatteryExemption() {
        try {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                "package:$packageName".toUri()
            )
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun isBatteryIgnored(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun shouldAskBatteryOptimization(alreadyShown: Boolean): Boolean {
        return !alreadyShown && !isBatteryIgnored()
    }
}
