package app.edelssport

import java.net.HttpURLConnection
import java.net.URI
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

internal data class Channel(val name: String, val stream: String) {
    val allowedHosts = setOf(URI(stream).host)
}

private val ard = Channel("Das Erste", "https://daserste-live.ard-mcdn.de/daserste/live/hls/de/master.m3u8")
private val zdf = Channel("ZDF", "https://zdf-hls-15.akamaized.net/hls/live/2016498/de/high/master.m3u8")
internal val programmeZone: ZoneId = ZoneId.of("Europe/Berlin")

internal fun authorizedChannel(name: String): Channel? = when (name.trim().lowercase()) {
    "ard", "das erste" -> ard
    "zdf" -> zdf
    else -> null
}

internal data class Broadcast(
    val id: String,
    val sender: String,
    val title: String,
    val start: Instant,
    val approximate: Boolean,
    val info: String,
    val nextOnChannel: Instant? = null
)

internal data class Programme(val rows: List<List<String>>, val savedAt: Instant, val observedAt: Instant) {
    val events = buildEvents()
    fun live(at: Instant) = events.filter {
        it.start <= at && (it.nextOnChannel?.let { end -> at < end }
            ?: (it.start.atZone(programmeZone).toLocalDate() == at.atZone(programmeZone).toLocalDate()))
    }.sortedByDescending { it.start }

    fun upcoming(at: Instant) = events.filter { it.start > at }.sortedBy { it.start }

    private fun buildEvents(): List<Broadcast> {
        val observation = observedAt.atZone(programmeZone).toLocalDate()
        val firstTimed = rows.indexOfFirst { time(it[0]) != null && it[2].isNotBlank() }
        val firstMarker = rows.indexOfFirst { it[1].isBlank() && it[2].isBlank() && day(it[0]) != null }
        val heading = rows.getOrNull(firstMarker)?.let { day(it[0]) }
        var date = when {
            heading == null -> observation
            firstMarker < firstTimed -> nearest(observation, heading)
            else -> nearest(observation, heading.minus(1))
        }
        val items = mutableListOf<Broadcast>()
        rows.forEach { row ->
            val weekday = day(row[0])
            if (weekday != null && row[1].isBlank() && row[2].isBlank()) {
                date = date.with(TemporalAdjusters.nextOrSame(weekday))
            } else {
                val time = time(row[0])
                val title = row[2]
                if (time != null && title.isNotBlank()) {
                    val sender = row[1]
                    val start = date.atTime(time).atZone(programmeZone).toInstant()
                    items.add(Broadcast("$start:$sender:$title", sender, title, start, row[0].startsWith("c", true), row[3]))
                }
            }
        }
        // A following start is only an upper bound within the same day's lane.
        fun lane(event: Broadcast): String = when {
            event.sender.equals("Fetz HP", true) ->
                event.info.trim().lowercase().takeIf { it.matches(fetzSubchannel) }.orEmpty()
            else -> event.sender.trim().lowercase()
        }
        val bySender = items.groupBy(::lane).filterKeys { it.isNotBlank() }
        return items.distinctBy { it.id }.map { event ->
            val next = bySender[lane(event)].orEmpty().filter {
                it.start > event.start && it.start.atZone(programmeZone).toLocalDate() ==
                    event.start.atZone(programmeZone).toLocalDate()
            }.minOfOrNull { it.start }
            event.copy(nextOnChannel = next)
        }
    }

    private fun time(value: String): LocalTime? {
        val match = startTime.matchEntire(value.trim()) ?: return null
        return runCatching { LocalTime.of(match.groupValues[1].toInt(), match.groupValues[2].toInt()) }.getOrNull()
    }

    private fun day(value: String) = weekdays[value.trim().trimEnd('.').lowercase()]

    private fun nearest(date: LocalDate, day: DayOfWeek): LocalDate {
        val prev = date.with(TemporalAdjusters.previousOrSame(day))
        val next = date.with(TemporalAdjusters.nextOrSame(day))
        return if (abs(date.toEpochDay() - prev.toEpochDay()) <= abs(next.toEpochDay() - date.toEpochDay())) prev else next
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

internal fun fetchBytes(url: String, limit: Int, userAgent: String? = null): ByteArray {
    val uri = URI(url)
    require(uri.scheme == "https" && uri.userInfo == null)
    val connection = uri.toURL().openConnection() as HttpURLConnection
    try {
        connection.instanceFollowRedirects = false
        userAgent?.let { connection.setRequestProperty("User-Agent", it) }
        connection.connectTimeout = 8_000
        connection.readTimeout = 10_000
        check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
        return connection.inputStream.use {
            val result = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = it.read(buffer)
                if (count < 0) break
                check(result.size() + count <= limit) { "Response too large" }
                result.write(buffer, 0, count)
            }
            result.toByteArray()
        }
    } finally {
        connection.disconnect()
    }
}
