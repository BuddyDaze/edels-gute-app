package app.edelssport

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

internal const val canvasColor = 0xff10151e.toInt()
internal const val surface = 0xff192434.toInt()
internal const val paper = 0xfff2f5fc.toInt()
internal const val muted = 0xffbbc6da.toInt()
internal const val accent = 0xffb5d0ff.toInt()

internal fun Context.dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

internal fun Context.column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

internal fun Context.label(value: String, size: Int, ink: Int = paper, bold: Boolean = false) =
    TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(ink)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        includeFontPadding = false
    }

internal fun Context.rounded(fill: Int, border: Int = fill, weight: Int = 0) = GradientDrawable().apply {
    setColor(fill)
    cornerRadius = dp(14).toFloat()
    if (weight > 0) setStroke(dp(weight), border)
}

internal fun View.tvFocus(fill: Int = surface) {
    isFocusable = true
    isClickable = true
    defaultFocusHighlightEnabled = false
    background = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_focused), context.rounded(0xff2e4266.toInt(), accent, 3))
        addState(intArrayOf(android.R.attr.state_pressed), context.rounded(0xff293a59.toInt(), accent, 2))
        addState(intArrayOf(), context.rounded(fill))
    }
}

internal fun Context.action(value: String, click: () -> Unit) = label(value, 16, accent, true).apply {
    gravity = Gravity.CENTER
    setPadding(dp(18), 0, dp(18), 0)
    minHeight = dp(44)
    tvFocus()
    setOnClickListener { click() }
}

internal data class Tile(
    val key: String,
    val title: String,
    val detail: String,
    val channel: Channel?,
    val badge: String? = null,
    val info: String = "",
    val originalSender: String? = null,
    val sport: SportEvent? = null,
    val match: SportMatch? = null
)

internal enum class ProgrammeState { LOADING, READY, UNAVAILABLE }

