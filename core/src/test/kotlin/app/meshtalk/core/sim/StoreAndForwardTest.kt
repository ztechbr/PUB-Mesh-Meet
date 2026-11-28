package app.meshtalk.core.sim

import app.meshtalk.core.routing.MeshRouter
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** T045: FR-012 store-and-forward and 24-hour expiry. */
class StoreAndForwardTest {

    @Test
    fun `a carrier delivers to someone who was unreachable, and the ACK finds its way back`() = runTest {
        val mesh = TestMesh(this)
        val (ana, ben, cy) = mesh.nodes("ana", "ben", "cy")
        ana.knows(cy)
        cy.knows(ana)
        mesh.settle()

        mesh.link(ana, ben)
        mesh.settle()
        val out = ana.sendDirect(cy, "see you later")
        mesh.settle()
        assertNotNull(ben.relay.get(out.messageId), "Ben carries the sealed message")
        assertTrue(cy.state.direct.isEmpty())

        // Ben walks over to Cy.
        mesh.unlink(ana, ben)
        mesh.link(ben, cy)
        mesh.settle()
        assertEquals("see you later", cy.state.direct.single().text)
        assertNull(ben.relay.get(out.messageId), "Cy's ACK cleared Ben's copy")
        assertEquals(RecordingState.Status.SENDING, ana.state.status(out.messageId))

        // Ben walks back to Ana, carrying the ACK.
        mesh.unlink(ben, cy)
        mesh.link(ana, ben)
        mesh.settle()
        assertEquals(RecordingState.Status.DELIVERED, ana.state.status(out.messageId))
        assertEquals(1, cy.state.direct.size)
    }

    @Test
    fun `sender's own pending message is offered to new neighbours`() = runTest {
        val mesh = TestMesh(this)
        val (ana, cy) = mesh.nodes("ana", "cy")
        ana.knows(cy)
        cy.knows(ana)
        mesh.settle()

        val out = ana.sendDirect(cy, "queued while alone")
        mesh.settle()
        mesh.link(ana, cy)
        mesh.settle()

        assertEquals("queued while alone", cy.state.direct.single().text)
        assertEquals(RecordingState.Status.DELIVERED, ana.state.status(out.messageId))
    }

    @Test
    fun `after 24 hours an undelivered message becomes Not delivered and relays drop it`() = runTest {
        val mesh = TestMesh(this)
        val (ana, ben, dan) = mesh.nodes("ana", "ben", "dan")
        ana.knows(dan)
        mesh.settle()
        mesh.link(ana, ben)
        mesh.settle()

        val out = ana.sendDirect(dan, "anyone?")
        mesh.settle()
        assertNotNull(ben.relay.get(out.messageId))

        mesh.clock.now += MeshRouter.LIFETIME_MS + 1
        ana.router.maintenance()
        ben.router.maintenance()

        assertEquals(RecordingState.Status.NOT_DELIVERED, ana.state.status(out.messageId))
        assertNull(ben.relay.get(out.messageId))

        // Expired copies are no longer offered or accepted.
        mesh.link(ben, dan)
        mesh.settle()
        assertTrue(dan.state.direct.isEmpty())
    }
}
