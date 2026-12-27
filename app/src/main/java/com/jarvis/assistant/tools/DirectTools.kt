package com.jarvis.assistant.tools

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.google.gson.JsonObject

/**
 * Fast, direct Android system tools that bypass UI tapping.
 */
class DirectTools(private val context: Context) {

    private val appContext = context.applicationContext

    fun openApp(appName: String): JsonObject {
        if (BlockedApps.isAppNameBlocked(appName)) {
            return err("blocked_app", "That app is blocked for safety. Please open it yourself.")
        }

        val pm = appContext.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcherIntent, 0)
        val target = apps.firstOrNull {
            it.loadLabel(pm).toString().equals(appName.trim(), ignoreCase = true)
        } ?: apps.firstOrNull {
            it.loadLabel(pm).toString().contains(appName.trim(), ignoreCase = true)
        }

        if (target == null) {
            return err("not_found", "App '$appName' not found.")
        }

        val pkg = target.activityInfo.packageName
        if (BlockedApps.isPackageBlocked(pkg)) {
            return err("blocked_app", "That app is blocked for safety. Please open it yourself.")
        }

        val launch = pm.getLaunchIntentForPackage(pkg)
            ?: return err("launch_failed", "Could not launch $appName.")
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        appContext.startActivity(launch)
        return ok("Opened ${target.loadLabel(pm)}.")
    }

    fun openUrl(rawUrl: String): JsonObject {
        val url = rawUrl.trim()
        if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            return err("invalid_url", "Only http or https URLs are allowed.")
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            ok("Opened URL.")
        } catch (_: Exception) {
            err("open_failed", "Could not open URL.")
        }
    }

    fun mediaControl(action: String): JsonObject {
        val keyCode = when (action.lowercase()) {
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "toggle" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "stop" -> KeyEvent.KEYCODE_MEDIA_STOP
            else -> return err("invalid_action", "Unknown media action: $action")
        }
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        return ok("Media $action sent.")
    }

    fun setVolume(percent: Int?, direction: String?): JsonObject {
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        when {
            percent != null -> {
                val clamped = percent.coerceIn(0, 100)
                val target = Math.round(max * (clamped / 100f))
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                return ok("Volume set to $clamped%.")
            }
            direction.equals("up", true) -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                return ok("Volume raised.")
            }
            direction.equals("down", true) -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
                return ok("Volume lowered.")
            }
            direction.equals("mute", true) -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
                return ok("Volume muted.")
            }
            else -> return err("invalid_args", "Provide percent or direction.")
        }
    }

    fun setFlashlight(on: Boolean): JsonObject {
        return try {
            val cam = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cam.cameraIdList.firstOrNull { id ->
                cam.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return err("no_flash", "No flashlight available.")
            cam.setTorchMode(cameraId, on)
            ok(if (on) "Flashlight on." else "Flashlight off.")
        } catch (_: Exception) {
            err("flash_failed", "Could not change flashlight state.")
        }
    }

    fun setAlarm(hour: Int, minute: Int, label: String?): JsonObject {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                if (!label.isNullOrBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label.trim())
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            ok("Alarm set for %02d:%02d.".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        } catch (_: Exception) {
            err("alarm_failed", "Could not set alarm.")
        }
    }

    fun setTimer(seconds: Int, label: String?): JsonObject {
        return try {
            val safeSeconds = seconds.coerceIn(1, 86_400)
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, safeSeconds)
                if (!label.isNullOrBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, label.trim())
                putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            ok("Timer started for $safeSeconds seconds.")
        } catch (_: Exception) {
            err("timer_failed", "Could not start timer.")
        }
    }

    fun callContact(nameOrNumber: String, userConfirmed: Boolean): JsonObject {
        if (!userConfirmed) {
            return err("needs_confirmation", "Confirm before calling '$nameOrNumber'.")
        }
        val query = nameOrNumber.trim()
        val isPhone = query.all { it.isDigit() || it in "+-() " } && query.count { it.isDigit() } >= 3

        val number = if (isPhone) {
            query
        } else {
            val hasContacts = ContextCompat.checkSelfPermission(
                appContext, Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasContacts) {
                PermissionProxyActivity.launchIfMissing(appContext, Manifest.permission.READ_CONTACTS)
                return err("permission_needed", "Contacts permission requested. Try again after allowing.")
            }
            lookupContactNumber(query)
                ?: return err("not_found", "Contact '$query' not found.")
        }

        val hasCall = ContextCompat.checkSelfPermission(
            appContext, Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        val intent = Intent(
            if (hasCall) Intent.ACTION_CALL else Intent.ACTION_DIAL,
            Uri.parse("tel:${Uri.encode(number)}")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        return try {
            appContext.startActivity(intent)
            ok(if (hasCall) "Calling $query." else "Dialer opened for $query.")
        } catch (_: Exception) {
            err("call_failed", "Could not place call.")
        }
    }

    private fun lookupContactNumber(name: String): String? {
        val cursor = appContext.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$name%"),
            null
        ) ?: return null

        cursor.use {
            if (it.moveToFirst()) {
                return it.getString(1)
            }
        }
        return null
    }

    companion object {
        fun ok(message: String): JsonObject = JsonObject().apply {
            addProperty("ok", true)
            addProperty("message", message)
        }

        fun err(code: String, hint: String): JsonObject = JsonObject().apply {
            addProperty("ok", false)
            addProperty("error", code)
            addProperty("hint", hint)
        }
    }
}
