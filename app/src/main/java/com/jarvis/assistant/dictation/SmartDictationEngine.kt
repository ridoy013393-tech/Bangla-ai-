package com.jarvis.assistant.dictation

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Smart voice dictation engine powered by the user's BYOK Gemini API key.
 * Cleans up stutters/fillers, resolves mid-sentence self-corrections
 * (e.g. "আমার ক্লাস চারটায় না আমার ক্লাস তিনটায়" -> "আমার ক্লাস তিনটায়।"),
 * fixes punctuation, and optionally translates spoken Bengali (or any input)
 * directly into any chosen output language.
 */
object SmartDictationEngine {

    const val TARGET_SAME = "same"
    const val TARGET_CUSTOM = "custom"

    const val TONE_NATURAL = "natural"
    const val TONE_FORMAL = "formal"
    const val TONE_CASUAL = "casual"
    const val TONE_CONCISE = "concise"

    data class LanguageOption(
        val code: String,
        val shortBadge: String,
        val labelBn: String,
        val labelEn: String,
        val promptName: String
    )

    data class SourceLanguageOption(
        val bcp47: String,
        val shortBadge: String,
        val labelBn: String,
        val labelEn: String
    )

    data class PolishResult(
        val text: String,
        val usedAi: Boolean,
        val errorNote: String? = null
    )

    val SOURCE_LANGUAGES: List<SourceLanguageOption> = listOf(
        SourceLanguageOption("bn-BD", "বাং", "বাংলা", "Bengali"),
        SourceLanguageOption("en-US", "EN", "English", "English"),
        SourceLanguageOption("hi-IN", "हिं", "हिन्दी", "Hindi"),
        SourceLanguageOption("ar-SA", "AR", "العربية", "Arabic")
    )

    val TARGET_LANGUAGES: List<LanguageOption> = listOf(
        LanguageOption(TARGET_SAME, "অটো", "একই ভাষা", "Same", "the exact same language spoken"),
        LanguageOption("bn", "বাং", "বাংলা", "Bengali", "natural Bengali (বাংলা script)"),
        LanguageOption("en", "EN", "English", "English", "natural English"),
        LanguageOption("ar", "AR", "العربية", "Arabic", "natural Arabic (العربية script)"),
        LanguageOption("hi", "HI", "हिन्दी", "Hindi", "natural Hindi (हिन्दी script)"),
        LanguageOption("ur", "UR", "اردو", "Urdu", "natural Urdu (اردو script)"),
        LanguageOption("es", "ES", "Español", "Spanish", "natural Spanish"),
        LanguageOption("fr", "FR", "Français", "French", "natural French"),
        LanguageOption("de", "DE", "Deutsch", "German", "natural German"),
        LanguageOption("ja", "JA", "日本語", "Japanese", "natural Japanese"),
        LanguageOption("ko", "KO", "한국어", "Korean", "natural Korean"),
        LanguageOption("tr", "TR", "Türkçe", "Turkish", "natural Turkish"),
        LanguageOption("pt", "PT", "Português", "Portuguese", "natural Portuguese"),
        LanguageOption("zh", "ZH", "中文", "Chinese", "natural Simplified Chinese"),
        LanguageOption(TARGET_CUSTOM, "🌐", "অন্য ভাষা", "Custom", "")
    )

    val QUICK_CYCLE_CODES: List<String> = listOf(TARGET_SAME, "bn", "en", "ar", "hi")

    private val MODEL_URLS = listOf(
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent",
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent"
    )

    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    fun findTargetOption(code: String): LanguageOption =
        TARGET_LANGUAGES.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: TARGET_LANGUAGES.first()

    fun badgeForTarget(code: String, customLanguage: String): String {
        if (code == TARGET_CUSTOM) {
            val cleaned = customLanguage.trim()
            return if (cleaned.isNotEmpty()) cleaned.take(3).uppercase() else "🌐"
        }
        return findTargetOption(code).shortBadge
    }

    fun nextQuickTargetCode(currentCode: String): String {
        val idx = QUICK_CYCLE_CODES.indexOfFirst { it.equals(currentCode, ignoreCase = true) }
        return if (idx == -1) QUICK_CYCLE_CODES.first()
        else QUICK_CYCLE_CODES[(idx + 1) % QUICK_CYCLE_CODES.size]
    }

    fun resolveTargetLanguagePrompt(targetCode: String, customLanguage: String): String {
        if (targetCode == TARGET_CUSTOM) {
            val custom = customLanguage.trim()
            if (custom.isNotEmpty()) return "natural $custom"
        }
        val opt = findTargetOption(targetCode)
        return opt.promptName.ifBlank { "the exact same language spoken" }
    }

