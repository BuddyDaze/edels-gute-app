package app.edelssport.desktop.snapshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import app.edelssport.shared.Programme
import app.edelssport.shared.data.ProgrammeState
import app.edelssport.shared.ui.AppSection
import app.edelssport.shared.ui.ChatPageFrame
import app.edelssport.shared.ui.PlaybackPlaceholder
import app.edelssport.shared.ui.PlatformFamily
import app.edelssport.shared.ui.PlatformHomeScreen
import app.edelssport.shared.ui.PlatformPlaybackPage
import app.edelssport.shared.ui.PlatformScaffold
import app.edelssport.shared.ui.PlatformScheduleScreen
import app.edelssport.shared.ui.SidePanel
import app.edelssport.shared.ui.playbackView
import app.edelssport.shared.ui.scheduleBoard
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Renders the platform screens of FigCraft "Plattformen · Startseite" and "Plattformen · Sendeplan" at the frames' sizes
 * (@2x), so they can be held against the design. The start page uses the hand-set content of the TV frame; the
 * Sendeplan is built from a synthetic plan through the real schedule logic, at 20:41 on Saturday 5 December.
 */
internal fun renderPlatforms(out: File) {
    val home = frame10070.copy(focusedCardId = null, restoreFocusToken = 0)
    val frames = listOf(
        Frame("mac-home", PlatformFamily.MAC, AppSection.PROGRAMME, 1280, 720),
        Frame("mac-schedule", PlatformFamily.MAC, AppSection.SCHEDULE, 1280, 720),
        Frame("web-schedule", PlatformFamily.WEB, AppSection.SCHEDULE, 1440, 880),
        Frame("web-phone-schedule", PlatformFamily.WEB, AppSection.SCHEDULE, 390, 844),
        Frame("ipad-home", PlatformFamily.IOS, AppSection.PROGRAMME, 1180, 820),
        Frame("ipad-schedule", PlatformFamily.IOS, AppSection.SCHEDULE, 1180, 820),
        Frame("iphone-home", PlatformFamily.IOS, AppSection.PROGRAMME, 393, 852),
        Frame("iphone-schedule", PlatformFamily.IOS, AppSection.SCHEDULE, 393, 852),
        Frame("android-home", PlatformFamily.ANDROID, AppSection.PROGRAMME, 412, 915),
        Frame("android-schedule", PlatformFamily.ANDROID, AppSection.SCHEDULE, 412, 915),
        Frame("android-tablet-schedule", PlatformFamily.ANDROID, AppSection.SCHEDULE, 1280, 800),
        // A phone or handheld on its side, below its status bar.
        Frame("android-sideways-home", PlatformFamily.ANDROID, AppSection.PROGRAMME, 780, 330),
        Frame("android-sideways-schedule", PlatformFamily.ANDROID, AppSection.SCHEDULE, 780, 330),
    )
    val plan = samplePlan.scheduleBoard(sampleNow)
    // FigCraft "Plattformen · Wiedergabe": Hannover 96 – Hertha BSC on Fetz 1, the web desktop with "Läuft gerade".
    val playing = checkNotNull(samplePlan.programme).events.first { it.title.startsWith("Hannover") }.id
    val playback = checkNotNull(samplePlan.playbackView(playing, sampleNow))
    listOf(
        Frame("mac-playback", PlatformFamily.MAC, AppSection.PROGRAMME, 1280, 720),
        Frame("web-playback", PlatformFamily.WEB, AppSection.PROGRAMME, 1440, 802),
        Frame("ipad-playback", PlatformFamily.IOS, AppSection.PROGRAMME, 1180, 820),
        Frame("android-tablet-playback", PlatformFamily.ANDROID, AppSection.PROGRAMME, 1280, 800),
        Frame("iphone-playback", PlatformFamily.IOS, AppSection.PROGRAMME, 393, 852),
        Frame("android-playback", PlatformFamily.ANDROID, AppSection.PROGRAMME, 412, 915),
        Frame("web-phone-playback", PlatformFamily.WEB, AppSection.PROGRAMME, 390, 901),
        Frame("android-sideways-playback", PlatformFamily.ANDROID, AppSection.PROGRAMME, 780, 330),
    ).forEach { frame ->
        render(File(out, "platform-${frame.name}.png"), frame.width, frame.height) {
            PlatformPlaybackPage(
                frame.family, playback, "Aktualisiert vor 4 min",
                panel = if (frame.name == "web-playback") SidePanel.LIVE else SidePanel.CHAT,
                onPanel = {}, onBack = {}, onSection = {}, onSelect = {},
                titleBarInset = if (frame.family == PlatformFamily.MAC) 76.dp else 0.dp,
            )
        }
    }
    // The Chat tab of Android phones, upright and on the side, with the empty embedded page.
    listOf(Frame("android-chat", PlatformFamily.ANDROID, AppSection.PROGRAMME, 412, 915), Frame("android-sideways-chat", PlatformFamily.ANDROID, AppSection.PROGRAMME, 780, 330)).forEach { frame ->
        render(File(out, "platform-${frame.name}.png"), frame.width, frame.height) {
            PlatformScaffold(frame.family, frame.section, "Aktualisiert vor 4 min", onSection = {}, onChat = {}, chatActive = true) { metrics ->
                ChatPageFrame(metrics) { PlaybackPlaceholder(null, it) }
            }
        }
    }
    frames.forEach { frame ->
        render(File(out, "platform-${frame.name}.png"), frame.width, frame.height) {
            PlatformScaffold(
                frame.family, frame.section, "Aktualisiert vor 4 min", onSection = {}, onChat = {},
                titleBarInset = if (frame.family == PlatformFamily.MAC) 76.dp else 0.dp,
            ) { metrics ->
                if (frame.section == AppSection.SCHEDULE) PlatformScheduleScreen(plan, metrics, onPlay = {})
                else PlatformHomeScreen(home, metrics, {}, {})
            }
        }
    }
}

