package app.edelssport.preview

import android.annotation.SuppressLint
import android.graphics.Color
import android.app.UiModeManager
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.edelssport.SiteFilters
import app.edelssport.preview.data.OpenLigaDb
import app.edelssport.preview.data.ScheduleProvider
import app.edelssport.preview.data.ScheduleStore
import app.edelssport.preview.playback.BrowserPlayer
import app.edelssport.preview.playback.PlaybackController
import app.edelssport.shared.data.PlanAttemptDeadline
import app.edelssport.shared.data.PlanRefreshInterval
import app.edelssport.shared.data.ProgrammeState
import app.edelssport.shared.data.planRetryDelay
import app.edelssport.shared.data.record
import app.edelssport.shared.playback.PlaybackError
import app.edelssport.shared.playback.PlaybackRoute
import app.edelssport.shared.playback.PlaybackSelection
import app.edelssport.shared.playback.PlaybackState
import app.edelssport.shared.playback.selection
import app.edelssport.shared.ui.BundledImage
import app.edelssport.shared.ui.CHAT_FOCUS_ID
import app.edelssport.shared.ui.SCHEDULE_FOCUS_ID
import app.edelssport.shared.ui.AppSection
import app.edelssport.shared.ui.PlatformFamily
import app.edelssport.shared.ui.PlatformHomeScreen
import app.edelssport.shared.ui.PlatformScaffold
import app.edelssport.shared.ui.TvHomeScreen
import app.edelssport.shared.ui.tvHome
import java.util.concurrent.Executors
import kotlin.time.Clock

class PreviewActivity : ComponentActivity() {
    private lateinit var screen: FrameLayout
    private lateinit var home: ComposeView
    private lateinit var panel: FrameLayout
    private lateinit var store: ScheduleStore
    private lateinit var sports: OpenLigaDb
    private val filters by lazy { SiteFilters(assets) }
    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newFixedThreadPool(2)
    // Schedule attempts get threads of their own: a name lookup that never answers (seen on an emulator whose host
    // changed networks) must neither block the next attempt nor queue behind the sports results on [worker].
    private val planWorker = Executors.newCachedThreadPool { task -> Thread(task, "Sendeplan").apply { isDaemon = true } }
    private var planFailures = 0
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    /** Ends an attempt that is still running at the deadline, wherever it hangs, so later attempts can start. */
    private val planWatchdog = Runnable {
        if (!refreshing) return@Runnable
        Log.w(TAG, "Sendeplanabruf: Zeitlimit von ${PlanAttemptDeadline.inWholeSeconds} s überschritten")
        abandonSchedule()
        completePlan(null)
    }
    private var playback: PlaybackController? = null
    private var browser: BrowserPlayer? = null
    private var playbackPanel: FrameLayout? = null
    /** The schedule entry the open player was started from; Back returns there. */
    private var scheduleEntry: String? = null
    private var schedule: ScheduleProvider? = null
    private var data by mutableStateOf(ProgrammeState())
    private var now by mutableStateOf(Clock.System.now())
    private var filter by mutableStateOf("FOOTBALL")
    private var focus by mutableStateOf<String?>(null)
    private var restoreToken by mutableStateOf(0)
    private var overlay = Overlay.NONE
    private var generation = 0
    private var refreshing = false
    private var sportsLoading = false
    private var nextPlanAttemptAt = 0L
    private var lastSports: Long? = null
    private var started = false
    private var isTv = false
    @Volatile private var homeVisible = false

    private enum class Overlay { NONE, PLAYBACK, SCHEDULE, CHAT }

