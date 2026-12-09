package app.edelssport.desktop.snapshot.showcase

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import app.edelssport.shared.Programme
import app.edelssport.shared.data.ProgrammeState
import app.edelssport.shared.ui.AppSection
import app.edelssport.shared.ui.BundledImage
import app.edelssport.shared.ui.PlatformFamily
import app.edelssport.shared.ui.PlatformHomeScreen
import app.edelssport.shared.ui.PlatformPlaybackPage
import app.edelssport.shared.ui.PlatformScaffold
import app.edelssport.shared.ui.PlatformScheduleScreen
import app.edelssport.shared.ui.SidePanel
import app.edelssport.shared.ui.TvHomeScreen
import app.edelssport.shared.ui.playbackView
import app.edelssport.shared.ui.scheduleBoard
import app.edelssport.shared.ui.tvHome
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Renders the screenshots of the project page (README) from an invented plan: made-up clubs, "Kanal 1" to "Kanal 6"
 * and only the app's own sport motifs, so no crest, league or station brand appears. Everything else is the real
 * schedule logic and the real screens.
 *
 * Run: ./gradlew -p preview :desktopApp:showcaseSnapshot  →  preview/desktopApp/build/showcase/
 */
fun main(args: Array<String>) {
    val out = File(args.firstOrNull() ?: "build/showcase").apply { mkdirs() }
    val home = showcasePlan.tvHome(showcaseNow, "all")
    val firstLive = home.rows.first { it.id == "airing" }.cards.first().id
    render(File(out, "tv-home.png"), 1920, 1080, density = 2f) {
        TvHomeScreen(
            state = home.copy(focusedCardId = firstLive, restoreFocusToken = 1),
            onFilterSelected = {}, onCardSelected = {}, onCardFocused = {},
            artwork = { key, modifier -> BundledImage(key, modifier) }, onSchedule = {}, onChat = {},
        )
    }
    val platformHome = home.copy(focusedCardId = null, restoreFocusToken = 0)
    val board = showcasePlan.scheduleBoard(showcaseNow)
    val playing = checkNotNull(showcasePlan.programme).events.first { it.title.startsWith("FC Nordstadt") }.id
    val playback = checkNotNull(showcasePlan.playbackView(playing, showcaseNow))
    listOf(
        Shot("mac-home", PlatformFamily.MAC, AppSection.PROGRAMME, 1280, 720),
        Shot("mac-schedule", PlatformFamily.MAC, AppSection.SCHEDULE, 1280, 720),
        Shot("phone-home", PlatformFamily.ANDROID, AppSection.PROGRAMME, 412, 915),
        Shot("phone-schedule", PlatformFamily.ANDROID, AppSection.SCHEDULE, 412, 915),
    ).forEach { shot ->
        render(File(out, "${shot.name}.png"), shot.width * 2, shot.height * 2) {
            PlatformScaffold(
                shot.family, shot.section, "Aktualisiert vor 4 min", onSection = {}, onChat = {},
                titleBarInset = if (shot.family == PlatformFamily.MAC) 76.dp else 0.dp,
            ) { metrics ->
                if (shot.section == AppSection.SCHEDULE) PlatformScheduleScreen(board, metrics, onPlay = {})
                else PlatformHomeScreen(platformHome, metrics, {}, {})
            }
        }
    }
    listOf(
        Shot("mac-playback", PlatformFamily.MAC, AppSection.PROGRAMME, 1280, 720),
        Shot("phone-playback", PlatformFamily.ANDROID, AppSection.PROGRAMME, 412, 915),
    ).forEach { shot ->
        render(File(out, "${shot.name}.png"), shot.width * 2, shot.height * 2) {
            PlatformPlaybackPage(
                shot.family, playback, "Aktualisiert vor 4 min",
                panel = SidePanel.LIVE,
                onPanel = {}, onBack = {}, onSection = {}, onSelect = {},
                titleBarInset = if (shot.family == PlatformFamily.MAC) 76.dp else 0.dp,
            )
        }
    }
    // Skiko can leave non-daemon threads behind (see DesignSnapshot); every file is written here.
    exitProcess(0)
}

private data class Shot(val name: String, val family: PlatformFamily, val section: AppSection, val width: Int, val height: Int)

private fun render(target: File, width: Int, height: Int, density: Float = 2f, content: @Composable () -> Unit) {
    ImageComposeScene(width, height, Density(density), content = content).use { scene ->
        repeat(40) { scene.render(it * 16_000_000L) }
        val image = scene.render(40 * 16_000_000L)
        target.writeBytes(checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes)
    }
    println("wrote ${target.name}")
}

/** 20:41 in Berlin on Saturday, 5 December 2026. */
private val showcaseNow = Instant.parse("2026-12-05T19:41:00Z")

private val stations = (1..6).map { "Kanal $it" }

private val showcasePlan = ProgrammeState(
    programme = Programme(
        listOf(
            listOf("Samstag", "", "", ""),
            listOf("19:30", "Kanal 4", "Bergstadt 05 - Union Talheim", ""),
            listOf("20:00", "Kanal 3", "Darts: Abendsession", "Runde 2"),
            listOf("20:15", "Kanal 2", "Handball: Pokal-Viertelfinale", ""),
            listOf("20:30", "Kanal 1", "FC Nordstadt - SV Hafenkante", ""),
            listOf("21:00", "Kanal 5", "Seeblick United - SC Waldheide", ""),
            listOf("21:30", "Kanal 4", "Basketball: Spitzenspiel", ""),
            listOf("22:00", "Kanal 2", "Tennis: Hallenturnier", "Halbfinale"),
            listOf("22:30", "Kanal 1", "Eishockey: Nachtspiel", ""),
            listOf("23:00", "Kanal 3", "Radsport: Sechstagerennen", ""),
            listOf("Sonntag", "", "", ""),
            listOf("10:15", "Kanal 6", "Biathlon: Sprint der Frauen", ""),
        ),
        savedAt = showcaseNow - 4.minutes,
        observedAt = showcaseNow - 4.minutes,
    ),
    senders = stations,
    senderDirectoryCheckedAt = showcaseNow - 4.minutes,
)
