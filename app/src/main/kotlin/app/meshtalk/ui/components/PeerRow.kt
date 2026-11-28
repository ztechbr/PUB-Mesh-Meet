package app.meshtalk.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.meshtalk.data.repo.PeerSummary
import app.meshtalk.data.repo.Reachability
import app.meshtalk.ui.theme.MeshShapes
import app.meshtalk.ui.theme.Sizes
import app.meshtalk.ui.theme.Spacing

fun Reachability.label() = when (this) {
    Reachability.DIRECT -> "Direct"
    Reachability.RELAYED -> "Relayed"
    Reachability.UNREACHABLE -> "Unreachable"
}

/** Friendly proximity wording for cards. It describes how messages travel, not physical distance. */
fun Reachability.proximityLabel() = when (this) {
    Reachability.DIRECT -> "Right here · direct link"
    Reachability.RELAYED -> "Nearby · via other phones"
    Reachability.UNREACHABLE -> "Not in range right now"
}

/** FR-006, FR-007: profile-style card with avatar, name, short id and reachability. No swipe actions. */
@Composable
fun PeerRow(peer: PeerSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = buildString {
        append(peer.displayName).append(", ").append(peer.reachability.label())
        if (peer.verified) append(", verified")
        if (peer.nameCollision) append(", not the person you verified")
    }
    Card(
        onClick = onClick,
        shape = MeshShapes.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (peer.nameCollision) BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)) else null,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.Default, vertical = Spacing.ExtraSmall + 2.dp)
            .semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Row(
            modifier = Modifier.padding(Spacing.Medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
        ) {
            ParticipantAvatar(peer.displayName, peer.peerId.hex, size = Sizes.AvatarMedium, verified = peer.verified)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(peer.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Text(peer.shortId, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (peer.nameCollision) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                        Text("${peer.shortId} · not the ${peer.displayName} you verified", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                    }
                }
                ConnectionStatus(peer.reachability.toConnectionKind(), peer.reachability.proximityLabel(), compact = true)
            }
            Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
