package com.jarvis.assistant.automation

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Generates contextual auto-replies via Gemini REST (using user's BYOK key) with safe
 * template fallback, enforces per-sender cooldowns to prevent reply loops, and provides
 * optional speakerphone TTS announcements for busy-mode calls.
 */
object AutoReplyEngine {

    const val CALL_ACTION_DECLINE_REPLY = "decline_and_reply"
    const val CALL_ACTION_NOTIFY_REPLY = "notify_and_reply"
    const val CALL_ACTION_ANSWER_SPEAKER_TTS = "answer_speaker_tts"

    data class SupportedApp(
        val packageName: String,
        val labelBn: String,
        val labelEn: String
    )

    val SUPPORTED_APPS: List<SupportedApp> = listOf(
        SupportedApp("com.whatsapp", "WhatsApp", "WhatsApp"),
        SupportedApp("com.whatsapp.w4b", "WA Business", "WA Business"),
        SupportedApp("com.facebook.orca", "Messenger", "Messenger"),
        SupportedApp("org.telegram.messenger", "Telegram", "Telegram"),
        SupportedApp("com.imo.android.imoim", "imo", "imo"),
        SupportedApp("com.google.android.apps.messaging", "Messages", "Messages")
    )

    val DEFAULT_APP_PACKAGES: Set<String> = SUPPORTED_APPS.map { it.packageName }.toSet()

    private const val REPLY_COOLDOWN_MS = 3 * 60 * 1000L
    private const val CALL_COOLDOWN_MS = 25 * 1000L
    private const val REST_MODEL_URL =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"

    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val lastReplyBySender = mutableMapOf<String, Long>()
    private val lastCallBySender = mutableMapOf<String, Long>()

    @Volatile
    private var activeTts: TextToSpeech? = null

    fun canAutoReplySender(key: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        synchronized(lastReplyBySender) {
            val prev = lastReplyBySender[key] ?: 0L
            if (nowMs - prev < REPLY_COOLDOWN_MS) return false
            lastReplyBySender[key] = nowMs
            if (lastReplyBySender.size > 120) {
                val cutoff = nowMs - REPLY_COOLDOWN_MS
                lastReplyBySender.entries.removeAll { it.value < cutoff }
            }
            return true
        }
    }

    fun canHandleCall(key: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        synchronized(lastCallBySender) {
            val prev = lastCallBySender[key] ?: 0L
            if (nowMs - prev < CALL_COOLDOWN_MS) return false
            lastCallBySender[key] = nowMs
            if (lastCallBySender.size > 60) {
                val cutoff = nowMs - CALL_COOLDOWN_MS
                lastCallBySender.entries.removeAll { it.value < cutoff }
            }
            return true
        }
    }

    fun generateReplyBlocking(
        apiKey: String,
        useAi: Boolean,
        replyLanguage: String,
        appLabel: String,
        sender: String,
        incomingText: String,
        template: String,
        busyMode: Boolean
    ): String {
        val fallback = template.trim().ifEmpty { "এখন একটু ব্যস্ত আছি, পরে রিপ্লাই দিচ্ছি।" }
        if (!useAi || apiKey.isBlank()) return fallback

        return try {
            val langHint = when (replyLanguage.lowercase()) {
                "bn" -> "Reply in natural, polite Bengali (বাংলা)."
                "en" -> "Reply in natural, concise English."
                else -> "Reply in the exact same language as the incoming message (Bengali/Banglish or English)."
            }
            val busyHint = if (busyMode) {
                "The user is currently BUSY and cannot attend right now; mention briefly they will respond soon."
            } else {
                "The user is temporarily away; keep the reply friendly, brief, and helpful."
            }
            val prompt = """
                You are Jarvis replying on behalf of the user to a $appLabel message.
                Sender: $sender
                Message: "$incomingText"
                Rules:
                - $langHint
                - $busyHint
                - Maximum 1 short sentence (under 140 characters).
                - Do NOT promise payments, passwords, codes, dates, or sensitive commitments.
                - Output ONLY the reply text, no quotes or labels.
            """.trimIndent()

            val part = JsonObject().apply { addProperty("text", prompt) }
            val content = JsonObject().apply {
                add("parts", JsonArray().apply { add(part) })
            }
            val bodyJson = JsonObject().apply {
                add("contents", JsonArray().apply { add(content) })
                add("generationConfig", JsonObject().apply {
                    addProperty("temperature", 0.5)
                    addProperty("maxOutputTokens", 80)
                })
            }

            val req = Request.Builder()
                .url("$REST_MODEL_URL?key=${apiKey.trim()}")
                .post(gson.toJson(bodyJson).toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return fallback
                val raw = resp.body?.string().orEmpty()
                val root = gson.fromJson(raw, JsonObject::class.java) ?: return fallback
                val text = root.getAsJsonArray("candidates")
                    ?.firstOrNull()?.asJsonObject
                    ?.getAsJsonObject("content")
                    ?.getAsJsonArray("parts")
                    ?.firstOrNull()?.asJsonObject
                    ?.get("text")?.asString
                    ?.trim()
                    ?.trim('"')
                if (text.isNullOrBlank()) fallback else text.take(220)
            }
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * Switches audio to speakerphone and speaks the busy message out loud via Android TTS.
     * Note: Android prohibits direct uplink audio injection into VoIP/cellular calls on non-root
     * devices, so the caller hears this through the phone's microphone in speakerphone mode.
     */
    fun speakBusyAnnouncement(context: Context, message: String, isBengali: Boolean) {
        val appContext = context.applicationContext
        val spoken = message.trim().ifEmpty { "আমি এখন ব্যস্ত আছি, পরে কল দেব।" }
        Handler(Looper.getMainLooper()).post {
            try {
                val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                @Suppress("DEPRECATION")
                audio.isSpeakerphoneOn = true
                val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, maxVol, 0)

                activeTts?.stop()
                activeTts?.shutdown()
                var tts: TextToSpeech? = null
                tts = TextToSpeech(appContext) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        val preferred = if (isBengali) Locale.forLanguageTag("bn-BD") else Locale.US
                        val res = tts?.setLanguage(preferred)
                        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                            tts?.setLanguage(Locale.getDefault())
                        }
                        tts?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "jarvis_busy_call")
                    }
                }
                activeTts = tts
            } catch (_: Exception) {
            }
        }
    }
}
