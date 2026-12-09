package app.edelssport.shared.ios

import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import androidx.compose.ui.viewinterop.UIKitViewController
import androidx.compose.ui.window.ComposeUIViewController
import app.edelssport.shared.data.ProgrammeState
import app.edelssport.shared.data.decodeScheduleRows
import app.edelssport.shared.data.decodeScheduleSnapshot
import app.edelssport.shared.data.encodeScheduleSnapshot
import app.edelssport.shared.playback.PlaybackRoute
import app.edelssport.shared.playback.selection
import app.edelssport.shared.ui.AppSection
import app.edelssport.shared.ui.PlatformFamily
import app.edelssport.shared.ui.PlatformHomeScreen
import app.edelssport.shared.ui.PlatformPlaybackPage
import app.edelssport.shared.ui.PlatformScaffold
import app.edelssport.shared.ui.PlatformScheduleScreen
import app.edelssport.shared.ui.PlaybackPlaceholder
import app.edelssport.shared.ui.PlaybackView
import app.edelssport.shared.ui.SidePanel
import app.edelssport.shared.ui.playbackView
import app.edelssport.shared.ui.scheduleBoard
import app.edelssport.shared.ui.tvHome
import app.edelssport.shared.updatedProgramme
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.delay
import platform.AVKit.AVRoutePickerView
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIColor
import platform.UIKit.UIView
import platform.UIKit.UIViewController
import platform.UIKit.accessibilityLabel
import kotlin.time.Clock

class IosPreview {
    private val cacheKey = "schedule-v1"
    private val preferences = NSUserDefaults.standardUserDefaults
    private var data by mutableStateOf(decodeScheduleSnapshot(preferences.stringForKey(cacheKey)) ?: ProgrammeState())

    val lastScheduleAtMillis: Long get() = data.programme?.savedAt?.toEpochMilliseconds() ?: 0L

    fun updateSenders(senders: List<String>) {
        val valid = senders.filter { it.isNotBlank() && it.length <= 300 }.distinct().take(250)
        if (valid.isNotEmpty()) {
            data = data.copy(senders = valid, senderDirectoryCheckedAt = Clock.System.now())
            save()
        }
    }

    fun finishSchedule(rowsJson: String?) {
        val plan = decodeScheduleRows(rowsJson)?.let { updatedProgramme(it, data.programme, Clock.System.now()) }
        data = data.copy(programme = plan ?: data.programme, refreshFailed = plan == null)
        if (plan != null) save()
    }

    private fun save() {
        preferences.setObject(data.encodeScheduleSnapshot(), cacheKey)
    }

