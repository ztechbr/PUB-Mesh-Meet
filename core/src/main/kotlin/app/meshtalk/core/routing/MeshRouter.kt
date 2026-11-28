package app.meshtalk.core.routing

import app.meshtalk.core.crypto.IdentityKeys
import app.meshtalk.core.crypto.SealedBox
import app.meshtalk.core.crypto.Signatures
import app.meshtalk.core.model.DisplayName
import app.meshtalk.core.model.MessageId
import app.meshtalk.core.model.MessageText
import app.meshtalk.core.model.PeerId
import app.meshtalk.core.protocol.AckBody
import app.meshtalk.core.protocol.AnnounceBody
import app.meshtalk.core.protocol.ChannelBody
import app.meshtalk.core.protocol.DirectBody
import app.meshtalk.core.protocol.Frame
import app.meshtalk.core.protocol.FrameCodec
import app.meshtalk.core.protocol.FrameType
import app.meshtalk.core.protocol.Header
import app.meshtalk.core.protocol.InnerDirect
import app.meshtalk.core.protocol.InventoryBody
import app.meshtalk.core.protocol.RequestBody
import app.meshtalk.core.relay.InMemoryRelayStore
import app.meshtalk.core.relay.RelayItem
import app.meshtalk.core.relay.RelayStore
import app.meshtalk.core.transport.LinkEvent
import app.meshtalk.core.transport.Transport
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap

/**
 * Store-and-forward flooding mesh (research.md R3, contracts/wire-protocol.md).
 *
 * - ANNOUNCE: presence, flooded, never stored.
 * - DIRECT: end-to-end encrypted, flooded and stored by relays until ACKed or expired.
 * - CHANNEL: signed plaintext for everyone, flooded and stored.
 * - ACK: signed delivery receipt; relays that see it delete the acked item (FR-023).
 * - INVENTORY / REQUEST: link-local catch-up when a new link opens (FR-012, SC-005).
 */
