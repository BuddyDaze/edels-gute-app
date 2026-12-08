@file:OptIn(ExperimentalWasmJsInterop::class)

package app.edelssport.web

import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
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
import app.edelssport.shared.ui.PlatformScaffold
import app.edelssport.shared.ui.PlatformScheduleScreen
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

@JsFun("(url, title, official) => globalThis.edelsWeb.play(url, title, official)")
private external fun play(url: String, title: String, official: String)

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

    // A card and a schedule entry start their station the same way.
    val playEntry = { id: String ->
        val selection = data.selection(id)
        when (val route = selection?.route) {
            is PlaybackRoute.NativeHls -> {
                val site = if (route.url.contains("zdf-")) "https://www.zdf.de/live-tv" else "https://www.ardmediathek.de/live"
                play(route.url, selection.title, site)
            }
            is PlaybackRoute.PublishedPlayer -> openOfficial("https://edels-stube.eu/sport.html")
            else -> feedback = "Für diese Kachel ist kein Player verfügbar."
        }
    }
    val board = remember(data, now, filter) { data.tvHome(now, filter) }
    PlatformScaffold(
        family = PlatformFamily.WEB,
        section = if (scheduleOpen) AppSection.SCHEDULE else AppSection.PROGRAMME,
        status = feedback ?: board.message ?: board.updatedLabel,
        onSection = { scheduleOpen = it == AppSection.SCHEDULE; feedback = null },
        onChat = { openOfficial("https://stube-sport.chatango.com/") },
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
