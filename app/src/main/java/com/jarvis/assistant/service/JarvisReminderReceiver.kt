package com.jarvis.assistant.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import com.jarvis.assistant.JarvisApplication
import com.jarvis.assistant.MainActivity
import java.util.Locale

/**
 * Receives exact scheduled reminders, displays a high-priority notification,
 * marks the reminder as fired, and speaks it aloud via TextToSpeech.
 */
class JarvisReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID).orEmpty()
        val text = intent.getStringExtra(EXTRA_TEXT).orEmpty().ifBlank { "Jarvis Reminder" }

        val app = context.applicationContext as? JarvisApplication
        val isBn = app?.controller?.prefs?.uiLanguage?.value != "en"
        if (id.isNotBlank()) {
            app?.controller?.proStore?.markReminderFired(id)
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Jarvis Reminders",
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(ch)
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pi = PendingIntent.getActivity(
            context,
            id.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (isBn) "জারভিস রিমাইন্ডার" else "Jarvis Reminder")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        nm.notify(2000 + (id.hashCode() and 0x7FFF), notif)

        // Speak the reminder aloud asynchronously
        val pendingResult = goAsync()
        var ttsRef: TextToSpeech? = null
        ttsRef = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                try {
                    val tts = ttsRef
                    tts?.language = if (isBn) Locale("bn", "BD") else Locale.US
                    tts?.speak(
                        if (isBn) "রিমাইন্ডার: $text" else "Reminder: $text",
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "jarvis_rem_$id"
                    )
                } catch (_: Exception) {
                }
            }
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                try {
                    ttsRef?.shutdown()
                } catch (_: Exception) {
                }
                pendingResult.finish()
            }, 6000L)
        }
    }

    companion object {
        private const val CHANNEL_ID = "jarvis_reminders_channel"
        const val EXTRA_ID = "extra_reminder_id"
        const val EXTRA_TEXT = "extra_reminder_text"
    }
}
