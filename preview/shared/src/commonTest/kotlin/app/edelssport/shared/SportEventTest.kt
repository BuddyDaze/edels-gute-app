package app.edelssport.shared

import kotlin.test.*
import kotlin.time.Instant

class SportEventTest {
    private fun event(title: String, info: String = "") = Broadcast("id", "A", title, Instant.parse("2026-03-28T12:00:00Z"), false, info)

    @Test fun aliasesAndUnicode() {
        assertEquals("bayern munchen istanbul ss", searchText("Bayern München İSTANBUL ß"))
        assertEquals("fcbayernmunchen", clubKey("Bayern München"))
        assertEquals(Crest.GLADBACH, crestFor("Moenchengladbach"))
        assertNull(crestFor("Unknown"))
    }

    @Test fun classificationPrecedenceAndTeams() {
        assertEquals(SportEvent(Sport.RACING, Competition.FORMULA_1, null), SportEvent.from(event("F1 - NFL")))
        assertEquals(SportEvent(Sport.FOOTBALL, Competition.BUNDESLIGA_2, Participants("Team A", "Team B")), SportEvent.from(event("Team A – Team B", "2. Bundesliga")))
        // "Conference League" is no Champions League, but it is a football competition of its own.
        assertEquals(SportEvent(Sport.FOOTBALL, Competition.CONFERENCE_LEAGUE, null), SportEvent.from(event("Conference League")))
        assertEquals(Sport.HANDBALL, SportEvent.from(event("Team A - Team B", "Handball")).sport)
    }

    @Test fun sportsWithDesignSymbolsGetTheirOwnChip() {
        // The live plan of 8 Dec 2026 ran this every day; it used to land in the undesigned "Sport" chip.
        assertEquals(Sport.TENNIS, SportEvent.from(event("Tennis Next Gen ATP")).sport)
        assertEquals(SportEvent(Sport.BASKETBALL, null, null), SportEvent.from(event("NBA: Lakers - Celtics")))
        assertEquals(Sport.CYCLING, SportEvent.from(event("Tour de France", "Etappe 12")).sport)
        assertEquals(Sport.OTHER, SportEvent.from(event("Tippspiel")).sport)
    }

    @Test fun bundledCrestsResolveForProgrammeAndProviderNames() {
        assertEquals(Crest.DARMSTADT, crestFor("Darmstadt"))
        assertEquals(Crest.WOLFSBURG, crestFor("VfL Wolfsburg"))
        assertEquals(Crest.HEIDENHEIM, crestFor("1. FC Heidenheim 1846"))
        assertEquals(Crest.MAGDEBURG, crestFor("Magdeburg"))
    }

    @Test fun scheduleShortFormsNameTheCompetition() {
        assertEquals(Competition.SERIE_A, SportEvent.from(event("Venedig - Sassuolo", "Serie A")).competition)
        assertEquals(Competition.LA_LIGA, SportEvent.from(event("Sevilla - Malaga", "La Liga")).competition)
        assertEquals(Competition.YOUTH_LEAGUE, SportEvent.from(event("Bayern - Slavia Prag", "U19 YL")).competition)
        assertEquals(Competition.FRAUEN_BUNDESLIGA, SportEvent.from(event("Bayern - Nürnberg", "Frauen BL")).competition)
        assertEquals(Competition.CHAMPIONS_LEAGUE, SportEvent.from(event("CL Konfi", "ohne Bayern")).competition)
        assertEquals(Competition.EUROPEAN_CUPS, SportEvent.from(event("EL/Conf.L Konfi")).competition)
        assertEquals(Competition.BUNDESLIGA, SportEvent.from(event("Liga 1 Konfi")).competition)
        // Every named league and cup brings its logo; only the joint EL/Conference Konfi has none that fits.
        assertEquals(listOf(Competition.EUROPEAN_CUPS, Competition.YOUTH_LEAGUE, Competition.FRAUEN_BUNDESLIGA, Competition.NFL),
            Competition.entries.filter { it.logo == null })
    }

    @Test fun gamesTakeTheCompetitionOfTheKonfiThatStartsWithThem() {
        val rows = listOf(
            listOf("Di.", "", "", ""),
            listOf("18:45", "Fetz 3", "CL Konfi", ""),
            listOf("18:45", "Fetz 2", "Villarreal - Sabah", ""),
            listOf("21:00", "Fetz 2", "ManU - Leipzig", ""),
            listOf("Do.", "", "", ""),
            listOf("18:45", "", "EL/Conf.L Konfi", ""),
            listOf("18:45", "Fetz 1", "Anderlecht - Hoffenheim", ""),
            listOf("Fr.", "", "", ""),
            listOf("18:30", "Fetz 1", "Liga 2 Konfi", ""),
            listOf("18:30", "", "Bielefeld - Lautern", ""),
            listOf("18:30", "Fetz 2", "Bayern - Nürnberg", "Frauen BL"),
            listOf("18:45", "Fetz 3", "Kiel - Hannover", ""),
        )
        val saved = Instant.parse("2026-12-07T10:00:00Z") // a Monday
        val events = Programme(rows, saved, saved).events
        val kinds = SportEvent.all(events)
        fun competition(title: String) = kinds.getValue(events.single { it.title == title }.id).competition
        assertEquals(Competition.CHAMPIONS_LEAGUE, competition("Villarreal - Sabah"))
        assertNull(competition("ManU - Leipzig")) // no Konfi at 21:00 in this excerpt, so no guess
        assertEquals(Competition.EUROPEAN_CUPS, competition("Anderlecht - Hoffenheim"))
        assertEquals(Competition.BUNDESLIGA_2, competition("Bielefeld - Lautern"))
        assertEquals(Competition.FRAUEN_BUNDESLIGA, competition("Bayern - Nürnberg")) // its own clue wins
        assertNull(competition("Kiel - Hannover")) // a Konfi on another day or time does not count
    }
}
