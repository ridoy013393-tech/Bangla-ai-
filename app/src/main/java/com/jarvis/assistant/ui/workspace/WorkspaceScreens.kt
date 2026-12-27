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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.data.JarvisNote
import com.jarvis.assistant.data.JarvisRoutine
import com.jarvis.assistant.service.JarvisNotificationItem
import com.jarvis.assistant.tools.ToolLogEntry
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class RoutinePresetChip(val code: String, val labelBn: String, val labelEn: String)

private val ROUTINE_CHIPS = listOf(
    RoutinePresetChip("busy_on", "ব্যস্ত মোড অন", "busy on"),
    RoutinePresetChip("busy_off", "ব্যস্ত মোড অফ", "busy off"),
    RoutinePresetChip("auto_reply_on", "অটো রিপ্লাই অন", "auto-reply on"),
    RoutinePresetChip("auto_reply_off", "অটো রিপ্লাই অফ", "auto-reply off"),
    RoutinePresetChip("dnd_on", "DND অন", "dnd on"),
    RoutinePresetChip("dnd_off", "DND অফ", "dnd off"),
    RoutinePresetChip("silent", "সাইলেন্ট", "silent"),
    RoutinePresetChip("vibrate", "ভাইব্রেট", "vibrate"),
    RoutinePresetChip("ring", "রিং", "ring"),
    RoutinePresetChip("mute", "মিউট", "mute"),
    RoutinePresetChip("vol_30", "ভলিউম ৩০%", "vol 30%"),
    RoutinePresetChip("vol_75", "ভলিউম ৭৫%", "vol 75%"),
    RoutinePresetChip("bright_20", "ব্রাইটনেস ২০%", "bright 20%"),
    RoutinePresetChip("bright_75", "ব্রাইটনেস ৭৫%", "bright 75%"),
    RoutinePresetChip("flash_on", "ফ্ল্যাশ অন", "flash on"),
    RoutinePresetChip("flash_off", "ফ্ল্যাশ অফ", "flash off"),
    RoutinePresetChip("media_pause", "মিডিয়া পজ", "media pause"),
    RoutinePresetChip("lock", "লক স্ক্রিন", "lock screen")
)

