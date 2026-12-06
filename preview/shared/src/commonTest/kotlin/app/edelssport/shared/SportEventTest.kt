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
        assertEquals(Sport.OTHER, SportEvent.from(event("Conference League")).sport)
        assertEquals(Sport.HANDBALL, SportEvent.from(event("Team A - Team B", "Handball")).sport)
    }

    @Test fun bundledCrestsResolveForProgrammeAndProviderNames() {
        assertEquals(Crest.DARMSTADT, crestFor("Darmstadt"))
        assertEquals(Crest.WOLFSBURG, crestFor("VfL Wolfsburg"))
        assertEquals(Crest.HEIDENHEIM, crestFor("1. FC Heidenheim 1846"))
        assertEquals(Crest.MAGDEBURG, crestFor("Magdeburg"))
    }
}
