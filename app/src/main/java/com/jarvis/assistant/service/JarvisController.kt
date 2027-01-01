package com.jarvis.assistant.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.jarvis.assistant.data.JarvisLocalStore
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.data.JarvisProStore
import com.jarvis.assistant.data.JarvisRoutine
import com.jarvis.assistant.data.OrbState
import com.jarvis.assistant.live.LiveVoiceSession
import com.jarvis.assistant.live.VoicePreviewPlayer
import com.jarvis.assistant.tools.DeviceHealthSnapshot
import com.jarvis.assistant.tools.DirectTools
import com.jarvis.assistant.tools.ExtraDeviceTools
import com.jarvis.assistant.tools.LiveInfoTools
import com.jarvis.assistant.tools.SystemProTools
import com.jarvis.assistant.tools.ToolLogEntry
import com.jarvis.assistant.wake.WakeWordEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Serializes all microphone ownership transitions so only ONE owner (WakeWordEngine OR LiveVoiceSession)
 * ever holds AudioRecord at a time, and provides shared access to local store, routines, and action log.
 */
class JarvisController(context: Context) {

    private val appContext = context.applicationContext
    val prefs = JarvisPreferences(appContext)
    val localStore = JarvisLocalStore(appContext)
    val proStore = JarvisProStore(appContext)
    val tasksChatStore = com.jarvis.assistant.data.JarvisTasksAndChatStore(appContext)
    val voicePreview = VoicePreviewPlayer()

    private val directTools = DirectTools(appContext)
    private val extraTools = ExtraDeviceTools(appContext, localStore, directTools, prefs)
    val systemProTools = SystemProTools(appContext, localStore, proStore)
    val liveInfoTools = LiveInfoTools(appContext)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val micMutex = Mutex()

    private val _orbState = MutableStateFlow(OrbState.STANDBY)
    val orbState: StateFlow<OrbState> = _orbState.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _transientError = MutableStateFlow<String?>(null)
    val transientError: StateFlow<String?> = _transientError.asStateFlow()

    private val _taskStatus = MutableStateFlow<String?>(null)
    val taskStatus: StateFlow<String?> = _taskStatus.asStateFlow()

    private val _actionLogs = MutableStateFlow<List<ToolLogEntry>>(emptyList())
    val actionLogs: StateFlow<List<ToolLogEntry>> = _actionLogs.asStateFlow()

    private var errorClearJob: Job? = null
    private var activeSession: LiveVoiceSession? = null
    @Volatile
    private var pendingVisionImage: Pair<ByteArray, String>? = null
    @Volatile
    private var pendingTextCommand: String? = null
    @Volatile
    private var dictationActive: Boolean = false

    private val wakeEngine = WakeWordEngine(appContext) { _ ->
        onWakeWordHit()
    }

    private fun onWakeWordHit() {
        if (!prefs.hasApiKey.value) {
            showTransientError("add your api key in settings")
            return
        }
        startLiveSession()
    }

    fun toggleLiveSession() {
        if (activeSession?.isActive() == true) {
            stopLiveSession()
        } else {
            startLiveSession()
        }
    }

    fun startLiveSession() {
        scope.launch {
            micMutex.withLock {
                if (activeSession?.isActive() == true) return@withLock
                voicePreview.stop()

                if (!hasMicPermission()) {
                    showTransientError("microphone permission needed")
                    return@withLock
                }
                if (!prefs.hasApiKey.value) {
                    showTransientError("add your api key in settings")
                    return@withLock
                }

                wakeEngine.stopSync()

                val session = LiveVoiceSession(
                    context = appContext,
                    prefs = prefs,
                    localStore = localStore,
                    proStore = proStore,
                    tasksChatStore = tasksChatStore,
                    onState = { st -> _orbState.value = st },
                    onAudioLevel = { lvl -> _audioLevel.value = lvl },
                    onTransientError = { msg -> showTransientError(msg) },
                    onTaskStatus = { status ->
                        _taskStatus.value = status
                        JarvisForegroundService.updateTaskNotification(appContext, status)
                    },
                    onLogUpdated = { entries ->
                        _actionLogs.value = entries
                    },
                    onSessionEnded = {
                        activeSession = null
                        _taskStatus.value = null
                        JarvisForegroundService.updateTaskNotification(appContext, null)
                        scope.launch { restartWakeWordIfAllowed() }
                    }
                )
                activeSession = session
                val pending = pendingVisionImage
                pendingVisionImage = null
                if (pending != null) {
                    session.sendImagePrompt(pending.first, pending.second)
                }
                val pendingText = pendingTextCommand
                pendingTextCommand = null
                if (!pendingText.isNullOrBlank()) {
                    session.sendTextPrompt(pendingText)
                }
                session.start(playChime = true)
            }
        }
    }

