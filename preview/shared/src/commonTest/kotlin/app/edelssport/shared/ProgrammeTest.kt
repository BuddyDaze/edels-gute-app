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

    @Test fun openEndedBroadcastsStopCountingAsLiveAfterTheSportsLongestRun() {
        // 10:00 Berlin = 09:00Z; neither slot has a successor on its lane.
        val p = programme(row("10:00", "A", "Bundesliga: Köln - Mainz"), row("10:00", "B", "PDC Darts WM"))
        fun liveAt(utc: String) = p.live(Instant.parse(utc)).map { it.sender }.sorted()
        assertEquals(listOf("A", "B"), liveAt("2026-03-28T11:30:00Z"))
        assertEquals(listOf("B"), liveAt("2026-03-28T12:30:00Z"))
        assertEquals(emptyList(), liveAt("2026-03-28T14:30:00Z"))
    }

    @Test fun implausiblyLateSuccessorIsNotTreatedAsTheEnd() {
        val p = programme(row("10:00", "A", "Bundesliga: Köln - Mainz"), row("17:00", "A", "Sportschau"))
        val match = p.events.first()
        assertNull(match.plannedEnd())
        assertEquals(match.start + kotlin.time.Duration.parse("3h"), match.liveUntil())
        val short = programme(row("10:00", "A", "Bundesliga: Köln - Mainz"), row("12:00", "A", "Sportschau")).events.first()
        assertEquals(short.nextOnChannel, short.plannedEnd())
    }

    @Test fun fetzSubchannelsOnlyBoundSameRecognisedLane() {
        val p = programme(row("10:00", "Fetz HP", "One", "Fetz PL"), row("11:00", "Fetz HP", "Two", "Fetz Mix 2"), row("12:00", "Fetz HP", "Three", "fetz pl"), row("13:00", "Fetz HP", "Unknown", "other"))
        assertEquals(p.events[2].start, p.events[0].nextOnChannel)
        assertNull(p.events[1].nextOnChannel)
        assertNull(p.events[3].nextOnChannel)
    }

    @Test fun scheduleRowsPointAtTheirBroadcast() {
        val p = programme(row("Sa."), row("10:00", "ARD", "Bundesliga: Köln - Mainz"), row("So"), row("12:00", "ZDF", "Biathlon"))
        assertNull(p.eventAt(0))
        assertEquals("Bundesliga: Köln - Mainz", p.eventAt(1)?.title)
        assertNull(p.eventAt(2))
        assertEquals("ZDF", p.eventAt(3)?.sender)
        assertNull(p.eventAt(9))
    }

    @Test fun markerAfterFirstEventAndApproximateTimes() {
        val p = programme(row("ca. 09:15 Uhr", "A", "First"), row("So"), row("25:00", "A", "Invalid"), row("10:00", "A", "Second"))
        assertEquals("2026-03-28T08:15:00Z", p.events[0].start.toString())
        assertTrue(p.events[0].approximate)
        assertEquals("2026-03-29T08:00:00Z", p.events[1].start.toString())
    }
}
