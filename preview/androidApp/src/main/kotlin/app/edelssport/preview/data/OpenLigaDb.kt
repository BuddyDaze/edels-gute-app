package app.edelssport.preview.data

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import kotlin.time.Instant
import kotlin.time.Duration.Companion.seconds
import app.edelssport.shared.Broadcast
import app.edelssport.shared.Competition
import app.edelssport.shared.Participants
import app.edelssport.shared.Sport
import app.edelssport.shared.SportEvent
import app.edelssport.shared.clubKey
import app.edelssport.shared.crestFor
import app.edelssport.shared.data.Score
import app.edelssport.shared.data.SportMatch
import app.edelssport.shared.data.confirmedResult
import java.time.LocalDateTime

private val programmeZone = java.time.ZoneId.of("Europe/Berlin")
private fun Instant.inBerlin() = java.time.Instant.ofEpochSecond(epochSeconds, nanosecondsOfSecond.toLong())
    .atZone(programmeZone)

internal class OpenLigaDb(context: Context) {
    private data class SeasonKey(val competition: Competition, val year: Int) {
        val path = "${competition.path}/$year"
    }

    private data class Team(val name: String, val shortName: String) {
        private val keys = setOf(clubKey(name), clubKey(shortName)) - ""
        fun matches(value: String) = clubKey(value) in keys
    }

    private data class Fixture(
        val round: Int,
        val start: Instant,
        val home: Team,
        val away: Team,
        val finished: Boolean,
        val score: Score?,
        val halfTimeOnly: Boolean,
        val editedAt: Instant?
    )

    private class Season(val fetchedAt: Instant, val rows: List<JSONObject>) {
        val fixtures = rows.mapNotNull(::parseFixture)
    }

    private data class RoundCheck(val checkedAt: Instant, val revision: String)

    private val cacheDir = File(context.cacheDir, "openligadb")
    private val seasons = mutableMapOf<SeasonKey, Season>()
    private val rounds = mutableMapOf<Pair<SeasonKey, Int>, RoundCheck>()

    // Called on one background task at a time. Nothing here determines which channel opens.
    fun enrich(events: List<Broadcast>, now: Instant, visible: () -> Boolean): Map<String, SportMatch> {
        val lookups = events.mapNotNull { event ->
            val start = event.start.inBerlin()
            if (event.start < now - 14_400.seconds || event.start > now + 864_000.seconds) return@mapNotNull null
            val sport = SportEvent.from(event)
            val teams = sport.teams ?: return@mapNotNull null
            if (sport.sport != Sport.FOOTBALL) return@mapNotNull null
            val leagues = sport.competition?.let(::listOf) ?: defaultLeagues
            val year = if (start.monthValue >= 7) start.year else start.year - 1
            Triple(event, teams, leagues.filter { it.path.isNotEmpty() }.map { SeasonKey(it, year) })
        }
        val keys = lookups.flatMap { it.third }.toSet()
        keys.forEach { key ->
            val old = seasons[key] ?: readCache(key)?.also { seasons[key] = it }
            if (visible() && (old == null || old.fetchedAt + 43_200.seconds < now)) {
                attempt {
                    val season = Season(now, readRows("getmatchdata/${key.path}"))
                    if (season.rows.isNotEmpty() || old == null) save(key, season)
                    rounds.keys.removeAll { it.first == key }
                }
            }
        }

        fun matched(event: Broadcast, teams: Participants, keys: List<SeasonKey>): Pair<SeasonKey, Fixture>? =
            keys.flatMap { key ->
                seasons[key]?.fixtures.orEmpty().filter {
                    it.start.inBerlin().toLocalDate() == event.start.inBerlin().toLocalDate() &&
                        (it.start - event.start).absoluteValue <= 900.seconds &&
                        it.home.matches(teams.home) && it.away.matches(teams.away)
                }.map { key to it }
            }.singleOrNull()

        lookups.mapNotNull { (event, teams, candidates) -> matched(event, teams, candidates) }
            .filter { (_, game) -> game.start <= now && !game.finished }
            .map { (key, game) -> key to game.round }
            .distinct()
            .forEach { (key, round) ->
                val season = seasons.getValue(key)
                val cacheKey = key to round
                val lastCheck = rounds[cacheKey]
                if (visible() && (lastCheck?.checkedAt ?: season.fetchedAt) + 120.seconds <= now) {
                    attempt {
                        val revision = JSONTokener(request("getlastchangedate/${key.path}/$round", 256))
                            .nextValue() as String
                        if (lastCheck?.revision != revision && visible()) {
                            val updated = readRows("getmatchdata/${key.path}/$round")
                            check(updated.isNotEmpty() && updated.all { matchRound(it) == round })
                            save(key, Season(season.fetchedAt, season.rows.filter { matchRound(it) != round } + updated))
                        } else if (lastCheck?.revision != revision) {
                            return@attempt
                        }
                        rounds[cacheKey] = RoundCheck(now, revision)
                    }
                }
            }

        return lookups.mapNotNull { (event, teams, candidates) ->
            val (key, game) = matched(event, teams, candidates) ?: return@mapNotNull null
            val readAt = rounds[key to game.round]?.checkedAt ?: seasons.getValue(key).fetchedAt
            val result = confirmedResult(now, game.start, readAt, game.editedAt, game.finished, game.score, game.halfTimeOnly)
            event.id to SportMatch(key.competition, crestFor(game.home.name), crestFor(game.away.name), result)
        }.toMap()
    }

