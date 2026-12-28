package com.jarvis.assistant.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import com.jarvis.assistant.JarvisApplication

/**
 * Activates Jarvis voice session on wired/Bluetooth headset button double-press or voice-assist key.
 */
class HeadsetButtonReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_MEDIA_BUTTON) return
        val event = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
        } ?: return
        if (event.action != KeyEvent.ACTION_DOWN) return

        val isAssistKey = event.keyCode == KeyEvent.KEYCODE_HEADSETHOOK ||
            event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
            event.keyCode == KeyEvent.KEYCODE_VOICE_ASSIST
        if (!isAssistKey) return

        val now = System.currentTimeMillis()
        val shouldTrigger = if (event.keyCode == KeyEvent.KEYCODE_VOICE_ASSIST) {
            true
        } else {
            val diff = now - lastTapMs
            lastTapMs = now
            diff in 120L..550L
        }
        if (shouldTrigger) {
            val controller = (context.applicationContext as? JarvisApplication)?.controller ?: return
            controller.toggleLiveSession()
        }
    }

    companion object {
        @Volatile
        private var lastTapMs: Long = 0L
    }
}
