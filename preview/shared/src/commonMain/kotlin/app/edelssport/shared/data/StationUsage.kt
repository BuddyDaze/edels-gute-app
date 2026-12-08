package app.edelssport.shared.data

import app.edelssport.shared.Broadcast
import app.edelssport.shared.Programme
import kotlinx.serialization.json.*
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * One broadcast a published plan listed, remembered so that "Alle Sender" can put the stations the plan uses most
 * in front. Keyed by the broadcast id, so reading the same plan every five minutes counts each broadcast once.
 */
data class SeenBroadcast(val id: String, val station: String, val start: Instant)

val stationUsageWindow: Duration = 28.days
private const val MAX_SEEN = 2_000

/** The station a broadcast runs on: "Fetz HP" rows name their lane ("Fetz 3") in the info column. */
fun Broadcast.station(): String {
    val lane = info.trim()
    return if (sender.trim().equals("Fetz HP", true) && fetzLane.matches(lane)) lane else sender.trim()
}

/** Adds the plan's broadcasts and drops what fell out of the rolling window (by start time). */
fun List<SeenBroadcast>.record(programme: Programme?, now: Instant, window: Duration = stationUsageWindow): List<SeenBroadcast> {
    val fresh = programme?.events.orEmpty().map { SeenBroadcast(it.id, it.station(), it.start) }
    return (this + fresh).filter { it.station.isNotBlank() && it.start >= now - window && it.start <= now + 7.days }
        .distinctBy { it.id }
        .sortedByDescending { it.start }
        .take(MAX_SEEN)
}

/**
 * The station directory, most used first. Usage counts every broadcast of the last 28 days plus the current plan,
 * matched by name the way the directory writes it ("ARD" in the plan is "Das Erste"). Ties and unused stations keep
 * the directory's own order, so the row only moves when the plan really changes.
 */
fun ProgrammeState.stationOrder(now: Instant): List<String> {
    val usage = seen.record(programme, now).groupingBy { stationKey(it.station) }.eachCount()
    return senders.withIndex()
        .sortedWith(compareByDescending<IndexedValue<String>> { usage[stationKey(it.value)] ?: 0 }.thenBy { it.index })
        .map { it.value }
}

fun stationKey(name: String): String = name.trim().lowercase().replace(Regex("""\s+"""), " ").let { stationAliases[it] ?: it }

private val stationAliases = mapOf("ard" to "das erste", "das erste hd" to "das erste", "zdf hd" to "zdf", "sport 1" to "sport1")
private val fetzLane = Regex("""fetz (?:pl|mix(?: \d+)?|\d+)""", RegexOption.IGNORE_CASE)

fun encodeSeen(seen: List<SeenBroadcast>): String = buildJsonArray {
    seen.forEach { addJsonArray { add(it.id); add(it.station); add(it.start.toEpochMilliseconds()) } }
}.toString()

fun decodeSeen(json: String?): List<SeenBroadcast> {
    if (json == null || json.length > 600_000) return emptyList()
    val rows = runCatching { Json.parseToJsonElement(json).jsonArray }.getOrNull() ?: return emptyList()
    return rows.take(MAX_SEEN).mapNotNull { row ->
        val cells = (row as? JsonArray) ?: return@mapNotNull null
        val id = (cells.getOrNull(0) as? JsonPrimitive)?.takeIf { it.isString }?.content?.take(400)
        val station = (cells.getOrNull(1) as? JsonPrimitive)?.takeIf { it.isString }?.content?.take(300)
        val start = (cells.getOrNull(2) as? JsonPrimitive)?.longOrNull?.let(Instant::fromEpochMilliseconds)
        if (id.isNullOrBlank() || station.isNullOrBlank() || start == null) null else SeenBroadcast(id, station, start)
    }
}