    private fun cacheFile(key: SeasonKey) = AtomicFile(File(cacheDir, "${key.competition.path}-${key.year}.json"))

    private fun readCache(key: SeasonKey): Season? = runCatching {
        val payload = JSONObject(cacheFile(key).readFully().decodeToString())
        Season(Instant.fromEpochMilliseconds(payload.getLong("fetchedAt")), objects(payload.getJSONArray("matches")))
    }.getOrNull()

    private fun save(key: SeasonKey, season: Season) {
        seasons[key] = season
        cacheDir.mkdirs()
        val file = cacheFile(key)
        attempt {
            val payload = JSONObject().put("fetchedAt", season.fetchedAt.toEpochMilliseconds())
                .put("matches", JSONArray(season.rows)).toString()
            val out = file.startWrite()
            try {
                out.write(payload.encodeToByteArray())
                file.finishWrite(out)
            } catch (failure: Exception) {
                file.failWrite(out)
                throw failure
            }
            cacheDir.listFiles { entry -> entry.extension == "json" }?.sortedByDescending(File::lastModified)
                ?.drop(12)?.forEach { it.delete() }
        }
    }

    private fun readRows(path: String) = objects(JSONArray(request(path, 2_500_000)))

    private fun request(path: String, limit: Int) =
        fetchText("https://api.openligadb.de/$path", limit, "EdelsGuteApp/0.2.7-preview (app.edelssport.preview)")

    private fun attempt(action: () -> Unit) {
        runCatching(action).onFailure { Log.w("EdelsSportPreview", "OpenLigaDB update: ${it.javaClass.simpleName}") }
    }

    companion object {
        private val defaultLeagues = listOf(Competition.BUNDESLIGA, Competition.BUNDESLIGA_2,
            Competition.LIGA_3, Competition.PREMIER_LEAGUE)

        private fun objects(array: JSONArray) =
            (0 until array.length()).mapNotNull(array::optJSONObject)

        private fun matchRound(row: JSONObject) = row.optJSONObject("group")?.optInt("groupOrderID") ?: 0

        private fun parseFixture(row: JSONObject): Fixture? = runCatching {
            fun team(key: String) = row.getJSONObject(key).let { Team(it.getString("teamName"), it.optString("shortName")) }
            val start = Instant.parse(row.getString("matchDateTimeUTC"))
            val finished = row.getBoolean("matchIsFinished")
            val results = objects(row.optJSONArray("matchResults") ?: JSONArray()).associateBy { it.optInt("resultTypeID") }
            val type = (if (finished) listOf(4, 3, 2) else listOf(2, 1)).firstOrNull { it in results }
            val score = type?.let { results.getValue(it) }?.let {
                runCatching { Score(it.getInt("pointsTeam1"), it.getInt("pointsTeam2")) }.getOrNull()
            }
            val editedAt = runCatching {
                Instant.fromEpochMilliseconds(LocalDateTime.parse(row.getString("lastUpdateDateTime"))
                    .atZone(programmeZone).toInstant().toEpochMilli())
            }.getOrNull()
            val round = matchRound(row)
            require(round > 0)
            Fixture(round, start, team("team1"), team("team2"),
                finished, score, type == 1, editedAt)
        }.getOrNull()
    }
}
