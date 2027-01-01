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

    private val _screenVisionEnabled = MutableStateFlow(uiPrefs.getBoolean(KEY_SCREEN_VISION, false))
    val screenVisionEnabled: StateFlow<Boolean> = _screenVisionEnabled.asStateFlow()

    private val _keepReplyingContacts = MutableStateFlow(
        (uiPrefs.getStringSet(KEY_KEEP_REPLYING_CONTACTS, emptySet()) ?: emptySet()).toSet()
    )
    val keepReplyingContacts: StateFlow<Set<String>> = _keepReplyingContacts.asStateFlow()

    private val _keepReplyingNote = MutableStateFlow(uiPrefs.getString(KEY_KEEP_REPLYING_NOTE, "") ?: "")
    val keepReplyingNote: StateFlow<String> = _keepReplyingNote.asStateFlow()

    private val _replyStyle = MutableStateFlow(uiPrefs.getString(KEY_REPLY_STYLE, STYLE_FRIENDLY) ?: STYLE_FRIENDLY)
    val replyStyle: StateFlow<String> = _replyStyle.asStateFlow()

    private val _conversationHistoryEnabled = MutableStateFlow(uiPrefs.getBoolean(KEY_CONV_HISTORY_ENABLED, false))
    val conversationHistoryEnabled: StateFlow<Boolean> = _conversationHistoryEnabled.asStateFlow()

    private val _wakeSensitivity = MutableStateFlow(uiPrefs.getString(KEY_WAKE_SENSITIVITY, SENS_NORMAL) ?: SENS_NORMAL)
    val wakeSensitivity: StateFlow<String> = _wakeSensitivity.asStateFlow()

    private val _batterySaverMode = MutableStateFlow(uiPrefs.getBoolean(KEY_BATTERY_SAVER, false))
    val batterySaverMode: StateFlow<Boolean> = _batterySaverMode.asStateFlow()

    private val _apiCallsToday = MutableStateFlow(loadTodayApiCount())
    val apiCallsToday: StateFlow<Int> = _apiCallsToday.asStateFlow()

    private val _apiCallsTotal = MutableStateFlow(uiPrefs.getInt(KEY_API_CALLS_TOTAL, 0))
    val apiCallsTotal: StateFlow<Int> = _apiCallsTotal.asStateFlow()

    private val _hasVirusTotalKey = MutableStateFlow(getVirusTotalApiKey().isNotBlank())
    val hasVirusTotalKey: StateFlow<Boolean> = _hasVirusTotalKey.asStateFlow()

    private val _maskedVirusTotalKey = MutableStateFlow(formatMaskedKey(getVirusTotalApiKey()))
    val maskedVirusTotalKey: StateFlow<String> = _maskedVirusTotalKey.asStateFlow()

    private val _newAppAlertEnabled = MutableStateFlow(uiPrefs.getBoolean(KEY_NEW_APP_ALERT, true))
    val newAppAlertEnabled: StateFlow<Boolean> = _newAppAlertEnabled.asStateFlow()

    private val _weeklySecurityCheckEnabled = MutableStateFlow(uiPrefs.getBoolean(KEY_WEEKLY_SECURITY_CHECK, true))
    val weeklySecurityCheckEnabled: StateFlow<Boolean> = _weeklySecurityCheckEnabled.asStateFlow()

    private val _lastSecurityCheckMs = MutableStateFlow(uiPrefs.getLong(KEY_LAST_SECURITY_CHECK_MS, 0L))
    val lastSecurityCheckMs: StateFlow<Long> = _lastSecurityCheckMs.asStateFlow()

    // Strict Auto-Call & Allowlist safety preferences (ALL default OFF / empty)
    private val _autoCallAnswerEnabled = MutableStateFlow(uiPrefs.getBoolean(KEY_AUTO_CALL_ANSWER, false))
    val autoCallAnswerEnabled: StateFlow<Boolean> = _autoCallAnswerEnabled.asStateFlow()

    private val _allowedAutoContacts = MutableStateFlow(
        (uiPrefs.getStringSet(KEY_ALLOWED_AUTO_CONTACTS, emptySet()) ?: emptySet()).toSet()
    )
    val allowedAutoContacts: StateFlow<Set<String>> = _allowedAutoContacts.asStateFlow()

    private val _callAudioProbeStatus = MutableStateFlow(
        uiPrefs.getString(KEY_CALL_AUDIO_PROBE_STATUS, com.jarvis.assistant.automation.CallAudioProbe.STATUS_UNTESTED)
            ?: com.jarvis.assistant.automation.CallAudioProbe.STATUS_UNTESTED
    )
    val callAudioProbeStatus: StateFlow<String> = _callAudioProbeStatus.asStateFlow()

    private val _callAudioProbeNote = MutableStateFlow(uiPrefs.getString(KEY_CALL_AUDIO_PROBE_NOTE, "") ?: "")
    val callAudioProbeNote: StateFlow<String> = _callAudioProbeNote.asStateFlow()

    private val disclosedChatKeys: MutableSet<String> =
        (uiPrefs.getStringSet(KEY_DISCLOSED_CHATS, emptySet()) ?: emptySet()).toMutableSet()

    // Smart Voice Dictation preferences (floating pill defaults OFF)
    private val _dictationEnabled = MutableStateFlow(uiPrefs.getBoolean(KEY_DICTATION_ENABLED, false))
    val dictationEnabled: StateFlow<Boolean> = _dictationEnabled.asStateFlow()

    private val _dictationSourceLang = MutableStateFlow(uiPrefs.getString(KEY_DICTATION_SOURCE_LANG, "bn-BD") ?: "bn-BD")
    val dictationSourceLang: StateFlow<String> = _dictationSourceLang.asStateFlow()

    private val _dictationTargetLang = MutableStateFlow(uiPrefs.getString(KEY_DICTATION_TARGET_LANG, "same") ?: "same")
    val dictationTargetLang: StateFlow<String> = _dictationTargetLang.asStateFlow()

    private val _dictationCustomLang = MutableStateFlow(uiPrefs.getString(KEY_DICTATION_CUSTOM_LANG, "") ?: "")
    val dictationCustomLang: StateFlow<String> = _dictationCustomLang.asStateFlow()

    private val _dictationSmartCorrect = MutableStateFlow(uiPrefs.getBoolean(KEY_DICTATION_SMART_CORRECT, true))
    val dictationSmartCorrect: StateFlow<Boolean> = _dictationSmartCorrect.asStateFlow()

    private val _dictationTone = MutableStateFlow(uiPrefs.getString(KEY_DICTATION_TONE, "natural") ?: "natural")
    val dictationTone: StateFlow<String> = _dictationTone.asStateFlow()

    private val _dictationClipboardFallback = MutableStateFlow(uiPrefs.getBoolean(KEY_DICTATION_CLIPBOARD_FALLBACK, true))
    val dictationClipboardFallback: StateFlow<Boolean> = _dictationClipboardFallback.asStateFlow()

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

    fun setScreenVisionEnabled(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_SCREEN_VISION, enabled) }
        _screenVisionEnabled.value = enabled
    }

    fun addKeepReplyingContact(rawName: String, note: String? = null) {
        val cleaned = rawName.trim().take(60)
        if (cleaned.isEmpty()) return
        val next = _keepReplyingContacts.value.filterNot { it.equals(cleaned, ignoreCase = true) }.toMutableSet()
        next.add(cleaned)
        uiPrefs.edit { putStringSet(KEY_KEEP_REPLYING_CONTACTS, next) }
        _keepReplyingContacts.value = next.toSet()
        if (!note.isNullOrBlank()) {
            setKeepReplyingNote(note)
        }
    }

    fun removeKeepReplyingContact(rawName: String) {
        val cleaned = rawName.trim()
        val next = _keepReplyingContacts.value.filterNot { it.equals(cleaned, ignoreCase = true) }.toSet()
        uiPrefs.edit { putStringSet(KEY_KEEP_REPLYING_CONTACTS, next) }
        _keepReplyingContacts.value = next
    }

    fun clearKeepReplyingContacts() {
        uiPrefs.edit { putStringSet(KEY_KEEP_REPLYING_CONTACTS, emptySet()) }
        _keepReplyingContacts.value = emptySet()
    }

    fun setKeepReplyingNote(note: String) {
        val cleaned = note.trim().take(200)
        uiPrefs.edit { putString(KEY_KEEP_REPLYING_NOTE, cleaned) }
        _keepReplyingNote.value = cleaned
    }

    fun setReplyStyle(style: String) {
        val normalized = when (style.trim().lowercase()) {
            STYLE_CONCISE, STYLE_PROFESSIONAL -> style.trim().lowercase()
            else -> STYLE_FRIENDLY
        }
        uiPrefs.edit { putString(KEY_REPLY_STYLE, normalized) }
        _replyStyle.value = normalized
    }

    fun setConversationHistoryEnabled(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_CONV_HISTORY_ENABLED, enabled) }
        _conversationHistoryEnabled.value = enabled
    }

    fun setWakeSensitivity(level: String) {
        val normalized = when (level.trim().lowercase()) {
            SENS_LOW, SENS_HIGH -> level.trim().lowercase()
            else -> SENS_NORMAL
        }
        uiPrefs.edit { putString(KEY_WAKE_SENSITIVITY, normalized) }
        _wakeSensitivity.value = normalized
    }

    fun setBatterySaverMode(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_BATTERY_SAVER, enabled) }
        _batterySaverMode.value = enabled
    }

    private fun todayStamp(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

    private fun loadTodayApiCount(): Int {
        val savedDay = uiPrefs.getString(KEY_API_CALLS_DAY, "")
        return if (savedDay == todayStamp()) uiPrefs.getInt(KEY_API_CALLS_TODAY, 0) else 0
    }

    fun recordApiCall() {
        val today = todayStamp()
        val prevDay = uiPrefs.getString(KEY_API_CALLS_DAY, "")
        val nextToday = if (prevDay == today) uiPrefs.getInt(KEY_API_CALLS_TODAY, 0) + 1 else 1
        val nextTotal = uiPrefs.getInt(KEY_API_CALLS_TOTAL, 0) + 1
        uiPrefs.edit {
            putString(KEY_API_CALLS_DAY, today)
            putInt(KEY_API_CALLS_TODAY, nextToday)
            putInt(KEY_API_CALLS_TOTAL, nextTotal)
        }
        _apiCallsToday.value = nextToday
        _apiCallsTotal.value = nextTotal
    }

    fun resetApiCounters() {
        uiPrefs.edit {
            putString(KEY_API_CALLS_DAY, todayStamp())
            putInt(KEY_API_CALLS_TODAY, 0)
            putInt(KEY_API_CALLS_TOTAL, 0)
        }
        _apiCallsToday.value = 0
        _apiCallsTotal.value = 0
    }

    fun getVirusTotalApiKey(): String = securePrefs.getString(KEY_VT_API_KEY, "")?.trim() ?: ""

    fun setVirusTotalApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        securePrefs.edit { putString(KEY_VT_API_KEY, cleaned) }
        _hasVirusTotalKey.value = cleaned.isNotBlank()
        _maskedVirusTotalKey.value = formatMaskedKey(cleaned)
    }

    fun clearVirusTotalApiKey() {
        securePrefs.edit { remove(KEY_VT_API_KEY) }
        _hasVirusTotalKey.value = false
        _maskedVirusTotalKey.value = "not set"
    }

    fun setNewAppAlertEnabled(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_NEW_APP_ALERT, enabled) }
        _newAppAlertEnabled.value = enabled
    }

    fun setWeeklySecurityCheckEnabled(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_WEEKLY_SECURITY_CHECK, enabled) }
        _weeklySecurityCheckEnabled.value = enabled
    }

    fun setLastSecurityCheckMs(timestampMs: Long) {
        uiPrefs.edit { putLong(KEY_LAST_SECURITY_CHECK_MS, timestampMs) }
        _lastSecurityCheckMs.value = timestampMs
    }

    fun setAutoCallAnswerEnabled(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_AUTO_CALL_ANSWER, enabled) }
        _autoCallAnswerEnabled.value = enabled
    }

    fun addAllowedAutoContact(rawNameOrNumber: String) {
        val cleaned = rawNameOrNumber.trim().take(60)
        if (cleaned.isEmpty()) return
        val next = _allowedAutoContacts.value.filterNot { it.equals(cleaned, ignoreCase = true) }.toMutableSet()
        next.add(cleaned)
        uiPrefs.edit { putStringSet(KEY_ALLOWED_AUTO_CONTACTS, next) }
        _allowedAutoContacts.value = next.toSet()
    }

    fun removeAllowedAutoContact(rawNameOrNumber: String) {
        val cleaned = rawNameOrNumber.trim()
        val next = _allowedAutoContacts.value.filterNot { it.equals(cleaned, ignoreCase = true) }.toSet()
        uiPrefs.edit { putStringSet(KEY_ALLOWED_AUTO_CONTACTS, next) }
        _allowedAutoContacts.value = next
    }

    fun isContactAllowed(senderName: String, phoneNumber: String? = null): Boolean {
        val allowed = _allowedAutoContacts.value
        if (allowed.isEmpty()) return false // Never match anyone when allowlist is empty
        val nameLower = senderName.trim().lowercase()
        val digits = phoneNumber?.filter { it.isDigit() }.orEmpty()
        return allowed.any { entry ->
            val e = entry.trim().lowercase()
            val eDigits = entry.filter { it.isDigit() }
            (e.isNotEmpty() && nameLower.isNotEmpty() && (nameLower.contains(e) || e.contains(nameLower))) ||
                (eDigits.length >= 6 && digits.isNotEmpty() && (digits.endsWith(eDigits.takeLast(8)) || eDigits.endsWith(digits.takeLast(8))))
        }
    }

    fun setCallAudioProbeResult(status: String, note: String) {
        uiPrefs.edit {
            putString(KEY_CALL_AUDIO_PROBE_STATUS, status)
            putString(KEY_CALL_AUDIO_PROBE_NOTE, note.take(400))
        }
        _callAudioProbeStatus.value = status
        _callAudioProbeNote.value = note.take(400)
    }

    fun hasDisclosedAiInChat(senderKey: String): Boolean {
        return synchronized(disclosedChatKeys) { senderKey in disclosedChatKeys }
    }

    fun markAiDisclosedInChat(senderKey: String) {
        synchronized(disclosedChatKeys) {
            if (disclosedChatKeys.add(senderKey)) {
                uiPrefs.edit { putStringSet(KEY_DISCLOSED_CHATS, disclosedChatKeys.toSet()) }
            }
        }
    }

    fun disableAllAutoModes() {
        setBusyModeEnabled(false)
        setAutoReplyEnabled(false)
        setAutoCallAnswerEnabled(false)
        clearKeepReplyingContacts()
    }

    fun setDictationEnabled(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_DICTATION_ENABLED, enabled) }
        _dictationEnabled.value = enabled
    }

    fun setDictationSourceLang(bcp47: String) {
        val cleaned = bcp47.trim().ifEmpty { "bn-BD" }.take(12)
        uiPrefs.edit { putString(KEY_DICTATION_SOURCE_LANG, cleaned) }
        _dictationSourceLang.value = cleaned
    }

    fun setDictationTargetLang(code: String) {
        val cleaned = code.trim().lowercase().ifEmpty { "same" }.take(16)
        uiPrefs.edit { putString(KEY_DICTATION_TARGET_LANG, cleaned) }
        _dictationTargetLang.value = cleaned
    }

    fun setDictationCustomLang(name: String) {
        val cleaned = name.trim().take(32)
        uiPrefs.edit { putString(KEY_DICTATION_CUSTOM_LANG, cleaned) }
        _dictationCustomLang.value = cleaned
    }

    fun setDictationSmartCorrect(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_DICTATION_SMART_CORRECT, enabled) }
        _dictationSmartCorrect.value = enabled
    }

    fun setDictationTone(tone: String) {
        val cleaned = tone.trim().lowercase().ifEmpty { "natural" }.take(20)
        uiPrefs.edit { putString(KEY_DICTATION_TONE, cleaned) }
        _dictationTone.value = cleaned
    }

    fun setDictationClipboardFallback(enabled: Boolean) {
        uiPrefs.edit { putBoolean(KEY_DICTATION_CLIPBOARD_FALLBACK, enabled) }
        _dictationClipboardFallback.value = enabled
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
        private const val KEY_SCREEN_VISION = "screen_vision_enabled"
        private const val KEY_KEEP_REPLYING_CONTACTS = "keep_replying_contacts"
        private const val KEY_KEEP_REPLYING_NOTE = "keep_replying_note"
        private const val KEY_REPLY_STYLE = "reply_style"
        private const val KEY_CONV_HISTORY_ENABLED = "conversation_history_enabled"
        private const val KEY_WAKE_SENSITIVITY = "wake_sensitivity"
        private const val KEY_BATTERY_SAVER = "battery_saver_mode"
        private const val KEY_API_CALLS_DAY = "api_calls_day"
        private const val KEY_API_CALLS_TODAY = "api_calls_today"
        private const val KEY_API_CALLS_TOTAL = "api_calls_total"
        private const val KEY_VT_API_KEY = "virustotal_api_key"
        private const val KEY_NEW_APP_ALERT = "new_app_alert_enabled"
        private const val KEY_WEEKLY_SECURITY_CHECK = "weekly_security_check_enabled"
        private const val KEY_LAST_SECURITY_CHECK_MS = "last_security_check_ms"
        private const val KEY_AUTO_CALL_ANSWER = "auto_call_answer_enabled"
        private const val KEY_ALLOWED_AUTO_CONTACTS = "allowed_auto_contacts"
        private const val KEY_CALL_AUDIO_PROBE_STATUS = "call_audio_probe_status"
        private const val KEY_CALL_AUDIO_PROBE_NOTE = "call_audio_probe_note"
        private const val KEY_DISCLOSED_CHATS = "disclosed_ai_chats"
        private const val KEY_DICTATION_ENABLED = "dictation_enabled"
        private const val KEY_DICTATION_SOURCE_LANG = "dictation_source_lang"
        private const val KEY_DICTATION_TARGET_LANG = "dictation_target_lang"
        private const val KEY_DICTATION_CUSTOM_LANG = "dictation_custom_lang"
        private const val KEY_DICTATION_SMART_CORRECT = "dictation_smart_correct"
        private const val KEY_DICTATION_TONE = "dictation_tone"
        private const val KEY_DICTATION_CLIPBOARD_FALLBACK = "dictation_clipboard_fallback"

        const val STYLE_FRIENDLY = "friendly"
        const val STYLE_CONCISE = "concise"
        const val STYLE_PROFESSIONAL = "professional"

        const val SENS_LOW = "low"
        const val SENS_NORMAL = "normal"
        const val SENS_HIGH = "high"

        const val DEFAULT_REPLY_TEMPLATE = "আমি Jarvis, রিদয়ের AI সহকারী। তিনি এখন ব্যস্ত আছেন, ফ্রি হয়ে উত্তর দেবেন।"
        const val DEFAULT_BUSY_CALL_MESSAGE = "আমি Jarvis, রিদয়ের AI সহকারী। তিনি এখন ব্যস্ত।"
    }
}
