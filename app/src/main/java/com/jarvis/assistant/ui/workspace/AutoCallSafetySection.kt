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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PhoneCallback
import androidx.compose.material.icons.rounded.PowerSettingsNew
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.automation.CallAudioProbe
import com.jarvis.assistant.data.JarvisCopy
import com.jarvis.assistant.ui.theme.LocalJarvisPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AutoCallSafetySection(
    copy: JarvisCopy,
    anyAutoActive: Boolean,
    autoCallAnswerEnabled: Boolean,
    allowedContacts: Set<String>,
    probeStatus: String,
    probeNote: String,
    onKillAllAuto: () -> Unit,
    onToggleAutoCallAnswer: (Boolean) -> Unit,
    onAddAllowedContact: (String) -> Unit,
    onRemoveAllowedContact: (String) -> Unit,
    onSaveProbeResult: (String, String) -> Unit
) {
    val palette = LocalJarvisPalette.current
    val context = LocalContext.current
    var contactDraft by remember { mutableStateOf("") }
    var probeBusy by remember { mutableStateOf(false) }

    // One-Tap Kill Switch Banner
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (anyAutoActive) palette.warningAccent.copy(alpha = 0.16f)
                else palette.card
            )
            .border(
                1.dp,
                if (anyAutoActive) palette.warningAccent else palette.divider,
                RoundedCornerShape(16.dp)
            )
            .clickable(enabled = anyAutoActive, onClick = onKillAllAuto)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("kill_all_auto_button"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = null,
                tint = if (anyAutoActive) palette.warningAccent else palette.secondary,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = if (copy.isBn) "এক ট্যাপে সব অটো বন্ধ করুন" else "One-tap stop all automation",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (anyAutoActive) palette.warningAccent else palette.secondary
                )
                Text(
                    text = if (anyAutoActive) {
                        if (copy.isBn) "চালু আছে — ট্যাপ করলে সাথে সাথে বন্ধ হবে" else "Active — tap to disable immediately"
                    } else {
                        if (copy.isBn) "সব অটো কল ও অটো রিপ্লাই এখন বন্ধ (ডিফল্ট)" else "All auto-call & auto-reply are OFF (default)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondary
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Strict Selected Contacts Allowlist Card
    SectionCard(
        icon = Icons.Rounded.People,
        title = if (copy.isBn) "বাছাই করা কন্টাক্ট (শুধু এদের জন্য)" else "selected contacts allowlist",
        accent = if (allowedContacts.isNotEmpty()) palette.activeAccent else palette.warningAccent,
        trailing = {}
    ) {
        Text(
            text = if (copy.isBn) {
                "লিস্ট খালি থাকলে কারো কল বা মেসেজে অটো কাজ করবে না। গ্রুপ চ্যাটে কখনো রিপ্লাই দেবে না।"
            } else {
                "When empty, automation runs for NO ONE. Group chats are always skipped."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (allowedContacts.isEmpty()) palette.warningAccent else palette.secondary
        )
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
                if (contactDraft.isEmpty()) {
                    Text(
                        if (copy.isBn) "নাম বা ফোন নম্বর..." else "Name or phone number...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondary
                    )
                }
                BasicTextField(
                    value = contactDraft,
                    onValueChange = { contactDraft = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.foreground),
                    cursorBrush = SolidColor(palette.foreground),
                    modifier = Modifier.fillMaxWidth().testTag("allowlist_contact_input")
                )
            }
            Text(
                text = copy.add,
                style = MaterialTheme.typography.labelMedium,
                color = palette.activeAccent,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable {
                        if (contactDraft.isNotBlank()) {
                            onAddAllowedContact(contactDraft.trim())
                            contactDraft = ""
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .testTag("allowlist_add_button")
            )
        }
        if (allowedContacts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                allowedContacts.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.activeAccent.copy(alpha = 0.12f))
                            .border(1.dp, palette.activeAccent.copy(alpha = 0.4f), RoundedCornerShape(50))
                            .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(entry, style = MaterialTheme.typography.labelSmall, color = palette.foreground)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onRemoveAllowedContact(entry) }
                                .padding(6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = copy.delete,
                                tint = palette.warningAccent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // 5s Auto-Call Answer + Honest Call Audio Capability Probe
    SectionCard(
        icon = Icons.Rounded.PhoneCallback,
        title = if (copy.isBn) "অটো কল (৫ সেকেন্ড পর রিসিভ)" else "auto-call answer (5s delay)",
        accent = if (autoCallAnswerEnabled) palette.activeAccent else palette.foreground,
        trailing = {
            Switch(
                checked = autoCallAnswerEnabled,
                onCheckedChange = onToggleAutoCallAnswer,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.background,
                    checkedTrackColor = palette.activeAccent,
                    uncheckedThumbColor = palette.secondary,
                    uncheckedTrackColor = palette.surface
                ),
                modifier = Modifier.testTag("auto_call_answer_switch")
            )
        }
    ) {
        val statusLabel = when (probeStatus) {
            CallAudioProbe.STATUS_SUPPORTED -> if (copy.isBn) "নিশ্চিত: অডিও কাজ করে (৫ সেকেন্ডে রিসিভ + স্পিকার TTS)" else "Verified: audio works (5s answer + speaker TTS)"
            CallAudioProbe.STATUS_UNSUPPORTED -> if (copy.isBn) "অডিও পাওয়া যায়নি — কল কেটে SMS পাঠানো হবে" else "Unsupported — declines call & sends SMS"
            else -> if (copy.isBn) "এখনও পরীক্ষা হয়নি — রিসিভ না করে কল কেটে SMS পাঠানো হবে" else "Untested — declines call & sends SMS instead of faking"
        }
        val statusColor = when (probeStatus) {
            CallAudioProbe.STATUS_SUPPORTED -> palette.activeAccent
            else -> palette.warningAccent
        }

        Text(statusLabel, style = MaterialTheme.typography.labelMedium, color = statusColor)
        if (probeNote.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(probeNote, style = MaterialTheme.typography.labelSmall, color = palette.secondary)
        }
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surface)
                .border(1.dp, palette.activeAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .clickable(enabled = !probeBusy) {
                    probeBusy = true
                    CallAudioProbe.runCheck(context) { res ->
                        probeBusy = false
                        val nextStatus = if (probeStatus == CallAudioProbe.STATUS_SUPPORTED) {
                            CallAudioProbe.STATUS_SUPPORTED
                        } else {
                            CallAudioProbe.STATUS_UNTESTED
                        }
                        onSaveProbeResult(nextStatus, if (copy.isBn) res.summaryBn else res.summaryEn)
                    }
                }
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("call_audio_probe_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = palette.activeAccent, modifier = Modifier.size(18.dp))
            Text(
                text = if (probeBusy) (if (copy.isBn) "পরীক্ষা হচ্ছে..." else "Checking...")
                else (if (copy.isBn) "ফোনের কল-অডিও ও পারমিশন পরীক্ষা করুন" else "Check phone call-audio & permissions"),
                style = MaterialTheme.typography.labelMedium,
                color = palette.foreground
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SelectChip(
                label = if (copy.isBn) "কলার শুনেছে (চালু রাখো)" else "Caller heard TTS",
                selected = probeStatus == CallAudioProbe.STATUS_SUPPORTED
            ) {
                onSaveProbeResult(
                    CallAudioProbe.STATUS_SUPPORTED,
                    if (copy.isBn) "আসল কলে নিশ্চিত করা হয়েছে। ৫ সেকেন্ড পর রিসিভ করে স্পিকারে বলবে।"
                    else "Confirmed on real call. Answers in 5s and speaks on speakerphone."
                )
            }
            SelectChip(
                label = if (copy.isBn) "শোনেনি (কল কেটে SMS)" else "Not heard (Decline + SMS)",
                selected = probeStatus == CallAudioProbe.STATUS_UNSUPPORTED
            ) {
                onSaveProbeResult(
                    CallAudioProbe.STATUS_UNSUPPORTED,
                    if (copy.isBn) "কল-অডিও পাওয়া যায়নি। তাই রিসিভ না করে কল কেটে SMS পাঠানো হবে।"
                    else "Audio not heard. Calls will be declined with SMS fallback."
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
}
