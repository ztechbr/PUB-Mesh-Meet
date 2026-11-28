package app.meshtalk.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import app.meshtalk.system.SystemIssue
import app.meshtalk.ui.theme.MeshShapes
import app.meshtalk.ui.theme.MeshTalkTheme
import app.meshtalk.ui.theme.Spacing

/** contracts/ui-screens.md "Global status states" (FR-026). Icon + text, never colour alone. */
@Composable
fun StatusBanner(issue: SystemIssue?, onAction: (SystemIssue) -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = issue != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        val current = issue ?: return@AnimatedVisibility
        val (message, action) = when (current) {
            SystemIssue.PERMISSIONS_MISSING -> "MeshTalk needs permission to find people nearby" to "Fix"
            SystemIssue.RADIOS_OFF -> "Turn on Bluetooth and Location to connect" to "Open settings"
            SystemIssue.PLAY_SERVICES_MISSING -> "This phone can't use nearby connections" to null
            SystemIssue.STORAGE_LOW -> "Phone storage is almost full" to null
        }
        val tint = if (current == SystemIssue.PLAY_SERVICES_MISSING) MaterialTheme.colorScheme.error else MeshTalkTheme.colors.warning
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.Default, vertical = Spacing.Small)
                .background(tint.copy(alpha = 0.14f), MeshShapes.Card)
                .padding(start = Spacing.Default, end = Spacing.Small, top = Spacing.Small, bottom = Spacing.Small)
                .testTag("status_banner"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
        ) {
            Icon(Icons.Filled.Warning, contentDescription = "Warning", tint = tint)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            if (action != null) TextButton(onClick = { onAction(current) }) { Text(action, color = tint) }
        }
    }
}
