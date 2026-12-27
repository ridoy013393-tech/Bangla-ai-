package com.jarvis.assistant

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import com.jarvis.assistant.service.JarvisAccessibilityService
import com.jarvis.assistant.service.JarvisNotificationListenerService
import com.jarvis.assistant.service.JarvisTileService
import com.jarvis.assistant.ui.home.HomeScreen
import com.jarvis.assistant.ui.settings.SettingsScreen
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.workspace.AlertsScreen
import com.jarvis.assistant.ui.workspace.HistoryScreen
import com.jarvis.assistant.ui.workspace.NotesScreen
import com.jarvis.assistant.ui.workspace.RoutinesScreen

private enum class AppScreen {
    HOME, SETTINGS, ROUTINES, NOTES, ALERTS, HISTORY
}

class MainActivity : ComponentActivity() {

    private var pendingStartSession = mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(JarvisTileService.EXTRA_START_SESSION, false)) {
            pendingStartSession.value = true
        }
    }

    @SuppressLint("BatteryLife")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent?.getBooleanExtra(JarvisTileService.EXTRA_START_SESSION, false) == true) {
            pendingStartSession.value = true
        }

        val controller = (application as JarvisApplication).controller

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
            val taskStatus by controller.taskStatus.collectAsStateWithLifecycle()
            val transientError by controller.transientError.collectAsStateWithLifecycle()
            val notes by controller.localStore.notes.collectAsStateWithLifecycle()
            val routines by controller.localStore.routines.collectAsStateWithLifecycle()
            val alerts by JarvisNotificationListenerService.notificationsFlow.collectAsStateWithLifecycle()
            val logs by controller.actionLogs.collectAsStateWithLifecycle()

            val copy = remember(uiLanguage) { JarvisStrings.forLang(uiLanguage) }
            val startFromExternal by pendingStartSession

            var screen by remember { mutableStateOf(AppScreen.HOME) }
            var showBatteryPrompt by remember { mutableStateOf(false) }

            val lifecycleOwner = LocalLifecycleOwner.current
            var accessibilityOn by remember { mutableStateOf(JarvisAccessibilityService.isEnabled(this)) }
            var notificationsOn by remember { mutableStateOf(JarvisNotificationListenerService.isEnabled(this)) }
            var batteryIgnored by remember { mutableStateOf(isBatteryIgnored()) }

            DisposableEffect(lifecycleOwner) {
                val obs = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        accessibilityOn = JarvisAccessibilityService.isEnabled(this@MainActivity)
                        notificationsOn = JarvisNotificationListenerService.isEnabled(this@MainActivity)
                        batteryIgnored = isBatteryIgnored()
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
                            voiceName = voiceName,
                            uiLanguage = uiLanguage,
                            replyLanguage = replyLanguage,
                            userName = userName,
                            wakeWordEnabled = wakeWordEnabled,
                            bootAutoStart = bootAutoStart,
                            darkTheme = darkTheme,
                            customBlockedPackages = customBlocked,
                            onSaveApiKey = { controller.prefs.setApiKey(it) },
                            onClearApiKey = { controller.prefs.clearApiKey() },
                            onSelectVoice = { controller.prefs.setVoiceName(it) },
                            onPreviewVoice = { name, onState -> controller.previewVoice(name, onState) },
                            onStopPreview = { controller.stopVoicePreview() },
                            onSetUiLanguage = { controller.prefs.setUiLanguage(it) },
                            onSetReplyLanguage = { controller.prefs.setLanguage(it) },
                            onSaveUserName = { controller.prefs.setUserName(it) },
                            onToggleWakeWord = { controller.setWakeWordEnabled(it) },
                            onToggleBootAutoStart = { controller.prefs.setBootAutoStart(it) },
                            onToggleTheme = { controller.prefs.setDarkTheme(it) },
                            onToggleBlockedPackage = { controller.prefs.toggleCustomBlockedPackage(it) },
                            onClose = { screen = AppScreen.HOME }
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

                        AppScreen.NOTES -> NotesScreen(
                            copy = copy,
                            notes = notes,
                            onAdd = { controller.localStore.addNote(it) },
                            onDelete = { controller.localStore.deleteNote(it) },
                            onBack = { screen = AppScreen.HOME }
                        )

                        AppScreen.ALERTS -> AlertsScreen(
                            copy = copy,
                            alerts = alerts,
                            onClear = { JarvisNotificationListenerService.clearAll() },
                            onBack = { screen = AppScreen.HOME }
                        )

                        AppScreen.HISTORY -> HistoryScreen(
                            copy = copy,
                            logs = logs,
                            onBack = { screen = AppScreen.HOME }
                        )

                        AppScreen.HOME -> HomeScreen(
                            copy = copy,
                            orbState = orbState,
                            audioLevel = audioLevel,
                            hasApiKey = hasApiKey,
                            wakeWordEnabled = wakeWordEnabled,
                            accessibilityOn = accessibilityOn,
                            notificationsOn = notificationsOn,
                            batteryIgnored = batteryIgnored,
                            routinesCount = routines.size,
                            notesCount = notes.size,
                            alertsCount = alerts.size,
                            historyCount = logs.size,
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
                            onToggleLanguage = {
                                val next = if (uiLanguage == "bn") "en" else "bn"
                                controller.prefs.setUiLanguage(next)
                            },
                            onOpenSettings = { screen = AppScreen.SETTINGS },
                            onOpenRoutines = { screen = AppScreen.ROUTINES },
                            onOpenNotes = { screen = AppScreen.NOTES },
                            onOpenAlerts = { screen = AppScreen.ALERTS },
                            onOpenHistory = { screen = AppScreen.HISTORY },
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
                            }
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
