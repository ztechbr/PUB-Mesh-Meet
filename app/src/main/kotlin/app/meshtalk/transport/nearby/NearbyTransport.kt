package app.meshtalk.transport.nearby

import android.content.Context
import android.util.Log
import app.meshtalk.core.transport.LinkEvent
import app.meshtalk.core.transport.Transport
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * research.md R1: Google Nearby Connections with P2P_CLUSTER (many-to-many links), fully offline.
 * Each Nearby endpoint id is used as the [LinkEvent.linkId].
 */
@Singleton
class NearbyTransport @Inject constructor(
    @ApplicationContext context: Context,
) : Transport {
    private val client = Nearby.getConnectionsClient(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val channel = Channel<LinkEvent>(Channel.UNLIMITED)
    private val connected = ConcurrentHashMap.newKeySet<String>()
    private val pending = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var localName: String = ""

    @Volatile
    private var running = false
    private var dutyCycle: Job? = null

    override val events: Flow<LinkEvent> = channel.receiveAsFlow()

    /** Idempotent: restarts advertising and discovery, keeping existing links. */
    override suspend fun start(localEndpointName: String) {
        localName = localEndpointName
        running = true
        client.stopAdvertising()
        client.startAdvertising(
            localEndpointName,
            SERVICE_ID,
            lifecycleCallback,
            AdvertisingOptions.Builder().setStrategy(STRATEGY).build(),
        ).addOnFailureListener { Log.w(TAG, "Advertising failed", it) }
        if (dutyCycle?.isActive != true) restartDiscovery()
    }

    /** research.md R7: discover 20 s of every 60 s while in the background; links stay up. */
    @Synchronized
    override fun setLowPower(lowPower: Boolean) {
        dutyCycle?.cancel()
        dutyCycle = null
        if (!running) return
        if (!lowPower) {
            restartDiscovery()
            return
        }
        dutyCycle = scope.launch {
            while (isActive) {
                restartDiscovery()
                delay(DISCOVERY_ON_MS)
                client.stopDiscovery()
                delay(DISCOVERY_PERIOD_MS - DISCOVERY_ON_MS)
            }
        }
    }

    private fun restartDiscovery() {
        client.stopDiscovery()
        client.startDiscovery(
            SERVICE_ID,
            discoveryCallback,
            DiscoveryOptions.Builder().setStrategy(STRATEGY).build(),
        ).addOnFailureListener { Log.w(TAG, "Discovery failed", it) }
    }

    override suspend fun stop() {
        running = false
        dutyCycle?.cancel()
        dutyCycle = null
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
        connected.toList().forEach { linkLost(it) }
        pending.clear()
    }

    override suspend fun send(linkId: String, bytes: ByteArray) {
        check(linkId in connected) { "Not connected to $linkId" }
        client.sendPayload(linkId, Payload.fromBytes(bytes))
            .addOnFailureListener { Log.w(TAG, "Send to $linkId failed", it) }
    }

    private fun requestConnection(endpointId: String) {
        if (endpointId in connected || !pending.add(endpointId)) return
        client.requestConnection(localName, endpointId, lifecycleCallback)
            .addOnFailureListener {
                Log.d(TAG, "Connection request to $endpointId failed: ${it.message}")
                pending.remove(endpointId)
            }
    }

    private fun linkLost(endpointId: String) {
        pending.remove(endpointId)
        if (connected.remove(endpointId)) channel.trySend(LinkEvent.Disconnected(endpointId))
    }

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (info.serviceId != SERVICE_ID) return
            // Both sides discover each other. The lower name asks first; the other side asks only
            // if no link appeared after a while, so simultaneous requests are rare.
            if (localName < info.endpointName) {
                requestConnection(endpointId)
            } else {
                scope.launch {
                    delay(FALLBACK_REQUEST_DELAY_MS)
                    requestConnection(endpointId)
                }
            }
        }

        override fun onEndpointLost(endpointId: String) = Unit
    }

    private val lifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            // Every MeshTalk device may link. Trust is end-to-end (signatures + encryption), not per link.
            client.acceptConnection(endpointId, payloadCallback)
                .addOnFailureListener { Log.w(TAG, "Accept $endpointId failed", it) }
        }

        override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
            pending.remove(endpointId)
            if (resolution.status.isSuccess && connected.add(endpointId)) {
                channel.trySend(LinkEvent.Connected(endpointId))
            }
        }

        override fun onDisconnected(endpointId: String) = linkLost(endpointId)
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val bytes = payload.asBytes() ?: return
            channel.trySend(LinkEvent.Received(endpointId, bytes))
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    private companion object {
        const val TAG = "NearbyTransport"
        const val SERVICE_ID = "app.meshtalk.v1"
        val STRATEGY: Strategy = Strategy.P2P_CLUSTER
        const val FALLBACK_REQUEST_DELAY_MS = 8_000L
        const val DISCOVERY_ON_MS = 20_000L
        const val DISCOVERY_PERIOD_MS = 60_000L
    }
}
