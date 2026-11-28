package app.meshtalk.core.transport

import kotlinx.coroutines.flow.Flow

/**
 * Direct, one-hop links to neighbouring devices (research.md R1).
 * Multi-hop delivery is the router's job, never the transport's.
 */
interface Transport {
    /** Events for every link. Collected by exactly one router. */
    val events: Flow<LinkEvent>

    /** Starts advertising and discovering. [localEndpointName] is shown to neighbours during discovery. */
    suspend fun start(localEndpointName: String)

    suspend fun stop()

    /** Sends to one directly linked neighbour. Throws if the link is gone. */
    suspend fun send(linkId: String, bytes: ByteArray)

    /**
     * research.md R7: in low-power mode discovery is duty-cycled; links and advertising stay up.
     * Transports without such a mode ignore it.
     */
    fun setLowPower(lowPower: Boolean) = Unit
}

sealed interface LinkEvent {
    val linkId: String

    data class Connected(override val linkId: String) : LinkEvent
    data class Disconnected(override val linkId: String) : LinkEvent
    class Received(override val linkId: String, val bytes: ByteArray) : LinkEvent
}
