package app.meshtalk.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.meshtalk.core.model.MessageText
import app.meshtalk.system.SystemIssue
import app.meshtalk.ui.components.MessageBubble
import app.meshtalk.ui.components.StatusBanner
import app.meshtalk.ui.components.label

/** contracts/ui-screens.md `chat/{conversationId}` (FR-009, FR-011, FR-018). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    issue: SystemIssue?,
    onIssueAction: (SystemIssue) -> Unit,
    onBack: () -> Unit,
    onOpenContact: (String) -> Unit,
    viewModel: ChatViewModel = hiltViewModel(),
) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val header by viewModel.header.collectAsStateWithLifecycle()
    val composer by viewModel.composer.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val isChannel = header?.isChannel == true

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val peerId = header?.peerId
                    Column(if (peerId != null) Modifier.clickable { onOpenContact(peerId) } else Modifier) {
                        Text(header?.title ?: "")
                        val subtitle = listOfNotNull(
                            header?.subtitle,
                            header?.reachability?.label(),
                            "Verified".takeIf { header?.verified == true },
                        ).joinToString(" · ")
                        if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.bodySmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            StatusBanner(issue, onIssueAction)
            if (isChannel) PublicChannelBanner()
            if (header?.nameCollision == true) NameCollisionBanner(header?.title.orEmpty())
            LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(messages, key = { it.id }) { message ->
                    MessageBubble(message, isChannel = isChannel, onResend = { viewModel.resend(message.id) })
                }
            }
            ChatComposer(
                state = composer,
                onTextChange = viewModel::onTextChange,
                onSend = viewModel::send,
            )
        }
    }
}

/** FR-020: someone is using the name of a person you verified. */
@Composable
fun NameCollisionBanner(name: String) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth().testTag("name_collision")) {
        Text(
            "This is not the $name you verified. Someone else is using the same name.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

@Composable
private fun PublicChannelBanner() {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
        Text(
            "Anyone nearby can read messages here.",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
fun ChatComposer(state: ComposerState, onTextChange: (String) -> Unit, onSend: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(8.dp)) {
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("composer_error"))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = state.text,
                onValueChange = onTextChange,
                placeholder = { Text("Message") },
                isError = state.length > MessageText.MAX_LENGTH,
                maxLines = 5,
                modifier = Modifier.weight(1f).testTag("composer"),
            )
            IconButton(onClick = onSend, enabled = state.canSend, modifier = Modifier.testTag("send")) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
        if (state.showCounter) {
            Text(
                "${state.length} / ${MessageText.MAX_LENGTH}",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.length > MessageText.MAX_LENGTH) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 2.dp).testTag("char_counter"),
            )
        }
    }
}
