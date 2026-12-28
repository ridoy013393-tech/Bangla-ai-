package com.jarvis.assistant.automation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.telecom.TelecomManager
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import java.util.Locale

data class CallAudioCheckResult(
    val hasAnswerPermission: Boolean,
    val hasSmsPermission: Boolean,
    val hasSpeakerOutput: Boolean,
    val hasTtsEngine: Boolean,
    val canVerifyInCallUplink: Boolean,
    val summaryBn: String,
    val summaryEn: String
)

/**
 * Honest device capability probe for auto-call answering + speakerphone TTS.
 * Stock Android blocks direct audio injection into cellular/VoIP voice uplink,
 * so this helper NEVER pretends uplink audio works until the user tests it on a real call.
 */
object CallAudioProbe {

    const val STATUS_UNTESTED = "untested"
    const val STATUS_SUPPORTED = "supported"
    const val STATUS_UNSUPPORTED = "unsupported"

    const val DEFAULT_BUSY_CALL_SPEECH = "আমি Jarvis, রিদয়ের AI সহকারী। তিনি এখন ব্যস্ত।"

    fun runCheck(context: Context, onResult: (CallAudioCheckResult) -> Unit) {
        val appContext = context.applicationContext
        val hasAnswer = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.ANSWER_PHONE_CALLS) ==
            PackageManager.PERMISSION_GRANTED
        val hasSms = ContextCompat.checkSelfPermission(appContext, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED

        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val hasSpeaker = if (audio == null) {
            false
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audio.availableCommunicationDevices.any {
                it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
            }
        } else {
            true
        }

        // Probe real TTS engine initialization on main thread
        Handler(Looper.getMainLooper()).post {
            var tts: TextToSpeech? = null
            try {
                tts = TextToSpeech(appContext) { status ->
                    val ok = status == TextToSpeech.SUCCESS
                    val bnAvail = if (ok) {
                        val langRes = tts?.isLanguageAvailable(Locale.forLanguageTag("bn-BD"))
                        langRes != TextToSpeech.LANG_MISSING_DATA && langRes != TextToSpeech.LANG_NOT_SUPPORTED
                    } else false
                    try {
                        tts?.shutdown()
                    } catch (_: Exception) {
                    }

                    val summaryBn = buildString {
                        append("ANSWER_PHONE_CALLS: ${if (hasAnswer) "✓" else "✗"} • ")
                        append("SEND_SMS: ${if (hasSms) "✓" else "✗"} • ")
                        append("স্পিকার: ${if (hasSpeaker) "✓" else "✗"} • ")
                        append("বাংলা TTS: ${if (bnAvail) "✓" else if (ok) "শুধু ডিফল্ট" else "✗"}\n")
                        append("Android কলে সরাসরি অডিও ইনজেক্ট ব্লক করে — আসল কল দিয়ে পরীক্ষা করে নিচে নিশ্চিত করুন কলার স্পিকারের কথা শুনতে পান কিনা। না পেলে কল কেটে SMS পাঠানো হবে।")
                    }
                    val summaryEn = buildString {
                        append("ANSWER_PHONE_CALLS: ${if (hasAnswer) "✓" else "✗"} • ")
                        append("SEND_SMS: ${if (hasSms) "✓" else "✗"} • ")
                        append("Speaker: ${if (hasSpeaker) "✓" else "✗"} • ")
                        append("Bengali TTS: ${if (bnAvail) "✓" else if (ok) "default only" else "✗"}\n")
                        append("Android blocks direct call uplink injection — test on a real call and confirm below whether the caller hears speaker audio. Otherwise calls will be declined with SMS.")
                    }
                    onResult(
                        CallAudioCheckResult(
                            hasAnswerPermission = hasAnswer,
                            hasSmsPermission = hasSms,
                            hasSpeakerOutput = hasSpeaker,
                            hasTtsEngine = ok,
                            canVerifyInCallUplink = false, // Requires real-call human verification
                            summaryBn = summaryBn,
                            summaryEn = summaryEn
                        )
                    )
                }
            } catch (_: Exception) {
                onResult(
                    CallAudioCheckResult(
                        hasAnswerPermission = hasAnswer,
                        hasSmsPermission = hasSms,
                        hasSpeakerOutput = hasSpeaker,
                        hasTtsEngine = false,
                        canVerifyInCallUplink = false,
                        summaryBn = "TTS ইঞ্জিন পরীক্ষা করা যায়নি — নিরাপদ ফলব্যাক হিসেবে কল কেটে SMS পাঠানো হবে।",
                        summaryEn = "Could not probe TTS engine — safe fallback will decline and send SMS."
                    )
                )
            }
        }
    }

    fun tryEndRingingCall(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ANSWER_PHONE_CALLS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return try {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            @Suppress("DEPRECATION")
            tm.endCall()
        } catch (_: Exception) {
            false
        }
    }

    fun trySendFallbackSms(context: Context, phoneNumber: String?, message: String): Boolean {
        val number = phoneNumber?.filter { it.isDigit() || it == '+' }.orEmpty()
        if (number.length < 5) return false
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return try {
            val sm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            val parts = sm.divideMessage(message.trim())
            if (parts.size > 1) {
                sm.sendMultipartTextMessage(number, null, parts, null, null)
            } else {
                sm.sendTextMessage(number, null, message.trim(), null, null)
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
