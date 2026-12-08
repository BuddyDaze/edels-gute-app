package app.edelssport.shared.ui

import app.edelssport.shared.Broadcast
import app.edelssport.shared.Sport
import app.edelssport.shared.SportEvent
import app.edelssport.shared.crestFor
import app.edelssport.shared.plannedEnd
import app.edelssport.shared.programmeZone
import app.edelssport.shared.data.ProgrammeState
import app.edelssport.shared.data.ResultPhase
import app.edelssport.shared.data.ScheduleStatus
import app.edelssport.shared.data.stationKey
import app.edelssport.shared.data.stationOrder
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

private val weekdays = listOf("Mo.", "Di.", "Mi.", "Do.", "Fr.", "Sa.", "So.")
private val months = listOf(
    "Januar", "Februar", "März", "April", "Mai", "Juni",
    "Juli", "August", "September", "Oktober", "November", "Dezember",
)

private fun LocalDate.weekdayLabel() = weekdays[dayOfWeek.ordinal]
private fun LocalDateTime.timeLabel() = "${hour.twoDigits()}:${minute.twoDigits()}"
private fun Int.twoDigits() = toString().padStart(2, '0')

fun scheduleMessage(status: ScheduleStatus): String? = when (status) {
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
    Sport.TENNIS -> TvFilterIcon.TENNIS
    Sport.BASKETBALL -> TvFilterIcon.BASKETBALL
    Sport.CYCLING -> TvFilterIcon.CYCLING
    Sport.OTHER -> TvFilterIcon.OTHER
}

