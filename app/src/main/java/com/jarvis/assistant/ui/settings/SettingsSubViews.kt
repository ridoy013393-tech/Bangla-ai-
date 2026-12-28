package com.jarvis.assistant.ui.settings

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.ui.theme.LocalJarvisPalette

@Composable
private fun SubHeader(title: String, backText: String, onBack: () -> Unit) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = palette.foreground)
        Text(
            text = backText,
            style = MaterialTheme.typography.labelMedium,
            color = palette.secondary,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable(onClick = onBack)
                .padding(horizontal = 8.dp, vertical = 10.dp)
        )
    }
}

@Composable
fun LanguageAndNameView(
    copy: JarvisCopy,
    uiLanguage: String,
    replyLanguage: String,
    userName: String,
    replyStyle: String = "friendly",
    onSetUiLanguage: (String) -> Unit,
    onSetReplyLanguage: (String) -> Unit,
    onSetReplyStyle: (String) -> Unit = {},
    onSaveUserName: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    var nameDraft by remember { mutableStateOf(userName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .widthIn(max = 600.dp)
    ) {
        SubHeader(copy.rowLanguage, copy.back, onBack)
        Spacer(modifier = Modifier.height(24.dp))

        Text(copy.uiLangTitle, style = MaterialTheme.typography.labelSmall, color = palette.secondary)
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OptionChip(copy.langBn, uiLanguage == "bn") { onSetUiLanguage("bn") }
            OptionChip(copy.langEn, uiLanguage == "en") { onSetUiLanguage("en") }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text(copy.replyLangTitle, style = MaterialTheme.typography.labelSmall, color = palette.secondary)
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OptionChip(copy.langAuto, replyLanguage == "auto") { onSetReplyLanguage("auto") }
            OptionChip(copy.langBn, replyLanguage == "bn") { onSetReplyLanguage("bn") }
            OptionChip(copy.langEn, replyLanguage == "en") { onSetReplyLanguage("en") }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text(if (copy.isBn) "উত্তরের ধরন" else "reply style", style = MaterialTheme.typography.labelSmall, color = palette.secondary)
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionChip(if (copy.isBn) "বন্ধুত্বপূর্ণ" else "friendly", replyStyle == "friendly") { onSetReplyStyle("friendly") }
            OptionChip(if (copy.isBn) "সংক্ষিপ্ত" else "concise", replyStyle == "concise") { onSetReplyStyle("concise") }
            OptionChip(if (copy.isBn) "প্রফেশনাল" else "pro", replyStyle == "professional") { onSetReplyStyle("professional") }
        }

        Spacer(modifier = Modifier.height(28.dp))
        Text(copy.userNameTitle, style = MaterialTheme.typography.labelSmall, color = palette.secondary)
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.card)
                .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            if (nameDraft.isEmpty()) {
                Text(copy.userNameHint, style = MaterialTheme.typography.bodyLarge, color = palette.secondary)
            }
            BasicTextField(
                value = nameDraft,
                onValueChange = { nameDraft = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.foreground),
                cursorBrush = SolidColor(palette.foreground),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = copy.save,
            style = MaterialTheme.typography.labelMedium,
            color = palette.activeAccent,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable {
                    onSaveUserName(nameDraft)
                    onBack()
                }
                .padding(vertical = 10.dp)
        )
    }
}

@Composable
private fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalJarvisPalette.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .background(if (selected) palette.foreground else palette.card)
            .border(1.dp, if (selected) palette.foreground else palette.divider, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.background else palette.foreground
        )
    }
}

@Composable
fun NotificationAccessView(copy: JarvisCopy, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .widthIn(max = 600.dp)
    ) {
        SubHeader(copy.rowNotificationAccess, copy.back, onBack)
        Spacer(modifier = Modifier.height(24.dp))
        Text(copy.notifAccessBody, style = MaterialTheme.typography.bodyLarge, color = palette.secondary)
        Spacer(modifier = Modifier.height(28.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(palette.foreground)
                .clickable {
                    try {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Exception) {
                    }
                }
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            Text(copy.openSettings, style = MaterialTheme.typography.labelMedium, color = palette.background)
        }
    }
}

