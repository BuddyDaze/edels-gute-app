package app.edelssport.shared.data

import app.edelssport.shared.Programme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class StationUsageTest {
    private val now = Instant.parse("2026-12-06T14:30:00Z")
    private fun plan(vararg rows: List<String>) = Programme(rows.toList(), now, now)
    private fun row(time: String, sender: String, title: String, info: String = "") = listOf(time, sender, title, info)

    @Test
    fun mostUsedStationsComeFirstAndTiesKeepTheDirectoryOrder() {
        val programme = plan(row("15:00", "ZDF", "Biathlon"), row("16:00", "ZDF", "Skispringen"), row("18:00", "Sport1", "Darts"))
        val state = ProgrammeState(programme, senders = listOf("Das Erste", "Sky", "ZDF", "Sport1", "DAZN"))
        assertEquals(listOf("ZDF", "Sport1", "Das Erste", "Sky", "DAZN"), state.stationOrder(now))
    }

    @Test
    fun planNamesMatchTheDirectorysSpelling() {
        val state = ProgrammeState(plan(row("15:00", "ARD", "Biathlon")), senders = listOf("ZDF", "Das Erste"))
        assertEquals(listOf("Das Erste", "ZDF"), state.stationOrder(now))
    }

    @Test
    fun fetzRowsCountForTheLaneTheyRunOn() {
        val programme = plan(row("15:00", "Fetz HP", "Handball", "Fetz 3"), row("16:00", "Fetz HP", "Tennis", "Fetz 3"))
        val state = ProgrammeState(programme, senders = listOf("Fetz HP", "Fetz 1", "Fetz 3"))
        assertEquals(listOf("Fetz 3", "Fetz HP", "Fetz 1"), state.stationOrder(now))
    }

    @Test
    fun usageRollsOverTwentyEightDaysAndCountsEachBroadcastOnce() {
        val old = SeenBroadcast("old", "Sky", now - 29.days)
        val recent = List(3) { SeenBroadcast("dazn$it", "DAZN", now - (it + 1).days) }
        val programme = plan(row("15:00", "ZDF", "Biathlon"))
        // The same plan read twice, as the five-minute refresh does, must not count twice.
        val seen = (listOf(old) + recent).record(programme, now).record(programme, now)
        assertEquals(4, seen.size)
        assertEquals(setOf("DAZN", "ZDF"), seen.map { it.station }.toSet())
        val state = ProgrammeState(programme, senders = listOf("Sky", "ZDF", "DAZN"), seen = seen)
        assertEquals(listOf("DAZN", "ZDF", "Sky"), state.stationOrder(now))
    }

    @Test
    fun usageSurvivesTheSnapshotAndBadInputIsIgnored() {
        val state = ProgrammeState(senders = listOf("ZDF"), seen = listOf(SeenBroadcast("a", "ZDF", now)))
        assertEquals(state.seen, decodeScheduleSnapshot(state.encodeScheduleSnapshot())?.seen)
        assertEquals(emptyList(), decodeSeen("not json"))
        assertEquals(emptyList(), decodeSeen("""[["", "ZDF", 1], ["b", "", 1], ["c", "ZDF", "x"]]"""))
    }
}
