package com.jarvis.assistant.ui.workspace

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
import androidx.compose.material3.HorizontalDivider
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
    var stepsInput by remember { mutableStateOf("") }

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
        Spacer(modifier = Modifier.height(20.dp))

        routines.forEach { routine ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.card)
                    .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!routine.builtIn) {
                            Text(
                                text = copy.delete,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondary,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onDelete(routine.id) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                            )
                        }
                        Text(
                            text = copy.run,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.activeAccent,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onRun(routine) }
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = palette.divider)
        Spacer(modifier = Modifier.height(16.dp))

        SimpleInputBox(nameInput, { nameInput = it }, copy.routineNameHint)
        Spacer(modifier = Modifier.height(10.dp))
        SimpleInputBox(stepsInput, { stepsInput = it }, copy.routineStepsHint)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = copy.add,
            style = MaterialTheme.typography.labelMedium,
            color = palette.foreground,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .border(1.dp, palette.foreground, RoundedCornerShape(50))
                .clickable {
                    val steps = stepsInput.split(',', ' ').map { it.trim() }.filter { it.isNotBlank() }
                    if (nameInput.isNotBlank() && steps.isNotEmpty()) {
                        onAdd(nameInput, steps)
                        nameInput = ""
                        stepsInput = ""
                    }
                }
                .padding(horizontal = 20.dp, vertical = 10.dp)
        )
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
            Text(copy.emptyNotes, style = MaterialTheme.typography.bodyLarge, color = palette.secondary)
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
                    Text(
                        text = copy.delete,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onDelete(note.id) }
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
fun AlertsScreen(
    copy: JarvisCopy,
    alerts: List<JarvisNotificationItem>,
    onClear: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current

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
            Spacer(modifier = Modifier.height(8.dp))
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
        Spacer(modifier = Modifier.height(14.dp))

        if (alerts.isEmpty()) {
            Text(copy.emptyAlerts, style = MaterialTheme.typography.bodyLarge, color = palette.secondary)
        } else {
            alerts.forEach { n ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.card)
                        .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "${n.appLabel} · ${n.sender}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(n.text, style = MaterialTheme.typography.bodyLarge, color = palette.foreground)
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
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
            Text(copy.emptyHistory, style = MaterialTheme.typography.bodyLarge, color = palette.secondary)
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
    }
}

@Composable
private fun SimpleInputBox(value: String, onChange: (String) -> Unit, hint: String) {
    val palette = LocalJarvisPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.card)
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