@Composable
private fun WorkspaceHeader(title: String, backText: String, onBack: () -> Unit) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.foreground
        )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutinesScreen(
    copy: JarvisCopy,
    routines: List<JarvisRoutine>,
    onRun: (JarvisRoutine) -> Unit,
    onAdd: (String, List<String>) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    var nameInput by remember { mutableStateOf("") }
    var selectedSteps by remember { mutableStateOf<List<String>>(emptyList()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .widthIn(max = 600.dp)
    ) {
        WorkspaceHeader(copy.routinesTitle, copy.back, onBack)
        Spacer(modifier = Modifier.height(18.dp))

        routines.forEach { routine ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.card)
                    .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(routine.name, style = MaterialTheme.typography.titleMedium, color = palette.foreground)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        routine.steps.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!routine.builtIn) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onDelete(routine.id) }
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = copy.delete,
                                tint = palette.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(palette.surface)
                            .border(1.dp, palette.activeAccent.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .clickable { onRun(routine) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = copy.run,
                            tint = palette.activeAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(copy.run, style = MaterialTheme.typography.labelSmall, color = palette.activeAccent)
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = if (copy.isBn) "নতুন রুটিন তৈরি করুন" else "create custom routine",
            style = MaterialTheme.typography.labelSmall,
            color = palette.secondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        SimpleInputBox(nameInput, { nameInput = it }, copy.routineNameHint)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (copy.isBn) "অ্যাকশন ট্যাপ করে সিলেক্ট করুন:" else "tap actions to include:",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondary
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ROUTINE_CHIPS.forEach { chip ->
                val selected = chip.code in selectedSteps
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) palette.foreground else palette.card)
                        .border(1.dp, if (selected) palette.foreground else palette.divider, RoundedCornerShape(50))
                        .clickable {
                            selectedSteps = if (selected) {
                                selectedSteps - chip.code
                            } else {
                                selectedSteps + chip.code
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (copy.isBn) chip.labelBn else chip.labelEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) palette.background else palette.foreground
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = copy.add,
            style = MaterialTheme.typography.labelMedium,
            color = palette.background,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(palette.foreground)
                .clickable {
                    if (nameInput.isNotBlank() && selectedSteps.isNotEmpty()) {
                        onAdd(nameInput, selectedSteps)
                        nameInput = ""
                        selectedSteps = emptyList()
                    }
                }
                .padding(horizontal = 24.dp, vertical = 12.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
fun NotesScreen(
    copy: JarvisCopy,
    notes: List<JarvisNote>,
    onAdd: (String) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    var draft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .widthIn(max = 600.dp)
    ) {
        WorkspaceHeader(copy.cardNotes, copy.back, onBack)
        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                SimpleInputBox(draft, { draft = it }, copy.addNoteHint)
            }
            Text(
                text = copy.add,
                style = MaterialTheme.typography.labelMedium,
                color = palette.activeAccent,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable {
                        if (draft.isNotBlank()) {
                            onAdd(draft)
                            draft = ""
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 12.dp)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (notes.isEmpty()) {
            EmptyStateCard(Icons.Rounded.StickyNote2, copy.emptyNotes)
        } else {
            notes.forEach { note ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.card)
                        .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = note.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.foreground,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onDelete(note.id) }
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = copy.delete,
                            tint = palette.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertsScreen(
    copy: JarvisCopy,
    alerts: List<JarvisNotificationItem>,
    quickTemplates: List<String>,
    onReply: (String, String) -> Boolean,
    onClear: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    var replyingToId by remember { mutableStateOf<String?>(null) }
    var replyDraft by remember { mutableStateOf("") }
    var replyFeedback by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .widthIn(max = 600.dp)
    ) {
        WorkspaceHeader(copy.cardAlerts, copy.back, onBack)
        if (alerts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = replyFeedback.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.activeAccent
                )
                Text(
                    text = copy.clear,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onClear)
                        .padding(vertical = 8.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        if (alerts.isEmpty()) {
            EmptyStateCard(Icons.Rounded.NotificationsNone, copy.emptyAlerts)
        } else {
            alerts.forEach { n ->
                val expanded = replyingToId == n.id
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.card)
                        .border(
                            1.dp,
                            if (n.isCall) palette.warningAccent.copy(alpha = 0.6f) else palette.divider,
                            RoundedCornerShape(16.dp)
                        )
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (n.isCall) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = "call",
                                    tint = palette.warningAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = "${n.appLabel} · ${n.sender}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (n.isCall) palette.warningAccent else palette.secondary
                            )
                        }
                        Text(
                            text = fmt.format(Date(n.timestampMs)),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.secondary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(n.text, style = MaterialTheme.typography.bodyLarge, color = palette.foreground)

                    if (n.canReply) {
                        Spacer(modifier = Modifier.height(10.dp))
                        if (!expanded) {
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .background(palette.surface)
                                    .border(1.dp, palette.divider, RoundedCornerShape(50))
                                    .clickable {
                                        replyingToId = n.id
                                        replyDraft = ""
                                        replyFeedback = null
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Reply,
                                    contentDescription = "reply",
                                    tint = palette.activeAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (copy.isBn) "রিপ্লাই দিন" else "reply",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.activeAccent
                                )
                            }
                        } else {
                            if (quickTemplates.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    quickTemplates.take(3).forEach { tpl ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(palette.surface)
                                                .border(1.dp, palette.divider, RoundedCornerShape(50))
                                                .clickable { replyDraft = tpl }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = tpl.take(28),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.foreground
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    SimpleInputBox(
                                        replyDraft,
                                        { replyDraft = it },
                                        if (copy.isBn) "রিপ্লাই লিখুন..." else "type reply..."
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(palette.activeAccent)
                                        .clickable {
                                            val txt = replyDraft.trim()
                                            if (txt.isNotEmpty()) {
                                                val ok = onReply(n.id, txt)
                                                replyFeedback = if (ok) {
                                                    if (copy.isBn) "রিপ্লাই পাঠানো হয়েছে" else "reply sent"
                                                } else {
                                                    if (copy.isBn) "পাঠানো যায়নি" else "failed to send"
                                                }
                                                replyingToId = null
                                                replyDraft = ""
                                            }
                                        }
                                        .padding(12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "send",
                                        tint = palette.background,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
fun HistoryScreen(
    copy: JarvisCopy,
    logs: List<ToolLogEntry>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .widthIn(max = 600.dp)
    ) {
        WorkspaceHeader(copy.cardHistory, copy.back, onBack)
        Spacer(modifier = Modifier.height(20.dp))

        if (logs.isEmpty()) {
            EmptyStateCard(Icons.Rounded.History, copy.emptyHistory)
        } else {
            logs.forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.card)
                        .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (entry.ok) palette.activeAccent else palette.warningAccent)
                        )
                        Text(entry.tool, style = MaterialTheme.typography.bodyMedium, color = palette.foreground)
                    }
                    Text(
                        text = fmt.format(Date(entry.timestampMs)),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
private fun EmptyStateCard(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    val palette = LocalJarvisPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.card)
            .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = palette.secondary, modifier = Modifier.size(22.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = palette.secondary)
    }
}

@Composable
private fun SimpleInputBox(value: String, onChange: (String) -> Unit, hint: String) {
    val palette = LocalJarvisPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surface)
            .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (value.isEmpty()) {
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = palette.secondary)
        }
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.foreground),
            cursorBrush = SolidColor(palette.foreground),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