internal class HomeView(context: Context, private val open: (Tile) -> Unit, showPlan: () -> Unit, showChat: () -> Unit) :
    android.widget.ScrollView(context) {
    private val page = context.column()
    private val rows = context.column()
    private val status = context.label("", 12, muted)
    private val schedule = context.action("Sendeplan", showPlan).apply { tag = "schedule" }
    private val chat = context.action("Chat", showChat).apply { tag = "chat" }
    private val focusRows = mutableListOf<List<View>>()
    private var previous: List<List<Tile>>? = null
    private var previousState: ProgrammeState? = null
    private var navigated = false

    init {
        isFillViewport = true
        isVerticalScrollBarEnabled = false
        setBackgroundColor(canvasColor)
        page.setPadding(context.dp(38), context.dp(22), context.dp(38), context.dp(26))
        addView(page, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        val heading = context.column().apply {
            addView(context.label("Edels Gute App", 31, paper, true).apply { letterSpacing = -0.025f })
            addView(status, LinearLayout.LayoutParams(-1, context.dp(18)).apply { topMargin = context.dp(5) })
        }
        page.addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            val mark = ImageView(context).apply {
                setImageResource(R.drawable.edels_mark)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            addView(mark, LinearLayout.LayoutParams(context.dp(54), context.dp(54)).apply { marginEnd = context.dp(13) })
            addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
            addView(schedule, LinearLayout.LayoutParams(-2, context.dp(48)).apply { marginEnd = context.dp(10) })
            addView(chat, LinearLayout.LayoutParams(context.dp(84), context.dp(48)))
        })
        page.addView(rows)
    }

    fun render(live: List<Tile>, upcoming: List<Tile>, stations: List<Tile>, message: String, state: ProgrammeState) {
        status.text = message
        val updated = listOf(live, upcoming, stations)
        if (previous == updated && previousState == state) return
        val focused = findFocus()
        val key = focused?.tag as? String
        val channel = focused?.getTag(R.id.tile_channel) as? Channel
        val firstProgramme = previous?.take(2).orEmpty().all { it.isEmpty() } && !navigated
        previous = updated
        previousState = state
        rows.removeAllViews()
        focusRows.clear()
        focusRows.add(listOf(schedule, chat))
        when (state) {
            ProgrammeState.LOADING -> {
                section("Programm")
                rows.addView(ProgrammeLoading(context), LinearLayout.LayoutParams(-1, context.dp(134)))
            }
            ProgrammeState.READY -> {
                row("Läuft gerade", live, 134, "Keine laufende Sendung gemeldet")
                row("Demnächst", upcoming, 134, "Keine bevorstehende Sendung gemeldet")
            }
            ProgrammeState.UNAVAILABLE ->
                row("Programm", emptyList(), 134, "Öffne den Sendeplan, um den Abruf erneut zu versuchen.")
        }
        if (state == ProgrammeState.READY || stations.isNotEmpty()) {
            row("Alle Sender", stations, 64, "Senderliste noch nicht verfügbar")
        }
        val all = focusRows.flatten()
        val landing = if (firstProgramme) {
            val firstRail = live.ifEmpty { upcoming }
            val playable = firstRail.firstOrNull { it.channel != null || it.originalSender != null }
            (playable ?: firstRail.firstOrNull())?.let { tile -> all.firstOrNull { it.tag == tile.key } }
        } else null
        val restored = landing ?: all.firstOrNull { it.tag == key } ?: channel?.let { station ->
            all.firstOrNull { it.getTag(R.id.tile_channel) == station }
        }
        if (visibility == View.VISIBLE && (focused != null || !hasFocus())) {
            (restored ?: focusRows.drop(1).firstOrNull()?.first() ?: schedule).requestFocus()
        }
    }

    private fun section(value: String) {
        rows.addView(context.label(value, 23, paper, true).apply { letterSpacing = -0.02f },
            LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = context.dp(18)
                bottomMargin = context.dp(10)
            })
    }

    private fun row(title: String, tiles: List<Tile>, height: Int, empty: String) {
        section(title)
        if (tiles.isEmpty()) {
            rows.addView(context.label(empty, 15, muted).apply { gravity = Gravity.CENTER_VERTICAL },
                LinearLayout.LayoutParams(-1, context.dp(42)))
            return
        }
        val strip = LinearLayout(context)
        val horizontal = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            isFocusable = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(strip, ViewGroup.LayoutParams(-2, -1))
        }
        rows.addView(horizontal, LinearLayout.LayoutParams(-1, context.dp(height)))
        focusRows.add(tiles.map { tile ->
            tileView(tile).also { card ->
                strip.addView(card, LinearLayout.LayoutParams(context.dp(if (tile.sport == null) 158 else 248), -1).apply {
                    marginEnd = context.dp(12)
                })
            }
        })
    }

    private fun tileView(tile: Tile): View = FrameLayout(context).apply {
        tag = tile.key
        setTag(R.id.tile_channel, tile.channel)
        val sport = tile.sport
        val league = tile.match?.competition ?: sport?.competition
        val sourceAvailable = tile.channel != null || tile.originalSender != null
        val score = tile.match?.score
        contentDescription = listOfNotNull(tile.title, league?.label, tile.detail,
            score?.let { "${it.home} zu ${it.away}" }, tile.badge, "Kein freigegebener Stream".takeUnless { sourceAvailable })
            .filter(String::isNotBlank).joinToString(", ")
        tvFocus()
        clipToOutline = true
        if (sport != null) {
            addView(SportArtwork(context, sport.sport), LayoutParams(-1, -1))
        }
        val ink = if (sourceAvailable) paper else muted
        val body = context.column().apply {
            setPadding(context.dp(15), context.dp(11), context.dp(15), context.dp(11))
            if (sport == null) {
                gravity = Gravity.CENTER_VERTICAL
                addView(cardLabel(tile.title, 16, ink))
                addView(cardLabel(tile.detail, 11, muted, false), lineParams(5))
            } else {
                addView(eventHeader(league, sport.sport, tile.badge), LinearLayout.LayoutParams(-1, context.dp(20)))
                val main = context.column().apply { gravity = Gravity.CENTER_VERTICAL }
                val teams = sport.teams
                if (teams != null) {
                    val homeCrest = tile.match?.homeCrest?.takeIf { it != 0 } ?: crestFor(teams.home)
                    val awayCrest = tile.match?.awayCrest?.takeIf { it != 0 } ?: crestFor(teams.away)
                    main.addView(teamRow(teams.home, homeCrest, score?.home, ink))
                    main.addView(teamRow(teams.away, awayCrest, score?.away, ink), lineParams(4))
                } else {
                    main.addView(cardLabel(tile.title, if (tile.title.length > 30) 18 else 22, ink).apply {
                        maxLines = 2
                        letterSpacing = -0.02f
                    })
                }
                addView(main, LinearLayout.LayoutParams(-1, 0, 1f))
                addView(cardLabel(tile.detail, 12, muted, false), lineParams(4))
            }
        }
        addView(body, LayoutParams(-1, -1))
        foreground = StateListDrawable().apply {
            val transparent = android.graphics.Color.TRANSPARENT
            addState(intArrayOf(android.R.attr.state_focused), context.rounded(transparent, accent, 3))
            addState(intArrayOf(), context.rounded(transparent))
        }
        setOnClickListener { open(tile) }
    }

    private fun eventHeader(league: Competition?, sport: Sport, badge: String?) = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        val name = league?.label ?: sport.label
        if (league != null && league.wordmark != 0) {
            val wordmark = ImageView(context).apply {
                setImageResource(league.wordmark)
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setPadding(context.dp(6), context.dp(3), context.dp(6), context.dp(3))
                background = context.rounded(0xffe6edf7.toInt())
            }
            addView(wordmark, LinearLayout.LayoutParams(context.dp(88), context.dp(18)))
            addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        } else {
            val tone = when (sport) {
                Sport.RACING, Sport.COMBAT -> 0xffffc5a5.toInt()
                Sport.DARTS -> 0xffe6cafa.toInt()
                Sport.FOOTBALL -> 0xffc7ead6.toInt()
                else -> accent
            }
            addView(cardLabel(name, 12, tone), LinearLayout.LayoutParams(0, -2, 1f))
        }
        if (badge != null) {
            val color = when (badge) {
                "ZWISCHENSTAND", "HALBZEITSTAND" -> 0xffffc2b9.toInt()
                "BEENDET" -> muted
                else -> 0xffcbd9ed.toInt()
            }
            val state = cardLabel(badge, 10, color).apply {
                setPadding(context.dp(6), context.dp(3), context.dp(6), context.dp(3))
                background = context.rounded(0xff263246.toInt())
                gravity = Gravity.CENTER
            }
            addView(state, LinearLayout.LayoutParams(-2, -2).apply { marginStart = context.dp(5) })
        }
    }

    private fun teamRow(team: String, crest: Int, score: Int?, ink: Int) = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        val mark = if (crest != 0) {
            ImageView(context).apply {
                setImageResource(crest)
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(context.dp(3), context.dp(3), context.dp(3), context.dp(3))
                background = context.rounded(0xffdce6f4.toInt())
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        } else {
            val words = team.split(' ').filter(String::isNotBlank)
            val initials = if (words.size >= 2 && team.length >= 5) words.take(2).map { it.first() }.joinToString("")
                else team.take(3)
            context.label(initials.uppercase(), 9, accent, true).apply {
                gravity = Gravity.CENTER
                background = context.rounded(0xff2b3c52.toInt())
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        }
        addView(mark, LinearLayout.LayoutParams(context.dp(25), context.dp(25)).apply { marginEnd = context.dp(8) })
        addView(cardLabel(team, 16, ink), LinearLayout.LayoutParams(0, -2, 1f))
        if (score != null) {
            addView(cardLabel(score.toString(), 22, paper).apply {
                gravity = Gravity.END
                fontFeatureSettings = "tnum"
            }, LinearLayout.LayoutParams(context.dp(30), -2).apply { marginStart = context.dp(5) })
        }
    }

    private fun cardLabel(text: String, size: Int, ink: Int, bold: Boolean = true) =
        context.label(text, size, ink, bold).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

    private fun lineParams(gap: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = context.dp(gap) }

    fun move(direction: Int): Boolean {
        val focus = findFocus() ?: return false
        val row = focusRows.indexOfFirst { focus in it }
        if (row < 0) return false
        val index = focusRows[row].indexOf(focus)
        val target = when (direction) {
            FOCUS_UP, FOCUS_DOWN -> focusRows.getOrNull(row + if (direction == FOCUS_UP) -1 else 1)
                ?.let { it[index.coerceAtMost(it.lastIndex)] }
            FOCUS_LEFT, FOCUS_RIGHT -> focusRows[row].getOrNull(index + if (direction == FOCUS_LEFT) -1 else 1)
            else -> return false
        }
        navigated = true
        target?.requestFocus()
        return true
    }

}
