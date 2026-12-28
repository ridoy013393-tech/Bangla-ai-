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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.data.JarvisMemoryItem
import com.jarvis.assistant.data.JarvisProStore
import com.jarvis.assistant.data.JarvisReminder
import com.jarvis.assistant.data.JarvisTriggerRule
import com.jarvis.assistant.tools.DeviceHealthSnapshot
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntelligenceScreen(
    copy: JarvisCopy,
    health: DeviceHealthSnapshot,
    defaultCity: String,
    memories: List<JarvisMemoryItem>,
    reminders: List<JarvisReminder>,
    triggers: List<JarvisTriggerRule>,
    onRefreshHealth: () -> Unit,
    onCameraVision: () -> Unit,
    onPickWallpaper: () -> Unit,
    onSaveCity: (String) -> Unit,
    onAddMemory: (String, String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onAddReminder: (String, Int) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onToggleTrigger: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    val timeFmt = remember { SimpleDateFormat("HH:mm · dd MMM", Locale.getDefault()) }

    var cityDraft by remember(defaultCity) { mutableStateOf(defaultCity) }
    var memKeyDraft by remember { mutableStateOf("") }
    var memValDraft by remember { mutableStateOf("") }
    var remTextDraft by remember { mutableStateOf("") }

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
                text = if (copy.isBn) "ব্রেইন ও প্রো টুলস" else "brain & pro tools",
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

        Spacer(modifier = Modifier.height(16.dp))

        // Quick Camera Vision & Wallpaper Action Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickProButton(
                icon = Icons.Rounded.CameraAlt,
                label = if (copy.isBn) "ক্যামেরা ভিশন" else "camera vision",
                onClick = onCameraVision,
                tag = "pro_camera_button",
                modifier = Modifier.weight(1f)
            )
            QuickProButton(
                icon = Icons.Rounded.Wallpaper,
                label = if (copy.isBn) "ওয়ালপেপার সেট" else "set wallpaper",
                onClick = onPickWallpaper,
                tag = "pro_wallpaper_button",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Device Diagnostics Card
        SectionCard(
            icon = Icons.Rounded.Memory,
            title = if (copy.isBn) "ফোনের লাইভ স্ট্যাটাস" else "device health",
            accent = palette.activeAccent,
            trailing = {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onRefreshHealth)
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = if (copy.isBn) "রিফ্রেশ" else "refresh",
                        tint = palette.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChip(
                    if (copy.isBn) "ব্যাটারি" else "battery",
                    "${health.batteryPercent}%${if (health.isCharging) " ⚡" else ""}"
                )
                StatChip(
                    if (copy.isBn) "তাপমাত্রা" else "temp",
                    "%.1f°C".format(health.batteryTempC)
                )
                StatChip(
                    "RAM",
                    "%.1f/%.1f GB".format(health.ramUsedGb, health.ramTotalGb)
                )
                StatChip(
                    if (copy.isBn) "ফ্রি স্টোরেজ" else "storage",
                    "%.1f GB".format(health.storageFreeGb)
                )
                StatChip(
                    if (copy.isBn) "নেটওয়ার্ক" else "network",
                    health.networkLabel
                )
                StatChip(
                    if (copy.isBn) "রিঙ্গার" else "ringer",
                    health.ringerMode
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Voice Reminders Card
        SectionCard(
            icon = Icons.Rounded.Alarm,
            title = if (copy.isBn) "ভয়েস রিমাইন্ডার" else "voice reminders",
            accent = palette.foreground,
            trailing = {}
        ) {
            val activeReminders = reminders.filterNot { it.fired }
            if (activeReminders.isEmpty()) {
                Text(
                    text = if (copy.isBn) "কোনো রিমাইন্ডার নেই। নিচ থেকে যোগ করুন বা মুখে বলুন।"
                    else "No upcoming reminders. Add below or ask Jarvis by voice.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondary
                )
            } else {
                activeReminders.forEach { r ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(r.text, style = MaterialTheme.typography.bodyMedium, color = palette.foreground)
                            Text(timeFmt.format(Date(r.triggerAtMs)), style = MaterialTheme.typography.labelSmall, color = palette.activeAccent)
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onDeleteReminder(r.id) }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = copy.delete, tint = palette.secondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = palette.divider)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            InlineInputBox(
                hint = if (copy.isBn) "কী মনে করাবো? (যেমন: ওষুধ খাওয়া)" else "reminder text (e.g. take medicine)",
                value = remTextDraft,
                onChange = { remTextDraft = it }
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(15 to "15m", 30 to "30m", 60 to "1h", 180 to "3h").forEach { (mins, label) ->
                    SelectChip(
                        label = if (copy.isBn) "+$label পর" else "+$label",
                        selected = false
                    ) {
                        if (remTextDraft.isNotBlank()) {
                            onAddReminder(remTextDraft, mins)
                            remTextDraft = ""
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Long-Term Personal Memory Card
        SectionCard(
            icon = Icons.Rounded.Psychology,
            title = if (copy.isBn) "জারভিসের মেমোরি" else "personal memory",
            accent = palette.activeAccent,
            trailing = {}
        ) {
            Text(
                text = if (copy.isBn) "আপনার পছন্দ, অফিসের সময় বা কাছের মানুষের তথ্য মনে রাখে।"
                else "Lasting facts Jarvis remembers across conversations.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            memories.forEach { m ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(m.key, style = MaterialTheme.typography.labelSmall, color = palette.activeAccent)
                        Text(m.value, style = MaterialTheme.typography.bodyMedium, color = palette.foreground)
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onDeleteMemory(m.id) }
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = copy.delete, tint = palette.secondary, modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(color = palette.divider)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(0.4f)) {
                    InlineInputBox(if (copy.isBn) "টপিক" else "key", memKeyDraft) { memKeyDraft = it }
                }
                Box(modifier = Modifier.weight(0.6f)) {
                    InlineInputBox(if (copy.isBn) "তথ্য" else "value", memValDraft) { memValDraft = it }
                }
                Text(
                    text = copy.add,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.activeAccent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            if (memKeyDraft.isNotBlank() && memValDraft.isNotBlank()) {
                                onAddMemory(memKeyDraft, memValDraft)
                                memKeyDraft = ""
                                memValDraft = ""
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // If-Then Device Triggers
        SectionCard(
            icon = Icons.Rounded.Bolt,
            title = if (copy.isBn) "স্মার্ট ইভেন্ট ট্রিগার (If–Then)" else "device event triggers",
            accent = palette.warningAccent,
            trailing = {}
        ) {
            triggers.forEach { t ->
                val eventLabel = when (t.event) {
                    JarvisProStore.EVENT_CHARGER_CONNECTED -> if (copy.isBn) "চার্জে লাগালে" else "Charger connected"
                    JarvisProStore.EVENT_CHARGER_DISCONNECTED -> if (copy.isBn) "চার্জ খুললে" else "Charger unplugged"
                    JarvisProStore.EVENT_BATTERY_LOW -> if (copy.isBn) "ব্যাটারি কম হলে" else "Battery low"
                    JarvisProStore.EVENT_HEADSET_CONNECTED -> if (copy.isBn) "হেডফোন লাগালে" else "Headset plugged"
                    else -> t.event
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${t.label} · $eventLabel", style = MaterialTheme.typography.bodyMedium, color = palette.foreground)
                        Text(t.steps.joinToString(" → "), style = MaterialTheme.typography.labelSmall, color = palette.secondary)
                    }
                    Switch(
                        checked = t.enabled,
                        onCheckedChange = { onToggleTrigger(t.id) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.background,
                            checkedTrackColor = palette.activeAccent,
                            uncheckedThumbColor = palette.secondary,
                            uncheckedTrackColor = palette.surface
                        )
                    )
                }
                HorizontalDivider(color = palette.divider)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Default City for Weather & Prayer Times
        SectionCard(
            icon = Icons.Rounded.LocationCity,
            title = if (copy.isBn) "আবহাওয়া ও নামাজের শহর" else "weather & prayer city",
            accent = palette.foreground,
            trailing = {}
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.weight(1f)) {
                    InlineInputBox("Dhaka", cityDraft) { cityDraft = it }
                }
                Text(
                    text = copy.save,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.activeAccent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onSaveCity(cityDraft) }
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
private fun QuickProButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.card)
            .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = palette.activeAccent, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.size(8.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = palette.foreground)
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    val palette = LocalJarvisPalette.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surface)
            .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.secondary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = palette.foreground)
    }
}

@Composable
private fun InlineInputBox(hint: String, value: String, onChange: (String) -> Unit) {
    val palette = LocalJarvisPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surface)
            .border(1.dp, palette.divider, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) {
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = palette.secondary)
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.foreground),
            cursorBrush = SolidColor(palette.foreground),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
