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
import java.util.ArrayDeque
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Generates contextual auto-replies via Gemini REST (using user's BYOK key) with
 * rolling per-sender conversation memory, fast thinking-disabled responses, model fallback,
 * duplicate-message protection, continuous per-contact chat cooldowns, and speakerphone TTS.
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

    data class ReplyResult(
        val text: String,
        val usedAi: Boolean,
        val errorNote: String? = null
    )

    private data class ChatTurn(val fromUser: Boolean, val text: String)

    val SUPPORTED_APPS: List<SupportedApp> = listOf(
        SupportedApp("com.whatsapp", "WhatsApp", "WhatsApp"),
        SupportedApp("com.whatsapp.w4b", "WA Business", "WA Business"),
        SupportedApp("com.facebook.orca", "Messenger", "Messenger"),
        SupportedApp("org.telegram.messenger", "Telegram", "Telegram"),
        SupportedApp("com.imo.android.imoim", "imo", "imo"),
        SupportedApp("com.google.android.apps.messaging", "Messages", "Messages")
    )

    val DEFAULT_APP_PACKAGES: Set<String> = SUPPORTED_APPS.map { it.packageName }.toSet()

    private const val REPLY_COOLDOWN_MS = 60 * 1000L
    private const val CONTINUOUS_COOLDOWN_MS = 60 * 1000L // Strict rule: max 1 reply per minute per sender
    private const val CALL_COOLDOWN_MS = 60 * 1000L
    private const val MAX_HISTORY_TURNS = 6

    const val AI_DISCLOSURE_BN = "আমি Jarvis, রিদয়ের AI সহকারী।"
    const val AI_DISCLOSURE_EN = "I'm Jarvis, Ridoy's AI assistant."

    private val SENSITIVE_KEYWORDS = listOf(
        // OTP / Verification / Passwords
        "otp", "one-time", "verification code", "verify code", "2fa", "passcode", "password",
        "pin code", "cvv", "login code", "security code", "reset code",
        "ওটিপি", "কোড", "ভেরিফিকেশন", "পাসওয়ার্ড", "পাসওয়ার্ড", "পিন", "লগইন",
        // Money / Banking / Payments
        "bkash", "nagad", "rocket", "upay", "bank", "account", "card number", "money", "taka",
        "payment", "transfer", "send money", "cash out", "loan", "balance", "salary",
        "টাকা", "বিকাশ", "নগদ", "রকেট", "উপায়", "ব্যাংক", "কার্ড", "পেমেন্ট", "একাউন্ট", "ব্যালেন্স", "ধার", "সেন্ড মানি",
        // Personal Info
        "nid", "passport", "national id", "birth certificate", "address", "home location",
        "live location", "phone number", "email password", "date of birth",
        "এনআইডি", "পাসপোর্ট", "ঠিকানা", "লোকেশন", "জন্ম তারিখ", "ভোটার আইডি"
    )

    fun isSensitiveMessage(text: String): Boolean {
        val lower = text.lowercase()
        return SENSITIVE_KEYWORDS.any { lower.contains(it) }
    }

    fun ensureAiDisclosure(reply: String, isFirstReplyInChat: Boolean, isBengali: Boolean): String {
        val trimmed = reply.trim()
        if (!isFirstReplyInChat) return trimmed
        val alreadyDisclosed = trimmed.contains("jarvis", ignoreCase = true) &&
            (trimmed.contains("ai", ignoreCase = true) || trimmed.contains("সহকারী"))
        if (alreadyDisclosed) return trimmed
        val prefix = if (isBengali) AI_DISCLOSURE_BN else AI_DISCLOSURE_EN
        return "$prefix $trimmed".take(280)
    }

    fun matchesAllowlist(allowed: Set<String>, senderName: String, phoneNumber: String? = null): Boolean {
        if (allowed.isEmpty()) return false
        val nameLower = senderName.trim().lowercase()
        val digits = phoneNumber?.filter { it.isDigit() }.orEmpty()
        return allowed.any { entry ->
            val e = entry.trim().lowercase()
            val eDigits = entry.filter { it.isDigit() }
            (e.isNotEmpty() && nameLower.isNotEmpty() && (nameLower.contains(e) || e.contains(nameLower))) ||
                (eDigits.length >= 6 && digits.isNotEmpty() && (digits.endsWith(eDigits.takeLast(8)) || eDigits.endsWith(digits.takeLast(8))))
        }
    }
    private val MODEL_URLS = listOf(
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent",
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent"
    )

    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val lastReplyBySender = mutableMapOf<String, Long>()
    private val lastIncomingBySender = mutableMapOf<String, String>()
    private val historyBySender = mutableMapOf<String, ArrayDeque<ChatTurn>>()
    private val lastCallBySender = mutableMapOf<String, Long>()

    @Volatile
    private var activeTts: TextToSpeech? = null

    fun isDuplicateIncoming(key: String, text: String): Boolean {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return true
        synchronized(lastIncomingBySender) {
            val prev = lastIncomingBySender[key]
            if (prev == cleaned) return true
            lastIncomingBySender[key] = cleaned
            if (lastIncomingBySender.size > 150) {
                lastIncomingBySender.clear()
                lastIncomingBySender[key] = cleaned
            }
            return false
        }
    }

    fun canAutoReplySender(
        key: String,
        continuousMode: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val cooldown = if (continuousMode) CONTINUOUS_COOLDOWN_MS else REPLY_COOLDOWN_MS
        synchronized(lastReplyBySender) {
            val prev = lastReplyBySender[key] ?: 0L
            if (nowMs - prev < cooldown) return false
            lastReplyBySender[key] = nowMs
            if (lastReplyBySender.size > 120) {
                val cutoff = nowMs - REPLY_COOLDOWN_MS
                lastReplyBySender.entries.removeAll { it.value < cutoff }
            }
            return true
        }
    }

    fun recordTurn(key: String, fromOtherPerson: Boolean, text: String) {
        val cleaned = text.trim().take(220)
        if (cleaned.isEmpty()) return
        synchronized(historyBySender) {
            val deque = historyBySender.getOrPut(key) { ArrayDeque() }
            deque.addLast(ChatTurn(fromUser = !fromOtherPerson, text = cleaned))
            while (deque.size > MAX_HISTORY_TURNS) {
                deque.removeFirst()
            }
        }
    }

    private fun formatHistory(key: String, senderLabel: String): String {
        synchronized(historyBySender) {
            val deque = historyBySender[key] ?: return ""
            if (deque.isEmpty()) return ""
            return deque.joinToString("\n") { turn ->
                if (turn.fromUser) "You: ${turn.text}" else "$senderLabel: ${turn.text}"
            }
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
        senderKey: String,
        sender: String,
        incomingText: String,
        template: String,
        busyMode: Boolean,
        continuousMode: Boolean = false,
        personaNote: String = "",
        isFirstReplyInChat: Boolean = false
    ): ReplyResult {
        val isBn = replyLanguage.lowercase() != "en"
        val fallback = template.trim().ifEmpty {
            if (isBn) "$AI_DISCLOSURE_BN তিনি এখন ব্যস্ত।" else "$AI_DISCLOSURE_EN He is busy right now."
        }
        val safeFallback = ensureAiDisclosure(fallback, isFirstReplyInChat, isBn)
        if (!useAi || apiKey.isBlank()) {
            return ReplyResult(safeFallback, usedAi = false, errorNote = if (apiKey.isBlank()) "no_api_key" else "template_mode")
        }

        val langHint = when (replyLanguage.lowercase()) {
            "bn" -> "Reply in natural, warm Bengali (বাংলা)."
            "en" -> "Reply in natural, concise English."
            else -> "Reply in the EXACT same language as the sender's latest message (Bengali script, Banglish, or English)."
        }
        val modeHint = when {
            continuousMode -> "You are actively chatting with $sender on behalf of the user. Keep the conversation natural, friendly, and relevant to the recent chat history. Do not repeat the exact same busy phrase every time."
            busyMode -> "The user is currently BUSY and cannot attend right now; reply politely and mention they will respond soon."
            else -> "The user is temporarily away; keep the reply friendly, brief, and helpful."
        }
        val historyBlock = formatHistory(senderKey, sender.ifBlank { "Contact" })
        val noteLine = if (personaNote.isNotBlank()) "- Extra user instruction: ${personaNote.take(180)}\n" else ""

        val prompt = buildString {
            appendLine("You are Jarvis replying on behalf of the user to a $appLabel message.")
            appendLine("Sender: ${sender.ifBlank { appLabel }}")
            if (historyBlock.isNotBlank()) {
                appendLine("Recent chat:")
                appendLine(historyBlock)
            }
            appendLine("Latest message: \"$incomingText\"")
            appendLine("Rules:")
            appendLine("- $langHint")
            appendLine("- $modeHint")
            if (noteLine.isNotEmpty()) append(noteLine)
            appendLine("- 1 to 2 short natural sentences (under 180 characters).")
            appendLine("- Do NOT promise payments, passwords, OTP codes, exact dates, or sensitive commitments.")
            appendLine("- Output ONLY the reply text, no quotes or labels.")
        }.trim()

        var lastErr = "ai_failed"
        for ((index, url) in MODEL_URLS.withIndex()) {
            try {
                val part = JsonObject().apply { addProperty("text", prompt) }
                val content = JsonObject().apply {
                    add("parts", JsonArray().apply { add(part) })
                }
                val genConfig = JsonObject().apply {
                    addProperty("temperature", if (continuousMode) 0.7 else 0.5)
                    addProperty("maxOutputTokens", 240)
                    // Disable hidden reasoning tokens on 2.5 Flash so Bengali output is fast & never truncated
                    if (index == 0) {
                        add("thinkingConfig", JsonObject().apply {
                            addProperty("thinkingBudget", 0)
                        })
                    }
                }
                val bodyJson = JsonObject().apply {
                    add("contents", JsonArray().apply { add(content) })
                    add("generationConfig", genConfig)
                }

                val req = Request.Builder()
                    .url("$url?key=${apiKey.trim()}")
                    .post(gson.toJson(bodyJson).toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastErr = "http_${resp.code}"
                        return@use
                    }
                    val raw = resp.body?.string().orEmpty()
                    val root = gson.fromJson(raw, JsonObject::class.java)
                    val text = root?.getAsJsonArray("candidates")
                        ?.firstOrNull()?.asJsonObject
                        ?.getAsJsonObject("content")
                        ?.getAsJsonArray("parts")
                        ?.firstOrNull()?.asJsonObject
                        ?.get("text")?.asString
                        ?.trim()
                        ?.trim('"', '“', '”')
                    if (!text.isNullOrBlank()) {
                        val finalText = ensureAiDisclosure(text.take(220), isFirstReplyInChat, isBn)
                        return ReplyResult(finalText, usedAi = true)
                    } else {
                        lastErr = "empty_response"
                    }
                }
            } catch (e: Exception) {
                lastErr = e.javaClass.simpleName
            }
        }
        return ReplyResult(safeFallback, usedAi = false, errorNote = lastErr)
    }

    /**
     * Switches audio to speakerphone and speaks the busy message out loud via Android TTS.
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
