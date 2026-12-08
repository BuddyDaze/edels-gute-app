package app.edelssport.shared.ui

import androidx.compose.foundation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.ColorFilter
import org.jetbrains.compose.resources.painterResource
import app.edelssport.shared.resources.Res
import app.edelssport.shared.resources.ic_schedule
import app.edelssport.shared.resources.ic_chat
import app.edelssport.shared.resources.ic_sport_all
import app.edelssport.shared.resources.ic_sport_football
import app.edelssport.shared.resources.ic_sport_motorsport
import app.edelssport.shared.resources.ic_sport_handball
import app.edelssport.shared.resources.ic_sport_hockey
import app.edelssport.shared.resources.ic_sport_darts
import app.edelssport.shared.resources.ic_sport_winter
import app.edelssport.shared.resources.ic_sport_american_football
import app.edelssport.shared.resources.ic_sport_combat
import app.edelssport.shared.resources.ic_sport_tennis
import app.edelssport.shared.resources.ic_sport_basketball
import app.edelssport.shared.resources.ic_sport_cycling
import app.edelssport.shared.resources.ic_state_clock
import app.edelssport.shared.resources.ic_state_tv
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Stable IDs must identify the same broadcast across refreshes and be unique on screen. */
data class TvHomeState(
    val filters: List<TvFilter>,
    val selectedFilterId: String,
    val rows: List<TvRow>,
    val focusedCardId: String? = null,
    val restoreFocusToken: Int = 0,
    val message: String? = null,
    val dateLabel: String = "",
    val clockLabel: String = "",
    val updatedLabel: String? = null,
    val empty: TvEmpty? = null,
    val stale: Boolean = false,
)
enum class TvEmptyAction { RETRY, RESET_FILTER }
/** The state card's symbol: the screen for missing content, the clock for a plan that is out of date. */
enum class TvEmptyIcon { SCREEN, CLOCK }
data class TvEmpty(
    val title: String, val detail: String, val action: TvEmptyAction? = null, val actionLabel: String = "",
    val icon: TvEmptyIcon = TvEmptyIcon.SCREEN,
)
data class TvFilter(val id: String, val label: String, val icon: TvFilterIcon = TvFilterIcon.ALL)
enum class TvFilterIcon { ALL, FOOTBALL, MOTORSPORT, HANDBALL, HOCKEY, DARTS, WINTER, AMERICAN_FOOTBALL, COMBAT, TENNIS, BASKETBALL, CYCLING, OTHER }
data class TvRow(
    val id: String, val title: String, val cards: List<TvCard>, val detail: String? = null,
    val emptyText: String? = null, val skeleton: Boolean = false,
)
data class TvCard(
    val id: String,
    val title: String,
    val subtitle: String = "",
    /** On air now: shows the Live mark; [progress] is the elapsed share of a slot with a known end. */
    val live: Boolean = false,
    val progress: Float? = null,
    val artworkKey: String? = null,
    val badgeArtworkKey: String? = null,
    /** Sport symbol shown before the competition name. */
    val icon: TvFilterIcon? = null,
    /** Second line under a single event's title, e.g. the pairing or round. */
    val note: String = "",
    val home: TvTeam? = null,
    val away: TvTeam? = null,
    val detail: String = "",
    val sender: String = "",
    /** Station tiles only: short mark shown beside the name. */
    val monogram: String = "",
)
/** [shortName] stands in for [name] when the full name does not fit on one line. */
data class TvTeam(val name: String, val artworkKey: String? = null, val shortName: String? = null)

