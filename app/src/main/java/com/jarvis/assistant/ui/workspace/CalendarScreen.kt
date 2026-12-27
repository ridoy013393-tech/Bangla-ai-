package com.jarvis.assistant.ui.workspace

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.tools.CalendarEventItem
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CalendarScreen(
    copy: JarvisCopy,
    onLoadEvents: () -> List<CalendarEventItem>,
    onCreateEvent: (String, Long) -> Boolean,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    val context = LocalContext.current
    val fmt = remember { SimpleDateFormat("EEE, dd MMM · HH:mm", Locale.getDefault()) }

    var refreshTick by remember { mutableIntStateOf(0) }
    var events by remember { mutableStateOf<List<CalendarEventItem>>(emptyList()) }
    var draftTitle by remember { mutableStateOf("") }
    var selectedOffsetMs by remember { mutableLongStateOf(60 * 60 * 1000L) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val hasCalendarPerm = remember(refreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshTick++
    }

    LaunchedEffect(refreshTick, hasCalendarPerm) {
        if (hasCalendarPerm) {
            events = onLoadEvents()
        }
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(copy.cardCalendar, style = MaterialTheme.typography.titleLarge, color = palette.foreground)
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

        if (!hasCalendarPerm) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.card)
                    .border(1.dp, palette.warningAccent, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = if (copy.isBn) "আগামী ৭ দিনের ইভেন্ট দেখতে ও নতুন রিমাইন্ডার যোগ করতে ক্যালেন্ডার পারমিশন দিন।"
                    else "Grant Calendar permission to view upcoming events and add reminders.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.foreground
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = copy.permGrant,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.warningAccent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            launcher.launch(
                                arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
                            )
                        }
                        .padding(vertical = 6.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Quick Add Event Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.card)
                .border(1.dp, palette.divider, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Text(
                text = if (copy.isBn) "দ্রুত ইভেন্ট যোগ করুন" else "quick add event",
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.divider, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (draftTitle.isEmpty()) {
                    Text(
                        if (copy.isBn) "ইভেন্টের নাম (যেমন: মিটিং)" else "event title (e.g. Meeting)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondary
                    )
                }
                BasicTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.foreground),
                    cursorBrush = SolidColor(palette.foreground),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OffsetChip(if (copy.isBn) "+১ ঘণ্টা" else "+1h", selectedOffsetMs == 3_600_000L) {
                    selectedOffsetMs = 3_600_000L
                }
                OffsetChip(if (copy.isBn) "+৩ ঘণ্টা" else "+3h", selectedOffsetMs == 10_800_000L) {
                    selectedOffsetMs = 10_800_000L
                }
                OffsetChip(if (copy.isBn) "আগামীকাল" else "tomorrow", selectedOffsetMs == 86_400_000L) {
                    selectedOffsetMs = 86_400_000L
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = copy.add,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.background,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.foreground)
                        .clickable {
                            val title = draftTitle.trim()
                            if (title.isNotEmpty()) {
                                val ok = onCreateEvent(title, System.currentTimeMillis() + selectedOffsetMs)
                                feedback = if (ok) {
                                    if (copy.isBn) "ইভেন্ট সেভ হয়েছে" else "event saved"
                                } else {
                                    if (copy.isBn) "ইভেন্ট যোগ করা যায়নি" else "failed to add"
                                }
                                if (ok) {
                                    draftTitle = ""
                                    refreshTick++
                                }
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                )
                if (!feedback.isNullOrBlank()) {
                    Text(feedback!!, style = MaterialTheme.typography.labelSmall, color = palette.activeAccent)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = if (copy.isBn) "আগামী ৭ দিনের ইভেন্ট" else "next 7 days",
            style = MaterialTheme.typography.labelSmall,
            color = palette.secondary
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (events.isEmpty()) {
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
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = palette.secondary)
                Text(
                    text = if (copy.isBn) "কোনো আসন্ন ইভেন্ট নেই। জারভিসকে বলুন: 'আগামীকাল সকাল ১০টায় মিটিং সেভ করো'।"
                    else "No upcoming events. Say: 'Add a meeting tomorrow at 10 AM'.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondary
                )
            }
        } else {
            events.forEach { ev ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.card)
                        .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.EventAvailable, contentDescription = null, tint = palette.activeAccent, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ev.title, style = MaterialTheme.typography.titleMedium, color = palette.foreground)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(fmt.format(Date(ev.startMillis)), style = MaterialTheme.typography.labelSmall, color = palette.secondary)
                        if (ev.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(ev.notes, style = MaterialTheme.typography.bodyMedium, color = palette.secondary)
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
private fun OffsetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalJarvisPalette.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .background(if (selected) palette.foreground else palette.surface)
            .border(1.dp, if (selected) palette.foreground else palette.divider, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.background else palette.foreground
        )
    }
}
