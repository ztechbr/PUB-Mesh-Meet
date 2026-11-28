package app.meshtalk.data

import app.meshtalk.data.db.PeerEntity
import app.meshtalk.data.repo.Reachability
import app.meshtalk.data.repo.findNameCollisions
import app.meshtalk.data.repo.reachabilityOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** T058: FR-020 / Story 4 AS2, plus the reachability rule from data-model.md. */
class PeerRepositoryCollisionTest {
    private fun peer(id: Char, name: String, verified: Boolean = false) = PeerEntity(
        peerId = id.toString().repeat(32),
        signingPublicKey = ByteArray(32),
        agreementPublicKey = ByteArray(32),
        displayName = name,
        lastSeenAt = 0,
        hopDistance = 1,
        verified = verified,
    )

    @Test
    fun `a new identity using a verified person's name is flagged, the verified one is not`() {
        val ben = peer('a', "Ben", verified = true)
        val impostor = peer('b', " ben ")
        val other = peer('c', "Cy")
        assertEquals(setOf(impostor.peerId), findNameCollisions(listOf(ben, impostor, other)))
    }

    @Test
    fun `no verified peers means no warnings`() {
        assertTrue(findNameCollisions(listOf(peer('a', "Ben"), peer('b', "Ben"))).isEmpty())
    }

    @Test
    fun `reachability uses hop distance and the 90 second window`() {
        assertEquals(Reachability.DIRECT, reachabilityOf(1, lastSeenAt = 0, now = 90_000))
        assertEquals(Reachability.RELAYED, reachabilityOf(8, lastSeenAt = 0, now = 1_000))
        assertEquals(Reachability.UNREACHABLE, reachabilityOf(1, lastSeenAt = 0, now = 90_001))
        assertEquals(Reachability.UNREACHABLE, reachabilityOf(null, lastSeenAt = 0, now = 0))
    }
}
