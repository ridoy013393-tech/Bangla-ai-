package com.jarvis.assistant.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.R
import com.jarvis.assistant.JarvisApplication
import com.jarvis.assistant.MainActivity

/**
 * Always-on microphone foreground service keeping offline Vosk wake word active with screen off.
 * Renews its partial wake lock periodically and shows a quiet IMPORTANCE_LOW notification
 * with Listen and Stop actions.
 */
class JarvisForegroundService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private val renewHandler = Handler(Looper.getMainLooper())
    private val renewRunnable = object : Runnable {
        override fun run() {
            acquireWakeLock()
            renewHandler.postDelayed(this, WAKE_RENEW_INTERVAL_MS)
        }
    }

    private var triggerReceiver: android.content.BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "jarvis:wake_word").apply {
            setReferenceCounted(false)
        }
        acquireWakeLock()
        renewHandler.postDelayed(renewRunnable, WAKE_RENEW_INTERVAL_MS)
        registerDeviceTriggers()
    }

    private fun registerDeviceTriggers() {
        val rx = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val app = application as? JarvisApplication ?: return
                when (intent?.action) {
                    Intent.ACTION_POWER_CONNECTED ->
                        app.controller.onDeviceTrigger(com.jarvis.assistant.data.JarvisProStore.EVENT_CHARGER_CONNECTED)
                    Intent.ACTION_POWER_DISCONNECTED ->
                        app.controller.onDeviceTrigger(com.jarvis.assistant.data.JarvisProStore.EVENT_CHARGER_DISCONNECTED)
                    Intent.ACTION_BATTERY_LOW ->
                        app.controller.onDeviceTrigger(com.jarvis.assistant.data.JarvisProStore.EVENT_BATTERY_LOW)
                    Intent.ACTION_HEADSET_PLUG -> {
                        if (intent.getIntExtra("state", 0) == 1) {
                            app.controller.onDeviceTrigger(com.jarvis.assistant.data.JarvisProStore.EVENT_HEADSET_CONNECTED)
                        }
                    }
                }
            }
        }
        val filter = android.content.IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(Intent.ACTION_HEADSET_PLUG)
        }
        try {
            registerReceiver(rx, filter)
            triggerReceiver = rx
        } catch (_: Exception) {
        }
    }

    private fun acquireWakeLock() {
        try {
            wakeLock?.acquire(WAKE_LOCK_TIMEOUT_MS)
        } catch (_: Exception) {
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_TASK -> {
                val app = application as JarvisApplication
                app.controller.stopCurrentTaskOnly()
                updateNotification(null)
                return START_STICKY
            }
            ACTION_UPDATE_STATUS -> {
                val status = intent.getStringExtra(EXTRA_STATUS)
                updateNotification(status)
                return START_STICKY
            }
        }

        val notif = buildNotification(this, null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }

        // Ensure wake engine is running if service was restarted by system after process death
        try {
            val app = application as JarvisApplication
            app.controller.ensureWakeWordRunningIfAllowed()
        } catch (_: Exception) {
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        try {
            val app = application as JarvisApplication
            if (app.controller.prefs.wakeWordEnabled.value && app.controller.hasMicPermission()) {
                val restartIntent = Intent(applicationContext, JarvisForegroundService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(restartIntent)
                } else {
                    startService(restartIntent)
                }
            }
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        renewHandler.removeCallbacks(renewRunnable)
        try {
            triggerReceiver?.let { unregisterReceiver(it) }
        } catch (_: Exception) {
        }
        triggerReceiver = null
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Exception) {
        }
        wakeLock = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateNotification(taskStatus: String?) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(this, taskStatus))
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "jarvis_wake_channel"
        private const val NOTIFICATION_ID = 1001
        private const val WAKE_LOCK_TIMEOUT_MS = 55 * 60 * 1000L
        private const val WAKE_RENEW_INTERVAL_MS = 45 * 60 * 1000L
        private const val ACTION_STOP_TASK = "com.jarvis.assistant.ACTION_STOP_TASK"
        private const val ACTION_UPDATE_STATUS = "com.jarvis.assistant.ACTION_UPDATE_STATUS"
        private const val EXTRA_STATUS = "extra_status"

        fun updateTaskNotification(context: Context, status: String?) {
            try {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification(context, status))
            } catch (_: Exception) {
            }
        }

        private fun buildNotification(context: Context, taskStatus: String?): Notification {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val contentPending = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val listenIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                putExtra(JarvisTileService.EXTRA_START_SESSION, true)
            }
            val listenPending = PendingIntent.getActivity(
                context,
                2,
                listenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val contentText = if (!taskStatus.isNullOrBlank()) {
                taskStatus
            } else {
                context.getString(R.string.notification_listening)
            }

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle(context.getString(R.string.notification_title))
                .setContentText(contentText)
                .setContentIntent(contentPending)
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .addAction(0, "Talk", listenPending)

            if (!taskStatus.isNullOrBlank()) {
                val stopIntent = Intent(context, JarvisForegroundService::class.java).apply {
                    action = ACTION_STOP_TASK
                }
                val stopPending = PendingIntent.getService(
                    context,
                    1,
                    stopIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(
                    0,
                    context.getString(R.string.notification_action_stop),
                    stopPending
                )
            }

            return builder.build()
        }
    }
}
