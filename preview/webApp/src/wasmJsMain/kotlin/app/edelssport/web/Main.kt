@file:OptIn(ExperimentalWasmJsInterop::class)

package app.edelssport.web

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import app.edelssport.shared.data.ProgrammeState
import app.edelssport.shared.data.decodeScheduleSnapshot
import app.edelssport.shared.data.encodeScheduleSnapshot
import app.edelssport.shared.data.record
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
import app.edelssport.shared.ui.SendButton
import app.edelssport.shared.ui.SendTarget
import app.edelssport.shared.ui.SidePanel
import app.edelssport.shared.ui.playbackView
import app.edelssport.shared.ui.scheduleBoard
import app.edelssport.shared.ui.tvHome
import kotlinx.coroutines.delay
import kotlin.time.Clock

@JsModule("@js-joda/timezone")
external object JsJodaTimeZoneModule

@Suppress("unused")
private val timeZones = JsJodaTimeZoneModule

@JsFun("() => globalThis.edelsWeb.readCache()")
private external fun readCache(): String?

@JsFun("(snapshot) => globalThis.edelsWeb.writeCache(snapshot)")
private external fun writeCache(snapshot: String)

@JsFun("(done) => globalThis.edelsWeb.refresh(done)")
private external fun fetchSchedule(done: (String?) -> Unit)

@JsFun("(url) => window.open(url, '_blank', 'noopener,noreferrer')")
private external fun openOfficial(url: String)

@JsModule("hls.js/light")
private external object HlsPlayer : JsAny

@JsFun("(id, x, y, width, height, radius) => globalThis.edelsWeb.place(id, x, y, width, height, radius)")
private external fun place(id: String, x: Double, y: Double, width: Double, height: Double, radius: Double)

@JsFun("(id) => globalThis.edelsWeb.hide(id)")
private external fun hide(id: String)

@JsFun("(hls, url, title, onError) => globalThis.edelsWeb.showVideo(hls.default, url, title, onError)")
private external fun showVideo(hls: JsAny, url: String, title: String, onError: (String) -> Unit)

@JsFun("(sender, onError) => globalThis.edelsWeb.showPublishedPlayer(sender, onError)")
private external fun showPublishedPlayer(sender: String, onError: (String) -> Unit)

@JsFun("() => globalThis.edelsWeb.showChat()")
private external fun showChat()

@JsFun("() => globalThis.edelsWeb.releaseChat()")
private external fun releaseChat()

/** Whether the open stream can go to a TV ("airplay" in Safari, "cast" in Chrome, else "") and whether it plays there. */
@JsFun("(onChange) => globalThis.edelsWeb.watchSend(onChange)")
private external fun watchSend(onChange: (String, Boolean) -> Unit)

@JsFun("() => globalThis.edelsWeb.showSendPicker()")
private external fun showSendPicker()

private const val CHAT_PAGE = "https://stube-sport.chatango.com/"

/**
 * A place in the layout that a page element covers ("stage" for the picture, "chat" for the chat page, see index.html):
 * the element follows the place's bounds and corners and hides when the place leaves the composition.
 */
