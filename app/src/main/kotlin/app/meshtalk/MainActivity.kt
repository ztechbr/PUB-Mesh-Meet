package app.meshtalk

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.meshtalk.data.identity.IdentityRepository
import app.meshtalk.debug.DebugSettings
import app.meshtalk.service.MeshService
import app.meshtalk.system.MeshPermissions
import app.meshtalk.system.SystemIssue
import app.meshtalk.system.SystemStatusMonitor
import app.meshtalk.ui.navigation.MeshTalkNavHost
import app.meshtalk.ui.theme.MeshTalkTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var identity: IdentityRepository
    @Inject lateinit var status: SystemStatusMonitor

    private val pendingConversation = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readIntent(intent)
        setContent {
            MeshTalkTheme {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    val profile by identity.profile.collectAsStateWithLifecycle(initialValue = null)
                    val issue by status.issue.collectAsStateWithLifecycle()
                    val pending by pendingConversation.collectAsStateWithLifecycle()
                    val loaded = profile ?: return@Box
                    // A new NavHost (fresh back stack) whenever onboarding state flips, e.g. after "Delete all data".
                    key(loaded.onboardingCompleted) {
                    MeshTalkNavHost(
                        onboardingCompleted = loaded.onboardingCompleted,
                        issue = issue,
                        onIssueAction = ::onIssueAction,
                        onPermissionsAnswered = { status.refresh() },
                        onOnboardingFinished = ::startMeshIfReady,
                        pendingConversationId = pending,
                        onPendingConversationConsumed = { pendingConversation.value = null },
                        onDataWiped = { status.refresh() },
                    )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        startMeshIfReady()
    }

    override fun onStop() {
        super.onStop()
        // FR-025: with background relaying off, the mesh only runs while the app is open.
        lifecycleScope.launch {
            if (!identity.profile.first().backgroundRelayEnabled) MeshService.stop(this@MainActivity)
        }
    }

    private fun startMeshIfReady() {
        status.refresh()
        lifecycleScope.launch {
            val profile = identity.profile.first()
            if (profile.onboardingCompleted && MeshPermissions.missingForMesh(this@MainActivity).isEmpty() &&
                status.issue.value != SystemIssue.PLAY_SERVICES_MISSING
            ) {
                MeshService.start(this@MainActivity)
            }
        }
    }

    private fun onIssueAction(issue: SystemIssue) {
        val intent = when (issue) {
            SystemIssue.PERMISSIONS_MISSING ->
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            SystemIssue.RADIOS_OFF ->
                if (!status.bluetoothOn()) Intent(Settings.ACTION_BLUETOOTH_SETTINGS) else Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            SystemIssue.PLAY_SERVICES_MISSING, SystemIssue.STORAGE_LOW -> return
        }
        runCatching { startActivity(intent) }
    }

    private fun readIntent(intent: Intent?) {
        DebugSettings.readFrom(this, intent)
        intent?.getStringExtra(EXTRA_CONVERSATION_ID)?.let { pendingConversation.value = it }
    }

    companion object {
        const val EXTRA_CONVERSATION_ID = "app.meshtalk.extra.CONVERSATION_ID"
    }
}
