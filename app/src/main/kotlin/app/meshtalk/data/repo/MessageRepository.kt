package app.meshtalk.data.repo

import androidx.room.withTransaction
import app.meshtalk.core.model.MessageId
import app.meshtalk.core.model.PeerId
import app.meshtalk.core.routing.Clock
import app.meshtalk.core.routing.IncomingChannel
import app.meshtalk.core.routing.IncomingDirect
import app.meshtalk.core.routing.MessageSink
import app.meshtalk.core.routing.Outbox
import app.meshtalk.core.routing.OutgoingMessage
import app.meshtalk.data.db.ConversationDao
import app.meshtalk.data.db.ConversationEntity
import app.meshtalk.data.db.ConversationKind
import app.meshtalk.data.db.MeshTalkDatabase
import app.meshtalk.data.db.MessageDao
import app.meshtalk.data.db.MessageDirection
import app.meshtalk.data.db.MessageEntity
import app.meshtalk.data.db.MessageStatus
import app.meshtalk.service.MeshController
import app.meshtalk.service.Notifications
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class ChatMessage(
    val id: String,
    val text: String,
    val outgoing: Boolean,
    val status: MessageStatus,
    val createdAt: Long,
    /** Shown on incoming channel posts. */
    val senderName: String? = null,
    val senderVerified: Boolean = true,
)

data class ChatHeader(
    val title: String,
    val subtitle: String?,
    val isChannel: Boolean,
    val reachability: Reachability?,
    val verified: Boolean = false,
    val nameCollision: Boolean = false,
    val peerId: String? = null,
)

/** What the chat screen needs; a fake implements it in tests. */
interface ChatRepository {
    fun messages(conversationId: String): Flow<List<ChatMessage>>
    fun header(conversationId: String): Flow<ChatHeader?>
    suspend fun send(conversationId: String, text: String)

    /** FR-013: sends the text again as a new message; the old one stays Not delivered. */
    suspend fun resend(conversationId: String, messageId: String)
    suspend fun markRead(conversationId: String)
    fun setActiveConversation(conversationId: String?)
}

class MeshNotRunningException : IllegalStateException("MeshTalk isn't connected yet. Check the banner above.")

