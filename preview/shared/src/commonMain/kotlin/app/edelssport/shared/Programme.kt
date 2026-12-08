package app.edelssport.shared

import kotlinx.datetime.*
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

val programmeZone: TimeZone = TimeZone.of("Europe/Berlin")

data class Broadcast(
    val id: String,
    val sender: String,
    val title: String,
    val start: Instant,
    val approximate: Boolean,
    val info: String,
    val nextOnChannel: Instant? = null
)

/** End of the slot when the next one on the same lane is known and plausible, else null (open end). */
fun Broadcast.plannedEnd(): Instant? = nextOnChannel?.takeIf { it <= start + SportEvent.from(this).sport.longestRun }

/** Latest moment this broadcast still counts as running. */
fun Broadcast.liveUntil(): Instant {
    val endOfDay = start.toLocalDateTime(programmeZone).date.plus(1, DateTimeUnit.DAY).atStartOfDayIn(programmeZone)
    val cap = start + SportEvent.from(this).sport.longestRun
    return minOf(nextOnChannel ?: endOfDay, endOfDay, cap)
}

private val Sport.longestRun: Duration
    get() = when (this) {
        Sport.FOOTBALL -> 3.hours
        Sport.DARTS -> 5.hours
        else -> 4.hours
    }

fun updatedProgramme(rows: List<List<String>>, previous: Programme?, now: Instant): Programme? {
    val observedAt = previous?.takeIf { it.rows == rows }?.observedAt ?: now
    return Programme(rows, now, observedAt).takeIf { it.events.isNotEmpty() }
}

data class Programme(val rows: List<List<String>>, val savedAt: Instant, val observedAt: Instant) {
    private val rowEvents = mutableMapOf<Int, String>()
    val events: List<Broadcast> = buildEvents()

    /** The broadcast a plan row stands for, so the schedule can start its station; null for day markers. */
    fun eventAt(row: Int): Broadcast? = rowEvents[row]?.let { id -> events.firstOrNull { it.id == id } }

    /** Only what is plausibly still on air: never past the next slot, the day's end, or the sport's longest usual run. */
    fun live(at: Instant): List<Broadcast> = events.filter { it.start <= at && at < it.liveUntil() }
        .sortedByDescending { it.start }

    fun upcoming(at: Instant): List<Broadcast> = events.filter { it.start > at }.sortedBy { it.start }

    private fun buildEvents(): List<Broadcast> {
        val observed = observedAt.toLocalDateTime(programmeZone)
        val timed = rows.filter { time(it.cell(0)) != null && it.cell(2).isNotBlank() }.mapNotNull { time(it.cell(0)) }
        // A plan first seen late in the evening, after all its slots, is published for the next day.
        val publishedForTomorrow = timed.isNotEmpty() && observed.time >= LocalTime(21, 30) && timed.all { it < observed.time }
        val observation = if (publishedForTomorrow) observed.date.plus(1, DateTimeUnit.DAY) else observed.date
        val firstTimed = rows.indexOfFirst { time(it.cell(0)) != null && it.cell(2).isNotBlank() }
        val firstMarker = rows.indexOfFirst { it.cell(1).isBlank() && it.cell(2).isBlank() && day(it.cell(0)) != null }
        val heading = rows.getOrNull(firstMarker)?.let { day(it.cell(0)) }
        var date = when {
            heading == null -> observation
            firstMarker < firstTimed -> nearest(observation, heading)
            else -> nearest(observation, DayOfWeek.entries[(heading.ordinal + 6) % 7])
        }
        val items = mutableListOf<Broadcast>()
        rows.forEachIndexed { index, row ->
            val startCell = row.cell(0)
            val sender = row.cell(1)
            val title = row.cell(2)
            val weekday = day(startCell)
            if (weekday != null && sender.isBlank() && title.isBlank()) {
                date = date.plus((weekday.ordinal - date.dayOfWeek.ordinal + 7) % 7, DateTimeUnit.DAY)
            } else {
                val time = time(startCell)
                if (time != null && title.isNotBlank()) {
                    val start = LocalDateTime(date, time).toInstant(programmeZone)
                    val id = "$start:$sender:$title"
                    items.add(Broadcast(id, sender, title, start, startCell.startsWith("c", true), row.cell(3)))
                    rowEvents[index] = id
                }
            }
        }
        fun lane(event: Broadcast): String = when {
            event.sender.equals("Fetz HP", true) -> event.info.trim().lowercase().takeIf { it.matches(fetzSubchannel) }.orEmpty()
            else -> event.sender.trim().lowercase()
        }
        val bySender = items.groupBy(::lane).filterKeys { it.isNotBlank() }
        return items.distinctBy { it.id }.map { event ->
            val next = bySender[lane(event)].orEmpty().filter {
                it.start > event.start && it.start.toLocalDateTime(programmeZone).date == event.start.toLocalDateTime(programmeZone).date
            }.minOfOrNull { it.start }
            event.copy(nextOnChannel = next)
        }
    }

    private fun time(value: String): LocalTime? {
        val match = startTime.matchEntire(value.trim()) ?: return null
        return runCatching { LocalTime(match.groupValues[1].toInt(), match.groupValues[2].toInt()) }.getOrNull()
    }

    private fun day(value: String): DayOfWeek? = weekdays[value.trim().trimEnd('.').lowercase()]

    private fun nearest(date: LocalDate, day: DayOfWeek): LocalDate {
        val before = (date.dayOfWeek.ordinal - day.ordinal + 7) % 7
        val after = (day.ordinal - date.dayOfWeek.ordinal + 7) % 7
        return date.plus(if (before <= after) -before else after, DateTimeUnit.DAY)
    }

    private companion object {
        val fetzSubchannel = Regex("""fetz (?:pl|mix(?: \d+)?|\d+)""")
        val startTime = Regex("""(?:c[aä]\.?\s*)?(\d{1,2}):(\d{2})(?:\s*Uhr)?""", RegexOption.IGNORE_CASE)
        val weekdays = mapOf(
            "mo" to DayOfWeek.MONDAY, "montag" to DayOfWeek.MONDAY,
            "di" to DayOfWeek.TUESDAY, "dienstag" to DayOfWeek.TUESDAY,
            "mi" to DayOfWeek.WEDNESDAY, "mittwoch" to DayOfWeek.WEDNESDAY,
            "do" to DayOfWeek.THURSDAY, "donnerstag" to DayOfWeek.THURSDAY,
            "fr" to DayOfWeek.FRIDAY, "freitag" to DayOfWeek.FRIDAY,
            "sa" to DayOfWeek.SATURDAY, "samstag" to DayOfWeek.SATURDAY,
            "so" to DayOfWeek.SUNDAY, "sonntag" to DayOfWeek.SUNDAY
        )
    }
}

private fun List<String>.cell(index: Int): String = getOrNull(index).orEmpty()
