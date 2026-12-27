package com.jarvis.assistant.service

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.jarvis.assistant.tools.BlockedApps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque

data class JarvisNotificationItem(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val sender: String,
    val text: String,
    val timestampMs: Long,
    val canReply: Boolean
)

private data class ReplyActionRef(
    val action: Notification.Action,
    val remoteInput: RemoteInput
)

/**
 * Listens for non-sensitive incoming notifications, maintains an in-memory buffer of the last 25 items,
 * and allows user-confirmed replies via RemoteInput.
 */
class JarvisNotificationListenerService : NotificationListenerService() {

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
        if (posted.isOngoing) return

        val extras = posted.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val body = bigText.ifEmpty {
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        }
        if (title.isEmpty() && body.isEmpty()) return

        // Skip sensitive OTP / password notifications to protect user security
        val combinedLower = "$title $body".lowercase()
        if (SENSITIVE_WORDS.any { combinedLower.contains(it) }) return

        val replyRef = findReplyAction(posted.notification)
        val appLabel = try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            pkg.substringAfterLast('.')
        }

        val item = JarvisNotificationItem(
            id = posted.key,
            packageName = pkg,
            appLabel = appLabel,
            sender = title.take(60),
            text = body.replace('\n', ' ').take(200),
            timestampMs = posted.postTime,
            canReply = replyRef != null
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
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        synchronized(buffer) {
            buffer.removeAll { it.id == key }
            replyActions.remove(key)
            _notifications.value = buffer.toList()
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
        private const val MAX_ITEMS = 25
        private val SENSITIVE_WORDS = listOf("otp", "verification code", "one-time", "passcode", "pin code", "cvv", "2fa")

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

        fun clearAll() {
            synchronized(buffer) {
                buffer.clear()
                replyActions.clear()
                _notifications.value = emptyList()
            }
        }
    }
}
