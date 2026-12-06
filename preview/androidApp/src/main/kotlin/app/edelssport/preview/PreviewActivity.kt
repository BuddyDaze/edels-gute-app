package app.edelssport.preview

import android.annotation.SuppressLint
import android.graphics.Color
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
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.compose.foundation.Image
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import app.edelssport.OriginalPlayer
import app.edelssport.SiteFilters
import app.edelssport.preview.data.OpenLigaDb
import app.edelssport.preview.data.ScheduleProvider
import app.edelssport.preview.data.ScheduleStore
import app.edelssport.preview.playback.PlaybackController
import app.edelssport.shared.data.ProgrammeState
import app.edelssport.shared.playback.PlaybackError
import app.edelssport.shared.playback.PlaybackResolver
import app.edelssport.shared.playback.PlaybackRoute
import app.edelssport.shared.playback.PlaybackState
import app.edelssport.shared.ui.CHAT_FOCUS_ID
import app.edelssport.shared.ui.SCHEDULE_FOCUS_ID
import app.edelssport.shared.ui.TvHomeScreen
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
    private val playbackResolver = PlaybackResolver()
    private var playback: PlaybackController? = null
    private var originalPlayer: OriginalPlayer? = null
    private var schedule: ScheduleProvider? = null
    private var data by mutableStateOf(ProgrammeState())
    private var now by mutableStateOf(Clock.System.now())
    private var filter by mutableStateOf("all")
    private var focus by mutableStateOf<String?>(null)
    private var restoreToken by mutableStateOf(0)
    private var overlay = Overlay.NONE
    private var generation = 0
    private var refreshing = false
    private var sportsLoading = false
    private var lastPlan: Long? = null
    private var lastSports: Long? = null
    private var started = false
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
        store = ScheduleStore(this)
        sports = OpenLigaDb(this)
        data = ProgrammeState(
            programme = store.read(),
            senders = store.readSenders(),
            senderDirectoryCheckedAt = store.readSenderDirectoryTime(),
        )
        screen = FrameLayout(this).apply { setBackgroundColor(PREVIEW_BACKGROUND) }
        home = ComposeView(this).apply {
            setContent {
                val board = remember(data, now, filter) { data.tvHome(now, filter, null, 0) }
                TvHomeScreen(
                    board.copy(focusedCardId = focus, restoreFocusToken = restoreToken),
                    onFilterSelected = { filter = it },
                    onCardSelected = ::openCard,
                    onCardFocused = { if (focus == it) focus = null },
                    artwork = { key: String, modifier: Modifier ->
                        crestResource(key)?.let { Image(painterResource(it), null, modifier) }
                    },
                    onSchedule = ::openSchedule,
                    onChat = ::openChat,
                )
            }
        }
        screen.addView(home, FrameLayout.LayoutParams(-1, -1))
        panel = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(PREVIEW_BACKGROUND)
        }
        screen.addView(panel, FrameLayout.LayoutParams(-1, -1))
        setContentView(screen)
        enterImmersiveMode()
        onBackPressedDispatcher.addCallback(this) {
            if (overlay != Overlay.NONE) closePanel() else finish()
        }
    }

    private fun refreshSchedule() {
        val elapsed = SystemClock.elapsedRealtime()
        if (refreshing || lastPlan?.let { elapsed - it < 300_000 } == true) return
        refreshing = true
        lastPlan = elapsed
        val request = ++generation
        worker.execute {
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
                    Log.i(TAG, "Sendeplan-Verzeichnis oder Einbettung nicht verfügbar")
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

    private fun completePlan(rows: List<List<String>>?) {
        schedule = null
        refreshing = false
        now = Clock.System.now()
        val previous = data.programme
        val programme = rows?.let { store.replace(it, previous, now) }
        if (programme != null && programme.rows != previous?.rows) lastSports = null
        data = data.copy(programme = programme ?: previous, refreshFailed = programme == null)
        Log.i(TAG, if (programme == null) "Sendeplan unverändert" else "Sendeplan validiert: ${programme.events.size} Sendungen")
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

    private fun cancelSchedule() {
        if (!refreshing) return
        generation++
        schedule?.close()
        schedule = null
        refreshing = false
        lastPlan = null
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
        val station = data.senders.firstOrNull { id == "station:$it" }
        val event = data.programme?.events?.firstOrNull { it.id == id }
        if (station == null && event == null) return
        val sender = station ?: event?.sender.orEmpty()
        val route = playbackResolver.resolvePublished(sender, event?.info, data.senders)
        focus = id
        showPanel(Overlay.PLAYBACK)
        val status = TextView(this).apply {
            textSize = 19f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(px(24), px(14), px(24), px(14))
        }
        val back = Button(this).apply {
            text = "Zurück"
            setOnClickListener { closePanel() }
        }
        val message = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(PREVIEW_BACKGROUND)
            addView(status)
            addView(back)
        }
        val playerContainer = FrameLayout(this)
        panel.addView(playerContainer, FrameLayout.LayoutParams(-1, -1))
        panel.addView(message, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        val requestedAt = SystemClock.elapsedRealtime()
        fun updatePlayer(state: PlaybackState) {
            Log.i(TAG, "Player: ${state.javaClass.simpleName}")
            val text = when (state) {
                PlaybackState.Idle, PlaybackState.Paused, PlaybackState.Ready, PlaybackState.Playing, PlaybackState.Ended -> null
                PlaybackState.Loading -> "${station ?: event?.title} wird geöffnet …"
                PlaybackState.Buffering -> "Wiedergabe wird gepuffert …"
                is PlaybackState.Failed -> playerError(state.error)
            }
            message.visibility = if (text == null) View.GONE else View.VISIBLE
            playerContainer.visibility = if (state is PlaybackState.Failed) View.INVISIBLE else View.VISIBLE
            status.text = text
            back.visibility = if (state is PlaybackState.Failed) View.VISIBLE else View.GONE
            if (state is PlaybackState.Failed) back.requestFocus()
        }
        if (route is PlaybackRoute.PublishedPlayer) {
            updatePlayer(PlaybackState.Loading)
            worker.execute {
                val protection = runCatching { filters }.getOrNull()
                runOnUiThread {
                    if (isDestroyed || playerContainer.parent !== panel) return@runOnUiThread
                    val view = protection?.let { runCatching { OriginalPlayer(this, route.sender, it) }.getOrNull() }
                    if (view == null) {
                        updatePlayer(PlaybackState.Failed(PlaybackError.Browser))
                    } else {
                        originalPlayer = view
                        playerContainer.addView(view, FrameLayout.LayoutParams(-1, -1))
                        updatePlayer(PlaybackState.Ready)
                        view.requestFocus()
                        Log.i(TAG, "Originalplayer geöffnet: ${route.sender}")
                    }
                }
            }
        } else {
            playback = PlaybackController(playerContainer, onFirstFrame = {
                Log.i(TAG, "Player: erstes Bild nach ${SystemClock.elapsedRealtime() - requestedAt} ms")
            }, onState = ::updatePlayer).also { it.start(route) }
        }
    }

    private fun openSchedule() {
        focus = SCHEDULE_FOCUS_ID
        showPanel(Overlay.SCHEDULE)
        panel.addView(schedulePanel({ data }, { now }, ::closePanel), FrameLayout.LayoutParams(-1, -1))
        handler.removeCallbacks(tick)
        tick.run()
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
        playback?.release()
        playback = null
        originalPlayer?.release()
        originalPlayer = null
        chat?.release()
        chat = null
        panel.removeAllViews()
    }

    override fun onStart() {
        super.onStart()
        started = true
        homeVisible = overlay == Overlay.NONE
        chat?.resume()
        tick.run()
    }

    override fun onStop() {
        started = false
        homeVisible = false
        handler.removeCallbacks(tick)
        cancelSchedule()
        // Release media, decoder and browser surfaces before another app can take over.
        if (overlay == Overlay.PLAYBACK) closePanel()
        chat?.pause()
        super.onStop()
    }

    override fun onDestroy() {
        cancelSchedule()
        handler.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        releasePanel()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveMode()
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