// Colours come from the FigCraft variables (DesignTokens.kt, generated); the names here are the roles the screen uses.
internal val Background = DesignTokens.Colors.Background
internal val Surface = DesignTokens.Colors.Surface
internal val Foreground = DesignTokens.Colors.Text
internal val Secondary = DesignTokens.Colors.TextMuted
private val LogoPlate = DesignTokens.Colors.LogoPlate
internal val Focus = DesignTokens.Colors.Focus
private val Live = DesignTokens.Colors.Live
private val ChipInk = DesignTokens.Inhalt.PrimaerInvertiert
private val Raised = DesignTokens.Colors.StatusSurface
private val Tile = DesignTokens.Colors.LogoPlateEmpty
private val CardFill = DesignTokens.Colors.CardBase
private val Control = DesignTokens.Colors.ChipSurface
private val ControlLine = DesignTokens.Colors.Border
private val ControlInk = DesignTokens.Inhalt.Primaer
private val Badge = DesignTokens.Colors.Badge
private val Pending = DesignTokens.Colors.Pending
private val Faint = DesignTokens.Colors.TextFaint
private val Hovered = Color(0xFF9A9A9E)
/** Focus is a blue inner frame (#1F9DE4, the Edels Stube accent): 4 px on cards, 3 px on chips, buttons and stations (DS rule "Fokus"). */
private val CardFocusWidth = 2.dp
private val ControlFocusWidth = 1.5.dp
private val CardScrim = Brush.verticalGradient(
    0f to Color(0xEB090909), .21f to Color(0x7D090909), .45f to Color(0x52090909),
    .62f to Color(0xAB090909), .78f to Color(0xE3090909), 1f to Color(0xFF090909),
)
private val KeepFocusedItemVisible = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = when {
        offset < 0 && offset + size <= containerSize -> offset
        offset >= 0 && offset + size > containerSize -> offset + size - containerSize
        else -> 0f
    }
}
const val SCHEDULE_FOCUS_ID = "header:schedule"
const val CHAT_FOCUS_ID = "header:chat"

