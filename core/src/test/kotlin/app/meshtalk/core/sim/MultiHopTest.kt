package app.meshtalk.core.sim

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** T043: User Story 2 — a message reaches someone out of direct range through a relay. */
class MultiHopTest {

    @Test
    fun `A reaches C through B, B cannot read it, ACK comes back`() = runTest {
        val mesh = TestMesh(this)
        val (ana, ben, cy) = mesh.nodes("ana", "ben", "cy")
        mesh.settle()
        mesh.line(ana, ben, cy)
        mesh.settle()

        // Presence floods too: Ana sees Cy two hops away (Relayed).
        assertEquals(2, ana.peers.distanceTo(cy.peerId))
        assertEquals(1, ana.peers.distanceTo(ben.peerId))

        val out = ana.sendDirect(cy, "hello through ben")
        mesh.settle()

        assertEquals("hello through ben", cy.state.direct.single().text)
        assertTrue(ben.state.direct.isEmpty(), "relay must not see the message (FR-014)")
        assertEquals(RecordingState.Status.DELIVERED, ana.state.status(out.messageId))

        // FR-010 / SC-007: nothing Ben sent or stored contains the plaintext.
        val plaintext = "hello through ben".toByteArray()
        assertFalse(ben.transport.sent.any { it.second.containsSubsequence(plaintext) })
        assertFalse(ben.relay.all().any { it.frameBytes.containsSubsequence(plaintext) })

        // FR-023: the ACK passing through Ben removed the relayed copy.
        assertNull(ben.relay.get(out.messageId))
        // Packets addressed to Cy are never put in Cy's own relay store.
        assertNull(cy.relay.get(out.messageId))
    }
}
