package com.jarvis.assistant.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.jarvis.assistant.service.JarvisAccessibilityService
import com.jarvis.assistant.ui.theme.LocalJarvisPalette

private enum class SettingsRoute {
    MAIN, API_KEY, VOICE, ACCESSIBILITY
}

/**
 * Full-screen monochrome settings with EXACTLY five rows separated by 1 px hairline dividers.
 */
@Composable
fun SettingsScreen(
    maskedApiKey: String,
    voiceName: String,
    wakeWordEnabled: Boolean,
    darkTheme: Boolean,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onSelectVoice: (String) -> Unit,
    onPreviewVoice: (String, (String?) -> Unit) -> Unit,
    onStopPreview: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    var route by remember { mutableStateOf(SettingsRoute.MAIN) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var accessibilityEnabled by remember {
        mutableStateOf(JarvisAccessibilityService.isEnabled(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = JarvisAccessibilityService.isEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AnimatedContent(
        targetState = route,
        transitionSpec = {
            fadeIn(tween(220)) togetherWith fadeOut(tween(180))
        },
        label = "settings_route"
    ) { current ->
        when (current) {
            SettingsRoute.API_KEY -> ApiKeyView(
                initialMasked = maskedApiKey,
                voiceName = voiceName,
                onSave = onSaveApiKey,
                onClear = onClearApiKey,
                onBack = { route = SettingsRoute.MAIN }
            )

            SettingsRoute.VOICE -> VoicePickerView(
                selectedVoice = voiceName,
                onSelectVoice = onSelectVoice,
                onPreviewVoice = onPreviewVoice,
                onStopPreview = onStopPreview,
                onBack = { route = SettingsRoute.MAIN }
            )

            SettingsRoute.ACCESSIBILITY -> AccessibilityExplainerView(
                onBack = { route = SettingsRoute.MAIN }
            )

            SettingsRoute.MAIN -> {
                BackHandler(onBack = onClose)
                SettingsMainRows(
                    maskedApiKey = maskedApiKey,
                    voiceName = voiceName,
                    wakeWordEnabled = wakeWordEnabled,
                    darkTheme = darkTheme,
                    accessibilityEnabled = accessibilityEnabled,
                    onOpenApiKey = { route = SettingsRoute.API_KEY },
                    onOpenVoice = { route = SettingsRoute.VOICE },
                    onToggleWakeWord = onToggleWakeWord,
                    onToggleTheme = onToggleTheme,
                    onClickPhoneControl = {
                        if (accessibilityEnabled) {
                            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } else {
                            route = SettingsRoute.ACCESSIBILITY
                        }
                    },
                    onClose = onClose
                )
            }
        }
    }
}

@Composable
private fun SettingsMainRows(
    maskedApiKey: String,
    voiceName: String,
    wakeWordEnabled: Boolean,
    darkTheme: Boolean,
    accessibilityEnabled: Boolean,
    onOpenApiKey: () -> Unit,
    onOpenVoice: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onClickPhoneControl: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalJarvisPalette.current
    val hairline = with(LocalDensity.current) { 1.toDp() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .widthIn(max = 560.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.settings_label),
                style = MaterialTheme.typography.labelMedium,
                color = palette.foreground
            )
            Text(
                text = stringResource(R.string.action_back),
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onClose)
                    .padding(horizontal = 8.dp, vertical = 12.dp)
                    .testTag("settings_back")
            )
        }

        Spacer(modifier = Modifier.height(40.dp))

        // Row 1 - api key
        HorizontalDivider(thickness = hairline, color = palette.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenApiKey)
                .padding(vertical = 22.dp)
                .testTag("row_api_key"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.row_api_key),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.foreground
            )
            Text(
                text = maskedApiKey,
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary
            )
        }

        // Row 2 - voice
        HorizontalDivider(thickness = hairline, color = palette.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenVoice)
                .padding(vertical = 22.dp)
                .testTag("row_voice"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.row_voice),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.foreground
            )
            Text(
                text = voiceName.lowercase(),
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary
            )
        }

        // Row 3 - wake word
        HorizontalDivider(thickness = hairline, color = palette.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleWakeWord(!wakeWordEnabled) }
                .padding(vertical = 14.dp)
                .testTag("row_wake_word"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.row_wake_word),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.foreground
            )
            Switch(
                checked = wakeWordEnabled,
                onCheckedChange = onToggleWakeWord,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.background,
                    checkedTrackColor = palette.foreground,
                    checkedBorderColor = palette.foreground,
                    uncheckedThumbColor = palette.secondary,
                    uncheckedTrackColor = palette.background,
                    uncheckedBorderColor = palette.divider
                ),
                modifier = Modifier.testTag("wake_word_switch")
            )
        }

        // Row 4 - theme
        HorizontalDivider(thickness = hairline, color = palette.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleTheme(!darkTheme) }
                .padding(vertical = 22.dp)
                .testTag("row_theme"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.row_theme),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.foreground
            )
            Text(
                text = if (darkTheme) stringResource(R.string.theme_black) else stringResource(R.string.theme_white),
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary
            )
        }

        // Row 5 - phone control
        HorizontalDivider(thickness = hairline, color = palette.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClickPhoneControl)
                .padding(vertical = 22.dp)
                .testTag("row_phone_control"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.row_phone_control),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.foreground
            )
            Text(
                text = if (accessibilityEnabled) stringResource(R.string.state_on) else stringResource(R.string.state_off),
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary
            )
        }
        HorizontalDivider(thickness = hairline, color = palette.divider)
    }
}
