package app.edelssport

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime

internal data class Score(val home: Int, val away: Int)
internal data class SportMatch(
    val competition: Competition,
    val homeCrest: Int,
    val awayCrest: Int,
    val score: Score?,
    val status: String?
)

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
            val start = event.start.atZone(programmeZone)
            if (event.start < now.minusSeconds(14_400) || event.start > now.plusSeconds(864_000)) return@mapNotNull null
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
            if (visible() && (old == null || old.fetchedAt.plusSeconds(43_200) < now)) {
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
                    it.start.atZone(programmeZone).toLocalDate() == event.start.atZone(programmeZone).toLocalDate() &&
                        Duration.between(it.start, event.start).abs().seconds <= 900 &&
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
                if (visible() && (lastCheck?.checkedAt ?: season.fetchedAt).plusSeconds(120) <= now) {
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
            val started = now >= game.start
            val isCurrent = readAt.plusSeconds(600) >= now && now < game.start.plusSeconds(14_400)
            val score = game.score.takeIf {
                started && (game.finished || (isCurrent && game.editedAt?.let { it >= game.start } == true))
            }
            val status = when {
                started && game.finished -> "BEENDET"
                score != null && game.halfTimeOnly -> "HALBZEITSTAND"
                score != null -> "ZWISCHENSTAND"
                else -> null
            }
            event.id to SportMatch(key.competition, crestFor(game.home.name), crestFor(game.away.name), score, status)
        }.toMap()
    }

    private fun cacheFile(key: SeasonKey) = AtomicFile(File(cacheDir, "${key.competition.path}-${key.year}.json"))

    private fun readCache(key: SeasonKey): Season? = runCatching {
        val payload = JSONObject(cacheFile(key).readFully().decodeToString())
        Season(Instant.ofEpochMilli(payload.getLong("fetchedAt")), objects(payload.getJSONArray("matches")))
    }.getOrNull()

    private fun save(key: SeasonKey, season: Season) {
        seasons[key] = season
        cacheDir.mkdirs()
        val file = cacheFile(key)
        attempt {
            val payload = JSONObject().put("fetchedAt", season.fetchedAt.toEpochMilli())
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
        fetchBytes("https://api.openligadb.de/$path", limit, "EdelsGuteApp/0.2.3 (app.edelssport)").decodeToString()

    private fun attempt(action: () -> Unit) {
        runCatching(action).onFailure { Log.w("EdelsSport", "OpenLigaDB update", it) }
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
                Score(it.getInt("pointsTeam1"), it.getInt("pointsTeam2")).takeIf { score -> score.home >= 0 && score.away >= 0 }
            }
            val editedAt = runCatching {
                LocalDateTime.parse(row.getString("lastUpdateDateTime")).atZone(programmeZone).toInstant()
            }.getOrNull()
            val round = matchRound(row)
            require(round > 0)
            Fixture(round, start, team("team1"), team("team2"),
                finished, score, type == 1, editedAt)
        }.getOrNull()
    }
}
