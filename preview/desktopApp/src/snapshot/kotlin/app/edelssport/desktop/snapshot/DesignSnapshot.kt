package app.edelssport.desktop.snapshot

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import app.edelssport.shared.ui.BundledImage
import app.edelssport.shared.ui.TvCard
import app.edelssport.shared.ui.TvFilter
import app.edelssport.shared.ui.TvFilterIcon
import app.edelssport.shared.ui.TvHomeScreen
import app.edelssport.shared.ui.TvHomeState
import app.edelssport.shared.ui.TvRow
import app.edelssport.shared.ui.TvTeam
import app.edelssport.shared.ui.stationLogo
import app.edelssport.shared.ui.stationMonogram
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.system.exitProcess

/**
 * Renders the TV home with the content of the FigCraft frame "Startseite TV" (figcraft://node/10070), at the frame's
 * 1920 × 1080 px (960 × 540 dp at density 2), so that FigCraft's compare_design can hold the two side by side.
 *
 * The content is set by hand, card by card as the frame shows it, rather than read from a schedule: the comparison
 * should only show how the screen draws, not how the schedule logic words a card.
 *
 * Run: ./gradlew -p preview :desktopApp:designSnapshot  →  preview/desktopApp/build/design-snapshot/tv-home-10070.png
 */
fun main(args: Array<String>) {
    val out = File(args.firstOrNull() ?: "build/design-snapshot").apply { mkdirs() }
    render(File(out, "tv-home-10070.png"), frame10070)
    // Same screen on a saved schedule: the design puts that note in the header's TV/Stand line.
    render(File(out, "tv-home-stored.png"), frame10070.copy(message = "Gespeicherter Sendeplan · Stand 05.12., 20:37", stale = true))
    // FigCraft "Startseite TV · Nichts live" (figcraft://node/11519): the same screen with nothing on air, focus on the
    // first upcoming card.
    render(File(out, "tv-home-11519.png"), frame10070.copy(
        rows = frame10070.rows.map { if (it.id == "airing") it.copy(cards = emptyList(), emptyText = "Gerade läuft keine Veranstaltung.") else it },
        focusedCardId = "barcelona",
    ))
    // FigCraft "Plattformen · Startseite" and "Plattformen · Sendeplan": Mac, web, iPad, iPhone and Android.
    renderPlatforms(out)
    // Skiko and the resource loader can leave non-daemon threads behind; once they kept the Gradle task waiting for
    // hours after both images were written. Both files are complete here, so end the JVM explicitly.
    exitProcess(0)
}

private fun render(target: File, state: TvHomeState, width: Int = 1920, height: Int = 1080) {
    ImageComposeScene(width, height, Density(2f)) {
        TvHomeScreen(
            state = state, onFilterSelected = {}, onCardSelected = {}, onCardFocused = {},
            artwork = { key, modifier -> BundledImage(key, modifier) }, onSchedule = {}, onChat = {},
        )
    }.use { scene ->
        // Several frames so images load, the lanes lay out and the focus restore settles.
        repeat(40) { scene.render(it * 16_000_000L) }
        val image = scene.render(40 * 16_000_000L)
        target.writeBytes(checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes)
    }
    println("wrote ${target.absolutePath}")
}

private fun match(
    id: String, home: Pair<String, String>, away: Pair<String, String>, league: String, logo: String,
    detail: String, sender: String, artwork: String, live: Boolean = false, progress: Float? = null,
) = TvCard(
    id = id, title = "${home.first} - ${away.first}", subtitle = league, live = live, progress = progress,
    artworkKey = artwork, badgeArtworkKey = logo, icon = TvFilterIcon.FOOTBALL,
    home = TvTeam(home.first, home.second), away = TvTeam(away.first, away.second), detail = detail, sender = sender,
)

internal val frame10070 = TvHomeState(
    filters = listOf(
        TvFilter("all", "Alle", TvFilterIcon.ALL),
        TvFilter("FOOTBALL", "Fußball", TvFilterIcon.FOOTBALL),
        TvFilter("RACING", "Motorsport", TvFilterIcon.MOTORSPORT),
        TvFilter("COMBAT", "Kampfsport", TvFilterIcon.COMBAT),
        TvFilter("HANDBALL", "Handball", TvFilterIcon.HANDBALL),
        TvFilter("DARTS", "Darts", TvFilterIcon.DARTS),
        TvFilter("HOCKEY", "Eishockey", TvFilterIcon.HOCKEY),
        TvFilter("WINTER", "Wintersport", TvFilterIcon.WINTER),
        TvFilter("AMERICAN_FOOTBALL", "American Football", TvFilterIcon.AMERICAN_FOOTBALL),
    ),
    selectedFilterId = "all",
    rows = listOf(
        TvRow(
            "airing", "Läuft gerade", listOf(
                match("hannover", "Hannover 96" to "club_hannover", "Hertha BSC" to "club_hertha", "2. Bundesliga",
                    "competition_bundesliga_2", "seit 20:30 · bis 22:30", "Fetz 1", "pitch_dusk", live = true),
                match("rapid", "Rapid Wien" to "club_rapid", "LASK" to "club_lask", "Admiral Bundesliga",
                    "competition_admiral", "seit 19:30 · bis 21:30", "Fetz 4", "pitch_amber", live = true, progress = .58f),
                TvCard("oktagon", "Oktagon 99", subtitle = "Oktagon", live = true, artworkKey = "combat",
                    icon = TvFilterIcon.COMBAT, note = "Aras vs Flores", detail = "seit ca. 19:00 · Ende offen", sender = "Edel Mix"),
                TvCard("darts", "Darts", live = true, progress = .22f, artworkKey = "darts", icon = TvFilterIcon.DARTS,
                    note = "PDC Players Championship", detail = "seit 20:00 · bis 23:00", sender = "Fetz 2"),
            ),
        ),
        TvRow(
            "upcoming", "Demnächst", listOf(
                match("barcelona", "FC Barcelona" to "club_barcelona", "Celta Vigo" to "club_celta", "La Liga",
                    "competition_la_liga", "21:00", "Fetz 3", "pitch_rain"),
                match("brentford", "Brentford" to "club_brentford", "Manchester City" to "club_mancity", "Premier League",
                    "competition_premier_league", "21:00", "Fetz PL", "pitch_dusk"),
                TvCard("nhl", "NHL", artworkKey = "hockey", badgeArtworkKey = "competition_nhl", icon = TvFilterIcon.HOCKEY,
                    note = "Paarung folgt", detail = "So. · 01:00", sender = "Fetz 1"),
                TvCard("winter", "Wintersport", artworkKey = "winter", icon = TvFilterIcon.WINTER,
                    note = "Biathlon-Weltcup", detail = "So. · 10:15", sender = "ZDF"),
            ),
        ),
        TvRow(
            "stations", "Alle Sender",
            listOf("Das Erste", "ZDF", "Sport1", "Fetz 1", "Fetz 2", "Fetz 3", "SportNews")
                .map { TvCard("station:$it", it, artworkKey = stationLogo(it), monogram = stationMonogram(it)) },
        ),
    ),
    focusedCardId = "hannover",
    restoreFocusToken = 1,
    dateLabel = "Sa., 5. Dezember",
    clockLabel = "20:41 Uhr",
    updatedLabel = "Aktualisiert vor 4 min",
)
