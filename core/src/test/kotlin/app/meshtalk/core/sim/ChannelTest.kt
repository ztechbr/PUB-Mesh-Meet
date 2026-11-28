package app.meshtalk.core.sim

import app.meshtalk.core.model.MessageId
import app.meshtalk.core.protocol.ChannelBody
import app.meshtalk.core.protocol.Frame
import app.meshtalk.core.protocol.FrameCodec
import app.meshtalk.core.protocol.FrameType
import app.meshtalk.core.transport.LinkEvent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** T054: User Story 3 — the shared Nearby channel. */
class ChannelTest {

    @Test
    fun `a post reaches every node once, in star and line shapes`() = runTest {
        val mesh = TestMesh(this)
        val (hub, a, b, c, d) = mesh.nodes("hub", "a", "b", "c", "d")
        mesh.settle()
        listOf(a, b, c).forEach { mesh.link(hub, it) }
        mesh.link(c, d) // d hangs off c: two hops from a
        mesh.settle()

        val out = a.sendChannel("Meeting point is the north gate")
        mesh.settle()

        for (node in listOf(hub, b, c, d)) {
            val got = node.state.channel.single()
            assertEquals("Meeting point is the north gate", got.text)
            assertEquals("A", got.senderDisplayName)
            assertTrue(got.signatureVerified, "${node.name} knows A's keys from the flooded ANNOUNCE")
        }
        assertTrue(a.state.channel.isEmpty(), "the sender does not receive its own post")
        assertEquals(RecordingState.Status.DELIVERED, a.state.status(out.messageId))
    }

    @Test
    fun `someone who joins later still gets unexpired posts`() = runTest {
        val mesh = TestMesh(this)
        val (a, hub, late) = mesh.nodes("a", "hub", "late")
        mesh.settle()
        mesh.link(a, hub)
        mesh.settle()
        a.sendChannel("posted before you arrived")
        mesh.settle()

        mesh.unlink(a, hub)
        mesh.link(hub, late)
        mesh.settle()

        assertEquals(listOf("posted before you arrived"), late.state.channel.map { it.text })
    }

    @Test
    fun `the sender itself offers its posts to newcomers`() = runTest {
        val mesh = TestMesh(this)
        val (a, late) = mesh.nodes("a", "late")
        mesh.settle()
        val out = a.sendChannel("hello, anyone?")
        mesh.settle()
        assertEquals(RecordingState.Status.SENDING, a.state.status(out.messageId), "nobody in range yet")

        mesh.link(a, late)
        mesh.settle()
        assertEquals(listOf("hello, anyone?"), late.state.channel.map { it.text })
        assertEquals(RecordingState.Status.DELIVERED, a.state.status(out.messageId))
    }

    @Test
    fun `a forged post is dropped and not forwarded`() = runTest {
        val mesh = TestMesh(this)
        val (a, hub, b) = mesh.nodes("a", "hub", "b")
        mesh.settle()
        mesh.line(a, hub, b)
        mesh.settle()
        a.sendChannel("real")
        mesh.settle()
        val original = FrameCodec.decode(a.transport.sent.last { FrameCodec.decode(it.second)?.type == FrameType.CHANNEL }.second)!!
        val body = FrameCodec.decodeBody<ChannelBody>(original.body)!!
        val forged = Frame(
            type = FrameType.CHANNEL,
            header = original.header!!.copy(messageId = MessageId.random().bytes),
            body = FrameCodec.encodeBody(ChannelBody("fake order: go south", body.senderDisplayName, body.signature)),
        )
        hub.router.handle(LinkEvent.Received(a.name, FrameCodec.encode(forged)))
        mesh.settle()

        assertEquals(listOf("real"), hub.state.channel.map { it.text })
        assertEquals(listOf("real"), b.state.channel.map { it.text })
    }
}
