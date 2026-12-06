package app.edelssport.shared

import kotlinx.datetime.*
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

data class Programme(val rows: List<List<String>>, val savedAt: Instant, val observedAt: Instant) {
    val events: List<Broadcast> = buildEvents()

    fun live(at: Instant): List<Broadcast> = events.filter {
        it.start <= at && (it.nextOnChannel?.let { end -> at < end }
            ?: (it.start.toLocalDateTime(programmeZone).date == at.toLocalDateTime(programmeZone).date))
    }.sortedByDescending { it.start }

    fun upcoming(at: Instant): List<Broadcast> = events.filter { it.start > at }.sortedBy { it.start }

    private fun buildEvents(): List<Broadcast> {
        val observation = observedAt.toLocalDateTime(programmeZone).date
        val firstTimed = rows.indexOfFirst { time(it.cell(0)) != null && it.cell(2).isNotBlank() }
        val firstMarker = rows.indexOfFirst { it.cell(1).isBlank() && it.cell(2).isBlank() && day(it.cell(0)) != null }
        val heading = rows.getOrNull(firstMarker)?.let { day(it.cell(0)) }
        var date = when {
            heading == null -> observation
            firstMarker < firstTimed -> nearest(observation, heading)
            else -> nearest(observation, DayOfWeek.entries[(heading.ordinal + 6) % 7])
        }
        val items = mutableListOf<Broadcast>()
        rows.forEach { row ->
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
                    items.add(Broadcast("$start:$sender:$title", sender, title, start, startCell.startsWith("c", true), row.cell(3)))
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
