package com.jarvis.assistant.service

import android.Manifest
import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import com.jarvis.assistant.JarvisApplication
import com.jarvis.assistant.automation.AutoReplyEngine
import com.jarvis.assistant.tools.BlockedApps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.ArrayDeque

data class JarvisNotificationItem(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val sender: String,
    val text: String,
    val timestampMs: Long,
    val canReply: Boolean,
    val isCall: Boolean = false
)

private data class ReplyActionRef(
    val action: Notification.Action,
    val remoteInput: RemoteInput
)

/**
 * Listens for non-sensitive incoming notifications AND incoming call notifications (Phone, imo,
 * WhatsApp, Messenger), supports manual inline replies, opt-in Gemini/template smart auto-reply
 * with loop protection, and Busy Mode incoming-call handling.
 */
class JarvisNotificationListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onListenerDisconnected() {
        instance = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val posted = sbn ?: return
        val pkg = posted.packageName ?: return
        if (pkg == packageName) return
        if (BlockedApps.isPackageBlocked(pkg)) return

        val notification = posted.notification ?: return
        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val body = bigText.ifEmpty {
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        }

        val isIncomingCall = isCallNotification(pkg, notification, body)
        if (posted.isOngoing && !isIncomingCall) return
        if (title.isEmpty() && body.isEmpty()) return

        // Skip sensitive OTP / password notifications to protect user security
        val combinedLower = "$title $body".lowercase()
        if (!isIncomingCall && SENSITIVE_WORDS.any { combinedLower.contains(it) }) return

        val replyRef = findReplyAction(notification)
        val appLabel = resolveAppLabel(pkg)

        val item = JarvisNotificationItem(
            id = posted.key,
            packageName = pkg,
            appLabel = appLabel,
            sender = title.take(60),
            text = body.replace('\n', ' ').take(220),
            timestampMs = posted.postTime,
            canReply = replyRef != null,
            isCall = isIncomingCall
        )

        synchronized(buffer) {
            buffer.removeAll { it.id == item.id }
            buffer.addFirst(item)
            while (buffer.size > MAX_ITEMS) {
                val removed = buffer.removeLast()
                replyActions.remove(removed.id)
            }
            if (replyRef != null) {
                replyActions[item.id] = replyRef
            }
            _notifications.value = buffer.toList()
        }

        val controller = (application as? JarvisApplication)?.controller ?: return
        val prefs = controller.prefs
        val activeSchedule = controller.localStore.findActiveScheduleNow()
        val handleCallsNow = prefs.busyModeEnabled.value || (activeSchedule?.handleCalls == true)
        val handleMessagesNow = prefs.autoReplyEnabled.value || (activeSchedule?.handleMessages == true)

        // Check VIP contacts and emergency repeat-call bypass
        val senderLower = item.sender.lowercase()
        val isVip = prefs.vipContacts.value.split(',')
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .any { senderLower.contains(it) }
        val isRepeatEmergencyCall = isIncomingCall && prefs.allowRepeatCalls.value &&
            recordAndCheckRepeatCall("$pkg:$senderLower")

        if (isIncomingCall && (isVip || isRepeatEmergencyCall)) {
            val isBn = prefs.uiLanguage.value != "en"
            val who = item.sender.ifBlank { appLabel }
            AutoReplyEngine.speakBusyAnnouncement(
                this,
                if (isBn) "জরুরি কল: $who" else "Priority call from $who",
                isBn
            )
            controller.localStore.recordAutomationEvent(
                appLabel, who,
                if (isVip) "vip_bypass" else "repeat_call_bypass",
                if (isBn) "রিং চালু রাখা হয়েছে" else "Allowed to ring"
            )
            return
        }

        if (prefs.announceNotifications.value) {
            val isBn = prefs.uiLanguage.value != "en"
            val who = item.sender.ifBlank { appLabel }
            val announcement = if (isIncomingCall) {
                if (isBn) "$appLabel থেকে $who কল করছেন" else "Incoming $appLabel call from $who"
            } else {
                val snippet = item.text.take(70)
                if (isBn) "$who বলেছেন: $snippet" else "$who says: $snippet"
            }
            AutoReplyEngine.speakBusyAnnouncement(this, announcement, isBn)
        }

        if (isIncomingCall && handleCallsNow) {
            val scheduleMsg = activeSchedule?.customMessage?.takeIf { it.isNotBlank() }
            handleBusyIncomingCall(
                key = "$pkg:${item.sender.lowercase()}",
                notificationId = item.id,
                appLabel = appLabel,
                sender = item.sender.ifBlank { appLabel },
                notification = notification,
                replyRef = replyRef,
                overrideMessage = scheduleMsg
            )
            return
        }

