package com.jarvis.assistant.ui.workspace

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.data.JarvisSchedule
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScheduleSectionCard(
    copy: JarvisCopy,
    schedules: List<JarvisSchedule>,
    onAddSchedule: (String, Int, Int, Int, Int, String) -> Unit,
    onToggleSchedule: (String) -> Unit,
    onDeleteSchedule: (String) -> Unit
) {
    val palette = LocalJarvisPalette.current
    val cal = remember(schedules) { Calendar.getInstance() }
    val nowH = cal.get(Calendar.HOUR_OF_DAY)
    val nowM = cal.get(Calendar.MINUTE)
    val anyActiveNow = schedules.any { it.isActiveAt(nowH, nowM) }

    var showCreator by remember { mutableStateOf(false) }
    var labelDraft by remember { mutableStateOf(if (copy.isBn) "কাজের সময়" else "Work Hours") }
    var startTimeDraft by remember { mutableStateOf("08:00") }
    var endTimeDraft by remember { mutableStateOf("13:00") }
    var msgDraft by remember {
        mutableStateOf(
            if (copy.isBn) "এখন আমি ব্যস্ত আছি, পরে কল বা মেসেজ দেব।"
            else "I'm busy right now, I'll get back to you soon."
        )
    }

    SectionCard(
        icon = Icons.Rounded.Schedule,
        title = if (copy.isBn) "সময় অনুযায়ী অটো হ্যান্ডলিং" else "time-window auto handling",
        accent = if (anyActiveNow) palette.activeAccent else palette.foreground,
        trailing = {
            if (anyActiveNow) {
                Text(
                    text = if (copy.isBn) "এখন চালু" else "active now",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.activeAccent
                )
            }
        }
    ) {
        Text(
            text = if (copy.isBn) {
                "নির্দিষ্ট সময়ে (যেমন সকাল ৮:০০ – দুপুর ১:০০) সব কল ও SMS/চ্যাট জারভিস নিজে হ্যান্ডল করবে — স্ক্রিন বন্ধ থাকলেও।"
            } else {
                "Between set hours (e.g. 08:00 – 13:00), Jarvis auto-handles incoming calls and chat/SMS replies even with the screen off."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondary
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Saved schedules list
        if (schedules.isEmpty()) {
            Text(
                text = if (copy.isBn) "এখনও কোনো শিডিউল যোগ করা হয়নি। নিচের প্রিসেটে ট্যাপ করুন বা মুখে বলুন।"
                else "No schedules yet. Tap a quick preset below or ask by voice.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondary
            )
            Spacer(modifier = Modifier.height(10.dp))
        } else {
            schedules.forEach { s ->
                val isNow = s.isActiveAt(nowH, nowM)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = s.formatWindow(),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isNow) palette.activeAccent else palette.foreground
                            )
                            Text(
                                text = s.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondary
                            )
                        }
                        if (s.customMessage.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = s.customMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.secondary
                            )
                        }
                    }
                    Switch(
                        checked = s.enabled,
                        onCheckedChange = { onToggleSchedule(s.id) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.background,
                            checkedTrackColor = palette.activeAccent,
                            uncheckedThumbColor = palette.secondary,
                            uncheckedTrackColor = palette.surface
                        ),
                        modifier = Modifier.testTag("schedule_switch_${s.id}")
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onDeleteSchedule(s.id) }
                            .padding(8.dp)
                            .testTag("schedule_delete_${s.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = copy.delete,
                            tint = palette.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                HorizontalDivider(color = palette.divider)
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Quick one-tap presets + custom toggle
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SelectChip(
                label = if (copy.isBn) "+ সকাল ৮:০০–১:০০" else "+ 08:00–13:00",
                selected = false
            ) {
                onAddSchedule(
                    if (copy.isBn) "সকাল-দুপুর ডিউটি" else "Morning Duty",
                    8, 0, 13, 0,
                    if (copy.isBn) "এখন ব্যস্ত আছি (সকাল ৮–১), পরে কল দেব।"
                    else "Busy until 1:00 PM, I'll reply soon."
                )
            }
            SelectChip(
                label = if (copy.isBn) "+ রাত ১১:০০–৭:০০" else "+ 23:00–07:00",
                selected = false
            ) {
                onAddSchedule(
                    if (copy.isBn) "ঘুমের সময়" else "Sleep Window",
                    23, 0, 7, 0,
                    if (copy.isBn) "এখন ঘুমাচ্ছি, সকালে কথা বলব।"
                    else "Sleeping now, I'll get back to you in the morning."
                )
            }
            SelectChip(
                label = if (showCreator) (if (copy.isBn) "বন্ধ করুন" else "hide") else (if (copy.isBn) "কাস্টম সময়" else "custom time"),
                selected = showCreator
            ) { showCreator = !showCreator }
        }

        if (showCreator) {
            Spacer(modifier = Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ScheduleInputBox(
                    hint = if (copy.isBn) "নাম (যেমন: ক্লাস / অফিস)" else "label (e.g. Class / Office)",
                    value = labelDraft,
                    onChange = { labelDraft = it },
                    numeric = false
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (copy.isBn) "শুরু (HH:MM)" else "start (HH:MM)",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        ScheduleInputBox(
                            hint = "08:00",
                            value = startTimeDraft,
                            onChange = { startTimeDraft = it.filter { c -> c.isDigit() || c == ':' }.take(5) },
                            numeric = true
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (copy.isBn) "শেষ (HH:MM)" else "end (HH:MM)",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        ScheduleInputBox(
                            hint = "13:00",
                            value = endTimeDraft,
                            onChange = { endTimeDraft = it.filter { c -> c.isDigit() || c == ':' }.take(5) },
                            numeric = true
                        )
                    }
                }
                ScheduleInputBox(
                    hint = if (copy.isBn) "অটো রিপ্লাই মেসেজ" else "auto-reply message",
                    value = msgDraft,
                    onChange = { msgDraft = it },
                    numeric = false
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.foreground)
                        .clickable {
                            val (sh, sm) = parseHourMinute(startTimeDraft, 8, 0)
                            val (eh, em) = parseHourMinute(endTimeDraft, 13, 0)
                            onAddSchedule(labelDraft, sh, sm, eh, em, msgDraft)
                            showCreator = false
                        }
                        .padding(vertical = 10.dp)
                        .testTag("add_schedule_button"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = palette.background,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = if (copy.isBn) "শিডিউল সেভ করুন" else "save schedule",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.background
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduleInputBox(
    hint: String,
    value: String,
    onChange: (String) -> Unit,
    numeric: Boolean
) {
    val palette = LocalJarvisPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.card)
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
            keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.foreground),
            cursorBrush = SolidColor(palette.foreground),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun parseHourMinute(raw: String, fallbackH: Int, fallbackM: Int): Pair<Int, Int> {
    val parts = raw.trim().split(':')
    val h = (parts.getOrNull(0)?.toIntOrNull() ?: fallbackH).coerceIn(0, 23)
    val m = (parts.getOrNull(1)?.toIntOrNull() ?: fallbackM).coerceIn(0, 59)
    return h to m
}
