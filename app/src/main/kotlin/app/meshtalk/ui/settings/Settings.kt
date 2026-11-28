package app.meshtalk.ui.settings

import android.content.Context
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.meshtalk.ui.components.ConfirmationDialog
import app.meshtalk.ui.components.ParticipantAvatar
import app.meshtalk.ui.components.PrimaryButton
import app.meshtalk.ui.components.SecondaryButton
import app.meshtalk.ui.theme.MeshShapes
import app.meshtalk.ui.theme.Sizes
import app.meshtalk.ui.theme.Spacing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.meshtalk.core.model.DisplayName
import app.meshtalk.core.relay.RelayPolicy
import app.meshtalk.data.db.RelayItemDao
import app.meshtalk.data.identity.IdentityRepository
import app.meshtalk.data.identity.Profile
import app.meshtalk.data.repo.DataWiper
import app.meshtalk.service.MeshService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val identity: IdentityRepository,
    private val wiper: DataWiper,
    relayDao: RelayItemDao,
) : ViewModel() {
    val profile: StateFlow<Profile?> = identity.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val relayBytes: StateFlow<Long> = relayDao.observeTotalBytes().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    /** FR-005: renaming keeps the identity and every conversation. */
    fun rename(name: String) {
        if (DisplayName.validate(name) == null) return
        viewModelScope.launch { identity.setDisplayName(name) }
    }

    /** FR-025: the service keeps running while the app is open; MainActivity stops it on leave. */
    fun setBackgroundRelay(enabled: Boolean) {
        viewModelScope.launch {
            identity.setBackgroundRelayEnabled(enabled)
            if (enabled) MeshService.start(context)
        }
    }

    fun deleteEverything(onDone: () -> Unit) {
        viewModelScope.launch {
            wiper.wipeEverything()
            onDone()
        }
    }
}

fun formatMegabytes(bytes: Long): String = String.format(Locale.US, "%.1f", bytes / (1024.0 * 1024.0))

/** contracts/ui-screens.md `settings` (FR-005, FR-022, FR-025, FR-027). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onWiped: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val relayBytes by viewModel.relayBytes.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var confirmWipe by remember { mutableStateOf(false) }
    LaunchedEffect(profile?.displayName) { profile?.displayName?.let { if (name.isEmpty()) name = it } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = MaterialTheme.typography.headlineMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        val p = profile ?: return@Scaffold
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.Default, vertical = Spacing.Small),
            verticalArrangement = Arrangement.spacedBy(Spacing.Default),
        ) {
            SettingsSection("Profile") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Medium)) {
                    ParticipantAvatar(p.displayName ?: "?", "self:${p.displayName}", size = Sizes.AvatarMedium, highlighted = true)
                    Column {
                        Text(p.displayName ?: "", style = MaterialTheme.typography.titleMedium)
                        Text("Shown to people nearby", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val valid = DisplayName.validate(name) != null
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= DisplayName.MAX_LENGTH * 2) name = it },
                    label = { Text("Display name") },
                    singleLine = true,
                    isError = !valid,
                    shape = MeshShapes.Input,
                    supportingText = { Text("1–${DisplayName.MAX_LENGTH} characters. Your identity and conversations stay the same.") },
                    modifier = Modifier.fillMaxWidth().testTag("settings_name"),
                )
                PrimaryButton("Save name", { viewModel.rename(name) }, enabled = valid && name.trim() != p.displayName, modifier = Modifier.fillMaxWidth())
            }

            SettingsSection("Relaying") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Relay in the background", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Keeps passing messages along when MeshTalk is closed. Turn off to save battery; " +
                                "then MeshTalk only connects while it is open.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = p.backgroundRelayEnabled,
                        onCheckedChange = viewModel::setBackgroundRelay,
                        modifier = Modifier.padding(start = Spacing.Small).testTag("settings_background"),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                val capMb = RelayPolicy.CAP_BYTES / (1024 * 1024)
                Text(
                    "Relay storage used: ${formatMegabytes(relayBytes)} MB of $capMb",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("relay_usage"),
                )
                LinearProgressIndicator(
                    progress = { (relayBytes.toFloat() / RelayPolicy.CAP_BYTES).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Text(
                    "Messages your phone carries for others. When full, the oldest are dropped. Your own messages don't count.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SettingsSection("Danger zone", danger = true) {
                Text(
                    "Erase your identity, contacts, verifications and all messages from this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SecondaryButton("Delete all data", { confirmWipe = true }, icon = Icons.Filled.Delete, destructive = true, modifier = Modifier.fillMaxWidth())
            }
        }
    }
    if (confirmWipe) {
        ConfirmationDialog(
            title = "Delete everything?",
            body = "Your identity, contacts, verifications and all messages are erased from this phone. This can't be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                confirmWipe = false
                viewModel.deleteEverything(onWiped)
            },
            onDismiss = { confirmWipe = false },
        )
    }
}

@Composable
private fun SettingsSection(title: String, danger: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Small)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = Spacing.ExtraSmall).semantics { heading() },
        )
        Card(
            shape = MeshShapes.Card,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(Spacing.Default), verticalArrangement = Arrangement.spacedBy(Spacing.Medium), content = content)
        }
    }
}
