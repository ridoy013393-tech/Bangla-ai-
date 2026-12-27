package com.jarvis.assistant.ui.settings

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
    onSetUiLanguage: (String) -> Unit,
    onSetReplyLanguage: (String) -> Unit,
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

@Composable
fun SystemPermissionsView(copy: JarvisCopy, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var canWriteSettings by remember { mutableStateOf(Settings.System.canWrite(context)) }
    var dndGranted by remember {
        mutableStateOf(
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .isNotificationPolicyAccessGranted
        )
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canWriteSettings = Settings.System.canWrite(context)
                dndGranted = (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                    .isNotificationPolicyAccessGranted
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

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
        Spacer(modifier = Modifier.height(16.dp))
        Text(copy.systemPermsBody, style = MaterialTheme.typography.bodyLarge, color = palette.secondary)
        Spacer(modifier = Modifier.height(24.dp))

        PermRow(
            title = copy.permWriteSettings,
            granted = canWriteSettings,
            copy = copy
        ) {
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
        PermRow(
            title = copy.permDnd,
            granted = dndGranted,
            copy = copy
        ) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        PermRow(
            title = copy.permRuntime,
            granted = false,
            copy = copy
        ) {
            runtimeLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_CONTACTS,
                    Manifest.permission.CALL_PHONE,
                    Manifest.permission.SEND_SMS,
                    Manifest.permission.READ_CALENDAR,
                    Manifest.permission.WRITE_CALENDAR
                )
            )
        }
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
    }
}
