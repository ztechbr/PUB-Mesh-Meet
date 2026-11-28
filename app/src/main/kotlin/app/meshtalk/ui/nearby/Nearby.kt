package app.meshtalk.ui.nearby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.meshtalk.data.identity.ProfileStore
import app.meshtalk.data.repo.PeerRepository
import app.meshtalk.data.repo.PeerSummary
import app.meshtalk.system.SystemIssue
import app.meshtalk.ui.components.EmptyState
import app.meshtalk.ui.components.MeshRadar
import app.meshtalk.ui.components.PeerRow
import app.meshtalk.ui.components.StatusBanner
import app.meshtalk.ui.theme.Spacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class NearbyViewModel @Inject constructor(peers: PeerRepository, profile: ProfileStore) : ViewModel() {
    val peers: StateFlow<List<PeerSummary>> =
        peers.observeNearby().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val selfName: StateFlow<String> = profile.profile.map { it.displayName ?: "You" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "You")
}

/** contracts/ui-screens.md `nearby` (FR-007, FR-008): radar of the existing reachability data + list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyScreen(
    issue: SystemIssue?,
    onIssueAction: (SystemIssue) -> Unit,
    onBack: () -> Unit,
    onOpenPeer: (PeerSummary) -> Unit,
    viewModel: NearbyViewModel = hiltViewModel(),
) {
    val peers by viewModel.peers.collectAsStateWithLifecycle()
    val selfName by viewModel.selfName.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("People nearby", style = MaterialTheme.typography.headlineMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            StatusBanner(issue, onIssueAction)
            NearbyContent(peers, onOpenPeer, selfName = selfName)
        }
    }
}

@Composable
fun NearbyContent(peers: List<PeerSummary>, onOpenPeer: (PeerSummary) -> Unit, selfName: String = "You") {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag(if (peers.isEmpty()) "nearby_empty" else "nearby_list"),
        contentPadding = PaddingValues(bottom = Spacing.ExtraLarge),
        verticalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall),
    ) {
        item {
            MeshRadar(
                peers = peers,
                selfName = selfName,
                onPeerClick = onOpenPeer,
                modifier = Modifier.padding(horizontal = Spacing.ExtraLarge, vertical = Spacing.Small),
            )
        }
        item {
            Text(
                "Inner ring: direct link. Outer ring: through other phones. Rings aren't distance or direction.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillParentMaxWidth().padding(horizontal = Spacing.Large).padding(bottom = Spacing.Small),
            )
        }
        if (peers.isEmpty()) {
            item {
                EmptyState(
                    title = "Searching for people nearby…",
                    body = "Anyone with MeshTalk open within range will appear here.",
                    leading = { CircularProgressIndicator(strokeWidth = 3.dp) },
                )
            }
        } else {
            items(peers, key = { it.peerId.hex }) { peer ->
                PeerRow(peer, onClick = { onOpenPeer(peer) }, modifier = Modifier.animateItem())
            }
        }
    }
}
