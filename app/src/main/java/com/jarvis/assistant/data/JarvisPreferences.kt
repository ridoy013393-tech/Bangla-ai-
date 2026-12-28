package com.jarvis.assistant.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.jarvis.assistant.automation.AutoReplyEngine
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

    private val _busyModeEnabled = MutableStateFlow(uiPrefs.getBoolean(KEY_BUSY_MODE, false))
    val busyModeEnabled: StateFlow<Boolean> = _busyModeEnabled.asStateFlow()

    private val _autoReplyEnabled = MutableStateFlow(uiPrefs.getBoolean(KEY_AUTO_REPLY, false))
    val autoReplyEnabled: StateFlow<Boolean> = _autoReplyEnabled.asStateFlow()

    private val _autoReplyAiMode = MutableStateFlow(uiPrefs.getBoolean(KEY_AUTO_REPLY_AI, true))
    val autoReplyAiMode: StateFlow<Boolean> = _autoReplyAiMode.asStateFlow()

    private val _skipGroupChats = MutableStateFlow(uiPrefs.getBoolean(KEY_SKIP_GROUPS, true))
    val skipGroupChats: StateFlow<Boolean> = _skipGroupChats.asStateFlow()

    private val _autoReplyApps = MutableStateFlow(
        (uiPrefs.getStringSet(KEY_AUTO_REPLY_APPS, AutoReplyEngine.DEFAULT_APP_PACKAGES)
            ?: AutoReplyEngine.DEFAULT_APP_PACKAGES).toSet()
    )
    val autoReplyApps: StateFlow<Set<String>> = _autoReplyApps.asStateFlow()

    private val _autoReplyTemplate = MutableStateFlow(
        uiPrefs.getString(KEY_AUTO_REPLY_TEMPLATE, DEFAULT_REPLY_TEMPLATE) ?: DEFAULT_REPLY_TEMPLATE
    )
    val autoReplyTemplate: StateFlow<String> = _autoReplyTemplate.asStateFlow()

    private val _busyCallAction = MutableStateFlow(
        uiPrefs.getString(KEY_BUSY_CALL_ACTION, AutoReplyEngine.CALL_ACTION_DECLINE_REPLY)
            ?: AutoReplyEngine.CALL_ACTION_DECLINE_REPLY
    )
    val busyCallAction: StateFlow<String> = _busyCallAction.asStateFlow()

    private val _busyCallMessage = MutableStateFlow(
        uiPrefs.getString(KEY_BUSY_CALL_MESSAGE, DEFAULT_BUSY_CALL_MESSAGE) ?: DEFAULT_BUSY_CALL_MESSAGE
    )
    val busyCallMessage: StateFlow<String> = _busyCallMessage.asStateFlow()

    private val _excludedContacts = MutableStateFlow(
        uiPrefs.getString(KEY_EXCLUDED_CONTACTS, "") ?: ""
    )
    val excludedContacts: StateFlow<String> = _excludedContacts.asStateFlow()

    private val _vipContacts = MutableStateFlow(
        uiPrefs.getString(KEY_VIP_CONTACTS, "") ?: ""
    )
    val vipContacts: StateFlow<String> = _vipContacts.asStateFlow()

    private val _allowRepeatCalls = MutableStateFlow(uiPrefs.getBoolean(KEY_ALLOW_REPEAT_CALLS, true))
    val allowRepeatCalls: StateFlow<Boolean> = _allowRepeatCalls.asStateFlow()

    private val _announceNotifications = MutableStateFlow(uiPrefs.getBoolean(KEY_ANNOUNCE_NOTIFS, false))
    val announceNotifications: StateFlow<Boolean> = _announceNotifications.asStateFlow()

    private val _floatingOrbEnabled = MutableStateFlow(uiPrefs.getBoolean(KEY_FLOATING_ORB, false))
    val floatingOrbEnabled: StateFlow<Boolean> = _floatingOrbEnabled.asStateFlow()

    private val _defaultCity = MutableStateFlow(uiPrefs.getString(KEY_DEFAULT_CITY, "Dhaka") ?: "Dhaka")
    val defaultCity: StateFlow<String> = _defaultCity.asStateFlow()

    private val _githubRepo = MutableStateFlow(uiPrefs.getString(KEY_GITHUB_REPO, "") ?: "")
    val githubRepo: StateFlow<String> = _githubRepo.asStateFlow()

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

    fun setBusyModeEnabled(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_BUSY_MODE, enabled) }
        _busyModeEnabled.value = enabled
    }

    fun setAutoReplyEnabled(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_AUTO_REPLY, enabled) }
        _autoReplyEnabled.value = enabled
    }

    fun setAutoReplyAiMode(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_AUTO_REPLY_AI, enabled) }
        _autoReplyAiMode.value = enabled
    }

    fun setSkipGroupChats(skip: Boolean) {
        uiPrefs.edit { putBoolean(KEY_SKIP_GROUPS, skip) }
        _skipGroupChats.value = skip
    }

    fun toggleAutoReplyApp(pkg: String) {
        val next = _autoReplyApps.value.toMutableSet()
        if (!next.add(pkg)) next.remove(pkg)
        uiPrefs.edit { putStringSet(KEY_AUTO_REPLY_APPS, next) }
        _autoReplyApps.value = next.toSet()
    }

    fun setAutoReplyTemplate(text: String) {
        val cleaned = text.trim().take(240)
        uiPrefs.edit { putString(KEY_AUTO_REPLY_TEMPLATE, cleaned) }
        _autoReplyTemplate.value = cleaned
    }

    fun setBusyCallAction(action: String) {
        uiPrefs.edit { putString(KEY_BUSY_CALL_ACTION, action) }
        _busyCallAction.value = action
    }

    fun setBusyCallMessage(text: String) {
        val cleaned = text.trim().take(240)
        uiPrefs.edit { putString(KEY_BUSY_CALL_MESSAGE, cleaned) }
        _busyCallMessage.value = cleaned
    }

    fun setExcludedContacts(raw: String) {
        val cleaned = raw.trim().take(300)
        uiPrefs.edit { putString(KEY_EXCLUDED_CONTACTS, cleaned) }
        _excludedContacts.value = cleaned
    }

    fun setVipContacts(raw: String) {
        val cleaned = raw.trim().take(300)
        uiPrefs.edit { putString(KEY_VIP_CONTACTS, cleaned) }
        _vipContacts.value = cleaned
    }

    fun setAllowRepeatCalls(allow: Boolean) {
        uiPrefs.edit { putBoolean(KEY_ALLOW_REPEAT_CALLS, allow) }
        _allowRepeatCalls.value = allow
    }

    fun setAnnounceNotifications(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_ANNOUNCE_NOTIFS, enabled) }
        _announceNotifications.value = enabled
    }

    fun setFloatingOrbEnabled(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_FLOATING_ORB, enabled) }
        _floatingOrbEnabled.value = enabled
    }

    fun setDefaultCity(city: String) {
        val cleaned = city.trim().ifEmpty { "Dhaka" }.take(60)
        uiPrefs.edit { putString(KEY_DEFAULT_CITY, cleaned) }
        _defaultCity.value = cleaned
    }

    fun setGithubRepo(repo: String) {
        val cleaned = repo.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removeSuffix("/")
            .take(100)
        uiPrefs.edit { putString(KEY_GITHUB_REPO, cleaned) }
        _githubRepo.value = cleaned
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
        private const val KEY_BUSY_MODE = "busy_mode_enabled"
        private const val KEY_AUTO_REPLY = "auto_reply_enabled"
        private const val KEY_AUTO_REPLY_AI = "auto_reply_ai_mode"
        private const val KEY_SKIP_GROUPS = "auto_reply_skip_groups"
        private const val KEY_AUTO_REPLY_APPS = "auto_reply_apps"
        private const val KEY_AUTO_REPLY_TEMPLATE = "auto_reply_template"
        private const val KEY_BUSY_CALL_ACTION = "busy_call_action"
        private const val KEY_BUSY_CALL_MESSAGE = "busy_call_message"
        private const val KEY_EXCLUDED_CONTACTS = "auto_reply_excluded"
        private const val KEY_VIP_CONTACTS = "vip_contacts"
        private const val KEY_ALLOW_REPEAT_CALLS = "allow_repeat_calls"
        private const val KEY_ANNOUNCE_NOTIFS = "announce_notifications"
        private const val KEY_FLOATING_ORB = "floating_orb_enabled"
        private const val KEY_DEFAULT_CITY = "default_city"
        private const val KEY_GITHUB_REPO = "github_repo"

        const val DEFAULT_REPLY_TEMPLATE = "এখন একটু ব্যস্ত আছি, ফ্রি হয়ে রিপ্লাই দিচ্ছি।"
        const val DEFAULT_BUSY_CALL_MESSAGE = "আমি এখন ব্যস্ত আছি, একটু পরে কল দিচ্ছি।"
    }
}
