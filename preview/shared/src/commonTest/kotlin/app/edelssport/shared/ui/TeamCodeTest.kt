package app.edelssport.shared.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** The monogram a team without a bundled crest gets on its disc. */
class TeamCodeTest {
    @Test
    fun nationsUseTheirFifaCodes() {
        assertEquals("GER", teamCode("Deutschland"))
        assertEquals("AUT", teamCode("Österreich"))
        assertEquals("BIH", teamCode("Bosnien-Herzegowina"))
    }

    @Test
    fun clubsDropTheirAffixes() {
        assertEquals("KÖL", teamCode("1. FC Köln"))
        assertEquals("WB", teamCode("SV Werder Bremen"))
        assertEquals("BMG", teamCode("Borussia Mönchen Gladbach"))
    }
}
