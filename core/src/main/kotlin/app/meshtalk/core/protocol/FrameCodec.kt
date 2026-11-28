@file:OptIn(ExperimentalSerializationApi::class)

package app.meshtalk.core.protocol

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf

object FrameCodec {
    const val VERSION = 1

    /** contracts/wire-protocol.md: frames larger than this are dropped. */
    const val MAX_FRAME_BYTES = 8192

    val proto: ProtoBuf = ProtoBuf

    fun encode(frame: Frame): ByteArray {
        val bytes = proto.encodeToByteArray(frame)
        require(bytes.size <= MAX_FRAME_BYTES) { "Frame is ${bytes.size} bytes, limit is $MAX_FRAME_BYTES" }
        return bytes
    }

    /** Returns null for oversized, malformed or unsupported-version frames. */
    fun decode(bytes: ByteArray): Frame? {
        if (bytes.size > MAX_FRAME_BYTES) return null
        val frame = try {
            proto.decodeFromByteArray<Frame>(bytes)
        } catch (e: Exception) {
            return null
        }
        return frame.takeIf { it.version == VERSION }
    }

    inline fun <reified T> encodeBody(body: T): ByteArray = proto.encodeToByteArray(body)

    inline fun <reified T> decodeBody(bytes: ByteArray): T? =
        try {
            proto.decodeFromByteArray<T>(bytes)
        } catch (e: Exception) {
            null
        }

    /**
     * The header bytes covered by signatures and AEAD associated data.
     * `hopsRemaining` is the only field that changes in transit, so it is zeroed.
     */
    fun signableHeader(header: Header): ByteArray = proto.encodeToByteArray(header.copy(hopsRemaining = 0))
}
