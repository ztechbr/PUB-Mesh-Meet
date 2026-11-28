package app.meshtalk.core.sim

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** T044: FR-015 hop limit and FR-016 de-duplication. */
class HopLimitAndDedupTest {

    @Test
    fun `a message crosses at most 7 relaying devices`() = runTest {
        val mesh = TestMesh(this)
        val n = mesh.nodes(*Array(10) { "n$it" })
        mesh.settle()
        mesh.line(*n.toTypedArray())
        mesh.settle()

        // Presence: n8 is 8 hops from n0 (7 relays); n9 is out of reach.
        assertEquals(8, n[0].peers.distanceTo(n[8].peerId))
        assertNull(n[0].peers.distanceTo(n[9].peerId))

        n[0].knows(n[9])
        n[9].knows(n[0])

        val toN8 = n[0].sendDirect(n[8], "seven relays")
        val toN9 = n[0].sendDirect(n[9], "eight relays")
        mesh.settle()

        assertEquals(listOf("seven relays"), n[8].state.direct.map { it.text })
        assertEquals(RecordingState.Status.DELIVERED, n[0].state.status(toN8.messageId))
        assertTrue(n[9].state.direct.isEmpty(), "8 relays exceeds the limit")
        assertEquals(RecordingState.Status.SENDING, n[0].state.status(toN9.messageId))
        assertEquals(0, n[8].transmissionsOf(toN9.messageId), "n8 receives with 0 hops left and must not forward")
    }

    @Test
    fun `in a ring each node handles a packet once and the recipient sees it once`() = runTest {
        val mesh = TestMesh(this)
        val r = mesh.nodes(*Array(6) { "r$it" })
        mesh.settle()
        mesh.line(*r.toTypedArray())
        mesh.link(r[5], r[0])
        mesh.settle()

        val out = r[0].sendDirect(r[3], "around the ring")
        mesh.settle()

        assertEquals(1, r[3].state.direct.size)
        for (node in r) {
            // Each node sends the packet at most once per link (2 links in a ring).
            assertTrue(node.transmissionsOf(out.messageId) <= 2, "${node.name} sent it ${node.transmissionsOf(out.messageId)} times")
        }
    }
}
