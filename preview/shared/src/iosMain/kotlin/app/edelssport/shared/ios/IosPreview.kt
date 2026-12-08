package app.edelssport.shared.ios

import androidx.compose.runtime.*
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
import app.edelssport.shared.ui.PlatformScaffold
import app.edelssport.shared.ui.PlatformScheduleScreen
import app.edelssport.shared.ui.scheduleBoard
import app.edelssport.shared.ui.tvHome
import app.edelssport.shared.updatedProgramme
import kotlinx.coroutines.delay
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController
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

    fun controller(
        onNativePlayer: (String, String) -> Unit,
        onBrowserPlayer: (String) -> Unit,
        onChat: () -> Unit,
    ): UIViewController = ComposeUIViewController {
        var now by remember { mutableStateOf(Clock.System.now()) }
        var filter by remember { mutableStateOf("FOOTBALL") }
        var planOpen by remember { mutableStateOf(false) }
        var actionError by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(15_000)
                now = Clock.System.now()
            }
        }
        // A home card and a Sendeplan entry start their station the same way.
        val play = { id: String ->
            val selection = data.selection(id)
            when (val route = selection?.route) {
                is PlaybackRoute.NativeHls -> onNativePlayer(route.url, selection.title)
                is PlaybackRoute.PublishedPlayer -> onBrowserPlayer(route.sender)
                else -> actionError = "Für diese Kachel ist kein Player verfügbar."
            }
        }
        val board = remember(data, now, filter) { data.tvHome(now, filter) }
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
