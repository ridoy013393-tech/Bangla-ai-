package com.jarvis.assistant.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.jarvis.assistant.data.OrbState
import com.jarvis.assistant.ui.orb.JarvisOrb
import com.jarvis.assistant.ui.theme.LocalJarvisPalette

/**
 * Minimalist monochrome Home Screen containing ONLY:
 * 1) Centered 3D Fibonacci orb (tappable to start/stop)
 * 2) One small monospace status line under it
 * 3) Plain text link "settings" top-right (no gear icon)
 * 4) Hidden debug row toggled by long-pressing the status line
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    orbState: OrbState,
    audioLevel: Float,
    hasApiKey: Boolean,
    transientError: String?,
    onOrbClick: () -> Unit,
    onOpenSettings: () -> Unit,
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

    val statusText = when {
        !transientError.isNullOrBlank() -> transientError
        !hasApiKey -> stringResource(R.string.status_missing_key)
        else -> effectiveState.label
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        // Plain text link "settings" top-right (word only, no gear icon)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .minimumInteractiveComponentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpenSettings
                )
                .padding(horizontal = 8.dp, vertical = 12.dp)
                .testTag("settings_link"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.settings_label),
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary
            )
        }

        // Centered orb + monospace status line
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            JarvisOrb(
                state = effectiveState,
                audioLevel = effectiveAudio,
                pulseEnabled = if (debugVisible) debugPulse else true,
                contentDescriptionText = stringResource(R.string.cd_jarvis_orb),
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .aspectRatio(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOrbClick
                    )
                    .testTag("jarvis_orb")
            )

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = if (!transientError.isNullOrBlank()) palette.foreground else palette.secondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (!hasApiKey) onOpenSettings() },
                        onLongClick = { debugVisible = !debugVisible }
                    )
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .testTag("status_line")
            )
        }

        // Hidden debug row toggled by long-pressing the status line
        if (debugVisible) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .padding(bottom = 12.dp)
                    .testTag("debug_panel")
            ) {
                HorizontalDivider(thickness = 1.dp, color = palette.divider)
                Spacer(modifier = Modifier.height(12.dp))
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
                                .padding(horizontal = 6.dp, vertical = 10.dp)
                        )
                    }
                    Text(
                        text = if (debugPulse) "pulse:on" else "pulse:off",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (debugPulse) palette.foreground else palette.secondary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { debugPulse = !debugPulse }
                            .padding(horizontal = 6.dp, vertical = 10.dp)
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

        // One-time monochrome battery optimization prompt
        if (showBatteryPrompt) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background.copy(alpha = 0.94f))
                    .clickable(enabled = true) {},
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .padding(horizontal = 8.dp)
                ) {
                    HorizontalDivider(thickness = 1.dp, color = palette.divider)
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = stringResource(R.string.battery_prompt_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.foreground
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.battery_prompt_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.secondary
                    )
                    Spacer(modifier = Modifier.height(28.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                        Text(
                            text = stringResource(R.string.action_allow),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.foreground,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onAllowBattery)
                                .padding(vertical = 12.dp)
                                .testTag("battery_allow_button")
                        )
                        Text(
                            text = stringResource(R.string.action_skip),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.secondary,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onSkipBattery)
                                .padding(vertical = 12.dp)
                                .testTag("battery_skip_button")
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider(thickness = 1.dp, color = palette.divider)
                }
            }
        }
    }
}
