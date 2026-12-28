package com.jarvis.assistant.tools

import android.content.Context

/**
 * Parses common phone commands locally with ZERO internet (alarm, timer, torch,
 * volume, Wi-Fi/Bluetooth settings, battery status) for instant offline use.
 */
object OfflineCommandRouter {

    data class OfflineResult(
        val handled: Boolean,
        val message: String
    )

    fun tryHandle(context: Context, rawText: String, isBn: Boolean): OfflineResult {
        val text = rawText.trim()
        val lower = text.lowercase()
        val direct = DirectTools(context)
        val extra = ExtraDeviceTools(context, com.jarvis.assistant.data.JarvisLocalStore(context), direct, null)

        // Flashlight / Torch ON
        if (matchesAny(lower, "torch on", "flashlight on", "light on", "টর্চ অন", "লাইট অন", "ফ্ল্যাশ অন", "টর্চ জ্বালাও")) {
            val res = direct.setFlashlight(true)
            val ok = res.get("ok")?.asBoolean == true
            return OfflineResult(
                true,
                if (ok) (if (isBn) "টর্চ চালু করেছি (অফলাইন)" else "Flashlight turned ON (offline)")
                else (if (isBn) "টর্চ চালু করা যায়নি" else "Could not turn on flashlight")
            )
        }

        // Flashlight / Torch OFF
        if (matchesAny(lower, "torch off", "flashlight off", "light off", "টর্চ অফ", "লাইট অফ", "ফ্ল্যাশ অফ", "টর্চ বন্ধ")) {
            val res = direct.setFlashlight(false)
            val ok = res.get("ok")?.asBoolean == true
            return OfflineResult(
                true,
                if (ok) (if (isBn) "টর্চ বন্ধ করেছি (অফলাইন)" else "Flashlight turned OFF (offline)")
                else (if (isBn) "টর্চ বন্ধ করা যায়নি" else "Could not turn off flashlight")
            )
        }

        // Wi-Fi panel
        if (matchesAny(lower, "open wifi", "wifi panel", "wifi settings", "ওয়াইফাই খোলো", "ওয়াইফাই খোলো", "wifi")) {
            extra.openSystemPanel("wifi")
            return OfflineResult(true, if (isBn) "Wi-Fi প্যানেল খোলা হয়েছে (অফলাইন)" else "Opened Wi-Fi panel (offline)")
        }

        // Bluetooth panel
        if (matchesAny(lower, "open bluetooth", "bluetooth settings", "ব্লুটুথ খোলো", "bluetooth")) {
            extra.openSystemPanel("bluetooth")
            return OfflineResult(true, if (isBn) "Bluetooth সেটিংস খোলা হয়েছে (অফলাইন)" else "Opened Bluetooth settings (offline)")
        }

        // Volume up / down / mute
        if (matchesAny(lower, "mute", "মিউট", "ভলিউম বন্ধ")) {
            direct.setVolume(0, null)
            return OfflineResult(true, if (isBn) "ভলিউম মিউট করেছি (অফলাইন)" else "Volume muted (offline)")
        }
        if (matchesAny(lower, "volume up", "ভলিউম বাড়াও", "ভলিউম বাড়াও")) {
            direct.setVolume(null, "up")
            return OfflineResult(true, if (isBn) "ভলিউম বাড়িয়েছি (অফলাইন)" else "Volume increased (offline)")
        }
        if (matchesAny(lower, "volume down", "ভলিউম কমাও")) {
            direct.setVolume(null, "down")
            return OfflineResult(true, if (isBn) "ভলিউম কমিয়েছি (অফলাইন)" else "Volume decreased (offline)")
        }

        // Timer: e.g. "timer 5 min", "timer 30 sec", "টাইমার ১০ মিনিট"
        val timerRegex = Regex("""(timer|টাইমার)\s*(\d+)\s*(min|minute|minutes|sec|second|seconds|মিনিট|সেকেন্ড)?""", RegexOption.IGNORE_CASE)
        timerRegex.find(lower)?.let { match ->
            val n = match.groupValues[2].toIntOrNull() ?: return@let
            val unit = match.groupValues[3]
            val seconds = if (unit.contains("sec", true) || unit.contains("সেকেন্ড")) n else n * 60
            val res = direct.setTimer(seconds, "Jarvis Timer")
            val ok = res.get("ok")?.asBoolean == true
            if (ok) {
                return OfflineResult(
                    true,
                    if (isBn) "$n ${if (seconds == n) "সেকেন্ডের" else "মিনিটের"} টাইমার চালু (অফলাইন)"
                    else "Started a ${n}${if (seconds == n) "s" else "m"} timer (offline)"
                )
            }
        }

        // Alarm: e.g. "alarm 7:30", "অ্যালার্ম 6:00"
        val alarmRegex = Regex("""(alarm|অ্যালার্ম)\s*(\d{1,2})[:.](\d{2})""", RegexOption.IGNORE_CASE)
        alarmRegex.find(lower)?.let { match ->
            val h = match.groupValues[2].toIntOrNull()?.coerceIn(0, 23) ?: return@let
            val m = match.groupValues[3].toIntOrNull()?.coerceIn(0, 59) ?: return@let
            val res = direct.setAlarm(h, m, "Jarvis Alarm")
            val ok = res.get("ok")?.asBoolean == true
            if (ok) {
                val hh = h.toString().padStart(2, '0')
                val mm = m.toString().padStart(2, '0')
                return OfflineResult(true, if (isBn) "$hh:$mm-এ অ্যালার্ম সেট হয়েছে (অফলাইন)" else "Alarm set for $hh:$mm (offline)")
            }
        }

        return OfflineResult(false, "")
    }

    private fun matchesAny(text: String, vararg phrases: String): Boolean =
        phrases.any { text.contains(it, ignoreCase = true) }
}
