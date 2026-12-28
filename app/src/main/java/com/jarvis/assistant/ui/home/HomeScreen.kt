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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Psychology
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
    onSkipBattery: () -> Unit
) {
    val palette = LocalJarvisPalette.current

    var debugVisible by remember { mutableStateOf(false) }
    var debugState by remember { mutableStateOf(orbState) }
    var debugAudio by remember { mutableFloatStateOf(0.45f) }
    var debugPulse by remember { mutableStateOf(true) }

    val effectiveState = if (debugVisible) debugState else orbState
    val effectiveAudio = if (debugVisible) debugAudio else audioLevel
    val isLive = orbState != OrbState.STANDBY

    val stateLabel = when {
        !transientError.isNullOrBlank() -> transientError
        !taskStatus.isNullOrBlank() -> taskStatus
        !hasApiKey -> copy.missingKeyStatus
        busyMode && effectiveState == OrbState.STANDBY -> if (copy.isBn) "ব্যস্ত মোড চালু" else "busy mode active"
        else -> when (effectiveState) {
            OrbState.STANDBY -> copy.standby
            OrbState.LISTENING -> copy.listening
            OrbState.THINKING -> copy.thinking
            OrbState.SPEAKING -> copy.speaking
        }
    }

    val auraTarget = when {
        !transientError.isNullOrBlank() -> palette.warningAccent.copy(alpha = 0.22f)
        effectiveState == OrbState.LISTENING -> palette.activeAccent.copy(alpha = 0.24f)
        effectiveState == OrbState.SPEAKING -> palette.foreground.copy(alpha = 0.16f)
        effectiveState == OrbState.THINKING -> palette.foreground.copy(alpha = 0.12f)
        busyMode -> palette.warningAccent.copy(alpha = 0.14f)
        autoReplyEnabled -> palette.activeAccent.copy(alpha = 0.11f)
        else -> palette.foreground.copy(alpha = 0.05f)
    }
    val auraColor by animateColorAsState(auraTarget, tween(380), label = "orb_aura")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.background, palette.surface, palette.background)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Header bar
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "JARVIS",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.foreground
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, palette.divider, RoundedCornerShape(50))
                            .background(palette.card)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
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

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, palette.divider, RoundedCornerShape(50))
                            .clickable(onClick = onToggleLanguage)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("lang_toggle_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (copy.isBn) "EN" else "বাং",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.foreground
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("settings_link"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(copy.settings, style = MaterialTheme.typography.labelMedium, color = palette.foreground)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3D Orb Stage with ambient state-reactive halo & precision ticks
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .widthIn(max = 264.dp)
                    .aspectRatio(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOrbClick
                    )
                    .testTag("jarvis_orb"),
                contentAlignment = Alignment.Center
            ) {
                val ringColor = palette.divider
                val tickColor = when {
                    isLive -> palette.activeAccent.copy(alpha = 0.72f)
                    busyMode -> palette.warningAccent.copy(alpha = 0.65f)
                    else -> palette.secondary.copy(alpha = 0.35f)
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(auraColor, Color.Transparent),
                            center = c,
                            radius = size.minDimension * 0.50f
                        ),
                        radius = size.minDimension * 0.50f,
                        center = c
                    )
                    val outerR = size.minDimension * 0.47f
                    val innerR = size.minDimension * 0.42f
                    drawCircle(color = ringColor, radius = outerR, center = c, style = Stroke(width = 1.2f))
                    drawCircle(color = ringColor.copy(alpha = 0.5f), radius = innerR, center = c, style = Stroke(width = 1f))
                    val ticks = 36
                    for (i in 0 until ticks) {
                        val angle = 2.0 * PI * i / ticks
                        val len = if (i % 9 == 0) 13f else 5f
                        drawLine(
                            color = if (i % 9 == 0) tickColor else ringColor,
                            start = Offset(c.x + (outerR - len) * cos(angle).toFloat(), c.y + (outerR - len) * sin(angle).toFloat()),
                            end = Offset(c.x + outerR * cos(angle).toFloat(), c.y + outerR * sin(angle).toFloat()),
                            strokeWidth = if (i % 9 == 0) 2.2f else 1f
                        )
                    }
                }

                JarvisOrb(
                    state = effectiveState,
                    audioLevel = effectiveAudio,
                    pulseEnabled = if (debugVisible) debugPulse else true,
                    contentDescriptionText = stringResource(R.string.cd_jarvis_orb),
                    modifier = Modifier.fillMaxSize(0.84f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stateLabel,
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    !transientError.isNullOrBlank() -> palette.warningAccent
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
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("status_line")
            )

            Text(
                text = copy.sayWakeHint,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Primary Talk / Stop button
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isLive) palette.card else palette.foreground,
                    modifier = Modifier
                        .height(50.dp)
                        .border(1.dp, if (isLive) palette.foreground else Color.Transparent, RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOrbClick)
                        .testTag("primary_talk_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 30.dp)
                    ) {
                        Icon(
                            imageVector = if (isLive) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = if (isLive) palette.foreground else palette.background,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isLive) copy.stop else copy.talk,
                            style = MaterialTheme.typography.titleMedium,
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
                            .height(50.dp)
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

            // Quick Mode Toggle Pills (One-tap Busy Mode & Auto-Reply)
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ModePill(
                    icon = Icons.Rounded.CallEnd,
                    label = copy.busyModeLabel,
                    active = busyMode,
                    activeColor = palette.warningAccent,
                    onClick = onToggleBusyMode,
                    tag = "home_busy_pill",
                    modifier = Modifier.weight(1f)
                )
                ModePill(
                    icon = Icons.AutoMirrored.Rounded.Reply,
                    label = copy.autoReplyLabel,
                    active = autoReplyEnabled,
                    activeColor = palette.activeAccent,
                    onClick = onToggleAutoReply,
                    tag = "home_autoreply_pill",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Quick Pro Row: Camera Vision, Direct Wallpaper, Brain & Tools
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModePill(
                    icon = Icons.Rounded.CameraAlt,
                    label = if (copy.isBn) "ক্যামেরা" else "vision",
                    active = false,
                    activeColor = palette.activeAccent,
                    onClick = onCameraVision,
                    tag = "home_camera_pill",
                    modifier = Modifier.weight(1f)
                )
                ModePill(
                    icon = Icons.Rounded.Wallpaper,
                    label = if (copy.isBn) "ওয়ালপেপার" else "wallpaper",
                    active = false,
                    activeColor = palette.activeAccent,
                    onClick = onPickWallpaper,
                    tag = "home_wallpaper_pill",
                    modifier = Modifier.weight(1f)
                )
                ModePill(
                    icon = Icons.Rounded.Psychology,
                    label = if (copy.isBn) "ব্রেইন ও টুলস" else "brain",
                    active = false,
                    activeColor = palette.activeAccent,
                    onClick = onOpenIntelligence,
                    tag = "home_brain_pill",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Readiness Tiles (direct jump to each sub-screen)
            SectionLabel(copy.readinessTitle, Modifier.fillMaxWidth().widthIn(max = 600.dp))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReadinessTile(Icons.Rounded.Key, copy.statusApiKey, hasApiKey, copy.ready, copy.setup, onOpenApiKey, Modifier.weight(1f))
                ReadinessTile(Icons.Rounded.AccessibilityNew, copy.statusPhoneControl, accessibilityOn, copy.ready, copy.setup, onOpenPhoneControl, Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReadinessTile(Icons.Rounded.NotificationsActive, copy.statusNotifications, notificationsOn, copy.ready, copy.setup, onOpenNotifAccess, Modifier.weight(1f))
                ReadinessTile(Icons.Rounded.BatteryChargingFull, copy.statusBattery, batteryIgnored, copy.ready, copy.setup, onRequestBattery, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(22.dp))

            // 2x3 Pro Workspace Grid (equal heights per row)
            SectionLabel(copy.quickActionsTitle, Modifier.fillMaxWidth().widthIn(max = 600.dp))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp).height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WorkspaceCard(Icons.Rounded.AutoMode, copy.cardAutomation, copy.cardAutomationSub, automationCount, (busyMode || autoReplyEnabled), onOpenAutomation, "card_automation", Modifier.weight(1f).fillMaxHeight())
                WorkspaceCard(Icons.Rounded.Bolt, copy.cardRoutines, copy.cardRoutinesSub, routinesCount, false, onOpenRoutines, "card_routines", Modifier.weight(1f).fillMaxHeight())
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp).height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WorkspaceCard(Icons.Rounded.CalendarMonth, copy.cardCalendar, copy.cardCalendarSub, null, false, onOpenCalendar, "card_calendar", Modifier.weight(1f).fillMaxHeight())
                WorkspaceCard(Icons.Rounded.StickyNote2, copy.cardNotes, copy.cardNotesSub, notesCount, false, onOpenNotes, "card_notes", Modifier.weight(1f).fillMaxHeight())
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp).height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WorkspaceCard(Icons.Rounded.NotificationsActive, copy.cardAlerts, copy.cardAlertsSub, alertsCount, alertsCount > 0, onOpenAlerts, "card_alerts", Modifier.weight(1f).fillMaxHeight())
                WorkspaceCard(Icons.Rounded.History, copy.cardHistory, copy.cardHistorySub, historyCount, false, onOpenHistory, "card_history", Modifier.weight(1f).fillMaxHeight())
            }

            if (debugVisible) {
                Spacer(modifier = Modifier.height(20.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth().widthIn(max = 600.dp)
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

            Spacer(modifier = Modifier.height(28.dp))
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
                        .clip(RoundedCornerShape(20.dp))
                        .background(palette.card)
                        .border(1.dp, palette.divider, RoundedCornerShape(20.dp))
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
private fun ModePill(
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
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) activeColor.copy(alpha = 0.14f) else palette.card)
            .border(1.dp, if (active) activeColor else palette.divider, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (active) activeColor else palette.secondary, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) activeColor else palette.foreground)
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = LocalJarvisPalette.current.secondary,
        modifier = modifier.padding(start = 4.dp)
    )
}

@Composable
private fun ReadinessTile(
    icon: ImageVector,
    label: String,
    ok: Boolean,
    okText: String,
    setupText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.card)
            .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.weight(1f)) {
            Icon(icon, contentDescription = null, tint = if (ok) palette.foreground else palette.warningAccent, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.foreground)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (ok) palette.activeAccent else palette.warningAccent)
            )
            Text(
                text = if (ok) okText else setupText,
                style = MaterialTheme.typography.labelSmall,
                color = if (ok) palette.activeAccent else palette.warningAccent
            )
        }
    }
}

@Composable
private fun WorkspaceCard(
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
            .clip(RoundedCornerShape(18.dp))
            .background(palette.card)
            .border(1.dp, if (highlighted) palette.activeAccent.copy(alpha = 0.5f) else palette.divider, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) palette.activeAccent else palette.foreground,
                modifier = Modifier.size(20.dp)
            )
            if (count != null) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondary
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = palette.foreground)
        Spacer(modifier = Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.secondary)
    }
}