@Composable
private fun DomArea(id: String, radius: Dp, modifier: Modifier, show: () -> Unit) {
    val density = LocalDensity.current.density
    Box(modifier.onGloballyPositioned { coordinates ->
        // The canvas fills the page from its top left corner, so a point of the window is a point of the page.
        val r = coordinates.boundsInWindow()
        place(
            id, (r.left / density).toDouble(), (r.top / density).toDouble(),
            (r.width / density).toDouble(), (r.height / density).toDouble(), radius.value.toDouble(),
        )
    })
    DisposableEffect(id) {
        show()
        onDispose { hide(id) }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
fun main() = ComposeViewport(viewportContainerId = "app") {
    var data by remember { mutableStateOf(decodeScheduleSnapshot(readCache()) ?: ProgrammeState()) }
    var now by remember { mutableStateOf(Clock.System.now()) }
    var filter by remember { mutableStateOf("FOOTBALL") }
    var scheduleOpen by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            fetchSchedule { json ->
                val candidate = decodeScheduleSnapshot(json)
                if (candidate == null) {
                    data = data.copy(refreshFailed = true)
                } else {
                    val previous = data
                    val fresh = candidate.programme?.takeIf {
                        it.savedAt <= Clock.System.now() && previous.programme?.let { old -> it.savedAt >= old.savedAt } != false
                    }
                    val directory = candidate.senderDirectoryCheckedAt?.takeIf {
                        it <= Clock.System.now() && previous.senderDirectoryCheckedAt?.let { old -> it >= old } != false &&
                            candidate.senders.isNotEmpty()
                    }
                    val programme = fresh ?: previous.programme
                    data = previous.copy(
                        programme = programme,
                        senders = if (directory != null) candidate.senders else previous.senders,
                        senderDirectoryCheckedAt = directory ?: previous.senderDirectoryCheckedAt,
                        refreshFailed = fresh == null,
                        // The station row follows what the plan listed over the last 28 days.
                        seen = (previous.seen + candidate.seen).record(programme, Clock.System.now()),
                    )
                    writeCache(data.encodeScheduleSnapshot())
                }
                now = Clock.System.now()
            }
            repeat(20) {
                delay(15_000)
                now = Clock.System.now()
            }
        }
    }

    var playing by remember { mutableStateOf<String?>(null) }
    var panel by remember { mutableStateOf<SidePanel?>(SidePanel.LIVE) }
    // A card and a schedule entry open the same Wiedergabe page; its picture starts the station.
    val playEntry = { id: String ->
        when (data.selection(id)?.route) {
            is PlaybackRoute.NativeHls, is PlaybackRoute.PublishedPlayer -> {
                feedback = null
                scheduleOpen = false
                if (playing == null) panel = SidePanel.LIVE
                playing = id
            }
            else -> feedback = "Für diese Kachel ist kein Player verfügbar."
        }
    }
    val board = remember(data, now, filter) { data.tvHome(now, filter) }
    val current = playing
    var shown by remember { mutableStateOf<PlaybackView?>(null) }
    // The last page stays if a plan refresh drops the entry while it plays.
    val view = current?.let { id -> remember(data, now, id) { data.playbackView(id, now) }?.also { shown = it } ?: shown }
    if (current != null && view != null) {
        DisposableEffect(Unit) { onDispose { releaseChat() } }
        val selection = remember(data, current) { data.selection(current) }
        var videoProblem by remember(current) { mutableStateOf<String?>(null) }
        // The page's send button follows what the browser reports for the open stream (AirPlay or Cast, and whether
        // it plays on the receiver). Only direct HLS streams have one; the stations' web players publish no address.
        var sendKind by remember { mutableStateOf("") }
        var sending by remember { mutableStateOf(false) }
        DisposableEffect(Unit) {
            watchSend { kind, active -> sendKind = kind; sending = active }
            onDispose { watchSend { _, _ -> } }
        }
        PlatformPlaybackPage(
            family = PlatformFamily.WEB,
            view = view,
            status = feedback ?: board.message ?: board.updatedLabel,
            panel = panel,
            onPanel = { panel = it },
            onBack = { playing = null; feedback = null },
            onSection = { if (it == AppSection.SCHEDULE) { playing = null; scheduleOpen = true; feedback = null } },
            onSelect = playEntry,
            video = { modifier ->
                when (val route = selection?.route) {
                    is PlaybackRoute.NativeHls -> when {
                        videoProblem != null -> PlaybackPlaceholder(
                            view.current, modifier, videoProblem, "Erneut versuchen", { videoProblem = null },
                        )
                        else -> key(current, route.url) {
                            // FigCraft "Videofläche": 6 px corners on wide pages (from 720 px), none on the phone page.
                            val wide = LocalWindowInfo.current.containerSize.width / LocalDensity.current.density >= 720f
                            DomArea("stage", if (wide) 6.dp else 0.dp, modifier) {
                                showVideo(HlsPlayer, route.url, selection.title) { problem -> videoProblem = problem }
                            }
                        }
                    }
                    is PlaybackRoute.PublishedPlayer -> when {
                        videoProblem != null -> PlaybackPlaceholder(
                            view.current, modifier, videoProblem, "Erneut versuchen", { videoProblem = null },
                        )
                        else -> key(current, route.sender) {
                            val wide = LocalWindowInfo.current.containerSize.width / LocalDensity.current.density >= 720f
                            DomArea("stage", if (wide) 6.dp else 0.dp, modifier) {
                                showPublishedPlayer(route.sender) { problem -> videoProblem = problem }
                            }
                        }
                    }
                    else -> PlaybackPlaceholder(
                        view.current, modifier, "Für diesen Sender ist kein Stream für den Web-Player verfügbar.",
                    )
                }
            },
            chat = { modifier -> DomArea("chat", 8.dp, modifier, ::showChat) },
            send = if (selection?.route is PlaybackRoute.NativeHls && videoProblem == null && sendKind.isNotEmpty()) {
                { modifier ->
                    val target = if (sendKind == "airplay") SendTarget.AIRPLAY else SendTarget.CAST
                    SendButton(target, sending, ::showSendPicker, modifier)
                }
            } else null,
        )
        return@ComposeViewport
    }
    PlatformScaffold(
        family = PlatformFamily.WEB,
        section = if (scheduleOpen) AppSection.SCHEDULE else AppSection.PROGRAMME,
        status = feedback ?: board.message ?: board.updatedLabel,
        onSection = { scheduleOpen = it == AppSection.SCHEDULE; feedback = null },
        onChat = { openOfficial(CHAT_PAGE) },
    ) { metrics ->
        if (scheduleOpen) {
            val plan = remember(data, now) { data.scheduleBoard(now) }
            PlatformScheduleScreen(plan, metrics, onPlay = playEntry)
        } else {
            PlatformHomeScreen(
                state = board,
                metrics = metrics,
                onFilterSelected = { filter = it; feedback = null },
                onCardSelected = playEntry,
            )
        }
    }
}
