package app.edelssport

import java.text.Normalizer
import java.util.Locale

internal enum class Sport(val label: String) {
    FOOTBALL("Fußball"),
    RACING("Motorsport"),
    DARTS("Darts"),
    HANDBALL("Handball"),
    COMBAT("Kampfsport"),
    HOCKEY("Eishockey"),
    WINTER("Wintersport"),
    AMERICAN_FOOTBALL("American Football"),
    OTHER("Sport")
}

internal enum class Competition(val label: String, val path: String = "", val wordmark: Int = 0) {
    BUNDESLIGA("Bundesliga", "bl1", R.drawable.league_bundesliga),
    BUNDESLIGA_2("2. Bundesliga", "bl2", R.drawable.league_bundesliga_2),
    LIGA_3("3. Liga", "bl3"),
    POKAL("DFB-Pokal", "dfb", R.drawable.league_dfb_pokal),
    PREMIER_LEAGUE("Premier League", "pl"),
    CHAMPIONS_LEAGUE("Champions League", "ucl"),
    LA_LIGA("La Liga"),
    SERIE_A("Serie A"),
    ADMIRAL("Admiral Bundesliga"),
    FORMULA_1("Formel 1"),
    NHL("NHL"),
    NFL("NFL")
}

internal data class Participants(val home: String, val away: String)

internal data class SportEvent(val sport: Sport, val competition: Competition?, val teams: Participants?) {
    companion object {
        private val teamsSeparator = Regex("""\s+[-–—]\s+""")
        private val racing = Regex("""\b(f1|formel ?1|formula ?1|motogp|dtm|nascar|indycar|wrc)\b""")
        private val formulaOne = Regex("""\b(f1|formel ?1|formula ?1)\b""")
        private val darts = Regex("""\b(darts?|pdc)\b""")
        private val combat = Regex("""\b(ufc|mma|oktagon|boxen|boxing)\b""")
        private val winter = Regex("""\b(wintersport|biathlon|ski|skispringen|rodeln|bob)\b""")
        private val football = Regex("""\b(fussball|fußball|doppelpass|liga [123]|bundesliga|konfi)\b""")

        fun from(event: Broadcast): SportEvent {
            val text = searchText("${event.title} ${event.info}")
            val title = event.title.split(teamsSeparator, limit = 2).map(String::trim)
            val teams = if (title.size == 2 && title.all(String::isNotBlank)) Participants(title[0], title[1]) else null
            val competition = when {
                formulaOne.containsMatchIn(text) -> Competition.FORMULA_1
                "admiral" in text || "austria wien" in text -> Competition.ADMIRAL
                "champions league" in text && "conference league" !in text -> Competition.CHAMPIONS_LEAGUE
                "dfb pokal" in text -> Competition.POKAL
                "premier league" in text || "fetz pl" in text -> Competition.PREMIER_LEAGUE
                "la liga" in text -> Competition.LA_LIGA
                "serie a" in text -> Competition.SERIE_A
                "3 liga" in text || "liga 3" in text -> Competition.LIGA_3
                "2 bundesliga" in text || "liga 2" in text -> Competition.BUNDESLIGA_2
                "bundesliga" in text || "liga 1" in text -> Competition.BUNDESLIGA
                Regex("""\bnhl\b""").containsMatchIn(text) -> Competition.NHL
                Regex("""\bnfl\b""").containsMatchIn(text) -> Competition.NFL
                else -> null
            }
            val sport = when {
                racing.containsMatchIn(text) -> Sport.RACING
                darts.containsMatchIn(text) -> Sport.DARTS
                "handball" in text -> Sport.HANDBALL
                combat.containsMatchIn(text) -> Sport.COMBAT
                competition == Competition.NHL || "eishockey" in text -> Sport.HOCKEY
                competition == Competition.NFL || "american football" in text -> Sport.AMERICAN_FOOTBALL
                winter.containsMatchIn(text) -> Sport.WINTER
                teams != null || competition != null || football.containsMatchIn(text) -> Sport.FOOTBALL
                else -> Sport.OTHER
            }
            return SportEvent(sport, competition, teams.takeIf { sport == Sport.FOOTBALL || sport == Sport.HANDBALL })
        }
    }
}

private val nonWord = Regex("[^a-z0-9]+")
private val diacritics = Regex("\\p{M}+")

internal fun searchText(value: String): String =
    Normalizer.normalize(value.lowercase(Locale.ROOT).replace("ß", "ss"), Normalizer.Form.NFD)
        .replace(diacritics, "").replace(nonWord, " ").trim()

private val clubAliases = mapOf(
    "schalke" to "fcschalke04", "schalke04" to "fcschalke04", "s04" to "fcschalke04",
    "bvb" to "borussiadortmund",
    "moenchengladbach" to "borussiamonchengladbach",
    "bayerleverkusen" to "bayer04leverkusen",
    "hsv" to "hamburgersv", "werder" to "svwerderbremen",
    "bayern" to "fcbayernmunchen", "bayernmunchen" to "fcbayernmunchen",
    "pauli" to "fcstpauli", "stpauli" to "fcstpauli",
    "hoffenheimii" to "tsg1899hoffenheimii", "havelse" to "tsvhavelse",
    "darmstadt" to "svdarmstadt98", "braunschweig" to "eintrachtbraunschweig",
    "manunited" to "manchesterunitedfc", "mancity" to "manchestercity",
    "nottingham" to "nottinghamforest", "bhalbion" to "brightonhovealbion"
)

internal fun clubKey(value: String): String = searchText(value).replace(" ", "").let { clubAliases[it] ?: it }

internal fun crestFor(value: String): Int = when (clubKey(value)) {
    "fcschalke04" -> R.drawable.club_schalke
    "borussiadortmund", "dortmund" -> R.drawable.club_dortmund
    "hamburgersv" -> R.drawable.club_hsv
    "svwerderbremen", "bremen" -> R.drawable.club_werder
    "borussiamonchengladbach", "gladbach" -> R.drawable.club_gladbach
    "1fcunionberlin", "unionberlin" -> R.drawable.club_union
    "vfbstuttgart", "stuttgart" -> R.drawable.club_stuttgart
    else -> 0
}
