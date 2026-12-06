package app.edelssport.shared

import kotlin.test.*
import kotlin.time.Instant

class ProgrammeTest {
    private val observed = Instant.parse("2026-03-28T12:00:00Z")
    private fun programme(vararg rows: List<String>) = Programme(rows.toList(), observed, observed)
    private fun row(time: String, sender: String = "", title: String = "", info: String = "") = listOf(time, sender, title, info)

    @Test fun headingsResolveNearestAndAdvanceAcrossDst() {
        val p = programme(row("Sa."), row("23:00", "A", "Late"), row("So"), row("03:30", "A", "Early"))
        assertEquals(listOf("2026-03-28T22:00:00Z", "2026-03-29T01:30:00Z"), p.events.map { it.start.toString() })
        assertNull(p.events.first().nextOnChannel)
        assertEquals(emptyList(), p.live(Instant.parse("2026-03-28T23:30:00Z")))
    }

    @Test fun gapsAndOverlapsFollowBerlinZoneRules() {
        val spring = programme(row("So"), row("02:30", "A", "Gap"))
        assertEquals("2026-03-29T01:30:00Z", spring.events.single().start.toString())
        val autumnAt = Instant.parse("2026-10-24T12:00:00Z")
        val autumn = Programme(listOf(row("So"), row("02:30", "A", "Overlap")), autumnAt, autumnAt)
        assertEquals("2026-10-25T00:30:00Z", autumn.events.single().start.toString())
    }

    @Test fun duplicatesAndChannelBoundsPreserveFirstAndStrictTimes() {
        val p = programme(row("10:00", "A", "One", "first"), row("10:00", "A", "One", "duplicate"), row("10:00", "a", "Parallel"), row("11:00", " A ", "Next"), row("12:00", "B", "Other"))
        assertEquals(4, p.events.size)
        assertEquals("first", p.events.first().info)
        assertEquals(p.events[2].start, p.events.first().nextOnChannel)
        assertEquals(listOf("Next"), p.live(Instant.parse("2026-03-28T10:00:00Z")).map { it.title })
        assertEquals(listOf("Other"), p.upcoming(Instant.parse("2026-03-28T10:00:00Z")).map { it.title })
    }

    @Test fun fetzSubchannelsOnlyBoundSameRecognisedLane() {
        val p = programme(row("10:00", "Fetz HP", "One", "Fetz PL"), row("11:00", "Fetz HP", "Two", "Fetz Mix 2"), row("12:00", "Fetz HP", "Three", "fetz pl"), row("13:00", "Fetz HP", "Unknown", "other"))
        assertEquals(p.events[2].start, p.events[0].nextOnChannel)
        assertNull(p.events[1].nextOnChannel)
        assertNull(p.events[3].nextOnChannel)
    }

    @Test fun markerAfterFirstEventAndApproximateTimes() {
        val p = programme(row("ca. 09:15 Uhr", "A", "First"), row("So"), row("25:00", "A", "Invalid"), row("10:00", "A", "Second"))
        assertEquals("2026-03-28T08:15:00Z", p.events[0].start.toString())
        assertTrue(p.events[0].approximate)
        assertEquals("2026-03-29T08:00:00Z", p.events[1].start.toString())
    }
}
