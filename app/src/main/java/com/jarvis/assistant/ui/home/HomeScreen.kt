package com.jarvis.assistant.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.data.OrbState
import com.jarvis.assistant.ui.orb.JarvisOrb
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    copy: JarvisCopy,
    orbState: OrbState,
    audioLevel: Float,
    hasApiKey: Boolean,
    wakeWordEnabled: Boolean,
    busyMode: Boolean,
    autoReplyEnabled: Boolean,
    screenVisionEnabled: Boolean,
    activeChatCount: Int,
    accessibilityOn: Boolean,
    notificationsOn: Boolean,
    batteryIgnored: Boolean,
    automationCount: Int,
    routinesCount: Int,
    notesCount: Int,
    alertsCount: Int,
    historyCount: Int,
    taskStatus: String?,
    transientError: String?,
    onOrbClick: () -> Unit,
    onStopTask: () -> Unit,
    onToggleBusyMode: () -> Unit,
    onToggleAutoReply: () -> Unit,
    onToggleScreenVision: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenApiKey: () -> Unit,
    onOpenPhoneControl: () -> Unit,
    onOpenNotifAccess: () -> Unit,
    onOpenAutomation: () -> Unit,
    onOpenRoutines: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenIntelligence: () -> Unit,
    onCameraVision: () -> Unit,
    onPickWallpaper: () -> Unit,
    onRequestBattery: () -> Unit,
    showBatteryPrompt: Boolean,
    onAllowBattery: () -> Unit,
    onSkipBattery: () -> Unit,
    onSendTextCommand: (String) -> Unit = {},
    onOpenSecurity: () -> Unit = {},
    dictationEnabled: Boolean = false,
    dictationBadge: String = "অটো",
    onToggleDictation: () -> Unit = {},
    onOpenDictationSettings: () -> Unit = {}
) {
    val palette = LocalJarvisPalette.current

    var debugVisible by remember { mutableStateOf(false) }
    var debugState by remember { mutableStateOf(orbState) }
    var debugAudio by remember { mutableFloatStateOf(0.45f) }
    var debugPulse by remember { mutableStateOf(true) }
    var textCommand by remember { mutableStateOf("") }

    val effectiveState = if (debugVisible) debugState else orbState
    val effectiveAudio = if (debugVisible) debugAudio else audioLevel
    val isLive = orbState != OrbState.STANDBY
    val allReady = hasApiKey && accessibilityOn && notificationsOn && batteryIgnored

    val stateLabel = when {
        !transientError.isNullOrBlank() -> transientError
        !taskStatus.isNullOrBlank() -> taskStatus
        !hasApiKey -> copy.missingKeyStatus
        screenVisionEnabled && isLive -> if (copy.isBn) "পুরো স্ক্রিন দেখছি..." else "watching screen live..."
        busyMode && effectiveState == OrbState.STANDBY -> if (copy.isBn) "ব্যস্ত মোড চালু" else "busy mode active"
        else -> when (effectiveState) {
            OrbState.STANDBY -> copy.standby
            OrbState.LISTENING -> copy.listening
            OrbState.THINKING -> copy.thinking
            OrbState.SPEAKING -> copy.speaking
        }
    }

    val auraTarget = when {
        !transientError.isNullOrBlank() -> palette.warningAccent.copy(alpha = 0.24f)
        effectiveState == OrbState.LISTENING -> palette.activeAccent.copy(alpha = 0.28f)
        effectiveState == OrbState.SPEAKING -> palette.foreground.copy(alpha = 0.18f)
        effectiveState == OrbState.THINKING -> palette.activeAccent.copy(alpha = 0.18f)
        screenVisionEnabled -> palette.activeAccent.copy(alpha = 0.16f)
        busyMode -> palette.warningAccent.copy(alpha = 0.16f)
        else -> palette.activeAccent.copy(alpha = 0.06f)
    }
    val auraColor by animateColorAsState(auraTarget, tween(420), label = "orb_aura")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.background, palette.surface.copy(alpha = 0.85f), palette.background)
                )
            )
    ) {
        // Soft ambient top-horizon depth light
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(auraColor.copy(alpha = auraColor.alpha * 0.65f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.28f),
                    radius = size.minDimension * 0.85f
                ),
                radius = size.minDimension * 0.85f,
                center = Offset(size.width * 0.5f, size.height * 0.28f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Minimal clean header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "JARVIS",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.foreground
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.card.copy(alpha = 0.8f))
                            .border(1.dp, palette.divider, RoundedCornerShape(50))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (wakeWordEnabled) palette.activeAccent else palette.secondary)
                        )
                        Text(
                            text = if (wakeWordEnabled) copy.wakeOn else copy.wakeOff,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(palette.card.copy(alpha = 0.7f))
                            .border(1.dp, palette.divider, RoundedCornerShape(50))
                            .clickable(onClick = onToggleLanguage)
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                            .testTag("lang_toggle_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (copy.isBn) "EN" else "বাং",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.foreground
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(palette.card.copy(alpha = 0.7f))
                            .border(1.dp, palette.divider, CircleShape)
                            .clickable(onClick = onOpenSettings)
                            .padding(10.dp)
                            .testTag("settings_link"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = copy.settings,
                            tint = palette.foreground,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Hero Spatial 3D Orb Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.74f)
                    .widthIn(max = 280.dp)
                    .aspectRatio(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOrbClick
                    )
                    .testTag("jarvis_orb"),
                contentAlignment = Alignment.Center
            ) {
                val ringColor = palette.divider.copy(alpha = 0.75f)
                val tickColor = when {
                    isLive -> palette.activeAccent.copy(alpha = 0.78f)
                    busyMode -> palette.warningAccent.copy(alpha = 0.68f)
                    else -> palette.secondary.copy(alpha = 0.34f)
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val outerR = size.minDimension * 0.48f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(auraColor, Color.Transparent),
                            center = c,
                            radius = outerR
                        ),
                        radius = outerR,
                        center = c
                    )
                    drawCircle(color = ringColor, radius = outerR, center = c, style = Stroke(width = 1.1f))
                    val ticks = 48
                    for (i in 0 until ticks) {
                        val angle = 2.0 * PI * i / ticks
                        val major = i % 12 == 0
                        val len = if (major) 12f else 4f
                        drawLine(
                            color = if (major) tickColor else ringColor.copy(alpha = 0.45f),
                            start = Offset(c.x + (outerR - len) * cos(angle).toFloat(), c.y + (outerR - len) * sin(angle).toFloat()),
                            end = Offset(c.x + outerR * cos(angle).toFloat(), c.y + outerR * sin(angle).toFloat()),
                            strokeWidth = if (major) 2.2f else 0.9f
                        )
                    }
                }

                JarvisOrb(
                    state = effectiveState,
                    audioLevel = effectiveAudio,
                    pulseEnabled = if (debugVisible) debugPulse else true,
                    contentDescriptionText = stringResource(R.string.cd_jarvis_orb),
                    modifier = Modifier.fillMaxSize(0.92f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Clean status line
            Text(
                text = stateLabel,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = when {
                    !transientError.isNullOrBlank() -> palette.warningAccent
                    screenVisionEnabled && isLive -> palette.activeAccent
                    busyMode && effectiveState == OrbState.STANDBY -> palette.warningAccent
                    else -> palette.foreground
                },
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (!hasApiKey) onOpenApiKey() },
                        onLongClick = { debugVisible = !debugVisible }
                    )
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .testTag("status_line")
            )

            if (effectiveState == OrbState.STANDBY && transientError.isNullOrBlank()) {
                Text(
                    text = copy.sayWakeHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Hero 3D Elevated Talk / Stop Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .shadow(
                            elevation = if (isLive) 4.dp else 12.dp,
                            shape = RoundedCornerShape(50),
                            ambientColor = if (isLive) palette.activeAccent else palette.foreground,
                            spotColor = if (isLive) palette.activeAccent else palette.foreground
                        )
                        .height(52.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isLive) {
                                Brush.verticalGradient(
                                    listOf(palette.card, palette.surface)
                                )
                            } else {
                                Brush.verticalGradient(
                                    listOf(palette.foreground, palette.foreground.copy(alpha = 0.88f))
                                )
                            }
                        )
                        .border(
                            1.dp,
                            if (isLive) palette.activeAccent.copy(alpha = 0.7f) else palette.foreground.copy(alpha = 0.55f),
                            RoundedCornerShape(50)
                        )
                        .clickable(onClick = onOrbClick)
                        .padding(horizontal = 34.dp)
                        .testTag("primary_talk_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isLive) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = if (isLive) palette.activeAccent else palette.background,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = if (isLive) copy.stop else copy.talk,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isLive) palette.foreground else palette.background
                        )
                    }
                }

                if (!taskStatus.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.card,
                        modifier = Modifier
                            .height(52.dp)
                            .border(1.dp, palette.warningAccent, RoundedCornerShape(50))
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onStopTask)
                            .testTag("stop_task_button")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 18.dp)) {
                            Text(copy.stopTask, style = MaterialTheme.typography.labelMedium, color = palette.warningAccent)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Silent Text Command Bar (works online with Gemini Live & offline for torch/alarm/timer/wifi)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .shadow(elevation = 3.dp, shape = RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(palette.card, palette.surface.copy(alpha = 0.85f))
                        )
                    )
                    .border(
                        1.dp,
                        Brush.verticalGradient(
                            listOf(palette.foreground.copy(alpha = 0.14f), palette.divider)
                        ),
                        RoundedCornerShape(24.dp)
                    )
                    .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f).padding(vertical = 10.dp)) {
                    if (textCommand.isEmpty()) {
                        Text(
                            text = if (copy.isBn) "টাইপ করুন... (অফলাইনেও চলে)" else "Type command... (works offline)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = textCommand,
                        onValueChange = { textCommand = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.foreground),
                        cursorBrush = SolidColor(palette.activeAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                val cmd = textCommand.trim()
                                if (cmd.isNotEmpty()) {
                                    onSendTextCommand(cmd)
                                    textCommand = ""
                                }
                            }
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("text_command_input")
                    )
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (textCommand.isNotBlank()) palette.activeAccent else palette.surface)
                        .clickable {
                            val cmd = textCommand.trim()
                            if (cmd.isNotEmpty()) {
                                onSendTextCommand(cmd)
                                textCommand = ""
                            }
                        }
                        .testTag("text_command_send"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = if (copy.isBn) "পাঠান" else "send",
                        tint = if (textCommand.isNotBlank()) palette.background else palette.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Compact 3D Action Bar: Camera · Live Screen Eye · Wallpaper
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpatialActionPill(
                    icon = Icons.Rounded.CameraAlt,
                    label = if (copy.isBn) "ক্যামেরা" else "camera",
                    active = false,
                    activeColor = palette.activeAccent,
                    onClick = onCameraVision,
                    tag = "home_camera_pill",
                    modifier = Modifier.weight(1f)
                )
                SpatialActionPill(
                    icon = Icons.Rounded.RemoveRedEye,
                    label = if (copy.isBn) "স্ক্রিন চোখ" else "screen eye",
                    active = screenVisionEnabled,
                    activeColor = palette.activeAccent,
                    onClick = onToggleScreenVision,
                    tag = "home_screen_vision_pill",
                    modifier = Modifier.weight(1f)
                )
                SpatialActionPill(
                    icon = Icons.Rounded.Wallpaper,
                    label = if (copy.isBn) "ওয়ালপেপার" else "wallpaper",
                    active = false,
                    activeColor = palette.activeAccent,
                    onClick = onPickWallpaper,
                    tag = "home_wallpaper_pill",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Smart Voice Typing Quick Toggle Bar (Floating button ON/OFF + Settings shortcut)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (dictationEnabled) {
                            Brush.verticalGradient(
                                listOf(palette.activeAccent.copy(alpha = 0.20f), palette.activeAccent.copy(alpha = 0.08f))
                            )
                        } else {
                            Brush.verticalGradient(
                                listOf(palette.card, palette.surface.copy(alpha = 0.78f))
                            )
                        }
                    )
                    .border(
                        1.dp,
                        if (dictationEnabled) palette.activeAccent.copy(alpha = 0.7f) else palette.divider,
                        RoundedCornerShape(16.dp)
                    )
                    .clickable(onClick = onToggleDictation)
                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                    .testTag("home_dictation_bar"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                if (dictationEnabled) palette.activeAccent
                                else palette.foreground.copy(alpha = 0.08f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = if (dictationEnabled) palette.background else palette.foreground,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (copy.isBn) "স্মার্ট ভয়েস টাইপিং" else "Smart Voice Typing",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = if (dictationEnabled) palette.activeAccent else palette.foreground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (dictationEnabled) {
                                if (copy.isBn) "স্ক্রিনে চালু • ভাষা: $dictationBadge" else "Floating ON • Output: $dictationBadge"
                            } else {
                                if (copy.isBn) "বাংলা বলুন, যেকোনো ভাষায় ঠিক হয়ে উঠবে" else "Speak & auto-correct in any app"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenDictationSettings)
                        .testTag("home_dictation_settings_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = if (copy.isBn) "ভয়েস টাইপিং সেটিংস" else "Voice typing settings",
                        tint = palette.secondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Smart Readiness Banner: single calm pill when all 4 are ready!
            if (allReady) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.activeAccent.copy(alpha = 0.08f))
                        .border(1.dp, palette.activeAccent.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenSettings)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = palette.activeAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (copy.isBn) "সব সিস্টেম প্রস্তুত • গোপনীয়তা সুরক্ষিত" else "All systems ready • Privacy protected",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.activeAccent
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!hasApiKey) SetupBannerRow(Icons.Rounded.Key, copy.statusApiKey, copy.setup, onOpenApiKey)
                    if (!accessibilityOn) SetupBannerRow(Icons.Rounded.AccessibilityNew, copy.statusPhoneControl, copy.setup, onOpenPhoneControl)
                    if (!notificationsOn) SetupBannerRow(Icons.Rounded.NotificationsActive, copy.statusNotifications, copy.setup, onOpenNotifAccess)
                    if (!batteryIgnored) SetupBannerRow(Icons.Rounded.BatteryChargingFull, copy.statusBattery, copy.setup, onRequestBattery)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // One-tap Mode Toggles: Busy Mode & Auto-Reply (+ active chat badge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpatialModeTile(
                    icon = Icons.Rounded.CallEnd,
                    label = copy.busyModeLabel,
                    active = busyMode,
                    activeColor = palette.warningAccent,
                    onClick = onToggleBusyMode,
                    tag = "home_busy_pill",
                    modifier = Modifier.weight(1f)
                )
                SpatialModeTile(
                    icon = Icons.AutoMirrored.Rounded.Reply,
                    label = if (activeChatCount > 0) "${copy.autoReplyLabel} ($activeChatCount)" else copy.autoReplyLabel,
                    active = autoReplyEnabled || activeChatCount > 0,
                    activeColor = palette.activeAccent,
                    onClick = onToggleAutoReply,
                    tag = "home_autoreply_pill",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Clean 2×2 Primary 3D Hub Grid
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SpatialHubCard(
                    icon = Icons.Rounded.AutoMode,
                    title = copy.cardAutomation,
                    subtitle = if (activeChatCount > 0 && copy.isBn) "$activeChatCount জনের সাথে চ্যাট চালু"
                        else if (activeChatCount > 0) "$activeChatCount active chat(s)"
                        else copy.cardAutomationSub,
                    count = automationCount,
                    highlighted = busyMode || autoReplyEnabled || activeChatCount > 0,
                    onClick = onOpenAutomation,
                    tag = "card_automation",
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                SpatialHubCard(
                    icon = Icons.Rounded.Psychology,
                    title = if (copy.isBn) "ব্রেইন ও টুলস" else "brain & tools",
                    subtitle = if (copy.isBn) "মেমোরি, রিমাইন্ডার ও হেলথ" else "memory, reminders & health",
                    count = null,
                    highlighted = false,
                    onClick = onOpenIntelligence,
                    tag = "home_brain_pill",
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SpatialHubCard(
                    icon = Icons.Rounded.Bolt,
                    title = copy.cardRoutines,
                    subtitle = copy.cardRoutinesSub,
                    count = routinesCount,
                    highlighted = false,
                    onClick = onOpenRoutines,
                    tag = "card_routines",
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                SpatialHubCard(
                    icon = Icons.Rounded.NotificationsActive,
                    title = copy.cardAlerts,
                    subtitle = copy.cardAlertsSub,
                    count = alertsCount,
                    highlighted = alertsCount > 0,
                    onClick = onOpenAlerts,
                    tag = "card_alerts",
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Security & Photo Cleanup Entry Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(palette.card, palette.surface.copy(alpha = 0.78f))
                        )
                    )
                    .border(
                        1.dp,
                        palette.activeAccent.copy(alpha = 0.35f),
                        RoundedCornerShape(18.dp)
                    )
                    .clickable(onClick = onOpenSecurity)
                    .padding(horizontal = 16.dp, vertical = 13.dp)
                    .testTag("card_security_cleanup"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = palette.activeAccent,
                        modifier = Modifier.size(19.dp)
                    )
                    Column {
                        Text(
                            text = if (copy.isBn) "নিরাপত্তা ও ফটো ক্লিনআপ" else "Security & Cleanup",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = palette.foreground
                        )
                        Text(
                            text = if (copy.isBn) "অ্যাপ অডিট, স্পাই-রিস্ক, Play Protect ও ক্লিনআপ" else "App audit, spy-risk, Play Protect & photo cleanup",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(">", style = MaterialTheme.typography.titleMedium, color = palette.activeAccent)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Sleek Bottom Utility Pill Row: Calendar · Notes · History
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(palette.card, palette.surface.copy(alpha = 0.72f))
                        )
                    )
                    .border(
                        1.dp,
                        Brush.verticalGradient(
                            listOf(palette.foreground.copy(alpha = 0.14f), palette.divider)
                        ),
                        RoundedCornerShape(18.dp)
                    )
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                UtilityRowButton(Icons.Rounded.CalendarMonth, copy.cardCalendar, null, onOpenCalendar, "card_calendar", Modifier.weight(1f))
                Box(modifier = Modifier.width(1.dp).height(24.dp).background(palette.divider))
                UtilityRowButton(Icons.Rounded.StickyNote2, copy.cardNotes, notesCount, onOpenNotes, "card_notes", Modifier.weight(1f))
                Box(modifier = Modifier.width(1.dp).height(24.dp).background(palette.divider))
                UtilityRowButton(Icons.Rounded.History, copy.cardHistory, historyCount, onOpenHistory, "card_history", Modifier.weight(1f))
            }

            if (debugVisible) {
                Spacer(modifier = Modifier.height(20.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.card)
                        .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                        .testTag("debug_panel")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OrbState.entries.forEach { st ->
                            Text(
                                text = st.label.take(4),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (debugState == st) palette.foreground else palette.secondary,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { debugState = st }
                                    .padding(horizontal = 6.dp, vertical = 8.dp)
                            )
                        }
                        Text(
                            text = if (debugPulse) "pulse:on" else "pulse:off",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (debugPulse) palette.activeAccent else palette.secondary,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { debugPulse = !debugPulse }
                                .padding(horizontal = 6.dp, vertical = 8.dp)
                        )
                    }
                    Slider(
                        value = debugAudio,
                        onValueChange = { debugAudio = it },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.foreground,
                            activeTrackColor = palette.foreground,
                            inactiveTrackColor = palette.divider
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Spacer(modifier = Modifier.navigationBarsPadding())
        }

        if (showBatteryPrompt) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background.copy(alpha = 0.92f))
                    .clickable(enabled = true) {},
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .widthIn(max = 420.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(palette.card)
                        .border(1.dp, palette.foreground.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                        .padding(24.dp)
                ) {
                    Text(copy.batteryTitle, style = MaterialTheme.typography.titleLarge, color = palette.foreground)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(copy.batteryBody, style = MaterialTheme.typography.bodyLarge, color = palette.secondary)
                    Spacer(modifier = Modifier.height(22.dp))
                    HorizontalDivider(thickness = 1.dp, color = palette.divider)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Text(
                            text = copy.allow,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.activeAccent,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onAllowBattery)
                                .padding(vertical = 10.dp)
                                .testTag("battery_allow_button")
                        )
                        Text(
                            text = copy.notNow,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.secondary,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onSkipBattery)
                                .padding(vertical = 10.dp)
                                .testTag("battery_skip_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpatialActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalJarvisPalette.current
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .shadow(elevation = if (active) 6.dp else 2.dp, shape = RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (active) {
                    Brush.verticalGradient(listOf(activeColor.copy(alpha = 0.24f), activeColor.copy(alpha = 0.12f)))
                } else {
                    Brush.verticalGradient(listOf(palette.card, palette.surface.copy(alpha = 0.78f)))
                }
            )
            .border(
                1.dp,
                if (active) {
                    Brush.verticalGradient(listOf(activeColor, activeColor.copy(alpha = 0.55f)))
                } else {
                    Brush.verticalGradient(listOf(palette.foreground.copy(alpha = 0.15f), palette.divider))
                },
                RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) activeColor else palette.foreground,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) activeColor else palette.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SpatialModeTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (active) {
                    Brush.verticalGradient(listOf(activeColor.copy(alpha = 0.20f), activeColor.copy(alpha = 0.10f)))
                } else {
                    Brush.verticalGradient(listOf(palette.card, palette.surface.copy(alpha = 0.72f)))
                }
            )
            .border(
                1.dp,
                if (active) activeColor.copy(alpha = 0.8f) else palette.divider,
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (active) activeColor else palette.secondary, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) activeColor else palette.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SetupBannerRow(
    icon: ImageVector,
    label: String,
    setupText: String,
    onClick: () -> Unit
) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.warningAccent.copy(alpha = 0.08f))
            .border(1.dp, palette.warningAccent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = palette.warningAccent, modifier = Modifier.size(17.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.foreground)
        }
        Text(setupText, style = MaterialTheme.typography.labelMedium, color = palette.warningAccent)
    }
}

@Composable
private fun SpatialHubCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    count: Int?,
    highlighted: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalJarvisPalette.current
    Column(
        modifier = modifier
            .shadow(elevation = if (highlighted) 8.dp else 4.dp, shape = RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        if (highlighted) palette.activeAccent.copy(alpha = 0.14f) else palette.card,
                        palette.surface.copy(alpha = 0.80f)
                    )
                )
            )
            .border(
                1.dp,
                Brush.verticalGradient(
                    colors = listOf(
                        if (highlighted) palette.activeAccent.copy(alpha = 0.65f) else palette.foreground.copy(alpha = 0.16f),
                        palette.divider
                    )
                ),
                RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (highlighted) palette.activeAccent.copy(alpha = 0.18f)
                        else palette.foreground.copy(alpha = 0.08f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) palette.activeAccent else palette.foreground,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (count != null && count > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (highlighted) palette.activeAccent.copy(alpha = 0.2f) else palette.surface)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (highlighted) palette.activeAccent else palette.secondary
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun UtilityRowButton(
    icon: ImageVector,
    label: String,
    count: Int?,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = if (count != null && count > 0) "$label · $count" else label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