        if (!isIncomingCall && replyRef != null && handleMessagesNow) {
            val isGroup = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)
            if (prefs.skipGroupChats.value && isGroup) return
            val isKnownOrSms = AutoReplyEngine.SUPPORTED_APPS.any { it.packageName == pkg } ||
                pkg.contains(".mms") || pkg.contains("messaging") || pkg.contains("imo.android")
            val appAllowed = (pkg in prefs.autoReplyApps.value) ||
                (activeSchedule?.handleMessages == true && isKnownOrSms) ||
                (prefs.autoReplyEnabled.value && (pkg.contains(".mms") || pkg.contains("messaging")) &&
                    "com.google.android.apps.messaging" in prefs.autoReplyApps.value)
            if (!appAllowed) return
            val excluded = prefs.excludedContacts.value
                .split(',')
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
            if (excluded.any { item.sender.lowercase().contains(it) }) return
            if (!AutoReplyEngine.canAutoReplySender("$pkg:${item.sender.lowercase()}")) return

            val apiKey = prefs.getApiKey()
            val useAi = prefs.autoReplyAiMode.value
            val replyLang = prefs.language.value
            val template = activeSchedule?.customMessage?.takeIf { it.isNotBlank() }
                ?: prefs.autoReplyTemplate.value
            val busyNow = handleCallsNow

            scope.launch {
                val replyText = AutoReplyEngine.generateReplyBlocking(
                    apiKey = apiKey,
                    useAi = useAi,
                    replyLanguage = replyLang,
                    appLabel = appLabel,
                    sender = item.sender,
                    incomingText = item.text,
                    template = template,
                    busyMode = busyNow
                )
                val sent = sendReply(item.id, replyText)
                if (sent) {
                    val tag = if (activeSchedule != null) {
                        "schedule:${activeSchedule.label}"
                    } else if (useAi && apiKey.isNotBlank()) {
                        "ai_reply"
                    } else {
                        "template_reply"
                    }
                    controller.localStore.recordAutomationEvent(
                        appLabel = appLabel,
                        sender = item.sender.ifBlank { appLabel },
                        action = tag,
                        sentText = replyText
                    )
                    controller.recordExternalAction("auto_reply:$appLabel", true)
                }
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        synchronized(buffer) {
            buffer.removeAll { it.id == key }
            replyActions.remove(key)
            _notifications.value = buffer.toList()
        }
    }

    private fun handleBusyIncomingCall(
        key: String,
        notificationId: String,
        appLabel: String,
        sender: String,
        notification: Notification,
        replyRef: ReplyActionRef?,
        overrideMessage: String? = null
    ) {
        if (!AutoReplyEngine.canHandleCall(key)) return
        val controller = (application as? JarvisApplication)?.controller ?: return
        val prefs = controller.prefs
        val mode = prefs.busyCallAction.value
        val busyMsg = overrideMessage?.takeIf { it.isNotBlank() }
            ?: prefs.busyCallMessage.value.ifBlank { "আমি এখন ব্যস্ত আছি, পরে কল দেব।" }
        val isBn = prefs.uiLanguage.value != "en"

        val answerAction = findCallAction(notification, listOf("answer", "accept", "pick", "রিসিভ", "উত্তর"))
        val declineAction = findCallAction(notification, listOf("decline", "reject", "hang", "dismiss", "কাট", "বাতিল"))

        when (mode) {
            AutoReplyEngine.CALL_ACTION_ANSWER_SPEAKER_TTS -> {
                var answered = false
                if (answerAction != null) {
                    try {
                        answerAction.actionIntent.send()
                        answered = true
                    } catch (_: Exception) {
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.ANSWER_PHONE_CALLS) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    try {
                        val tm = getSystemService(Context.TELECOM_SERVICE) as TelecomManager
                        @Suppress("DEPRECATION")
                        tm.acceptRingingCall()
                        answered = true
                    } catch (_: Exception) {
                    }
                }
                if (answered) {
                    Handler(Looper.getMainLooper()).postDelayed({
                        AutoReplyEngine.speakBusyAnnouncement(this, busyMsg, isBn)
                    }, 1200L)
                    controller.localStore.recordAutomationEvent(appLabel, sender, "busy_answer_tts", busyMsg)
                    controller.recordExternalAction("busy_call:$appLabel", true)
                } else if (replyRef != null && sendReply(notificationId, busyMsg)) {
                    controller.localStore.recordAutomationEvent(appLabel, sender, "busy_reply", busyMsg)
                    controller.recordExternalAction("busy_reply:$appLabel", true)
                }
            }

            AutoReplyEngine.CALL_ACTION_NOTIFY_REPLY -> {
                if (replyRef != null && sendReply(notificationId, busyMsg)) {
                    controller.localStore.recordAutomationEvent(appLabel, sender, "busy_reply", busyMsg)
                    controller.recordExternalAction("busy_reply:$appLabel", true)
                } else {
                    controller.localStore.recordAutomationEvent(appLabel, sender, "busy_alert", busyMsg)
                }
            }

            else -> { // CALL_ACTION_DECLINE_REPLY
                var declined = false
                if (declineAction != null) {
                    try {
                        declineAction.actionIntent.send()
                        declined = true
                    } catch (_: Exception) {
                    }
                }
                val replied = if (replyRef != null) sendReply(notificationId, busyMsg) else false
                val tag = when {
                    declined && replied -> "busy_decline_reply"
                    declined -> "busy_decline"
                    replied -> "busy_reply"
                    else -> "busy_seen"
                }
                controller.localStore.recordAutomationEvent(appLabel, sender, tag, busyMsg)
                controller.recordExternalAction("busy_call:$appLabel", declined || replied)
            }
        }
    }

