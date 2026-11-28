package app.meshtalk.data.repo

import androidx.room.withTransaction
import app.meshtalk.core.model.MessageId
import app.meshtalk.core.model.PeerId
import app.meshtalk.core.protocol.FrameType
import app.meshtalk.core.relay.RelayItem
import app.meshtalk.core.relay.RelayPolicy
import app.meshtalk.core.relay.RelayStore
import app.meshtalk.data.db.MeshTalkDatabase
import app.meshtalk.data.db.RelayItemDao
import app.meshtalk.data.db.RelayItemEntity
import app.meshtalk.data.db.RelayPacketType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * data-model.md RelayItem in Room. Each insert is one transaction that first evicts the oldest
 * items so the total stays within 10 MB (FR-027).
 */
@Singleton
class RoomRelayStore @Inject constructor(
    private val db: MeshTalkDatabase,
    private val dao: RelayItemDao,
) : RelayStore {

    override suspend fun put(item: RelayItem) {
        if (!RelayPolicy.accepts(item)) return
        val type = item.packetType.toPacketType() ?: return
        db.withTransaction {
            if (dao.get(item.messageId.hex) != null) return@withTransaction
            val evict = RelayPolicy.evictionsFor(
                dao.sizes().map { Triple(MessageId(it.messageId), it.sizeBytes, it.receivedAt) },
                item.sizeBytes,
            )
            if (evict.isNotEmpty()) dao.deleteAll(evict.map { it.hex })
            dao.insertIgnore(
                RelayItemEntity(
                    messageId = item.messageId.hex,
                    packetType = type,
                    recipientPeerId = item.recipientPeerId?.hex,
                    frameBytes = item.frameBytes,
                    sizeBytes = item.sizeBytes,
                    hopsRemaining = item.hopsRemaining,
                    expiresAt = item.expiresAt,
                    receivedAt = item.receivedAt,
                ),
            )
        }
    }

    override suspend fun get(id: MessageId): RelayItem? = dao.get(id.hex)?.let {
        RelayItem(
            messageId = MessageId(it.messageId),
            packetType = it.packetType.toFrameType(),
            recipientPeerId = it.recipientPeerId?.let(::PeerId),
            frameBytes = it.frameBytes,
            hopsRemaining = it.hopsRemaining,
            expiresAt = it.expiresAt,
            receivedAt = it.receivedAt,
        )
    }

    override suspend fun unexpiredIds(now: Long): List<MessageId> = dao.unexpiredIds(now).map(::MessageId)
    override suspend fun delete(id: MessageId) = dao.delete(id.hex)
    override suspend fun deleteExpired(now: Long) = dao.deleteExpired(now)
    override suspend fun totalBytes(): Long = dao.totalBytes()

    private fun Int.toPacketType() = when (this) {
        FrameType.DIRECT -> RelayPacketType.DIRECT
        FrameType.CHANNEL -> RelayPacketType.CHANNEL
        FrameType.ACK -> RelayPacketType.ACK
        else -> null
    }

    private fun RelayPacketType.toFrameType() = when (this) {
        RelayPacketType.DIRECT -> FrameType.DIRECT
        RelayPacketType.CHANNEL -> FrameType.CHANNEL
        RelayPacketType.ACK -> FrameType.ACK
    }
}
