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
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.jarvis.assistant.automation.CallAudioProbe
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

        // Never skip alerting the user about OTP / password / money / personal info!
        val combinedText = "$title $body"
        val isSensitive = !isIncomingCall && AutoReplyEngine.isSensitiveMessage(combinedText)
        val replyRef = findReplyAction(notification)
        val appLabel = resolveAppLabel(pkg)

        if (isSensitive) {
            val controller = (application as? JarvisApplication)?.controller
            val isBn = controller?.prefs?.uiLanguage?.value != "en"
            val senderLabel = title.ifBlank { appLabel }.take(50)
            if (controller != null && (controller.prefs.autoReplyEnabled.value || controller.prefs.keepReplyingContacts.value.isNotEmpty())) {
                SecurityNotifications.showQuietAlert(
                    this,
                    ("sens:$pkg:$senderLabel").hashCode(),
                    if (isBn) "নিজে উত্তর দিন: $senderLabel" else "Manual reply needed: $senderLabel",
                    if (isBn) "OTP, পাসওয়ার্ড, টাকা বা ব্যক্তিগত তথ্য সংক্রান্ত মেসেজ — Jarvis উত্তর দেয়নি।"
                    else "Sensitive topic (OTP/password/money/personal info) — Jarvis did not reply."
                )
                controller.localStore.recordAutomationEvent(
                    appLabel = appLabel,
                    sender = senderLabel,
                    action = "sensitive_skipped_alerted",
                    sentText = if (isBn) "স্বয়ংক্রিয় উত্তর বন্ধ রাখা হয়েছে" else "Skipped auto-reply for safety"
                )
            }
            return
        }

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
        val handleCallsNow = prefs.busyModeEnabled.value || prefs.autoCallAnswerEnabled.value || (activeSchedule?.handleCalls == true)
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

        // Strict Allowlist ONLY rule for incoming calls & auto-replies
        val phoneNumberHint = lookupCallerPhone(item.sender)
        val isAllowedContact = prefs.isContactAllowed(item.sender, phoneNumberHint)

        if (isIncomingCall && handleCallsNow) {
            if (!isAllowedContact) {
                // Do not touch calls from contacts not explicitly allowed by the user
                return
            }
            val scheduleMsg = activeSchedule?.customMessage?.takeIf { it.isNotBlank() }
            handleBusyIncomingCall(
                key = "$pkg:${item.sender.lowercase()}",
                notificationId = item.id,
                appLabel = appLabel,
                sender = item.sender.ifBlank { appLabel },
                phoneNumber = phoneNumberHint,
                notification = notification,
                replyRef = replyRef,
                overrideMessage = scheduleMsg
            )
            return
        }

        val keepList = prefs.keepReplyingContacts.value
        val isKeepReplyingMatch = !isIncomingCall && item.sender.isNotBlank() &&
            keepList.any { target ->
                val t = target.trim().lowercase()
                t.isNotEmpty() && (senderLower.contains(t) || t.contains(senderLower))
            }

        if (!isIncomingCall && (handleMessagesNow || isKeepReplyingMatch)) {
            // 1. NEVER reply in group chats (strict rule)
            val isGroup = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false) ||
                !extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE).isNullOrBlank()
            if (isGroup) return

            // 2. Check supported messaging app
            val isKnownOrSms = AutoReplyEngine.SUPPORTED_APPS.any { it.packageName == pkg } ||
                pkg.contains(".mms") || pkg.contains("messaging") || pkg.contains("imo.android") ||
                pkg.contains("whatsapp") || pkg.contains("telegram") || pkg.contains("orca")
            val appAllowed = isKeepReplyingMatch ||
                (pkg in prefs.autoReplyApps.value) ||
                (activeSchedule?.handleMessages == true && isKnownOrSms) ||
                (prefs.autoReplyEnabled.value && (pkg.contains(".mms") || pkg.contains("messaging")) &&
                    "com.google.android.apps.messaging" in prefs.autoReplyApps.value)
            if (!appAllowed) return

            // 3. STRICT ALLOWLIST ONLY: must match selected contacts (or explicit keepReplying contact)
            if (!isAllowedContact && !isKeepReplyingMatch) return

            // 4. Honor exclusion list
            val excluded = prefs.excludedContacts.value
                .split(',')
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
            if (excluded.any { senderLower.contains(it) }) return

            // 5. If WhatsApp / imo / chat notification has NO RemoteInput reply button, notify user honestly
            if (replyRef == null) {
                val isBn = prefs.uiLanguage.value != "en"
                val senderLabel = item.sender.ifBlank { appLabel }
                SecurityNotifications.showQuietAlert(
                    this,
                    ("noreply:$pkg:$senderLabel").hashCode(),
                    if (isBn) "রিপ্লাই বাটন পাওয়া যায়নি ($appLabel)" else "No reply button ($appLabel)",
                    if (isBn) "$senderLabel-এর মেসেজে RemoteInput রিপ্লাই বাটন নেই। নিজে রিপ্লাই দিন।"
                    else "No reply button found on $senderLabel's notification. Please reply manually."
                )
                controller.localStore.recordAutomationEvent(
                    appLabel = appLabel,
                    sender = senderLabel,
                    action = "no_reply_button",
                    sentText = if (isBn) "ইউজারকে জানানো হয়েছে" else "User notified to reply manually"
                )
                return
            }

            // 6. Duplicate & strict 1-per-minute cooldown check
            val senderKey = "$pkg:$senderLower"
            if (AutoReplyEngine.isDuplicateIncoming(senderKey, item.text)) return
            if (!AutoReplyEngine.canAutoReplySender(senderKey, continuousMode = isKeepReplyingMatch)) return

            AutoReplyEngine.recordTurn(senderKey, fromOtherPerson = true, text = item.text)

            val apiKey = prefs.getApiKey()
            val useAi = if (isKeepReplyingMatch) true else prefs.autoReplyAiMode.value
            val replyLang = prefs.language.value
            val template = activeSchedule?.customMessage?.takeIf { it.isNotBlank() }
                ?: prefs.autoReplyTemplate.value
            val busyNow = handleCallsNow
            val personaNote = if (isKeepReplyingMatch) prefs.keepReplyingNote.value else ""
            val isFirstReply = !prefs.hasDisclosedAiInChat(senderKey)

            scope.launch {
                val result = AutoReplyEngine.generateReplyBlocking(
                    apiKey = apiKey,
                    useAi = useAi,
                    replyLanguage = replyLang,
                    appLabel = appLabel,
                    senderKey = senderKey,
                    sender = item.sender,
                    incomingText = item.text,
                    template = template,
                    busyMode = busyNow,
                    continuousMode = isKeepReplyingMatch,
                    personaNote = personaNote,
                    isFirstReplyInChat = isFirstReply
                )
                val sent = sendReply(item.id, result.text)
                if (sent) {
                    if (isFirstReply) prefs.markAiDisclosedInChat(senderKey)
                    AutoReplyEngine.recordTurn(senderKey, fromOtherPerson = false, text = result.text)
                    val tag = when {
                        isFirstReply -> "first_ai_reply"
                        isKeepReplyingMatch && result.usedAi -> "keep_reply_ai"
                        isKeepReplyingMatch -> "keep_reply:${result.errorNote ?: "tpl"}"
                        activeSchedule != null -> "schedule:${activeSchedule.label}"
                        result.usedAi -> "ai_reply"
                        result.errorNote != null && useAi -> "tpl:${result.errorNote}"
                        else -> "template_reply"
                    }
                    controller.localStore.recordAutomationEvent(
                        appLabel = appLabel,
                        sender = item.sender.ifBlank { appLabel },
                        action = tag,
                        sentText = result.text
                    )
                    controller.recordExternalAction(
                        if (isKeepReplyingMatch) "keep_reply:$appLabel" else "auto_reply:$appLabel",
                        true
                    )
                }
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        cancelPendingCallForKey(key)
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
        phoneNumber: String?,
        notification: Notification,
        replyRef: ReplyActionRef?,
        overrideMessage: String? = null
    ) {
        if (!AutoReplyEngine.canHandleCall(key)) return
        val controller = (application as? JarvisApplication)?.controller ?: return
        val prefs = controller.prefs
        val busyMsg = overrideMessage?.takeIf { it.isNotBlank() }
            ?: prefs.busyCallMessage.value.ifBlank { CallAudioProbe.DEFAULT_BUSY_CALL_SPEECH }
        val isBn = prefs.uiLanguage.value != "en"

        val wantsAnswerSpeaker = prefs.autoCallAnswerEnabled.value ||
            prefs.busyCallAction.value == AutoReplyEngine.CALL_ACTION_ANSWER_SPEAKER_TTS
        val answerAction = findCallAction(notification, listOf("answer", "accept", "pick", "রিসিভ", "উত্তর"))
        val declineAction = findCallAction(notification, listOf("decline", "reject", "hang", "dismiss", "কাট", "বাতিল"))

        if (wantsAnswerSpeaker) {
            // HONEST AUDIO CHECK: Never pretend in-call audio works if probe hasn't confirmed it!
            val probeStatus = prefs.callAudioProbeStatus.value
            val hasAnswerPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.ANSWER_PHONE_CALLS) ==
                PackageManager.PERMISSION_GRANTED

            if (probeStatus != CallAudioProbe.STATUS_SUPPORTED || (!hasAnswerPerm && answerAction == null)) {
                // Decline cleanly & send SMS fallback (never fake it)
                var declined = CallAudioProbe.tryEndRingingCall(this)
                if (!declined && declineAction != null) {
                    try {
                        declineAction.actionIntent.send()
                        declined = true
                    } catch (_: Exception) {
                    }
                }
                val smsSent = CallAudioProbe.trySendFallbackSms(this, phoneNumber, busyMsg)
                val replySent = !smsSent && replyRef != null && sendReply(notificationId, busyMsg)
                val note = when {
                    smsSent -> "কল কেটে SMS পাঠানো হয়েছে (কল-অডিও পরীক্ষিত/সমর্থিত নয়)"
                    replySent -> "কল কেটে রিপ্লাই পাঠানো হয়েছে"
                    declined -> "কল কাটা হয়েছে (SMS পারমিশন/নম্বর পাওয়া যায়নি)"
                    else -> "কল-অডিও সমর্থিত নয় — কল রিসিভ করা হয়নি"
                }
                controller.localStore.recordAutomationEvent(appLabel, sender, "call_fallback_sms", note)
                controller.recordExternalAction("call_fallback:$appLabel", declined || smsSent || replySent)
                return
            }

            // Wait 5 seconds, then answer with TelecomManager.acceptRingingCall() and speak on speakerphone
            cancelPendingCallForKey(notificationId)
            val runnable = Runnable {
                pendingCallRunnables.remove(notificationId)
                if (!prefs.autoCallAnswerEnabled.value && !prefs.busyModeEnabled.value) return@Runnable
                var answered = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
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
                if (!answered && answerAction != null) {
                    try {
                        answerAction.actionIntent.send()
                        answered = true
                    } catch (_: Exception) {
                    }
                }
                if (answered) {
                    mainHandler.postDelayed({
                        AutoReplyEngine.speakBusyAnnouncement(this, busyMsg, isBn)
                    }, 1200L)
                    controller.localStore.recordAutomationEvent(appLabel, sender, "auto_answer_5s_tts", busyMsg)
                    controller.recordExternalAction("auto_call:$appLabel", true)
                } else {
                    val smsSent = CallAudioProbe.trySendFallbackSms(this, phoneNumber, busyMsg)
                    controller.localStore.recordAutomationEvent(
                        appLabel,
                        sender,
                        "auto_answer_failed",
                        if (smsSent) "রিসিভ ব্যর্থ — SMS পাঠানো হয়েছে" else "রিসিভ করা যায়নি"
                    )
                }
            }
            pendingCallRunnables[notificationId] = runnable
            mainHandler.postDelayed(runnable, 5000L)
            controller.localStore.recordAutomationEvent(
                appLabel,
                sender,
                "auto_call_waiting_5s",
                if (isBn) "৫ সেকেন্ড পর রিসিভ হবে..." else "Answering in 5 seconds..."
            )
            return
        }

        // Standard decline + SMS/reply fallback mode
        when (prefs.busyCallAction.value) {
            AutoReplyEngine.CALL_ACTION_NOTIFY_REPLY -> {
                val replied = replyRef != null && sendReply(notificationId, busyMsg)
                val smsSent = !replied && CallAudioProbe.trySendFallbackSms(this, phoneNumber, busyMsg)
                controller.localStore.recordAutomationEvent(
                    appLabel, sender,
                    if (replied || smsSent) "busy_reply" else "busy_alert",
                    busyMsg
                )
            }

            else -> {
                var declined = CallAudioProbe.tryEndRingingCall(this)
                if (!declined && declineAction != null) {
                    try {
                        declineAction.actionIntent.send()
                        declined = true
                    } catch (_: Exception) {
                    }
                }
                val smsSent = CallAudioProbe.trySendFallbackSms(this, phoneNumber, busyMsg)
                val replied = !smsSent && replyRef != null && sendReply(notificationId, busyMsg)
                val tag = when {
                    declined && smsSent -> "decline_and_sms"
                    declined && replied -> "busy_decline_reply"
                    declined -> "busy_decline"
                    smsSent -> "sms_sent"
                    replied -> "busy_reply"
                    else -> "busy_seen"
                }
                controller.localStore.recordAutomationEvent(appLabel, sender, tag, busyMsg)
                controller.recordExternalAction("busy_call:$appLabel", declined || smsSent || replied)
            }
        }
    }

    private fun lookupCallerPhone(sender: String): String? {
        val cleaned = sender.trim()
        if (cleaned.isEmpty()) return null
        val directDigits = cleaned.filter { it.isDigit() || it == '+' }
        if (directDigits.length >= 6 && cleaned.all { it.isDigit() || it in "+- ()" }) {
            return directDigits
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        return try {
            contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$cleaned%"),
                null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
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

        private val mainHandler = Handler(Looper.getMainLooper())
        private val pendingCallRunnables = mutableMapOf<String, Runnable>()

        private fun cancelPendingCallForKey(key: String) {
            pendingCallRunnables.remove(key)?.let { mainHandler.removeCallbacks(it) }
        }

        fun cancelAllPendingAutoCalls() {
            pendingCallRunnables.values.forEach { mainHandler.removeCallbacks(it) }
            pendingCallRunnables.clear()
        }

        fun clearAll() {
            cancelAllPendingAutoCalls()
            synchronized(buffer) {
                buffer.clear()
                replyActions.clear()
                _notifications.value = emptyList()
            }
        }
    }
}
