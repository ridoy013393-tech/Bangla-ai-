package com.jarvis.assistant.ui.settings

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.jarvis.assistant.live.GeminiLiveClient
import com.jarvis.assistant.ui.theme.LocalJarvisPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ApiKeyView(
    initialMasked: String,
    savedApiKey: String = "",
    voiceName: String,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val palette = LocalJarvisPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hairline = with(LocalDensity.current) { 1.toDp() }

    var input by remember { mutableStateOf("") }
    var testStatus by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }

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
                text = stringResource(R.string.row_api_key),
                style = MaterialTheme.typography.labelMedium,
                color = palette.foreground
            )
            Text(
                text = stringResource(R.string.action_cancel),
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onBack)
                    .padding(horizontal = 8.dp, vertical = 12.dp)
                    .testTag("api_key_cancel")
            )
        }

        Spacer(modifier = Modifier.height(36.dp))

        Text(
            text = initialMasked,
            style = MaterialTheme.typography.labelMedium,
            color = palette.secondary
        )

        Spacer(modifier = Modifier.height(20.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) {
            if (input.isEmpty()) {
                Text(
                    text = stringResource(R.string.key_entry_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.secondary
                )
            }
            BasicTextField(
                value = input,
                onValueChange = {
                    input = it
                    testStatus = null
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.foreground),
                cursorBrush = SolidColor(palette.foreground),
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("api_key_input")
            )
        }
        HorizontalDivider(thickness = hairline, color = palette.divider)

        Spacer(modifier = Modifier.height(28.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text(
                text = stringResource(R.string.action_paste),
                style = MaterialTheme.typography.labelMedium,
                color = palette.foreground,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = cm.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                        if (!clip.isNullOrEmpty()) {
                            input = clip
                            testStatus = null
                        }
                    }
                    .padding(vertical = 12.dp)
                    .testTag("api_key_paste")
            )

            Text(
                text = stringResource(R.string.action_clear),
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable {
                        input = ""
                        onClear()
                        testStatus = "cleared"
                    }
                    .padding(vertical = 12.dp)
                    .testTag("api_key_clear")
            )

            Text(
                text = stringResource(R.string.action_save),
                style = MaterialTheme.typography.labelMedium,
                color = palette.foreground,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable {
                        val cleaned = input.trim()
                        if (cleaned.isNotEmpty()) {
                            onSave(cleaned)
                            onBack()
                        }
                    }
                    .padding(vertical = 12.dp)
                    .testTag("api_key_save")
            )
        }

        Spacer(modifier = Modifier.height(28.dp))
        HorizontalDivider(thickness = hairline, color = palette.divider)
        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.action_test),
                style = MaterialTheme.typography.labelMedium,
                color = if (testing) palette.secondary else palette.foreground,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(enabled = !testing) {
                        val keyToTest = input.trim().ifEmpty { savedApiKey.trim() }
                        if (keyToTest.isEmpty()) {
                            testStatus = "failed"
                            return@clickable
                        }
                        testing = true
                        testStatus = "testing"
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                GeminiLiveClient.testKeyBlocking(keyToTest, voiceName)
                            }
                            testStatus = result
                            testing = false
                        }
                    }
                    .padding(vertical = 12.dp)
                    .testTag("api_key_test")
            )

            if (!testStatus.isNullOrBlank()) {
                Text(
                    text = testStatus!!,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.secondary,
                    modifier = Modifier.testTag("api_key_test_status")
                )
            }
        }
    }
}