/** Artwork keys are resolved by the host; null keys receive an intentional text fallback. */
@Composable
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
fun TvHomeScreen(
    state: TvHomeState,
    onFilterSelected: (String) -> Unit,
    onCardSelected: (String) -> Unit,
    onCardFocused: (String) -> Unit,
    artwork: @Composable (String, Modifier) -> Unit,
    onSchedule: () -> Unit,
    onChat: () -> Unit,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    wrapRows: Boolean = false,
) {
    // Design canvas of 960 x 540 dp, the FigCraft frame "Startseite TV · 1920 × 1080" at half scale: the whole
    // screen scales uniformly with the display. Scrolling layouts (desktop windows) fit the width only.
    BoxWithConstraints(modifier.fillMaxSize().background(Background)) {
      val base = LocalDensity.current
      val uiScale = (if (wrapRows) maxWidth / 960.dp else minOf(maxWidth / 960.dp, maxHeight / 540.dp)).coerceIn(.6f, 3f)
      CompositionLocalProvider(
        LocalDensity provides Density(base.density * uiScale, base.fontScale),
        LocalBringIntoViewSpec provides KeepFocusedItemVisible,
      ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // TV overscan: 48 dp at the sides and 27 dp top and bottom; lanes run on past the right edge.
            val side = DesignTokens.Space.SafeTv
            val inset = 27.dp
            val gap = 8.dp
            val headerHeight = 31.dp
            val filterHeight = 26.dp
            val titleHeight = 21.dp
            val titleGap = 6.dp
            val stationHeight = DesignTokens.Size.StationHTv
            val stationWidth = DesignTokens.Size.StationWTv
            val cardRows = state.rows.filter { it.id != "stations" && (it.cards.isNotEmpty() || it.skeleton) }
            val infoRows = state.rows.count { it.id != "stations" && it.cards.isEmpty() && !it.skeleton }
            val stationSpace = if (state.rows.any { it.id == "stations" }) stationHeight else 0.dp
            // Row head, gap and the FigCraft "Leere Reihe" strip (72 px).
            val infoHeight = titleHeight + titleGap + 36.dp
            val emptyHeight = if (state.empty == null) 0.dp else 122.5.dp
            // Fixed width as in the design: three cards, and the fourth cut at the screen edge says the lane scrolls on.
            val cardWidth = DesignTokens.Size.RailCardTv
            val cardHeight = cardWidth * (9f / 16f)
            val chrome = inset * 2 + headerHeight + gap + filterHeight + emptyHeight +
                (gap + titleHeight + titleGap) * state.rows.size + stationSpace + infoHeight * infoRows
            val needsScroll = wrapRows || chrome + cardHeight * cardRows.size > maxHeight

            Column(
                Modifier.fillMaxSize().padding(vertical = inset)
                    .then(if (needsScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                verticalArrangement = Arrangement.spacedBy(if (wrapRows) gap * 2 else gap, Alignment.Top),
            ) {
                Column {
                    // Top-aligned like the design's header: mark and buttons sit on the top edge of the clock block.
                    Row(Modifier.padding(horizontal = side).fillMaxWidth().height(headerHeight), verticalAlignment = Alignment.Top) {
                        artwork("edels_mark", Modifier.size(26.dp))
                        Spacer(Modifier.width(7.5.dp))
                        Label("Edels Gute App", Foreground, 20, FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        // The design's boxes: date line 15 dp, TV/Stand line 12 dp, 4 dp apart. Text keeps its natural
                        // height inside them, so the font's ascent and descent do not make the header taller than 31 dp.
                        Column(Modifier.height(headerHeight), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.height(15.dp), contentAlignment = Alignment.CenterEnd) {
                                Label(listOf(state.dateLabel, state.clockLabel).filter(String::isNotEmpty).joinToString(" · "), Secondary, 16, FontWeight.Medium, Modifier.wrapContentHeight(unbounded = true))
                            }
                            // The TV/Stand line: how fresh the list is, or that a saved schedule is showing.
                            (state.message ?: state.updatedLabel)?.let {
                                Box(Modifier.height(12.dp), contentAlignment = Alignment.CenterEnd) {
                                    Label(it, Secondary, 12, FontWeight.Medium, Modifier.wrapContentHeight(unbounded = true))
                                }
                            }
                        }
                        Spacer(Modifier.width(12.5.dp))
                        HeaderAction("Sendeplan", onSchedule, state, SCHEDULE_FOCUS_ID, height = filterHeight, icon = HeaderIcon.SCHEDULE)
                        Spacer(Modifier.width(7.dp))
                        HeaderAction("Chat", onChat, state, CHAT_FOCUS_ID, height = filterHeight, icon = HeaderIcon.CHAT)
                    }
                    Spacer(Modifier.height(gap))
                    // Runs on to the screen edge like the lanes below, as the design's chip row does.
                    LazyRow(Modifier.horizontalLane(), contentPadding = PaddingValues(horizontal = side), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.filters, key = { it.id }) { filter ->
                            FilterChip(filter, filter.id == state.selectedFilterId, filterHeight) {
                                onFilterSelected(filter.id)
                            }
                        }
                    }
                }
                state.empty?.let { empty ->
                    EmptyState(empty, state, Modifier.padding(horizontal = side), {
                        when (empty.action) {
                            TvEmptyAction.RETRY -> onRetry()
                            TvEmptyAction.RESET_FILTER -> onFilterSelected("all")
                            null -> Unit
                        }
                    })
                }
                state.rows.forEach { row ->
                    key(row.id) {
                        val station = row.id == "stations"
                        val horizontalState = rememberLazyListState()
                        val laneStart = remember { LaneStart() }
                        val firstCardId = row.cards.firstOrNull()?.id
                        // Runs before the lane is measured with the new cards, so a reset never shows a frame off its start.
                        SideEffect {
                            val atStart = horizontalState.firstVisibleItemIndex == 0 && horizontalState.firstVisibleItemScrollOffset == 0
                            if (laneStart.keepAtStart(firstCardId, atStart)) horizontalState.requestScrollToItem(0)
                        }
                        val target = row.cards.indexOfFirst { it.id == state.focusedCardId }
                        LaunchedEffect(state.restoreFocusToken) {
                            if (target < 0) return@LaunchedEffect
                            // Before the first layout nothing counts as visible; deciding then would scroll a lane
                            // whose focused card is on screen anyway and cut off the cards before it.
                            val visible = snapshotFlow { horizontalState.layoutInfo.visibleItemsInfo }.first { it.isNotEmpty() }
                            if (visible.none { it.index == target }) horizontalState.scrollToItem(target)
                        }
                        Column {
                            Row(Modifier.padding(horizontal = side).fillMaxWidth().height(titleHeight), verticalAlignment = Alignment.CenterVertically) {
                                Label(row.title, Foreground, 18, FontWeight.Bold, Modifier.weight(1f))
                                row.detail?.let { Label(it, Secondary, 12, FontWeight.Medium) }
                            }
                            Spacer(Modifier.height(titleGap))
                            if (row.skeleton) {
                                Box(Modifier.padding(start = side)) { SkeletonRow(cardWidth, cardHeight) }
                            } else if (row.cards.isEmpty()) {
                                EmptyLane(row.emptyText.orEmpty(), Modifier.padding(horizontal = side).fillMaxWidth().height(infoHeight - titleHeight - titleGap))
                            } else if (wrapRows) {
                                FlowRow(
                                    Modifier.padding(horizontal = side).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    row.cards.forEach { card ->
                                        val requester = remember(card.id) { FocusRequester() }
                                        LaunchedEffect(state.restoreFocusToken, card.id) {
                                            if (state.focusedCardId == card.id) requester.requestFocus()
                                        }
                                        EventCard(card, if (station) stationHeight else cardHeight, station, requester, onCardFocused, onCardSelected, artwork, Modifier.width(if (station) stationWidth else cardHeight * (16f / 9f)))
                                    }
                                }
                            } else LazyRow(
                                modifier = Modifier.fillMaxWidth().onFocusChanged { laneStart.focused = it.hasFocus }.horizontalLane(),
                                state = horizontalState,
                                contentPadding = PaddingValues(horizontal = side),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(row.cards, key = { it.id }) { card ->
                                    val requester = remember(card.id) { FocusRequester() }
                                    LaunchedEffect(state.restoreFocusToken, card.id) {
                                        if (state.focusedCardId == card.id) requester.requestFocus()
                                    }
                                    EventCard(
                                        card, if (station) stationHeight else cardHeight, station,
                                        requester, onCardFocused, onCardSelected, artwork,
                                        Modifier.width(if (station) stationWidth else cardWidth),
                                    )
                                }
                            }
                        }
                    }
                }
            }
    }
      }
    }
}

