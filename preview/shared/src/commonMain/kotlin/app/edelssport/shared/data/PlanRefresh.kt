package app.edelssport.shared.data

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** How often a working schedule is read again. */
val PlanRefreshInterval: Duration = 5.minutes

/**
 * The longest a single schedule attempt may take, directory and plan together. Past it the attempt counts as failed,
 * even if a name lookup or the plan page never answers, so a stalled network can never stop later attempts.
 */
val PlanAttemptDeadline: Duration = 60.seconds

private val retrySteps = listOf(30.seconds, 1.minutes, 2.minutes)

/**
 * Wait before the next attempt after [failures] failed ones in a row: the regular interval after a success, then
 * 30 s, 1 min and 2 min, and the regular interval again from the fourth failure on. A short outage (Wi-Fi reconnect,
 * a slow name lookup) is over within a minute; a long one does not keep the device busy.
 */
fun planRetryDelay(failures: Int): Duration =
    if (failures <= 0) PlanRefreshInterval else retrySteps.getOrElse(failures - 1) { PlanRefreshInterval }
