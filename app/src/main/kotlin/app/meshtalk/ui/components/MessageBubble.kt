package app.meshtalk.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Refresh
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
import app.meshtalk.data.db.MessageStatus
import app.meshtalk.data.repo.ChatMessage
import app.meshtalk.ui.theme.Spacing
import java.text.DateFormat
import java.util.Date

fun MessageStatus.label(): String? = when (this) {
    MessageStatus.SENDING -> "Sending"
    MessageStatus.DELIVERED -> "Delivered"
    MessageStatus.NOT_DELIVERED -> "Not delivered"
    MessageStatus.RECEIVED -> null
}

private val OutgoingShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
private val IncomingShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)

/** FR-011: every outgoing message shows its status (icon + text). FR-013: Not delivered offers Resend. */
@Composable
fun MessageBubble(
    message: ChatMessage,
    modifier: Modifier = Modifier,
    isChannel: Boolean = false,
    onResend: (() -> Unit)? = null,
) {
    val outgoing = message.outgoing
    val showSender = isChannel && !outgoing && message.senderName != null
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.Medium, vertical = 3.dp),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (showSender) {
            ParticipantAvatar(message.senderName!!, message.senderName, size = 32.dp)
            androidx.compose.foundation.layout.Spacer(Modifier.size(Spacing.Small))
        }
        Column(horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start) {
            Surface(
                shape = if (outgoing) OutgoingShape else IncomingShape,
                color = if (outgoing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (outgoing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.widthIn(max = 296.dp),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
                    if (showSender) {
                        Text(
                            if (message.senderVerified) message.senderName!! else "${message.senderName} (unverified sender)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Text(message.text, style = MaterialTheme.typography.bodyLarge)
                }
            }
            MessageMeta(message, isChannel)
            if (outgoing && message.status == MessageStatus.NOT_DELIVERED && onResend != null) {
                TextButton(onClick = onResend, modifier = Modifier.testTag("resend")) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("  Resend", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun MessageMeta(message: ChatMessage, isChannel: Boolean) {
    val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(message.createdAt))
    val status = message.status.label()?.let { if (isChannel && message.status == MessageStatus.DELIVERED) "Sent to mesh" else it }
    val statusColor = when (message.status) {
        MessageStatus.NOT_DELIVERED -> MaterialTheme.colorScheme.error
        MessageStatus.DELIVERED -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier.padding(horizontal = Spacing.ExtraSmall, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (message.outgoing && status != null) {
            val icon = when (message.status) {
                MessageStatus.DELIVERED -> Icons.Filled.Done
                MessageStatus.NOT_DELIVERED -> Icons.Filled.Warning
                else -> null
            }
            Text("·", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (icon != null) Icon(icon, contentDescription = null, tint = statusColor, modifier = Modifier.size(13.dp))
            Text(status, style = MaterialTheme.typography.labelSmall, color = statusColor)
        }
    }
}