    private fun isCallNotification(pkg: String, notification: Notification, body: String): Boolean {
        if (notification.category == Notification.CATEGORY_CALL) return true
        val lowerBody = body.lowercase()
        val isCallApp = pkg.contains("imo") || pkg.contains("whatsapp") ||
            pkg.contains("orca") || pkg.contains("dialer") || pkg.contains("telecom") ||
            pkg.contains("phone") || pkg.contains("telegram")
        if (!isCallApp) return false
        val hasCallWords = lowerBody.contains("incoming") || lowerBody.contains("calling") ||
            lowerBody.contains("voice call") || lowerBody.contains("video call") ||
            lowerBody.contains("কল আসছে") || lowerBody.contains("কল")
        val hasAnswerOrDecline = findCallAction(notification, listOf("answer", "accept", "decline", "reject")) != null
        return hasCallWords && hasAnswerOrDecline
    }

    private fun findCallAction(notification: Notification, keywords: List<String>): Notification.Action? {
        val actions = notification.actions ?: return null
        return actions.firstOrNull { action ->
            val label = action.title?.toString()?.lowercase().orEmpty()
            keywords.any { kw -> label.contains(kw) }
        }
    }

    private fun findReplyAction(notification: Notification): ReplyActionRef? {
        val actions = notification.actions ?: return null
        for (action in actions) {
            val inputs = action.remoteInputs ?: continue
            val firstInput = inputs.firstOrNull { it.allowFreeFormInput } ?: continue
            return ReplyActionRef(action, firstInput)
        }
        return null
    }

    private fun resolveAppLabel(pkg: String): String {
        return try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            pkg.substringAfterLast('.')
        }
    }

    fun sendReply(notificationId: String, message: String): Boolean {
        val ref = synchronized(buffer) { replyActions[notificationId] } ?: return false
        return try {
            val intent = Intent()
            val bundle = Bundle().apply {
                putCharSequence(ref.remoteInput.resultKey, message)
            }
            RemoteInput.addResultsToIntent(arrayOf(ref.remoteInput), intent, bundle)
            ref.action.actionIntent.send(this, 0, intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val MAX_ITEMS = 30
        private val SENSITIVE_WORDS = listOf(
            "otp", "verification code", "one-time", "passcode", "pin code", "cvv", "2fa"
        )

        private val buffer = ArrayDeque<JarvisNotificationItem>()
        private val replyActions = mutableMapOf<String, ReplyActionRef>()

        private val _notifications = MutableStateFlow<List<JarvisNotificationItem>>(emptyList())
        val notificationsFlow: StateFlow<List<JarvisNotificationItem>> = _notifications.asStateFlow()

        @Volatile
        var instance: JarvisNotificationListenerService? = null
            private set

        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = "${context.packageName}/${JarvisNotificationListenerService::class.java.name}"
            val shortTarget = "${context.packageName}/.service.JarvisNotificationListenerService"
            return flat.split(':').any { it.equals(target, true) || it.equals(shortTarget, true) }
        }

        private val recentCallTimestamps = mutableMapOf<String, Long>()

        private fun recordAndCheckRepeatCall(key: String): Boolean {
            val now = System.currentTimeMillis()
            synchronized(recentCallTimestamps) {
                val prev = recentCallTimestamps[key]
                recentCallTimestamps[key] = now
                if (recentCallTimestamps.size > 40) {
                    recentCallTimestamps.entries.removeAll { now - it.value > 180_000L }
                }
                return prev != null && (now - prev) in 12_000L..180_000L
            }
        }

        fun clearAll() {
            synchronized(buffer) {
                buffer.clear()
                replyActions.clear()
                _notifications.value = emptyList()
            }
        }
    }
}
