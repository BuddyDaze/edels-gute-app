package app.edelssport.desktop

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
import app.edelssport.shared.ui.BundledImage
import app.edelssport.shared.ui.ScheduleScreen
import app.edelssport.shared.ui.TvHomeScreen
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
        title = "Edels Sport – DAZN",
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
        DisposableEffect(window) {
            host.frame = {
                val pane = window.contentPane
                if (pane.isShowing) pane.locationOnScreen.let { listOf(it.x, it.y, pane.width, pane.height) } else null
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
        if (keys.scheduleOpen) {
            ScheduleScreen(data, now, { keys.scheduleOpen = false }, onPlay = play)
        } else {
            val board = remember(data, now, filter) { data.tvHome(now, filter) }
            TvHomeScreen(
                state = board.copy(message = actionError ?: board.message),
                onFilterSelected = { filter = it; actionError = null },
                onCardSelected = play,
                onCardFocused = {},
                artwork = { key, modifier -> BundledImage(key, modifier) },
                onSchedule = { keys.scheduleOpen = true },
                onRetry = { keys.refresh++ },
                wrapRows = true,
                onChat = {
                    actionError = runCatching { host.open("chat", "Sportchat") }.exceptionOrNull()
                        ?.let { "Sportchat derzeit nicht verfügbar." }
                },
            )
        }
    }
}
