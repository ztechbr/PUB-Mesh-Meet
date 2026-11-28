package app.meshtalk.core.routing

import app.meshtalk.core.model.MessageId
import app.meshtalk.core.protocol.DirectBody
import app.meshtalk.core.protocol.Frame
import app.meshtalk.core.protocol.FrameCodec
import app.meshtalk.core.protocol.FrameType
import app.meshtalk.core.sim.RecordingState
import app.meshtalk.core.sim.TestMesh
import app.meshtalk.core.transport.LinkEvent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** T028: User Story 1 over directly linked nodes. */
class DirectMessagingTest {

    @Test
    fun `linked nodes discover each other as direct peers`() = runTest {
        val mesh = TestMesh(this)
        val (ana, ben) = mesh.nodes("ana", "ben")
        mesh.settle()
        mesh.link(ana, ben)
        mesh.settle()

        val seenByAna = ana.peers.announced.single()
        assertEquals(ben.peerId, seenByAna.keys.peerId)
        assertEquals("Ben", seenByAna.name)
        assertEquals(1, seenByAna.hopDistance)
        assertEquals(1, ben.peers.announced.single().hopDistance)
    }

    @Test
    fun `direct message is decrypted by recipient and acked back`() = runTest {
        val mesh = TestMesh(this)
        val (ana, ben) = mesh.nodes("ana", "ben")
        mesh.settle()
        mesh.link(ana, ben)
        mesh.settle()

        var persistedBeforeSend: OutgoingMessage? = null
        val out = ana.router.sendDirect(ben.peerId, " hello ") {
            persistedBeforeSend = it
            ana.state.record(it)
        }
        mesh.settle()

        assertEquals(out, persistedBeforeSend)
        assertEquals("hello", out.text)
        val received = ben.state.direct.single()
        assertEquals(out.messageId, received.messageId)
        assertEquals(ana.peerId, received.from)
        assertEquals("hello", received.text)
        assertEquals(out.createdAt + MeshRouter.LIFETIME_MS, received.expiresAt)

        assertEquals(out.messageId to ben.peerId, ana.state.acks.single())
        assertEquals(RecordingState.Status.DELIVERED, ana.state.status(out.messageId))
    }

    @Test
    fun `duplicate delivery is shown once`() = runTest {
        val mesh = TestMesh(this)
        val (ana, ben) = mesh.nodes("ana", "ben")
        mesh.settle()
        mesh.link(ana, ben)
        mesh.settle()
        ana.sendDirect(ben, "once")
        mesh.settle()
        val frame = ana.transport.sent.last { FrameCodec.decode(it.second)?.type == FrameType.DIRECT }.second
        ben.router.handle(LinkEvent.Received(ana.name, frame))
        assertEquals(1, ben.state.direct.size)
    }

    @Test
    fun `forged or tampered direct frames are dropped`() = runTest {
        val mesh = TestMesh(this)
        val (ana, ben, eve) = mesh.nodes("ana", "ben", "eve")
        mesh.settle()
        mesh.link(ana, ben)
        mesh.link(eve, ben)
        mesh.settle()

        ana.sendDirect(ben, "real")
        mesh.settle()
        val original = FrameCodec.decode(ana.transport.sent.last { FrameCodec.decode(it.second)?.type == FrameType.DIRECT }.second)!!

        // Eve replays the ciphertext under a fresh id: the header is bound as AAD → dropped.
        val forgedHeader = original.header!!.copy(messageId = MessageId.random().bytes)
        ben.router.handle(LinkEvent.Received(eve.name, FrameCodec.encode(Frame(type = FrameType.DIRECT, header = forgedHeader, body = original.body))))

        // A flipped ciphertext bit → dropped.
        val body = FrameCodec.decodeBody<DirectBody>(original.body)!!
        val flipped = body.ciphertext.copyOf().also { it[20] = (it[20].toInt() xor 1).toByte() }
        val tampered = Frame(
            type = FrameType.DIRECT,
            header = original.header!!.copy(messageId = MessageId.random().bytes),
            body = FrameCodec.encodeBody(DirectBody(body.encapsulatedKey, flipped)),
        )
        ben.router.handle(LinkEvent.Received(eve.name, FrameCodec.encode(tampered)))

        assertEquals(listOf("real"), ben.state.direct.map { it.text })
    }

    @Test
    fun `messages for someone else are not shown to a neighbour`() = runTest {
        val mesh = TestMesh(this)
        val (ana, ben, cy) = mesh.nodes("ana", "ben", "cy")
        mesh.settle()
        mesh.link(ana, ben)
        mesh.link(ana, cy)
        mesh.settle()
        ana.sendDirect(cy, "for cy")
        mesh.settle()
        assertTrue(ben.state.direct.isEmpty())
        assertEquals("for cy", cy.state.direct.single().text)
    }
}
