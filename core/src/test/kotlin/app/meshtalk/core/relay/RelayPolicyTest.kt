package app.meshtalk.core.relay

import app.meshtalk.core.model.MessageId
import app.meshtalk.core.protocol.FrameCodec
import app.meshtalk.core.protocol.FrameType
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** T046: FR-027 relay cap with drop-oldest eviction. */
class RelayPolicyTest {

    private fun item(size: Int, receivedAt: Long, expiresAt: Long = Long.MAX_VALUE) = RelayItem(
        messageId = MessageId.random(),
        packetType = FrameType.DIRECT,
        recipientPeerId = null,
        frameBytes = ByteArray(size),
        hopsRemaining = 5,
        expiresAt = expiresAt,
        receivedAt = receivedAt,
    )

    @Test
    fun `cap is 10 MB`() {
        assertEquals(10_485_760L, RelayPolicy.CAP_BYTES)
    }

    @Test
    fun `filling past the cap drops the oldest first`() = runTest {
        val store = InMemoryRelayStore(capBytes = 1_000)
        val first = item(400, receivedAt = 1)
        val second = item(400, receivedAt = 2)
        val third = item(400, receivedAt = 3)
        store.put(first)
        store.put(second)
        store.put(third)

        assertNull(store.get(first.messageId))
        assertNotNull(store.get(second.messageId))
        assertNotNull(store.get(third.messageId))
        assertTrue(store.totalBytes() <= 1_000)
    }

    @Test
    fun `real cap holds over 10 MB of inserts`() = runTest {
        val store = InMemoryRelayStore()
        repeat(1_400) { store.put(item(8_000, receivedAt = it.toLong())) } // ~11.2 MB offered
        assertTrue(store.totalBytes() <= RelayPolicy.CAP_BYTES)
        assertTrue(store.totalBytes() > RelayPolicy.CAP_BYTES - 8_000)
    }

    @Test
    fun `eviction plan picks oldest until it fits`() {
        val a = MessageId.random()
        val b = MessageId.random()
        val c = MessageId.random()
        val plan = RelayPolicy.evictionsFor(listOf(Triple(c, 300, 30L), Triple(a, 300, 10L), Triple(b, 300, 20L)), 300, capBytes = 700)
        assertEquals(listOf(a, b), plan)
    }

    @Test
    fun `oversized frames are refused and expiry sweeps work`() = runTest {
        val store = InMemoryRelayStore()
        store.put(item(FrameCodec.MAX_FRAME_BYTES + 1, receivedAt = 1))
        assertEquals(0L, store.totalBytes())

        val old = item(10, receivedAt = 1, expiresAt = 100)
        val fresh = item(10, receivedAt = 2, expiresAt = 1_000)
        store.put(old)
        store.put(fresh)
        assertEquals(listOf(fresh.messageId), store.unexpiredIds(now = 500))
        store.deleteExpired(now = 500)
        assertNull(store.get(old.messageId))
        assertNotNull(store.get(fresh.messageId))
    }
}
