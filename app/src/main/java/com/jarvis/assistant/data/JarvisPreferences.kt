package com.jarvis.assistant.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stores API key strictly inside EncryptedSharedPreferences (never logged or hardcoded),
 * and non-sensitive UI preferences in private SharedPreferences.
 */
class JarvisPreferences(context: Context) {

    private val appContext = context.applicationContext

    private val securePrefs: SharedPreferences = createSecurePrefs(appContext)
    private val uiPrefs: SharedPreferences =
        appContext.getSharedPreferences(UI_PREFS_NAME, Context.MODE_PRIVATE)

    private val _hasApiKey = MutableStateFlow(getApiKey().isNotBlank())
    val hasApiKey: StateFlow<Boolean> = _hasApiKey.asStateFlow()

    private val _maskedApiKey = MutableStateFlow(formatMaskedKey(getApiKey()))
    val maskedApiKey: StateFlow<String> = _maskedApiKey.asStateFlow()

    private val _voiceName = MutableStateFlow(
        JarvisVoices.normalize(uiPrefs.getString(KEY_VOICE, JarvisVoices.DEFAULT_VOICE))
            ?: JarvisVoices.DEFAULT_VOICE
    )
    val voiceName: StateFlow<String> = _voiceName.asStateFlow()

    private val _wakeWordEnabled = MutableStateFlow(uiPrefs.getBoolean(KEY_WAKE_WORD, true))
    val wakeWordEnabled: StateFlow<Boolean> = _wakeWordEnabled.asStateFlow()

    private val _darkTheme = MutableStateFlow(uiPrefs.getBoolean(KEY_DARK_THEME, true))
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    private val _userName = MutableStateFlow(uiPrefs.getString(KEY_USER_NAME, "") ?: "")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _language = MutableStateFlow(uiPrefs.getString(KEY_LANGUAGE, "auto") ?: "auto")
    val language: StateFlow<String> = _language.asStateFlow()

    fun getApiKey(): String = securePrefs.getString(KEY_API_KEY, "")?.trim() ?: ""

    fun setApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        securePrefs.edit().putString(KEY_API_KEY, cleaned).apply()
        _hasApiKey.value = cleaned.isNotBlank()
        _maskedApiKey.value = formatMaskedKey(cleaned)
    }

    fun clearApiKey() {
        securePrefs.edit().remove(KEY_API_KEY).apply()
        _hasApiKey.value = false
        _maskedApiKey.value = "not set"
    }

    fun setVoiceName(name: String): Boolean {
        val normalized = JarvisVoices.normalize(name) ?: return false
        uiPrefs.edit().putString(KEY_VOICE, normalized).apply()
        _voiceName.value = normalized
        return true
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        uiPrefs.edit().putBoolean(KEY_WAKE_WORD, enabled).apply()
        _wakeWordEnabled.value = enabled
    }

    fun setDarkTheme(dark: Boolean) {
        uiPrefs.edit().putBoolean(KEY_DARK_THEME, dark).apply()
        _darkTheme.value = dark
    }

    fun setUserName(name: String) {
        val cleaned = name.trim()
        uiPrefs.edit().putString(KEY_USER_NAME, cleaned).apply()
        _userName.value = cleaned
    }

    fun setLanguage(lang: String) {
        val cleaned = lang.trim().ifBlank { "auto" }
        uiPrefs.edit().putString(KEY_LANGUAGE, cleaned).apply()
        _language.value = cleaned
    }

    fun wasBatteryPromptShown(): Boolean = uiPrefs.getBoolean(KEY_BATTERY_PROMPT_SHOWN, false)

    fun markBatteryPromptShown() {
        uiPrefs.edit().putBoolean(KEY_BATTERY_PROMPT_SHOWN, true).apply()
    }

    private fun formatMaskedKey(key: String): String {
        if (key.isBlank()) return "not set"
        return if (key.length <= 4) {
            "........$key"
        } else {
            "........${key.takeLast(4)}"
        }
    }

    private fun createSecurePrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                SECURE_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            // In rare keystore corruption/migration cases, recreate encrypted store cleanly
            context.deleteSharedPreferences(SECURE_PREFS_NAME)
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                SECURE_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }
    }

    companion object {
        private const val SECURE_PREFS_NAME = "jarvis_secure_prefs"
        private const val UI_PREFS_NAME = "jarvis_ui_prefs"
        private const val KEY_API_KEY = "gemini_api_key"
        private const val KEY_VOICE = "voice_name"
        private const val KEY_WAKE_WORD = "wake_word_enabled"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_BATTERY_PROMPT_SHOWN = "battery_prompt_shown"
    }
}
