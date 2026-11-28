@file:OptIn(ExperimentalSerializationApi::class)

package app.meshtalk.core.protocol

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * Wire protocol v1 — see specs/001-offline-mesh-messaging/contracts/wire-protocol.md.
 * Field numbers are stable. New fields must be optional.
 */
object FrameType {
    const val ANNOUNCE = 1
    const val DIRECT = 2
    const val CHANNEL = 3
    const val ACK = 4
    const val INVENTORY = 5
    const val REQUEST = 6

    fun isRouted(type: Int) = type in ANNOUNCE..ACK
}

@Serializable
class Frame(
    @ProtoNumber(1) val version: Int = FrameCodec.VERSION,
    @ProtoNumber(2) val type: Int,
    @ProtoNumber(3) val header: Header? = null,
    @ProtoNumber(4) val body: ByteArray = ByteArray(0),
)

@Serializable
data class Header(
    @ProtoNumber(1) val messageId: ByteArray,
    @ProtoNumber(2) val senderPeerId: ByteArray,
    @ProtoNumber(3) val recipientPeerId: ByteArray? = null,
    @ProtoNumber(4) val createdAt: Long,
    @ProtoNumber(5) val expiresAt: Long,
    @ProtoNumber(6) val hopsRemaining: Int,
)

@Serializable
class AnnounceBody(
    @ProtoNumber(1) val signingPublicKey: ByteArray,
    @ProtoNumber(2) val agreementPublicKey: ByteArray,
    @ProtoNumber(3) val displayName: String,
    @ProtoNumber(4) val signature: ByteArray = ByteArray(0),
)

@Serializable
class DirectBody(
    @ProtoNumber(1) val encapsulatedKey: ByteArray,
    @ProtoNumber(2) val ciphertext: ByteArray,
)

/** Only ever visible to the recipient, after decryption. */
@Serializable
class InnerDirect(
    @ProtoNumber(1) val text: String,
    @ProtoNumber(2) val senderSignature: ByteArray,
)

@Serializable
class ChannelBody(
    @ProtoNumber(1) val text: String,
    @ProtoNumber(2) val senderDisplayName: String,
    @ProtoNumber(3) val signature: ByteArray = ByteArray(0),
)

@Serializable
class AckBody(
    @ProtoNumber(1) val ackedMessageId: ByteArray,
    @ProtoNumber(2) val signature: ByteArray = ByteArray(0),
)

@Serializable
class InventoryBody(
    @ProtoNumber(1) val messageIds: List<ByteArray> = emptyList(),
)

@Serializable
class RequestBody(
    @ProtoNumber(1) val messageIds: List<ByteArray> = emptyList(),
)
