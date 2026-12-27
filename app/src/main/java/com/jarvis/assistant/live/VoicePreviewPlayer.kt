package com.jarvis.assistant.live

import com.google.gson.JsonObject
import com.jarvis.assistant.audio.PcmPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Plays a live voice preview from Gemini Live when tapping "play" in VoicePickerScreen.
 */
class VoicePreviewPlayer {
    @Volatile
    private var client: GeminiLiveClient? = null
    @Volatile
    private var player: PcmPlayer? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    fun preview(
        apiKey: String,
        voiceName: String,
        onState: (String?) -> Unit
    ) {
        stop()
        if (apiKey.isBlank()) {
            onState("add your api key in settings")
            return
        }

        val pcmPlayer = PcmPlayer()
        val liveClient = GeminiLiveClient()
        player = pcmPlayer
        client = liveClient
        pcmPlayer.start()
        onState("previewing $voiceName")

        liveClient.connect(
            apiKey = apiKey,
            voiceName = voiceName,
            systemInstruction = "You are Jarvis. Speak naturally.",
            includeTools = false,
            listener = object : LiveSocketListener {
                override fun onSetupComplete() {
                    liveClient.sendUserText("Say only: Hi, this is my new voice.", endOfTurn = true)
                }

                override fun onAudioChunk(pcm24k: ByteArray) {
                    pcmPlayer.enqueue(pcm24k)
                }

                override fun onInterrupted() {
                    pcmPlayer.interrupt()
                }

                override fun onTurnComplete() {
                    scope.launch {
                        // Wait for audio buffer to finish playing cleanly
                        var waited = 0
                        while (pcmPlayer.hasPendingAudio() && waited < 6000) {
                            delay(100)
                            waited += 100
                        }
                        delay(200)
                        if (client === liveClient) {
                            stop()
                            onState(null)
                        }
                    }
                }

                override fun onToolCall(callId: String, name: String, args: JsonObject) {}

                override fun onGoAway() {
                    stop()
                    onState(null)
                }

                override fun onError(message: String, transient: Boolean) {
                    stop()
                    onState(message)
                }

                override fun onClosed(code: Int, reason: String) {
                    if (client === liveClient) {
                        stop()
                        onState(null)
                    }
                }
            }
        )
    }

    fun stop() {
        val c = client
        val p = player
        client = null
        player = null
        c?.close()
        p?.stop()
    }
}