    private val tick = object : Runnable {
        override fun run() {
            if (!started || (overlay != Overlay.NONE && overlay != Overlay.SCHEDULE)) return
            now = Clock.System.now()
            refreshSchedule()
            refreshResults()
            handler.postDelayed(this, 15_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isTv = getSystemService(UiModeManager::class.java).currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        // Building the ad/tracker rules takes seconds on a Fire TV stick; do it before a player needs them.
        worker.execute { runCatching { filters } }
        store = ScheduleStore(this)
        sports = OpenLigaDb(this)
        data = ProgrammeState(
            programme = store.read(),
            senders = store.readSenders(),
            senderDirectoryCheckedAt = store.readSenderDirectoryTime(),
            seen = store.readSeen(),
        )
        data.programme?.let { cached ->
            val age = now.toEpochMilliseconds() - cached.savedAt.toEpochMilliseconds()
            if (age in 0 until PlanRefreshInterval.inWholeMilliseconds) {
                nextPlanAttemptAt = SystemClock.elapsedRealtime() + PlanRefreshInterval.inWholeMilliseconds - age
            }
        }
        screen = FrameLayout(this).apply { setBackgroundColor(PREVIEW_BACKGROUND) }
        home = ComposeView(this).apply {
            setContent {
                val board = remember(data, now, filter) { data.tvHome(now, filter) }
                if (!isTv) {
                    // FigCraft "Android · Startseite": navigation bar on phones, rail from 600 dp.
                    PlatformScaffold(
                        PlatformFamily.ANDROID, AppSection.PROGRAMME, board.message ?: board.updatedLabel,
                        onSection = { if (it == AppSection.SCHEDULE) openSchedule() }, onChat = ::openChat,
                    ) { metrics ->
                        PlatformHomeScreen(board, metrics, { filter = it }, ::openCard, onRetry = ::retrySchedule)
                    }
                    return@setContent
                }
                // Give the D-pad a starting point: the first card, once the programme has loaded.
                val firstCard = board.rows.firstOrNull { it.id != "stations" && it.cards.isNotEmpty() }?.cards?.first()?.id
                var startFocused by remember { mutableStateOf(false) }
                LaunchedEffect(firstCard) {
                    if (!startFocused && firstCard != null && this@PreviewActivity.overlay == Overlay.NONE) {
                        startFocused = true
                        focus = firstCard
                        restoreToken++
                    }
                }
                TvHomeScreen(
                    board.copy(focusedCardId = focus, restoreFocusToken = restoreToken),
                    onFilterSelected = { filter = it },
                    onCardSelected = ::openCard,
                    onCardFocused = { if (focus == it) focus = null },
                    // Competition plates, station logos and club crests all come from the shared catalogue.
                    artwork = { key: String, modifier: Modifier -> BundledImage(key, modifier) },
                    onSchedule = { openSchedule() },
                    onChat = ::openChat,
                    onRetry = ::retrySchedule,
                )
            }
        }
        screen.addView(home, FrameLayout.LayoutParams(-1, -1))
        panel = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(PREVIEW_BACKGROUND)
        }
        screen.addView(panel, FrameLayout.LayoutParams(-1, -1))
        if (!isTv) {
            ViewCompat.setOnApplyWindowInsetsListener(screen) { view, insets ->
                val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
                WindowInsetsCompat.CONSUMED
            }
        }
        setContentView(screen)
        if (isTv) enterImmersiveMode()
        onBackPressedDispatcher.addCallback(this) {
            if (overlay == Overlay.PLAYBACK) {
                if (browser?.handleBack() != true) closePlayback()
                return@addCallback
            }
            if (overlay != Overlay.NONE) closePanel() else finish()
        }
    }

    /**
     * Hardware keyboards and gamepads: Esc, B and (outside the chat) Backspace behave like Back, so a player or
     * panel can be left without a remote. The home screen keeps its own Back handling.
     *
     * RestrictedApi is a false positive here: this overrides the public Activity.dispatchKeyEvent, which lint
     * attributes to the library-internal override in androidx.core's ComponentActivity.
     */
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        val back = when (event.keyCode) {
            android.view.KeyEvent.KEYCODE_ESCAPE, android.view.KeyEvent.KEYCODE_BUTTON_B -> true
            android.view.KeyEvent.KEYCODE_DEL -> overlay == Overlay.PLAYBACK || overlay == Overlay.SCHEDULE
            else -> false
        }
        if (back && overlay != Overlay.NONE) {
            if (event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                onBackPressedDispatcher.onBackPressed()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun refreshSchedule() {
        val elapsed = SystemClock.elapsedRealtime()
        if (refreshing || elapsed < nextPlanAttemptAt) return
        refreshing = true
        Log.i(TAG, if (planFailures == 0) "Sendeplanabruf gestartet" else "Sendeplanabruf gestartet (Versuch ${planFailures + 1})")
        val request = ++generation
        handler.removeCallbacks(planWatchdog)
        handler.postDelayed(planWatchdog, PlanAttemptDeadline.inWholeMilliseconds)
        planWorker.execute {
            val result = runCatching { ScheduleProvider.discover() }
            val protection = if (result.getOrNull()?.embed != null) runCatching { filters }.getOrNull() else null
            runOnUiThread {
                if (request != generation || isDestroyed) return@runOnUiThread
                val source = result.getOrNull()
                source?.senders?.takeIf(List<String>::isNotEmpty)?.let {
                    val checkedAt = Clock.System.now()
                    store.storeSenders(it, checkedAt)
                    data = data.copy(senders = it, senderDirectoryCheckedAt = checkedAt)
                }
                val embed = source?.embed
                if (embed == null || protection == null) {
                    Log.w(TAG, when {
                        source == null -> "Sendeplan-Verzeichnis nicht erreichbar: ${result.exceptionOrNull()?.javaClass?.simpleName}"
                        embed == null -> "Sendeplan-Verzeichnis ohne Planeinbettung"
                        else -> "Inhaltsfilter für den Planleser nicht verfügbar"
                    })
                    completePlan(null)
                    return@runOnUiThread
                }
                val reader = ScheduleProvider(screen, protection).also { schedule = it }
                runCatching { reader.read(embed, ::completePlan) }.onFailure {
                    Log.w(TAG, "Sendeplan-WebView: ${it.javaClass.simpleName}")
                    reader.close()
                    completePlan(null)
                }
            }
        }
    }

    private fun retrySchedule() {
        nextPlanAttemptAt = 0L
        data = data.copy(refreshFailed = false)
        refreshSchedule()
    }

    private fun completePlan(rows: List<List<String>>?) {
        handler.removeCallbacks(planWatchdog)
        schedule = null
        refreshing = false
        now = Clock.System.now()
        val previous = data.programme
        val programme = rows?.let { store.replace(it, previous, now) }
        if (programme != null && programme.rows != previous?.rows) lastSports = null
        // Remember what the plan listed, so the station row follows the last 28 days, not just today.
        val seen = data.seen.record(programme ?: previous, now)
        if (seen != data.seen) store.storeSeen(seen)
        data = data.copy(programme = programme ?: previous, refreshFailed = programme == null, seen = seen)
        // After a failure try again soon (30 s, 1 min, 2 min), after a success in the regular interval.
        planFailures = if (programme == null) planFailures + 1 else 0
        val wait = planRetryDelay(planFailures)
        nextPlanAttemptAt = SystemClock.elapsedRealtime() + wait.inWholeMilliseconds
        Log.i(TAG, if (programme == null) "Sendeplan nicht aktualisiert, nächster Versuch in ${wait.inWholeSeconds} s"
            else "Sendeplan validiert: ${programme.events.size} Sendungen")
        refreshResults()
    }

    private fun refreshResults() {
        val snapshot = data.programme ?: return
        val elapsed = SystemClock.elapsedRealtime()
        if (!homeVisible || sportsLoading || lastSports?.let { elapsed - it < 120_000 } == true) return
        sportsLoading = true
        lastSports = elapsed
        worker.execute {
            val result = runCatching { sports.enrich(snapshot.events, Clock.System.now()) { homeVisible } }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                sportsLoading = false
                if (data.programme?.rows == snapshot.rows) {
                    result.onSuccess { data = data.copy(matches = it) }
                        .onFailure { Log.w(TAG, "Sportdaten: ${it.javaClass.simpleName}") }
                } else refreshResults()
            }
        }
    }

    /** Drops the running attempt; a late answer from its thread or plan page is ignored. */
    private fun abandonSchedule() {
        generation++
        handler.removeCallbacks(planWatchdog)
        schedule?.close()
        schedule = null
    }

    /**
     * A player, the chat or leaving the app interrupts a running attempt. That is no failure: the attempt is made
     * again as soon as the home screen is back, instead of waiting for the next interval.
     */
    private fun cancelSchedule() {
        if (!refreshing) return
        abandonSchedule()
        refreshing = false
        nextPlanAttemptAt = 0L
        Log.i(TAG, "Sendeplanabruf unterbrochen, wird nachgeholt")
    }

    /**
     * Back online after failed attempts: try now rather than at the next retry step. "Online" is a new default
     * network (Wi-Fi back after standby) or the app's network being unblocked again (data saver, firewall).
     */
    private fun watchNetwork() {
        if (networkCallback != null) return
        val manager = getSystemService(ConnectivityManager::class.java) ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = retryOnNetwork()

            override fun onBlockedStatusChanged(network: Network, blocked: Boolean) {
                if (!blocked) retryOnNetwork()
            }
        }
        runCatching { manager.registerDefaultNetworkCallback(callback) }
            .onSuccess { networkCallback = callback }
            .onFailure { Log.w(TAG, "Netzwerkbeobachtung nicht verfügbar: ${it.javaClass.simpleName}") }
    }

    private fun retryOnNetwork() {
        handler.post {
            if (!started || planFailures == 0 || refreshing) return@post
            if (overlay != Overlay.NONE && overlay != Overlay.SCHEDULE) return@post
            Log.i(TAG, "Netzwerk verfügbar, Sendeplan wird erneut abgerufen")
            nextPlanAttemptAt = 0L
            refreshSchedule()
        }
    }

    private fun unwatchNetwork() {
        val callback = networkCallback ?: return
        networkCallback = null
        runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(callback) }
    }

