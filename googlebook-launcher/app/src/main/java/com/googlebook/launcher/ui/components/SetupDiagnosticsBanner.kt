package com.googlebook.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.googlebook.launcher.model.SystemStatusState
import com.googlebook.launcher.windowing.FreeformEnvironmentStatus

@Composable
fun SetupDiagnosticsDialog(
    freeformEnv: FreeformEnvironmentStatus,
    systemStatus: SystemStatusState,
    adbCommands: List<String>,
    onCopyAdbCommands: (String) -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .widthIn(max = 740.dp)
                .fillMaxWidth(0.92f)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Googlebook OS • Freeform & Permission Setup",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = "Android 11+ devices allow floating multi-window execution once Freeform Windows / Desktop Mode is enabled in Developer Options or via ADB.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                StatusRow("Freeform Windowing", if (freeformEnv.isReadyForFreeform) "Ready" else "Disabled in ROM")
                StatusRow("Force Resizable Activities", if (freeformEnv.forceResizableActivitiesFlag) "Enabled" else "Off")
                StatusRow("Overlay Permission (Magic Pointer / Chrome)", if (systemStatus.hasOverlayPermission) "Granted" else "Needed")
                StatusRow("Usage Access (Continue On)", if (systemStatus.hasUsageStatsPermission) "Granted" else "Needed")

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = adbCommands.joinToString("\n"),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(14.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = onOpenDeveloperOptions) {
                        Text("Developer Options")
                    }
                    OutlinedButton(onClick = onOpenOverlaySettings) {
                        Text("Overlay Access")
                    }
                    OutlinedButton(onClick = onOpenUsageAccess) {
                        Text("Usage Access")
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(onClick = { onCopyAdbCommands(adbCommands.joinToString("\n")) }) {
                        Text("Copy ADB")
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
