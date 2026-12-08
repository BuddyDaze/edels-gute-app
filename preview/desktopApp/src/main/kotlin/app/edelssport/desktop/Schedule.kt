package app.edelssport.desktop

import app.edelssport.shared.Programme
import app.edelssport.shared.data.SeenBroadcast
import app.edelssport.shared.data.decodeScheduleRows
import app.edelssport.shared.data.decodeSeen
import app.edelssport.shared.data.encodeSeen
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.time.Instant

const val START_URL = "https://edels-stube.eu/sport.html"

data class SchedulePublication(val embed: String?, val senders: List<String>)

fun validScheduleEmbed(value: String): Boolean {
    val uri = runCatching { URI(value) }.getOrNull() ?: return false
    val fragment = uri.fragment.orEmpty()
    return uri.scheme == "https" && uri.host == "cryptpad.fr" && uri.userInfo == null &&
        (uri.port == -1 || uri.port == 443) && uri.path == "/pad/" &&
        fragment.startsWith("/2/pad/view/") && fragment.endsWith("/embed/")
}

fun discover(): SchedulePublication {
    val html = fetch(START_URL)
    val document = Jsoup.parse(html)
    val embed = document.select("iframe[src]").map { it.attr("src") }.firstOrNull(::validScheduleEmbed)
    val senders = document.select("a").mapNotNull { anchor ->
        val label = anchor.text().trim()
        when {
            label.isBlank() || label.equals("Player-Off", true) -> null
            label.equals("Fetz HP", true) || anchor.attr("target").equals("player", true) -> label
            else -> null
        }
    }.distinct()
    return SchedulePublication(embed, senders)
}

private fun fetch(url: String): String {
    val client = HttpClient.newHttpClient()
    val request = HttpRequest.newBuilder(URI(url)).header("User-Agent", "Mozilla/5.0").timeout(java.time.Duration.ofSeconds(30)).build()
    val response = client.send(request, HttpResponse.BodyHandlers.ofString())
    check(response.statusCode() == 200) { "HTTP ${response.statusCode()}" }
    return response.body()
}

/** Persists the last valid schedule so the app starts with data while a refresh runs. */
class ScheduleStore(private val file: File = File(System.getProperty("user.home"), "Library/Application Support/EdelsSport/schedule.json")) {
    fun read(): Stored? = runCatching {
        val json = JSONObject(file.readText())
        val savedAt = json.getLong("savedAt")
        val rows = decodeScheduleRows(json.optJSONArray("rows")?.toString()).orEmpty()
        val senders = json.optJSONArray("senders")?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty()
        Stored(
            rows, savedAt, json.optLong("observedAt", savedAt), senders, json.optLong("sendersCheckedAt", 0),
            decodeSeen(json.optJSONArray("seen")?.toString()),
        )
    }.getOrNull()

    fun write(stored: Stored) {
        file.parentFile.mkdirs()
        val temp = Files.createTempFile(file.parentFile.toPath(), "schedule-", ".json")
        try {
            val json = JSONObject().put("rows", JSONArray(stored.rows.map { JSONArray(it) }))
                .put("savedAt", stored.savedAt).put("observedAt", stored.observedAt)
                .put("senders", JSONArray(stored.senders)).put("sendersCheckedAt", stored.sendersCheckedAt)
                .put("seen", JSONArray(encodeSeen(stored.seen)))
            Files.writeString(temp, json.toString())
            Files.move(temp, file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    data class Stored(
        val rows: List<List<String>>,
        val savedAt: Long,
        val observedAt: Long,
        val senders: List<String>,
        val sendersCheckedAt: Long,
        /** Broadcasts of the last 28 days, for the station order. */
        val seen: List<SeenBroadcast> = emptyList(),
    )

    fun programme(stored: Stored): Programme? =
        Programme(stored.rows, Instant.fromEpochMilliseconds(stored.savedAt), Instant.fromEpochMilliseconds(stored.observedAt))
            .takeIf { it.events.isNotEmpty() }
}
