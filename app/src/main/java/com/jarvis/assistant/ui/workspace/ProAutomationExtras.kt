package com.jarvis.assistant.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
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
import com.jarvis.assistant.data.JarvisAutomationEvent
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.ui.theme.LocalJarvisPalette

@Composable
internal fun ProAutomationExtras(
    copy: JarvisCopy,
    floatingOrbEnabled: Boolean,
    overlayPermissionGranted: Boolean,
    vipContacts: String,
    allowRepeatCalls: Boolean,
    announceNotifications: Boolean,
    events: List<JarvisAutomationEvent>,
    keepReplyingContacts: Set<String>,
    keepReplyingNote: String,
    onAddKeepReplying: (String, String?) -> Unit,
    onRemoveKeepReplying: (String) -> Unit,
    onToggleFloatingOrb: (Boolean) -> Unit,
    onSaveVipContacts: (String) -> Unit,
    onToggleRepeatCalls: (Boolean) -> Unit,
    onToggleAnnounce: (Boolean) -> Unit
) {
    val palette = LocalJarvisPalette.current
    var vipDraft by remember(vipContacts) { mutableStateOf(vipContacts) }
    var chatNameDraft by remember { mutableStateOf("") }
    var chatNoteDraft by remember(keepReplyingNote) { mutableStateOf(keepReplyingNote) }

    val cutoff8h = System.currentTimeMillis() - 8 * 3600_000L
    val last8h = events.filter { it.timestampMs >= cutoff8h }
    val calls8h = last8h.count { it.action.startsWith("busy_") }
    val replies8h = last8h.count { !it.action.startsWith("busy_") }

    // Continuous Per-Contact AI Auto-Reply Card
    SectionCard(
        icon = Icons.Rounded.Forum,
        title = if (copy.isBn) "যাদের সাথে রিপ্লাই চলছে" else "continuous chat replies",
        accent = if (keepReplyingContacts.isNotEmpty()) palette.activeAccent else palette.foreground,
        trailing = {}
    ) {
        Text(
            text = if (copy.isBn) {
                "যেকোনো কন্টাক্টের নাম লিখুন বা ভয়েসে বলুন: \"রাহুলকে রিপ্লাই দিতে থাকো\" — জারভিস নিজে থেকে কথোপকথন চালিয়ে যাবে।"
            } else {
                "Add a contact name or say: \"Keep replying to Rahul\" — Jarvis will reply naturally across messages."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.divider, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (chatNameDraft.isEmpty()) {
                    Text(if (copy.isBn) "কন্টাক্টের নাম..." else "Contact name...", style = MaterialTheme.typography.bodyMedium, color = palette.secondary)
                }
                BasicTextField(
                    value = chatNameDraft,
                    onValueChange = { chatNameDraft = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.foreground),
                    cursorBrush = SolidColor(palette.foreground),
                    modifier = Modifier.fillMaxWidth().testTag("keep_reply_name_input")
                )
            }
            Text(
                text = if (copy.isBn) "চালু" else "start",
                style = MaterialTheme.typography.labelMedium,
                color = palette.activeAccent,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable {
                        if (chatNameDraft.isNotBlank()) {
                            onAddKeepReplying(chatNameDraft.trim(), chatNoteDraft.trim().ifBlank { null })
                            chatNameDraft = ""
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .testTag("keep_reply_add_button")
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surface)
                .border(1.dp, palette.divider, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            if (chatNoteDraft.isEmpty()) {
                Text(
                    if (copy.isBn) "নির্দেশনা (ঐচ্ছিক): যেমন বন্ধুদের মতো নরমাল কথা বলো" else "Instruction (optional): e.g. be friendly, tell them I'm out",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondary
                )
            }
            BasicTextField(
                value = chatNoteDraft,
                onValueChange = { chatNoteDraft = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.foreground),
                cursorBrush = SolidColor(palette.foreground),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (keepReplyingContacts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            keepReplyingContacts.forEach { name ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.activeAccent.copy(alpha = 0.10f))
                        .border(1.dp, palette.activeAccent.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(name, style = MaterialTheme.typography.bodyMedium, color = palette.activeAccent, modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onRemoveKeepReplying(name) }
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = if (copy.isBn) "বন্ধ করুন" else "Stop",
                            tint = palette.warningAccent
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Floating Orb Bubble Card
    SectionCard(
        icon = Icons.Rounded.BubbleChart,
        title = if (copy.isBn) "ফ্লোটিং অর্ব বাবল" else "floating orb bubble",
        accent = if (floatingOrbEnabled) palette.activeAccent else palette.foreground,
        trailing = {
            Switch(
                checked = floatingOrbEnabled && overlayPermissionGranted,
                onCheckedChange = onToggleFloatingOrb,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.background,
                    checkedTrackColor = palette.activeAccent,
                    uncheckedThumbColor = palette.secondary,
                    uncheckedTrackColor = palette.surface
                ),
                modifier = Modifier.testTag("floating_orb_switch")
            )
        }
    ) {
        Text(
            text = if (copy.isBn) {
                if (overlayPermissionGranted) "যেকোনো অ্যাপের ওপর ছোট জারভিস বাবল থাকবে — ট্যাপ করে কথা বলুন, চেপে ধরে সরান।"
                else "চালু করলে 'Display over other apps' পারমিশন চাইবে।"
            } else {
                if (overlayPermissionGranted) "Shows a draggable mini Jarvis orb over any app — tap to talk, long-press to hide."
                else "Enabling opens 'Display over other apps' permission settings."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondary
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    // VIP & Emergency Double-Call Bypass
    SectionCard(
        icon = Icons.Rounded.Shield,
        title = if (copy.isBn) "VIP ও জরুরি কল বাইপাস" else "vip & emergency bypass",
        accent = palette.warningAccent,
        trailing = {}
    ) {
        Text(
            text = if (copy.isBn) {
                "গত ৮ ঘণ্টায় জারভিস: $calls8h টি কল ও $replies8h টি মেসেজ হ্যান্ডল করেছে।"
            } else {
                "Last 8h digest: $calls8h calls & $replies8h messages handled."
            },
            style = MaterialTheme.typography.labelSmall,
            color = palette.activeAccent
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (copy.isBn) "VIP কন্টাক্ট (ব্যস্ত মোডেও রিং বাজবে, কমা দিয়ে নাম)" else "VIP contacts (always ring, comma-separated)",
            style = MaterialTheme.typography.labelSmall,
            color = palette.secondary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.divider, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (vipDraft.isEmpty()) {
                    Text(if (copy.isBn) "যেমন: মা, বাবা, বস" else "e.g. Mom, Dad, Boss", style = MaterialTheme.typography.bodyMedium, color = palette.secondary)
                }
                BasicTextField(
                    value = vipDraft,
                    onValueChange = { vipDraft = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.foreground),
                    cursorBrush = SolidColor(palette.foreground),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = copy.save,
                style = MaterialTheme.typography.labelMedium,
                color = palette.activeAccent,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onSaveVipContacts(vipDraft) }
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleRepeatCalls(!allowRepeatCalls) }
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (copy.isBn) "৩ মিনিটে ২ বার কল করলে রিং বাজবে" else "Ring on repeat call within 3 min",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.foreground,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = allowRepeatCalls,
                onCheckedChange = onToggleRepeatCalls,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.background,
                    checkedTrackColor = palette.activeAccent,
                    uncheckedThumbColor = palette.secondary,
                    uncheckedTrackColor = palette.surface
                )
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Voice Caller & Message Announcer
    SectionCard(
        icon = Icons.Rounded.RecordVoiceOver,
        title = if (copy.isBn) "ভয়েস কলার ও মেসেজ অ্যানাউন্সার" else "voice caller announcer",
        accent = if (announceNotifications) palette.activeAccent else palette.foreground,
        trailing = {
            Switch(
                checked = announceNotifications,
                onCheckedChange = onToggleAnnounce,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.background,
                    checkedTrackColor = palette.activeAccent,
                    uncheckedThumbColor = palette.secondary,
                    uncheckedTrackColor = palette.surface
                ),
                modifier = Modifier.testTag("announcer_switch")
            )
        }
    ) {
        Text(
            text = if (copy.isBn) "চালু থাকলে কল বা মেসেজ এলে জারভিস জোরে নাম ও সংক্ষিপ্ত বার্তা পড়ে শোনাবে (ড্রাইভিং/হেডফোনের জন্য দারুণ)।"
            else "Speaks incoming caller names and brief message previews aloud (ideal for driving or headsets).",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondary
        )
    }

    Spacer(modifier = Modifier.height(16.dp))
}
