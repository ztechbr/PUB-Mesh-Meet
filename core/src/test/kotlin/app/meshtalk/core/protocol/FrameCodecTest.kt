@file:OptIn(ExperimentalSerializationApi::class)

package app.meshtalk.core.protocol

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import kotlinx.serialization.protobuf.ProtoNumber
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class FrameCodecTest {

    private val header = Header(
        messageId = ByteArray(16) { it.toByte() },
        senderPeerId = ByteArray(16) { (it + 1).toByte() },
        recipientPeerId = ByteArray(16) { (it + 2).toByte() },
        createdAt = 1_000L,
        expiresAt = 2_000L,
        hopsRemaining = 7,
    )

    @Test
    fun `every frame type round-trips`() {
        val bodies = mapOf(
            FrameType.ANNOUNCE to FrameCodec.encodeBody(AnnounceBody(ByteArray(32), ByteArray(32), "Ana", ByteArray(64))),
            FrameType.DIRECT to FrameCodec.encodeBody(DirectBody(ByteArray(32), ByteArray(80))),
            FrameType.CHANNEL to FrameCodec.encodeBody(ChannelBody("hi all", "Ana", ByteArray(64))),
            FrameType.ACK to FrameCodec.encodeBody(AckBody(ByteArray(16), ByteArray(64))),
            FrameType.INVENTORY to FrameCodec.encodeBody(InventoryBody(listOf(ByteArray(16), ByteArray(16) { 1 }))),
            FrameType.REQUEST to FrameCodec.encodeBody(RequestBody(listOf(ByteArray(16)))),
        )
        for ((type, body) in bodies) {
            val decoded = FrameCodec.decode(FrameCodec.encode(Frame(type = type, header = header, body = body)))!!
            assertEquals(type, decoded.type)
            assertEquals(FrameCodec.VERSION, decoded.version)
            assertArrayEquals(body, decoded.body)
            assertArrayEquals(header.messageId, decoded.header!!.messageId)
            assertEquals(header.hopsRemaining, decoded.header!!.hopsRemaining)
        }
        val inv = FrameCodec.decodeBody<InventoryBody>(bodies.getValue(FrameType.INVENTORY))!!
        assertEquals(2, inv.messageIds.size)
    }

    @Test
    fun `header without recipient round-trips as null`() {
        val frame = Frame(type = FrameType.ANNOUNCE, header = header.copy(recipientPeerId = null))
        assertNull(FrameCodec.decode(FrameCodec.encode(frame))!!.header!!.recipientPeerId)
    }

    @Test
    fun `frames over 8 KiB are rejected`() {
        val big = Frame(type = FrameType.DIRECT, header = header, body = ByteArray(FrameCodec.MAX_FRAME_BYTES))
        assertThrows<IllegalArgumentException> { FrameCodec.encode(big) }
        assertNull(FrameCodec.decode(ByteArray(FrameCodec.MAX_FRAME_BYTES + 1)))
    }

    @Test
    fun `unknown version is dropped`() {
        val bytes = ProtoBuf.encodeToByteArray(Frame(version = 2, type = FrameType.ACK, header = header))
        assertNull(FrameCodec.decode(bytes))
    }

    @Test
    fun `garbage is dropped`() {
        assertNull(FrameCodec.decode(byteArrayOf(0x7f, 0x01, 0x02, 0x03)))
    }

    @Serializable
    class FrameV1Plus(
        @ProtoNumber(1) val version: Int = 1,
        @ProtoNumber(2) val type: Int,
        @ProtoNumber(4) val body: ByteArray = ByteArray(0),
        @ProtoNumber(15) val futureField: String = "",
    )

    @Test
    fun `unknown fields are ignored`() {
        val bytes = ProtoBuf.encodeToByteArray(FrameV1Plus(type = FrameType.ACK, body = byteArrayOf(5), futureField = "new"))
        val decoded = FrameCodec.decode(bytes)!!
        assertEquals(FrameType.ACK, decoded.type)
        assertArrayEquals(byteArrayOf(5), decoded.body)
    }

    @Test
    fun `signable header ignores hops`() {
        assertArrayEquals(
            FrameCodec.signableHeader(header.copy(hopsRemaining = 7)),
            FrameCodec.signableHeader(header.copy(hopsRemaining = 3)),
        )
    }
}
