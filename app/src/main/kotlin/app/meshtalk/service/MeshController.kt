package app.meshtalk.service

import android.content.Context
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import app.meshtalk.core.routing.Clock
import app.meshtalk.core.routing.MeshRouter
import app.meshtalk.core.transport.Transport
import app.meshtalk.data.identity.IdentityRepository
import app.meshtalk.data.repo.MessageRepository
import app.meshtalk.data.repo.PeerRepository
import app.meshtalk.data.repo.RoomRelayStore
import app.meshtalk.data.repo.RoomSeenStore
import app.meshtalk.debug.DebugSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Owns the transport + router lifecycle. Started and stopped by [MeshService]. */
@Singleton
class MeshController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val identity: IdentityRepository,
    private val transport: Transport,
    private val peers: PeerRepository,
    private val messages: dagger.Lazy<MessageRepository>,
    private val seen: RoomSeenStore,
    private val relay: RoomRelayStore,
    private val clock: Clock,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _router = MutableStateFlow<MeshRouter?>(null)
    private var job: Job? = null
    private var observingLifecycle = false

    @Volatile
    private var displayName = "MeshTalk"

    val router: StateFlow<MeshRouter?> = _router.asStateFlow()

    fun currentRouter(): MeshRouter? = _router.value

    @Synchronized
    fun start() {
        observeAppVisibility()
        if (job?.isActive == true) return
        job = scope.launch {
            launch { identity.profile.collect { p -> p.displayName?.let { displayName = it } } }
            val keys = identity.keys()
            val sink = messages.get()
            val router = MeshRouter(
                transport = transport,
                keys = keys,
                displayName = { displayName },
                peers = peers,
                sink = sink,
                seen = seen,
                relay = relay,
                outbox = sink,
                clock = clock,
                lifetimeMs = { DebugSettings.lifetimeMs(context) },
            )
            _router.value = router
            try {
                transport.start(keys.peerId.hex)
                router.maintenance()
                router.run()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.e(TAG, "Mesh stopped unexpectedly", e)
            } finally {
                _router.value = null
                withContext(NonCancellable) { transport.stop() }
            }
        }
    }

    /** Restarts advertising/discovery, e.g. after permissions were granted or radios turned on. */
    fun refreshTransport() {
        scope.launch {
            if (job?.isActive == true) transport.start(identity.keys().peerId.hex)
        }
    }

    @Synchronized
    fun stop() {
        job?.cancel()
        job = null
    }

    /** research.md R7: continuous discovery while the app is visible, duty-cycled otherwise. */
    private fun observeAppVisibility() {
        if (observingLifecycle) return
        observingLifecycle = true
        scope.launch(Dispatchers.Main) {
            ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) = transport.setLowPower(false)
                override fun onStop(owner: LifecycleOwner) = transport.setLowPower(true)
            })
        }
    }

    private companion object {
        const val TAG = "MeshController"
    }
}
