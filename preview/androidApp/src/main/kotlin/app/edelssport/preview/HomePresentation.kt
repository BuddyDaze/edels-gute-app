package app.edelssport.preview

import app.edelssport.shared.Broadcast
import app.edelssport.shared.Sport
import app.edelssport.shared.SportEvent
import app.edelssport.shared.crestFor
import app.edelssport.shared.data.ProgrammeState
import app.edelssport.shared.data.ResultPhase
import app.edelssport.shared.data.ScheduleStatus
import app.edelssport.shared.ui.TvCard
import app.edelssport.shared.ui.TvFilter
import app.edelssport.shared.ui.TvFilterIcon
import app.edelssport.shared.ui.TvHomeState
import app.edelssport.shared.ui.TvRow
import app.edelssport.shared.ui.TvTeam
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Instant

private val berlin = ZoneId.of("Europe/Berlin")
private val date = DateTimeFormatter.ofPattern("EEE, d. MMMM", Locale.GERMAN).withZone(berlin)
private val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.GERMAN).withZone(berlin)
private val day = DateTimeFormatter.ofPattern("EEE", Locale.GERMAN).withZone(berlin)
private val directoryTime = DateTimeFormatter.ofPattern("dd.MM., HH:mm", Locale.GERMAN).withZone(berlin)

private fun Instant.javaInstant() = java.time.Instant.ofEpochSecond(epochSeconds, nanosecondsOfSecond.toLong())

internal fun scheduleMessage(status: ScheduleStatus): String? = when (status) {
    ScheduleStatus.LOADING -> "Sendeplan wird geladen …"
    ScheduleStatus.READY -> null
    ScheduleStatus.STORED -> "Gespeicherter Sendeplan"
    ScheduleStatus.UNAVAILABLE -> "Sendeplan derzeit nicht verfügbar"
}

private fun Sport.filterIcon() = when (this) {
    Sport.FOOTBALL -> TvFilterIcon.FOOTBALL
    Sport.RACING -> TvFilterIcon.MOTORSPORT
    Sport.DARTS -> TvFilterIcon.DARTS
    Sport.HANDBALL -> TvFilterIcon.HANDBALL
    Sport.COMBAT -> TvFilterIcon.COMBAT
    Sport.HOCKEY -> TvFilterIcon.HOCKEY
    Sport.WINTER -> TvFilterIcon.WINTER
    Sport.AMERICAN_FOOTBALL -> TvFilterIcon.AMERICAN_FOOTBALL
    Sport.OTHER -> TvFilterIcon.OTHER
}

private fun Sport.artwork(id: String): String? = when (this) {
    Sport.FOOTBALL -> if (id.hashCode() % 2 == 0) "pitch_amber" else "pitch_dusk"
    Sport.RACING -> "racing"
    Sport.HOCKEY -> "hockey"
    Sport.WINTER -> "winter"
    else -> null
}

internal fun ProgrammeState.tvHome(
    now: Instant,
    filter: String,
    focus: String?,
    restoreToken: Int,
): TvHomeState {
    val current = programme?.live(now).orEmpty()
    val next = programme?.upcoming(now).orEmpty()
    val kinds = (current + next).associate { it.id to SportEvent.from(it) }
    val visibleSports = kinds.values.map { it.sport }.toSet()
    val filters = listOf(TvFilter("all", "Alle")) + Sport.entries.filter { it in visibleSports }
        .map { TvFilter(it.name, it.label, it.filterIcon()) }
    val selected = filter.takeIf { key -> filters.any { it.id == key } } ?: "all"

    fun card(event: Broadcast, onAir: Boolean): TvCard? {
        val sport = kinds.getValue(event.id)
        if (selected != "all" && sport.sport.name != selected) return null
        val match = matches[event.id]
        val competition = match?.competition ?: sport.competition
        val phase = match?.result?.phase
        val status = when (phase) {
            ResultPhase.FINISHED -> "Beendet"
            ResultPhase.HALF_TIME_SCORE -> "Halbzeitstand"
            ResultPhase.INTERIM_SCORE -> "Zwischenstand"
            null -> when {
                !onAir -> null
                programme != null && scheduleStatus(now) == ScheduleStatus.STORED -> "Gespeichert"
                event.nextOnChannel == null -> "Ende offen"
                else -> "Laut Plan"
            }
        }
        val kickOff = event.start.javaInstant()
        val datePrefix = if (kickOff.atZone(berlin).toLocalDate() != now.javaInstant().atZone(berlin).toLocalDate()) {
            day.format(kickOff) + " · "
        } else ""
        val time = datePrefix + (if (event.approximate) "ca. " else if (onAir) "ab " else "") + clock.format(kickOff)
        val sender = event.info.trim().takeIf { event.sender.equals("Fetz HP", true) && fetzLane.matches(it) }
            ?: event.sender.ifBlank { "Sender offen" }
        return TvCard(
            id = event.id,
            title = event.title,
            subtitle = (competition?.label ?: sport.sport.label).takeUnless { it.equals(event.title, true) }.orEmpty(),
            status = status,
            artworkKey = sport.sport.artwork(event.id),
            score = match?.result?.score?.let { "${it.home} : ${it.away}" },
            badgeArtworkKey = competition?.wordmark?.takeIf(String::isNotBlank),
            home = sport.teams?.home?.let { TvTeam(it, (match?.homeCrest ?: crestFor(it))?.let { crest -> "club_${crest.name.lowercase()}" }) },
            away = sport.teams?.away?.let { TvTeam(it, (match?.awayCrest ?: crestFor(it))?.let { crest -> "club_${crest.name.lowercase()}" }) },
            detail = time,
            sender = sender,
        )
    }

    val (ended, airing) = current.partition { matches[it.id]?.result?.phase == ResultPhase.FINISHED }
    val rows = listOf(
        TvRow("airing", "Läuft gerade", airing.mapNotNull { card(it, true) }),
        TvRow("upcoming", "Demnächst", next.mapNotNull { card(it, false) }),
        TvRow("ended", "Beendet", ended.mapNotNull { card(it, true) }),
        TvRow(
            "stations", "Alle Sender", senders.map { TvCard("station:$it", it) },
            senderDirectoryCheckedAt?.let { "Stand ${directoryTime.format(it.javaInstant())}" }
                ?: "Stand unbekannt",
        ),
    ).filter { it.cards.isNotEmpty() }

    return TvHomeState(
        filters, selected, rows, focus, restoreToken, scheduleMessage(scheduleStatus(now)),
        dateLabel = date.format(now.javaInstant()),
    )
}

private val fetzLane = Regex("""fetz (?:pl|mix(?: \d+)?|\d+)""", RegexOption.IGNORE_CASE)