    fun stopLiveSession() {
        scope.launch {
            micMutex.withLock {
                val session = activeSession
                activeSession = null
                session?.stop()
                _orbState.value = OrbState.STANDBY
                _audioLevel.value = 0f
                _taskStatus.value = null
                JarvisForegroundService.updateTaskNotification(appContext, null)
            }
            restartWakeWordIfAllowed()
        }
    }

    fun stopCurrentTaskOnly() {
        activeSession?.toolDispatcher?.cancelCurrentTask()
        _taskStatus.value = null
        JarvisForegroundService.updateTaskNotification(appContext, null)
    }

    fun runRoutineNow(routine: JarvisRoutine) {
        scope.launch {
            val summary = extraTools.executeRoutineSteps(routine.steps)
            recordExternalAction("routine:${routine.name}", true)
            showTransientError(
                if (summary.isEmpty()) routine.name else "${routine.name}: ${summary.joinToString(", ")}"
            )
        }
    }

    fun recordExternalAction(tool: String, ok: Boolean) {
        val entry = ToolLogEntry(System.currentTimeMillis(), tool, ok)
        _actionLogs.value = (listOf(entry) + _actionLogs.value).take(50)
    }

    fun setBusyMode(enabled: Boolean) {
        prefs.setBusyModeEnabled(enabled)
        recordExternalAction(if (enabled) "busy_mode:on" else "busy_mode:off", true)
    }

    fun setAutoReply(enabled: Boolean) {
        prefs.setAutoReplyEnabled(enabled)
        recordExternalAction(if (enabled) "auto_reply:on" else "auto_reply:off", true)
    }

    fun loadUpcomingCalendarEvents(): List<com.jarvis.assistant.tools.CalendarEventItem> {
        return extraTools.readCalendarEventItems(limit = 25, daysAhead = 7)
    }

    fun addQuickCalendarEvent(title: String, startMillis: Long): Boolean {
        val result = extraTools.createCalendarEvent(title, startMillis, durationMinutes = 60, notes = "Added from Jarvis")
        val ok = result.get("ok")?.asBoolean == true
        recordExternalAction("calendar:add", ok)
        return ok
    }

    fun setFloatingOrbEnabled(enabled: Boolean) {
        prefs.setFloatingOrbEnabled(enabled)
        if (enabled && FloatingOrbService.canDrawOverlays(appContext)) {
            FloatingOrbService.start(appContext)
        } else {
            FloatingOrbService.stop(appContext)
        }
        recordExternalAction(if (enabled) "floating_orb:on" else "floating_orb:off", true)
    }

    fun syncFloatingOrbIfAllowed() {
        if (prefs.floatingOrbEnabled.value && FloatingOrbService.canDrawOverlays(appContext)) {
            FloatingOrbService.start(appContext)
        }
    }

    fun setDictationEnabled(enabled: Boolean) {
        prefs.setDictationEnabled(enabled)
        if (enabled && FloatingOrbService.canDrawOverlays(appContext)) {
            FloatingDictationService.start(appContext)
        } else {
            FloatingDictationService.stop(appContext)
        }
        recordExternalAction(if (enabled) "dictation_orb:on" else "dictation_orb:off", true)
    }

    fun syncFloatingDictationIfAllowed() {
        if (prefs.dictationEnabled.value && FloatingOrbService.canDrawOverlays(appContext)) {
            FloatingDictationService.start(appContext)
        } else if (!prefs.dictationEnabled.value) {
            FloatingDictationService.stop(appContext)
        }
    }

    suspend fun acquireMicForDictation(): Boolean {
        if (!hasMicPermission()) return false
        micMutex.withLock {
            if (activeSession?.isActive() == true) {
                return false
            }
            dictationActive = true
            wakeEngine.stopSync()
            return true
        }
    }

    fun releaseMicFromDictation() {
        dictationActive = false
        scope.launch { restartWakeWordIfAllowed() }
    }

    fun onDeviceTrigger(event: String) {
        val rules = proStore.matchingTriggers(event)
        if (rules.isEmpty()) return
        scope.launch {
            rules.forEach { rule ->
                extraTools.executeRoutineSteps(rule.steps)
                localStore.recordAutomationEvent("Trigger", rule.label, event, rule.steps.joinToString(", "))
                recordExternalAction("trigger:${rule.event}", true)
            }
        }
    }

    fun readDeviceHealth(): DeviceHealthSnapshot = systemProTools.readDeviceHealth()

    fun setScreenVisionEnabled(enabled: Boolean) {
        prefs.setScreenVisionEnabled(enabled)
        activeSession?.refreshScreenVisionLoop()
        recordExternalAction(if (enabled) "screen_vision:on" else "screen_vision:off", true)
    }

