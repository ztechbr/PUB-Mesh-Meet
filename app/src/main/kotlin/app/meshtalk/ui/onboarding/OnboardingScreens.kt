package app.meshtalk.ui.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.meshtalk.core.model.DisplayName
import app.meshtalk.system.MeshPermissions

@Composable
private fun OnboardingScaffold(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        content()
    }
}

// ---- onboarding/name (FR-003, FR-006) -----------------------------------------------------------

@Composable
fun NameScreen(onContinue: () -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    NameContent(
        name = state.name,
        shortId = state.shortId,
        isValid = state.isNameValid,
        onNameChange = viewModel::onNameChange,
        onContinue = { viewModel.saveName(onContinue) },
    )
}

@Composable
fun NameContent(
    name: String,
    shortId: String,
    isValid: Boolean,
    onNameChange: (String) -> Unit,
    onContinue: () -> Unit,
) {
    OnboardingScaffold("Choose a name") {
        Text("People nearby will see this name. No account, no internet: just you and the people around you.")
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("Display name") },
            singleLine = true,
            isError = name.isNotEmpty() && !isValid,
            supportingText = { Text("1–${DisplayName.MAX_LENGTH} characters") },
            modifier = Modifier.fillMaxWidth().testTag("name_field"),
        )
        if (shortId.isNotEmpty()) {
            Text(
                "Others will see you as ${name.trim().ifEmpty { "…" }} $shortId",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Button(onClick = onContinue, enabled = isValid, modifier = Modifier.fillMaxWidth().testTag("continue")) {
            Text("Continue")
        }
    }
}

// ---- onboarding/permissions (FR-026) ------------------------------------------------------------

@Composable
fun PermissionsScreen(onDone: () -> Unit) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onDone() }
    OnboardingScaffold("Find people nearby") {
        Text("MeshTalk connects phones directly over Bluetooth and Wi-Fi. Android asks for a few permissions first:")
        PermissionReason("Nearby devices", "To find, connect to and pass messages between phones around you.")
        PermissionReason("Location", "Android needs it to scan for nearby devices. MeshTalk never reads or shares where you are.")
        PermissionReason("Notifications", "To tell you about new messages and show that relaying is running.")
        Button(
            onClick = { launcher.launch(MeshPermissions.toRequest().toTypedArray()) },
            modifier = Modifier.fillMaxWidth().testTag("grant"),
        ) { Text("Grant") }
        TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Not now") }
    }
}

@Composable
private fun PermissionReason(title: String, reason: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---- onboarding/background (FR-024, FR-025) -----------------------------------------------------

@Composable
fun BackgroundScreen(onDone: () -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OnboardingScaffold("Help the mesh") {
        Text(
            "When MeshTalk keeps running in the background, your phone passes messages along for others, " +
                "even when the app is closed. The more phones relay, the further messages travel.",
        )
        Text(
            "While it runs you'll see a \"MeshTalk is relaying messages\" notification. " +
                "You can stop it there or in Settings at any time.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Relay in the background", modifier = Modifier.weight(1f))
            Switch(
                checked = state.backgroundRelayEnabled,
                onCheckedChange = viewModel::onBackgroundRelayChange,
                modifier = Modifier.testTag("background_switch"),
            )
        }
        Spacer(Modifier.padding(4.dp))
        Button(onClick = { viewModel.finish(onDone) }, modifier = Modifier.fillMaxWidth()) { Text("Continue") }
    }
}
