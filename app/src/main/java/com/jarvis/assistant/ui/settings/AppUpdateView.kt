package com.jarvis.assistant.ui.settings

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import com.jarvis.assistant.update.AppUpdater
import com.jarvis.assistant.update.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppUpdateView(
    copy: JarvisCopy,
    savedRepo: String,
    onSaveRepo: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var repoDraft by remember(savedRepo) { mutableStateOf(savedRepo) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var available by remember { mutableStateOf<UpdateCheckResult.UpdateAvailable?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .widthIn(max = 600.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (copy.isBn) "অ্যাপ আপডেট" else "app updates",
                style = MaterialTheme.typography.titleLarge,
                color = palette.foreground
            )
            Text(
                text = copy.back,
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onBack)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Current installed version card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.card)
                .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Text(
                text = if (copy.isBn) "বর্তমান ভার্সন" else "installed version",
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Jarvis v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.titleMedium,
                color = palette.foreground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (copy.isBn) {
                    "GitHub Actions থেকে প্রতিবার নতুন ভার্সন অটোমেটিক বাড়বে ও একই সাইনিং কী ব্যবহার করবে—তাই পুরোনো অ্যাপ ডিলিট না করেই সরাসরি আপডেট করতে পারবেন।"
                } else {
                    "GitHub Actions auto-bumps versionCode on every build and reuses a persistent keystore so updates install directly over the existing app without losing data."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // GitHub repository input
        Text(
            text = if (copy.isBn) "আপনার GitHub রিপোজিটরি (যেমন: username/Jarvis)" else "your github repo (e.g. username/Jarvis)",
            style = MaterialTheme.typography.labelSmall,
            color = palette.secondary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.card)
                    .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (repoDraft.isEmpty()) {
                    Text(
                        "username/repo",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.secondary
                    )
                }
                BasicTextField(
                    value = repoDraft,
                    onValueChange = { repoDraft = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.foreground),
                    cursorBrush = SolidColor(palette.foreground),
                    modifier = Modifier.fillMaxWidth().testTag("update_repo_input")
                )
            }
            Text(
                text = copy.save,
                style = MaterialTheme.typography.labelMedium,
                color = palette.activeAccent,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable {
                        onSaveRepo(repoDraft)
                        statusText = if (copy.isBn) "রিপো সেভ হয়েছে" else "Repo saved"
                    }
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Check for Update Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .background(palette.foreground)
                .clickable(enabled = !checking && !downloading) {
                    val target = repoDraft.trim()
                        .removePrefix("https://github.com/")
                        .removePrefix("http://github.com/")
                        .removeSuffix("/")
                    onSaveRepo(target)
                    checking = true
                    available = null
                    statusText = if (copy.isBn) "আপডেট চেক করা হচ্ছে..." else "Checking GitHub Releases..."
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            AppUpdater.checkLatestReleaseBlocking(target, BuildConfig.VERSION_NAME)
                        }
                        checking = false
                        when (res) {
                            is UpdateCheckResult.UpdateAvailable -> {
                                available = res
                                statusText = if (copy.isBn) "নতুন ভার্সন পাওয়া গেছে: ${res.tagName}" else "New version available: ${res.tagName}"
                            }
                            is UpdateCheckResult.UpToDate -> {
                                statusText = if (copy.isBn) "আপনার অ্যাপটি একদম আপ-টু-ডেট (v${res.currentVersion})" else "You're already up to date (v${res.currentVersion})"
                            }
                            is UpdateCheckResult.Error -> {
                                statusText = res.message
                            }
                        }
                    }
                }
                .padding(vertical = 14.dp)
                .testTag("check_update_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (checking) (if (copy.isBn) "চেক হচ্ছে..." else "checking...") else (if (copy.isBn) "আপডেট চেক করুন" else "check for update"),
                style = MaterialTheme.typography.labelMedium,
                color = palette.background
            )
        }

        if (!statusText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = statusText.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = if (available != null) palette.activeAccent else palette.secondary
            )
        }

        available?.let { upd ->
            Spacer(modifier = Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.card)
                    .border(1.dp, palette.activeAccent.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(upd.title, style = MaterialTheme.typography.titleMedium, color = palette.foreground)
                if (upd.sizeBytes > 0L) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "%.1f MB".format(upd.sizeBytes / (1024f * 1024f)),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary
                    )
                }
                if (upd.notes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(upd.notes, style = MaterialTheme.typography.bodyMedium, color = palette.secondary)
                }
                if (downloading) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = palette.activeAccent,
                        trackColor = palette.surface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.activeAccent
                    )
                } else {
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(palette.activeAccent)
                            .clickable {
                                if (!AppUpdater.canInstallPackages(context)) {
                                    AppUpdater.openInstallPermissionSettings(context)
                                    statusText = if (copy.isBn) "পারমিশন চালু করে আবার ট্যাপ করুন" else "Enable install permission, then tap again"
                                    return@clickable
                                }
                                downloading = true
                                progress = 0f
                                statusText = if (copy.isBn) "নতুন APK ডাউনলোড হচ্ছে..." else "Downloading update..."
                                scope.launch {
                                    val file = withContext(Dispatchers.IO) {
                                        AppUpdater.downloadApkBlocking(context, upd.apkUrl) { p ->
                                            progress = p
                                        }
                                    }
                                    downloading = false
                                    if (file != null) {
                                        val launched = AppUpdater.launchInstaller(context, file)
                                        statusText = if (launched) {
                                            if (copy.isBn) "ইনস্টলার খোলা হয়েছে — Update ট্যাপ করুন" else "Installer opened — tap Update"
                                        } else {
                                            if (copy.isBn) "ইনস্টলার খোলা যায়নি" else "Could not open installer"
                                        }
                                    } else {
                                        statusText = if (copy.isBn) "ডাউনলোড ব্যর্থ হয়েছে" else "Download failed"
                                    }
                                }
                            }
                            .padding(vertical = 12.dp)
                            .testTag("install_update_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (copy.isBn) "ডাউনলোড ও আপডেট করুন" else "download & update",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.background
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surface)
                .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
                .padding(14.dp)
        ) {
            Text(
                text = if (copy.isBn) "চিরস্থায়ী আপডেটের টিপস (Optional)" else "Permanent signing tip (optional)",
                style = MaterialTheme.typography.labelSmall,
                color = palette.warningAccent
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (copy.isBn) {
                    "GitHub Actions অটোমেটিক কী ক্যাশ করে রাখে। তবে ৭ দিন পর ক্যাশ মুছে গেলেও যেন কখনও ডিলিট করতে না হয়, চাইলে GitHub Repo → Settings → Secrets → Actions-এ 'DEBUG_KEYSTORE_BASE64' নামে আপনার একটি debug.keystore সেভ করে রাখতে পারেন।"
                } else {
                    "GitHub Actions caches your keystore automatically. To keep updates compatible forever even after cache expiry, store your base64-encoded debug.keystore in GitHub Secret 'DEBUG_KEYSTORE_BASE64'."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondary
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}
