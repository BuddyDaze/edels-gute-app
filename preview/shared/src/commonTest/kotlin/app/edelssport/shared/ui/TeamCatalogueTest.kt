package app.edelssport.shared.ui

import app.edelssport.shared.Sport
import app.edelssport.shared.crestFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TeamCatalogueTest {
    @Test
    fun allNamedParticipantsInObservedProgrammeHaveArtwork() {
        val matches = listOf(
            "Frankfurt - Bremen",
            "Villarreal - Sociedad",
            "Nottingham - B&H Albion",
            "Rapid Wien - Linzer ASK",
            "Hannover - Hertha",
            "Barca - Celta Vigo",
            "Brentford - Man City",
            "Genua - Turin",
            "Pauli - Heidenheim",
            "Wolfsburg - Magdeburg",
            "Darmstadt - Braunschweig",
            "Regensburg - Münster",
            "Newcastle - Sunderland",
            "Schalke - Dortmund",
            "Hoffenheim II - Saarbrücken",
            "Sturm Graz - Austria Wien",
            "Elversberg - Stuttgart",
            "Tottenham - Arsenal",
            "Deutschland - Serbien",
            "Juve - Udinese",
            "Aachen - Havelse",
            "AC Mailand - Parma",
            "A.Madrid - Real Betis",
        )
        for (match in matches) {
            val sport = if (match == "Deutschland - Serbien") Sport.HANDBALL else Sport.FOOTBALL
            for (name in match.split(" - ")) {
                val key = catalogueArtworkKey(sport, name)
                if (key == null) assertNotNull(crestFor(name), name)
                else assertNotNull(catalogueArtwork(key), name)
            }
        }
        assertEquals(46, matches.flatMap { it.split(" - ") }.distinct().size)
        assertNull(catalogueArtworkKey(Sport.FOOTBALL, "Germany"))
        assertNull(catalogueArtworkKey(Sport.FOOTBALL, "Unbekannt"))
    }

    @Test
    fun topLeagueClubsBeyondObservedProgrammeHaveArtwork() {
        val names = listOf(
            "Bayern", "Leverkusen", "Leipzig", "Freiburg", "Köln", "Kiel", "Düsseldorf", "Nürnberg", "Fürth",
            "Liverpool", "Man United", "Chelsea", "Aston Villa", "Wolves", "Leeds",
            "Real Madrid", "Sevilla", "Athletic Bilbao", "Alavés", "Rayo",
            "Inter", "Napoli", "Roma", "Lazio", "Atalanta", "Fiorentina", "Verona", "Como",
            "Osnabrück", "Ingolstadt", "Verl", "Waldhof Mannheim", "Wehen Wiesbaden", "Viktoria Köln", "Rot-Weiss Essen",
            "Aue", "Sandhausen", "Ulm", "Unterhaching", "Schweinfurt", "Duisburg", "Cottbus", "Halle", "1860 München",
            "Lübeck", "Meppen", "Zwickau", "Bayreuth", "Jena", "Venedig", "Florenz",
            "Slavia Prag", "Sabah", "ManU", "Lautern", "KSC", "V.Köln", "Dynamo", "Vallecano", "Santander", "Malaga", "Frosinone",
            "Anderlecht", "Panathinaikos", "Besiktas", "Lille", "PSG", "Benfica", "Ajax", "Celtic", "Roter Stern", "Bodø/Glimt",
        )
        for (name in names) {
            val key = catalogueArtworkKey(Sport.FOOTBALL, name)
            assertNotNull(key, name)
            assertNotNull(catalogueArtwork(key), name)
        }
        assertNull(catalogueArtworkKey(Sport.FOOTBALL, "Real"))
    }
}
