package app.meshtalk.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.meshtalk.system.SystemIssue

/** contracts/ui-screens.md "Global status states" (FR-026). */
@Composable
fun StatusBanner(issue: SystemIssue?, onAction: (SystemIssue) -> Unit, modifier: Modifier = Modifier) {
    if (issue == null) return
    val (message, action) = when (issue) {
        SystemIssue.PERMISSIONS_MISSING -> "MeshTalk needs permission to find people nearby" to "Fix"
        SystemIssue.RADIOS_OFF -> "Turn on Bluetooth and Location to connect" to "Open settings"
        SystemIssue.PLAY_SERVICES_MISSING -> "This phone can't use nearby connections" to null
        SystemIssue.STORAGE_LOW -> "Phone storage is almost full" to null
    }
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier.fillMaxWidth().testTag("status_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null)
            Text(message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            if (action != null) TextButton(onClick = { onAction(issue) }) { Text(action) }
        }
    }
}
