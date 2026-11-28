package app.meshtalk.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.meshtalk.data.db.ConversationDao
import app.meshtalk.data.db.ConversationKind
import app.meshtalk.data.db.ConversationSummary
import app.meshtalk.data.repo.PeerRepository
import app.meshtalk.data.repo.PeerSummary
import app.meshtalk.data.repo.Reachability
import app.meshtalk.service.MeshController
import app.meshtalk.system.SystemIssue
import app.meshtalk.ui.components.AvatarStack
import app.meshtalk.ui.components.ConnectionKind
import app.meshtalk.ui.components.ConnectionStatus
import app.meshtalk.ui.components.EmptyState
import app.meshtalk.ui.components.ParticipantAvatar
import app.meshtalk.ui.components.PrimaryButton
import app.meshtalk.ui.components.StatusBanner
import app.meshtalk.ui.theme.MeshShapes
import app.meshtalk.ui.theme.MeshTalkTheme
import app.meshtalk.ui.theme.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Read-only presentation state; nothing here changes mesh behaviour (ADR-0019). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    dao: ConversationDao,
    peers: PeerRepository,
    mesh: MeshController,
) : ViewModel() {
    val conversations: StateFlow<List<ConversationSummary>> =
        dao.observeSummaries().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Direct links right now (the router's existing `linkCount`); null while the mesh isn't running. */
    val linkCount: StateFlow<Int?> = mesh.router
        .flatMapLatest { router -> router?.linkCount ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val reachablePeers: StateFlow<List<PeerSummary>> = peers.observeNearby()
        .map { list -> list.filter { it.reachability != Reachability.UNREACHABLE } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

/** contracts/ui-screens.md `home`: session status → people nearby → channel → conversations. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    issue: SystemIssue?,
    onIssueAction: (SystemIssue) -> Unit,
    onOpenConversation: (String) -> Unit,
    onOpenNearby: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val linkCount by viewModel.linkCount.collectAsStateWithLifecycle()
    val reachable by viewModel.reachablePeers.collectAsStateWithLifecycle()
    val channel = conversations.firstOrNull { it.kind == ConversationKind.CHANNEL }
    val direct = conversations.filter { it.kind == ConversationKind.DIRECT }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("MeshTalk", style = MaterialTheme.typography.headlineMedium) },
                actions = {
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(bottom = Spacing.ExtraLarge),
            verticalArrangement = Arrangement.spacedBy(Spacing.Small),
        ) {
            item { StatusBanner(issue, onIssueAction) }
            item { MeshSessionCard(linkCount, reachable, onOpenNearby) }
            channel?.let { c -> item { ChannelCard(c, onClick = { onOpenConversation(c.id) }) } }
            item { SectionHeading("Conversations") }
            if (direct.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.Email,
                        title = "No conversations yet",
                        body = "Open People nearby and say hi to someone in the room.",
                    )
                }
            } else {
                items(direct, key = { it.id }) { c ->
                    ConversationRow(c, onClick = { onOpenConversation(c.id) }, modifier = Modifier.animateItem())
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier
            .padding(start = Spacing.Screen, end = Spacing.Screen, top = Spacing.Default)
            .semantics { heading() },
    )
}

/** Current session: connection status, how many people are reachable, and the main call to action. */
@Composable
private fun MeshSessionCard(linkCount: Int?, reachable: List<PeerSummary>, onOpenNearby: () -> Unit) {
    val (kind, status) = when {
        linkCount == null -> ConnectionKind.OFFLINE to "Mesh not running"
        linkCount == 0 -> ConnectionKind.SEARCHING to "Searching for phones…"
        linkCount == 1 -> ConnectionKind.CONNECTED to "Connected to 1 phone"
        else -> ConnectionKind.CONNECTED to "Connected to $linkCount phones"
    }
    Card(
        shape = MeshShapes.ProfileCard,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Default),
    ) {
        Box(Modifier.background(MeshTalkTheme.colors.heroGradient)) {
            Column(Modifier.padding(Spacing.Large), verticalArrangement = Arrangement.spacedBy(Spacing.Medium)) {
                Text("Your local mesh", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ConnectionStatus(kind, status)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Medium)) {
                    Text(
                        reachable.size.toString(),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(if (reachable.size == 1) "person nearby" else "people nearby", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Reachable now, directly or through other phones",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (reachable.isNotEmpty()) AvatarStack(reachable.map { it.displayName to it.peerId.hex })
                }
                PrimaryButton("People nearby", onOpenNearby, icon = Icons.Filled.Person, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ChannelCard(c: ConversationSummary, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = MeshShapes.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.Default),
    ) {
        Row(
            Modifier.padding(Spacing.Default),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
        ) {
            Box(
                Modifier.size(48.dp).background(MaterialTheme.colorScheme.secondary, MeshShapes.Card),
                contentAlignment = Alignment.Center,
            ) { Text("#", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSecondary) }
            Column(Modifier.weight(1f)) {
                Text("Nearby (public)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(
                    c.lastText ?: "Everyone in range can read this channel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            UnreadBadge(c.unreadCount)
        }
    }
}

@Composable
private fun ConversationRow(c: ConversationSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val name = c.displayName ?: "Unknown"
    Card(
        onClick = onClick,
        shape = MeshShapes.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.Default)
            .semantics(mergeDescendants = true) {
                contentDescription = "$name. ${c.lastText.orEmpty()}" + if (c.unreadCount > 0) ". ${c.unreadCount} unread" else ""
            },
    ) {
        Row(
            Modifier.padding(Spacing.Medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
        ) {
            ParticipantAvatar(name, c.peerId ?: c.id)
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    c.lastText.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            UnreadBadge(c.unreadCount)
        }
    }
}

@Composable
private fun UnreadBadge(count: Int) {
    if (count > 0) {
        Badge(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
            Text(count.toString(), style = MaterialTheme.typography.labelMedium)
        }
    }
}
