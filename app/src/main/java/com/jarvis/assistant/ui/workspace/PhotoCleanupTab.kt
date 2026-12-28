package com.jarvis.assistant.ui.workspace

import android.app.Activity
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.security.CleanupPhotoItem
import com.jarvis.assistant.security.PhotoCleanupReport
import com.jarvis.assistant.security.PhotoCleanupScanner
import com.jarvis.assistant.security.PhotoIssueType
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PhotoCleanupTab(copy: JarvisCopy) {
    val palette = LocalJarvisPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasPerm by remember { mutableStateOf(PhotoCleanupScanner.hasPhotoPermission(context)) }
    var scanning by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<PhotoCleanupReport?>(null) }
    var filterIdx by remember { mutableIntStateOf(0) } // 0=All, 1=Duplicate, 2=Blurry, 3=Old Screenshot
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var feedback by remember { mutableStateOf<String?>(null) }

    fun runScan() {
        if (scanning || !PhotoCleanupScanner.hasPhotoPermission(context)) return
        scanning = true
        feedback = null
        scope.launch {
            val res = withContext(Dispatchers.IO) { PhotoCleanupScanner.scanPhotos(context) }
            report = res
            selectedIds = emptySet()
            scanning = false
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPerm = granted
        if (granted) runScan()
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            feedback = if (copy.isBn) "নির্বাচিত ছবিগুলো মুছে ফেলা হয়েছে।" else "Selected photos deleted."
            runScan()
        } else {
            feedback = if (copy.isBn) "মুছে ফেলা বাতিল করা হয়েছে।" else "Deletion cancelled."
        }
    }

    LaunchedEffect(hasPerm) {
        if (hasPerm && report == null) runScan()
    }

    if (!hasPerm) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.card)
                .border(1.dp, palette.divider, RoundedCornerShape(18.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = palette.activeAccent, modifier = Modifier.size(34.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (copy.isBn) "ফটো ক্লিনআপ পারমিশন দিন" else "Photo permission required",
                style = MaterialTheme.typography.titleMedium,
                color = palette.foreground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (copy.isBn) {
                    "ডুপ্লিকেট, ঝাপসা ও ৩০ দিনের পুরোনো স্ক্রিনশট খুঁজতে ফটো অ্যাক্সেস দিন। কোনো ছবি আপনার কনফার্মেশন ছাড়া মুছে ফেলা হবে না।"
                } else {
                    "Grant access to find duplicates, blurry shots, and old screenshots. Nothing is deleted without Android's confirmation dialog."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondary
            )
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(palette.activeAccent)
                    .clickable { permLauncher.launch(PhotoCleanupScanner.requiredPhotoPermission()) }
                    .padding(horizontal = 22.dp, vertical = 12.dp)
                    .testTag("photo_perm_grant_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (copy.isBn) "অনুমতি দিন" else "Allow photos",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.background
                )
            }
        }
        return
    }

    val allItems = report?.items.orEmpty()
    val filtered = remember(allItems, filterIdx) {
        when (filterIdx) {
            1 -> allItems.filter { it.issueType == PhotoIssueType.DUPLICATE }
            2 -> allItems.filter { it.issueType == PhotoIssueType.BLURRY }
            3 -> allItems.filter { it.issueType == PhotoIssueType.OLD_SCREENSHOT }
            else -> allItems
        }
    }
    val selectedItems = allItems.filter { it.id in selectedIds }
    val selectedBytes = selectedItems.sumOf { it.sizeBytes }

    // Top Scan Card
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.card)
            .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (copy.isBn) "স্ক্যান: ${report?.scannedCount ?: 0} টি ছবি" else "Scanned ${report?.scannedCount ?: 0} photos",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.foreground
            )
            Text(
                text = if (copy.isBn) {
                    "${allItems.size} টি পাওয়া গেছে (${PhotoCleanupScanner.formatBytes(report?.totalReclaimBytes ?: 0L)})"
                } else {
                    "${allItems.size} candidates (${PhotoCleanupScanner.formatBytes(report?.totalReclaimBytes ?: 0L)})"
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondary
            )
        }
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .background(palette.surface)
                .border(1.dp, palette.divider, RoundedCornerShape(50))
                .clickable { runScan() }
                .padding(horizontal = 14.dp, vertical = 9.dp)
                .testTag("photo_rescan_button"),
            contentAlignment = Alignment.Center
        ) {
            if (scanning) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.activeAccent)
            } else {
                Text(if (copy.isBn) "স্ক্যান" else "Rescan", style = MaterialTheme.typography.labelSmall, color = palette.activeAccent)
            }
        }
    }

    if (!feedback.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(feedback.orEmpty(), style = MaterialTheme.typography.labelSmall, color = palette.activeAccent)
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Filter Pills
    val filters = if (copy.isBn) {
        listOf("সব", "ডুপ্লিকেট", "ঝাপসা", "স্ক্রিনশট")
    } else {
        listOf("All", "Duplicates", "Blurry", "Screenshots")
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        filters.forEachIndexed { idx, label ->
            val active = filterIdx == idx
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(if (active) palette.activeAccent.copy(alpha = 0.16f) else palette.card)
                    .border(1.dp, if (active) palette.activeAccent else palette.divider, RoundedCornerShape(50))
                    .clickable { filterIdx = idx }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) palette.activeAccent else palette.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Confirm Delete Selected Action Bar
    if (selectedItems.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.warningAccent.copy(alpha = 0.12f))
                .border(1.dp, palette.warningAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (copy.isBn) {
                    "${selectedItems.size} টি নির্বাচিত (${PhotoCleanupScanner.formatBytes(selectedBytes)})"
                } else {
                    "${selectedItems.size} selected (${PhotoCleanupScanner.formatBytes(selectedBytes)})"
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.foreground
            )
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(palette.warningAccent)
                    .clickable {
                        val uris = selectedItems.map { it.uri }
                        val pi = PhotoCleanupScanner.createDeleteRequestPendingIntent(context, uris)
                        if (pi != null) {
                            deleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                        } else {
                            scope.launch {
                                val deleted = withContext(Dispatchers.IO) {
                                    PhotoCleanupScanner.deleteLegacyFallback(context, uris)
                                }
                                feedback = if (copy.isBn) "$deleted টি ছবি মুছে ফেলা হয়েছে।" else "Deleted $deleted photo(s)."
                                runScan()
                            }
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("photo_delete_selected_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = palette.background, modifier = Modifier.size(16.dp))
                Text(if (copy.isBn) "মুছুন" else "Delete", style = MaterialTheme.typography.labelSmall, color = palette.background)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }

    if (filtered.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.card)
                .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (scanning) (if (copy.isBn) "ছবি স্ক্যান করা হচ্ছে..." else "Scanning photos...")
                else (if (copy.isBn) "এই ক্যাটাগরিতে পরিষ্কার করার মতো কিছু পাওয়া যায়নি।" else "No cleanup candidates in this category."),
                style = MaterialTheme.typography.bodySmall,
                color = palette.secondary
            )
        }
    } else {
        filtered.forEach { item ->
            PhotoPreviewRow(
                copy = copy,
                item = item,
                selected = item.id in selectedIds,
                onToggle = {
                    selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PhotoPreviewRow(
    copy: JarvisCopy,
    item: CleanupPhotoItem,
    selected: Boolean,
    onToggle: () -> Unit
) {
    val palette = LocalJarvisPalette.current
    val context = LocalContext.current
    var thumb by remember(item.uri) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(item.uri) {
        thumb = withContext(Dispatchers.IO) {
            PhotoCleanupScanner.loadSmallThumbnail(context, item.uri, 160)
        }
    }

    val badgeText = when (item.issueType) {
        PhotoIssueType.DUPLICATE -> if (copy.isBn) "ডুপ্লিকেট" else "Duplicate"
        PhotoIssueType.BLURRY -> if (copy.isBn) "ঝাপসা" else "Blurry"
        PhotoIssueType.OLD_SCREENSHOT -> if (copy.isBn) "পুরোনো স্ক্রিনশট" else "Old screenshot"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.card)
            .border(
                1.dp,
                if (selected) palette.warningAccent.copy(alpha = 0.7f) else palette.divider,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onToggle)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surface),
            contentAlignment = Alignment.Center
        ) {
            val bmp = thumb
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp)
                )
            } else {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(20.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$badgeText • ${PhotoCleanupScanner.formatBytes(item.sizeBytes)} • ${item.detail}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) palette.warningAccent else palette.secondary,
            modifier = Modifier.size(22.dp)
        )
    }
}
