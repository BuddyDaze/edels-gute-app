package app.edelssport.desktop

import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.*
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.edelssport.shared.data.PlanRefreshInterval
import app.edelssport.shared.data.ProgrammeState
import app.edelssport.shared.data.planRetryDelay
import app.edelssport.shared.data.record
import app.edelssport.shared.playback.PlaybackRoute
import app.edelssport.shared.playback.selection
import app.edelssport.shared.ui.AppSection
import app.edelssport.shared.ui.MacNav
import app.edelssport.shared.ui.MacPage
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val store = ScheduleStore()
/**
 * Longest a macOS attempt may take: the directory request (30 s) and the plan reader (40 s) with some room. Past it the
 * attempt is interrupted and counts as failed, so a lookup that never answers cannot stop the refresh loop.
 */
private val desktopAttemptDeadline = 90.seconds

private suspend fun boundedRefresh(current: ProgrammeState): ProgrammeState =
    withTimeoutOrNull(desktopAttemptDeadline) { runInterruptible(Dispatchers.IO) { refresh(current) } }
        ?: current.copy(refreshFailed = true)

private fun initialState(): ProgrammeState {
    val stored = store.read() ?: return ProgrammeState()
    return ProgrammeState(
        programme = store.programme(stored),
        senders = stored.senders,
        senderDirectoryCheckedAt = stored.sendersCheckedAt.takeIf { it > 0 }?.let(Instant::fromEpochMilliseconds),
        seen = stored.seen,
    )
}

private fun refresh(current: ProgrammeState): ProgrammeState {
    val source = runCatching { discover() }.getOrNull()
    val senders = source?.senders?.takeIf { it.isNotEmpty() }
    val checkedAt = if (senders != null) Clock.System.now() else current.senderDirectoryCheckedAt
    val rows = source?.embed?.let { runCatching { ScheduleReader.read(it) }.getOrNull() }
    val previous = current.programme
    val programme = rows?.let { updatedProgramme(it, previous, Clock.System.now()) }
    val next = current.copy(
        programme = programme ?: previous,
        refreshFailed = programme == null,
        senders = senders ?: current.senders,
        senderDirectoryCheckedAt = checkedAt,
        // The station row follows what the plan listed over the last 28 days.
        seen = current.seen.record(programme ?: previous, Clock.System.now()),
    )
    if (programme != null || senders != null || next.seen != current.seen) {
        val retained = next.programme
        runCatching {
            store.write(ScheduleStore.Stored(
                retained?.rows.orEmpty(), retained?.savedAt?.toEpochMilliseconds() ?: 0,
                retained?.observedAt?.toEpochMilliseconds() ?: 0, next.senders,
                checkedAt?.toEpochMilliseconds() ?: 0, next.seen,
            ))
        }
    }
    return next
}

private class Keys {
    var scheduleOpen by mutableStateOf(false)
    /** The chat over the home page's content area. */
    var chatOpen by mutableStateOf(false)
    var refresh by mutableIntStateOf(0)
    /** The card or Sendeplan entry whose Wiedergabe page is open. */
    var playing by mutableStateOf<String?>(null)
    var panel by mutableStateOf<SidePanel?>(SidePanel.CHAT)
}

