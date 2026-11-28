package app.meshtalk.service

import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import app.meshtalk.data.identity.IdentityRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * research.md R7 / FR-024: a foreground service keeps links and relaying alive while the app is
 * closed, with an ongoing notification that has a Stop action (FR-025).
 */
@AndroidEntryPoint
class MeshService : LifecycleService() {
    @Inject lateinit var controller: MeshController
    @Inject lateinit var identity: IdentityRepository
    @Inject lateinit var notifications: Notifications

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        if (intent?.action == ACTION_STOP) {
            lifecycleScope.launch {
                identity.setBackgroundRelayEnabled(false)
                controller.stop()
                stopSelf()
            }
            return START_NOT_STICKY
        }

        try {
            ServiceCompat.startForeground(
                this,
                Notifications.RELAY_NOTIFICATION_ID,
                notifications.relayNotification(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Could not start in the foreground", e)
            stopSelf()
            return START_NOT_STICKY
        }

        controller.start()
        controller.refreshTransport()
        return START_STICKY
    }

    override fun onDestroy() {
        controller.stop()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MeshService"
        const val ACTION_STOP = "app.meshtalk.action.STOP_RELAYING"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, MeshService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MeshService::class.java))
        }
    }
}