@Composable
internal fun HeaderAction(
    text: String, onClick: () -> Unit, state: TvHomeState, id: String, height: Dp = 32.dp, enabled: Boolean = true,
    icon: HeaderIcon? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(DesignTokens.Shape.ChipRadius)
    LaunchedEffect(state.restoreFocusToken) {
        if (state.focusedCardId == id) requester.requestFocus()
    }
    Row(
        Modifier.height(height).focusRequester(requester).onFocusChanged { focused = it.isFocused }
            .interactiveSurface(interaction, focused, enabled, shape, Control, onClick).padding(start = if (icon != null) 6.dp else 8.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let {
            HeaderIconMark(it, ControlInk)
            Spacer(Modifier.width(4.dp))
        }
        Label(text, ControlInk, 12, FontWeight.Bold)
    }
}

internal enum class HeaderIcon { SCHEDULE, CHAT }

/** The design's "Sendeplan" and "Chat" symbols (FigCraft 9936, 9938), exported as vector drawables. */
@Composable
internal fun HeaderIconMark(icon: HeaderIcon, color: Color, extent: Dp = 14.dp) {
    val resource = when (icon) {
        HeaderIcon.SCHEDULE -> Res.drawable.ic_schedule
        HeaderIcon.CHAT -> Res.drawable.ic_chat
    }
    Image(painterResource(resource), null, Modifier.size(extent), colorFilter = ColorFilter.tint(color))
}

/**
 * Shared focus, hover, pressed and disabled treatment for every selectable surface: the FigCraft chip states.
 * "Standard" has a 1 px #343437 inner line, "Fokus" a 3 px blue inner frame. A [filled] surface (the active chip)
 * has no line at rest and takes its focus frame outside, as "Aktiv und Fokus" does, so the light fill keeps its size.
 */
@Composable
internal fun Modifier.interactiveSurface(
    interaction: MutableInteractionSource, focused: Boolean, enabled: Boolean, shape: RoundedCornerShape,
    fill: Color, onClick: () -> Unit, filled: Boolean = false, radius: Dp = DesignTokens.Shape.ChipRadius,
): Modifier {
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val outline = when {
        focused && filled -> Modifier.drawBehind {
            val stroke = ControlFocusWidth.toPx()
            drawRoundRect(
                Focus, topLeft = Offset(-stroke / 2, -stroke / 2), size = Size(size.width + stroke, size.height + stroke),
                cornerRadius = CornerRadius(radius.toPx() + stroke / 2), style = Stroke(stroke),
            )
        }
        focused -> Modifier.border(ControlFocusWidth, Focus, shape)
        hovered && enabled -> Modifier.border(.5.dp, Hovered, shape)
        filled -> Modifier
        else -> Modifier.border(.5.dp, ControlLine, shape)
    }
    return this
        .graphicsLayer { val scale = if (pressed && enabled) .97f else 1f; scaleX = scale; scaleY = scale }
        .alpha(if (enabled) 1f else .4f)
        .hoverable(interaction, enabled)
        .then(outline)
        .clip(shape).background(if (pressed && enabled) fill.copy(alpha = .8f) else fill)
        .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
internal fun EmptyState(empty: TvEmpty, state: TvHomeState, modifier: Modifier, onAction: () -> Unit) {
    val requester = remember { FocusRequester() }
    val interaction = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(empty.action, state.restoreFocusToken) { if (empty.action != null) runCatching { requester.requestFocus() } }
    // FigCraft "Verhalten & Quellen" state cards (Keine Treffer, Nicht verfügbar, Gespeichert): 790 px wide, symbol
    // 32 px, title Bold 34/39, text Medium 23/26, a 276 × 53 px action with a 3 px frame. Colours follow the V2 tokens.
    Row(modifier.width(395.dp).clip(RoundedCornerShape(DesignTokens.Shape.TileRadius)).background(Surface)
        .padding(start = 15.5.dp, top = 14.dp, end = 16.dp, bottom = 24.dp)) {
        Image(
            painterResource(if (empty.icon == TvEmptyIcon.CLOCK) Res.drawable.ic_state_clock else Res.drawable.ic_state_tv), null,
            Modifier.padding(top = 5.dp).size(16.dp), colorFilter = ColorFilter.tint(Focus),
        )
        Spacer(Modifier.width(9.5.dp))
        Column {
            Label(empty.title, Foreground, 17, FontWeight.Bold, lineHeight = 19.5)
            Spacer(Modifier.height(6.5.dp))
            Label(empty.detail, Secondary, 11.5, FontWeight.Medium, maxLines = 2, lineHeight = 13)
            if (empty.action != null) {
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.size(138.dp, 26.5.dp).focusRequester(requester).onFocusChanged { focused = it.isFocused }
                        .interactiveSurface(interaction, focused, true, RoundedCornerShape(3.5.dp), Raised, onAction, radius = 3.5.dp),
                    contentAlignment = Alignment.Center,
                ) { Label(empty.actionLabel, Foreground, 12, FontWeight.Bold) }
            }
        }
    }
}

/**
 * FigCraft "Leere Reihe" (DS · Komponenten): a lane without cards, such as "Läuft gerade" when nothing is on air. A dashed
 * slot in the tile radius up to the right safe margin (1728 × 72 px), 2 px #343437 in 10/8 px dashes, the TV symbol and
 * the text in TV/Meta. Not focusable: up and down skip the lane.
 */
@Composable
internal fun EmptyLane(text: String, modifier: Modifier) {
    Row(
        modifier.drawBehind {
            val stroke = 1.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
            drawRoundRect(
                DesignTokens.Colors.Border, topLeft = Offset(stroke / 2, stroke / 2), size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius(DesignTokens.Shape.TileRadius.toPx() - stroke / 2), style = Stroke(stroke, pathEffect = dash),
            )
        }.padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Image(painterResource(Res.drawable.ic_state_tv), null, Modifier.size(14.dp), colorFilter = ColorFilter.tint(Secondary))
        Label(text, Secondary, 12, FontWeight.Medium)
    }
}

/** FigCraft "Laden": card-sized placeholders with bars where competition, title and time will be. */
@Composable
internal fun SkeletonRow(cardWidth: Dp, cardHeight: Dp) {
    val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(
        .35f, .75f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "alpha",
    )
    Row(Modifier.fillMaxWidth().clipToBounds(), horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space.RailGapTv)) {
        repeat(4) {
            Box(Modifier.width(cardWidth).height(cardHeight).clip(RoundedCornerShape(DesignTokens.Shape.TileRadius)).background(CardFill)) {
                val bar = Modifier.alpha(pulse).clip(RoundedCornerShape(3.dp)).background(Faint)
                Box(bar.align(Alignment.TopStart).offset(10.dp, 11.dp).size(54.dp, 7.dp))
                Box(bar.align(Alignment.CenterStart).offset(10.dp, 4.dp).size(96.dp, 10.dp))
                Box(bar.align(Alignment.BottomStart).offset(10.dp, (-9).dp).size(64.dp, 7.dp))
            }
        }
    }
}

