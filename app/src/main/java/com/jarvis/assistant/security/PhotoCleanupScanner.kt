package com.jarvis.assistant.security

import android.Manifest
import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.core.content.ContextCompat
import java.security.MessageDigest
import kotlin.math.max

/**
 * Local MediaStore photo cleanup scanner:
 * - Exact duplicate detection (same size + SHA-256 hash)
 * - Blurry shot detection (Laplacian variance on small grayscale thumbnail)
 * - Old screenshots (older than 30 days)
 * Deletion strictly uses Android's confirmation dialog (MediaStore.createDeleteRequest).
 */
object PhotoCleanupScanner {

    private const val MAX_SCAN_IMAGES = 320
    private const val OLD_SCREENSHOT_DAYS = 30L
    private const val BLUR_VARIANCE_THRESHOLD = 48.0

    fun hasPhotoPermission(context: Context): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    fun requiredPhotoPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    fun scanPhotos(context: Context): PhotoCleanupReport {
        if (!hasPhotoPermission(context)) {
            return PhotoCleanupReport(emptyList(), 0L, 0)
        }
        val resolver = context.contentResolver
        val nowSec = System.currentTimeMillis() / 1000L
        val oldThresholdSec = nowSec - (OLD_SCREENSHOT_DAYS * 86_400L)

        val projection = mutableListOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_ADDED
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Images.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Images.Media.DATA)
            }
        }.toTypedArray()

        data class RawImage(
            val id: Long,
            val uri: Uri,
            val name: String,
            val size: Long,
            val dateAdded: Long,
            val pathHint: String
        )

        val rawImages = mutableListOf<RawImage>()
        try {
            resolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val dateIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Images.Media.RELATIVE_PATH
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.DATA
                }
                val pathIdx = c.getColumnIndex(pathCol)

                while (c.moveToNext() && rawImages.size < MAX_SCAN_IMAGES) {
                    val id = c.getLong(idIdx)
                    val name = c.getString(nameIdx) ?: "image_$id"
                    val size = c.getLong(sizeIdx)
                    val dateAdded = c.getLong(dateIdx)
                    val pathHint = if (pathIdx >= 0) c.getString(pathIdx).orEmpty() else ""
                    if (size <= 0L) continue
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    rawImages.add(RawImage(id, uri, name, size, dateAdded, pathHint))
                }
            }
        } catch (_: Exception) {
            return PhotoCleanupReport(emptyList(), 0L, 0)
        }

        val issues = mutableListOf<CleanupPhotoItem>()
        val flaggedIds = mutableSetOf<Long>()

        // 1. Duplicates (group by exact byte size, then compare SHA-256)
        rawImages.groupBy { it.size }.values.filter { it.size > 1 }.forEach { sameSizeGroup ->
            val seenHashes = mutableMapOf<String, RawImage>()
            sameSizeGroup.sortedBy { it.dateAdded }.forEach { img ->
                val hash = computeUriSha256(context, img.uri) ?: return@forEach
                val original = seenHashes[hash]
                if (original != null) {
                    flaggedIds.add(img.id)
                    issues.add(
                        CleanupPhotoItem(
                            id = img.id,
                            uri = img.uri,
                            displayName = img.name,
                            sizeBytes = img.size,
                            dateAddedSec = img.dateAdded,
                            issueType = PhotoIssueType.DUPLICATE,
                            detail = "Copy of ${original.name}"
                        )
                    )
                } else {
                    seenHashes[hash] = img
                }
            }
        }

        // 2. Old screenshots (> 30 days)
        rawImages.forEach { img ->
            if (img.id in flaggedIds) return@forEach
            val isScreenshot = img.pathHint.contains("screenshot", ignoreCase = true) ||
                img.name.contains("screenshot", ignoreCase = true)
            if (isScreenshot && img.dateAdded in 1 until oldThresholdSec) {
                val days = ((nowSec - img.dateAdded) / 86_400L).coerceAtLeast(OLD_SCREENSHOT_DAYS)
                flaggedIds.add(img.id)
                issues.add(
                    CleanupPhotoItem(
                        id = img.id,
                        uri = img.uri,
                        displayName = img.name,
                        sizeBytes = img.size,
                        dateAddedSec = img.dateAdded,
                        issueType = PhotoIssueType.OLD_SCREENSHOT,
                        detail = "${days}d old"
                    )
                )
            }
        }

        // 3. Blurry shots (sample up to 140 non-flagged images for crisp speed)
        var blurChecked = 0
        for (img in rawImages) {
            if (blurChecked >= 140) break
            if (img.id in flaggedIds) continue
            val isScreenshot = img.pathHint.contains("screenshot", ignoreCase = true) ||
                img.name.contains("screenshot", ignoreCase = true)
            if (isScreenshot) continue
            blurChecked++
            val thumb = loadSmallThumbnail(context, img.uri, 128) ?: continue
            val variance = computeLaplacianVariance(thumb)
            thumb.recycle()
            if (variance < BLUR_VARIANCE_THRESHOLD) {
                flaggedIds.add(img.id)
                issues.add(
                    CleanupPhotoItem(
                        id = img.id,
                        uri = img.uri,
                        displayName = img.name,
                        sizeBytes = img.size,
                        dateAddedSec = img.dateAdded,
                        issueType = PhotoIssueType.BLURRY,
                        detail = "Low sharpness (${variance.toInt()})"
                    )
                )
            }
        }

        val sorted = issues.sortedWith(
            compareBy<CleanupPhotoItem> { it.issueType.ordinal }.thenByDescending { it.sizeBytes }
        )
        return PhotoCleanupReport(
            items = sorted,
            totalReclaimBytes = sorted.sumOf { it.sizeBytes },
            scannedCount = rawImages.size
        )
    }

    fun loadSmallThumbnail(context: Context, uri: Uri, maxDim: Int = 180): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(uri, Size(maxDim, maxDim), null)
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                while (max(bounds.outWidth / sample, bounds.outHeight / sample) > maxDim * 2) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun createDeleteRequestPendingIntent(context: Context, uris: List<Uri>): PendingIntent? {
        if (uris.isEmpty()) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.createDeleteRequest(context.contentResolver, uris)
        } else {
            null
        }
    }

    fun deleteLegacyFallback(context: Context, uris: List<Uri>): Int {
        var deleted = 0
        uris.forEach { uri ->
            try {
                deleted += context.contentResolver.delete(uri, null, null)
            } catch (_: Exception) {
            }
        }
        return deleted
    }

    private fun computeUriSha256(context: Context, uri: Uri): String? {
        return try {
            val md = MessageDigest.getInstance("SHA-256")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buf = ByteArray(16 * 1024)
                var read: Int
                while (input.read(buf).also { read = it } != -1) {
                    md.update(buf, 0, read)
                }
            } ?: return null
            md.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    private fun computeLaplacianVariance(bmp: Bitmap): Double {
        val w = bmp.width
        val h = bmp.height
        if (w < 6 || h < 6) return 999.0
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val gray = DoubleArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            gray[i] = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
        }
        var sum = 0.0
        var sumSq = 0.0
        var count = 0
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val center = gray[y * w + x]
                val lap = gray[(y - 1) * w + x] +
                    gray[(y + 1) * w + x] +
                    gray[y * w + (x - 1)] +
                    gray[y * w + (x + 1)] -
                    4.0 * center
                sum += lap
                sumSq += lap * lap
                count++
            }
        }
        if (count == 0) return 999.0
        val mean = sum / count
        return (sumSq / count) - (mean * mean)
    }

    fun formatBytes(bytes: Long): String {
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 10.0 -> "%.0f MB".format(mb)
            mb >= 1.0 -> "%.1f MB".format(mb)
            else -> "%.0f KB".format(kb.coerceAtLeast(1.0))
        }
    }
}
