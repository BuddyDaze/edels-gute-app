package app.edelssport.shared.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class PlanRefreshTest {
    @Test
    fun aWorkingPlanIsReadEveryFiveMinutes() {
        assertEquals(5.minutes, planRetryDelay(0))
    }

    @Test
    fun failuresRetrySoonThenFallBackToTheRegularInterval() {
        assertEquals(listOf(30.seconds, 1.minutes, 2.minutes, 5.minutes, 5.minutes), (1..5).map(::planRetryDelay))
    }

    @Test
    fun anAttemptEndsWellBeforeTheNextRegularOne() {
        assertTrue(PlanAttemptDeadline < planRetryDelay(1) * 3)
        assertTrue(PlanAttemptDeadline < PlanRefreshInterval)
    }
}
