package com.jarvis.assistant.security

import android.net.Uri

data class DeviceSecurityReport(
    val screenLockEnabled: Boolean,
    val securityPatchDate: String,
    val usbDebuggingOn: Boolean,
    val developerOptionsOn: Boolean,
    val rootSigns: List<String>,
    val score: Int,
    val checkedAtMs: Long = System.currentTimeMillis()
)

data class SpyRiskApp(
    val packageName: String,
    val appLabel: String,
    val risks: List<String>,
    val explanations: List<String>,
    val isSelf: Boolean = false
)

data class AuditedApp(
    val packageName: String,
    val appLabel: String,
    val installerPackage: String?,
    val isSideloaded: Boolean,
    val sensitivePermissions: List<String>,
    val isRisky: Boolean,
    val sha256: String? = null
)

data class VirusTotalResult(
    val ok: Boolean,
    val sha256: String,
    val malicious: Int = 0,
    val suspicious: Int = 0,
    val harmless: Int = 0,
    val undetected: Int = 0,
    val message: String
)

enum class PhotoIssueType {
    DUPLICATE,
    BLURRY,
    OLD_SCREENSHOT
}

data class CleanupPhotoItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val issueType: PhotoIssueType,
    val detail: String
)

data class PhotoCleanupReport(
    val items: List<CleanupPhotoItem>,
    val totalReclaimBytes: Long,
    val scannedCount: Int
)
