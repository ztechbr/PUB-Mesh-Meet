package app.meshtalk.core.sim

import app.meshtalk.core.transport.LinkEvent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class SimulatedTransportTest {

    @Test
    fun `linking emits Connected on both sides`() = runTest {
        val net = SimulatedNetwork()
        net.link("a", "b")
        assertEquals(LinkEvent.Connected("b"), net.transport("a").events.first())
        assertEquals(LinkEvent.Connected("a"), net.transport("b").events.first())
    }

    @Test
    fun `bytes reach linked neighbours only`() = runTest {
        val net = SimulatedNetwork()
        MeshTopology.line(net, "a", "b", "c")
        net.transport("a").send("b", byteArrayOf(1, 2, 3))

        val bEvents = net.transport("b").events.take(3).toList() // Connected a, Connected c, Received
        val received = bEvents.filterIsInstance<LinkEvent.Received>().single()
        assertEquals("a", received.linkId)
        assertArrayEquals(byteArrayOf(1, 2, 3), received.bytes)

        assertFalse(net.isLinked("a", "c"))
        assertThrows<IllegalStateException> { net.transport("a").send("c", byteArrayOf(9)) }
    }

    @Test
    fun `unlinking emits Disconnected and blocks delivery`() = runTest {
        val net = SimulatedNetwork()
        net.link("a", "b")
        net.unlink("a", "b")
        val events = net.transport("a").events.take(2).toList()
        assertEquals(listOf(LinkEvent.Connected("b"), LinkEvent.Disconnected("b")), events)
        assertTrue(runCatching { net.transport("a").send("b", byteArrayOf(1)) }.isFailure)
    }
}
