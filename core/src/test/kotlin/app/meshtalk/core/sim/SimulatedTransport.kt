package app.meshtalk.core.sim

import app.meshtalk.core.transport.LinkEvent
import app.meshtalk.core.transport.Transport
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/** An in-memory radio neighbourhood. Nodes only hear nodes they are linked to. */
class SimulatedNetwork {
    private val nodes = mutableMapOf<String, SimulatedTransport>()
    private val links = mutableSetOf<Set<String>>()

    fun transport(name: String): SimulatedTransport =
        nodes.getOrPut(name) { SimulatedTransport(name, this) }

    fun link(a: String, b: String) {
        if (links.add(setOf(a, b))) {
            transport(a).emit(LinkEvent.Connected(b))
            transport(b).emit(LinkEvent.Connected(a))
        }
    }

    fun unlink(a: String, b: String) {
        if (links.remove(setOf(a, b))) {
            transport(a).emit(LinkEvent.Disconnected(b))
            transport(b).emit(LinkEvent.Disconnected(a))
        }
    }

    fun isLinked(a: String, b: String) = setOf(a, b) in links

    internal fun deliver(from: String, to: String, bytes: ByteArray) {
        check(isLinked(from, to)) { "$from is not linked to $to" }
        nodes.getValue(to).emit(LinkEvent.Received(from, bytes.copyOf()))
    }
}

class SimulatedTransport(val name: String, private val network: SimulatedNetwork) : Transport {
    private val channel = Channel<LinkEvent>(Channel.UNLIMITED)
    val sent = mutableListOf<Pair<String, ByteArray>>()

    override val events: Flow<LinkEvent> = channel.receiveAsFlow()

    override suspend fun start(localEndpointName: String) = Unit
    override suspend fun stop() = Unit

    override suspend fun send(linkId: String, bytes: ByteArray) {
        sent += linkId to bytes
        network.deliver(name, linkId, bytes)
    }

    internal fun emit(event: LinkEvent) {
        channel.trySend(event)
    }
}

/** Topology helpers for multi-hop scenarios. */
object MeshTopology {
    fun line(network: SimulatedNetwork, vararg names: String) {
        names.toList().zipWithNext().forEach { (a, b) -> network.link(a, b) }
    }

    fun star(network: SimulatedNetwork, hub: String, vararg leaves: String) {
        leaves.forEach { network.link(hub, it) }
    }
}