    /**
     * The app's Compose screens. A card or Sendeplan entry opens the Wiedergabe page, whose picture and chat are the
     * host's own views: [video] makes the player for a station ("native" with an HLS address, "browser" with the
     * station's name for the Edels Stube player), [releaseVideo] stops that player when its page or broadcast ends (a new
     * one may already run), [chat] gives the chat page (the host may keep one across panel switches). [onPlaying] tells
     * the host whether the page is open; [onChat] opens the chat full screen from the start page and the Sendeplan.
     */
    @OptIn(ExperimentalComposeUiApi::class)
    fun controller(
        video: (String, String, String) -> UIViewController,
        releaseVideo: (UIViewController) -> Unit,
        chat: () -> UIViewController,
        onPlaying: (Boolean) -> Unit,
        onChat: () -> Unit,
    ): UIViewController = ComposeUIViewController {
        var now by remember { mutableStateOf(Clock.System.now()) }
        var filter by remember { mutableStateOf("FOOTBALL") }
        var planOpen by remember { mutableStateOf(false) }
        var actionError by remember { mutableStateOf<String?>(null) }
        var playing by remember { mutableStateOf<String?>(null) }
        var panel by remember { mutableStateOf<SidePanel?>(SidePanel.CHAT) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(15_000)
                now = Clock.System.now()
            }
        }
        LaunchedEffect(playing != null) { onPlaying(playing != null) }
        // A home card and a Sendeplan entry open the same Wiedergabe page; its picture starts the station.
        val play = { id: String ->
            when (data.selection(id)?.route) {
                is PlaybackRoute.NativeHls, is PlaybackRoute.PublishedPlayer -> {
                    actionError = null
                    planOpen = false
                    if (playing == null) panel = SidePanel.CHAT
                    playing = id
                }
                else -> actionError = "Für diese Kachel ist kein Player verfügbar."
            }
        }
        val board = remember(data, now, filter) { data.tvHome(now, filter) }
        val current = playing
        var shown by remember { mutableStateOf<PlaybackView?>(null) }
        // The last page stays if a plan refresh drops the entry while it plays.
        val view = current?.let { id -> remember(data, now, id) { data.playbackView(id, now) }?.also { shown = it } ?: shown }
        if (current != null && view != null) {
            val selection = remember(data, current) { data.selection(current) }
            PlatformPlaybackPage(
                family = PlatformFamily.IOS,
                view = view,
                status = actionError ?: board.message ?: board.updatedLabel,
                panel = panel,
                onPanel = { panel = it },
                onBack = { playing = null; actionError = null },
                onSection = { if (it == AppSection.SCHEDULE) { playing = null; planOpen = true; actionError = null } },
                onSelect = play,
                video = { modifier ->
                    val target = when (val route = selection?.route) {
                        is PlaybackRoute.NativeHls -> Triple("native", route.url, selection.title)
                        is PlaybackRoute.PublishedPlayer -> Triple("browser", route.sender, selection.title)
                        else -> null
                    }
                    if (target == null) PlaybackPlaceholder(view.current, modifier, "Für diese Kachel ist kein Player verfügbar.")
                    else key(current) {
                        // FigCraft "Videofläche": 6 pt corners on the iPad (from 700 pt), none under the iPhone bar.
                        val radius = if (LocalWindowInfo.current.containerSize.width / LocalDensity.current.density >= 700f) 6.0 else 0.0
                        UIKitViewController(
                            factory = { video(target.first, target.second, target.third) },
                            modifier = modifier,
                            update = { controller ->
                                controller.view.layer.cornerRadius = radius
                                controller.view.clipsToBounds = true
                            },
                            onRelease = releaseVideo,
                            properties = UIKitInteropProperties(isInteractive = true, isNativeAccessibilityEnabled = true),
                        )
                    }
                },
                chat = { modifier ->
                    UIKitViewController(
                        factory = chat,
                        modifier = modifier,
                        update = { controller ->
                            controller.view.layer.cornerRadius = 8.0
                            controller.view.clipsToBounds = true
                        },
                        properties = UIKitInteropProperties(isInteractive = true, isNativeAccessibilityEnabled = true),
                    )
                },
                // AirPlay hands the system player's HLS address to the Apple TV, which loads it itself. The station's web
                // players publish no such address, so they get no button (docs/SENDEN-AIRPLAY-CAST.md).
                send = if (selection?.route is PlaybackRoute.NativeHls) { modifier ->
                    UIKitView(
                        factory = ::airPlayButton,
                        modifier = modifier,
                        properties = UIKitInteropProperties(isInteractive = true, isNativeAccessibilityEnabled = true),
                    )
                } else null,
            )
            return@ComposeUIViewController
        }
        PlatformScaffold(
            family = PlatformFamily.IOS,
            section = if (planOpen) AppSection.SCHEDULE else AppSection.PROGRAMME,
            status = actionError ?: board.message ?: board.updatedLabel,
            onSection = { planOpen = it == AppSection.SCHEDULE; actionError = null },
            onChat = onChat,
        ) { metrics ->
            if (planOpen) {
                val plan = remember(data, now) { data.scheduleBoard(now) }
                PlatformScheduleScreen(plan, metrics, onPlay = play)
            } else {
                PlatformHomeScreen(
                    state = board,
                    metrics = metrics,
                    onFilterSelected = { filter = it; actionError = null },
                    onCardSelected = play,
                )
            }
        }
    }
}

/**
 * The system's AirPlay button in the plate of the page's [app.edelssport.shared.ui.SendButton]: chip fill, 0.5 pt line,
 * corners 11. It draws its own plate because an embedded UIKit view covers what Compose draws below it. The symbol is
 * light, blue while the picture plays on an Apple TV, and the picker lists video devices first.
 */
@OptIn(ExperimentalForeignApi::class)
private fun airPlayButton(): UIView = AVRoutePickerView().apply {
    prioritizesVideoDevices = true
    tintColor = rgb(0xE4, 0xE4, 0xE8)
    activeTintColor = rgb(0x1F, 0x9D, 0xE4)
    backgroundColor = rgb(0x17, 0x17, 0x18)
    layer.cornerRadius = 11.0
    layer.borderWidth = 0.5
    layer.borderColor = rgb(0x34, 0x34, 0x37).CGColor
    clipsToBounds = true
    accessibilityLabel = "Per AirPlay an ein Apple TV senden"
}

private fun rgb(red: Int, green: Int, blue: Int) = UIColor(red = red / 255.0, green = green / 255.0, blue = blue / 255.0, alpha = 1.0)
