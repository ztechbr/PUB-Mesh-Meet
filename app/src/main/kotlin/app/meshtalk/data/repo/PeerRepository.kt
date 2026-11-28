package app.meshtalk.data.repo

import app.meshtalk.core.model.PeerId
import app.meshtalk.core.routing.Clock
import app.meshtalk.core.routing.PeerDirectory
import app.meshtalk.core.routing.PeerKeys
import app.meshtalk.data.db.PeerDao
import app.meshtalk.data.db.PeerEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

enum class Reachability { DIRECT, RELAYED, UNREACHABLE }

/** data-model.md "Reachability state": 90 s freshness window, 1 = direct, 2–8 = relayed. */
fun reachabilityOf(hopDistance: Int?, lastSeenAt: Long, now: Long): Reachability = when {
    hopDistance == null || now - lastSeenAt > PeerRepository.FRESH_WINDOW_MS -> Reachability.UNREACHABLE
    hopDistance == 1 -> Reachability.DIRECT
    hopDistance in 2..8 -> Reachability.RELAYED
    else -> Reachability.UNREACHABLE
}

/**
 * FR-020 / Story 4: ids of *unverified* peers using the same display name (ignoring case and
 * surrounding spaces) as a *verified* peer with a different identity.
 */
fun findNameCollisions(peers: List<PeerEntity>): Set<String> {
    val verifiedNames = peers.filter { it.verified }.map { it.displayName.trim().lowercase() }.toSet()
    if (verifiedNames.isEmpty()) return emptySet()
    return peers.filter { !it.verified && it.displayName.trim().lowercase() in verifiedNames }.map { it.peerId }.toSet()
}

data class PeerSummary(
    val peerId: PeerId,
    val displayName: String,
    val shortId: String,
    val reachability: Reachability,
    val verified: Boolean,
    val nameCollision: Boolean = false,
)

@Singleton
class PeerRepository @Inject constructor(
    private val dao: PeerDao,
    private val clock: Clock,
) : PeerDirectory {
    private val writeLock = Mutex()

    /** FR-007, FR-008: upsert on every valid ANNOUNCE, keeping the verified flag. */
    override suspend fun onAnnounce(keys: PeerKeys, displayName: String, hopDistance: Int, at: Long) {
        writeLock.withLock {
            val existing = dao.get(keys.peerId.hex)
            val stillFresh = existing?.hopDistance != null && at - existing.lastSeenAt <= FRESH_WINDOW_MS
            val distance = if (stillFresh) minOf(existing!!.hopDistance!!, hopDistance) else hopDistance
            dao.upsert(
                PeerEntity(
                    peerId = keys.peerId.hex,
                    signingPublicKey = keys.signingPublicKey,
                    agreementPublicKey = keys.agreementPublicKey,
                    displayName = displayName,
                    lastSeenAt = at,
                    hopDistance = distance,
                    verified = existing?.verified ?: false,
                    verifiedAt = existing?.verifiedAt,
                ),
            )
        }
    }

    override suspend fun keysFor(peerId: PeerId): PeerKeys? =
        dao.get(peerId.hex)?.let { PeerKeys(PeerId(it.peerId), it.signingPublicKey, it.agreementPublicKey) }

    suspend fun displayNameOf(peerId: String): String? = dao.get(peerId)?.displayName

    /** FR-019: after the two people compared codes in person. */
    suspend fun markVerified(peerId: String) {
        writeLock.withLock {
            val peer = dao.get(peerId) ?: return
            if (!peer.verified) dao.upsert(peer.copy(verified = true, verifiedAt = clock.now()))
        }
    }

    fun observeEntity(peerId: String): Flow<PeerEntity?> = dao.observe(peerId)

    /** Reachable people first, then by name; re-evaluated every few seconds so stale peers drop out. */
    fun observeNearby(): Flow<List<PeerSummary>> =
        combine(dao.observeAll(), ticker()) { peers, now ->
            val collisions = findNameCollisions(peers)
            peers.map { it.toSummary(now, it.peerId in collisions) }
                .sortedWith(compareBy<PeerSummary> { it.reachability.ordinal }.thenBy { it.displayName.lowercase() })
        }

    fun observePeer(peerId: String): Flow<PeerSummary?> =
        combine(dao.observeAll(), ticker()) { peers, now ->
            val collisions = findNameCollisions(peers)
            peers.firstOrNull { it.peerId == peerId }?.toSummary(now, peerId in collisions)
        }

    /** Names of verified people that someone else is now also using (shown as a warning). */
    fun observeCollidingNames(): Flow<List<String>> = dao.observeAll().map { peers ->
        val ids = findNameCollisions(peers)
        peers.filter { it.peerId in ids }.map { it.displayName }.distinct()
    }

    private fun ticker(): Flow<Long> = flow {
        while (true) {
            emit(clock.now())
            delay(TICK_MS)
        }
    }

    private fun PeerEntity.toSummary(now: Long, collision: Boolean): PeerSummary {
        val id = PeerId(peerId)
        return PeerSummary(
            peerId = id,
            displayName = displayName,
            shortId = id.shortId.toString(),
            reachability = reachabilityOf(hopDistance, lastSeenAt, now),
            verified = verified,
            nameCollision = collision,
        )
    }

    companion object {
        const val FRESH_WINDOW_MS = 90_000L
        private const val TICK_MS = 5_000L
    }
}
