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
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Message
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.automation.AutoReplyEngine
import com.jarvis.assistant.data.JarvisAutomationEvent
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.data.JarvisSchedule
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomationScreen(
    copy: JarvisCopy,
    notificationsEnabled: Boolean,
    busyMode: Boolean,
    busyCallAction: String,
    busyCallMessage: String,
    autoReplyEnabled: Boolean,
    autoReplyAiMode: Boolean,
    skipGroupChats: Boolean,
    selectedApps: Set<String>,
    autoReplyTemplate: String,
    excludedContacts: String,
    smsTemplates: List<String>,
    events: List<JarvisAutomationEvent>,
    schedules: List<JarvisSchedule>,
    onAddSchedule: (String, Int, Int, Int, Int, String) -> Unit,
    onToggleSchedule: (String) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    floatingOrbEnabled: Boolean,
    overlayPermissionGranted: Boolean,
    vipContacts: String,
    allowRepeatCalls: Boolean,
    announceNotifications: Boolean,
    keepReplyingContacts: Set<String>,
    keepReplyingNote: String,
    onAddKeepReplying: (String, String?) -> Unit,
    onRemoveKeepReplying: (String) -> Unit,
    onToggleFloatingOrb: (Boolean) -> Unit,
    onSaveVipContacts: (String) -> Unit,
    onToggleRepeatCalls: (Boolean) -> Unit,
    onToggleAnnounce: (Boolean) -> Unit,
    onToggleBusyMode: (Boolean) -> Unit,
    onSetBusyCallAction: (String) -> Unit,
    onSaveBusyCallMessage: (String) -> Unit,
    onToggleAutoReply: (Boolean) -> Unit,
    onToggleAiMode: (Boolean) -> Unit,
    onToggleSkipGroups: (Boolean) -> Unit,
    onToggleApp: (String) -> Unit,
    onSaveReplyTemplate: (String) -> Unit,
    onSaveExcludedContacts: (String) -> Unit,
    onAddSmsTemplate: (String) -> Unit,
    onDeleteSmsTemplate: (String) -> Unit,
    onClearEvents: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onBack: () -> Unit,
    autoCallAnswerEnabled: Boolean = false,
    allowedAutoContacts: Set<String> = emptySet(),
    callAudioProbeStatus: String = "untested",
    callAudioProbeNote: String = "",
    onKillAllAuto: () -> Unit = {},
    onToggleAutoCallAnswer: (Boolean) -> Unit = {},
    onAddAllowedContact: (String) -> Unit = {},
    onRemoveAllowedContact: (String) -> Unit = {},
    onSaveProbeResult: (String, String) -> Unit = { _, _ -> }
) {
    BackHandler(onBack = onBack)
    val palette = LocalJarvisPalette.current
    val fmt = remember { SimpleDateFormat("HH:mm · dd MMM", Locale.getDefault()) }

    var busyMsgDraft by remember(busyCallMessage) { mutableStateOf(busyCallMessage) }
    var replyTplDraft by remember(autoReplyTemplate) { mutableStateOf(autoReplyTemplate) }
    var excludedDraft by remember(excludedContacts) { mutableStateOf(excludedContacts) }
    var newTemplateDraft by remember { mutableStateOf("") }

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
            Text(copy.cardAutomation, style = MaterialTheme.typography.titleLarge, color = palette.foreground)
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

        if (!notificationsEnabled) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.card)
                    .border(1.dp, palette.warningAccent, RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenNotificationAccess)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (copy.isBn) "অটো রিপ্লাই ও কল হ্যান্ডলারের জন্য নোটিফিকেশন অ্যাক্সেস চালু করুন"
                    else "Enable Notification Access for auto-reply & busy calls",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.foreground,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text(
                    text = copy.setup,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.warningAccent
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        AutoCallSafetySection(
            copy = copy,
            anyAutoActive = busyMode || autoReplyEnabled || autoCallAnswerEnabled || keepReplyingContacts.isNotEmpty(),
            autoCallAnswerEnabled = autoCallAnswerEnabled,
            allowedContacts = allowedAutoContacts,
            probeStatus = callAudioProbeStatus,
            probeNote = callAudioProbeNote,
            onKillAllAuto = onKillAllAuto,
            onToggleAutoCallAnswer = onToggleAutoCallAnswer,
            onAddAllowedContact = onAddAllowedContact,
            onRemoveAllowedContact = onRemoveAllowedContact,
            onSaveProbeResult = onSaveProbeResult
        )

        // Time-Window Schedules (e.g. 08:00 – 13:00 auto-handle calls & messages)
        ScheduleSectionCard(
            copy = copy,
            schedules = schedules,
            onAddSchedule = onAddSchedule,
            onToggleSchedule = onToggleSchedule,
            onDeleteSchedule = onDeleteSchedule
        )

        Spacer(modifier = Modifier.height(16.dp))

        ProAutomationExtras(
            copy = copy,
            floatingOrbEnabled = floatingOrbEnabled,
            overlayPermissionGranted = overlayPermissionGranted,
            vipContacts = vipContacts,
            allowRepeatCalls = allowRepeatCalls,
            announceNotifications = announceNotifications,
            events = events,
            keepReplyingContacts = keepReplyingContacts,
            keepReplyingNote = keepReplyingNote,
            onAddKeepReplying = onAddKeepReplying,
            onRemoveKeepReplying = onRemoveKeepReplying,
            onToggleFloatingOrb = onToggleFloatingOrb,
            onSaveVipContacts = onSaveVipContacts,
            onToggleRepeatCalls = onToggleRepeatCalls,
            onToggleAnnounce = onToggleAnnounce
        )

        // Section 1: Busy Mode (Phone, imo, WhatsApp calls)
        SectionCard(
            icon = Icons.Rounded.CallEnd,
            title = if (copy.isBn) "ব্যস্ত মোড ও কল হ্যান্ডলার" else "busy mode & call handler",
            accent = if (busyMode) palette.warningAccent else palette.foreground,
            trailing = {
                Switch(
                    checked = busyMode,
                    onCheckedChange = onToggleBusyMode,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.background,
                        checkedTrackColor = palette.warningAccent,
                        uncheckedThumbColor = palette.secondary,
                        uncheckedTrackColor = palette.surface
                    ),
                    modifier = Modifier.testTag("busy_mode_switch")
                )
            }
        ) {
            Text(
                text = if (copy.isBn) "Phone, imo ও WhatsApp-এ কল এলে কী করবে:" else "When Phone, imo, or WhatsApp calls arrive:",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectChip(
                    label = if (copy.isBn) "কাটুন + মেসেজ" else "decline + reply",
                    selected = busyCallAction == AutoReplyEngine.CALL_ACTION_DECLINE_REPLY
                ) { onSetBusyCallAction(AutoReplyEngine.CALL_ACTION_DECLINE_REPLY) }

                SelectChip(
                    label = if (copy.isBn) "শুধু মেসেজ" else "reply only",
                    selected = busyCallAction == AutoReplyEngine.CALL_ACTION_NOTIFY_REPLY
                ) { onSetBusyCallAction(AutoReplyEngine.CALL_ACTION_NOTIFY_REPLY) }

                SelectChip(
                    label = if (copy.isBn) "অ্যান্সার + স্পিকার ভয়েস" else "answer + speaker tts",
                    selected = busyCallAction == AutoReplyEngine.CALL_ACTION_ANSWER_SPEAKER_TTS
                ) { onSetBusyCallAction(AutoReplyEngine.CALL_ACTION_ANSWER_SPEAKER_TTS) }
            }

            if (busyCallAction == AutoReplyEngine.CALL_ACTION_ANSWER_SPEAKER_TTS) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (copy.isBn) {
                        "নোট: Android-এর নিয়ম অনুযায়ী imo বা ফোনের কলে সরাসরি ভয়েস ইনজেক্ট করা যায় না। তাই জারভিস কল রিসিভ করে স্পিকার অন করে ভয়েস বার্তাটি জোরে বলবে (মাইকের মাধ্যমে কলার শুনতে পাবে)।"
                    } else {
                        "Note: Android blocks direct uplink audio injection into VoIP/cellular calls. Jarvis answers on speakerphone and speaks the busy message aloud so the caller hears it through the mic."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.warningAccent
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            EditableField(
                label = if (copy.isBn) "ব্যস্ত থাকার মেসেজ / ভয়েস কথা" else "busy message / spoken text",
                value = busyMsgDraft,
                onChange = { busyMsgDraft = it },
                onSave = { onSaveBusyCallMessage(busyMsgDraft) },
                saveText = copy.save
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Section 2: Smart Auto-Reply (WhatsApp, Messenger, Telegram, imo, SMS)
        SectionCard(
            icon = Icons.AutoMirrored.Rounded.Reply,
            title = if (copy.isBn) "স্মার্ট অটো-রিপ্লাই (WhatsApp/Chat)" else "smart auto-reply",
            accent = if (autoReplyEnabled) palette.activeAccent else palette.foreground,
            trailing = {
                Switch(
                    checked = autoReplyEnabled,
                    onCheckedChange = onToggleAutoReply,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.background,
                        checkedTrackColor = palette.activeAccent,
                        uncheckedThumbColor = palette.secondary,
                        uncheckedTrackColor = palette.surface
                    ),
                    modifier = Modifier.testTag("auto_reply_switch")
                )
            }
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectChip(
                    label = if (copy.isBn) "AI স্মার্ট রিপ্লাই" else "ai smart reply",
                    selected = autoReplyAiMode
                ) { onToggleAiMode(true) }
                SelectChip(
                    label = if (copy.isBn) "নির্দিষ্ট টেমপ্লেট" else "fixed template",
                    selected = !autoReplyAiMode
                ) { onToggleAiMode(false) }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (copy.isBn) "কোন অ্যাপে কাজ করবে (প্রতি প্রেরকে মিনিটে ১টি রিপ্লাই):" else "Active apps (max 1 reply/min per sender):",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.secondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AutoReplyEngine.SUPPORTED_APPS.forEach { app ->
                    SelectChip(
                        label = if (copy.isBn) app.labelBn else app.labelEn,
                        selected = app.packageName in selectedApps
                    ) { onToggleApp(app.packageName) }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleSkipGroups(!skipGroupChats) }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (copy.isBn) "গ্রুপ চ্যাট এড়িয়ে চলুন" else "skip group chats",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.foreground
                )
                Switch(
                    checked = skipGroupChats,
                    onCheckedChange = onToggleSkipGroups,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.background,
                        checkedTrackColor = palette.activeAccent,
                        uncheckedThumbColor = palette.secondary,
                        uncheckedTrackColor = palette.surface
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            EditableField(
                label = if (copy.isBn) "ফলব্যাক রিপ্লাই টেমপ্লেট" else "fallback reply template",
                value = replyTplDraft,
                onChange = { replyTplDraft = it },
                onSave = { onSaveReplyTemplate(replyTplDraft) },
                saveText = copy.save
            )

            Spacer(modifier = Modifier.height(10.dp))
            EditableField(
                label = if (copy.isBn) "বাদ দেওয়া কন্টাক্ট (কমা দিয়ে নাম)" else "excluded contacts (comma-separated)",
                value = excludedDraft,
                onChange = { excludedDraft = it },
                onSave = { onSaveExcludedContacts(excludedDraft) },
                saveText = copy.save
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Section 3: Quick Call / SMS Reply Templates
        SectionCard(
            icon = Icons.Rounded.Message,
            title = if (copy.isBn) "কুইক কল ও SMS টেমপ্লেট" else "quick call & sms templates",
            accent = palette.foreground,
            trailing = {}
        ) {
            smsTemplates.forEach { tpl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tpl,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.foreground,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onDeleteSmsTemplate(tpl) }
                            .padding(8.dp),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.divider, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (newTemplateDraft.isEmpty()) {
                        Text(
                            if (copy.isBn) "নতুন টেমপ্লেট লিখুন..." else "new template...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.secondary
                        )
                    }
                    BasicTextField(
                        value = newTemplateDraft,
                        onValueChange = { newTemplateDraft = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.foreground),
                        cursorBrush = SolidColor(palette.foreground),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    text = copy.add,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.activeAccent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            if (newTemplateDraft.isNotBlank()) {
                                onAddSmsTemplate(newTemplateDraft)
                                newTemplateDraft = ""
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Section 4: Recent Auto-Reply / Busy Log
        SectionCard(
            icon = Icons.Rounded.AutoMode,
            title = if (copy.isBn) "সাম্প্রতিক অটো-অ্যাকশন" else "recent automation log",
            accent = palette.foreground,
            trailing = {
                if (events.isNotEmpty()) {
                    Text(
                        text = copy.clear,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onClearEvents)
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    )
                }
            }
        ) {
            if (events.isEmpty()) {
                Text(
                    text = if (copy.isBn) "এখনও কোনো অটো রিপ্লাই বা ব্যস্ত কল হ্যান্ডল করা হয়নি।"
                    else "No automatic replies or busy-call actions yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.secondary
                )
            } else {
                events.take(12).forEach { e ->
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${e.appLabel} · ${e.sender}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.activeAccent
                            )
                            Text(
                                text = fmt.format(Date(e.timestampMs)),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.secondary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${e.action}: ${e.sentText}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.foreground
                        )
                    }
                    HorizontalDivider(color = palette.divider)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Spacer(modifier = Modifier.navigationBarsPadding())
    }
}

@Composable
internal fun SectionCard(
    icon: ImageVector,
    title: String,
    accent: androidx.compose.ui.graphics.Color,
    trailing: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    val palette = LocalJarvisPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.card)
            .border(1.dp, palette.divider, RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.foreground)
            }
            trailing()
        }
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

@Composable
internal fun SelectChip(label: String, selected: Boolean, onClick: () -> Unit) {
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

@Composable
private fun EditableField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    onSave: () -> Unit,
    saveText: String
) {
    val palette = LocalJarvisPalette.current
    Text(label, style = MaterialTheme.typography.labelSmall, color = palette.secondary)
    Spacer(modifier = Modifier.height(6.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surface)
                .border(1.dp, palette.divider, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.foreground),
                cursorBrush = SolidColor(palette.foreground),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text(
            text = saveText,
            style = MaterialTheme.typography.labelMedium,
            color = palette.activeAccent,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable(onClick = onSave)
                .padding(horizontal = 8.dp, vertical = 10.dp)
        )
    }
}