private fun isGranted(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

private fun openAppDetails(context: Context) {
    try {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                "package:${context.packageName}".toUri()
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}

@Composable
fun SystemPermissionsView(copy: JarvisCopy, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var refreshTick by remember { mutableIntStateOf(0) }
    var restrictedTip by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val singlePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshTick++
        if (!granted) {
            // On sideloaded APKs (Android 13+ / ColorOS / Realme / Xiaomi), SMS & Call
            // are often blocked until "Allow restricted settings" is enabled in App Info.
            restrictedTip = true
        }
    }

    val calendarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        refreshTick++
        if (result.values.any { !it }) {
            restrictedTip = true
        }
    }

    // Recompute live status on every refreshTick
    val micOk = remember(refreshTick) { isGranted(context, Manifest.permission.RECORD_AUDIO) }
    val notifOk = remember(refreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isGranted(context, Manifest.permission.POST_NOTIFICATIONS)
        } else true
    }
    val contactsOk = remember(refreshTick) { isGranted(context, Manifest.permission.READ_CONTACTS) }
    val callOk = remember(refreshTick) { isGranted(context, Manifest.permission.CALL_PHONE) }
    val answerCallOk = remember(refreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            isGranted(context, Manifest.permission.ANSWER_PHONE_CALLS)
        } else false
    }
    val smsOk = remember(refreshTick) { isGranted(context, Manifest.permission.SEND_SMS) }
    val calendarOk = remember(refreshTick) {
        isGranted(context, Manifest.permission.READ_CALENDAR) &&
            isGranted(context, Manifest.permission.WRITE_CALENDAR)
    }
    val cameraOk = remember(refreshTick) { isGranted(context, Manifest.permission.CAMERA) }
    val callLogOk = remember(refreshTick) { isGranted(context, Manifest.permission.READ_CALL_LOG) }
    val readSmsOk = remember(refreshTick) { isGranted(context, Manifest.permission.READ_SMS) }
    val locationOk = remember(refreshTick) { isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION) }
    val overlayOk = remember(refreshTick) { com.jarvis.assistant.service.FloatingOrbService.canDrawOverlays(context) }
    val usageOk = remember(refreshTick) {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as android.app.AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName)
        }
        mode == android.app.AppOpsManager.MODE_ALLOWED
    }
    val canWriteSettings = remember(refreshTick) { Settings.System.canWrite(context) }
    val dndGranted = remember(refreshTick) {
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .isNotificationPolicyAccessGranted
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
        SubHeader(copy.rowSystemPerms, copy.back, onBack)
        Spacer(modifier = Modifier.height(14.dp))
        Text(copy.systemPermsBody, style = MaterialTheme.typography.bodyMedium, color = palette.secondary)

        if (restrictedTip) {
            Spacer(modifier = Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.card)
                    .border(1.dp, palette.warningAccent, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = if (copy.isBn) {
                        "সাইডলোড করা APK-তে Android 13+ (Realme/Oppo/Xiaomi)-এ কল ও SMS ব্লক থাকতে পারে। নিচের 'অ্যাপ পারমিশন খুলুন' বাটনে ট্যাপ করে উপরে ⋯ মেনু থেকে 'Allow restricted settings' দিন, তারপর Permissions থেকে চালু করুন।"
                    } else {
                        "On sideloaded APKs (Android 13+), Call & SMS may be blocked until you open App Info → ⋯ menu → Allow restricted settings, then enable them under Permissions."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.foreground
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        PermRow(if (copy.isBn) "মাইক্রোফোন" else "microphone", micOk, copy) {
            if (!micOk) singlePermLauncher.launch(Manifest.permission.RECORD_AUDIO) else openAppDetails(context)
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PermRow(if (copy.isBn) "নোটিফিকেশন" else "notifications", notifOk, copy) {
                if (!notifOk) singlePermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else openAppDetails(context)
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        PermRow(if (copy.isBn) "কন্টাক্টস" else "contacts", contactsOk, copy) {
            if (!contactsOk) singlePermLauncher.launch(Manifest.permission.READ_CONTACTS) else openAppDetails(context)
        }
        Spacer(modifier = Modifier.height(10.dp))

        PermRow(if (copy.isBn) "ফোন কল (Call)" else "phone call", callOk, copy) {
            if (!callOk) singlePermLauncher.launch(Manifest.permission.CALL_PHONE) else openAppDetails(context)
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PermRow(if (copy.isBn) "কল অটো-অ্যান্সার (Busy Mode)" else "auto-answer calls", answerCallOk, copy) {
                if (!answerCallOk) singlePermLauncher.launch(Manifest.permission.ANSWER_PHONE_CALLS) else openAppDetails(context)
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        PermRow(if (copy.isBn) "SMS পাঠানো" else "send sms", smsOk, copy) {
            if (!smsOk) singlePermLauncher.launch(Manifest.permission.SEND_SMS) else openAppDetails(context)
        }
        Spacer(modifier = Modifier.height(10.dp))

        PermRow(if (copy.isBn) "ক্যালেন্ডার" else "calendar", calendarOk, copy) {
            if (!calendarOk) {
                calendarLauncher.launch(
                    arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                )
            } else {
                openAppDetails(context)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        PermRow(copy.permWriteSettings, canWriteSettings, copy) {
            try {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        "package:${context.packageName}".toUri()
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        PermRow(copy.permDnd, dndGranted, copy) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        PermRow(if (copy.isBn) "ক্যামেরা (Vision)" else "camera vision", cameraOk, copy) {
            if (!cameraOk) singlePermLauncher.launch(Manifest.permission.CAMERA) else openAppDetails(context)
        }
        Spacer(modifier = Modifier.height(10.dp))

        PermRow(if (copy.isBn) "কল লগ পড়া" else "read call log", callLogOk, copy) {
            if (!callLogOk) singlePermLauncher.launch(Manifest.permission.READ_CALL_LOG) else openAppDetails(context)
        }
        Spacer(modifier = Modifier.height(10.dp))

        PermRow(if (copy.isBn) "SMS ইনবক্স পড়া" else "read sms inbox", readSmsOk, copy) {
            if (!readSmsOk) singlePermLauncher.launch(Manifest.permission.READ_SMS) else openAppDetails(context)
        }
        Spacer(modifier = Modifier.height(10.dp))

        PermRow(if (copy.isBn) "লোকেশন (আবহাওয়া/নামাজ)" else "location (weather/prayer)", locationOk, copy) {
            if (!locationOk) singlePermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) else openAppDetails(context)
        }
        Spacer(modifier = Modifier.height(10.dp))

        PermRow(if (copy.isBn) "ফ্লোটিং অর্ব (Overlay)" else "floating orb overlay", overlayOk, copy) {
            try {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        "package:${context.packageName}".toUri()
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        PermRow(if (copy.isBn) "অ্যাপ ব্যবহারের সময় (Usage)" else "app usage stats", usageOk, copy) {
            try {
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Always-available fallback straight to App Info / Permissions
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(palette.foreground)
                .clickable { openAppDetails(context) }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (copy.isBn) "অ্যাপ পারমিশন খুলুন (App Info)" else "open app info / permissions",
                style = MaterialTheme.typography.labelMedium,
                color = palette.background
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
private fun PermRow(title: String, granted: Boolean, copy: JarvisCopy, onClick: () -> Unit) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.card)
            .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.foreground)
        Text(
            text = if (granted) copy.permGranted else copy.permGrant,
            style = MaterialTheme.typography.labelMedium,
            color = if (granted) palette.activeAccent else palette.warningAccent
        )
    }
}

@Composable
fun CustomBlocklistView(
    copy: JarvisCopy,
    blockedPackages: Set<String>,
    onTogglePackage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    val context = LocalContext.current

    val installedApps = remember {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0)
            .map { info ->
                val pkg = info.activityInfo.packageName
                val label = info.loadLabel(pm).toString()
                pkg to label
            }
            .filter { (pkg, _) -> pkg != context.packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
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
        SubHeader(copy.rowBlocklist, copy.back, onBack)
        Spacer(modifier = Modifier.height(12.dp))
        Text(copy.blocklistBody, style = MaterialTheme.typography.bodyMedium, color = palette.secondary)
        Spacer(modifier = Modifier.height(16.dp))

        installedApps.forEach { (pkg, label) ->
            val blocked = pkg in blockedPackages
            HorizontalDivider(color = palette.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTogglePackage(pkg) }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.bodyLarge, color = palette.foreground)
                    Text(pkg, style = MaterialTheme.typography.labelSmall, color = palette.secondary)
                }
                Switch(
                    checked = blocked,
                    onCheckedChange = { onTogglePackage(pkg) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.background,
                        checkedTrackColor = palette.warningAccent,
                        uncheckedThumbColor = palette.secondary,
                        uncheckedTrackColor = palette.card
                    )
                )
            }
        }
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}
