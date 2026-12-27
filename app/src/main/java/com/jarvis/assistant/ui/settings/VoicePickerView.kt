package com.jarvis.assistant.ui.settings

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.jarvis.assistant.data.JarvisVoices
import com.jarvis.assistant.ui.theme.LocalJarvisPalette

@Composable
fun VoicePickerView(
    selectedVoice: String,
    onSelectVoice: (String) -> Unit,
    onPreviewVoice: (String, (String?) -> Unit) -> Unit,
    onStopPreview: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler {
        onStopPreview()
        onBack()
    }
    DisposableEffect(Unit) {
        onDispose { onStopPreview() }
    }

    val palette = LocalJarvisPalette.current
    val hairline = with(LocalDensity.current) { 1.toDp() }
    var previewStatus by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .widthIn(max = 560.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.row_voice),
                style = MaterialTheme.typography.labelMedium,
                color = palette.foreground
            )
            Text(
                text = stringResource(R.string.action_back),
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable {
                        onStopPreview()
                        onBack()
                    }
                    .padding(horizontal = 8.dp, vertical = 12.dp)
                    .testTag("voice_back")
            )
        }

        if (!previewStatus.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = previewStatus!!.lowercase(),
                style = MaterialTheme.typography.labelSmall,
                color = palette.secondary
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        JarvisVoices.ALL.forEach { voice ->
            val isSelected = voice.name.equals(selectedVoice, ignoreCase = true)
            HorizontalDivider(thickness = hairline, color = palette.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectVoice(voice.name) }
                    .padding(vertical = 18.dp)
                    .testTag("voice_row_${voice.name.lowercase()}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isSelected) "> ${voice.name.lowercase()}" else voice.name.lowercase(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isSelected) palette.foreground else palette.secondary
                )

                Text(
                    text = stringResource(R.string.action_play),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.foreground,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            onSelectVoice(voice.name)
                            onPreviewVoice(voice.name) { status ->
                                previewStatus = status
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 12.dp)
                        .testTag("voice_play_${voice.name.lowercase()}")
                )
            }
        }
        HorizontalDivider(thickness = hairline, color = palette.divider)
    }
}