/**
 * A row the remote walks along. FigCraft "Fernbedienung & Player": left/right follows the row, up/down jumps to the
 * nearest tile of the next row. Without this a short row (six chips on a quiet day) hands Right to the header.
 * Coming back, the row restores the tile that last had focus.
 */
private fun Modifier.horizontalLane(): Modifier = focusProperties {
    onExit = {
        if (requestedFocusDirection == FocusDirection.Left || requestedFocusDirection == FocusDirection.Right) cancelFocusChange()
    }
}.focusRestorer()

/**
 * Keeps a lane on its first card when cards are sorted in front of it. A LazyRow holds its position on the key of the
 * first visible card, so the station order changing with the first plan would leave "Alle Sender" a tile or more past
 * its start. A lane at its start that has no focus goes back to the new first card; a lane the viewer is in, or has
 * scrolled, stays with their card.
 */
internal class LaneStart {
    /** Whether a card in the lane has focus; set from the lane's focus events. */
    var focused = false
    private var known = false
    private var firstCardId: String? = null

    /** Records the lane's first card; true when the lane must be put back at its first card. */
    fun keepAtStart(firstCardId: String?, atStart: Boolean): Boolean {
        val moved = known && firstCardId != this.firstCardId
        known = true
        this.firstCardId = firstCardId
        return moved && atStart && !focused
    }
}

