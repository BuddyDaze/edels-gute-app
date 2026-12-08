package app.edelssport.shared.data

import app.edelssport.shared.Competition
import app.edelssport.shared.Crest
import app.edelssport.shared.Programme
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

data class Score(val home: Int, val away: Int) {
    init {
        require(home >= 0 && away >= 0)
    }
}

enum class ResultPhase { FINISHED, HALF_TIME_SCORE, INTERIM_SCORE }

data class ResultDisplay(val score: Score?, val phase: ResultPhase?, val visibleUntil: Instant? = null) {
    fun at(now: Instant): ResultDisplay = if (visibleUntil != null && now >= visibleUntil) {
        ResultDisplay(null, null)
    } else this
}
data class SportMatch(
    val competition: Competition,
    val homeCrest: Crest?,
    val awayCrest: Crest?,
    val result: ResultDisplay,
)

fun confirmedResult(
    now: Instant,
    start: Instant,
    checkedAt: Instant,
    editedAt: Instant?,
    finished: Boolean,
    reportedScore: Score?,
    halfTimeOnly: Boolean,
): ResultDisplay {
    if (now < start) return ResultDisplay(null, null)
    if (finished) return ResultDisplay(reportedScore, ResultPhase.FINISHED)
    if (reportedScore == null || editedAt == null || editedAt < start ||
        checkedAt + 10.minutes <= now || now >= start + 4.hours
    ) return ResultDisplay(null, null)
    return ResultDisplay(
        reportedScore,
        if (halfTimeOnly) ResultPhase.HALF_TIME_SCORE else ResultPhase.INTERIM_SCORE,
        minOf(checkedAt + 10.minutes, start + 4.hours),
    )
}

enum class ScheduleStatus { LOADING, READY, STORED, UNAVAILABLE }

data class ProgrammeState(
    val programme: Programme? = null,
    val senders: List<String> = emptyList(),
    val matches: Map<String, SportMatch> = emptyMap(),
    val refreshFailed: Boolean = false,
    val senderDirectoryCheckedAt: Instant? = null,
    /** Broadcasts of the last 28 days, for the station order (see [stationOrder]). */
    val seen: List<SeenBroadcast> = emptyList(),
) {
    fun scheduleStatus(now: Instant): ScheduleStatus = when {
        programme != null && (refreshFailed || programme.savedAt + 10.minutes < now) -> ScheduleStatus.STORED
        programme != null -> ScheduleStatus.READY
        refreshFailed -> ScheduleStatus.UNAVAILABLE
        else -> ScheduleStatus.LOADING
    }
}