fun main() = application {
    // One native process for the picture, one for the chat page beside it (or over the content area on the home page).
    val host = remember { AppleHost() }
    val chatHost = remember { AppleHost() }
    val keys = remember { Keys() }
    DisposableEffect(host, chatHost) { onDispose { host.close(); chatHost.close() } }
    Window(
        onCloseRequest = ::exitApplication,
        title = "Edels Gute App",
        state = rememberWindowState(size = DpSize(1280.dp, 720.dp)),
        onPreviewKeyEvent = { event ->
            when {
                event.type != KeyEventType.KeyDown -> false
                event.key == Key.Escape && keys.playing != null -> { keys.playing = null; true }
                event.key == Key.Escape && (keys.chatOpen || keys.scheduleOpen) -> { keys.chatOpen = false; keys.scheduleOpen = false; true }
                event.key == Key.R && event.isMetaPressed -> { keys.refresh++; true }
                event.key == Key.W && event.isMetaPressed -> { exitApplication(); true }
                else -> false
            }
        },
    ) {
        // FigCraft "macOS · Titelleiste": the app's own 52 pt bar runs under the window buttons, without a title.
        remember(window) {
            window.rootPane.putClientProperty("apple.awt.fullWindowContent", true)
            window.rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
            window.rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
        }
        DisposableEffect(window) {
            // A player closed with Esc or ⌘W ends its Wiedergabe page; a closed chat hides the sidebar (or, on the
            // home page, simply goes). Both come back on the process's exit thread.
            host.onClosed = {
                java.awt.EventQueue.invokeLater {
                    keys.playing = null
                    window.toFront()
                    window.requestFocus()
                }
            }
            chatHost.onClosed = {
                java.awt.EventQueue.invokeLater {
                    // Esc in the chat leads home from the chat page and from a broadcast alike.
                    keys.playing = null
                    keys.chatOpen = false
                    window.toFront()
                    window.requestFocus()
                }
            }
            val listener = object : java.awt.event.ComponentAdapter() {
                override fun componentMoved(e: java.awt.event.ComponentEvent) { host.reposition(); chatHost.reposition() }
                override fun componentResized(e: java.awt.event.ComponentEvent) { host.reposition(); chatHost.reposition() }
            }
            window.addComponentListener(listener)
            onDispose { window.removeComponentListener(listener) }
        }
        var data by remember { mutableStateOf(initialState()) }
        var now by remember { mutableStateOf(Clock.System.now()) }
        var filter by remember { mutableStateOf("FOOTBALL") }
        var actionError by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(Unit) {
            var nextAttemptAt = data.programme?.savedAt?.plus(PlanRefreshInterval) ?: now
            if (nextAttemptAt > now + PlanRefreshInterval) nextAttemptAt = now
            var failures = 0
            while (true) {
                if (now >= nextAttemptAt) {
                    data = boundedRefresh(data)
                    now = Clock.System.now()
                    // After a failure try again soon (30 s, 1 min, 2 min), after a success in the regular interval.
                    failures = if (data.refreshFailed) failures + 1 else 0
                    nextAttemptAt = now + planRetryDelay(failures)
                }
                delay(15_000)
                now = Clock.System.now()
            }
        }
        LaunchedEffect(keys.refresh) {
            if (keys.refresh > 0) {
                data = boundedRefresh(data.copy(refreshFailed = false))
                now = Clock.System.now()
            }
        }
        // A home card and a schedule entry open the same Wiedergabe page; its picture starts the station.
        val play = { id: String ->
            when (data.selection(id)?.route) {
                is PlaybackRoute.NativeHls, is PlaybackRoute.PublishedPlayer -> {
                    chatHost.close()
                    actionError = null
                    keys.scheduleOpen = false
                    keys.chatOpen = false
                    keys.panel = SidePanel.CHAT
                    keys.playing = id
                }
                else -> actionError = "Für diese Kachel ist kein Player verfügbar."
            }
        }
        // The left navigation: every item leaves what is open and shows its page; Home is also what a broadcast belongs to.
        val navigate = { page: MacPage ->
            keys.playing = null
            keys.scheduleOpen = page == MacPage.SCHEDULE
            keys.chatOpen = page == MacPage.CHAT
            actionError = null
        }
        val page = when { keys.chatOpen -> MacPage.CHAT; keys.scheduleOpen -> MacPage.SCHEDULE; else -> MacPage.HOME }
        val board = remember(data, now, filter) { data.tvHome(now, filter) }
        val playing = keys.playing
        var shown by remember { mutableStateOf<PlaybackView?>(null) }
        // The last page stays if a plan refresh drops the entry while it plays.
        val view = playing?.let { id -> remember(data, now, id) { data.playbackView(id, now) }?.also { shown = it } ?: shown }
        if (playing != null && view != null) {
            val selection = remember(data, playing) { data.selection(playing) }
            var chatProblem by remember(playing) { mutableStateOf<String?>(null) }
            PlatformPlaybackPage(
                family = PlatformFamily.MAC,
                view = view,
                status = actionError ?: board.message ?: board.updatedLabel,
                panel = keys.panel,
                onPanel = { keys.panel = it },
                onBack = { keys.playing = null },
                onSection = {},
                mac = MacNav(page, navigate),
                onSelect = play,
                titleBarInset = 76.dp,
                dragArea = { bar -> WindowDraggableArea { bar() } },
                video = { modifier ->
                    NativeArea(window, host, playing, modifier, onError = {
                        actionError = "Wiedergabe derzeit nicht verfügbar."
                        keys.playing = null
                    }) {
                        // FigCraft "Videofläche": 6 pt corners. The station's own player page brings its controls.
                        when (val route = selection?.route) {
                            is PlaybackRoute.NativeHls -> open("native", selection.title, url = route.url, radius = 6.0)
                            is PlaybackRoute.PublishedPlayer -> open("browser", selection.title, sender = route.sender, radius = 6.0)
                            else -> error("Für diese Kachel ist kein Player verfügbar.")
                        }
                    }
                },
                chat = { modifier ->
                    if (chatProblem != null) PlaybackPlaceholder(null, modifier, chatProblem)
                    else NativeArea(window, chatHost, "chat", modifier, onError = { chatProblem = "Sportchat derzeit nicht verfügbar." }) {
                        open("chat", "Sportchat", radius = 8.0)
                    }
                },
                // AirPlay for the system player's HLS stream; the stations' web players publish no stream address.
                send = if (selection?.route is PlaybackRoute.NativeHls) { modifier -> AirPlaySlot(window, host, modifier) } else null,
            )
            return@Window
        }
        var homeChatProblem by remember(keys.chatOpen) { mutableStateOf<String?>(null) }
        PlatformScaffold(
            family = PlatformFamily.MAC,
            section = AppSection.PROGRAMME,
            status = actionError ?: board.message ?: board.updatedLabel,
            onSection = {},
            onChat = null,
            mac = MacNav(page, navigate),
            // The window buttons take 20 pt margin and 64 pt; the mark follows 12 pt after them.
            titleBarInset = 76.dp,
            dragArea = { bar -> WindowDraggableArea { bar() } },
        ) { metrics ->
            if (keys.chatOpen) {
                // The chat covers the page beside the navigation.
                if (homeChatProblem != null) PlaybackPlaceholder(null, Modifier.fillMaxSize(), homeChatProblem)
                else NativeArea(window, chatHost, "chat", Modifier.fillMaxSize(), onError = { homeChatProblem = "Sportchat derzeit nicht verfügbar." }) {
                    open("chat", "Sportchat")
                }
            } else if (keys.scheduleOpen) {
                val plan = remember(data, now) { data.scheduleBoard(now) }
                PlatformScheduleScreen(plan, metrics, onPlay = play)
            } else {
                PlatformHomeScreen(
                    state = board,
                    metrics = metrics,
                    onFilterSelected = { filter = it; actionError = null },
                    onCardSelected = play,
                    onRetry = { keys.refresh++ },
                )
            }
        }
    }
}
