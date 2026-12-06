package app.edelssport

import android.content.Context
import org.json.JSONArray
import java.time.Instant

internal class ScheduleStore(context: Context) {
    private val prefs = context.getSharedPreferences("schedule", Context.MODE_PRIVATE)

    fun cached(): Programme? {
        val rows = prefs.getString("rows", null)?.let(ScheduleReader::parse) ?: return null
        val savedAt = prefs.getLong("savedAt", 0)
        return Programme(rows, Instant.ofEpochMilli(savedAt),
            Instant.ofEpochMilli(prefs.getLong("observedAt", savedAt)))
    }

    fun senders(): List<String> = runCatching {
        val array = JSONArray(prefs.getString("senders", "[]"))
        (0 until array.length()).map { array.getString(it) }
    }.getOrDefault(emptyList())

    fun storeSenders(senders: List<String>) {
        if (senders.isNotEmpty()) prefs.edit().putString("senders", JSONArray(senders).toString()).apply()
    }

    fun save(rows: List<List<String>>, previous: Programme?): Programme {
        val now = Instant.now()
        val observed = if (previous?.rows == rows) previous.observedAt else now
        val encoded = JSONArray(rows.map { JSONArray(it) }).toString()
        prefs.edit().putString("rows", encoded).putLong("savedAt", now.toEpochMilli())
            .putLong("observedAt", observed.toEpochMilli()).apply()
        return Programme(rows, now, observed)
    }
}
