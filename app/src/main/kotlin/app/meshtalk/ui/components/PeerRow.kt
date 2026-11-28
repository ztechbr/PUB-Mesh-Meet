package app.meshtalk.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.meshtalk.data.repo.PeerSummary
import app.meshtalk.data.repo.Reachability

fun Reachability.label() = when (this) {
    Reachability.DIRECT -> "Direct"
    Reachability.RELAYED -> "Relayed"
    Reachability.UNREACHABLE -> "Unreachable"
}

/** FR-006, FR-007: name, short id, reachability badge. */
@Composable
fun PeerRow(peer: PeerSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ListItem(
        modifier = modifier.clickable(onClick = onClick),
        leadingContent = { Icon(Icons.Filled.Person, contentDescription = null) },
        headlineContent = { Text(peer.displayName) },
        supportingContent = {
            Text(if (peer.nameCollision) "${peer.shortId} · not the ${peer.displayName} you verified" else peer.shortId)
        },
        trailingContent = {
            AssistChip(
                onClick = onClick,
                label = { Text(peer.reachability.label()) },
                leadingIcon = if (peer.verified) {
                    { Icon(Icons.Filled.CheckCircle, contentDescription = null) }
                } else {
                    null
                },
                modifier = Modifier.semantics {
                    contentDescription = peer.reachability.label() + if (peer.verified) ", verified" else ""
                },
            )
        },
    )
}
