package app.meshtalk.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.meshtalk.core.model.MessageText
import app.meshtalk.data.repo.ChatHeader
import app.meshtalk.data.repo.ChatMessage
import app.meshtalk.system.SystemIssue
import app.meshtalk.ui.components.ConnectionStatus
import app.meshtalk.ui.components.EmptyState
import app.meshtalk.ui.components.MessageBubble
import app.meshtalk.ui.components.ParticipantAvatar
import app.meshtalk.ui.components.StatusBanner
import app.meshtalk.ui.components.proximityLabel
import app.meshtalk.ui.components.toConnectionKind
import app.meshtalk.ui.theme.MeshShapes
import app.meshtalk.ui.theme.Sizes
import app.meshtalk.ui.theme.Spacing
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

/** contracts/ui-screens.md `chat/{conversationId}` (FR-009, FR-011, FR-013, FR-018, FR-020). */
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
    val rows = remember(messages) { withDateSeparators(messages) }

    LaunchedEffect(rows.size) {
        if (rows.isNotEmpty()) listState.animateScrollToItem(rows.lastIndex)
    }

    androidx.compose.material3.Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { ChatTitle(header, onOpenContact) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().imePadding()) {
            StatusBanner(issue, onIssueAction)
            when {
                isChannel -> InfoStrip(Icons.Filled.Info, "Anyone nearby can read messages here.", MaterialTheme.colorScheme.secondary)
                header != null -> InfoStrip(Icons.Filled.Lock, "End-to-end encrypted. Phones that pass it along can't read it.", MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (header?.nameCollision == true) NameCollisionBanner(header?.title.orEmpty())
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (rows.isEmpty()) {
                    EmptyState(
                        icon = Icons.Filled.Email,
                        title = if (isChannel) "Nothing posted yet" else "Say hi",
                        body = if (isChannel) "Post something for everyone nearby." else "Your first message starts the conversation.",
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(vertical = Spacing.Small),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(rows, key = { it.key }) { row ->
                            when (row) {
                                is ChatRow.Day -> DaySeparator(row.label)
                                is ChatRow.Message -> MessageBubble(
                                    row.message,
                                    isChannel = isChannel,
                                    onResend = { viewModel.resend(row.message.id) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
            ChatComposer(state = composer, onTextChange = viewModel::onTextChange, onSend = viewModel::send)
        }
    }
}

@Composable
private fun ChatTitle(header: ChatHeader?, onOpenContact: (String) -> Unit) {
    val peerId = header?.peerId
    Row(
        modifier = if (peerId != null) Modifier.clickable { onOpenContact(peerId) } else Modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
    ) {
        if (header?.isChannel == true) {
            Box(
                Modifier.size(Sizes.AvatarSmall).background(MaterialTheme.colorScheme.secondary, MeshShapes.Card),
                contentAlignment = Alignment.Center,
            ) { Text("#", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondary) }
        } else if (header != null) {
            ParticipantAvatar(header.title, peerId ?: header.title, size = Sizes.AvatarSmall, verified = header.verified)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(header?.title ?: "", style = MaterialTheme.typography.titleMedium)
            when {
                header?.reachability != null -> ConnectionStatus(
                    header.reachability.toConnectionKind(),
                    listOfNotNull(header.subtitle, header.reachability.proximityLabel(), "Verified".takeIf { header.verified }).joinToString(" · "),
                    compact = true,
                )
                header?.subtitle != null -> Text(header.subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun InfoStrip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, tint: Color) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = Spacing.Default, vertical = Spacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

/** FR-020: someone is using the name of a person you verified. */
@Composable
fun NameCollisionBanner(name: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.Default, vertical = Spacing.Small)
            .background(MaterialTheme.colorScheme.errorContainer, MeshShapes.Card)
            .padding(Spacing.Medium)
            .testTag("name_collision"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
    ) {
        Icon(Icons.Filled.Warning, contentDescription = "Warning", tint = MaterialTheme.colorScheme.error)
        Text(
            "This is not the $name you verified. Someone else is using the same name.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

@Composable
private fun DaySeparator(label: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = Spacing.Small), contentAlignment = Alignment.Center) {
        Surface(shape = MeshShapes.Pill, color = MaterialTheme.colorScheme.surfaceVariant) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Spacing.Medium, vertical = 4.dp))
        }
    }
}

sealed interface ChatRow {
    val key: String

    data class Day(val label: String) : ChatRow {
        override val key = "day:$label"
    }

    data class Message(val message: ChatMessage) : ChatRow {
        override val key = message.id
    }
}

/** Inserts a "Today" / "Yesterday" / date row whenever the calendar day changes. */
fun withDateSeparators(messages: List<ChatMessage>, now: Long = System.currentTimeMillis()): List<ChatRow> {
    val out = mutableListOf<ChatRow>()
    var lastDay: Long? = null
    for (m in messages) {
        val day = dayStart(m.createdAt)
        if (day != lastDay) {
            out += ChatRow.Day(dayLabel(day, now))
            lastDay = day
        }
        out += ChatRow.Message(m)
    }
    return out
}

private fun dayStart(t: Long): Long = Calendar.getInstance().apply {
    timeInMillis = t
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun dayLabel(day: Long, now: Long): String {
    val today = dayStart(now)
    val yesterday = dayStart(today - 1)
    return when (day) {
        today -> "Today"
        yesterday -> "Yesterday"
        else -> DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(day))
    }
}

@Composable
fun ChatComposer(state: ComposerState, onTextChange: (String) -> Unit, onSend: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.Medium, vertical = Spacing.Small)) {
            AnimatedVisibility(state.error != null) {
                Text(
                    state.error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = Spacing.ExtraSmall).testTag("composer_error"),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Small)) {
                TextField(
                    value = state.text,
                    onValueChange = onTextChange,
                    placeholder = { Text("Message") },
                    isError = state.length > MessageText.MAX_LENGTH,
                    maxLines = 5,
                    shape = RoundedCornerShape(24.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        errorIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        errorContainerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
                    modifier = Modifier.weight(1f).testTag("composer"),
                )
                FilledIconButton(
                    onClick = onSend,
                    enabled = state.canSend,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.size(Sizes.MinTouchTarget + 4.dp).testTag("send"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
            if (state.showCounter) {
                Text(
                    "${state.length} / ${MessageText.MAX_LENGTH}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.length > MessageText.MAX_LENGTH) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = Spacing.Default, top = 2.dp)
                        .testTag("char_counter")
                        .semantics { contentDescription = "${state.length} of ${MessageText.MAX_LENGTH} characters" },
                )
            }
        }
    }
}
