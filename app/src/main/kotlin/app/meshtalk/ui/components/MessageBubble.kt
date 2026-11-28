package app.meshtalk.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.meshtalk.data.db.MessageStatus
import app.meshtalk.data.repo.ChatMessage
import java.text.DateFormat
import java.util.Date

fun MessageStatus.label(): String? = when (this) {
    MessageStatus.SENDING -> "Sending"
    MessageStatus.DELIVERED -> "Delivered"
    MessageStatus.NOT_DELIVERED -> "Not delivered"
    MessageStatus.RECEIVED -> null
}

/** FR-011: every outgoing message shows its status. FR-013: Not delivered offers Resend. */
@Composable
fun MessageBubble(
    message: ChatMessage,
    modifier: Modifier = Modifier,
    isChannel: Boolean = false,
    onResend: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalAlignment = if (message.outgoing) Alignment.End else Alignment.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (message.outgoing) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (isChannel && !message.outgoing && message.senderName != null) {
                    Text(
                        if (message.senderVerified) message.senderName else "${message.senderName} (unverified sender)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(message.text, style = MaterialTheme.typography.bodyLarge)
                val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(message.createdAt))
                val status = message.status.label()?.let { if (isChannel && message.status == MessageStatus.DELIVERED) "Sent to mesh" else it }
                Text(
                    text = if (message.outgoing && status != null) "$time · $status" else time,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.status == MessageStatus.NOT_DELIVERED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (message.outgoing && message.status == MessageStatus.NOT_DELIVERED && onResend != null) {
            Row(horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onResend, modifier = Modifier.testTag("resend")) { Text("Resend") }
            }
        }
    }
}
