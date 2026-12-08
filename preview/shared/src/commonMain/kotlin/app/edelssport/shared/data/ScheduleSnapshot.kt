package app.edelssport.shared.data

import app.edelssport.shared.Programme
import kotlinx.serialization.json.*
import kotlin.time.Instant

fun decodeScheduleRows(json: String?): List<List<String>>? {
    if (json == null || json.length > 320_000) return null
    return runCatching { Json.parseToJsonElement(json).jsonArray }.getOrNull()?.scheduleRows()
}

private fun JsonArray.scheduleRows(): List<List<String>>? {
    if (size !in 1..250 || any { it !is JsonArray }) return null
    return map { row ->
        val cells = row as JsonArray
        List(4) { column -> cells.getOrNull(column).text()?.take(300).orEmpty() }
    }
}

private fun JsonElement?.text() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
private fun JsonElement?.timestamp() = (this as? JsonPrimitive)?.longOrNull?.takeIf { it > 0 }
    ?.let(Instant::fromEpochMilliseconds)

fun decodeScheduleSnapshot(json: String?): ProgrammeState? {
    if (json == null || json.length > 350_000) return null
    val value = runCatching { Json.parseToJsonElement(json).jsonObject }.getOrNull() ?: return null
    if ((value["version"] as? JsonPrimitive)?.intOrNull != 1) return null
    val savedAt = value["savedAt"].timestamp()
    val observedAt = value["observedAt"].timestamp() ?: savedAt
    val rows = (value["rows"] as? JsonArray)?.scheduleRows()
    val programme = if (rows != null && savedAt != null && observedAt != null && observedAt <= savedAt) {
        Programme(rows, savedAt, observedAt).takeIf { it.events.isNotEmpty() }
    } else null
    val senders = (value["senders"] as? JsonArray).orEmpty().take(250).mapNotNull { it.text() }
        .filter { it.isNotBlank() && it.length <= 300 }.distinct()
    if (programme == null && senders.isEmpty()) return null
    return ProgrammeState(
        programme = programme,
        senders = senders,
        senderDirectoryCheckedAt = value["sendersCheckedAt"].timestamp(),
        // Optional: the rolling station usage. Readers that predate it ignore the field.
        seen = (value["seen"] as? JsonArray)?.let { decodeSeen(it.toString()) }.orEmpty(),
    )
}

fun ProgrammeState.encodeScheduleSnapshot(): String = buildJsonObject {
    put("version", 1)
    programme?.let { programme ->
        put("savedAt", programme.savedAt.toEpochMilliseconds())
        put("observedAt", programme.observedAt.toEpochMilliseconds())
        putJsonArray("rows") {
            programme.rows.forEach { row -> addJsonArray { row.forEach { add(it) } } }
        }
    }
    senderDirectoryCheckedAt?.let { put("sendersCheckedAt", it.toEpochMilliseconds()) }
    putJsonArray("senders") { senders.forEach { add(it) } }
    if (seen.isNotEmpty()) put("seen", Json.parseToJsonElement(encodeSeen(seen)))
}.toString()
