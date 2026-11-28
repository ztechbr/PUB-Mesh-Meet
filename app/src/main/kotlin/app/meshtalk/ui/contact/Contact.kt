package app.meshtalk.ui.contact

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.meshtalk.core.crypto.VerificationCode
import app.meshtalk.core.model.PeerId
import app.meshtalk.data.db.ConversationEntity
import app.meshtalk.data.identity.IdentityRepository
import app.meshtalk.data.repo.DataWiper
import app.meshtalk.data.repo.PeerRepository
import app.meshtalk.ui.chat.NameCollisionBanner
import app.meshtalk.ui.components.ConfirmationDialog
import app.meshtalk.ui.components.ParticipantAvatar
import app.meshtalk.ui.components.PrimaryButton
import app.meshtalk.ui.components.SecondaryButton
import app.meshtalk.ui.theme.MeshShapes
import app.meshtalk.ui.theme.MeshTalkTheme
import app.meshtalk.ui.theme.Sizes
import app.meshtalk.ui.theme.Spacing
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ContactState(
    val displayName: String,
    val shortId: String,
    val peerId: String,
    val verificationCode: String,
    val verified: Boolean,
    val nameCollision: Boolean,
)

@HiltViewModel
class ContactViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    identity: IdentityRepository,
    private val peers: PeerRepository,
    private val wiper: DataWiper,
) : ViewModel() {
    val peerId: String = checkNotNull(savedStateHandle[ARG_PEER_ID])

    val state: StateFlow<ContactState?> = combine(
        peers.observeEntity(peerId),
        peers.observeCollidingNames(),
        flow { emit(identity.keys()) },
    ) { peer, collidingNames, me ->
        peer ?: return@combine null
        ContactState(
            displayName = peer.displayName,
            shortId = PeerId(peer.peerId).shortId.toString(),
            peerId = peer.peerId,
            verificationCode = VerificationCode.compute(
                me.signingPublicKey, me.agreementPublicKey, peer.signingPublicKey, peer.agreementPublicKey,
            ),
            verified = peer.verified,
            nameCollision = !peer.verified && peer.displayName in collidingNames,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun markVerified() {
        viewModelScope.launch { peers.markVerified(peerId) }
    }

    fun deleteConversation(onDone: () -> Unit) {
        viewModelScope.launch {
            wiper.deleteConversation(ConversationEntity.directId(peerId))
            onDone()
        }
    }

    companion object {
        const val ARG_PEER_ID = "peerId"
    }
}

/** contracts/ui-screens.md `contact/{peerId}` (FR-019, FR-020, FR-022). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactScreen(onBack: () -> Unit, onDeleted: () -> Unit, viewModel: ContactViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Contact", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        val s = state ?: return@Scaffold
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.Screen, vertical = Spacing.Default),
            verticalArrangement = Arrangement.spacedBy(Spacing.Default),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (s.nameCollision) NameCollisionBanner(s.displayName)
            ParticipantAvatar(s.displayName, s.peerId, size = Sizes.AvatarLarge, verified = s.verified)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(s.displayName, style = MaterialTheme.typography.headlineSmall)
                Text(s.shortId, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (s.verified) VerifiedChip()

            Card(
                shape = MeshShapes.ProfileCard,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(Spacing.Large),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.Medium),
                ) {
                    Text("Verification code", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Meet in person and check that both phones show the same code.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        s.verificationCode,
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .testTag("verification_code")
                            .semantics { contentDescription = "Verification code ${s.verificationCode}" },
                    )
                    QrCode(s.verificationCode)
                }
            }

            if (!s.verified) {
                PrimaryButton("Codes match: mark as verified", viewModel::markVerified, icon = Icons.Filled.CheckCircle, modifier = Modifier.fillMaxWidth())
            }
            SecondaryButton("Delete conversation", { confirmDelete = true }, icon = Icons.Filled.Delete, destructive = true, modifier = Modifier.fillMaxWidth())
        }
    }
    if (confirmDelete) {
        ConfirmationDialog(
            title = "Delete conversation?",
            body = "All messages with this person are removed from this phone.",
            confirmLabel = "Delete",
            onConfirm = {
                confirmDelete = false
                viewModel.deleteConversation(onDeleted)
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun VerifiedChip() {
    Row(
        Modifier
            .background(MeshTalkTheme.colors.success.copy(alpha = 0.14f), MeshShapes.Chip)
            .padding(horizontal = Spacing.Medium, vertical = 6.dp)
            .testTag("verified"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MeshTalkTheme.colors.success, modifier = Modifier.size(18.dp))
        Text("Verified", style = MaterialTheme.typography.labelLarge, color = MeshTalkTheme.colors.success)
    }
}

/** Always black on white, so other phones can scan it in any theme. */
@Composable
private fun QrCode(content: String) {
    val bitmap = remember(content) {
        val size = 512
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
            for (x in 0 until size) for (y in 0 until size) {
                setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }.asImageBitmap()
    }
    Box(Modifier.background(Color.White, MeshShapes.Card).padding(Spacing.Small)) {
        Image(bitmap = bitmap, contentDescription = "QR code of the verification code", modifier = Modifier.size(184.dp))
    }
}
