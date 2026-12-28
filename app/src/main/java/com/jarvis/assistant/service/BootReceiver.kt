package com.jarvis.assistant.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jarvis.assistant.JarvisApplication

/**
 * Restarts offline wake word foreground service after device reboot or app update
 * when both wake word and auto-start on boot are enabled.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        try {
            val app = context.applicationContext as? JarvisApplication ?: return
            val controller = app.controller
            if (controller.prefs.wakeWordEnabled.value &&
                controller.prefs.bootAutoStart.value &&
                controller.hasMicPermission()
            ) {
                controller.syncWakeWordService()
            }
            WeeklySecurityScheduler.sync(
                context,
                controller.prefs.weeklySecurityCheckEnabled.value
            )
        } catch (_: Exception) {
            // Android 14+ may restrict background microphone FGS starts on cold boot; user can tap tile/app
        }
    }
}