fun ProgrammeState.tvHome(
    now: Instant,
    filter: String,
): TvHomeState {
    val today = now.toLocalDateTime(programmeZone).date
    val sourceStatus = scheduleStatus(now)
    val current = programme?.live(now).orEmpty()
    val next = programme?.upcoming(now).orEmpty()
    // The whole programme is read so that a Konfi row that already ended still names the league of its games.
    val clues = SportEvent.all(programme?.events.orEmpty())
    val kinds = (current + next).associate { it.id to (clues[it.id] ?: SportEvent.from(it)) }
    val visibleSports = kinds.values.map { it.sport }.toSet()
    val filters = listOf(TvFilter("all", "Alle")) + Sport.entries.filter { it in visibleSports }
        .map { TvFilter(it.name, it.label, it.filterIcon()) }
    val selected = filter.takeIf { key -> filters.any { it.id == key } } ?: "all"

    fun card(event: Broadcast, onAir: Boolean): TvCard? {
        val sport = kinds.getValue(event.id)
        if (selected != "all" && sport.sport.name != selected) return null
        val match = matches[event.id]
        val competition = match?.competition ?: sport.competition
        val result = match?.result?.at(now)
        val phase = result?.phase
        val kickOff = event.start.toLocalDateTime(programmeZone)
        val datePrefix = if (kickOff.date != today) {
            kickOff.date.weekdayLabel() + " · "
        } else ""
        val time = datePrefix + (if (event.approximate) "ca. " else "") + kickOff.timeLabel()
        val live = onAir && phase != ResultPhase.FINISHED
        val end = event.plannedEnd()
        // Scores are not shown (decision of 7 Dec 2026), so live cards say only since when and until when.
        val detail = when {
            phase == ResultPhase.FINISHED -> "$time · Beendet"
            !live -> time
            end != null -> "seit $time · bis " + end.toLocalDateTime(programmeZone).timeLabel()
            else -> "seit $time · Ende offen"
        }
        val progress = end?.takeIf { live }?.let {
            ((now - event.start) / (it - event.start)).toFloat().coerceIn(0f, 1f)
        }
        val sender = event.info.trim().takeIf { event.sender.equals("Fetz HP", true) && fetzLane.matches(it) }
            ?: event.sender.ifBlank { "Sender offen" }
        return TvCard(
            id = event.id,
            title = event.title,
            subtitle = (competition?.label ?: sport.sport.label).takeUnless { it.equals(event.title, true) }.orEmpty(),
            live = live,
            progress = progress,
            artworkKey = sport.sport.actionArtworkKey(event.id),
            icon = sport.sport.filterIcon(),
            note = event.info.trim().takeIf { sport.teams == null && it.isNotBlank() && !fetzLane.matches(it) && !it.equals(event.title, true) }.orEmpty(),
            badgeArtworkKey = competition?.logo,
            home = sport.teams?.home?.let { TvTeam(it, catalogueArtworkKey(sport.sport, it) ?: (match?.homeCrest ?: crestFor(it))?.let { crest -> "club_${crest.name.lowercase()}" }, teamShortName(sport.sport, it)) },
            away = sport.teams?.away?.let { TvTeam(it, catalogueArtworkKey(sport.sport, it) ?: (match?.awayCrest ?: crestFor(it))?.let { crest -> "club_${crest.name.lowercase()}" }, teamShortName(sport.sport, it)) },
            detail = detail,
            sender = sender,
        )
    }

    val (ended, airing) = current.partition { matches[it.id]?.result?.phase == ResultPhase.FINISHED }
    val airingCards = airing.mapNotNull { card(it, true) }
    val upcomingCards = next.mapNotNull { card(it, false) }
    val endedCards = ended.mapNotNull { card(it, true) }
    val eventCards = airingCards.size + upcomingCards.size + endedCards.size
    val loading = sourceStatus == ScheduleStatus.LOADING
    // Most used stations of the last 28 days first, so the ones the plan names most are a press or two away.
    val stations = TvRow(
        "stations", "Alle Sender", stationOrder(now).map { TvCard("station:$it", it, artworkKey = stationLogo(it), monogram = stationMonogram(it)) },
    )
    val updatedLabel = senderDirectoryCheckedAt?.let {
        val minutes = ((now - it).inWholeMinutes).coerceAtLeast(0)
        when {
            minutes < 1 -> "Aktualisiert gerade eben"
            minutes < 60 -> "Aktualisiert vor $minutes min"
            else -> "Aktualisiert vor ${minutes / 60} Std"
        }
    }
    val clock = now.toLocalDateTime(programmeZone).timeLabel()

    val eventRows = when {
        loading -> listOf(TvRow("airing", "Läuft gerade", emptyList(), skeleton = true), TvRow("upcoming", "Demnächst", emptyList(), skeleton = true))
        eventCards == 0 -> emptyList()
        else -> listOf(
            TvRow("airing", "Läuft gerade", airingCards, emptyText = "Gerade läuft keine Veranstaltung."),
            TvRow("upcoming", "Demnächst", upcomingCards, emptyText = "Keine bevorstehenden Veranstaltungen."),
            TvRow("ended", "Beendet", endedCards),
        ).filter { it.cards.isNotEmpty() || it.emptyText != null }
    }
    val empty = when {
        loading || eventCards > 0 -> null
        // Wording of the FigCraft state cards "Nicht verfügbar" and "Keine Treffer".
        programme == null -> TvEmpty(
            "Sendeplan derzeit nicht verfügbar",
            "Versuche den Abruf erneut. Die Senderliste unten bleibt nutzbar.",
            TvEmptyAction.RETRY, "Erneut versuchen",
        )
        selected != "all" -> TvEmpty(
            "Keine Veranstaltungen gefunden",
            "Setze die Filter zurück, um das Programm zu sehen.", TvEmptyAction.RESET_FILTER, "Filter zurücksetzen",
        )
        else -> {
            val planDay = programme.observedAt.toLocalDateTime(programmeZone).date
            if (planDay != today) TvEmpty(
                "Keine Veranstaltungen",
                "Der veröffentlichte Sendeplan stammt vom ${planDay.day}. ${months[planDay.month.ordinal]} und enthält nichts Weiteres.",
                icon = TvEmptyIcon.CLOCK,
            ) else TvEmpty("Keine Veranstaltungen", "Aktuell läuft nichts, und im Sendeplan steht nichts Weiteres an.")
        }
    }

    return TvHomeState(
        filters, selected, eventRows + listOfNotNull(stations.takeIf { it.cards.isNotEmpty() }),
        message = presentationMessage(sourceStatus),
        dateLabel = "${today.weekdayLabel()}, ${today.day}. ${months[today.month.ordinal]}",
        clockLabel = "$clock Uhr",
        updatedLabel = updatedLabel,
        empty = empty, stale = sourceStatus == ScheduleStatus.STORED,
    )
}

private fun ProgrammeState.presentationMessage(status: ScheduleStatus): String? {
    val base = scheduleMessage(status) ?: return null
    if (status != ScheduleStatus.STORED) return base
    val saved = programme?.savedAt?.toLocalDateTime(programmeZone) ?: return base
    val suffix = "Stand ${saved.day.twoDigits()}.${saved.month.ordinal.plus(1).twoDigits()}., ${saved.timeLabel()}"
    return if (refreshFailed) "$base · $suffix · Aktualisierung fehlgeschlagen" else "$base · $suffix"
}

private val fetzLane = Regex("""fetz (?:pl|mix(?: \d+)?|\d+)""", RegexOption.IGNORE_CASE)

