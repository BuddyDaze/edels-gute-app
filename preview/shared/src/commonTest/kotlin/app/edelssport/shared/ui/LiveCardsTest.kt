package app.edelssport.shared.ui

import app.edelssport.shared.Programme
import app.edelssport.shared.Sport
import app.edelssport.shared.data.ProgrammeState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class LiveCardsTest {
    private val now = Instant.parse("2026-12-06T14:30:00Z") // 15:30 in Berlin
    private val rows = listOf(
        listOf("15:00", "ARD", "Borussia Dortmund - FC Schalke 04", "Bundesliga"),
        listOf("17:00", "ARD", "Sportschau", ""),
        listOf("14:00", "ZDF", "PDC Darts WM", ""),
        listOf("ca. 19:30", "ZDF", "Handball EM", ""),
        listOf("18:30", "Sky", "Brentford - Manchester City", "Premier League"),
    )
    private val home = ProgrammeState(Programme(rows, now, now), listOf("ARD", "ZDF")).tvHome(now, "all")
    private fun card(title: String) = home.rows.flatMap { it.cards }.single { it.title == title }

    @Test
    fun liveCardWithKnownEndShowsSinceUntilAndProgress() {
        val match = card("Borussia Dortmund - FC Schalke 04")
        assertTrue(match.live)
        assertEquals("seit 15:00 · bis 17:00", match.detail)
        assertEquals(.25f, match.progress)
    }

    @Test
    fun liveCardWithoutSuccessorSaysOpenEndAndHasNoProgress() {
        val darts = card("PDC Darts WM")
        assertTrue(darts.live)
        assertEquals("seit 14:00 · Ende offen", darts.detail)
        assertNull(darts.progress)
    }

    @Test
    fun upcomingCardsShowOnlyTheStartTime() {
        val next = card("Sportschau")
        assertFalse(next.live)
        assertEquals("17:00", next.detail)
        assertEquals("ca. 19:30", card("Handball EM").detail)
    }

    @Test
    fun stationsCarryAShortMark() {
        assertEquals(listOf("ARD", "ZDF"), home.rows.single { it.id == "stations" }.cards.map { it.monogram })
        assertEquals("3", stationMonogram("Fetz 3"))
        assertEquals("PL", stationMonogram("Fetz PL"))
        assertEquals("M2", stationMonogram("Fetz Mix 2"))
        assertEquals("SN", stationMonogram("SportNews"))
        assertEquals("EM", stationMonogram("Edel Mix"))
        assertEquals("D3", stationMonogram("DDR 3"))
        assertEquals("DAZN", stationMonogram("DAZN"))
    }

    @Test
    fun publicStationsShowTheirLogoAsInTheDesign() {
        assertEquals(listOf("station_das_erste", "station_zdf"), home.rows.single { it.id == "stations" }.cards.map { it.artworkKey })
        assertEquals("station_sport1", stationLogo("Sport1"))
        assertNull(stationLogo("Fetz 3")) // Fetz lanes keep their number tile
    }

    @Test
    fun longClubNamesHaveTheCatalogueShortForm() {
        assertEquals("Dortmund", teamShortName(Sport.FOOTBALL, "Borussia Dortmund"))
        assertEquals("Leverkusen", teamShortName(Sport.FOOTBALL, "Bayer 04 Leverkusen"))
        assertEquals("Man City", teamShortName(Sport.FOOTBALL, "Manchester City"))
        assertNull(teamShortName(Sport.FOOTBALL, "LASK"))
        assertNull(teamShortName(Sport.HANDBALL, "Deutschland"))
        val bvb = card("Borussia Dortmund - FC Schalke 04").let { it.home }
        assertEquals("Dortmund", bvb?.shortName)
    }

    @Test
    fun cardsNameTheLeagueAndShowItsLogoWhereTheDesignHasOne() {
        val premier = card("Brentford - Manchester City")
        assertEquals("Premier League", premier.subtitle)
        assertEquals("competition_premier_league", premier.badgeArtworkKey)
        val bundesliga = card("Borussia Dortmund - FC Schalke 04")
        assertEquals("Bundesliga", bundesliga.subtitle)
        assertEquals("competition_bundesliga", bundesliga.badgeArtworkKey)
        assertNull(card("PDC Darts WM").badgeArtworkKey) // no league emblem: the sport icon stands in
    }
}