@Singleton
class MessageRepository @Inject constructor(
    private val db: MeshTalkDatabase,
    private val messageDao: MessageDao,
    private val conversationDao: ConversationDao,
    private val peers: PeerRepository,
    private val mesh: dagger.Lazy<MeshController>,
    private val notifications: Notifications,
    private val clock: Clock,
) : MessageSink, Outbox, ChatRepository {

    @Volatile
    private var activeConversationId: String? = null

    override fun setActiveConversation(conversationId: String?) {
        activeConversationId = conversationId
    }

    override fun messages(conversationId: String): Flow<List<ChatMessage>> =
        messageDao.observe(conversationId).map { rows ->
            rows.map {
                ChatMessage(
                    id = it.messageId,
                    text = it.text,
                    outgoing = it.direction == MessageDirection.OUTGOING,
                    status = it.status,
                    createdAt = it.createdAt,
                    senderName = it.senderDisplayName,
                    senderVerified = it.senderVerified,
                )
            }
        }

    override fun header(conversationId: String): Flow<ChatHeader?> {
        if (conversationId == ConversationEntity.CHANNEL_ID) {
            return flowOf(ChatHeader("Nearby", "Public: anyone nearby can read this", isChannel = true, reachability = null))
        }
        val peerId = ConversationEntity.peerIdOf(conversationId) ?: return flowOf(null)
        return peers.observePeer(peerId).map { peer ->
            peer?.let {
                ChatHeader(
                    title = it.displayName,
                    subtitle = it.shortId,
                    isChannel = false,
                    reachability = it.reachability,
                    verified = it.verified,
                    nameCollision = it.nameCollision,
                    peerId = peerId,
                )
            }
        }
    }

    /** FR-009 to FR-011 and FR-017: persist as SENDING, then send. */
    override suspend fun send(conversationId: String, text: String) {
        val router = mesh.get().currentRouter() ?: throw MeshNotRunningException()
        val peerId = ConversationEntity.peerIdOf(conversationId)
        val persist: suspend (OutgoingMessage) -> Unit = { out ->
            db.withTransaction {
                if (peerId != null) ensureDirectConversation(peerId)
                messageDao.insertIgnore(
                    MessageEntity(
                        messageId = out.messageId.hex,
                        conversationId = conversationId,
                        senderPeerId = router.localPeerId.hex,
                        direction = MessageDirection.OUTGOING,
                        text = out.text,
                        createdAt = out.createdAt,
                        expiresAt = out.expiresAt,
                        status = MessageStatus.SENDING,
                    ),
                )
                conversationDao.touch(conversationId, out.createdAt, unreadDelta = 0)
            }
        }
        when {
            conversationId == ConversationEntity.CHANNEL_ID -> router.sendChannel(text, persist)
            peerId != null -> router.sendDirect(PeerId(peerId), text, persist)
            else -> throw IllegalArgumentException("Unknown conversation $conversationId")
        }
    }

    override suspend fun resend(conversationId: String, messageId: String) {
        val original = messageDao.get(messageId) ?: return
        if (original.status != MessageStatus.NOT_DELIVERED) return
        send(conversationId, original.text)
    }

    override suspend fun markRead(conversationId: String) = conversationDao.markRead(conversationId)

    // ---- MessageSink -----------------------------------------------------------------------

    override suspend fun onDirectMessage(message: IncomingDirect) {
        val peerId = message.from.hex
        val conversationId = ConversationEntity.directId(peerId)
        val isActive = activeConversationId == conversationId
        val inserted = db.withTransaction {
            ensureDirectConversation(peerId)
            insertIncoming(
                MessageEntity(
                    messageId = message.messageId.hex,
                    conversationId = conversationId,
                    senderPeerId = peerId,
                    direction = MessageDirection.INCOMING,
                    text = message.text,
                    createdAt = message.createdAt,
                    expiresAt = message.expiresAt,
                    status = MessageStatus.RECEIVED,
                ),
                isActive,
            )
        }
        if (inserted && !isActive) {
            val name = peers.displayNameOf(peerId) ?: message.from.shortId.toString()
            notifications.notifyMessage(conversationId, name, message.text)
        }
    }

    override suspend fun onChannelMessage(message: IncomingChannel) {
        val conversationId = ConversationEntity.CHANNEL_ID
        db.withTransaction {
            insertIncoming(
                MessageEntity(
                    messageId = message.messageId.hex,
                    conversationId = conversationId,
                    senderPeerId = message.from.hex,
                    direction = MessageDirection.INCOMING,
                    text = message.text,
                    createdAt = message.createdAt,
                    expiresAt = message.expiresAt,
                    status = MessageStatus.RECEIVED,
                    senderDisplayName = message.senderDisplayName,
                    senderVerified = message.signatureVerified,
                ),
                activeConversationId == conversationId,
            )
        }
    }

    override suspend fun onAck(ackedMessageId: MessageId, from: PeerId, at: Long) {
        messageDao.markDelivered(ackedMessageId.hex, at)
    }

    // ---- Outbox ----------------------------------------------------------------------------

    override suspend fun pending(now: Long): List<OutgoingMessage> =
        messageDao.pendingOutgoing(now).map {
            OutgoingMessage(
                messageId = MessageId(it.messageId),
                recipient = ConversationEntity.peerIdOf(it.conversationId)?.let(::PeerId),
                text = it.text,
                createdAt = it.createdAt,
                expiresAt = it.expiresAt,
            )
        }

    override suspend fun expire(now: Long) {
        messageDao.expireOutgoing(now)
    }

    override suspend fun onOwnChannelSent(id: MessageId) {
        messageDao.markChannelSent(id.hex, clock.now())
    }

    // ---- helpers ---------------------------------------------------------------------------

    /** Returns true if the message is new (FR-016). */
    private suspend fun insertIncoming(entity: MessageEntity, conversationOpen: Boolean): Boolean {
        val row = messageDao.insertIgnore(entity)
        if (row == -1L) return false
        conversationDao.touch(entity.conversationId, entity.createdAt, unreadDelta = if (conversationOpen) 0 else 1)
        return true
    }

    private suspend fun ensureDirectConversation(peerId: String) {
        conversationDao.insertIgnore(
            ConversationEntity(
                id = ConversationEntity.directId(peerId),
                kind = ConversationKind.DIRECT,
                peerId = peerId,
                lastMessageAt = null,
            ),
        )
    }
}
