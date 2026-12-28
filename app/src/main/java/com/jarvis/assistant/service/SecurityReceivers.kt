package com.jarvis.assistant.service

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.jarvis.assistant.JarvisApplication
import com.jarvis.assistant.MainActivity
import com.jarvis.assistant.security.DeviceSecurityScanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object SecurityNotifications {
    const val CHANNEL_ID = "jarvis_security_quiet"
    const val EXTRA_OPEN_SECURITY = "open_security_hub"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Jarvis Security Checks",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Quiet alerts for new app audits and weekly security checks"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun showQuietAlert(context: Context, id: Int, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_SECURITY, true)
        }
        val pi = PendingIntent.getActivity(
            context,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notif)
        } catch (_: SecurityException) {
        }
    }
}

/**
 * Checks each newly installed app when ACTION_PACKAGE_ADDED fires (ignoring app updates).
 * Flags sideloaded apps with SMS/mic/camera/overlay permissions as "risky", never "virus".
 */
class PackageInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_PACKAGE_ADDED) return
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
        val pkgName = intent.data?.schemeSpecificPart ?: return
        if (pkgName == context.packageName) return

        val app = context.applicationContext as? JarvisApplication ?: return
        if (!app.controller.prefs.newAppAlertEnabled.value) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val audited = DeviceSecurityScanner.auditSinglePackage(context, pkgName)
                if (audited != null && audited.isRisky) {
                    val isBn = app.controller.prefs.uiLanguage.value != "en"
                    val perms = audited.sensitivePermissions.joinToString(", ")
                    val title = if (isBn) {
                        "নতুন ঝুঁকিপূর্ণ অ্যাপ: ${audited.appLabel}"
                    } else {
                        "Risky new app: ${audited.appLabel}"
                    }
                    val body = if (isBn) {
                        "প্লে স্টোরের বাইরে থেকে ইনস্টল হয়েছে এবং $perms পারমিশন চায়। ট্যাপ করে অডিট দেখুন।"
                    } else {
                        "Sideloaded app requests $perms. Tap to review in Security Audit."
                    }
                    SecurityNotifications.showQuietAlert(context, pkgName.hashCode(), title, body)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * Schedules a quiet weekly background security check via AlarmManager (zero extra libraries).
 */
object WeeklySecurityScheduler {
    private const val REQUEST_CODE = 7109

    fun sync(context: Context, enabled: Boolean) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, WeeklySecurityReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (!enabled) {
            am.cancel(pi)
            return
        }
        val firstTrigger = System.currentTimeMillis() + AlarmManager.INTERVAL_DAY * 7L
        try {
            am.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                firstTrigger,
                AlarmManager.INTERVAL_DAY * 7L,
                pi
            )
        } catch (_: SecurityException) {
        }
    }
}

class WeeklySecurityReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? JarvisApplication ?: return
        if (!app.controller.prefs.weeklySecurityCheckEnabled.value) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val report = DeviceSecurityScanner.runSecurityCheck(context)
                val spyRisks = DeviceSecurityScanner.buildSpyRiskReport(context).count { !it.isSelf }
                val riskyCount = DeviceSecurityScanner.auditInstalledApps(context).count { it.isRisky }
                app.controller.prefs.setLastSecurityCheckMs(System.currentTimeMillis())

                val isBn = app.controller.prefs.uiLanguage.value != "en"
                val title = if (isBn) {
                    "সাপ্তাহিক নিরাপত্তা চেক (${report.score}/100)"
                } else {
                    "Weekly security check (${report.score}/100)"
                }
                val body = if (isBn) {
                    "ঝুঁকিপূর্ণ সাইডলোডেড অ্যাপ: $riskyCount টি • স্পাই-রিস্ক অ্যাক্সেস: $spyRisks টি। বিস্তারিত দেখতে ট্যাপ করুন।"
                } else {
                    "Risky sideloaded apps: $riskyCount • Elevated access apps: $spyRisks. Tap to review."
                }
                SecurityNotifications.showQuietAlert(context, 7109, title, body)
            } finally {
                pending.finish()
            }
        }
    }
}