@Composable
internal fun FilterChip(filter: TvFilter, selected: Boolean, height: Dp, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(DesignTokens.Shape.ChipRadius)
    Row(
        Modifier.height(height).onFocusChanged { focused = it.isFocused }
            // Selection is a light fill; focus stays the blue ring on every chip, so the two never compete.
            .interactiveSurface(interaction, focused, true, shape, if (selected) Foreground else Control, onClick, filled = selected)
            .semantics { contentDescription = filter.label + if (selected) ", ausgewählt" else "" }
            // Padding 12/16 px; the outlined chip adds its 1 px line on both sides, as FigCraft counts strokes in.
            .padding(start = if (selected) 6.dp else 6.5.dp, end = if (selected) 8.dp else 8.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (selected) ChipInk else ControlInk
        FilterIcon(filter.icon, ink)
        Spacer(Modifier.width(4.dp))
        Label(filter.label, ink, 12, FontWeight.Bold)
    }
}

/** The design's sport symbols (FigCraft page "DS · Komponenten", Symbol / …), exported as vector drawables. */
@Composable
internal fun FilterIcon(icon: TvFilterIcon, color: Color, extent: Dp = 14.dp) {
    val resource = when (icon) {
        TvFilterIcon.ALL -> Res.drawable.ic_sport_all
        TvFilterIcon.FOOTBALL -> Res.drawable.ic_sport_football
        TvFilterIcon.MOTORSPORT -> Res.drawable.ic_sport_motorsport
        TvFilterIcon.HANDBALL -> Res.drawable.ic_sport_handball
        TvFilterIcon.HOCKEY -> Res.drawable.ic_sport_hockey
        TvFilterIcon.DARTS -> Res.drawable.ic_sport_darts
        TvFilterIcon.WINTER -> Res.drawable.ic_sport_winter
        TvFilterIcon.AMERICAN_FOOTBALL -> Res.drawable.ic_sport_american_football
        TvFilterIcon.COMBAT -> Res.drawable.ic_sport_combat
        TvFilterIcon.TENNIS -> Res.drawable.ic_sport_tennis
        TvFilterIcon.BASKETBALL -> Res.drawable.ic_sport_basketball
        TvFilterIcon.CYCLING -> Res.drawable.ic_sport_cycling
        // No symbol in the design for "other" sports: a plain dot keeps the chip's rhythm.
        TvFilterIcon.OTHER -> null
    }
    if (resource == null) Canvas(Modifier.size(extent)) { drawCircle(color, size.width * .25f) }
    else Image(painterResource(resource), null, Modifier.size(extent), colorFilter = ColorFilter.tint(color))
}

@Composable
internal fun EventCard(
    card: TvCard,
    height: Dp,
    station: Boolean,
    requester: FocusRequester,
    onFocused: (String) -> Unit,
    onSelected: (String) -> Unit,
    artwork: @Composable (String, Modifier) -> Unit,
    modifier: Modifier = Modifier.width(if (station) 124.dp else height * (16f / 9f)),
) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(if (station) DesignTokens.Shape.StationRadius else DesignTokens.Shape.TileRadius)
    Box(
        modifier.height(height)
            .focusRequester(requester)
            .onFocusChanged {
                if (it.isFocused && !focused) onFocused(card.id)
                focused = it.isFocused
            }
            .graphicsLayer { val scale = if (pressed) .98f else 1f; scaleX = scale; scaleY = scale }
            .hoverable(interaction)
            .clip(shape).background(if (station) Surface else CardFill)
            .clickable(interactionSource = interaction, indication = null) { onSelected(card.id) }
            .semantics {
                contentDescription = listOfNotNull(card.title, card.subtitle, "Live".takeIf { card.live }, card.note, card.detail, card.sender)
                    .filter(String::isNotBlank).joinToString(", ")
            },
        contentAlignment = Alignment.Center,
    ) {
        if (station) {
            Row(Modifier.fillMaxSize().padding(start = 5.5.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                // The design's "Logofläche": the station logo on a light plate where one is bundled, else the monogram.
                // A mark that only repeats the name (DAZN) adds nothing; the name keeps the room instead.
                if (card.artworkKey != null) {
                    Box(
                        Modifier.size(28.5.dp, 20.dp).clip(RoundedCornerShape(4.dp)).background(LogoPlate)
                            .padding(horizontal = 2.5.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) { artwork(card.artworkKey, Modifier.fillMaxSize()) }
                    Spacer(Modifier.width(6.5.dp))
                } else if (card.monogram.isNotEmpty() && !card.monogram.equals(card.title, ignoreCase = true)) {
                    Box(
                        Modifier.height(20.dp).widthIn(min = 28.5.dp).clip(RoundedCornerShape(4.dp)).background(Tile).padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) { Label(card.monogram, Foreground, 12, FontWeight.Bold) }
                    Spacer(Modifier.width(6.5.dp))
                }
                Label(card.title, Foreground, 12, FontWeight.Medium, Modifier.weight(1f))
            }
        } else {
            card.artworkKey?.let { SportArtwork(it, Modifier.fillMaxSize()) }
            Box(Modifier.fillMaxSize().background(CardScrim))
            Column(Modifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 6.dp)) {
                // FigCraft "Kopf" hugs its content: 29 px with the logo plate, 44 px when the Live chip is there. The
                // spacers above and below the pairing share what is left, so cards without the chip sit 4 dp higher.
                Row(Modifier.fillMaxWidth().height(if (card.live) 22.dp else 14.5.dp), verticalAlignment = Alignment.CenterVertically) {
                    // FigCraft "Wettbewerbslogo": the league emblem on a light plate; leagues without one keep the sport icon.
                    // The plate hugs a fixed emblem box (28 × 23 px, padding 3/4 px); the emblem is fitted into it, so
                    // tall and wide emblems sit on the same 18 × 14.5 dp plate as in the design.
                    if (card.badgeArtworkKey != null) {
                        Box(
                            Modifier.height(14.5.dp).clip(RoundedCornerShape(2.5.dp)).background(LogoPlate)
                                .padding(horizontal = 2.dp, vertical = 1.5.dp),
                            contentAlignment = Alignment.Center,
                        ) { artwork(card.badgeArtworkKey, Modifier.size(14.dp, 11.5.dp)) }
                        Spacer(Modifier.width(5.dp))
                    } else card.icon?.let {
                        FilterIcon(it, ControlInk, 14.dp)
                        Spacer(Modifier.width(5.dp))
                    }
                    Label(card.subtitle, Foreground, 12, FontWeight.Bold, Modifier.weight(1f).padding(end = 5.dp))
                    if (card.live) LiveMark()
                }
                Spacer(Modifier.weight(1f))
                if (card.home != null && card.away != null) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Team(card.home, Modifier.weight(1f), artwork)
                        Team(card.away, Modifier.weight(1f), artwork)
                    }
                    Spacer(Modifier.weight(1f))
                } else {
                    Label(card.title, Foreground, 15.5f, FontWeight.Bold, Modifier.fillMaxWidth())
                    if (card.note.isNotBlank()) {
                        Spacer(Modifier.height(1.dp))
                        Label(card.note, Secondary, 12, FontWeight.Medium, Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(3.dp))
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    // Time and state come first; the station name gives way when the line is short.
                    Label(card.detail, Secondary, 12, FontWeight.Medium, Modifier.padding(end = 6.dp))
                    BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        // A name cut to one letter ("E…") says nothing; better none than a stub.
                        if (maxWidth >= 40.dp) Label(card.sender, Secondary, 12, FontWeight.Medium)
                    }
                }
            }
            card.progress?.let { share ->
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = .18f))) {
                    Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(Live))
                }
            }
        }
        if (pressed) Box(Modifier.matchParentSize().background(Color(0x33000000)))
        // The design draws no resting outline; only focus (and pointer hover) frame a card.
        if (focused || hovered) Box(
            Modifier.matchParentSize()
                .border(if (station) ControlFocusWidth else CardFocusWidth, if (focused) Focus else Color(0xFFB0B0B4), shape),
        )
    }
}