    fun buildPolishPrompt(
        rawTranscript: String,
        targetCode: String,
        customLanguage: String,
        smartCorrect: Boolean,
        tone: String
    ): String {
        val targetLangDesc = resolveTargetLanguagePrompt(targetCode, customLanguage)
        val isTranslating = targetCode != TARGET_SAME &&
            !(targetCode == TARGET_CUSTOM && customLanguage.isBlank())

        val toneLine = when (tone.lowercase()) {
            TONE_FORMAL -> "Use a polite, formal, professional tone suitable for work or teachers."
            TONE_CASUAL -> "Use a warm, friendly, everyday messaging tone."
            TONE_CONCISE -> "Keep it crisp and brief without losing any key meaning."
            else -> "Keep the speaker's natural voice and intent."
        }

        return buildString {
            appendLine("You are a smart voice-typing editor.")
            appendLine("Turn the raw speech transcript below into clean, ready-to-send text.")
            appendLine()
            appendLine("Rules:")
            if (smartCorrect) {
                appendLine("1. SELF-CORRECTION (CRITICAL): If the speaker corrects themselves mid-sentence, keep ONLY the final corrected version and completely drop the mistaken part.")
                appendLine("   Examples:")
                appendLine("   - \"আমার ক্লাস চারটায় না আমার ক্লাস তিনটায়\" -> \"আমার ক্লাস তিনটায়।\"")
                appendLine("   - \"কালকে দেখা হবে সরি পরশু দেখা হবে\" -> \"পরশু দেখা হবে।\"")
                appendLine("   - \"Send 500 taka, wait no, 300 taka\" -> \"Send 300 taka.\"")
                appendLine("2. Remove fillers, stutters, and false starts (e.g., \"উম\", \"আআ\", \"হুম\", \"মানে মানে\", \"um\", \"uh\").")
                appendLine("3. Fix obvious speech-to-text errors, spelling, spacing, and add natural punctuation (। for Bengali, . ? , for Latin/others).")
            } else {
                appendLine("1. Preserve the spoken words faithfully with clean spacing and punctuation only.")
            }
            if (isTranslating) {
                appendLine("4. TRANSLATION: Translate the final cleaned meaning accurately into $targetLangDesc.")
            } else {
                appendLine("4. Output in $targetLangDesc.")
            }
            appendLine("5. $toneLine")
            appendLine("6. Preserve exact names, phone numbers, dates, times, and numbers (after applying any self-correction).")
            appendLine("7. Output ONLY the final text. No quotes, no explanations, no labels, no markdown.")
            appendLine()
            appendLine("Raw transcript:")
            append(rawTranscript.trim())
        }
    }

    /**
     * Lightweight deterministic cleanup used when offline or when no API key is configured.
     */
    fun offlineQuickCleanup(rawText: String): String {
        var text = rawText.trim().replace(Regex("\\s+"), " ")
        if (text.isEmpty()) return ""
        // Remove consecutive duplicate words ("আমি আমি যাবো" -> "আমি যাবো")
        val words = text.split(" ")
        val deduped = ArrayList<String>(words.size)
        for (w in words) {
            val prev = deduped.lastOrNull()
            if (prev != null && prev.equals(w, ignoreCase = true) && w.length > 1) {
                continue
            }
            deduped.add(w)
        }
        text = deduped.joinToString(" ")
        text = text.replace(Regex("\\s+([,.?!।;:])"), "$1")
        return text.trim()
    }

    fun sanitizeModelOutput(raw: String): String {
        var cleaned = raw.trim()
        if (cleaned.startsWith("```") && cleaned.endsWith("```") && cleaned.length >= 6) {
            cleaned = cleaned.removePrefix("```").removeSuffix("```").trim()
        }
        if ((cleaned.startsWith("\"") && cleaned.endsWith("\"")) ||
            (cleaned.startsWith("“") && cleaned.endsWith("”")) ||
            (cleaned.startsWith("'") && cleaned.endsWith("'"))
        ) {
            if (cleaned.length >= 2) {
                cleaned = cleaned.substring(1, cleaned.length - 1).trim()
            }
        }
        return cleaned
    }

    fun polishAndTranslateBlocking(
        apiKey: String,
        rawTranscript: String,
        targetCode: String,
        customLanguage: String,
        smartCorrect: Boolean,
        tone: String,
        onApiCall: (() -> Unit)? = null
    ): PolishResult {
        val cleanedInput = offlineQuickCleanup(rawTranscript)
        if (cleanedInput.isEmpty()) {
            return PolishResult("", usedAi = false, errorNote = "empty")
        }

        val needsTranslation = targetCode != TARGET_SAME &&
            !(targetCode == TARGET_CUSTOM && customLanguage.isBlank())

        // Skip network call if smart correction is disabled AND no translation is needed
        if (!smartCorrect && !needsTranslation) {
            return PolishResult(cleanedInput, usedAi = false)
        }

        if (apiKey.isBlank()) {
            return PolishResult(cleanedInput, usedAi = false, errorNote = "no_api_key")
        }

        val prompt = buildPolishPrompt(
            rawTranscript = rawTranscript,
            targetCode = targetCode,
            customLanguage = customLanguage,
            smartCorrect = smartCorrect,
            tone = tone
        )

        var lastError = "ai_failed"
        for ((index, url) in MODEL_URLS.withIndex()) {
            try {
                val part = JsonObject().apply { addProperty("text", prompt) }
                val content = JsonObject().apply {
                    add("parts", JsonArray().apply { add(part) })
                }
                val genConfig = JsonObject().apply {
                    addProperty("temperature", 0.2)
                    addProperty("maxOutputTokens", 1024)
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
                        lastError = "http_${resp.code}"
                        return@use
                    }
                    val raw = resp.body?.string().orEmpty()
                    val root = gson.fromJson(raw, JsonObject::class.java)
                    val out = root?.getAsJsonArray("candidates")
                        ?.firstOrNull()?.asJsonObject
                        ?.getAsJsonObject("content")
                        ?.getAsJsonArray("parts")
                        ?.firstOrNull()?.asJsonObject
                        ?.get("text")?.asString
                    if (!out.isNullOrBlank()) {
                        onApiCall?.invoke()
                        return PolishResult(sanitizeModelOutput(out), usedAi = true)
                    } else {
                        lastError = "empty_response"
                    }
                }
            } catch (e: Exception) {
                lastError = e.javaClass.simpleName
            }
        }
        return PolishResult(cleanedInput, usedAi = false, errorNote = lastError)
    }
}
