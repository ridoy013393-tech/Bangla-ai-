package com.jarvis.assistant.live

import android.content.Context
import com.google.gson.JsonObject
import com.jarvis.assistant.audio.AudioSessionRouter
import com.jarvis.assistant.audio.ChimePlayer
import com.jarvis.assistant.audio.MicRecorder
import com.jarvis.assistant.audio.PcmPlayer
import com.jarvis.assistant.data.JarvisLocalStore
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.data.JarvisProStore
import com.jarvis.assistant.data.OrbState
import com.jarvis.assistant.service.JarvisAccessibilityService
import com.jarvis.assistant.tools.ToolDispatcher
import com.jarvis.assistant.tools.ToolLogEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manages a single active Gemini Live voice call: audio routing, mic capture,
 * low-latency playback, silence timeout, reconnects, tool execution, vision frames,
 * and mid-call voice switching.
 */
class LiveVoiceSession(
    context: Context,
    private val prefs: JarvisPreferences,
    localStore: JarvisLocalStore,
    private val proStore: JarvisProStore = JarvisProStore(context),
    private val tasksChatStore: com.jarvis.assistant.data.JarvisTasksAndChatStore = com.jarvis.assistant.data.JarvisTasksAndChatStore(context),
    private val onState: (OrbState) -> Unit,
    private val onAudioLevel: (Float) -> Unit,
    private val onTransientError: (String) -> Unit,
    private val onTaskStatus: (String?) -> Unit,
    private val onLogUpdated: (List<ToolLogEntry>) -> Unit,
    private val onSessionEnded: () -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val router = AudioSessionRouter(context)
    private val active = AtomicBoolean(false)
    private val pendingVoiceSwitch = AtomicBoolean(false)
    private val activeToolCalls = java.util.concurrent.atomic.AtomicInteger(0)

    @Volatile
    private var client: GeminiLiveClient? = null
    @Volatile
    private var mic: MicRecorder? = null
    @Volatile
    private var player: PcmPlayer? = null
    @Volatile
    private var silenceJob: Job? = null
    @Volatile
    private var screenVisionJob: Job? = null
    @Volatile
    private var pendingImagePrompt: Pair<ByteArray, String>? = null
    @Volatile
    private var pendingTextPrompt: String? = null
    @Volatile
    private var lastActivityMs: Long = 0L
    @Volatile
    private var reconnectAttempts = 0
    @Volatile
    private var isSpeakingNow = false
    @Volatile
    private var nextVoiceName: String? = null
    @Volatile
    private var lastResumeHandle: String? = null

    val toolDispatcher = ToolDispatcher(
        context = context,
        localStore = localStore,
        onTaskStatus = onTaskStatus,
        onVoiceChangeRequested = { newVoice ->
            prefs.setVoiceName(newVoice)
            nextVoiceName = newVoice
            pendingVoiceSwitch.set(true)
        },
        onScreenshotCaptured = { jpeg ->
            client?.sendImageFrame(jpeg)
        },
        onScreenVisionChanged = { _ ->
            refreshScreenVisionLoop()
        },
        prefs = prefs,
        proStore = proStore,
        tasksChatStore = tasksChatStore
    )

    fun sendTextPrompt(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        val c = client
        if (active.get() && c != null && c.isSetupReady()) {
            lastActivityMs = System.currentTimeMillis()
            c.sendRealtimeText(cleaned)
        } else {
            pendingTextPrompt = cleaned
        }
    }

    fun sendImagePrompt(jpeg: ByteArray, prompt: String) {
        if (!active.get()) {
            pendingImagePrompt = jpeg to prompt
            return
        }
        val c = client
        if (c == null || !c.isSetupReady()) {
            pendingImagePrompt = jpeg to prompt
            return
        }
        lastActivityMs = System.currentTimeMillis()
        c.sendImageFrame(jpeg)
        if (prompt.isNotBlank()) {
            c.sendRealtimeText(prompt)
        }
    }

    fun refreshScreenVisionLoop() {
        if (!active.get()) return
        if (prefs.screenVisionEnabled.value) {
            startScreenVisionLoop()
        } else {
            screenVisionJob?.cancel()
            screenVisionJob = null
        }
    }

    private fun startScreenVisionLoop() {
        screenVisionJob?.cancel()
        if (!prefs.screenVisionEnabled.value) return
        screenVisionJob = scope.launch {
            while (active.get() && prefs.screenVisionEnabled.value) {
                val c = client
                val svc = JarvisAccessibilityService.instance
                if (c != null && c.isSetupReady() && svc != null) {
                    val jpeg = svc.captureScreenshotJpeg(maxWidth = 576, quality = 55)
                    if (jpeg != null && active.get() && c.isSetupReady()) {
                        c.sendImageFrame(jpeg)
                    }
                }
                delay(2500L)
            }
        }
    }

    fun start(playChime: Boolean = true) {
        if (!active.compareAndSet(false, true)) return
        val apiKey = prefs.getApiKey()
        if (apiKey.isBlank()) {
            active.set(false)
            onTransientError("add your api key in settings")
            onSessionEnded()
            return
        }

        reconnectAttempts = 0
        toolDispatcher.resetTaskBudget()
        router.activate()
        if (playChime) ChimePlayer.playStartChime()

        val pcmPlayer = PcmPlayer(
            onLevel = { level ->
                if (isSpeakingNow) onAudioLevel(level)
            },
            onSpeakingChanged = { speaking ->
                isSpeakingNow = speaking
                if (!active.get()) return@PcmPlayer
                if (speaking) {
                    lastActivityMs = System.currentTimeMillis()
                    onState(OrbState.SPEAKING)
                } else {
                    lastActivityMs = System.currentTimeMillis()
                    onAudioLevel(0f)
                    onState(OrbState.LISTENING)
                }
            }
        )
        player = pcmPlayer
        pcmPlayer.start()

        val recorder = MicRecorder(
            muteInitialMs = JarvisConstants.MIC_MUTE_AFTER_CHIME_MS,
            onChunk = { pcm, level ->
                if (!active.get()) return@MicRecorder
                if (!isSpeakingNow) {
                    onAudioLevel(level)
                    if (level > 0.14f) {
                        lastActivityMs = System.currentTimeMillis()
                    }
                }
                client?.sendPcmAudio(pcm)
            },
            onError = { msg ->
                onTransientError(msg)
                stop()
            }
        )
        mic = recorder

        lastActivityMs = System.currentTimeMillis()
        onState(OrbState.THINKING)
        openSocket(apiKey, prefs.voiceName.value)
        if (!recorder.start()) {
            stop()
            return
        }
        startSilenceWatcher()
    }

    private fun openSocket(apiKey: String, voiceName: String) {
        if (!active.get()) return
        val oldClient = client
        if (oldClient != null) {
            oldClient.getResumptionHandle()?.let { lastResumeHandle = it }
        }
        client = null
        oldClient?.close()

        val liveClient = GeminiLiveClient()
        client = liveClient
        val systemPrompt = PromptBuilder.build(
            userName = prefs.userName.value,
            language = prefs.language.value,
            memoriesBlock = proStore.formatMemoriesForPrompt(),
            replyStyle = prefs.replyStyle.value
        )

        liveClient.connect(
            apiKey = apiKey,
            voiceName = voiceName,
            systemInstruction = systemPrompt,
            includeTools = true,
            resumeHandle = lastResumeHandle,
            listener = object : LiveSocketListener {
                override fun onSetupComplete() {
                    reconnectAttempts = 0
                    lastActivityMs = System.currentTimeMillis()
                    prefs.recordApiCall()
                    if (active.get() && !isSpeakingNow) onState(OrbState.LISTENING)
                    val pending = pendingImagePrompt
                    if (pending != null && active.get()) {
                        pendingImagePrompt = null
                        liveClient.sendImageFrame(pending.first)
                        if (pending.second.isNotBlank()) {
                            liveClient.sendRealtimeText(pending.second)
                        }
                    }
                    val pendingText = pendingTextPrompt
                    if (!pendingText.isNullOrBlank() && active.get()) {
                        pendingTextPrompt = null
                        liveClient.sendRealtimeText(pendingText)
                    }
                    if (prefs.screenVisionEnabled.value && active.get()) {
                        startScreenVisionLoop()
                    }
                }

                override fun onAudioChunk(pcm24k: ByteArray) {
                    if (!active.get()) return
                    lastActivityMs = System.currentTimeMillis()
                    player?.enqueue(pcm24k)
                }

                override fun onInterrupted() {
                    if (!active.get()) return
                    player?.interrupt()
                    lastActivityMs = System.currentTimeMillis()
                    onState(OrbState.LISTENING)
                }

                override fun onTurnComplete() {
                    if (!active.get()) return
                    lastActivityMs = System.currentTimeMillis()
                    if (pendingVoiceSwitch.compareAndSet(true, false)) {
                        val targetVoice = nextVoiceName ?: prefs.voiceName.value
                        scope.launch {
                            var waited = 0
                            while (player?.hasPendingAudio() == true && waited < 4000) {
                                delay(80)
                                waited += 80
                            }
                            if (active.get()) {
                                openSocket(prefs.getApiKey(), targetVoice)
                            }
                        }
                    }
                }

                override fun onToolCall(callId: String, name: String, args: JsonObject) {
                    if (!active.get()) return
                    lastActivityMs = System.currentTimeMillis()
                    activeToolCalls.incrementAndGet()
                    if (!isSpeakingNow) onState(OrbState.THINKING)
                    scope.launch {
                        try {
                            val response = toolDispatcher.dispatch(name, args)
                            tasksChatStore.recordChat("tool", "$name → ${if (response.get("ok")?.asBoolean == true) "ok" else "err"}", prefs.conversationHistoryEnabled.value)
                            onLogUpdated(toolDispatcher.getRecentLogs())
                            lastActivityMs = System.currentTimeMillis()
                            if (active.get()) {
                                liveClient.sendToolResponse(callId, name, response)
                            }
                        } finally {
                            activeToolCalls.decrementAndGet()
                            lastActivityMs = System.currentTimeMillis()
                        }
                    }
                }

                override fun onGoAway() {
                    if (!active.get()) return
                    tryReconnectQuietly("goAway")
                }

                override fun onError(message: String, transient: Boolean) {
                    if (!active.get()) return
                    if (transient && reconnectAttempts < JarvisConstants.MAX_RECONNECT_RETRIES) {
                        tryReconnectQuietly(message)
                    } else {
                        val isBn = prefs.uiLanguage.value != "en"
                        onTransientError(ErrorMessages.friendly(message, isBn))
                        stop()
                    }
                }

                override fun onClosed(code: Int, reason: String) {
                    if (!active.get() || client !== liveClient) return
                    if (code != 1000 && reconnectAttempts < JarvisConstants.MAX_RECONNECT_RETRIES) {
                        tryReconnectQuietly("closed ($code)")
                    } else {
                        stop()
                    }
                }
            }
        )
    }

    private fun tryReconnectQuietly(reason: String) {
        if (!active.get()) return
        if (reconnectAttempts >= JarvisConstants.MAX_RECONNECT_RETRIES) {
            onTransientError(reason)
            stop()
            return
        }
        reconnectAttempts++
        scope.launch {
            delay(450)
            if (active.get()) {
                openSocket(prefs.getApiKey(), prefs.voiceName.value)
            }
        }
    }

    private fun startSilenceWatcher() {
        silenceJob?.cancel()
        silenceJob = scope.launch {
            while (active.get()) {
                delay(500)
                val idleMs = System.currentTimeMillis() - lastActivityMs
                val ready = client?.isSetupReady() == true
                if (ready && activeToolCalls.get() == 0 && !isSpeakingNow &&
                    player?.hasPendingAudio() != true &&
                    idleMs >= JarvisConstants.SILENCE_TIMEOUT_MS
                ) {
                    stop()
                    break
                }
            }
        }
    }

    fun stop() {
        if (!active.compareAndSet(true, false)) return
        silenceJob?.cancel()
        silenceJob = null
        screenVisionJob?.cancel()
        screenVisionJob = null
        pendingImagePrompt = null
        pendingTextPrompt = null

        toolDispatcher.cancelCurrentTask()
        onTaskStatus(null)

        val c = client
        val m = mic
        val p = player
        client = null
        mic = null
        player = null

        c?.close()
        m?.stop()
        p?.stop()
        router.deactivate()

        onAudioLevel(0f)
        onState(OrbState.STANDBY)
        onSessionEnded()
    }

    fun isActive(): Boolean = active.get()
}