    fun sendTextCommand(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val isBn = prefs.uiLanguage.value != "en"
        tasksChatStore.recordChat("user", text, prefs.conversationHistoryEnabled.value)
        // 1. Check offline instant commands first (works with zero internet!)
        val offline = com.jarvis.assistant.tools.OfflineCommandRouter.tryHandle(appContext, text, isBn)
        if (offline.handled) {
            tasksChatStore.recordChat("jarvis", offline.message, prefs.conversationHistoryEnabled.value)
            recordExternalAction("offline_cmd", true)
            showTransientError(offline.message)
            return
        }
        // 2. Otherwise send to active Gemini Live session (or start one with pending prompt)
        scope.launch {
            val active = activeSession
            if (active?.isActive() == true) {
                active.sendTextPrompt(text)
            } else {
                if (!prefs.hasApiKey.value) {
                    showTransientError(if (isBn) "API কী নেই — অফলাইন কমান্ড (torch/alarm/timer/wifi) ব্যবহার করুন" else "No API key — offline commands still work")
                    return@launch
                }
                pendingVisionImage = null
                pendingTextCommand = text
                startLiveSession()
            }
            recordExternalAction("text_cmd", true)
        }
    }

    fun applyWakeWordConfig() {
        wakeEngine.configure(prefs.wakeSensitivity.value, prefs.batterySaverMode.value)
    }

    fun sendVisionImage(jpeg: ByteArray, prompt: String) {
        scope.launch {
            val active = activeSession
            if (active?.isActive() == true) {
                active.sendImagePrompt(jpeg, prompt)
            } else {
                pendingVisionImage = jpeg to prompt
                startLiveSession()
            }
            recordExternalAction("vision:photo", true)
        }
    }

    fun applyWallpaperFromUri(uri: android.net.Uri): Boolean {
        val ok = systemProTools.applyWallpaperFromUri(uri)
        recordExternalAction("wallpaper:set", ok)
        showTransientError(
            if (ok) {
                if (prefs.uiLanguage.value == "bn") "ওয়ালপেপার সেট করা হয়েছে!" else "Wallpaper updated!"
            } else {
                if (prefs.uiLanguage.value == "bn") "ওয়ালপেপার সেট করা যায়নি" else "Could not set wallpaper"
            }
        )
        return ok
    }

    fun scheduleReminderFromUi(text: String, delayMinutes: Int) {
        val triggerAt = System.currentTimeMillis() + delayMinutes.coerceIn(1, 10_080) * 60_000L
        systemProTools.createAndScheduleReminder(text, triggerAt)
        recordExternalAction("reminder:add", true)
    }

    fun deleteReminderFromUi(id: String) {
        systemProTools.cancelReminderAlarm(id)
        proStore.deleteReminder(id)
    }

    fun syncWakeWordService() {
        if (prefs.wakeWordEnabled.value && hasMicPermission()) {
            startForegroundWakeService()
            scope.launch { restartWakeWordIfAllowed() }
        } else {
            scope.launch {
                micMutex.withLock {
                    wakeEngine.stopSync()
                }
            }
            stopForegroundWakeService()
        }
    }

    fun ensureWakeWordRunningIfAllowed() {
        scope.launch { restartWakeWordIfAllowed() }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        prefs.setWakeWordEnabled(enabled)
        syncWakeWordService()
    }

    fun previewVoice(voiceName: String, onState: (String?) -> Unit) {
        prefs.setVoiceName(voiceName)
        voicePreview.preview(prefs.getApiKey(), voiceName, onState)
    }

    fun stopVoicePreview() {
        voicePreview.stop()
    }

    private suspend fun restartWakeWordIfAllowed() {
        micMutex.withLock {
            if (activeSession?.isActive() == true || dictationActive) return@withLock
            if (!prefs.wakeWordEnabled.value || !hasMicPermission()) {
                wakeEngine.stopSync()
                return@withLock
            }
            wakeEngine.configure(prefs.wakeSensitivity.value, prefs.batterySaverMode.value)
            wakeEngine.start()
        }
    }

    fun startForegroundWakeService() {
        if (!hasMicPermission()) return
        try {
            val intent = Intent(appContext, JarvisForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(appContext, intent)
            } else {
                appContext.startService(intent)
            }
        } catch (_: Exception) {
            showTransientError("background service blocked")
        }
    }

    private fun stopForegroundWakeService() {
        try {
            appContext.stopService(Intent(appContext, JarvisForegroundService::class.java))
        } catch (_: Exception) {
        }
    }

    fun showTransientError(message: String) {
        errorClearJob?.cancel()
        _transientError.value = message
        errorClearJob = scope.launch {
            delay(4500L)
            _transientError.value = null
        }
    }

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }
}