private data class Frame(val name: String, val family: PlatformFamily, val section: AppSection, val width: Int, val height: Int)

private fun render(target: File, width: Int, height: Int, content: @Composable () -> Unit) {
    ImageComposeScene(width * 2, height * 2, Density(2f), content = content).use { scene ->
        repeat(30) { scene.render(it * 16_000_000L) }
        val image = scene.render(30 * 16_000_000L)
        target.writeBytes(checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes)
    }
    println("wrote ${target.absolutePath}")
}

/** 20:41 in Berlin on Saturday, 5 December 2026. */
private val sampleNow = Instant.parse("2026-12-05T19:41:00Z")

private val samplePlan = ProgrammeState(
    programme = Programme(
        listOf(
            listOf("Samstag", "", "", ""),
            listOf("13:00", "Fetz HP", "2. Bundesliga Konferenz", "Fetz 1"),
            listOf("ca. 19:00", "Edel Mix", "Oktagon 99: Aras vs Flores", ""),
            listOf("19:30", "Fetz HP", "Rapid Wien - LASK", "Fetz 4"),
            listOf("20:00", "Fetz HP", "Darts: PDC Players Championship", "Fetz 2"),
            listOf("20:30", "Fetz HP", "Hannover 96 - Hertha BSC", "Fetz 1"),
            listOf("21:00", "Fetz HP", "FC Barcelona - Celta Vigo", "Fetz 3"),
            listOf("21:00", "Fetz PL", "Brentford - Manchester City", "Ersatz: Edel Mix"),
            listOf("Sonntag", "", "", ""),
            listOf("01:00", "Fetz HP", "NHL", "Fetz 1"),
            listOf("10:15", "ZDF", "Biathlon-Weltcup", ""),
            listOf("11:00", "Sport1", "Doppelpass", "Talkrunde"),
            listOf("14:00", "SportNews", "Formel 1: Großer Preis von Abu Dhabi", ""),
            listOf("18:00", "ARD", "Handball-EM Frauen: Deutschland - Serbien", ""),
            listOf("19:00", "Fetz HP", "NFL", "Fetz 2"),
        ),
        savedAt = sampleNow - 4.minutes,
        observedAt = sampleNow - 4.minutes,
    ),
    senderDirectoryCheckedAt = sampleNow - 4.minutes,
)
