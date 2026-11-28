package app.meshtalk.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.meshtalk.core.model.MessageId
import app.meshtalk.core.protocol.FrameType
import app.meshtalk.core.relay.RelayItem
import app.meshtalk.core.relay.RelayPolicy
import app.meshtalk.data.db.ConversationEntity
import app.meshtalk.data.db.ConversationKind
import app.meshtalk.data.db.MeshTalkDatabase
import app.meshtalk.data.db.MessageDirection
import app.meshtalk.data.db.MessageEntity
import app.meshtalk.data.db.MessageStatus
import app.meshtalk.data.repo.RoomRelayStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** T068: Room behaviour the spec depends on. */
@RunWith(AndroidJUnit4::class)
class DaoTest {
    private lateinit var db: MeshTalkDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MeshTalkDatabase::class.java).build()
    }

    @After
    fun tearDown() = db.close()

    private fun message(id: String, conversation: String, status: MessageStatus, expiresAt: Long, outgoing: Boolean = true) =
        MessageEntity(
            messageId = id, conversationId = conversation, senderPeerId = "me",
            direction = if (outgoing) MessageDirection.OUTGOING else MessageDirection.INCOMING,
            text = "t", createdAt = 1, expiresAt = expiresAt, status = status,
        )

    @Test
    fun deletingConversationDeletesItsMessages() = runBlocking {
        val id = ConversationEntity.directId("ab".repeat(16))
        db.conversationDao().insertIgnore(ConversationEntity(id, ConversationKind.DIRECT, "ab".repeat(16), null))
        db.messageDao().insertIgnore(message("m1", id, MessageStatus.RECEIVED, 100, outgoing = false))
        db.conversationDao().deleteDirect(id)
        assertTrue(db.messageDao().observe(id).first().isEmpty())
    }

    @Test
    fun duplicateMessageIsIgnored() = runBlocking {
        val id = ConversationEntity.directId("cd".repeat(16))
        db.conversationDao().insertIgnore(ConversationEntity(id, ConversationKind.DIRECT, "cd".repeat(16), null))
        assertTrue(db.messageDao().insertIgnore(message("m1", id, MessageStatus.RECEIVED, 100, false)) != -1L)
        assertEquals(-1L, db.messageDao().insertIgnore(message("m1", id, MessageStatus.RECEIVED, 100, false)))
    }

    @Test
    fun expiryMarksOnlyUnackedOutgoingAsNotDelivered() = runBlocking {
        val id = ConversationEntity.directId("ef".repeat(16))
        db.conversationDao().insertIgnore(ConversationEntity(id, ConversationKind.DIRECT, "ef".repeat(16), null))
        db.messageDao().insertIgnore(message("old", id, MessageStatus.SENDING, expiresAt = 100))
        db.messageDao().insertIgnore(message("fresh", id, MessageStatus.SENDING, expiresAt = 1_000))
        db.messageDao().insertIgnore(message("done", id, MessageStatus.DELIVERED, expiresAt = 100))

        assertEquals(listOf("fresh", "old").sorted(), db.messageDao().pendingOutgoing(now = 50).map { it.messageId }.sorted())
        db.messageDao().expireOutgoing(now = 500)
        assertEquals(MessageStatus.NOT_DELIVERED, db.messageDao().get("old")!!.status)
        assertEquals(MessageStatus.SENDING, db.messageDao().get("fresh")!!.status)
        assertEquals(MessageStatus.DELIVERED, db.messageDao().get("done")!!.status)
    }

    @Test
    fun relayStoreStaysUnderCapDroppingOldest() = runBlocking {
        val store = RoomRelayStore(db, db.relayItemDao())
        val ids = (0 until 1_350).map { MessageId.random() } // 1,350 × 8 KB ≈ 10.5 MB
        ids.forEachIndexed { i, id ->
            store.put(RelayItem(id, FrameType.DIRECT, null, ByteArray(8_000), 3, Long.MAX_VALUE, receivedAt = i.toLong()))
        }
        assertTrue(store.totalBytes() <= RelayPolicy.CAP_BYTES)
        assertNull(store.get(ids.first()))
        assertNotNull(store.get(ids.last()))

        store.deleteExpired(Long.MAX_VALUE)
        assertEquals(0L, store.totalBytes())
    }
}
