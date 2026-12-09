package app.edelssport.shared.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** TV card measures (FigCraft "Karte", 504 × 283.5 px): the platforms use the card unchanged. */
private val CardWidth = DesignTokens.Size.RailCardTv
private val CardHeight = CardWidth * (9f / 16f)
private val LaneGap = DesignTokens.Space.RailGapTv
/** iPhone and Android: the live lane's cards are 340 dp wide (680 px in the frames), the rest keep the TV size. */
private val PhoneLiveCard = 340.dp

/**
 * FigCraft "Plattformen · Startseite": the TV start page without the TV scale. Sport chips, then "Läuft gerade",
 * "Demnächst" and "Alle Sender". On wide screens ([PlatformMetrics.wide]) the live cards and the stations form grids
 * across the width; phones keep sideways lanes. Under a pointer a lane that runs on shows a "Weiter" arrow on hover.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlatformHomeScreen(
    state: TvHomeState,
    metrics: PlatformMetrics,
    onFilterSelected: (String) -> Unit,
    onCardSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    artwork: @Composable (String, Modifier) -> Unit = { key, imageModifier -> BundledImage(key, imageModifier) },
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val side = metrics.side
        val width = maxWidth - side * 2
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = metrics.top, bottom = metrics.bottom),
            verticalArrangement = Arrangement.spacedBy(metrics.sectionGap),
        ) {
            item(key = "filters") {
                if (metrics.wide && metrics.pointer) {
                    FlowRow(
                        Modifier.padding(horizontal = side).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.filters.forEach { filter ->
                            FilterChip(filter, filter.id == state.selectedFilterId, metrics.chipHeight) { onFilterSelected(filter.id) }
                        }
                    }
                } else {
                    LazyRow(contentPadding = PaddingValues(horizontal = side), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.filters, key = { it.id }) { filter ->
                            FilterChip(filter, filter.id == state.selectedFilterId, metrics.chipHeight) { onFilterSelected(filter.id) }
                        }
                    }
                }
            }
            state.empty?.let { empty ->
                item(key = "empty") {
                    EmptyState(empty, state, Modifier.padding(horizontal = side)) {
                        when (empty.action) {
                            TvEmptyAction.RETRY -> onRetry()
                            TvEmptyAction.RESET_FILTER -> onFilterSelected("all")
                            null -> Unit
                        }
                    }
                }
            }
            state.rows.forEach { row ->
                item(key = "row:${row.id}") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.padding(horizontal = side).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Label(row.title, Foreground, 18, FontWeight.Bold, Modifier.weight(1f))
                            row.detail?.let { Label(it, Secondary, 12, FontWeight.Medium) }
                        }
                        RowContent(row, width, metrics, onCardSelected, artwork)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowContent(
    row: TvRow, width: Dp, metrics: PlatformMetrics, onCardSelected: (String) -> Unit,
    artwork: @Composable (String, Modifier) -> Unit,
) {
    val side = metrics.side
    val station = row.id == "stations"
    when {
        row.skeleton -> Box(Modifier.padding(start = side)) { SkeletonRow(CardWidth, CardHeight) }
        row.cards.isEmpty() -> EmptyLane(row.emptyText.orEmpty(), Modifier.padding(horizontal = side).fillMaxWidth().height(36.dp))
        station && metrics.wide -> {
            // FigCraft "Alle Sender" on Mac, web and tablets: six columns across the width (four on narrower windows).
            val columns = when {
                width >= 1000.dp -> 6
                width >= 700.dp -> 4
                else -> 3
            }
            Grid(row.cards, columns, width, if (metrics.pointer) DesignTokens.Size.StationHTv else 44.dp, side, true, onCardSelected, artwork)
        }
        station -> Lane(row.cards, DesignTokens.Size.StationWTv, 44.dp, side, metrics.pointer, true, onCardSelected, artwork)
        row.id == "airing" && metrics.wide -> {
            // As many TV-sized cards as fit, stretched to fill the row: four in the 1280 pt Mac window (295 dp each).
            val columns = ((width + LaneGap) / (CardWidth + LaneGap)).toInt().coerceAtLeast(1)
            val cardWidth = (width - LaneGap * (columns - 1)) / columns
            Grid(row.cards, columns, width, cardWidth * (9f / 16f), side, false, onCardSelected, artwork)
        }
        row.id == "airing" -> {
            // Sideways the live lane keeps the TV card, so a second and third broadcast show beside the first.
            val cardWidth = if (metrics.compactHeight) CardWidth else minOf(PhoneLiveCard, width - 20.dp)
            Lane(row.cards, cardWidth, cardWidth * (9f / 16f), side, metrics.pointer, false, onCardSelected, artwork)
        }
        else -> Lane(row.cards, CardWidth, CardHeight, side, metrics.pointer, false, onCardSelected, artwork)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Grid(
    cards: List<TvCard>, columns: Int, width: Dp, height: Dp, side: Dp, station: Boolean,
    onCardSelected: (String) -> Unit, artwork: @Composable (String, Modifier) -> Unit,
) {
    val cellWidth = (width - LaneGap * (columns - 1)) / columns
    FlowRow(
        Modifier.padding(horizontal = side).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LaneGap),
        verticalArrangement = Arrangement.spacedBy(LaneGap),
        maxItemsInEachRow = columns,
    ) {
        cards.forEach { card ->
            val requester = remember(card.id) { FocusRequester() }
            EventCard(card, height, station, requester, {}, onCardSelected, artwork, Modifier.width(cellWidth))
        }
    }
}

/** A sideways lane as on the TV. Under a pointer, hovering shows round arrows to page back and on. */
@Composable
private fun Lane(
    cards: List<TvCard>, cardWidth: Dp, cardHeight: Dp, side: Dp, pointer: Boolean, station: Boolean,
    onCardSelected: (String) -> Unit, artwork: @Composable (String, Modifier) -> Unit,
) {
    val list = rememberLazyListState()
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val scope = rememberCoroutineScope()
    // As on the TV: a new first card (the first plan sorts the stations by use) keeps a lane that was at its start there,
    // instead of the LazyRow following its old first card to the right.
    val laneStart = remember { LaneStart() }
    val firstCardId = cards.firstOrNull()?.id
    SideEffect {
        val atStart = list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0
        if (laneStart.keepAtStart(firstCardId, atStart)) list.requestScrollToItem(0)
    }
    Box(Modifier.fillMaxWidth().hoverable(interaction)) {
        LazyRow(
            state = list,
            contentPadding = PaddingValues(horizontal = side),
            horizontalArrangement = Arrangement.spacedBy(LaneGap),
        ) {
            items(cards, key = { it.id }) { card ->
                val requester = remember(card.id) { FocusRequester() }
                EventCard(card, cardHeight, station, requester, {}, onCardSelected, artwork, Modifier.width(cardWidth))
            }
        }
        if (pointer && hovered && !station) {
            val page = { forward: Boolean ->
                scope.launch {
                    val distance = list.layoutInfo.viewportSize.width * .8f
                    list.animateScrollBy(if (forward) distance else -distance)
                }
                Unit
            }
            if (list.canScrollBackward) LaneArrow(false, Modifier.align(Alignment.CenterStart).padding(start = side / 2)) { page(false) }
            if (list.canScrollForward) LaneArrow(true, Modifier.align(Alignment.CenterEnd).padding(end = side / 2)) { page(true) }
        }
    }
}

/** FigCraft "Weiter (bei Zeiger über der Reihe)": a 36 dp round button with a chevron. */
@Composable
private fun LaneArrow(forward: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        modifier.size(36.dp).clip(CircleShape)
            .background(if (hovered) Color(0xF02A2A2E) else Color(0xE61A1A1B))
            .border(.5.dp, if (hovered) Focus else DesignTokens.Colors.Border, CircleShape)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics { contentDescription = if (forward) "Weiter" else "Zurück" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(12.dp)) {
            val stroke = 1.75.dp.toPx()
            val x0 = size.width * if (forward) .3f else .7f
            val x1 = size.width * if (forward) .7f else .3f
            drawLine(Foreground, Offset(x0, 0f), Offset(x1, size.height / 2), stroke, StrokeCap.Round)
            drawLine(Foreground, Offset(x1, size.height / 2), Offset(x0, size.height), stroke, StrokeCap.Round)
        }
    }
}
