package com.jarvis.assistant.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.service.JarvisAccessibilityService
import com.jarvis.assistant.service.JarvisNotificationListenerService
import com.jarvis.assistant.ui.theme.LocalJarvisPalette

enum class SettingsRoute {
    MAIN, API_KEY, VOICE, LANGUAGE, DICTATION, ACCESSIBILITY, NOTIFICATIONS, PERMISSIONS, BLOCKLIST, UPDATES
}

@Composable
fun SettingsScreen(
    copy: JarvisCopy,
    maskedApiKey: String,
    savedApiKey: String = "",
    initialRoute: SettingsRoute = SettingsRoute.MAIN,
    voiceName: String,
    uiLanguage: String,
    replyLanguage: String,
    userName: String,
    wakeWordEnabled: Boolean,
    bootAutoStart: Boolean,
    darkTheme: Boolean,
    customBlockedPackages: Set<String>,
    githubRepo: String = "",
    replyStyle: String = "friendly",
    wakeSensitivity: String = "normal",
    batterySaverMode: Boolean = false,
    conversationHistoryEnabled: Boolean = false,
    apiCallsToday: Int = 0,
    apiCallsTotal: Int = 0,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onSelectVoice: (String) -> Unit,
    onPreviewVoice: (String, (String?) -> Unit) -> Unit,
    onStopPreview: () -> Unit,
    onSetUiLanguage: (String) -> Unit,
    onSetReplyLanguage: (String) -> Unit,
    onSetReplyStyle: (String) -> Unit = {},
    onSaveUserName: (String) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onCycleWakeSensitivity: () -> Unit = {},
    onToggleBatterySaver: (Boolean) -> Unit = {},
    onToggleConversationHistory: (Boolean) -> Unit = {},
    onResetApiCounters: () -> Unit = {},
    onToggleBootAutoStart: (Boolean) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onToggleBlockedPackage: (String) -> Unit,
    onSaveGithubRepo: (String) -> Unit = {},
    dictationEnabled: Boolean = false,
    dictationSourceLang: String = "bn-BD",
    dictationTargetLang: String = "same",
    dictationCustomLang: String = "",
    dictationSmartCorrect: Boolean = true,
    dictationTone: String = "natural",
    dictationClipboardFallback: Boolean = true,
    onApiCallRecorded: () -> Unit = {},
    onToggleDictation: (Boolean) -> Unit = {},
    onSelectDictationSourceLang: (String) -> Unit = {},
    onSelectDictationTargetLang: (String) -> Unit = {},
    onSaveDictationCustomLang: (String) -> Unit = {},
    onToggleDictationSmartCorrect: (Boolean) -> Unit = {},
    onSelectDictationTone: (String) -> Unit = {},
    onToggleDictationClipboardFallback: (Boolean) -> Unit = {},
    onClose: () -> Unit
) {
    var route by remember(initialRoute) { mutableStateOf(initialRoute) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var accessibilityEnabled by remember { mutableStateOf(JarvisAccessibilityService.isEnabled(context)) }
    var notificationAccessEnabled by remember { mutableStateOf(JarvisNotificationListenerService.isEnabled(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = JarvisAccessibilityService.isEnabled(context)
                notificationAccessEnabled = JarvisNotificationListenerService.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AnimatedContent(
        targetState = route,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(160)) },
        label = "settings_route"
    ) { current ->
        when (current) {
            SettingsRoute.API_KEY -> ApiKeyView(
                initialMasked = maskedApiKey,
                savedApiKey = savedApiKey,
                voiceName = voiceName,
                onSave = onSaveApiKey,
                onClear = onClearApiKey,
                onBack = { route = SettingsRoute.MAIN }
            )

            SettingsRoute.VOICE -> VoicePickerView(
                selectedVoice = voiceName,
                onSelectVoice = onSelectVoice,
                onPreviewVoice = onPreviewVoice,
                onStopPreview = onStopPreview,
                onBack = { route = SettingsRoute.MAIN }
            )

            SettingsRoute.LANGUAGE -> LanguageAndNameView(
                copy = copy,
                uiLanguage = uiLanguage,
                replyLanguage = replyLanguage,
                userName = userName,
                replyStyle = replyStyle,
                onSetUiLanguage = onSetUiLanguage,
                onSetReplyLanguage = onSetReplyLanguage,
                onSetReplyStyle = onSetReplyStyle,
                onSaveUserName = onSaveUserName,
                onBack = { route = SettingsRoute.MAIN }
            )

            SettingsRoute.DICTATION -> DictationSettingsView(
                copy = copy,
                dictationEnabled = dictationEnabled,
                sourceLang = dictationSourceLang,
                targetLang = dictationTargetLang,
                customLang = dictationCustomLang,
                smartCorrect = dictationSmartCorrect,
                tone = dictationTone,
                clipboardFallback = dictationClipboardFallback,
                apiKeyProvider = { savedApiKey },
                onApiCallRecorded = onApiCallRecorded,
                onToggleDictation = onToggleDictation,
                onSelectSourceLang = onSelectDictationSourceLang,
                onSelectTargetLang = onSelectDictationTargetLang,
                onSaveCustomLang = onSaveDictationCustomLang,
                onToggleSmartCorrect = onToggleDictationSmartCorrect,
                onSelectTone = onSelectDictationTone,
                onToggleClipboardFallback = onToggleDictationClipboardFallback,
                onBack = { route = SettingsRoute.MAIN }
            )

            SettingsRoute.ACCESSIBILITY -> AccessibilityExplainerView(
                onBack = { route = SettingsRoute.MAIN }
            )

            SettingsRoute.NOTIFICATIONS -> NotificationAccessView(
                copy = copy,
                onBack = { route = SettingsRoute.MAIN }
            )

            SettingsRoute.PERMISSIONS -> SystemPermissionsView(
                copy = copy,
                onBack = { route = SettingsRoute.MAIN }
            )

            SettingsRoute.BLOCKLIST -> CustomBlocklistView(
                copy = copy,
                blockedPackages = customBlockedPackages,
                onTogglePackage = onToggleBlockedPackage,
                onBack = { route = SettingsRoute.MAIN }
            )

            SettingsRoute.UPDATES -> AppUpdateView(
                copy = copy,
                savedRepo = githubRepo,
                onSaveRepo = onSaveGithubRepo,
                onBack = { route = SettingsRoute.MAIN }
            )

            SettingsRoute.MAIN -> {
                BackHandler(onBack = onClose)
                SettingsMainContent(
                    copy = copy,
                    maskedApiKey = maskedApiKey,
                    voiceName = voiceName,
                    replyLanguage = replyLanguage,
                    wakeWordEnabled = wakeWordEnabled,
                    bootAutoStart = bootAutoStart,
                    darkTheme = darkTheme,
                    accessibilityEnabled = accessibilityEnabled,
                    notificationAccessEnabled = notificationAccessEnabled,
                    blockedCount = customBlockedPackages.size,
                    wakeSensitivity = wakeSensitivity,
                    batterySaverMode = batterySaverMode,
                    conversationHistoryEnabled = conversationHistoryEnabled,
                    apiCallsToday = apiCallsToday,
                    apiCallsTotal = apiCallsTotal,
                    onCycleWakeSensitivity = onCycleWakeSensitivity,
                    onToggleBatterySaver = onToggleBatterySaver,
                    onToggleConversationHistory = onToggleConversationHistory,
                    onResetApiCounters = onResetApiCounters,
                    onOpenDefaultAssistant = {
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Exception) {
                            try {
                                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: Exception) {}
                        }
                    },
                    onOpenApiKey = { route = SettingsRoute.API_KEY },
                    onOpenVoice = { route = SettingsRoute.VOICE },
                    onOpenLanguage = { route = SettingsRoute.LANGUAGE },
                    dictationEnabled = dictationEnabled,
                    onOpenDictation = { route = SettingsRoute.DICTATION },
                    onToggleWakeWord = onToggleWakeWord,
                    onToggleBootAutoStart = onToggleBootAutoStart,
                    onToggleTheme = onToggleTheme,
                    onClickPhoneControl = {
                        if (accessibilityEnabled) {
                            context.startActivity(
                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } else {
                            route = SettingsRoute.ACCESSIBILITY
                        }
                    },
                    onOpenNotifications = { route = SettingsRoute.NOTIFICATIONS },
                    onOpenPermissions = { route = SettingsRoute.PERMISSIONS },
                    onOpenBlocklist = { route = SettingsRoute.BLOCKLIST },
                    onOpenUpdates = { route = SettingsRoute.UPDATES },
                    onClose = onClose
                )
            }
        }
    }
}

@Composable
private fun SettingsMainContent(
    copy: JarvisCopy,
    maskedApiKey: String,
    voiceName: String,
    replyLanguage: String,
    wakeWordEnabled: Boolean,
    bootAutoStart: Boolean,
    darkTheme: Boolean,
    accessibilityEnabled: Boolean,
    notificationAccessEnabled: Boolean,
    blockedCount: Int,
    wakeSensitivity: String,
    batterySaverMode: Boolean,
    conversationHistoryEnabled: Boolean,
    apiCallsToday: Int,
    apiCallsTotal: Int,
    onCycleWakeSensitivity: () -> Unit,
    onToggleBatterySaver: (Boolean) -> Unit,
    onToggleConversationHistory: (Boolean) -> Unit,
    onResetApiCounters: () -> Unit,
    onOpenDefaultAssistant: () -> Unit,
    onOpenApiKey: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenLanguage: () -> Unit,
    dictationEnabled: Boolean,
    onOpenDictation: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleBootAutoStart: (Boolean) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onClickPhoneControl: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenBlocklist: () -> Unit,
    onOpenUpdates: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalJarvisPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .widthIn(max = 600.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(copy.settings, style = MaterialTheme.typography.titleLarge, color = palette.foreground)
            Text(
                text = copy.back,
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onClose)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .testTag("settings_back")
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Group 1: Core AI & Language
        SettingsGroupCard {
            SettingsValueRow(copy.rowApiKey, maskedApiKey, "row_api_key", onOpenApiKey)
            HorizontalDivider(color = palette.divider)
            SettingsValueRow(copy.rowVoice, voiceName.lowercase(), "row_voice", onOpenVoice)
            HorizontalDivider(color = palette.divider)
            val langText = when (replyLanguage) {
                "bn" -> copy.langBn
                "en" -> copy.langEn
                else -> copy.langAuto
            }
            SettingsValueRow(copy.rowLanguage, langText, "row_language", onOpenLanguage)
            HorizontalDivider(color = palette.divider)
            SettingsValueRow(
                if (copy.isBn) "স্মার্ট ভয়েস টাইপিং" else "voice typing overlay",
                if (dictationEnabled) copy.onLabel else copy.offLabel,
                "row_dictation",
                onOpenDictation
            )
            HorizontalDivider(color = palette.divider)
            SettingsValueRow(
                copy.rowTheme,
                if (darkTheme) copy.themeBlack else copy.themeWhite,
                "row_theme"
            ) { onToggleTheme(!darkTheme) }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Group 2: Always-on Background & Privacy
        SettingsGroupCard {
            SettingsSwitchRow(copy.rowWakeWord, wakeWordEnabled, "wake_word_switch", onToggleWakeWord)
            HorizontalDivider(color = palette.divider)
            val sensLabel = when (wakeSensitivity) {
                "low" -> if (copy.isBn) "কম" else "low"
                "high" -> if (copy.isBn) "বেশি" else "high"
                else -> if (copy.isBn) "স্বাভাবিক" else "normal"
            }
            SettingsValueRow(
                if (copy.isBn) "ওয়েক-ওয়ার্ড সেনসিটিভিটি" else "wake sensitivity",
                sensLabel,
                "row_wake_sensitivity",
                onCycleWakeSensitivity
            )
            HorizontalDivider(color = palette.divider)
            SettingsSwitchRow(
                if (copy.isBn) "ব্যাটারি সেভার (মাইক)" else "wake battery saver",
                batterySaverMode,
                "battery_saver_switch",
                onToggleBatterySaver
            )
            HorizontalDivider(color = palette.divider)
            SettingsSwitchRow(copy.rowBootStart, bootAutoStart, "boot_start_switch", onToggleBootAutoStart)
            HorizontalDivider(color = palette.divider)
            SettingsSwitchRow(
                if (copy.isBn) "চ্যাট হিস্ট্রি সেভ (বন্ধ থাকে)" else "save chat history",
                conversationHistoryEnabled,
                "conv_history_switch",
                onToggleConversationHistory
            )
            HorizontalDivider(color = palette.divider)
            SettingsValueRow(
                if (copy.isBn) "API ব্যবহার (আজ / মোট)" else "api usage (today / total)",
                "$apiCallsToday / $apiCallsTotal",
                "row_api_usage",
                onResetApiCounters
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Group 3: Full Phone Control & Safety
        SettingsGroupCard {
            SettingsValueRow(
                copy.rowPhoneControl,
                if (accessibilityEnabled) copy.onLabel else copy.offLabel,
                "row_phone_control",
                onClickPhoneControl
            )
            HorizontalDivider(color = palette.divider)
            SettingsValueRow(
                copy.rowNotificationAccess,
                if (notificationAccessEnabled) copy.onLabel else copy.offLabel,
                "row_notif_access",
                onOpenNotifications
            )
            HorizontalDivider(color = palette.divider)
            SettingsValueRow(copy.rowSystemPerms, ">", "row_system_perms", onOpenPermissions)
            HorizontalDivider(color = palette.divider)
            SettingsValueRow(copy.rowBlocklist, blockedCount.toString(), "row_blocklist", onOpenBlocklist)
            HorizontalDivider(color = palette.divider)
            SettingsValueRow(
                if (copy.isBn) "ডিফল্ট অ্যাসিস্ট্যান্ট বানান" else "default assistant",
                ">",
                "row_default_assistant",
                onOpenDefaultAssistant
            )
            HorizontalDivider(color = palette.divider)
            SettingsValueRow(
                if (copy.isBn) "অ্যাপ আপডেট" else "app updates",
                "v${com.example.BuildConfig.VERSION_NAME}",
                "row_app_updates",
                onOpenUpdates
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
private fun SettingsGroupCard(content: @Composable () -> Unit) {
    val palette = LocalJarvisPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.card)
            .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
    ) {
        content()
    }
}

@Composable
private fun SettingsValueRow(title: String, value: String, tag: String, onClick: () -> Unit) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 18.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.foreground)
        Text(value, style = MaterialTheme.typography.labelMedium, color = palette.secondary)
    }
}

@Composable
private fun SettingsSwitchRow(title: String, checked: Boolean, tag: String, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.foreground)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.background,
                checkedTrackColor = palette.activeAccent,
                uncheckedThumbColor = palette.secondary,
                uncheckedTrackColor = palette.surface
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}
