package app.meshtalk.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.meshtalk.data.repo.Reachability
import app.meshtalk.ui.theme.MeshShapes
import app.meshtalk.ui.theme.MeshTalkTheme
import app.meshtalk.ui.theme.Spacing

enum class ConnectionKind { CONNECTED, RELAYED, SEARCHING, OFFLINE }

fun Reachability.toConnectionKind() = when (this) {
    Reachability.DIRECT -> ConnectionKind.CONNECTED
    Reachability.RELAYED -> ConnectionKind.RELAYED
    Reachability.UNREACHABLE -> ConnectionKind.OFFLINE
}

@Composable
fun ConnectionKind.color(): Color = when (this) {
    ConnectionKind.CONNECTED -> MeshTalkTheme.colors.success
    ConnectionKind.RELAYED -> MaterialTheme.colorScheme.secondary
    ConnectionKind.SEARCHING -> MeshTalkTheme.colors.warning
    ConnectionKind.OFFLINE -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** A coloured dot **plus** a text label: status is never conveyed by colour alone (ADR-0019). */
@Composable
fun ConnectionStatus(kind: ConnectionKind, label: String, modifier: Modifier = Modifier, compact: Boolean = false) {
    val color by animateColorAsState(kind.color(), tween(250), label = "status")
    Row(
        modifier = modifier
            .background(color.copy(alpha = 0.14f), MeshShapes.Pill)
            .padding(horizontal = if (compact) Spacing.Small else Spacing.Medium, vertical = if (compact) 2.dp else Spacing.ExtraSmall + 2.dp)
            .semantics(mergeDescendants = true) { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelMedium, color = color)
    }
}