class MeshRouter(
    private val transport: Transport,
    private val keys: IdentityKeys,
    private val displayName: () -> String,
    private val peers: PeerDirectory,
    private val sink: MessageSink,
    private val seen: SeenStore,
    private val relay: RelayStore = InMemoryRelayStore(),
    private val outbox: Outbox = Outbox.None,
    private val clock: Clock = Clock.System,
    private val announceIntervalMs: Long? = ANNOUNCE_INTERVAL_MS,
    private val maintenanceIntervalMs: Long? = MAINTENANCE_INTERVAL_MS,
    /** Shorter lifetimes are only used by debug builds (quickstart V7). */
    private val lifetimeMs: () -> Long = { LIFETIME_MS },
) {
    private val links = ConcurrentHashMap.newKeySet<String>()
    private val _linkCount = MutableStateFlow(0)

    val localPeerId: PeerId = keys.peerId
    val linkCount: StateFlow<Int> = _linkCount.asStateFlow()

    /** Processes link events, periodic announces and maintenance until cancelled. */
    suspend fun run() = coroutineScope {
        announceIntervalMs?.let { interval ->
            launch {
                while (true) {
                    delay(interval)
                    announce()
                }
            }
        }
        maintenanceIntervalMs?.let { interval ->
            launch {
                while (true) {
                    delay(interval)
                    maintenance()
                }
            }
        }
        transport.events.collect { handle(it) }
    }

    suspend fun handle(event: LinkEvent) {
        when (event) {
            is LinkEvent.Connected -> {
                links += event.linkId
                _linkCount.value = links.size
                sendTo(event.linkId, buildAnnounce())
                sendInventory(event.linkId)
            }
            is LinkEvent.Disconnected -> {
                links -= event.linkId
                _linkCount.value = links.size
            }
            is LinkEvent.Received -> onFrame(event.linkId, event.bytes)
        }
    }

    /** Floods a fresh ANNOUNCE to every neighbour. */
    suspend fun announce() {
        broadcast(buildAnnounce())
    }

    /** Expiry sweep (research.md R3, FR-012, FR-023). */
    suspend fun maintenance() {
        val now = clock.now()
        relay.deleteExpired(now)
        seen.pruneBefore(now - SEEN_RETENTION_MS)
        outbox.expire(now)
    }

    /**
     * Encrypts and floods [text] to [recipient] (FR-009, FR-010).
     * [beforeSend] runs once ids are assigned and before bytes leave the device, so the caller
     * can persist the message as SENDING before an ACK could arrive.
     */
    suspend fun sendDirect(
        recipient: PeerId,
        text: String,
        beforeSend: suspend (OutgoingMessage) -> Unit = {},
    ): OutgoingMessage {
        val validText = requireNotNull(MessageText.validate(text)) { "Message must be 1–${MessageText.MAX_LENGTH} characters" }
        val recipientKeys = checkNotNull(peers.keysFor(recipient)) { "Unknown recipient $recipient" }
        val now = clock.now()
        val out = OutgoingMessage(MessageId.random(), recipient, validText, now, now + lifetimeMs())
        val bytes = buildDirectFrame(out, recipientKeys)
        seen.markSeen(out.messageId, now)
        beforeSend(out)
        broadcast(bytes)
        return out
    }

    /** Posts [text] to the shared Nearby channel (FR-017). */
    suspend fun sendChannel(
        text: String,
        beforeSend: suspend (OutgoingMessage) -> Unit = {},
    ): OutgoingMessage {
        val validText = requireNotNull(MessageText.validate(text)) { "Message must be 1–${MessageText.MAX_LENGTH} characters" }
        val now = clock.now()
        val out = OutgoingMessage(MessageId.random(), null, validText, now, now + lifetimeMs())
        val bytes = buildChannelFrame(out)
        seen.markSeen(out.messageId, now)
        beforeSend(out)
        if (broadcast(bytes) > 0) outbox.onOwnChannelSent(out.messageId)
        return out
    }

    // ---- receiving -------------------------------------------------------------------------

    private suspend fun onFrame(fromLink: String, bytes: ByteArray) {
        val frame = FrameCodec.decode(bytes) ?: return
        when (frame.type) {
            FrameType.INVENTORY -> onInventory(fromLink, frame.body)
            FrameType.REQUEST -> onRequest(fromLink, frame.body)
            in FrameType.ANNOUNCE..FrameType.ACK -> onRouted(fromLink, frame)
        }
    }

    private suspend fun onRouted(fromLink: String, frame: Frame) {
        val header = frame.header ?: return
        if (!isHeaderValid(header)) return
        val now = clock.now()
        if (header.expiresAt < now) return

        val id = MessageId.of(header.messageId)
        if (!seen.markSeen(id, now)) return
        val sender = PeerId.of(header.senderPeerId)
        if (sender == localPeerId) return

        when (frame.type) {
            FrameType.ANNOUNCE -> if (!onAnnounce(header, sender, frame.body, now)) return
            FrameType.DIRECT -> if (isForMe(header)) {
                onDirect(header, id, sender, frame.body)
                return // delivered here: never stored or forwarded
            }
            FrameType.ACK -> {
                val forMe = isForMe(header)
                onAck(header, sender, frame.body, now, forMe)
                if (forMe) return
            }
            FrameType.CHANNEL -> if (!onChannel(header, id, sender, frame.body)) return
        }
        forward(fromLink, frame, header, id, now)
    }

    private suspend fun forward(fromLink: String, frame: Frame, header: Header, id: MessageId, now: Long) {
        if (header.hopsRemaining <= 0) return // FR-015: never forward at 0
        val next = header.copy(hopsRemaining = header.hopsRemaining - 1)
        val bytes = FrameCodec.encode(Frame(type = frame.type, header = next, body = frame.body))
        if (frame.type != FrameType.ANNOUNCE) {
            relay.put(
                RelayItem(
                    messageId = id,
                    packetType = frame.type,
                    recipientPeerId = next.recipientPeerId?.let(PeerId::of),
                    frameBytes = bytes,
                    hopsRemaining = next.hopsRemaining,
                    expiresAt = next.expiresAt,
                    receivedAt = now,
                ),
            )
        }
        for (link in links.toList()) if (link != fromLink) sendTo(link, bytes)
    }

    private suspend fun onAnnounce(header: Header, sender: PeerId, body: ByteArray, now: Long): Boolean {
        val announce = FrameCodec.decodeBody<AnnounceBody>(body) ?: return false
        val name = DisplayName.validate(announce.displayName) ?: return false
        if (IdentityKeys.derivePeerId(announce.signingPublicKey, announce.agreementPublicKey) != sender) return false
        val signable = announceSignable(header, announce.signingPublicKey, announce.agreementPublicKey, announce.displayName)
        if (!Signatures.verify(announce.signingPublicKey, announce.signature, signable)) return false
        val hopDistance = MAX_HOPS - header.hopsRemaining + 1
        peers.onAnnounce(PeerKeys(sender, announce.signingPublicKey, announce.agreementPublicKey), name, hopDistance, now)
        return true
    }

    private suspend fun onDirect(header: Header, id: MessageId, sender: PeerId, body: ByteArray) {
        val senderKeys = peers.keysFor(sender) ?: return
        val direct = FrameCodec.decodeBody<DirectBody>(body) ?: return
        val plaintext = SealedBox.open(
            recipientAgreementPrivateKey = keys.agreementPrivateKey,
            recipientAgreementPublicKey = keys.agreementPublicKey,
            encapsulatedKey = direct.encapsulatedKey,
            ciphertext = direct.ciphertext,
            associatedData = FrameCodec.signableHeader(header),
        ) ?: return
        val inner = FrameCodec.decodeBody<InnerDirect>(plaintext) ?: return
        val text = MessageText.validate(inner.text) ?: return
        val signable = directSignable(id, localPeerId, header.createdAt, inner.text)
        if (!Signatures.verify(senderKeys.signingPublicKey, inner.senderSignature, signable)) return

        sink.onDirectMessage(IncomingDirect(id, sender, text, header.createdAt, header.expiresAt))
        sendAck(to = sender, acked = id)
    }

    /** Verified ACKs delete the acked relay item everywhere they pass (FR-023). */
    private suspend fun onAck(header: Header, sender: PeerId, body: ByteArray, now: Long, forMe: Boolean) {
        val ack = FrameCodec.decodeBody<AckBody>(body) ?: return
        if (ack.ackedMessageId.size != MessageId.SIZE) return
        val senderKeys = peers.keysFor(sender) ?: return
        val signable = ack.ackedMessageId + FrameCodec.signableHeader(header)
        if (!Signatures.verify(senderKeys.signingPublicKey, ack.signature, signable)) return
        val acked = MessageId.of(ack.ackedMessageId)
        relay.delete(acked)
        if (forMe) sink.onAck(acked, sender, now)
    }

    /** Returns false for a forged post, which is then not forwarded either. */
    private suspend fun onChannel(header: Header, id: MessageId, sender: PeerId, body: ByteArray): Boolean {
        val channel = FrameCodec.decodeBody<ChannelBody>(body) ?: return false
        val text = MessageText.validate(channel.text) ?: return false
        val senderKeys = peers.keysFor(sender)
        val verified = senderKeys != null
        if (senderKeys != null &&
            !Signatures.verify(senderKeys.signingPublicKey, channel.signature, channelSignable(header, channel.text, channel.senderDisplayName))
        ) {
            return false
        }
        val name = DisplayName.validate(channel.senderDisplayName) ?: sender.shortId.toString()
        sink.onChannelMessage(IncomingChannel(id, sender, name, text, header.createdAt, header.expiresAt, verified))
        return true
    }

    private suspend fun onInventory(fromLink: String, body: ByteArray) {
        val inventory = FrameCodec.decodeBody<InventoryBody>(body) ?: return
        val missing = inventory.messageIds
            .filter { it.size == MessageId.SIZE }
            .map(MessageId::of)
            .filterNot { seen.hasSeen(it) }
        missing.chunked(IDS_PER_FRAME).forEach { chunk ->
            val request = RequestBody(chunk.map { it.bytes })
            sendTo(fromLink, FrameCodec.encode(Frame(type = FrameType.REQUEST, body = FrameCodec.encodeBody(request))))
        }
    }

    private suspend fun onRequest(fromLink: String, body: ByteArray) {
        val request = FrameCodec.decodeBody<RequestBody>(body) ?: return
        val now = clock.now()
        val wanted = request.messageIds.filter { it.size == MessageId.SIZE }.map(MessageId::of)
        if (wanted.isEmpty()) return
        val notRelayed = mutableListOf<MessageId>()
        for (id in wanted) {
            val stored = relay.get(id)
            if (stored != null && stored.expiresAt > now) sendTo(fromLink, stored.frameBytes) else notRelayed += id
        }
        if (notRelayed.isEmpty()) return
        val own = outbox.pending(now).associateBy { it.messageId }
        for (id in notRelayed) {
            val mine = own[id] ?: continue
            val bytes = rebuildOwnFrame(mine) ?: continue
            if (sendTo(fromLink, bytes) && mine.recipient == null) outbox.onOwnChannelSent(id)
        }
    }

    // ---- sending ---------------------------------------------------------------------------

    private suspend fun sendInventory(link: String) {
        val now = clock.now()
        val ids = (relay.unexpiredIds(now) + outbox.pending(now).map { it.messageId }).distinct()
        ids.chunked(IDS_PER_FRAME).forEach { chunk ->
            val body = InventoryBody(chunk.map { it.bytes })
            sendTo(link, FrameCodec.encode(Frame(type = FrameType.INVENTORY, body = FrameCodec.encodeBody(body))))
        }
    }

    private suspend fun rebuildOwnFrame(out: OutgoingMessage): ByteArray? {
        val recipient = out.recipient ?: return buildChannelFrame(out)
        val recipientKeys = peers.keysFor(recipient) ?: return null
        return buildDirectFrame(out, recipientKeys)
    }

    private fun buildDirectFrame(out: OutgoingMessage, recipientKeys: PeerKeys): ByteArray {
        val recipient = recipientKeys.peerId
        val header = header(out.messageId, recipient, out.createdAt, out.expiresAt)
        val inner = InnerDirect(
            text = out.text,
            senderSignature = keys.sign(directSignable(out.messageId, recipient, out.createdAt, out.text)),
        )
        val sealed = SealedBox.seal(
            recipientAgreementPublicKey = recipientKeys.agreementPublicKey,
            plaintext = FrameCodec.encodeBody(inner),
            associatedData = FrameCodec.signableHeader(header),
        )
        val body = FrameCodec.encodeBody(DirectBody(sealed.encapsulatedKey, sealed.ciphertext))
        return FrameCodec.encode(Frame(type = FrameType.DIRECT, header = header, body = body))
    }

    private fun buildChannelFrame(out: OutgoingMessage): ByteArray {
        val header = header(out.messageId, null, out.createdAt, out.expiresAt)
        val name = DisplayName.validate(displayName()) ?: localPeerId.shortId.toString()
        val body = ChannelBody(
            text = out.text,
            senderDisplayName = name,
            signature = keys.sign(channelSignable(header, out.text, name)),
        )
        return FrameCodec.encode(Frame(type = FrameType.CHANNEL, header = header, body = FrameCodec.encodeBody(body)))
    }

    private suspend fun sendAck(to: PeerId, acked: MessageId) {
        val now = clock.now()
        val header = header(MessageId.random(), to, now, now + lifetimeMs())
        val ackBody = AckBody(
            ackedMessageId = acked.bytes,
            signature = keys.sign(acked.bytes + FrameCodec.signableHeader(header)),
        )
        val bytes = FrameCodec.encode(Frame(type = FrameType.ACK, header = header, body = FrameCodec.encodeBody(ackBody)))
        seen.markSeen(MessageId.of(header.messageId), now)
        // Store our own ACK too, so it can reach the sender later through inventory sync.
        relay.put(RelayItem(MessageId.of(header.messageId), FrameType.ACK, to, bytes, MAX_HOPS, header.expiresAt, now))
        broadcast(bytes)
    }

    private suspend fun buildAnnounce(): ByteArray {
        val now = clock.now()
        val header = header(MessageId.random(), null, now, now + lifetimeMs())
        val name = DisplayName.validate(displayName()) ?: "MeshTalk"
        val body = AnnounceBody(
            signingPublicKey = keys.signingPublicKey,
            agreementPublicKey = keys.agreementPublicKey,
            displayName = name,
            signature = keys.sign(announceSignable(header, keys.signingPublicKey, keys.agreementPublicKey, name)),
        )
        seen.markSeen(MessageId.of(header.messageId), now)
        return FrameCodec.encode(Frame(type = FrameType.ANNOUNCE, header = header, body = FrameCodec.encodeBody(body)))
    }

    private fun header(id: MessageId, recipient: PeerId?, createdAt: Long, expiresAt: Long) = Header(
        messageId = id.bytes,
        senderPeerId = localPeerId.bytes,
        recipientPeerId = recipient?.bytes,
        createdAt = createdAt,
        expiresAt = expiresAt,
        hopsRemaining = MAX_HOPS,
    )

    /** Returns how many neighbours were sent the frame. */
    private suspend fun broadcast(bytes: ByteArray): Int = links.toList().count { sendTo(it, bytes) }

    private suspend fun sendTo(link: String, bytes: ByteArray): Boolean = try {
        transport.send(link, bytes)
        true
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        false // Link vanished; the Disconnected event will follow.
    }

    private fun isForMe(header: Header) =
        header.recipientPeerId?.let { it.size == PeerId.SIZE && PeerId.of(it) == localPeerId } == true

    private fun isHeaderValid(h: Header): Boolean =
        h.messageId.size == MessageId.SIZE &&
            h.senderPeerId.size == PeerId.SIZE &&
            (h.recipientPeerId == null || h.recipientPeerId.size == PeerId.SIZE) &&
            h.hopsRemaining in 0..MAX_HOPS &&
            h.expiresAt <= h.createdAt + LIFETIME_MS + CLOCK_SKEW_MS

    private fun announceSignable(header: Header, signing: ByteArray, agreement: ByteArray, name: String) =
        FrameCodec.signableHeader(header) + signing + agreement + name.toByteArray(Charsets.UTF_8)

    private fun channelSignable(header: Header, text: String, name: String) =
        FrameCodec.signableHeader(header) + text.toByteArray(Charsets.UTF_8) + byteArrayOf(0) + name.toByteArray(Charsets.UTF_8)

    private fun directSignable(id: MessageId, recipient: PeerId, createdAt: Long, text: String) =
        id.bytes + recipient.bytes + ByteBuffer.allocate(Long.SIZE_BYTES).putLong(createdAt).array() +
            text.toByteArray(Charsets.UTF_8)

    companion object {
        /** FR-015: at most 7 relaying devices. */
        const val MAX_HOPS = 7

        /** FR-012 (clarified): 24-hour lifetime for every message kind. */
        const val LIFETIME_MS = 24L * 60 * 60 * 1000

        /** research.md R3: seen ids are kept for the lifetime plus clock-skew slack. */
        const val SEEN_RETENTION_MS = 25L * 60 * 60 * 1000

        const val CLOCK_SKEW_MS = 5L * 60 * 1000
        const val ANNOUNCE_INTERVAL_MS = 60_000L
        const val MAINTENANCE_INTERVAL_MS = 5L * 60 * 1000

        /** Keeps INVENTORY / REQUEST frames well under the 8 KiB limit. */
        const val IDS_PER_FRAME = 400
    }
}
