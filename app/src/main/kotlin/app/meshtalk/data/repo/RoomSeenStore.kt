package app.meshtalk.data.repo

import app.meshtalk.core.model.MessageId
import app.meshtalk.core.routing.SeenStore
import app.meshtalk.data.db.SeenPacketDao
import app.meshtalk.data.db.SeenPacketEntity
import javax.inject.Inject
import javax.inject.Singleton

/** FR-016: de-duplication backed by data-model.md SeenPacket. */
@Singleton
class RoomSeenStore @Inject constructor(private val dao: SeenPacketDao) : SeenStore {
    override suspend fun markSeen(id: MessageId, at: Long): Boolean =
        dao.insertIgnore(SeenPacketEntity(messageId = id.hex, seenAt = at)) != -1L

    override suspend fun hasSeen(id: MessageId): Boolean = dao.exists(id.hex)

    override suspend fun pruneBefore(before: Long) = dao.pruneBefore(before)
}
