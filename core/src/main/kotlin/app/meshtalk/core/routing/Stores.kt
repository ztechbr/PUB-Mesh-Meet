package app.meshtalk.core.routing

import app.meshtalk.core.model.MessageId
import app.meshtalk.core.model.PeerId

fun interface Clock {
    fun now(): Long

    companion object {
        val System = Clock { java.lang.System.currentTimeMillis() }
    }
}

/** De-duplication set (FR-016, data-model.md SeenPacket). */
interface SeenStore {
    /** Records [id]; returns false if it was already seen. */
    suspend fun markSeen(id: MessageId, at: Long): Boolean
    suspend fun hasSeen(id: MessageId): Boolean
    suspend fun pruneBefore(before: Long)
}

class PeerKeys(
    val peerId: PeerId,
    val signingPublicKey: ByteArray,
    val agreementPublicKey: ByteArray,
)

/** What the router learns about other people (data-model.md Peer). */
interface PeerDirectory {
    suspend fun onAnnounce(keys: PeerKeys, displayName: String, hopDistance: Int, at: Long)
    suspend fun keysFor(peerId: PeerId): PeerKeys?
}

data class IncomingDirect(
    val messageId: MessageId,
    val from: PeerId,
    val text: String,
    val createdAt: Long,
    val expiresAt: Long,
)

data class IncomingChannel(
    val messageId: MessageId,
    val from: PeerId,
    val senderDisplayName: String,
    val text: String,
    val createdAt: Long,
    val expiresAt: Long,
    /** False when the sender's keys are not known yet, so the signature could not be checked. */
    val signatureVerified: Boolean,
)

/** A message this device sent. [recipient] is null for the shared channel. */
data class OutgoingMessage(
    val messageId: MessageId,
    val recipient: PeerId?,
    val text: String,
    val createdAt: Long,
    val expiresAt: Long,
)

/** Messages addressed to this device. */
interface MessageSink {
    suspend fun onDirectMessage(message: IncomingDirect)
    suspend fun onChannelMessage(message: IncomingChannel)
    suspend fun onAck(ackedMessageId: MessageId, from: PeerId, at: Long)
}

/**
 * This device's own messages that still need to reach someone (FR-012). They live in the user's
 * history, not the relay store, so they never count toward the relay cap (FR-027).
 */
interface Outbox {
    /** Own private messages still SENDING and own channel posts, all unexpired. */
    suspend fun pending(now: Long): List<OutgoingMessage>

    /** Own private messages past their lifetime without an ACK become NOT_DELIVERED. */
    suspend fun expire(now: Long)

    /** An own channel post reached at least one neighbour. */
    suspend fun onOwnChannelSent(id: MessageId)

    object None : Outbox {
        override suspend fun pending(now: Long) = emptyList<OutgoingMessage>()
        override suspend fun expire(now: Long) = Unit
        override suspend fun onOwnChannelSent(id: MessageId) = Unit
    }
}
