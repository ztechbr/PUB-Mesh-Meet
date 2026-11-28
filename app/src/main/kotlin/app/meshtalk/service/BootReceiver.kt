package app.meshtalk.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.meshtalk.data.identity.IdentityRepository
import app.meshtalk.system.MeshPermissions
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** research.md R7: after a reboot, relaying resumes only if the user left it on (FR-025). */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var identity: IdentityRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                val profile = identity.profile.first()
                if (profile.onboardingCompleted && profile.backgroundRelayEnabled &&
                    MeshPermissions.missingForMesh(context).isEmpty()
                ) {
                    MeshService.start(context)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