/** Short station mark for the tile beside the name: "Fetz 3" -> "3", "SportNews" -> "SN", "DDR 3" -> "D3". */
fun stationMonogram(name: String): String {
    val clean = name.trim()
    if (clean.isEmpty()) return "?"
    // Stations whose everyday name differs from their on-air title.
    knownMarks[stationKey(clean)]?.let { return it }
    val lane = Regex("""fetz\s+(.+)""", RegexOption.IGNORE_CASE).matchEntire(clean)?.groupValues?.get(1)
    if (lane != null) {
        val parts = lane.split(Regex("""\s+"""))
        return if (parts.size == 1) parts[0].take(3).uppercase() else parts.joinToString("") { it.take(1) }.uppercase().take(3)
    }
    val words = clean.split(Regex("""\s+"""))
    if (words.size > 1) return (words.first().take(1) + words.last().take(1)).uppercase()
    if (clean.length <= 3 || (clean.length <= 4 && clean == clean.uppercase())) return clean.uppercase()
    val capitals = clean.filter { it.isUpperCase() || it.isDigit() }
    return when {
        capitals.length in 2..3 && capitals.length < clean.length -> capitals
        else -> clean.take(2).uppercase()
    }
}

/**
 * Three-letter code for a team without a bundled crest, as FigCraft's "Wappen · Kürzel" shows it ("GER"):
 * FIFA codes for national teams, otherwise the initials of a multi-word name or the first three letters.
 */
fun teamCode(name: String): String {
    val clean = name.trim()
    nationCodes[app.edelssport.shared.searchText(clean).replace(" ", "")]?.let { return it }
    val words = clean.split(Regex("""[\s\-./]+""")).filter { word -> word.any(Char::isLetter) }
    val significant = words.filterNot { it.lowercase() in clubAffixes || it.all { c -> c.isDigit() } }.ifEmpty { words }
    return when {
        significant.isEmpty() -> clean.take(3).uppercase()
        significant.size == 1 -> significant[0].filter(Char::isLetter).take(3).uppercase()
        else -> significant.take(3).joinToString("") { it.take(1) }.uppercase()
    }
}

private val clubAffixes = setOf("fc", "sc", "sv", "vfb", "vfl", "tsg", "afc", "cf", "ac", "as", "ss", "rc", "cd", "ud", "sd", "fk", "nk", "sk", "ks", "1.", "bk", "if", "ik")

private val nationCodes = mapOf(
    "deutschland" to "GER", "osterreich" to "AUT", "schweiz" to "SUI", "serbien" to "SRB", "kroatien" to "CRO",
    "frankreich" to "FRA", "spanien" to "ESP", "italien" to "ITA", "england" to "ENG", "schottland" to "SCO",
    "wales" to "WAL", "nordirland" to "NIR", "irland" to "IRL", "niederlande" to "NED", "holland" to "NED",
    "belgien" to "BEL", "portugal" to "POR", "danemark" to "DEN", "schweden" to "SWE", "norwegen" to "NOR",
    "finnland" to "FIN", "island" to "ISL", "polen" to "POL", "tschechien" to "CZE", "slowakei" to "SVK",
    "ungarn" to "HUN", "slowenien" to "SVN", "bosnienherzegowina" to "BIH", "montenegro" to "MNE",
    "nordmazedonien" to "MKD", "albanien" to "ALB", "kosovo" to "KVX", "griechenland" to "GRE", "turkei" to "TUR",
    "rumanien" to "ROU", "bulgarien" to "BUL", "ukraine" to "UKR", "georgien" to "GEO", "israel" to "ISR",
    "luxemburg" to "LUX", "liechtenstein" to "LIE", "usa" to "USA", "kanada" to "CAN", "mexiko" to "MEX",
    "brasilien" to "BRA", "argentinien" to "ARG", "uruguay" to "URU", "kolumbien" to "COL", "japan" to "JPN",
    "sudkorea" to "KOR", "australien" to "AUS", "marokko" to "MAR", "agypten" to "EGY", "nigeria" to "NGA",
    "senegal" to "SEN", "ghana" to "GHA", "kamerun" to "CMR", "elfenbeinkuste" to "CIV", "algerien" to "ALG",
    "tunesien" to "TUN", "saudiarabien" to "KSA", "katar" to "QAT", "iran" to "IRN",
)

/** Bundled station logo, as the design's "Sender" tiles show them; null where the tile keeps its monogram. */
// Matched like the station usage: the live directory writes "Sport 1", the plan "ARD" or "ZDF HD".
fun stationLogo(name: String): String? = stationLogos[stationKey(name)]

private val stationLogos = mapOf("das erste" to "station_das_erste", "zdf" to "station_zdf", "sport1" to "station_sport1")

private val knownMarks = mapOf("das erste" to "ARD", "sport1" to "S1")
