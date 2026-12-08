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
    TENNIS("Tennis"),
    BASKETBALL("Basketball"),
    CYCLING("Radsport"),
    OTHER("Sport")
}

/** [logo] names the bundled league emblem; null where none is bundled yet, so the card falls back to the sport icon. */
enum class Competition(val label: String, val path: String = "", val wordmark: String = "", val logo: String? = null) {
    BUNDESLIGA("Bundesliga", "bl1", "league_bundesliga", logo = "competition_bundesliga"),
    BUNDESLIGA_2("2. Bundesliga", "bl2", "league_bundesliga_2", logo = "competition_bundesliga_2"),
    LIGA_3("3. Liga", "bl3", logo = "competition_liga_3"),
    POKAL("DFB-Pokal", "dfb", "league_dfb_pokal", logo = "competition_dfb_pokal"),
    PREMIER_LEAGUE("Premier League", "pl", logo = "competition_premier_league"),
    CHAMPIONS_LEAGUE("Champions League", "ucl", logo = "competition_champions_league"),
    EUROPA_LEAGUE("Europa League", logo = "competition_europa_league"),
    CONFERENCE_LEAGUE("Conference League", logo = "competition_conference_league"),
    /** The schedule's joint "EL/Conf.L Konfi" covers both cups at once, so neither cup's logo would be right. */
    EUROPEAN_CUPS("Europa / Conference League"),
    YOUTH_LEAGUE("UEFA Youth League"),
    FRAUEN_BUNDESLIGA("Frauen-Bundesliga"),
    LA_LIGA("La Liga", logo = "competition_la_liga"),
    SERIE_A("Serie A", logo = "competition_serie_a"),
    ADMIRAL("Admiral Bundesliga", logo = "competition_admiral"),
    FORMULA_1("Formel 1", logo = "competition_formula_1"),
    NHL("NHL", logo = "competition_nhl"),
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
        // The design system has symbols for these three; the live plan runs "Tennis Next Gen ATP" daily.
        private val tennis = Regex("""\b(tennis|atp|wta|davis ?cup|billie jean king cup|wimbledon|roland garros)\b""")
        private val basketball = Regex("""\b(basketball|nba|bbl|euroleague|eurocup)\b""")
        private val cycling = Regex("""\b(radsport|radrennen|bahnrad|tour de france|giro d italia|vuelta)\b""")
        private val youthLeague = Regex("""\b(u19 yl|youth league)\b""")
        private val frauen = Regex("""\bfrauen (bl|bundesliga)\b""")
        private val europeanCups = Regex("""\bel conf""")
        private val konfi = Regex("""\bkonfi\b""")

        /**
         * Reads every broadcast, then lends a "Konfi" row's competition to the games that start with it on the same day
         * ("CL Konfi" at 21:00 makes "Dortmund - Inter Mailand" at 21:00 a Champions League game).
         */
        fun all(events: List<Broadcast>): Map<String, SportEvent> {
            val kinds = events.associate { it.id to from(it) }
            val conferences = events.filter { konfi.containsMatchIn(searchText(it.title)) }
                .mapNotNull { event -> kinds.getValue(event.id).competition?.let { event.start to it } }
                .groupBy({ it.first }, { it.second })
                .mapNotNull { (start, found) -> found.distinct().singleOrNull()?.let { start to it } }
                .toMap()
            return events.associate { event ->
                val kind = kinds.getValue(event.id)
                event.id to if (kind.competition == null && kind.teams != null && kind.sport == Sport.FOOTBALL) kind.copy(competition = conferences[event.start]) else kind
            }
        }

        private val football = Regex("""\b(fussball|fußball|doppelpass|liga [123]|bundesliga|konfi)\b""")

        fun from(event: Broadcast): SportEvent {
            val text = searchText("${event.title} ${event.info}")
            val title = event.title.split(teamsSeparator, limit = 2).map(String::trim)
            val teams = if (title.size == 2 && title.all(String::isNotBlank)) Participants(title[0], title[1]) else null
            val competition = when {
                formulaOne.containsMatchIn(text) -> Competition.FORMULA_1
                "admiral" in text || "austria wien" in text -> Competition.ADMIRAL
                // The schedule writes cups and leagues in its own short forms ("CL Konfi", "EL/Conf.L Konfi", "U19 YL", "Frauen BL").
                youthLeague.containsMatchIn(text) -> Competition.YOUTH_LEAGUE
                frauen.containsMatchIn(text) -> Competition.FRAUEN_BUNDESLIGA
                europeanCups.containsMatchIn(text) -> Competition.EUROPEAN_CUPS
                "champions league" in text && "conference league" !in text || Regex("""\bcl\b""").containsMatchIn(text) -> Competition.CHAMPIONS_LEAGUE
                "europa league" in text -> Competition.EUROPA_LEAGUE
                "conference league" in text -> Competition.CONFERENCE_LEAGUE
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
                tennis.containsMatchIn(text) -> Sport.TENNIS
                basketball.containsMatchIn(text) -> Sport.BASKETBALL
                cycling.containsMatchIn(text) -> Sport.CYCLING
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
