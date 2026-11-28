package app.meshtalk.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.meshtalk.data.db.ConversationDao
import app.meshtalk.data.db.ConversationKind
import app.meshtalk.data.db.ConversationSummary
import app.meshtalk.system.SystemIssue
import app.meshtalk.ui.components.StatusBanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(dao: ConversationDao) : ViewModel() {
    val conversations: StateFlow<List<ConversationSummary>> =
        dao.observeSummaries().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

/** contracts/ui-screens.md `home`. */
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
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MeshTalk") },
                actions = {
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onOpenNearby,
                icon = { Icon(Icons.Filled.Person, contentDescription = null) },
                text = { Text("People nearby") },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            StatusBanner(issue, onIssueAction)
            LazyColumn {
                items(conversations, key = { it.id }) { c ->
                    ConversationRow(c, onClick = { onOpenConversation(c.id) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(c: ConversationSummary, onClick: () -> Unit) {
    val isChannel = c.kind == ConversationKind.CHANNEL
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = { Text(if (isChannel) "Nearby (public)" else c.displayName ?: "Unknown") },
        supportingContent = {
            Text(
                c.lastText ?: if (isChannel) "Everyone in range can read this channel" else "",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = { if (c.unreadCount > 0) Badge { Text(c.unreadCount.toString()) } },
    )
}