@Composable
internal fun LiveMark() {
    // FigCraft "Status": 44 px high, corner radius 19 px, padding 8/16 px, 12 px dot, 10 px gap.
    Row(
        Modifier.height(22.dp).clip(RoundedCornerShape(9.5.dp)).background(Raised).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(Live))
        Spacer(Modifier.width(5.dp))
        Label("Live", Foreground, 12, FontWeight.Bold)
    }
}

@Composable
private fun Team(team: TvTeam, modifier: Modifier, artwork: @Composable (String, Modifier) -> Unit) {
    // TV/Mannschaft: Bold 27/31 px.
    val style = TextStyle(color = Foreground, fontSize = 13.5.sp, lineHeight = 15.5.sp, fontWeight = FontWeight.Bold, fontFamily = appFont(), textAlign = TextAlign.Center)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(DesignTokens.Size.CrestTv), contentAlignment = Alignment.Center) {
            if (team.artworkKey != null) ClubArtwork(team.artworkKey, Modifier.fillMaxSize(), artwork)
            // FigCraft "Wappen · Art=Kürzel": a 72 px badge disc with the team's code ("GER") where no crest is bundled.
            else Box(Modifier.size(36.dp).clip(RoundedCornerShape(50)).background(Badge), contentAlignment = Alignment.Center) {
                Label(teamCode(team.name), Pending, 12, FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(4.dp))
        // The full name when it fits on one line, otherwise the club's usual short form ("Dortmund", "Man City").
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
            val measurer = rememberTextMeasurer()
            val room = constraints.maxWidth
            val name = team.shortName?.takeIf { measurer.measure(team.name, style, maxLines = 1).size.width > room } ?: team.name
            BasicText(name, Modifier.fillMaxWidth(), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun Label(
    text: String, color: Color, size: Number, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier,
    maxLines: Int = 1, lineHeight: Number? = null,
) {
    BasicText(text, modifier, style = TextStyle(color = color, fontSize = size.toFloat().sp, lineHeight = lineHeight?.toFloat()?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified, fontWeight = weight, fontFamily = appFont(), fontFeatureSettings = "tnum"), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}