    private fun showPanel(kind: Overlay) {
        overlay = kind
        homeVisible = false
        if (kind != Overlay.SCHEDULE) {
            handler.removeCallbacks(tick)
            cancelSchedule()
        }
        home.visibility = View.INVISIBLE
        panel.visibility = View.VISIBLE
    }

    private fun openCard(id: String) {
        val selection = data.selection(id) ?: return
        focus = id
        openPlayback(selection)
    }

    private fun openPlayback(selection: PlaybackSelection) {
        val route = selection.route
        showPanel(Overlay.PLAYBACK)
        val surface = FrameLayout(this).also { playbackPanel = it }
        panel.addView(surface, FrameLayout.LayoutParams(-1, -1))
        val spinner = ProgressBar(this).apply { isIndeterminate = true }
        val status = TextView(this).apply {
            textSize = 19f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(px(24), px(14), px(24), px(14))
        }
        val retry = Button(this).apply { text = "Erneut versuchen" }
        val back = Button(this).apply {
            text = "Zurück"
            setOnClickListener { closePlayback() }
        }
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(retry)
            addView(back)
        }
        val message = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(PREVIEW_BACKGROUND)
            addView(spinner, LinearLayout.LayoutParams(px(48), px(48)))
            addView(status)
            addView(actions)
        }
        val playerContainer = FrameLayout(this)
        surface.addView(playerContainer, FrameLayout.LayoutParams(-1, -1))
        surface.addView(message, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        if (!isTv) {
            val close = Button(this).apply {
                text = "Zurück"
                setOnClickListener { closePlayback() }
            }
            surface.addView(close, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END))
        }
        var requestedAt = SystemClock.elapsedRealtime()
        fun updatePlayer(state: PlaybackState) {
            Log.i(TAG, "Player: ${state.javaClass.simpleName}")
            val failed = state is PlaybackState.Failed
            val text = when (state) {
                PlaybackState.Idle, PlaybackState.Paused, PlaybackState.Ready, PlaybackState.Playing, PlaybackState.Ended -> null
                PlaybackState.Loading -> "${selection.title} wird geöffnet …"
                PlaybackState.Buffering -> "Wiedergabe wird gepuffert …"
                is PlaybackState.Failed -> playerError(state.error)
            }
            message.visibility = if (text == null) View.GONE else View.VISIBLE
            // Keep the picture visible while only buffering; hide it behind errors and the first load.
            message.setBackgroundColor(if (state == PlaybackState.Buffering) 0x66000000 else PREVIEW_BACKGROUND)
            playerContainer.visibility = if (failed) View.INVISIBLE else View.VISIBLE
            spinner.visibility = if (failed) View.GONE else View.VISIBLE
            status.text = text
            actions.visibility = if (failed && (isTv || route !is PlaybackRoute.Unavailable)) View.VISIBLE else View.GONE
            retry.visibility = if (failed && (state as PlaybackState.Failed).error != PlaybackError.Unavailable) View.VISIBLE else View.GONE
            if (isTv && failed) (if (retry.visibility == View.VISIBLE) retry else back).requestFocus()
        }
        val page = when (route) {
            is PlaybackRoute.PublishedPlayer -> BrowserPlayer.Page.Sender(route.sender)
            is PlaybackRoute.Browser -> BrowserPlayer.Page.Link(route.url)
            else -> null
        }
        fun open() {
            requestedAt = SystemClock.elapsedRealtime()
            if (page != null) {
                updatePlayer(PlaybackState.Loading)
                worker.execute {
                    val protection = runCatching { filters }.getOrNull()
                    runOnUiThread {
                        if (isDestroyed || playbackPanel !== surface) return@runOnUiThread
                        browser?.release()
                        playerContainer.removeAllViews()
                        val view = protection?.let {
                            runCatching { BrowserPlayer(this, page, it, onState = ::updatePlayer) }.getOrNull()
                        }
                        if (view == null) {
                            updatePlayer(PlaybackState.Failed(PlaybackError.Browser))
                        } else {
                            browser = view
                            playerContainer.addView(view, FrameLayout.LayoutParams(-1, -1))
                            if (page is BrowserPlayer.Page.Sender) Log.i(TAG, "Originalplayer geöffnet: ${page.name}")
                        }
                    }
                }
            } else {
                playback?.release()
                playback = PlaybackController(playerContainer, onFirstFrame = {
                    Log.i(TAG, "Player: erstes Bild nach ${SystemClock.elapsedRealtime() - requestedAt} ms")
                }, onState = ::updatePlayer).also { it.start(route) }
            }
        }
        retry.setOnClickListener {
            Log.i(TAG, "Player: Wiederholung")
            open()
        }
        open()
    }

    /** Back from a player: to the schedule entry it was started from, else home. */
    private fun closePlayback() {
        val entry = scheduleEntry ?: return closePanel()
        releasePanel()
        openSchedule(entry)
    }

    private fun openSchedule(focusEventId: String? = null) {
        scheduleEntry = null
        focus = SCHEDULE_FOCUS_ID
        showPanel(Overlay.SCHEDULE)
        panel.addView(
            schedulePanel({ data }, { now }, isTv, ::closePanel, ::playFromSchedule, focusEventId, ::chatFromSchedule),
            FrameLayout.LayoutParams(-1, -1),
        )
        handler.removeCallbacks(tick)
        tick.run()
    }

    /** The Sendeplan's navigation bar opens the chat in place of the plan. */
    private fun chatFromSchedule() {
        // Leave the tap that asked for it before the schedule's view is taken down.
        handler.post {
            if (overlay != Overlay.SCHEDULE || isDestroyed) return@post
            releasePanel()
            openChat()
        }
    }

    /** A schedule entry starts the station behind it, like the matching home card would. */
    private fun playFromSchedule(id: String) {
        val selection = data.selection(id) ?: return
        // Leave the click that asked for it before the schedule's view is taken down.
        handler.post {
            if (overlay != Overlay.SCHEDULE || isDestroyed) return@post
            panel.removeAllViews()
            scheduleEntry = id
            openPlayback(selection)
        }
    }

    private var chat: PreviewChat? = null

    private fun openChat() {
        focus = CHAT_FOCUS_ID
        showPanel(Overlay.CHAT)
        val loading = Button(this).apply {
            text = "Sportchat wird geladen … · Zurück"
            setOnClickListener { closePanel() }
        }
        panel.addView(loading, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        loading.requestFocus()
        worker.execute {
            val protection = runCatching { filters }.getOrNull()
            runOnUiThread {
                if (overlay != Overlay.CHAT || loading.parent !== panel || isDestroyed) return@runOnUiThread
                val view = protection?.let { runCatching { PreviewChat(this, it, ::closePanel) }.getOrNull() }
                if (view == null) {
                    loading.text = "Sportchat derzeit nicht verfügbar · Zurück"
                } else {
                    chat = view
                    panel.removeView(loading)
                    panel.addView(view, FrameLayout.LayoutParams(-1, -1))
                    if (!started) view.pause()
                }
            }
        }
    }

    private fun closePanel() {
        scheduleEntry = null
        releasePanel()
        panel.visibility = View.GONE
        overlay = Overlay.NONE
        home.visibility = View.VISIBLE
        homeVisible = started
        restoreToken++
        handler.removeCallbacks(tick)
        tick.run()
    }

    private fun releasePanel() {
        releasePlayback()
        chat?.release()
        chat = null
        panel.removeAllViews()
    }

    private fun releasePlayback() {
        playback?.release()
        playback = null
        browser?.release()
        browser = null
        playbackPanel?.let(panel::removeView)
        playbackPanel = null
    }

    override fun onStart() {
        super.onStart()
        started = true
        homeVisible = overlay == Overlay.NONE
        chat?.resume()
        browser?.resumeContent()
        tick.run()
        watchNetwork()
    }

    override fun onStop() {
        started = false
        homeVisible = false
        handler.removeCallbacks(tick)
        unwatchNetwork()
        cancelSchedule()
        // Release media, decoder and browser surfaces before another app can take over.
        if (overlay == Overlay.PLAYBACK) closePlayback()
        chat?.pause()
        browser?.pauseContent()
        super.onStop()
    }

    override fun onDestroy() {
        cancelSchedule()
        handler.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        planWorker.shutdownNow()
        releasePanel()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (isTv && hasFocus) enterImmersiveMode()
    }

    @Suppress("DEPRECATION")
    private fun enterImmersiveMode() {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.apply {
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        }
    }

    private fun px(dp: Int) = (dp * resources.displayMetrics.density + 0.5f).toInt()

    private companion object {
        const val TAG = "EdelsSportPreview"
    }
}

internal const val PREVIEW_BACKGROUND = 0xFF090909.toInt()

private fun playerError(error: PlaybackError): String = when (error) {
    PlaybackError.Unavailable -> "Für diese Sendung ist kein Sender zugeordnet."
    PlaybackError.Unauthorized, PlaybackError.Forbidden, PlaybackError.GeoRestricted -> "Der Sender hat den Zugriff abgelehnt."
    PlaybackError.Network -> "Der Sender ist derzeit nicht erreichbar."
    PlaybackError.Timeout -> "Zeitlimit beim Laden des Senders erreicht."
    PlaybackError.Unsupported -> "Das Format kann auf diesem Gerät nicht abgespielt werden."
    PlaybackError.Browser, PlaybackError.Unknown -> "Die Wiedergabe konnte nicht gestartet werden."
}
