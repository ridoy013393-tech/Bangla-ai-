package com.jarvis.assistant.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.dictation.SmartDictationEngine
import com.jarvis.assistant.service.FloatingOrbService
import com.jarvis.assistant.service.JarvisAccessibilityService
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DictationSettingsView(
    copy: JarvisCopy,
    dictationEnabled: Boolean,
    sourceLang: String,
    targetLang: String,
    customLang: String,
    smartCorrect: Boolean,
    tone: String,
    clipboardFallback: Boolean,
    apiKeyProvider: () -> String,
    onApiCallRecorded: () -> Unit,
    onToggleDictation: (Boolean) -> Unit,
    onSelectSourceLang: (String) -> Unit,
    onSelectTargetLang: (String) -> Unit,
    onSaveCustomLang: (String) -> Unit,
    onToggleSmartCorrect: (Boolean) -> Unit,
    onSelectTone: (String) -> Unit,
    onToggleClipboardFallback: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var refreshTick by remember { mutableIntStateOf(0) }
    var customDraft by remember(customLang) { mutableStateOf(customLang) }
    var testInput by remember {
        mutableStateOf(
            if (copy.isBn) "আমার ক্লাস চারটায় না আমার ক্লাস তিনটায়"
            else "My class is at 4, wait no, at 3 pm"
        )
    }
    var testOutput by remember { mutableStateOf<String?>(null) }
    var testNote by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshTick++ }

    val overlayOk = remember(refreshTick) { FloatingOrbService.canDrawOverlays(context) }
    val a11yOk = remember(refreshTick) { JarvisAccessibilityService.isEnabled(context) }
    val micOk = remember(refreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = palette.activeAccent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = if (copy.isBn) "স্মার্ট ভয়েস টাইপিং" else "Smart Voice Typing",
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
                    .testTag("dictation_back")
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Master Floating Button Toggle Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (dictationEnabled) palette.activeAccent.copy(alpha = 0.14f) else palette.card,
                            palette.surface
                        )
                    )
                )
                .border(
                    1.dp,
                    if (dictationEnabled) palette.activeAccent.copy(alpha = 0.55f) else palette.divider,
                    RoundedCornerShape(20.dp)
                )
                .clickable { onToggleDictation(!dictationEnabled) }
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (copy.isBn) "স্ক্রিনের উপর ভাসমান বাটন" else "Floating typing button",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.foreground
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (copy.isBn) {
                            "WhatsApp, Chrome বা যেকোনো অ্যাপে ১ ট্যাপে চালু/বন্ধ করুন"
                        } else {
                            "Tap once over WhatsApp, Chrome, or any app to start/stop"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = dictationEnabled,
                    onCheckedChange = onToggleDictation,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.background,
                        checkedTrackColor = palette.activeAccent,
                        uncheckedThumbColor = palette.secondary,
                        uncheckedTrackColor = palette.surface
                    ),
                    modifier = Modifier.testTag("dictation_master_switch")
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Compact Permission Readiness Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.card)
                .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
        ) {
            DictationPermRow(
                title = if (copy.isBn) "অন্য অ্যাপের উপর দেখানো (Overlay)" else "Display over apps (Overlay)",
                granted = overlayOk,
                grantLabel = copy.permGrant,
                okLabel = copy.permGranted
            ) {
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
            HorizontalDivider(color = palette.divider)
            DictationPermRow(
                title = if (copy.isBn) "সরাসরি লেখা বসানো (Accessibility)" else "Auto-type text (Accessibility)",
                granted = a11yOk,
                grantLabel = copy.permGrant,
                okLabel = copy.permGranted
            ) {
                try {
                    context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) {
                }
            }
            HorizontalDivider(color = palette.divider)
            DictationPermRow(
                title = if (copy.isBn) "মাইক্রোফোন (Microphone)" else "Microphone",
                granted = micOk,
                grantLabel = copy.permGrant,
                okLabel = copy.permGranted
            ) {
                if (!micOk) micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Smart AI Self-Correction Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.card)
                .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = palette.activeAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = if (copy.isBn) "AI ভুল সংশোধন ও সাজানো" else "AI self-correction",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.foreground
                        )
                        Text(
                            text = if (copy.isBn) {
                                "\"চারটায় না তিনটায়\" → \"তিনটায়।\""
                            } else {
                                "\"at 4, no, at 3\" → \"at 3.\""
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.activeAccent
                        )
                    }
                }
                Switch(
                    checked = smartCorrect,
                    onCheckedChange = onToggleSmartCorrect,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.background,
                        checkedTrackColor = palette.activeAccent,
                        uncheckedThumbColor = palette.secondary,
                        uncheckedTrackColor = palette.surface
                    ),
                    modifier = Modifier.testTag("dictation_smart_correct_switch")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = palette.divider)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleClipboardFallback(!clipboardFallback) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (copy.isBn) "ক্লিপবোর্ড ব্যাকআপ" else "Clipboard fallback",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.foreground
                    )
                    Text(
                        text = if (copy.isBn) {
                            "কোনো সাইট টাইপ ব্লক করলে কপি করে রাখবে"
                        } else {
                            "Copy text if a website blocks auto-typing"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary
                    )
                }
                Switch(
                    checked = clipboardFallback,
                    onCheckedChange = onToggleClipboardFallback,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.background,
                        checkedTrackColor = palette.activeAccent,
                        uncheckedThumbColor = palette.secondary,
                        uncheckedTrackColor = palette.surface
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Input Language (Speaking Language)
        Text(
            text = if (copy.isBn) "কোন ভাষায় কথা বলবেন" else "Speaking language",
            style = MaterialTheme.typography.labelMedium,
            color = palette.secondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmartDictationEngine.SOURCE_LANGUAGES.forEach { opt ->
                DictationChip(
                    label = if (copy.isBn) opt.labelBn else opt.labelEn,
                    selected = sourceLang == opt.bcp47,
                    onClick = { onSelectSourceLang(opt.bcp47) }
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Output Language (Translation target)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = null,
                tint = palette.activeAccent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (copy.isBn) "কোন ভাষায় লেখা উঠবে (বাংলা বলে যেকোনো ভাষায়)" else "Output language (speak Bengali → type any)",
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmartDictationEngine.TARGET_LANGUAGES.forEach { opt ->
                DictationChip(
                    label = if (copy.isBn) opt.labelBn else opt.labelEn,
                    selected = targetLang == opt.code,
                    onClick = { onSelectTargetLang(opt.code) }
                )
            }
        }

        if (targetLang == SmartDictationEngine.TARGET_CUSTOM) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.card)
                        .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    if (customDraft.isEmpty()) {
                        Text(
                            text = if (copy.isBn) "যেমন: Russian, Italian, Thai..." else "e.g. Russian, Italian, Thai...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondary
                        )
                    }
                    BasicTextField(
                        value = customDraft,
                        onValueChange = { customDraft = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.foreground),
                        cursorBrush = SolidColor(palette.activeAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dictation_custom_lang_input")
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.activeAccent)
                        .clickable { onSaveCustomLang(customDraft) }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("dictation_custom_lang_save"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = copy.save,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.background
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Writing Tone
        Text(
            text = if (copy.isBn) "লেখার ধরন" else "Writing tone",
            style = MaterialTheme.typography.labelMedium,
            color = palette.secondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tones = listOf(
                SmartDictationEngine.TONE_NATURAL to (if (copy.isBn) "স্বাভাবিক" else "Natural"),
                SmartDictationEngine.TONE_CASUAL to (if (copy.isBn) "বন্ধুত্বপূর্ণ" else "Casual"),
                SmartDictationEngine.TONE_FORMAL to (if (copy.isBn) "ফর্মাল" else "Formal"),
                SmartDictationEngine.TONE_CONCISE to (if (copy.isBn) "সংক্ষিপ্ত" else "Concise")
            )
            tones.forEach { (id, label) ->
                DictationChip(
                    label = label,
                    selected = tone == id,
                    onClick = { onSelectTone(id) }
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Quick Self-Correction Preview Sandbox
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.card)
                .border(1.dp, palette.divider, RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Text(
                text = if (copy.isBn) "লাইভ টেস্ট করে দেখুন" else "Try it right here",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = palette.foreground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                BasicTextField(
                    value = testInput,
                    onValueChange = { testInput = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.foreground),
                    cursorBrush = SolidColor(palette.activeAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dictation_test_input")
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(palette.foreground)
                    .clickable(enabled = !testing && testInput.isNotBlank()) {
                        testing = true
                        testOutput = null
                        testNote = null
                        val key = apiKeyProvider()
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                SmartDictationEngine.polishAndTranslateBlocking(
                                    apiKey = key,
                                    rawTranscript = testInput,
                                    targetCode = targetLang,
                                    customLanguage = customDraft,
                                    smartCorrect = smartCorrect,
                                    tone = tone,
                                    onApiCall = onApiCallRecorded
                                )
                            }
                            testing = false
                            testOutput = res.text
                            testNote = if (!res.usedAi && res.errorNote != null) res.errorNote else null
                        }
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .testTag("dictation_test_run"),
                contentAlignment = Alignment.Center
            ) {
                if (testing) {
                    CircularProgressIndicator(
                        color = palette.background,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text(
                        text = if (copy.isBn) "সংশোধন / অনুবাদ পরীক্ষা" else "Test polish / translate",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.background
                    )
                }
            }
            if (!testOutput.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.activeAccent.copy(alpha = 0.10f))
                        .border(1.dp, palette.activeAccent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Column {
                        Text(
                            text = testOutput.orEmpty(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.foreground
                        )
                        if (testNote == "no_api_key") {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (copy.isBn) "AI সংশোধনের জন্য Settings-এ Gemini API কী দিন" else "Add Gemini API key in Settings for AI correction",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.warningAccent
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
private fun DictationPermRow(
    title: String,
    granted: Boolean,
    grantLabel: String,
    okLabel: String,
    onClick: () -> Unit
) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (granted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = palette.activeAccent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.foreground
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (granted) okLabel else grantLabel,
            style = MaterialTheme.typography.labelMedium,
            color = if (granted) palette.activeAccent else palette.warningAccent
        )
    }
}

@Composable
private fun DictationChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalJarvisPalette.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .background(if (selected) palette.foreground else palette.card)
            .border(1.dp, if (selected) palette.foreground else palette.divider, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.background else palette.foreground
        )
    }
}
