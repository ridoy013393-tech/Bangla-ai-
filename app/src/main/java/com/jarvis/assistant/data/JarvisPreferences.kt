package com.jarvis.assistant.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.jarvis.assistant.tools.BlockedApps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stores API key strictly inside EncryptedSharedPreferences (never logged or hardcoded),
 * and non-sensitive UI/assistant preferences in private SharedPreferences.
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

    private val _bootAutoStart = MutableStateFlow(uiPrefs.getBoolean(KEY_BOOT_AUTO_START, true))
    val bootAutoStart: StateFlow<Boolean> = _bootAutoStart.asStateFlow()

    private val _darkTheme = MutableStateFlow(uiPrefs.getBoolean(KEY_DARK_THEME, true))
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    private val _userName = MutableStateFlow(uiPrefs.getString(KEY_USER_NAME, "") ?: "")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _language = MutableStateFlow(uiPrefs.getString(KEY_LANGUAGE, "auto") ?: "auto")
    val language: StateFlow<String> = _language.asStateFlow()

    private val _uiLanguage = MutableStateFlow(uiPrefs.getString(KEY_UI_LANGUAGE, "bn") ?: "bn")
    val uiLanguage: StateFlow<String> = _uiLanguage.asStateFlow()

    private val _customBlockedPackages = MutableStateFlow(
        (uiPrefs.getStringSet(KEY_CUSTOM_BLOCKED, emptySet()) ?: emptySet()).toSet()
    )
    val customBlockedPackages: StateFlow<Set<String>> = _customBlockedPackages.asStateFlow()

    init {
        BlockedApps.setCustomBlockedPackages(_customBlockedPackages.value)
    }

    fun getApiKey(): String = securePrefs.getString(KEY_API_KEY, "")?.trim() ?: ""

    fun setApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        securePrefs.edit { putString(KEY_API_KEY, cleaned) }
        _hasApiKey.value = cleaned.isNotBlank()
        _maskedApiKey.value = formatMaskedKey(cleaned)
    }

    fun clearApiKey() {
        securePrefs.edit { remove(KEY_API_KEY) }
        _hasApiKey.value = false
        _maskedApiKey.value = "not set"
    }

    fun setVoiceName(name: String): Boolean {
        val normalized = JarvisVoices.normalize(name) ?: return false
        uiPrefs.edit { putString(KEY_VOICE, normalized) }
        _voiceName.value = normalized
        return true
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_WAKE_WORD, enabled) }
        _wakeWordEnabled.value = enabled
    }

    fun setBootAutoStart(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_BOOT_AUTO_START, enabled) }
        _bootAutoStart.value = enabled
    }

    fun setDarkTheme(dark: Boolean) {
        uiPrefs.edit { putBoolean(KEY_DARK_THEME, dark) }
        _darkTheme.value = dark
    }

    fun setUserName(name: String) {
        val cleaned = name.trim().take(40)
        uiPrefs.edit { putString(KEY_USER_NAME, cleaned) }
        _userName.value = cleaned
    }

    fun setLanguage(lang: String) {
        val cleaned = when (lang.trim().lowercase()) {
            "bn", "bengali", "bangla" -> "bn"
            "en", "english" -> "en"
            else -> "auto"
        }
        uiPrefs.edit { putString(KEY_LANGUAGE, cleaned) }
        _language.value = cleaned
    }

    fun setUiLanguage(lang: String) {
        val cleaned = if (lang.equals("en", ignoreCase = true)) "en" else "bn"
        uiPrefs.edit { putString(KEY_UI_LANGUAGE, cleaned) }
        _uiLanguage.value = cleaned
    }

    fun toggleCustomBlockedPackage(pkg: String) {
        val next = _customBlockedPackages.value.toMutableSet()
        if (!next.add(pkg)) next.remove(pkg)
        uiPrefs.edit { putStringSet(KEY_CUSTOM_BLOCKED, next) }
        _customBlockedPackages.value = next.toSet()
        BlockedApps.setCustomBlockedPackages(_customBlockedPackages.value)
    }

    fun wasBatteryPromptShown(): Boolean = uiPrefs.getBoolean(KEY_BATTERY_PROMPT_SHOWN, false)

    fun markBatteryPromptShown() {
        uiPrefs.edit { putBoolean(KEY_BATTERY_PROMPT_SHOWN, true) }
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
        private const val KEY_BOOT_AUTO_START = "boot_auto_start"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_UI_LANGUAGE = "ui_language"
        private const val KEY_CUSTOM_BLOCKED = "custom_blocked_packages"
        private const val KEY_BATTERY_PROMPT_SHOWN = "battery_prompt_shown"
    }
}
