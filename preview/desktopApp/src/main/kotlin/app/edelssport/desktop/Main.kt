package app.edelssport.desktop

import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.runtime.*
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
import app.edelssport.shared.ui.PlatformFamily
import app.edelssport.shared.ui.PlatformHomeScreen
import app.edelssport.shared.ui.PlatformScaffold
import app.edelssport.shared.ui.PlatformScheduleScreen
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
    var refresh by mutableIntStateOf(0)
}

fun main() = application {
    val host = remember { AppleHost() }
    val keys = remember { Keys() }
    DisposableEffect(host) { onDispose { host.close() } }
    Window(
        onCloseRequest = ::exitApplication,
        title = "Edels Gute App",
        state = rememberWindowState(size = DpSize(1280.dp, 720.dp)),
        onPreviewKeyEvent = { event ->
            when {
                event.type != KeyEventType.KeyDown -> false
                event.key == Key.Escape && keys.scheduleOpen -> { keys.scheduleOpen = false; true }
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
            // Players open below the title bar, so its buttons and the Sendeplan chip stay in reach.
            host.frame = {
                val pane = window.contentPane
                if (pane.isShowing) pane.locationOnScreen.let {
                    listOf(it.x, it.y + TITLE_BAR, pane.width, (pane.height - TITLE_BAR).coerceAtLeast(0))
                } else null
            }
            host.onClosed = { window.toFront(); window.requestFocus() }
            val listener = object : java.awt.event.ComponentAdapter() {
                override fun componentMoved(e: java.awt.event.ComponentEvent) = host.reposition()
                override fun componentResized(e: java.awt.event.ComponentEvent) = host.reposition()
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
        // A home card and a schedule entry start their station the same way.
        val play = { id: String ->
            val selection = data.selection(id)
            actionError = runCatching {
                when (val route = selection?.route) {
                    is PlaybackRoute.NativeHls -> host.open("native", selection.title, url = route.url)
                    is PlaybackRoute.PublishedPlayer -> host.open("browser", selection.title, sender = route.sender)
                    else -> error("Für diese Kachel ist kein Player verfügbar.")
                }
            }.exceptionOrNull()?.let { "Wiedergabe derzeit nicht verfügbar." }
        }
        val board = remember(data, now, filter) { data.tvHome(now, filter) }
        PlatformScaffold(
            family = PlatformFamily.MAC,
            section = if (keys.scheduleOpen) AppSection.SCHEDULE else AppSection.PROGRAMME,
            status = actionError ?: board.message ?: board.updatedLabel,
            onSection = { keys.scheduleOpen = it == AppSection.SCHEDULE },
            onChat = {
                actionError = runCatching { host.open("chat", "Sportchat") }.exceptionOrNull()
                    ?.let { "Sportchat derzeit nicht verfügbar." }
            },
            // The window buttons take 20 pt margin and 64 pt; the mark follows 12 pt after them.
            titleBarInset = 76.dp,
            dragArea = { bar -> WindowDraggableArea { bar() } },
        ) { metrics ->
            if (keys.scheduleOpen) {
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

/** Height of the app's title bar in points (FigCraft 104 px @2x). */
private const val TITLE_BAR = 52
