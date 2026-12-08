package app.edelssport.preview.data

import android.content.Context
import app.edelssport.shared.Programme
import app.edelssport.shared.updatedProgramme
import app.edelssport.shared.data.SeenBroadcast
import app.edelssport.shared.data.decodeScheduleRows
import app.edelssport.shared.data.decodeSeen
import app.edelssport.shared.data.encodeSeen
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

    /** The broadcasts of the last 28 days, for the station order. */
    fun readSeen(): List<SeenBroadcast> = runCatching { decodeSeen(preferences.getString("seen", null)) }.getOrDefault(emptyList())

    fun storeSeen(seen: List<SeenBroadcast>) {
        preferences.edit().putString("seen", encodeSeen(seen)).apply()
    }

    fun replace(rows: List<List<String>>, previous: Programme?, now: Instant): Programme? {
        val programme = updatedProgramme(rows, previous, now) ?: return null
        preferences.edit().putString("rows", JSONArray(rows.map { JSONArray(it) }).toString())
            .putLong("savedAt", now.toEpochMilliseconds())
            .putLong("observedAt", programme.observedAt.toEpochMilliseconds())
            .apply()
        return programme
    }
}

internal fun decodeProgramme(json: String?, savedAt: Long, observedAt: Long = savedAt): Programme? {
    val rows = decodeRows(json) ?: return null
    return Programme(rows, Instant.fromEpochMilliseconds(savedAt), Instant.fromEpochMilliseconds(observedAt))
        .takeIf { it.events.isNotEmpty() }
}

internal fun decodeRows(json: String?): List<List<String>>? = decodeScheduleRows(json)
