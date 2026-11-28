package app.meshtalk.core.sim

import app.meshtalk.core.crypto.IdentityKeys
import app.meshtalk.core.model.MessageId
import app.meshtalk.core.model.PeerId
import app.meshtalk.core.protocol.FrameCodec
import app.meshtalk.core.relay.InMemoryRelayStore
import app.meshtalk.core.routing.Clock
import app.meshtalk.core.routing.IncomingChannel
import app.meshtalk.core.routing.IncomingDirect
import app.meshtalk.core.routing.MeshRouter
import app.meshtalk.core.routing.MessageSink
import app.meshtalk.core.routing.Outbox
import app.meshtalk.core.routing.OutgoingMessage
import app.meshtalk.core.routing.PeerDirectory
import app.meshtalk.core.routing.PeerKeys
import app.meshtalk.core.routing.SeenStore
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

class FakeClock(var now: Long = 1_700_000_000_000L) : Clock {
    override fun now() = now
}

class InMemorySeenStore : SeenStore {
    private val ids = mutableMapOf<MessageId, Long>()
    override suspend fun markSeen(id: MessageId, at: Long) = ids.putIfAbsent(id, at) == null
    override suspend fun hasSeen(id: MessageId) = id in ids
    override suspend fun pruneBefore(before: Long) {
        ids.values.removeAll { it < before }
    }
}

class InMemoryPeerDirectory : PeerDirectory {
    data class Announced(val keys: PeerKeys, val name: String, val hopDistance: Int)

    val announced = mutableListOf<Announced>()
    private val keys = mutableMapOf<PeerId, PeerKeys>()

    fun add(identity: IdentityKeys) {
        keys[identity.peerId] = PeerKeys(identity.peerId, identity.signingPublicKey, identity.agreementPublicKey)
    }

    fun distanceTo(peerId: PeerId): Int? = announced.filter { it.keys.peerId == peerId }.minOfOrNull { it.hopDistance }

    override suspend fun onAnnounce(keys: PeerKeys, displayName: String, hopDistance: Int, at: Long) {
        announced += Announced(keys, displayName, hopDistance)
        this.keys[keys.peerId] = keys
    }

    override suspend fun keysFor(peerId: PeerId) = keys[peerId]
}

/** Stands in for the app's message history: both the [MessageSink] and the [Outbox]. */
class RecordingState : MessageSink, Outbox {
    enum class Status { SENDING, DELIVERED, NOT_DELIVERED }

    val direct = mutableListOf<IncomingDirect>()
    val channel = mutableListOf<IncomingChannel>()
    val acks = mutableListOf<Pair<MessageId, PeerId>>()
    private val own = linkedMapOf<MessageId, Pair<OutgoingMessage, Status>>()

    fun record(out: OutgoingMessage) {
        own[out.messageId] = out to Status.SENDING
    }

    fun status(id: MessageId): Status? = own[id]?.second

    override suspend fun onDirectMessage(message: IncomingDirect) {
        direct += message
    }

    override suspend fun onChannelMessage(message: IncomingChannel) {
        channel += message
    }

    override suspend fun onAck(ackedMessageId: MessageId, from: PeerId, at: Long) {
        acks += ackedMessageId to from
        own[ackedMessageId]?.let { (out, s) -> if (s == Status.SENDING) own[ackedMessageId] = out to Status.DELIVERED }
    }

    override suspend fun pending(now: Long) = own.values
        .filter { (out, s) -> out.expiresAt > now && (out.recipient == null || s == Status.SENDING) }
        .map { it.first }

    override suspend fun expire(now: Long) {
        own.entries.forEach { e ->
            val (out, s) = e.value
            if (out.recipient != null && s == Status.SENDING && out.expiresAt <= now) e.setValue(out to Status.NOT_DELIVERED)
        }
    }

    override suspend fun onOwnChannelSent(id: MessageId) {
        own[id]?.let { (out, _) -> own[id] = out to Status.DELIVERED }
    }
}

class TestNode(val name: String, val network: SimulatedNetwork, clock: Clock) {
    val keys = IdentityKeys.generate()
    val peerId: PeerId get() = keys.peerId
    val peers = InMemoryPeerDirectory()
    val state = RecordingState()
    val seen = InMemorySeenStore()
    val relay = InMemoryRelayStore()
    val transport = network.transport(name)
    val router = MeshRouter(
        transport = transport,
        keys = keys,
        displayName = { name.replaceFirstChar(Char::uppercase) },
        peers = peers,
        sink = state,
        seen = seen,
        relay = relay,
        outbox = state,
        clock = clock,
        announceIntervalMs = null,
        maintenanceIntervalMs = null,
    )

    suspend fun sendDirect(to: TestNode, text: String) = router.sendDirect(to.peerId, text) { state.record(it) }
    suspend fun sendChannel(text: String) = router.sendChannel(text) { state.record(it) }

    /** Pre-shares keys, as if an ANNOUNCE had arrived earlier. */
    fun knows(vararg others: TestNode) = others.forEach { peers.add(it.keys) }

    /** How many frames carrying [id] this node transmitted. */
    fun transmissionsOf(id: MessageId) = transport.sent.count { (_, bytes) ->
        FrameCodec.decode(bytes)?.header?.messageId?.contentEquals(id.bytes) == true
    }
}

class TestMesh(private val scope: TestScope) {
    val network = SimulatedNetwork()
    val clock = FakeClock()
    private val nodes = linkedMapOf<String, TestNode>()

    fun nodes(vararg names: String): List<TestNode> = names.map { node(it) }

    fun node(name: String): TestNode = nodes.getOrPut(name) {
        TestNode(name, network, clock).also { n -> scope.backgroundScope.launch { n.router.run() } }
    }

    fun link(a: TestNode, b: TestNode) = network.link(a.name, b.name)
    fun unlink(a: TestNode, b: TestNode) = network.unlink(a.name, b.name)

    fun line(vararg ns: TestNode) = ns.toList().zipWithNext().forEach { (a, b) -> link(a, b) }

    fun settle() = scope.runCurrent()
}

fun ByteArray.containsSubsequence(needle: ByteArray): Boolean {
    if (needle.isEmpty() || needle.size > size) return false
    outer@ for (i in 0..size - needle.size) {
        for (j in needle.indices) if (this[i + j] != needle[j]) continue@outer
        return true
    }
    return false
}
