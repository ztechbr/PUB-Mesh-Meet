package app.meshtalk.ui.nearby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.meshtalk.data.repo.PeerRepository
import app.meshtalk.data.repo.PeerSummary
import app.meshtalk.system.SystemIssue
import app.meshtalk.ui.components.PeerRow
import app.meshtalk.ui.components.StatusBanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class NearbyViewModel @Inject constructor(peers: PeerRepository) : ViewModel() {
    val peers: StateFlow<List<PeerSummary>> =
        peers.observeNearby().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

/** contracts/ui-screens.md `nearby` (FR-007, FR-008). */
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
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("People nearby") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            StatusBanner(issue, onIssueAction)
            NearbyContent(peers, onOpenPeer)
        }
    }
}

@Composable
fun NearbyContent(peers: List<PeerSummary>, onOpenPeer: (PeerSummary) -> Unit) {
    if (peers.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp).testTag("nearby_empty"),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator()
            Text("Searching for people nearby…", style = MaterialTheme.typography.titleMedium)
            Text(
                "Anyone with MeshTalk open within range will appear here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        LazyColumn(Modifier.testTag("nearby_list")) {
            items(peers, key = { it.peerId.hex }) { peer -> PeerRow(peer, onClick = { onOpenPeer(peer) }) }
        }
    }
}
