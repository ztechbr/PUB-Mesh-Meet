package app.meshtalk.core.relay

import app.meshtalk.core.model.MessageId
import app.meshtalk.core.model.PeerId
import app.meshtalk.core.protocol.FrameCodec

/**
 * data-model.md RelayItem: sealed frames this device holds only to pass on (FR-014, FR-023).
 * [packetType] is a [app.meshtalk.core.protocol.FrameType] value: DIRECT, CHANNEL or ACK.
 */
class RelayItem(
    val messageId: MessageId,
    val packetType: Int,
    val recipientPeerId: PeerId?,
    val frameBytes: ByteArray,
    val hopsRemaining: Int,
    val expiresAt: Long,
    val receivedAt: Long,
) {
    val sizeBytes: Int get() = frameBytes.size
}

interface RelayStore {
    /** Stores [item], evicting the oldest items first so the total stays within [RelayPolicy.CAP_BYTES]. */
    suspend fun put(item: RelayItem)
    suspend fun get(id: MessageId): RelayItem?
    suspend fun unexpiredIds(now: Long): List<MessageId>
    suspend fun delete(id: MessageId)
    suspend fun deleteExpired(now: Long)
    suspend fun totalBytes(): Long
}

/** FR-027 (clarified): at most 10 MB of relayed frames, oldest dropped first. */
object RelayPolicy {
    const val CAP_BYTES = 10L * 1024 * 1024

    fun accepts(item: RelayItem): Boolean =
        item.sizeBytes in 1..FrameCodec.MAX_FRAME_BYTES && item.hopsRemaining >= 0

    /**
     * Ids to evict, oldest [RelayItem.receivedAt] first, so [incomingBytes] fits under [capBytes].
     * [existing] is (id, sizeBytes, receivedAt).
     */
    fun evictionsFor(
        existing: List<Triple<MessageId, Int, Long>>,
        incomingBytes: Int,
        capBytes: Long = CAP_BYTES,
    ): List<MessageId> {
        var total = existing.sumOf { it.second.toLong() } + incomingBytes
        val out = mutableListOf<MessageId>()
        for ((id, size, _) in existing.sortedBy { it.third }) {
            if (total <= capBytes) break
            out += id
            total -= size
        }
        return out
    }
}

/** Reference [RelayStore] used by tests and the simulator. */
class InMemoryRelayStore(private val capBytes: Long = RelayPolicy.CAP_BYTES) : RelayStore {
    private val items = LinkedHashMap<MessageId, RelayItem>()

    override suspend fun put(item: RelayItem) = synchronized(items) {
        if (!RelayPolicy.accepts(item) || item.messageId in items) return
        val evict = RelayPolicy.evictionsFor(
            items.values.map { Triple(it.messageId, it.sizeBytes, it.receivedAt) },
            item.sizeBytes,
            capBytes,
        )
        evict.forEach { items.remove(it) }
        items[item.messageId] = item
    }

    override suspend fun get(id: MessageId) = synchronized(items) { items[id] }

    override suspend fun unexpiredIds(now: Long) =
        synchronized(items) { items.values.filter { it.expiresAt > now }.map { it.messageId } }

    override suspend fun delete(id: MessageId) {
        synchronized(items) { items.remove(id) }
    }

    override suspend fun deleteExpired(now: Long) {
        synchronized(items) { items.values.removeAll { it.expiresAt <= now } }
    }

    override suspend fun totalBytes() = synchronized(items) { items.values.sumOf { it.sizeBytes.toLong() } }

    fun all(): List<RelayItem> = synchronized(items) { items.values.toList() }
}
