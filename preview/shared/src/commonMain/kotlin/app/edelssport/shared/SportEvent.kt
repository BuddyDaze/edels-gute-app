package app.edelssport.shared


enum class Sport(val label: String) {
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

enum class Competition(val label: String, val path: String = "", val wordmark: String = "") {
    BUNDESLIGA("Bundesliga", "bl1", "league_bundesliga"),
    BUNDESLIGA_2("2. Bundesliga", "bl2", "league_bundesliga_2"),
    LIGA_3("3. Liga", "bl3"),
    POKAL("DFB-Pokal", "dfb", "league_dfb_pokal"),
    PREMIER_LEAGUE("Premier League", "pl"),
    CHAMPIONS_LEAGUE("Champions League", "ucl"),
    LA_LIGA("La Liga"),
    SERIE_A("Serie A"),
    ADMIRAL("Admiral Bundesliga"),
    FORMULA_1("Formel 1"),
    NHL("NHL"),
    NFL("NFL")
}

data class Participants(val home: String, val away: String)

data class SportEvent(val sport: Sport, val competition: Competition?, val teams: Participants?) {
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

expect fun searchText(value: String): String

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

fun clubKey(value: String): String = searchText(value).replace(" ", "").let { clubAliases[it] ?: it }

enum class Crest { SCHALKE, DORTMUND, HSV, WERDER, GLADBACH, UNION, STUTTGART, DARMSTADT, WOLFSBURG, HEIDENHEIM, MAGDEBURG }

fun crestFor(value: String): Crest? = when (clubKey(value)) {
    "fcschalke04" -> Crest.SCHALKE
    "borussiadortmund", "dortmund" -> Crest.DORTMUND
    "hamburgersv" -> Crest.HSV
    "svwerderbremen", "bremen" -> Crest.WERDER
    "borussiamonchengladbach", "gladbach" -> Crest.GLADBACH
    "1fcunionberlin", "unionberlin" -> Crest.UNION
    "vfbstuttgart", "stuttgart" -> Crest.STUTTGART
    "svdarmstadt98", "darmstadt98" -> Crest.DARMSTADT
    "vflwolfsburg", "wolfsburg" -> Crest.WOLFSBURG
    "1fcheidenheim1846", "1fcheidenheim", "fcheidenheim", "heidenheim" -> Crest.HEIDENHEIM
    "1fcmagdeburg", "fcmagdeburg", "magdeburg" -> Crest.MAGDEBURG
    else -> null
}
