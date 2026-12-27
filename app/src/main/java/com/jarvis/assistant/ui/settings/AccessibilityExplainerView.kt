package com.jarvis.assistant.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.jarvis.assistant.ui.theme.LocalJarvisPalette

@Composable
fun AccessibilityExplainerView(
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val palette = LocalJarvisPalette.current
    val context = LocalContext.current
    val hairline = with(LocalDensity.current) { 1.toDp() }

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
                text = stringResource(R.string.accessibility_explainer_title),
                style = MaterialTheme.typography.labelMedium,
                color = palette.foreground
            )
            Text(
                text = stringResource(R.string.action_back),
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onBack)
                    .padding(horizontal = 8.dp, vertical = 12.dp)
                    .testTag("accessibility_back")
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = stringResource(R.string.accessibility_explainer_body),
            style = MaterialTheme.typography.bodyLarge,
            color = palette.foreground
        )

        Spacer(modifier = Modifier.height(24.dp))
        HorizontalDivider(thickness = hairline, color = palette.divider)
        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.accessibility_explainer_sideload),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.secondary
        )

        Spacer(modifier = Modifier.height(36.dp))
        HorizontalDivider(thickness = hairline, color = palette.divider)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    context.startActivity(intent)
                }
                .padding(vertical = 22.dp)
                .testTag("open_app_info"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.action_app_info),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.foreground
            )
            Text(
                text = ">",
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary
            )
        }

        HorizontalDivider(thickness = hairline, color = palette.divider)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                .padding(vertical = 22.dp)
                .testTag("open_accessibility_settings"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.action_open_accessibility),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.foreground
            )
            Text(
                text = ">",
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondary
            )
        }

        HorizontalDivider(thickness = hairline, color = palette.divider)
    }
}
