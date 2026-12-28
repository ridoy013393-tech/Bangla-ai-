package com.jarvis.assistant.ui.workspace

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.security.AuditedApp
import com.jarvis.assistant.security.DeviceSecurityReport
import com.jarvis.assistant.security.DeviceSecurityScanner
import com.jarvis.assistant.security.SpyRiskApp
import com.jarvis.assistant.security.VirusTotalResult
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SecurityAndCleanupScreen(
    copy: JarvisCopy,
    maskedVtKey: String,
    hasVtKey: Boolean,
    newAppAlertEnabled: Boolean,
    weeklyCheckEnabled: Boolean,
    lastCheckMs: Long,
    onSaveVtKey: (String) -> Unit,
    onClearVtKey: () -> Unit,
    onGetVtKey: () -> String,
    onToggleNewAppAlert: (Boolean) -> Unit,
    onToggleWeeklyCheck: (Boolean) -> Unit,
    onRecordCheckTime: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableIntStateOf(0) } // 0 = Security, 1 = App Audit, 2 = Photo Cleanup
    var scanning by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<DeviceSecurityReport?>(null) }
    var spyRisks by remember { mutableStateOf<List<SpyRiskApp>>(emptyList()) }
    var auditedApps by remember { mutableStateOf<List<AuditedApp>>(emptyList()) }
    var vtResults by remember { mutableStateOf<Map<String, VirusTotalResult>>(emptyMap()) }
    val vtLoading = remember { mutableStateMapOf<String, Boolean>() }

    fun runFullSecurityScan() {
        if (scanning) return
        scanning = true
        scope.launch {
            val (rep, spy, audit) = withContext(Dispatchers.IO) {
                Triple(
                    DeviceSecurityScanner.runSecurityCheck(context),
                    DeviceSecurityScanner.buildSpyRiskReport(context),
                    DeviceSecurityScanner.auditInstalledApps(context)
                )
            }
            report = rep
            spyRisks = spy
            auditedApps = audit
            onRecordCheckTime(rep.checkedAtMs)
            scanning = false
        }
    }

    LaunchedEffect(Unit) {
        runFullSecurityScan()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .widthIn(max = 600.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = palette.activeAccent, modifier = Modifier.size(22.dp))
                Text(
                    text = if (copy.isBn) "নিরাপত্তা ও ক্লিনআপ" else "Security & Cleanup",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.foreground
                )
            }
            Text(
                text = copy.back,
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onBack)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .testTag("security_back")
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Segmented Tabs
        val riskyCount = auditedApps.count { it.isRisky }
        val tabLabels = if (copy.isBn) {
            listOf("নিরাপত্তা", "অ্যাপ অডিট ($riskyCount)", "ফটো ক্লিনআপ")
        } else {
            listOf("Security", "App Audit ($riskyCount)", "Cleanup")
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surface)
                .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabLabels.forEachIndexed { idx, label ->
                val selected = tab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) palette.card else palette.surface)
                        .border(
                            1.dp,
                            if (selected) palette.activeAccent.copy(alpha = 0.55f) else palette.surface,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { tab = idx }
                        .padding(vertical = 8.dp)
                        .testTag("security_tab_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) palette.activeAccent else palette.secondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when (tab) {
            1 -> AppAuditTab(
                copy = copy,
                spyRisks = spyRisks,
                auditedApps = auditedApps,
                hasVtKey = hasVtKey,
                vtResults = vtResults,
                vtLoading = vtLoading,
                scanning = scanning,
                onRescan = { runFullSecurityScan() },
                onCheckVtHash = { pkg ->
                    val key = onGetVtKey()
                    if (key.isBlank()) {
                        tab = 0
                    } else {
                        vtLoading[pkg] = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                val hash = DeviceSecurityScanner.computeApkSha256(context, pkg)
                                if (hash == null) {
                                    com.jarvis.assistant.security.VirusTotalResult(
                                        ok = false, sha256 = "", message = "Could not read APK hash."
                                    )
                                } else {
                                    DeviceSecurityScanner.checkHashWithVirusTotal(hash, key)
                                }
                            }
                            vtResults = vtResults + (pkg to result)
                            vtLoading[pkg] = false
                        }
                    }
                },
                onUninstall = { pkg ->
                    DeviceSecurityScanner.openUninstallDialog(context, pkg)
                }
            )

            2 -> PhotoCleanupTab(copy = copy)

            else -> SecurityPostureTab(
                copy = copy,
                report = report,
                spyCount = spyRisks.count { !it.isSelf },
                riskyCount = riskyCount,
                scanning = scanning,
                maskedVtKey = maskedVtKey,
                hasVtKey = hasVtKey,
                newAppAlertEnabled = newAppAlertEnabled,
                weeklyCheckEnabled = weeklyCheckEnabled,
                lastCheckMs = lastCheckMs,
                onRescan = { runFullSecurityScan() },
                onOpenPlayProtect = { DeviceSecurityScanner.openPlayProtect(context) },
                onSaveVtKey = onSaveVtKey,
                onClearVtKey = onClearVtKey,
                onToggleNewAppAlert = onToggleNewAppAlert,
                onToggleWeeklyCheck = onToggleWeeklyCheck
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
private fun SecurityPostureTab(
    copy: JarvisCopy,
    report: DeviceSecurityReport?,
    spyCount: Int,
    riskyCount: Int,
    scanning: Boolean,
    maskedVtKey: String,
    hasVtKey: Boolean,
    newAppAlertEnabled: Boolean,
    weeklyCheckEnabled: Boolean,
    lastCheckMs: Long,
    onRescan: () -> Unit,
    onOpenPlayProtect: () -> Unit,
    onSaveVtKey: (String) -> Unit,
    onClearVtKey: () -> Unit,
    onToggleNewAppAlert: (Boolean) -> Unit,
    onToggleWeeklyCheck: (Boolean) -> Unit
) {
    val palette = LocalJarvisPalette.current
    var vtDraft by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    val score = report?.score ?: 0
    val scoreColor = when {
        score >= 85 -> palette.activeAccent
        score >= 60 -> palette.warningAccent
        else -> palette.warningAccent
    }

    // Hero Score Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(listOf(palette.card, palette.surface.copy(alpha = 0.85f))))
            .border(1.dp, scoreColor.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (copy.isBn) "নিরাপত্তা স্কোর" else "Security Score",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.secondary
                )
                Text(
                    text = if (report != null) "$score / 100" else "—",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = scoreColor
                )
                if (lastCheckMs > 0L) {
                    Text(
                        text = (if (copy.isBn) "শেষ চেক: " else "Last check: ") + dateFmt.format(Date(lastCheckMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary
                    )
                }
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(palette.surface)
                    .border(1.dp, palette.divider, RoundedCornerShape(50))
                    .clickable(onClick = onRescan)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("security_rescan_button"),
                contentAlignment = Alignment.Center
            ) {
                if (scanning) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.activeAccent)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = palette.foreground, modifier = Modifier.size(16.dp))
                        Text(if (copy.isBn) "চেক করুন" else "Scan", style = MaterialTheme.typography.labelSmall, color = palette.foreground)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (copy.isBn) {
                "ঝুঁকিপূর্ণ অ্যাপ: $riskyCount টি • বিশেষ অ্যাক্সেস অ্যাপ: $spyCount টি"
            } else {
                "Risky sideloaded apps: $riskyCount • Elevated access apps: $spyCount"
            },
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondary
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Device posture checks
    if (report != null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.card)
                .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PostureRow(
                label = if (copy.isBn) "স্ক্রিন লক (PIN/Fingerprint)" else "Screen lock",
                value = if (report.screenLockEnabled) (if (copy.isBn) "চালু" else "On") else (if (copy.isBn) "বন্ধ!" else "Off!"),
                good = report.screenLockEnabled
            )
            PostureRow(
                label = if (copy.isBn) "সিকিউরিটি প্যাচ তারিখ" else "Security patch date",
                value = report.securityPatchDate,
                good = report.securityPatchDate != "unknown"
            )
            PostureRow(
                label = if (copy.isBn) "USB ডিবাগিং" else "USB debugging",
                value = if (report.usbDebuggingOn) (if (copy.isBn) "চালু (বন্ধ রাখুন)" else "On") else (if (copy.isBn) "বন্ধ" else "Off"),
                good = !report.usbDebuggingOn
            )
            PostureRow(
                label = if (copy.isBn) "ডেভেলপার অপশন" else "Developer options",
                value = if (report.developerOptionsOn) (if (copy.isBn) "চালু" else "On") else (if (copy.isBn) "বন্ধ" else "Off"),
                good = !report.developerOptionsOn
            )
            PostureRow(
                label = if (copy.isBn) "বেসিক রুট চিহ্ন" else "Basic root signs",
                value = if (report.rootSigns.isEmpty()) (if (copy.isBn) "পাওয়া যায়নি" else "None") else (if (copy.isBn) "${report.rootSigns.size} টি পাওয়া গেছে" else "${report.rootSigns.size} found"),
                good = report.rootSigns.isEmpty()
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Play Protect shortcut
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.activeAccent.copy(alpha = 0.12f))
            .border(1.dp, palette.activeAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenPlayProtect)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("play_protect_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = palette.activeAccent, modifier = Modifier.size(20.dp))
            Column {
                Text(
                    text = if (copy.isBn) "Google Play Protect খুলুন" else "Open Google Play Protect",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = palette.foreground
                )
                Text(
                    text = if (copy.isBn) "সম্পূর্ণ স্ক্যানের জন্য শর্টকাট" else "Shortcut for a full device scan",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondary
                )
            }
        }
        Text(">", style = MaterialTheme.typography.titleMedium, color = palette.activeAccent)
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Automated Checks Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.card)
            .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        ToggleRow(
            title = if (copy.isBn) "নতুন অ্যাপ অ্যালার্ট" else "New app alert",
            subtitle = if (copy.isBn) "নতুন অ্যাপ ইনস্টল হলে ঝুঁকি চেক করবে" else "Checks each newly installed app",
            checked = newAppAlertEnabled,
            onToggle = onToggleNewAppAlert
        )
        ToggleRow(
            title = if (copy.isBn) "সাপ্তাহিক নিরাপত্তা চেক" else "Weekly background check",
            subtitle = if (copy.isBn) "প্রতি ৭ দিনে নিঃশব্দ নোটিফিকেশন" else "Quiet notification every 7 days",
            checked = weeklyCheckEnabled,
            onToggle = onToggleWeeklyCheck
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Optional VirusTotal Hash-Only Key Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.card)
            .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Text(
            text = if (copy.isBn) "VirusTotal API কী (ঐচ্ছিক)" else "VirusTotal API Key (optional)",
            style = MaterialTheme.typography.titleSmall,
            color = palette.foreground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (copy.isBn) {
                "শুধুমাত্র APK-এর SHA-256 হ্যাশ পাঠানো হয় — কোনো ফাইল আপলোড করা হয় না। কী এনক্রিপ্টেড অবস্থায় ফোনে থাকে।"
            } else {
                "Sends SHA-256 hashes only — never uploads APK files. Stored encrypted on this phone."
            },
            style = MaterialTheme.typography.labelSmall,
            color = palette.secondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            ) {
                if (vtDraft.isEmpty()) {
                    Text(
                        text = if (hasVtKey) maskedVtKey else (if (copy.isBn) "আপনার VirusTotal কী..." else "Enter VirusTotal key..."),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondary
                    )
                }
                BasicTextField(
                    value = vtDraft,
                    onValueChange = { vtDraft = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.foreground),
                    cursorBrush = SolidColor(palette.activeAccent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = if (copy.isBn) "সেভ" else "Save",
                style = MaterialTheme.typography.labelMedium,
                color = palette.activeAccent,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable {
                        if (vtDraft.isNotBlank()) {
                            onSaveVtKey(vtDraft.trim())
                            vtDraft = ""
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            )
            if (hasVtKey) {
                Text(
                    text = copy.clear,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.warningAccent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onClearVtKey)
                        .padding(horizontal = 6.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppAuditTab(
    copy: JarvisCopy,
    spyRisks: List<SpyRiskApp>,
    auditedApps: List<AuditedApp>,
    hasVtKey: Boolean,
    vtResults: Map<String, VirusTotalResult>,
    vtLoading: Map<String, Boolean>,
    scanning: Boolean,
    onRescan: () -> Unit,
    onCheckVtHash: (String) -> Unit,
    onUninstall: (String) -> Unit
) {
    val palette = LocalJarvisPalette.current
    val riskyApps = auditedApps.filter { it.isRisky }

    // Spy-Risk Report Section
    Text(
        text = if (copy.isBn) "স্পাই-রিস্ক রিপোর্ট (বিশেষ অ্যাক্সেস)" else "Spy-Risk Report (Elevated Access)",
        style = MaterialTheme.typography.titleSmall,
        color = palette.foreground
    )
    Spacer(modifier = Modifier.height(6.dp))
    if (spyRisks.isEmpty()) {
        Text(
            text = if (copy.isBn) "কোনো অ্যাপে অ্যাক্সেসিবিলিটি, ডিভাইস অ্যাডমিন বা নোটিফিকেশন অ্যাক্সেস চালু নেই।" else "No apps hold accessibility, device admin, or notification access.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondary
        )
    } else {
        spyRisks.forEach { app ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.card)
                    .border(
                        1.dp,
                        if (app.isSelf) palette.divider else palette.warningAccent.copy(alpha = 0.45f),
                        RoundedCornerShape(14.dp)
                    )
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (app.isSelf) "${app.appLabel} (Self)" else app.appLabel,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = palette.foreground
                    )
                    if (!app.isSelf) {
                        Text(
                            text = if (copy.isBn) "সরান" else "Remove",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.warningAccent,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onUninstall(app.packageName) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    app.risks.forEach { risk ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.warningAccent.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(risk, style = MaterialTheme.typography.labelSmall, color = palette.warningAccent)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                app.explanations.forEach { exp ->
                    Text("• $exp", style = MaterialTheme.typography.labelSmall, color = palette.secondary)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Risky Sideloaded Apps Section
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (copy.isBn) "ঝুঁকিপূর্ণ সাইডলোডেড অ্যাপ (${riskyApps.size})" else "Risky Sideloaded Apps (${riskyApps.size})",
            style = MaterialTheme.typography.titleSmall,
            color = palette.foreground
        )
        Text(
            text = if (scanning) (if (copy.isBn) "স্ক্যান হচ্ছে..." else "Scanning...") else (if (copy.isBn) "রি-স্ক্যান" else "Rescan"),
            style = MaterialTheme.typography.labelSmall,
            color = palette.activeAccent,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable(onClick = onRescan)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        )
    }
    Text(
        text = if (copy.isBn) {
            "সতর্কতা: এগুলোকে \"ভাইরাস\" নয় বরং \"ঝুঁকিপূর্ণ\" (risky) হিসেবে চিহ্নিত করা হয়েছে কারণ এগুলো প্লে স্টোরের বাইরে থেকে ইনস্টল করা ও সংবেদনশীল পারমিশন চায়।"
        } else {
            "Note: Flagged apps are labeled \"risky\", NOT \"virus\", based on sideloaded source and SMS/mic/camera/overlay permissions."
        },
        style = MaterialTheme.typography.labelSmall,
        color = palette.secondary
    )
    Spacer(modifier = Modifier.height(8.dp))

    if (riskyApps.isEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.activeAccent.copy(alpha = 0.08f))
                .border(1.dp, palette.activeAccent.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = palette.activeAccent, modifier = Modifier.size(18.dp))
            Text(
                text = if (copy.isBn) "কোনো ঝুঁকিপূর্ণ সাইডলোডেড অ্যাপ পাওয়া যায়নি।" else "No risky sideloaded apps found.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.foreground
            )
        }
    } else {
        riskyApps.forEach { app ->
            val vt = vtResults[app.packageName]
            val loadingVt = vtLoading[app.packageName] == true
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.card)
                    .border(1.dp, palette.warningAccent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text(app.appLabel, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = palette.foreground)
                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = palette.secondary)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.warningAccent.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(if (copy.isBn) "ঝুঁকিপূর্ণ (risky)" else "risky", style = MaterialTheme.typography.labelSmall, color = palette.warningAccent)
                    }
                    app.sensitivePermissions.forEach { perm ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.surface)
                                .border(1.dp, palette.divider, RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(perm, style = MaterialTheme.typography.labelSmall, color = palette.foreground)
                        }
                    }
                }
                if (vt != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "VT Hash: ${vt.message}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (vt.malicious > 0 || vt.suspicious > 0) palette.warningAccent else palette.activeAccent
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(palette.surface)
                            .border(1.dp, palette.divider, RoundedCornerShape(50))
                            .clickable { onCheckVtHash(app.packageName) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (loadingVt) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = palette.activeAccent)
                        } else {
                            Text(
                                text = if (hasVtKey) (if (copy.isBn) "VT হ্যাশ চেক" else "Check VT hash")
                                else (if (copy.isBn) "VT কী দিন" else "Add VT key"),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.activeAccent
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(palette.warningAccent.copy(alpha = 0.14f))
                            .border(1.dp, palette.warningAccent.copy(alpha = 0.4f), RoundedCornerShape(50))
                            .clickable { onUninstall(app.packageName) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = palette.warningAccent, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (copy.isBn) "আনইনস্টল" else "Uninstall",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.warningAccent
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PostureRow(label: String, value: String, good: Boolean) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                imageVector = if (good) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (good) palette.activeAccent else palette.warningAccent,
                modifier = Modifier.size(17.dp)
            )
            Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.foreground)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.labelMedium, color = if (good) palette.activeAccent else palette.warningAccent)
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.foreground)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.secondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.background,
                checkedTrackColor = palette.activeAccent,
                uncheckedThumbColor = palette.secondary,
                uncheckedTrackColor = palette.surface
            )
        )
    }
}
