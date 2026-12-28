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
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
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
    onToggleFloatingOrb: (Boolean) -> Unit,
    onSaveVipContacts: (String) -> Unit,
    onToggleRepeatCalls: (Boolean) -> Unit,
    onToggleAnnounce: (Boolean) -> Unit
) {
    val palette = LocalJarvisPalette.current
    var vipDraft by remember(vipContacts) { mutableStateOf(vipContacts) }

    val cutoff8h = System.currentTimeMillis() - 8 * 3600_000L
    val last8h = events.filter { it.timestampMs >= cutoff8h }
    val calls8h = last8h.count { it.action.startsWith("busy_") }
    val replies8h = last8h.count { !it.action.startsWith("busy_") }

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
