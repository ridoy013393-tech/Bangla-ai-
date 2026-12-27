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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarvis.assistant.ui.home.HomeScreen
import com.jarvis.assistant.ui.settings.SettingsScreen
import com.jarvis.assistant.ui.theme.JarvisTheme

class MainActivity : ComponentActivity() {

    @SuppressLint("BatteryLife")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val controller = (application as JarvisApplication).controller

        setContent {
            val darkTheme by controller.prefs.darkTheme.collectAsStateWithLifecycle()
            val orbState by controller.orbState.collectAsStateWithLifecycle()
            val audioLevel by controller.audioLevel.collectAsStateWithLifecycle()
            val hasApiKey by controller.prefs.hasApiKey.collectAsStateWithLifecycle()
            val maskedApiKey by controller.prefs.maskedApiKey.collectAsStateWithLifecycle()
            val voiceName by controller.prefs.voiceName.collectAsStateWithLifecycle()
            val wakeWordEnabled by controller.prefs.wakeWordEnabled.collectAsStateWithLifecycle()
            val transientError by controller.transientError.collectAsStateWithLifecycle()

            var showSettings by remember { mutableStateOf(false) }
            var showBatteryPrompt by remember { mutableStateOf(false) }

            // Flip system status & navigation bar contrast immediately with theme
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
                if (!controller.hasMicPermission()) {
                    needed.add(Manifest.permission.RECORD_AUDIO)
                }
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

            JarvisTheme(darkTheme = darkTheme) {
                AnimatedContent(
                    targetState = showSettings,
                    transitionSpec = {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                    },
                    label = "root_screen"
                ) { inSettings ->
                    if (inSettings) {
                        SettingsScreen(
                            maskedApiKey = maskedApiKey,
                            voiceName = voiceName,
                            wakeWordEnabled = wakeWordEnabled,
                            darkTheme = darkTheme,
                            onSaveApiKey = { key -> controller.prefs.setApiKey(key) },
                            onClearApiKey = { controller.prefs.clearApiKey() },
                            onSelectVoice = { name -> controller.prefs.setVoiceName(name) },
                            onPreviewVoice = { name, onState -> controller.previewVoice(name, onState) },
                            onStopPreview = { controller.stopVoicePreview() },
                            onToggleWakeWord = { enabled -> controller.setWakeWordEnabled(enabled) },
                            onToggleTheme = { dark -> controller.prefs.setDarkTheme(dark) },
                            onClose = { showSettings = false }
                        )
                    } else {
                        HomeScreen(
                            orbState = orbState,
                            audioLevel = audioLevel,
                            hasApiKey = hasApiKey,
                            transientError = transientError,
                            onOrbClick = {
                                if (!controller.hasMicPermission()) {
                                    permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                } else {
                                    controller.toggleLiveSession()
                                }
                            },
                            onOpenSettings = { showSettings = true },
                            showBatteryPrompt = showBatteryPrompt,
                            onAllowBattery = {
                                controller.prefs.markBatteryPromptShown()
                                showBatteryPrompt = false
                                try {
                                    val intent = Intent(
                                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                        Uri.parse("package:$packageName")
                                    )
                                    startActivity(intent)
                                } catch (_: Exception) {
                                }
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

    private fun shouldAskBatteryOptimization(alreadyShown: Boolean): Boolean {
        if (alreadyShown) return false
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        return !pm.isIgnoringBatteryOptimizations(packageName)
    }
}
