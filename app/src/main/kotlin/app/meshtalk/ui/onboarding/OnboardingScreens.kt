package app.meshtalk.ui.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.meshtalk.R
import app.meshtalk.core.model.DisplayName
import app.meshtalk.system.MeshPermissions
import app.meshtalk.ui.components.ParticipantAvatar
import app.meshtalk.ui.components.PrimaryButton
import app.meshtalk.ui.theme.MeshShapes
import app.meshtalk.ui.theme.MeshTalkTheme
import app.meshtalk.ui.theme.Spacing

private const val STEPS = 3

/** Shared layout: subtle hero gradient, step indicator, large headline, content, actions at the bottom. */
@Composable
private fun OnboardingScaffold(
    step: Int,
    title: String,
    body: String,
    hero: @Composable () -> Unit,
    actions: @Composable () -> Unit,
    content: @Composable () -> Unit = {},
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    // Surface sets the content colour, so text is readable on the dark background.
    androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize().background(MeshTalkTheme.colors.heroGradient)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.Large, vertical = Spacing.Default),
            verticalArrangement = Arrangement.spacedBy(Spacing.Default),
        ) {
            StepIndicator(step)
            Spacer(Modifier.height(Spacing.Small))
            AnimatedVisibility(shown, enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 6 }) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.Default)) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { hero() }
                    Text(title, style = MaterialTheme.typography.displaySmall)
                    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    content()
                }
            }
            Spacer(Modifier.weight(1f))
            actions()
        }
    }
    }
}

@Composable
private fun StepIndicator(step: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "Step $step of $STEPS" },
    ) {
        (1..STEPS).forEach { i ->
            val width by animateDpAsState(if (i == step) 28.dp else 8.dp, tween(250), label = "step")
            Box(
                Modifier
                    .height(8.dp)
                    .width(width)
                    .background(
                        if (i <= step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        MeshShapes.Pill,
                    ),
            )
        }
    }
}

@Composable
private fun LogoHero() {
    Box(
        Modifier.size(120.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = "MeshTalk logo", modifier = Modifier.size(132.dp))
    }
}

@Composable
private fun IconHero(icon: ImageVector) {
    Box(
        Modifier.size(104.dp).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(48.dp))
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
    OnboardingScaffold(
        step = 1,
        title = "Choose a name",
        body = "People nearby will see this name. No account, no internet: just you and the people around you.",
        hero = { LogoHero() },
        actions = {
            PrimaryButton("Continue", onContinue, enabled = isValid, modifier = Modifier.fillMaxWidth().testTag("continue"))
        },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("Display name") },
            singleLine = true,
            isError = name.isNotEmpty() && !isValid,
            supportingText = { Text("1–${DisplayName.MAX_LENGTH} characters") },
            shape = MeshShapes.Input,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
            modifier = Modifier.fillMaxWidth().testTag("name_field"),
        )
        if (shortId.isNotEmpty()) {
            Card(
                shape = MeshShapes.Card,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(Spacing.Medium),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
                ) {
                    ParticipantAvatar(name.trim().ifEmpty { "?" }, shortId, size = 44.dp)
                    Text(
                        "Others will see you as ${name.trim().ifEmpty { "…" }} $shortId",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

// ---- onboarding/permissions (FR-026) ------------------------------------------------------------

@Composable
fun PermissionsScreen(onDone: () -> Unit) {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onDone() }
    OnboardingScaffold(
        step = 2,
        title = "Find people nearby",
        body = "MeshTalk connects phones directly over Bluetooth and Wi-Fi. Android asks for a few permissions first:",
        hero = { IconHero(Icons.Filled.Person) },
        actions = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.Small)) {
                PrimaryButton(
                    "Grant",
                    onClick = { launcher.launch(MeshPermissions.toRequest().toTypedArray()) },
                    modifier = Modifier.fillMaxWidth().testTag("grant"),
                )
                TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Not now") }
            }
        },
    ) {
        PermissionReason(Icons.Filled.Person, "Nearby devices", "To find, connect to and pass messages between phones around you.")
        PermissionReason(Icons.Filled.LocationOn, "Location", "Android needs it to scan for nearby devices. MeshTalk never reads or shares where you are.")
        PermissionReason(Icons.Filled.Notifications, "Notifications", "To tell you about new messages and show that relaying is running.")
    }
}

@Composable
private fun PermissionReason(icon: ImageVector, title: String, reason: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Medium), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceVariant, MeshShapes.Input),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---- onboarding/background (FR-024, FR-025) -----------------------------------------------------

@Composable
fun BackgroundScreen(onDone: () -> Unit, viewModel: OnboardingViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    OnboardingScaffold(
        step = 3,
        title = "Help the mesh",
        body = "When MeshTalk keeps running in the background, your phone passes messages along for others, " +
            "even when the app is closed. The more phones relay, the further messages travel.",
        hero = { IconHero(Icons.Filled.Notifications) },
        actions = { PrimaryButton("Continue", { viewModel.finish(onDone) }, modifier = Modifier.fillMaxWidth()) },
    ) {
        Card(
            shape = MeshShapes.Card,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(Spacing.Default), verticalArrangement = Arrangement.spacedBy(Spacing.Small)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Relay in the background", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Switch(
                        checked = state.backgroundRelayEnabled,
                        onCheckedChange = viewModel::onBackgroundRelayChange,
                        colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.testTag("background_switch"),
                    )
                }
                Text(
                    "While it runs you'll see a \"MeshTalk is relaying messages\" notification. " +
                        "You can stop it there or in Settings at any time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
