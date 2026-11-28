package app.meshtalk.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PeerDao {
    @Query("SELECT * FROM peer WHERE peerId = :peerId")
    suspend fun get(peerId: String): PeerEntity?

    @Query("SELECT * FROM peer WHERE peerId = :peerId")
    fun observe(peerId: String): Flow<PeerEntity?>

    @Query("SELECT * FROM peer ORDER BY lastSeenAt DESC")
    fun observeAll(): Flow<List<PeerEntity>>

    @Upsert
    suspend fun upsert(peer: PeerEntity)
}

data class ConversationSummary(
    val id: String,
    val kind: ConversationKind,
    val peerId: String?,
    val displayName: String?,
    val lastMessageAt: Long?,
    val unreadCount: Int,
    val lastText: String?,
)

@Dao
interface ConversationDao {
    @Query(
        """
        SELECT c.id, c.kind, c.peerId, p.displayName AS displayName, c.lastMessageAt, c.unreadCount,
            (SELECT m.text FROM message m WHERE m.conversationId = c.id ORDER BY m.createdAt DESC LIMIT 1) AS lastText
        FROM conversation c LEFT JOIN peer p ON p.peerId = c.peerId
        ORDER BY CASE c.kind WHEN 'CHANNEL' THEN 0 ELSE 1 END, c.lastMessageAt DESC
        """,
    )
    fun observeSummaries(): Flow<List<ConversationSummary>>

    @Query("SELECT * FROM conversation WHERE id = :id")
    suspend fun get(id: String): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(conversation: ConversationEntity)

    @Query(
        """
        UPDATE conversation
        SET lastMessageAt = MAX(COALESCE(lastMessageAt, 0), :at), unreadCount = unreadCount + :unreadDelta
        WHERE id = :id
        """,
    )
    suspend fun touch(id: String, at: Long, unreadDelta: Int)

    @Query("UPDATE conversation SET unreadCount = 0 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("DELETE FROM conversation WHERE id = :id AND kind = 'DIRECT'")
    suspend fun deleteDirect(id: String)
}

@Dao
interface MessageDao {
    /** Returns -1 when the message already exists (FR-016). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(message: MessageEntity): Long

    @Query("SELECT * FROM message WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    fun observe(conversationId: String): Flow<List<MessageEntity>>

    @Query(
        """
        UPDATE message SET status = 'DELIVERED', deliveredAt = :at
        WHERE messageId = :messageId AND direction = 'OUTGOING' AND status = 'SENDING'
        """,
    )
    suspend fun markDelivered(messageId: String, at: Long): Int

    @Query("SELECT * FROM message WHERE messageId = :messageId")
    suspend fun get(messageId: String): MessageEntity?

    /** Outbox (FR-012): own private messages still SENDING, plus own channel posts, unexpired. */
    @Query(
        """
        SELECT * FROM message
        WHERE direction = 'OUTGOING' AND expiresAt > :now
            AND (status = 'SENDING' OR conversationId = 'channel:nearby')
        """,
    )
    suspend fun pendingOutgoing(now: Long): List<MessageEntity>

    /** FR-012: past the lifetime without an ACK → Not delivered. */
    @Query("UPDATE message SET status = 'NOT_DELIVERED' WHERE direction = 'OUTGOING' AND status = 'SENDING' AND expiresAt <= :now")
    suspend fun expireOutgoing(now: Long): Int

    @Query("UPDATE message SET status = 'DELIVERED', deliveredAt = :at WHERE messageId = :messageId AND status = 'SENDING'")
    suspend fun markChannelSent(messageId: String, at: Long): Int
}

data class RelaySizeRow(val messageId: String, val sizeBytes: Int, val receivedAt: Long)

@Dao
interface RelayItemDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(item: RelayItemEntity): Long

    @Query("SELECT * FROM relay_item WHERE messageId = :messageId")
    suspend fun get(messageId: String): RelayItemEntity?

    @Query("SELECT messageId FROM relay_item WHERE expiresAt > :now")
    suspend fun unexpiredIds(now: Long): List<String>

    @Query("DELETE FROM relay_item WHERE messageId = :messageId")
    suspend fun delete(messageId: String)

    @Query("DELETE FROM relay_item WHERE expiresAt <= :now")
    suspend fun deleteExpired(now: Long)

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM relay_item")
    suspend fun totalBytes(): Long

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM relay_item")
    fun observeTotalBytes(): Flow<Long>

    @Query("SELECT messageId, sizeBytes, receivedAt FROM relay_item")
    suspend fun sizes(): List<RelaySizeRow>

    @Query("DELETE FROM relay_item WHERE messageId IN (:ids)")
    suspend fun deleteAll(ids: List<String>)
}

@Dao
interface SeenPacketDao {
    /** Returns -1 when already seen. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(seen: SeenPacketEntity): Long

    @Query("DELETE FROM seen_packet WHERE seenAt < :before")
    suspend fun pruneBefore(before: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM seen_packet WHERE messageId = :messageId)")
    suspend fun exists(messageId: String): Boolean
}
