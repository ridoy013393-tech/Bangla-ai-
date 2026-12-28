package com.jarvis.assistant.update

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.google.gson.JsonParser
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

sealed class UpdateCheckResult {
    data class UpdateAvailable(
        val tagName: String,
        val cleanVersion: String,
        val title: String,
        val notes: String,
        val apkUrl: String,
        val sizeBytes: Long
    ) : UpdateCheckResult()

    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Checks GitHub Releases for newer Jarvis APK builds, downloads securely into cache,
 * and launches the system package installer for seamless in-place updates (keeps all data).
 */
object AppUpdater {

    private val REPO_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun isValidRepo(raw: String): Boolean = REPO_REGEX.matches(raw.trim())

    fun checkLatestReleaseBlocking(
        repoRaw: String,
        currentVersionName: String
    ): UpdateCheckResult {
        val repo = repoRaw.trim()
        if (!isValidRepo(repo)) {
            return UpdateCheckResult.Error("Invalid repository format. Use owner/repo.")
        }
        return try {
            val req = Request.Builder()
                .url("https://api.github.com/repos/$repo/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "JarvisAndroidUpdater/1.0")
                .build()

            http.newCall(req).execute().use { resp ->
                if (resp.code == 404) {
                    return UpdateCheckResult.Error("No published release found yet in $repo.")
                }
                if (!resp.isSuccessful) {
                    return UpdateCheckResult.Error("GitHub check failed (HTTP ${resp.code}).")
                }
                val body = resp.body?.string().orEmpty()
                val root = JsonParser.parseString(body).asJsonObject
                val tag = root.get("tag_name")?.asString?.trim().orEmpty()
                val cleanRemote = tag.removePrefix("v").removePrefix("V").trim()
                val title = root.get("name")?.asString?.trim().orEmpty().ifEmpty { tag }
                val notes = root.get("body")?.asString?.trim().orEmpty().take(300)

                val assets = root.getAsJsonArray("assets")
                var apkUrl = ""
                var sizeBytes = 0L
                if (assets != null) {
                    for (el in assets) {
                        val a = el.asJsonObject
                        val name = a.get("name")?.asString.orEmpty()
                        val url = a.get("browser_download_url")?.asString.orEmpty()
                        if (name.endsWith(".apk", ignoreCase = true) && url.startsWith("https://")) {
                            apkUrl = url
                            sizeBytes = a.get("size")?.asLong ?: 0L
                            break
                        }
                    }
                }
                if (apkUrl.isEmpty()) {
                    return UpdateCheckResult.Error("Latest release ($tag) has no APK file attached.")
                }

                if (isNewerVersion(cleanRemote, currentVersionName)) {
                    UpdateCheckResult.UpdateAvailable(tag, cleanRemote, title, notes, apkUrl, sizeBytes)
                } else {
                    UpdateCheckResult.UpToDate(currentVersionName)
                }
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "Could not connect to GitHub.")
        }
    }

    fun downloadApkBlocking(
        context: Context,
        apkUrl: String,
        onProgress: (Float) -> Unit
    ): File? {
        if (!apkUrl.startsWith("https://github.com/") && !apkUrl.startsWith("https://objects.githubusercontent.com/")) {
            return null
        }
        return try {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(dir, "Jarvis-update.apk")
            if (outFile.exists()) outFile.delete()

            val req = Request.Builder()
                .url(apkUrl)
                .header("User-Agent", "JarvisAndroidUpdater/1.0")
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body ?: return null
                val total = body.contentLength().coerceAtLeast(1L)
                body.byteStream().use { input ->
                    outFile.outputStream().use { output ->
                        val buf = ByteArray(16 * 1024)
                        var copied = 0L
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            copied += read
                            onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                        output.flush()
                    }
                }
            }
            if (outFile.length() > 100_000L) outFile else null
        } catch (_: Exception) {
            null
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        "package:${context.packageName}".toUri()
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
        }
    }

    fun launchInstaller(context: Context, apkFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = remote.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val cParts = current.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }
}
