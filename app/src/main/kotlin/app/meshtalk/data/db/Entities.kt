package app.meshtalk.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** data-model.md Peer. */
@Entity(tableName = "peer")
data class PeerEntity(
    @PrimaryKey val peerId: String,
    val signingPublicKey: ByteArray,
    val agreementPublicKey: ByteArray,
    val displayName: String,
    val lastSeenAt: Long,
    /** null = unreachable, 1 = direct, 2–8 = through relays. */
    val hopDistance: Int?,
    val verified: Boolean = false,
    val verifiedAt: Long? = null,
)

enum class ConversationKind { DIRECT, CHANNEL }

/** data-model.md Conversation. */
@Entity(tableName = "conversation", indices = [Index("peerId")])
data class ConversationEntity(
    @PrimaryKey val id: String,
    val kind: ConversationKind,
    val peerId: String?,
    val lastMessageAt: Long?,
    val unreadCount: Int = 0,
) {
    companion object {
        const val CHANNEL_ID = "channel:nearby"
        private const val DIRECT_PREFIX = "dm:"

        fun directId(peerId: String) = DIRECT_PREFIX + peerId
        fun peerIdOf(conversationId: String): String? =
            conversationId.takeIf { it.startsWith(DIRECT_PREFIX) }?.removePrefix(DIRECT_PREFIX)
    }
}

enum class MessageDirection { OUTGOING, INCOMING }

enum class MessageStatus { SENDING, DELIVERED, NOT_DELIVERED, RECEIVED }

/** data-model.md Message — the user's own history only. */
@Entity(
    tableName = "message",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("conversationId")],
)
data class MessageEntity(
    @PrimaryKey val messageId: String,
    val conversationId: String,
    val senderPeerId: String,
    val direction: MessageDirection,
    val text: String,
    val createdAt: Long,
    val expiresAt: Long,
    val status: MessageStatus,
    val deliveredAt: Long? = null,
    /** Channel posts only: the name the sender used (FR-017). */
    val senderDisplayName: String? = null,
    /** Channel posts only: false when the sender's keys were not known yet ("unverified sender"). */
    val senderVerified: Boolean = true,
)

enum class RelayPacketType { DIRECT, CHANNEL, ACK }

/** data-model.md RelayItem — sealed frames held only to pass on (User Story 2). */
@Entity(tableName = "relay_item")
data class RelayItemEntity(
    @PrimaryKey val messageId: String,
    val packetType: RelayPacketType,
    val recipientPeerId: String?,
    val frameBytes: ByteArray,
    val sizeBytes: Int,
    val hopsRemaining: Int,
    val expiresAt: Long,
    val receivedAt: Long,
)

/** data-model.md SeenPacket. */
@Entity(tableName = "seen_packet")
data class SeenPacketEntity(
    @PrimaryKey val messageId: String,
    val seenAt: Long,
)
