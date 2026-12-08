package app.edelssport.shared.data

import app.edelssport.shared.Programme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class ProgrammePresentationTest {
    private val start = Instant.parse("2026-12-06T14:30:00Z")
    private val score = Score(0, 0)

    @Test
    fun lastValidScheduleSurvivesFailureAndExpiry() {
        val programme = Programme(listOf(listOf("15:30", "ARD", "Beispiel", "")), start, start)
        val state = ProgrammeState(programme, listOf("ARD"))
        assertEquals(ScheduleStatus.READY, state.scheduleStatus(start))
        assertEquals(ScheduleStatus.STORED, state.copy(refreshFailed = true).scheduleStatus(start))
        assertEquals(ScheduleStatus.STORED, state.scheduleStatus(start + 11.minutes))
        assertEquals(ScheduleStatus.UNAVAILABLE, ProgrammeState(refreshFailed = true).scheduleStatus(start))
    }

    @Test
    fun onlyDocumentedResultsAreShown() {
        val now = start + 5.minutes
        assertEquals(ResultDisplay(null, null), confirmedResult(start - 1.minutes, start, now, now, true, score, false))
        assertEquals(ResultDisplay(null, null), confirmedResult(now, start, now, null, false, score, false))
        assertEquals(ResultDisplay(null, null), confirmedResult(now, start, now - 11.minutes, now, false, score, false))
        assertEquals(ResultDisplay(score, ResultPhase.HALF_TIME_SCORE, now + 10.minutes), confirmedResult(now, start, now, now, false, score, true))
        assertEquals(ResultDisplay(score, ResultPhase.INTERIM_SCORE, now + 10.minutes), confirmedResult(now, start, now, now, false, score, false))
        assertEquals(
            ResultDisplay(null, null),
            confirmedResult(now, start, now, now, false, score, false).at(now + 10.minutes),
        )
        assertEquals(ResultDisplay(score, ResultPhase.FINISHED), confirmedResult(now, start, start, start, true, score, false))
    }
}
