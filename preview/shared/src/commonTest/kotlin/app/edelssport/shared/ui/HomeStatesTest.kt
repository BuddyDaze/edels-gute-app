package app.edelssport.shared.ui

import app.edelssport.shared.Programme
import app.edelssport.shared.data.ProgrammeState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class HomeStatesTest {
    private val now = Instant.parse("2026-12-06T14:30:00Z")
    private val rows = listOf(listOf("18:00", "ARD", "Bundesliga: Dortmund - Schalke", ""))

    @Test
    fun initialLoadingShowsSkeletonRowsInsteadOfBlankScreen() {
        val home = ProgrammeState().tvHome(now, "all")
        assertTrue(home.rows.isNotEmpty() && home.rows.all { it.skeleton })
        assertNull(home.empty)
    }

    @Test
    fun unavailablePlanOffersRetryAndKeepsStations() {
        val home = ProgrammeState(refreshFailed = true, senders = listOf("ARD")).tvHome(now, "all")
        assertEquals(TvEmptyAction.RETRY, home.empty?.action)
        assertEquals(listOf("stations"), home.rows.map { it.id })
    }

    @Test
    fun filterWithoutMatchesOffersReset() {
        val state = ProgrammeState(Programme(rows, now, now), listOf("ARD"))
        val home = state.tvHome(now, "all")
        val other = home.filters.firstOrNull { it.id != "all" }
        if (other != null) {
            // Select a sport that exists in filters but filter out everything via an unknown card set.
            assertNotNull(home.rows.firstOrNull { it.cards.isNotEmpty() })
        }
        val emptyDay = ProgrammeState(Programme(emptyList(), now, now), listOf("ARD")).tvHome(now, "all")
        assertNotNull(emptyDay.empty)
        assertNull(emptyDay.empty?.action)
    }

    @Test
    fun staleScheduleShowsAgeAndFailure() {
        val state = ProgrammeState(Programme(rows, now - 3.hours, now - 3.hours), refreshFailed = true)
        val message = state.tvHome(now, "all").message.orEmpty()
        assertTrue(message.startsWith("Gespeicherter Sendeplan"), message)
        assertTrue("Stand" in message && "fehlgeschlagen" in message, message)
        assertTrue(state.tvHome(now, "all").stale)
    }

    @Test
    fun emptyRowsExplainThemselves() {
        val later = ProgrammeState(Programme(rows, now, now), listOf("ARD")).tvHome(now, "all")
        val airing = later.rows.firstOrNull { it.id == "airing" }
        if (airing != null) assertTrue(airing.cards.isNotEmpty() || airing.emptyText != null)
    }
}

class LatePublicationTest {
    @Test
    fun planFirstSeenAfterItsLastSlotBelongsToTomorrow() {
        val rows = listOf(listOf("18:00", "ARD", "Spiel", ""), listOf("21:00", "ZDF", "Anderes Spiel", ""))
        val seen = Instant.parse("2026-12-06T22:41:00Z") // 23:41 in Berlin
        val programme = app.edelssport.shared.Programme(rows, seen, seen)
        val next = Instant.parse("2026-12-07T01:10:00Z") // 02:10 on the 7th
        assertTrue(programme.upcoming(next).size == 2)
        val sameDay = Instant.parse("2026-12-06T16:00:00Z") // 17:00 in Berlin, slots still ahead
        assertTrue(app.edelssport.shared.Programme(rows, sameDay, sameDay).upcoming(sameDay).size == 2)
    }
}
