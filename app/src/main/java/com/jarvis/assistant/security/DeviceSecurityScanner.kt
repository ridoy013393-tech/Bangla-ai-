package com.jarvis.assistant.security

import android.Manifest
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Local security auditor: device posture check, spy-risk access report,
 * sideloaded app permission audit (calls flagged apps "risky", never "virus"),
 * optional VirusTotal SHA-256 hash-only lookup, Play Protect shortcut,
 * and safe Android system uninstall dialog launcher.
 */
object DeviceSecurityScanner {

    private val KNOWN_STORE_INSTALLERS = setOf(
        "com.android.vending", // Google Play Store
        "com.google.android.feedback",
        "com.sec.android.app.samsungapps", // Galaxy Store
        "com.amazon.venezia",
        "com.huawei.appmarket",
        "com.xiaomi.mipicks",
        "com.oppo.market",
        "com.bbk.appstore"
    )

    private val SENSITIVE_PERMISSIONS = mapOf(
        Manifest.permission.READ_SMS to "SMS",
        Manifest.permission.RECEIVE_SMS to "SMS",
        Manifest.permission.SEND_SMS to "SMS",
        Manifest.permission.RECORD_AUDIO to "Mic",
        Manifest.permission.CAMERA to "Camera",
        Manifest.permission.SYSTEM_ALERT_WINDOW to "Overlay"
    )

    private val ROOT_PATHS = listOf(
        "/system/app/Superuser.apk",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/data/local/xbin/su",
        "/data/local/bin/su",
        "/system/sd/xbin/su",
        "/system/bin/failsafe/su",
        "/data/local/su",
        "/su/bin/su"
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun runSecurityCheck(context: Context): DeviceSecurityReport {
        val kg = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val screenLock = try {
            kg?.isDeviceSecure == true
        } catch (_: Exception) {
            false
        }

        val patchDate = Build.VERSION.SECURITY_PATCH ?: "unknown"

        val usbDebug = try {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }

        val devOptions = try {
            Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                0
            ) == 1
        } catch (_: Exception) {
            false
        }

        val rootSigns = mutableListOf<String>()
        if (Build.TAGS?.contains("test-keys", ignoreCase = true) == true) {
            rootSigns.add("test-keys build tag")
        }
        ROOT_PATHS.forEach { path ->
            try {
                if (File(path).exists()) rootSigns.add(path)
            } catch (_: Exception) {
            }
        }

        var score = 100
        if (!screenLock) score -= 35
        if (usbDebug) score -= 20
        if (devOptions) score -= 10
        if (rootSigns.isNotEmpty()) score -= 35

        return DeviceSecurityReport(
            screenLockEnabled = screenLock,
            securityPatchDate = patchDate,
            usbDebuggingOn = usbDebug,
            developerOptionsOn = devOptions,
            rootSigns = rootSigns.distinct(),
            score = score.coerceIn(0, 100)
        )
    }

    fun buildSpyRiskReport(context: Context): List<SpyRiskApp> {
        val pm = context.packageManager
        val myPkg = context.packageName
        val map = linkedMapOf<String, Triple<MutableSet<String>, MutableList<String>, Boolean>>()

        fun addRisk(pkg: String, risk: String, explanation: String) {
            val entry = map.getOrPut(pkg) {
                Triple(linkedSetOf(), mutableListOf(), pkg == myPkg)
            }
            if (entry.first.add(risk)) {
                entry.second.add(explanation)
            }
        }

        // 1. Accessibility services
        try {
            val raw = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            raw.split(':').mapNotNull { ComponentName.unflattenFromString(it.trim())?.packageName }
                .distinct()
                .forEach { pkg ->
                    addRisk(
                        pkg,
                        "Accessibility",
                        "Can read screen contents and perform taps on your behalf."
                    )
                }
        } catch (_: Exception) {
        }

        // 2. Notification listeners
        try {
            val raw = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            raw.split(':').mapNotNull { ComponentName.unflattenFromString(it.trim())?.packageName }
                .distinct()
                .forEach { pkg ->
                    addRisk(
                        pkg,
                        "Notification Access",
                        "Can read incoming messages, alerts, and potentially OTPs."
                    )
                }
        } catch (_: Exception) {
        }

        // 3. Device Admin
        try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            dpm?.activeAdmins.orEmpty().map { it.packageName }.distinct().forEach { pkg ->
                addRisk(
                    pkg,
                    "Device Admin",
                    "Can lock/wipe the device and makes the app harder to uninstall."
                )
            }
        } catch (_: Exception) {
        }

