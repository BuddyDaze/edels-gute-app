package app.edelssport.preview.data

import android.content.Context
import app.edelssport.shared.Programme
import org.json.JSONArray
import kotlin.time.Instant

/**
 * Reads the schedule preferences from 0.2.3. The preview has its own sandbox and writes
 * only to its own preferences. A refresh never replaces the last valid rows with an empty plan.
 */
internal class ScheduleStore(context: Context) {
    private val preferences = context.getSharedPreferences("schedule", Context.MODE_PRIVATE)

    fun read(): Programme? = runCatching {
        val savedAt = preferences.getLong("savedAt", 0)
        decodeProgramme(preferences.getString("rows", null), savedAt, preferences.getLong("observedAt", savedAt))
    }.getOrNull()

    fun readSenders(): List<String> = runCatching {
        val encoded = JSONArray(preferences.getString("senders", "[]"))
        List(encoded.length().coerceAtMost(250)) { encoded.getString(it) }
            .filter { it.isNotBlank() && it.length <= 300 }
    }.getOrDefault(emptyList())

    fun readSenderDirectoryTime(): Instant? = runCatching {
        preferences.getLong("sendersCheckedAt", 0).takeIf { it > 0 }?.let(Instant::fromEpochMilliseconds)
    }.getOrNull()

    fun storeSenders(senders: List<String>, checkedAt: Instant) {
        if (senders.isNotEmpty()) {
            preferences.edit().putString("senders", JSONArray(senders).toString())
                .putLong("sendersCheckedAt", checkedAt.toEpochMilliseconds()).apply()
        }
    }

    fun replace(rows: List<List<String>>, previous: Programme?, now: Instant): Programme? {
        val observedAt = previous?.takeIf { it.rows == rows }?.observedAt ?: now
        val programme = Programme(rows, now, observedAt).takeIf { it.events.isNotEmpty() } ?: return null
        preferences.edit().putString("rows", JSONArray(rows.map { JSONArray(it) }).toString())
            .putLong("savedAt", now.toEpochMilliseconds())
            .putLong("observedAt", observedAt.toEpochMilliseconds())
            .apply()
        return programme
    }
}

internal fun decodeProgramme(json: String?, savedAt: Long, observedAt: Long = savedAt): Programme? {
    val rows = decodeRows(json) ?: return null
    return Programme(rows, Instant.fromEpochMilliseconds(savedAt), Instant.fromEpochMilliseconds(observedAt))
        .takeIf { it.events.isNotEmpty() }
}

internal fun decodeRows(json: String?): List<List<String>>? = runCatching {
    require(json != null && json.length <= 320_000)
    val rows = JSONArray(json)
    require(rows.length() in 1..250)
    List(rows.length()) { index ->
        val cells = rows.getJSONArray(index)
        List(4) { column -> (cells.opt(column) as? String).orEmpty().take(300) }
    }
}.getOrNull()
