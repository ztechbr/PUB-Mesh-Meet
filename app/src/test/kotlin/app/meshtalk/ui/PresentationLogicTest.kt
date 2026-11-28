package app.meshtalk.ui

import app.meshtalk.core.model.PeerId
import app.meshtalk.data.db.MessageStatus
import app.meshtalk.data.repo.ChatMessage
import app.meshtalk.data.repo.PeerSummary
import app.meshtalk.data.repo.Reachability
import app.meshtalk.ui.chat.ChatRow
import app.meshtalk.ui.chat.withDateSeparators
import app.meshtalk.ui.components.initialsOf
import app.meshtalk.ui.components.radarAngleDegrees
import app.meshtalk.ui.components.radarDescription
import app.meshtalk.ui.components.radarRing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ADR-0019: pure presentation helpers added by the UI refactor. */
class PresentationLogicTest {
    private val day = 24L * 60 * 60 * 1000

    private fun msg(id: String, at: Long) = ChatMessage(id, "t", outgoing = false, status = MessageStatus.RECEIVED, createdAt = at)

    @Test
    fun `date separators appear once per calendar day`() {
        val now = 1_700_000_000_000L
        val rows = withDateSeparators(listOf(msg("a", now - day), msg("b", now - day + 1_000), msg("c", now)), now)
        assertEquals(5, rows.size)
        assertEquals("Yesterday", (rows[0] as ChatRow.Day).label)
        assertEquals("Today", (rows[3] as ChatRow.Day).label)
        assertTrue(withDateSeparators(emptyList()).isEmpty())
    }

    @Test
    fun `initials are short and upper-case`() {
        assertEquals("AN", initialsOf("ana"))
        assertEquals("BC", initialsOf("ben  cy"))
        assertEquals("?", initialsOf("   "))
    }

    @Test
    fun `radar uses reachability rings and explains they are not distance or direction`() {
        assertEquals(0, radarRing(Reachability.DIRECT))
        assertEquals(1, radarRing(Reachability.RELAYED))
        assertNull(radarRing(Reachability.UNREACHABLE))

        val peers = listOf(
            PeerSummary(PeerId("a".repeat(32)), "Ana", "#AAAA", Reachability.DIRECT, verified = false),
            PeerSummary(PeerId("b".repeat(32)), "Ben", "#BBBB", Reachability.RELAYED, verified = true),
        )
        val text = radarDescription(peers)
        assertTrue(text.contains("1 person on a direct link"))
        assertTrue(text.contains("1 through other phones"))
        assertTrue(text.contains("not distance or direction"))

        val ring = app.meshtalk.ui.components.radarRingAngles(listOf("a".repeat(32), "b".repeat(32), "c".repeat(32), "d".repeat(32)))
        val sorted = ring.values.sorted()
        sorted.zipWithNext().forEach { (x, y) -> assertEquals(90f, y - x, 0.01f) } // evenly spread, no overlap

        val angle = radarAngleDegrees("a".repeat(32))
        assertTrue(angle in 0f..359f)
        assertEquals(angle, radarAngleDegrees("a".repeat(32)))
    }
}
