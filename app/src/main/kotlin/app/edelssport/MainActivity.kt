package app.edelssport

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.window.OnBackInvokedDispatcher
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var screen: FrameLayout
    private lateinit var home: HomeView
    private lateinit var scheduleStore: ScheduleStore
    private lateinit var sportData: OpenLigaDb
    private var senders = emptyList<String>()
    private var updateSchedulePanel: (() -> Unit)? = null
    private val filters by lazy { SiteFilters(assets) }
    private val executor = Executors.newFixedThreadPool(2)
    private val handler = Handler(Looper.getMainLooper())
    private var programme: Programme? = null
    private var refreshing = false
    private var failed = false
    private var lastAttempt = 0L
    private var panel: FrameLayout? = null
    private var restoreFocus: View? = null
    private var player: LivePlayer? = null
    private var originalPlayer: OriginalPlayer? = null
    private var chatPane: ChatPane? = null
    private var schedule: ScheduleReader? = null
    private var foreground = false
    @Volatile private var homeVisible = false
    private var sportsLoading = false
    private var lastSportAttempt: Long? = null
    private var matchDetails = emptyMap<String, SportMatch>()
    private val nextTick = object : Runnable {
        override fun run() {
            if (!foreground || isDestroyed || (!homeVisible && updateSchedulePanel == null)) return
            if (System.currentTimeMillis() - lastAttempt >= 300_000) refreshProgramme()
            refreshSports()
            render()
            handler.postDelayed(this, 15_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scheduleStore = ScheduleStore(this)
        sportData = OpenLigaDb(this)
        programme = scheduleStore.cached()
        senders = scheduleStore.senders()
        screen = FrameLayout(this)
        home = HomeView(this, ::openPlayer, ::openSchedule, ::openChat)
        screen.addView(home, FrameLayout.LayoutParams(-1, -1))
        setContentView(screen)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT, ::back
            )
        }
        enterImmersiveMode()
        render()
        executor.execute { runCatching { filters }.onFailure { Log.e("EdelsSport", "Filter initialization", it) } }
    }

    private fun refreshProgramme() {
        if (refreshing) return
        refreshing = true
        if (programme == null) failed = false
        lastAttempt = System.currentTimeMillis()
        executor.execute {
            val result = runCatching { filters to ScheduleReader.discover() }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                if (!foreground || (panel != null && updateSchedulePanel == null)) {
                    refreshing = false
                    lastAttempt = 0
                    return@runOnUiThread
                }
                val fetched = result.getOrNull()
                if (fetched == null) {
                    result.exceptionOrNull()?.let { Log.w("EdelsSport", "CryptPad update", it) }
                    completeRefresh(null)
                    return@runOnUiThread
                }
                val (protection, source) = fetched
                if (source.senders.isNotEmpty()) {
                    senders = source.senders
                    scheduleStore.storeSenders(senders)
                }
                val reader = ScheduleReader(screen, protection)
                schedule = reader
                runCatching { reader.read(source.url, ::completeRefresh) }.onFailure {
                    Log.w("EdelsSport", "Schedule view", it)
                    reader.close()
                    completeRefresh(null)
                }
            }
        }
        render()
        updateSchedulePanel?.invoke()
    }

    private fun completeRefresh(rows: List<List<String>>?) {
        refreshing = false
        failed = rows == null
        schedule = null
        if (rows != null) {
            if (programme?.rows != rows) lastSportAttempt = null
            programme = scheduleStore.save(rows, programme)
            refreshSports()
        }
        render()
        updateSchedulePanel?.invoke()
    }

    private fun refreshSports() {
        val snapshot = programme ?: return
        val elapsed = SystemClock.elapsedRealtime()
        if (!homeVisible || sportsLoading || lastSportAttempt?.let { elapsed - it < 120_000 } == true) return
        sportsLoading = true
        lastSportAttempt = elapsed
        executor.execute {
            val result = runCatching { sportData.enrich(snapshot.events, Instant.now()) { homeVisible } }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                sportsLoading = false
                result.onSuccess { matchDetails = it }
                    .onFailure { Log.w("EdelsSport", "Sport metadata", it) }
                if (snapshot.rows != programme?.rows) refreshSports()
                render()
            }
        }
    }

    private fun render() {
        if (panel != null) return
        val now = Instant.now()
        val snapshot = programme
        val status = when {
            snapshot != null && (failed || snapshot.savedAt.plusSeconds(600) < now) ->
                "Gespeicherter Sendeplan · ${stamp.format(snapshot.savedAt)}"
            snapshot != null -> "CryptPad · Stand ${stamp.format(snapshot.savedAt)} · Zeiten laut Plan"
            failed -> "Sendeplan derzeit nicht verfügbar"
            else -> "Sendeplan wird geladen …"
        }
        val state = when {
            snapshot != null -> ProgrammeState.READY
            failed -> ProgrammeState.UNAVAILABLE
            else -> ProgrammeState.LOADING
        }
        fun tile(event: Broadcast, live: Boolean): Tile {
            val day = if (date.format(event.start) != date.format(now)) date.format(event.start) + " " else ""
            val time = if (event.approximate) "ca. " else ""
            val sender = event.sender.ifBlank { "Sender offen" }
            val source = authorizedSource(event.sender)
            val match = matchDetails[event.id]
            val state = match?.status ?: when {
                !live -> null
                event.nextOnChannel == null -> "ENDE OFFEN"
                else -> "LAUT PLAN"
            }
            return Tile(event.id, event.title, "$day$time${clock.format(event.start)}  ·  $sender", source, state,
                event.info, originalSender = originalSender(event.sender), sport = SportEvent.from(event), match = match)
        }
        home.render(snapshot?.live(now).orEmpty().map { tile(it, true) },
            snapshot?.upcoming(now).orEmpty().map { tile(it, false) },
            senders.map {
                val source = authorizedSource(it)
                val original = if (source == null) originalSender(it) else null
                val detail = when {
                    source != null -> "Live-Stream"
                    original != null -> "Originalplayer"
                    else -> "Übersicht auf der Website"
                }
                Tile("station:$it", it, detail, source, originalSender = original)
            }, if (matchDetails.isEmpty()) status else "$status  ·  Sportdaten OpenLigaDB (ODbL)", state)
    }

    private fun originalSender(sender: String): String? =
        senders.firstOrNull { it.equals(sender, ignoreCase = true) && !it.equals("Fetz HP", ignoreCase = true) }

    private fun authorizedSource(sender: String): Channel? =
        if (senders.any { it.equals(sender, ignoreCase = true) }) authorizedChannel(sender) else null

    private fun showPanel(): FrameLayout {
        homeVisible = false
        handler.removeCallbacks(nextTick)
        restoreFocus = home.findFocus()
        home.visibility = View.INVISIBLE
        return FrameLayout(this).apply {
            isFocusableInTouchMode = true
            setBackgroundColor(canvasColor)
            screen.addView(this, FrameLayout.LayoutParams(-1, -1))
            panel = this
            requestFocus()
        }
    }

    private fun openPlayer(tile: Tile) {
        val container = showPanel()
        schedule?.let {
            it.close()
            schedule = null
            refreshing = false
            lastAttempt = 0
        }
        val channel = tile.channel
        val original = tile.originalSender
        if (channel == null && original == null) {
            val message = column().apply {
                setPadding(dp(32), dp(28), dp(32), dp(28))
                background = rounded(surface)
                addView(label(tile.title, 26, paper, true))
                if (tile.detail.isNotBlank() && tile.detail != "Kein freigegebener Stream") {
                    addView(label(tile.detail, 16, muted), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) })
                }
                if (tile.info.isNotBlank()) {
                    addView(label(tile.info, 16, muted), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(7) })
                }
                addView(label("Für diesen Eintrag ist kein autorisierter Live-Stream hinterlegt.", 16, muted),
                    LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
            }
            val close = action("Zurück", ::back)
            message.addView(close, LinearLayout.LayoutParams(-2, dp(44)).apply { topMargin = dp(20) })
            container.addView(message, FrameLayout.LayoutParams(dp(510), -2, Gravity.CENTER))
            close.requestFocus()
            return
        }
        container.setBackgroundColor(android.graphics.Color.BLACK)
        val loading = label("${original ?: channel?.name} wird geöffnet …", 21)
        container.addView(loading, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        executor.execute {
            val result = runCatching { filters }
            runOnUiThread {
                if (panel !== container || isDestroyed) return@runOnUiThread
                val protection = result.getOrNull()
                if (protection == null) {
                    loading.text = "Schutzfilter konnten nicht geladen werden."
                    return@runOnUiThread
                }
                container.removeAllViews()
                if (original != null) {
                    val view = OriginalPlayer(this, original, protection)
                    originalPlayer = view
                    container.addView(view, FrameLayout.LayoutParams(-1, -1))
                    if (!foreground) view.pauseContent()
                } else if (channel != null) {
                    val live = LivePlayer(this, channel, protection)
                    player = live
                    container.addView(live, FrameLayout.LayoutParams(-1, -1))
                    live.requestFocus()
                    if (!foreground) live.pauseWhenHidden()
                }
            }
        }
    }

    private fun openChat() {
        val container = showPanel()
        val loading = label("Sportchat wird geladen …", 18, muted)
        container.addView(loading, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        executor.execute {
            val result = runCatching { filters }
            runOnUiThread {
                if (panel !== container || isDestroyed) return@runOnUiThread
                val protection = result.getOrNull()
                if (protection == null) {
                    loading.text = "Schutzfilter konnten nicht geladen werden."
                    return@runOnUiThread
                }
                runCatching { ChatPane(this, protection, ::back) }.onSuccess { chat ->
                    chatPane = chat
                    container.removeAllViews()
                    container.addView(chat, FrameLayout.LayoutParams(-1, -1))
                    if (!foreground) chat.pauseContent()
                }.onFailure {
                    Log.w("EdelsSport", "Sport chat", it)
                    loading.text = "Der Sportchat ist derzeit nicht verfügbar."
                }
            }
        }
    }

    private fun openSchedule() {
        val container = showPanel()
        val layout = column().apply { setPadding(dp(38), dp(24), dp(38), dp(24)) }
        container.addView(layout, FrameLayout.LayoutParams(-1, -1))
        val status = label("Sendeplan wird geladen …", 15, muted)
        val title = column().apply {
            addView(label("Sendeplan", 32, paper, true))
            addView(status, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        }
        val close = action("Zurück", ::back)
        layout.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            addView(close, LinearLayout.LayoutParams(-2, dp(44)))
        })
        val entries = column()
        val scroll = ScrollView(this).apply {
            isFocusable = true
            contentDescription = "Sendeplan scrollen"
            isVerticalScrollBarEnabled = true
            addView(entries)
        }
        layout.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(16) })
        close.requestFocus()

        fun display(rows: List<List<String>>) {
            val oldScroll = scroll.scrollY
            entries.removeAllViews()
            (listOf(listOf("Uhrzeit", "Sender", "Veranstaltung", "Info / Ersatz")) + rows).forEachIndexed { index, cells ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                    setBackgroundColor(if (index % 2 == 0) surface else canvasColor)
                }
                cells.forEachIndexed { column, text ->
                    val cell = label(text, if (index == 0) 13 else 15, if (index == 0) accent else paper, index == 0)
                    cell.setPadding(0, 0, dp(12), 0)
                    row.addView(cell, when (column) {
                        0 -> LinearLayout.LayoutParams(dp(82), -2)
                        1 -> LinearLayout.LayoutParams(dp(135), -2)
                        2 -> LinearLayout.LayoutParams(0, -2, 2f)
                        else -> LinearLayout.LayoutParams(0, -2, 1f)
                    })
                }
                entries.addView(row, LinearLayout.LayoutParams(-1, -2))
            }
            scroll.post { scroll.scrollTo(0, oldScroll) }
        }

        updateSchedulePanel = {
            val current = programme
            if (current != null) {
                display(current.rows)
                val prefix = if (failed) "Gespeicherter Sendeplan" else "CryptPad"
                status.text = "$prefix · Stand ${stamp.format(current.savedAt)}"
            } else if (failed) {
                status.text = "Sendeplan derzeit nicht verfügbar"
            } else {
                status.text = "Sendeplan wird geladen …"
            }
        }
        updateSchedulePanel?.invoke()
        if (programme == null && !refreshing) refreshProgramme()
        handler.post(nextTick)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (player?.handle(event) == true) return true
        if (panel == null && event.action == KeyEvent.ACTION_DOWN) {
            val direction = when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> View.FOCUS_UP
                KeyEvent.KEYCODE_DPAD_DOWN -> View.FOCUS_DOWN
                KeyEvent.KEYCODE_DPAD_LEFT -> View.FOCUS_LEFT
                KeyEvent.KEYCODE_DPAD_RIGHT -> View.FOCUS_RIGHT
                else -> 0
            }
            if (direction != 0 && home.move(direction)) return true
        }
        return super.dispatchKeyEvent(event)
    }

    @SuppressLint("GestureBackNavigation")
    @Deprecated("Compatibility path for Android TV devices below Android 13")
    override fun onBackPressed() = back()

    private fun back() {
        val overlay = panel
        if (overlay == null) {
            finish()
            return
        }
        player?.release()
        player = null
        originalPlayer?.release()
        originalPlayer = null
        chatPane?.release()
        chatPane = null
        updateSchedulePanel = null
        panel = null
        homeVisible = foreground
        screen.removeView(overlay)
        home.visibility = View.VISIBLE
        restoreFocus?.requestFocus()
        restoreFocus = null
        render()
        handler.post(nextTick)
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        homeVisible = panel == null
        player?.resumeIfPlaying()
        originalPlayer?.resumeContent()
        chatPane?.resumeContent()
        if (homeVisible || updateSchedulePanel != null) handler.post(nextTick)
    }

    override fun onPause() {
        foreground = false
        homeVisible = false
        handler.removeCallbacks(nextTick)
        player?.pauseWhenHidden()
        originalPlayer?.pauseContent()
        chatPane?.pauseContent()
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        player?.release()
        originalPlayer?.release()
        chatPane?.release()
        schedule?.close()
        executor.shutdownNow()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveMode()
    }

    @Suppress("DEPRECATION")
    private fun enterImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.apply {
                hide(WindowInsets.Type.systemBars())
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
    }

    companion object {
        private val clock = DateTimeFormatter.ofPattern("HH:mm").withZone(programmeZone)
        private val date = DateTimeFormatter.ofPattern("dd.MM.").withZone(programmeZone)
        private val stamp = DateTimeFormatter.ofPattern("dd.MM. HH:mm").withZone(programmeZone)
    }
}