        return map.entries.map { (pkg, data) ->
            SpyRiskApp(
                packageName = pkg,
                appLabel = resolveAppLabel(pm, pkg),
                risks = data.first.toList(),
                explanations = data.second,
                isSelf = data.third
            )
        }.sortedWith(compareBy<SpyRiskApp> { it.isSelf }.thenByDescending { it.risks.size }.thenBy { it.appLabel.lowercase() })
    }

    @Suppress("DEPRECATION")
    fun auditInstalledApps(context: Context): List<AuditedApp> {
        val pm = context.packageManager
        val packages = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
            } else {
                pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            }
        } catch (_: Exception) {
            emptyList()
        }

        return packages.mapNotNull { pkgInfo ->
            auditPackageInfo(pm, pkgInfo, context.packageName)
        }.sortedWith(compareByDescending<AuditedApp> { it.isRisky }.thenByDescending { it.isSideloaded }.thenBy { it.appLabel.lowercase() })
    }

    @Suppress("DEPRECATION")
    fun auditSinglePackage(context: Context, packageName: String): AuditedApp? {
        return try {
            val pm = context.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
            }
            auditPackageInfo(pm, pkgInfo, context.packageName)
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun auditPackageInfo(
        pm: PackageManager,
        pkgInfo: PackageInfo,
        selfPkg: String
    ): AuditedApp? {
        val appInfo = pkgInfo.applicationInfo ?: return null
        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
            (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
        if (isSystem || pkgInfo.packageName == selfPkg) return null

        val installer = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(pkgInfo.packageName).installingPackageName
            } else {
                pm.getInstallerPackageName(pkgInfo.packageName)
            }
        } catch (_: Exception) {
            null
        }

        val isSideloaded = installer.isNullOrBlank() || installer !in KNOWN_STORE_INSTALLERS
        val requested = pkgInfo.requestedPermissions.orEmpty()
        val sensitive = requested.mapNotNull { SENSITIVE_PERMISSIONS[it] }.distinct()
        val isRisky = isSideloaded && sensitive.isNotEmpty()

        return AuditedApp(
            packageName = pkgInfo.packageName,
            appLabel = appInfo.loadLabel(pm).toString().ifBlank { pkgInfo.packageName },
            installerPackage = installer,
            isSideloaded = isSideloaded,
            sensitivePermissions = sensitive,
            isRisky = isRisky
        )
    }

    @Suppress("DEPRECATION")
    fun computeApkSha256(context: Context, packageName: String): String? {
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0)
                )
            } else {
                context.packageManager.getApplicationInfo(packageName, 0)
            }
            val apkPath = appInfo.sourceDir ?: return null
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(File(apkPath)).use { fis ->
                val buf = ByteArray(16 * 1024)
                var read: Int
                while (fis.read(buf).also { read = it } != -1) {
                    digest.update(buf, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Queries VirusTotal v3 using ONLY the SHA-256 hash — APK bytes are never uploaded.
     */
    fun checkHashWithVirusTotal(sha256: String, apiKey: String): VirusTotalResult {
        val cleanedKey = apiKey.trim()
        if (cleanedKey.isEmpty()) {
            return VirusTotalResult(
                ok = false,
                sha256 = sha256,
                message = "Add your VirusTotal API key in Security settings first."
            )
        }
        val cleanHash = sha256.trim().lowercase()
        if (!cleanHash.matches(Regex("^[a-f0-9]{64}$"))) {
            return VirusTotalResult(
                ok = false,
                sha256 = sha256,
                message = "Invalid SHA-256 hash."
            )
        }
        return try {
            val req = Request.Builder()
                .url("https://www.virustotal.com/api/v3/files/$cleanHash")
                .addHeader("x-apikey", cleanedKey)
                .addHeader("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                when (resp.code) {
                    200 -> {
                        val body = resp.body?.string().orEmpty()
                        val root = JsonParser.parseString(body).asJsonObject
                        val stats = root.getAsJsonObject("data")
                            ?.getAsJsonObject("attributes")
                            ?.getAsJsonObject("last_analysis_stats")
                        val mal = stats?.get("malicious")?.asInt ?: 0
                        val susp = stats?.get("suspicious")?.asInt ?: 0
                        val harm = stats?.get("harmless")?.asInt ?: 0
                        val undet = stats?.get("undetected")?.asInt ?: 0
                        val msg = if (mal > 0 || susp > 0) {
                            "Flagged as risky by $mal engine(s) ($susp suspicious)."
                        } else {
                            "No engines flagged this hash ($undet undetected, $harm harmless)."
                        }
                        VirusTotalResult(
                            ok = true,
                            sha256 = cleanHash,
                            malicious = mal,
                            suspicious = susp,
                            harmless = harm,
                            undetected = undet,
                            message = msg
                        )
                    }

                    404 -> VirusTotalResult(
                        ok = true,
                        sha256 = cleanHash,
                        message = "Hash not seen on VirusTotal yet (no APK was uploaded)."
                    )

                    401, 403 -> VirusTotalResult(
                        ok = false,
                        sha256 = cleanHash,
                        message = "VirusTotal rejected the API key. Check your key in Security settings."
                    )

                    429 -> VirusTotalResult(
                        ok = false,
                        sha256 = cleanHash,
                        message = "VirusTotal rate limit reached. Try again in a minute."
                    )

                    else -> VirusTotalResult(
                        ok = false,
                        sha256 = cleanHash,
                        message = "VirusTotal returned HTTP ${resp.code}."
                    )
                }
            }
        } catch (e: Exception) {
            VirusTotalResult(
                ok = false,
                sha256 = cleanHash,
                message = "Network error while checking VirusTotal hash."
            )
        }
    }

    fun openUninstallDialog(context: Context, packageName: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openPlayProtect(context: Context): Boolean {
        val intents = listOf(
            Intent("com.google.android.gms.settings.VERIFY_APPS_SETTINGS"),
            Intent().setClassName("com.android.vending", "com.google.android.finsky.settings.SettingsActivity"),
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        )
        for (i in intents) {
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }

    fun resolveAppLabel(pm: PackageManager, pkg: String): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(pkg, 0)
            }
            info.loadLabel(pm).toString().ifBlank { pkg }
        } catch (_: Exception) {
            pkg
        }
    }

    fun toSecurityCheckJson(report: DeviceSecurityReport): JsonObject = JsonObject().apply {
        addProperty("ok", true)
        addProperty("score", report.score)
        addProperty("screen_lock_enabled", report.screenLockEnabled)
        addProperty("security_patch_date", report.securityPatchDate)
        addProperty("usb_debugging_on", report.usbDebuggingOn)
        addProperty("developer_options_on", report.developerOptionsOn)
        add("root_signs", JsonArray().apply { report.rootSigns.forEach { add(it) } })
    }

    fun toSpyRiskJson(list: List<SpyRiskApp>): JsonObject = JsonObject().apply {
        addProperty("ok", true)
        addProperty("count", list.size)
        add("apps", JsonArray().apply {
            list.forEach { app ->
                add(JsonObject().apply {
                    addProperty("app_name", app.appLabel)
                    addProperty("package", app.packageName)
                    addProperty("is_jarvis_self", app.isSelf)
                    add("risks", JsonArray().apply { app.risks.forEach { add(it) } })
                    add("explanations", JsonArray().apply { app.explanations.forEach { add(it) } })
                })
            }
        })
    }

    fun toAuditJson(list: List<AuditedApp>): JsonObject {
        val risky = list.filter { it.isRisky }
        return JsonObject().apply {
            addProperty("ok", true)
            addProperty("note", "Flagged apps are labeled 'risky' based on sideloaded source and sensitive permissions, NOT confirmed as malware or virus.")
            addProperty("total_user_apps", list.size)
            addProperty("risky_count", risky.size)
            add("risky_apps", JsonArray().apply {
                risky.take(25).forEach { app ->
                    add(JsonObject().apply {
                        addProperty("app_name", app.appLabel)
                        addProperty("package", app.packageName)
                        addProperty("status", "risky")
                        addProperty("installer", app.installerPackage ?: "sideloaded/unknown")
                        add("permissions", JsonArray().apply { app.sensitivePermissions.forEach { add(it) } })
                    })
                }
            })
        }
    }
}
