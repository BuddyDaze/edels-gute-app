package app.edelssport.shared.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
)
data class TvFilter(val id: String, val label: String, val icon: TvFilterIcon = TvFilterIcon.ALL)
enum class TvFilterIcon { ALL, FOOTBALL, MOTORSPORT, HANDBALL, HOCKEY, DARTS, WINTER, AMERICAN_FOOTBALL, COMBAT, OTHER }
data class TvRow(val id: String, val title: String, val cards: List<TvCard>, val detail: String? = null)
data class TvCard(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val status: String? = null,
    val artworkKey: String? = null,
    val score: String? = null,
    val badgeArtworkKey: String? = null,
    val home: TvTeam? = null,
    val away: TvTeam? = null,
    val detail: String = "",
    val sender: String = "",
)
data class TvTeam(val name: String, val artworkKey: String? = null)

private val Background = Color(0xFF090909)
private val Surface = Color(0xFF1A1A1B)
private val Foreground = Color(0xFFF4F4F5)
private val Secondary = Color(0xFFC9C9CB)
private val Focus = Color(0xFFFFDB58)
private val Live = Color(0xFFFF5B63)
private val CardScrim = Brush.verticalGradient(listOf(Color(0xAA111113), Color(0x55111113), Color(0xEE111113)))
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
@OptIn(ExperimentalFoundationApi::class)
fun TvHomeScreen(
    state: TvHomeState,
    onFilterSelected: (String) -> Unit,
    onCardSelected: (String) -> Unit,
    onCardFocused: (String) -> Unit,
    artwork: @Composable (String, Modifier) -> Unit,
    onSchedule: () -> Unit,
    onChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val verticalState = rememberLazyListState()
    val targetRow = state.rows.indexOfFirst { row -> row.cards.any { it.id == state.focusedCardId } }
    LaunchedEffect(state.restoreFocusToken) {
        if (targetRow >= 0 && verticalState.layoutInfo.visibleItemsInfo.none { it.index == targetRow + 1 }) {
            verticalState.scrollToItem(targetRow + 1)
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides KeepFocusedItemVisible) {
        BoxWithConstraints(modifier.fillMaxSize().background(Background)) {
            val side = (maxWidth * .05f).coerceAtLeast(24.dp)
            val cardWidth = (maxWidth * .2625f).coerceAtLeast(200.dp)
            val gap = (maxWidth * .0125f).coerceAtLeast(12.dp)
            LazyColumn(state = verticalState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 48.dp)) {
                item(key = "header") {
                    Column(Modifier.padding(start = side, end = side, top = 28.dp, bottom = 22.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            artwork("edels_mark", Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Label("Edels Sport", Foreground, 22, FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Label(state.dateLabel, Secondary, 13, FontWeight.Medium)
                            Spacer(Modifier.width(16.dp))
                            HeaderAction("Sendeplan", onSchedule, state, SCHEDULE_FOCUS_ID)
                            Spacer(Modifier.width(8.dp))
                            HeaderAction("Chat", onChat, state, CHAT_FOCUS_ID)
                        }
                        Spacer(Modifier.height(24.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.filters, key = { it.id }) { filter ->
                                FilterChip(filter, filter.id == state.selectedFilterId) { onFilterSelected(filter.id) }
                            }
                        }
                        state.message?.let {
                            Spacer(Modifier.height(16.dp))
                            Label(it, Secondary, 14)
                        }
                    }
                }
                itemsIndexed(state.rows, key = { _, row -> row.id }) { _, row ->
                    val horizontalState = rememberLazyListState()
                    val targetIndex = row.cards.indexOfFirst { it.id == state.focusedCardId }
                    LaunchedEffect(state.restoreFocusToken) {
                        if (targetIndex >= 0 && horizontalState.layoutInfo.visibleItemsInfo.none { it.index == targetIndex }) {
                            horizontalState.scrollToItem(targetIndex)
                        }
                    }
                    val stationRow = row.id == "stations"
                    Column(Modifier.padding(bottom = 24.dp)) {
                        Row(Modifier.fillMaxWidth().padding(start = side, end = side, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Label(row.title, Foreground, 20, FontWeight.Bold, Modifier.weight(1f))
                            row.detail?.let { Label(it, Secondary, 13, FontWeight.Medium) }
                        }
                        LazyRow(
                            state = horizontalState,
                            contentPadding = PaddingValues(horizontal = side, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            items(row.cards, key = { it.id }) { card ->
                                val requester = remember(card.id) { FocusRequester() }
                                LaunchedEffect(state.restoreFocusToken, card.id) {
                                    if (state.focusedCardId == card.id) requester.requestFocus()
                                }
                                EventCard(card, cardWidth, stationRow, requester, onCardFocused, onCardSelected, artwork)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderAction(text: String, onClick: () -> Unit, state: TvHomeState, id: String) {
    var focused by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    val shape = RoundedCornerShape(6.dp)
    LaunchedEffect(state.restoreFocusToken) {
        if (state.focusedCardId == id) requester.requestFocus()
    }
    Box(
        Modifier.height(32.dp).focusRequester(requester).onFocusChanged { focused = it.isFocused }
            .border(if (focused) 2.dp else 1.dp, if (focused) Focus else Color(0xFF3B3B3D), shape)
            .clip(shape).background(Surface).clickable(onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Label(text, Foreground, 13, FontWeight.Medium) }
}

@Composable
private fun FilterChip(filter: TvFilter, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(6.dp)
    Row(
        Modifier.height(36.dp).onFocusChanged { focused = it.isFocused }
            .border(if (focused) 2.dp else 1.dp, if (focused) Focus else Color(0xFF3B3B3D), shape)
            .clip(shape).background(if (selected) Focus else Surface).clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (selected) Color.Black else Foreground
        FilterIcon(filter.icon, ink)
        Spacer(Modifier.width(6.dp))
        Label(filter.label, ink, 12, if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun FilterIcon(icon: TvFilterIcon, color: Color) {
    Canvas(Modifier.size(13.dp)) {
        fun point(x: Float, y: Float) = Offset(size.width * x, size.height * y)
        fun line(x: Float, y: Float, endX: Float, endY: Float) {
            drawLine(color, point(x, y), point(endX, endY), 1.3.dp.toPx())
        }
        fun ring(radius: Float) {
            drawCircle(color, size.width * radius, style = Stroke(width = 1.3.dp.toPx()))
        }
        when (icon) {
            TvFilterIcon.ALL -> {
                drawCircle(color, size.width * .12f, point(.25f, .25f))
                drawCircle(color, size.width * .12f, point(.75f, .25f))
                drawCircle(color, size.width * .12f, point(.25f, .75f))
                drawCircle(color, size.width * .12f, point(.75f, .75f))
            }
            TvFilterIcon.FOOTBALL -> {
                ring(.43f)
                drawCircle(color, size.width * .15f)
                line(.5f, .38f, .5f, .08f)
                line(.38f, .57f, .17f, .74f)
                line(.62f, .57f, .83f, .74f)
            }
            TvFilterIcon.MOTORSPORT -> {
                ring(.43f)
                line(.14f, .40f, .86f, .40f)
                line(.5f, .44f, .5f, .92f)
            }
            TvFilterIcon.HANDBALL -> {
                ring(.41f)
                drawCircle(color, size.width * .12f)
            }
            TvFilterIcon.HOCKEY -> {
                line(.3f, .1f, .65f, .84f)
                line(.65f, .84f, .95f, .8f)
            }
            TvFilterIcon.DARTS -> {
                ring(.42f)
                ring(.20f)
                drawCircle(color, size.width * .06f)
            }
            TvFilterIcon.WINTER -> {
                line(.5f, .04f, .5f, .96f)
                line(.12f, .25f, .88f, .75f)
                line(.12f, .75f, .88f, .25f)
            }
            TvFilterIcon.AMERICAN_FOOTBALL -> {
                drawOval(
                    color,
                    topLeft = point(.1f, .25f),
                    size = Size(size.width * .8f, size.height * .5f),
                    style = Stroke(width = 1.3.dp.toPx()),
                )
                line(.4f, .35f, .6f, .65f)
            }
            TvFilterIcon.COMBAT -> {
                drawRect(
                    color,
                    topLeft = point(.22f, .28f),
                    size = Size(size.width * .56f, size.height * .48f),
                    style = Stroke(width = 1.4.dp.toPx()),
                )
                line(.22f, .48f, .78f, .48f)
            }
            TvFilterIcon.OTHER -> drawCircle(color, size.width * .25f)
        }
    }
}

@Composable
private fun EventCard(
    card: TvCard,
    width: Dp,
    station: Boolean,
    requester: FocusRequester,
    onFocused: (String) -> Unit,
    onSelected: (String) -> Unit,
    artwork: @Composable (String, Modifier) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(6.dp)
    val size = if (station) Modifier.width(124.dp).height(52.dp) else Modifier.width(width).aspectRatio(16f / 9f)
    Box(
        size
            .focusRequester(requester)
            .onFocusChanged {
                if (it.isFocused && !focused) onFocused(card.id)
                focused = it.isFocused
            }
            .clip(shape).background(Surface).clickable { onSelected(card.id) }
            .semantics {
                contentDescription = listOfNotNull(card.title, card.subtitle, card.status, card.detail, card.sender, card.score)
                    .filter(String::isNotBlank).joinToString(", ")
            },
        contentAlignment = Alignment.Center,
    ) {
        if (station) {
            Label(card.title, Foreground, 15, FontWeight.Bold, Modifier.padding(horizontal = 10.dp))
        } else {
            card.artworkKey?.let { SportArtwork(it, Modifier.fillMaxSize()) }
            Box(Modifier.fillMaxSize().background(CardScrim))
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    card.badgeArtworkKey?.let {
                        artwork(it, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Label(card.subtitle, Foreground, 11, FontWeight.SemiBold, Modifier.weight(1f).padding(end = 4.dp))
                    card.status?.let {
                        val ink = if (it == "Zwischenstand" || it == "Halbzeitstand") Live else Foreground
                        Label(it, ink, 11, FontWeight.Bold, Modifier.background(Background.copy(alpha = .8f), shape).padding(horizontal = 5.dp, vertical = 2.dp))
                    }
                }
                if (card.home != null && card.away != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        Team(card.home, Modifier.weight(1f), artwork)
                        Label(card.score ?: "vs", if (card.score != null) Foreground else Secondary, if (card.score != null) 18 else 11, FontWeight.Bold, Modifier.padding(horizontal = 5.dp))
                        Team(card.away, Modifier.weight(1f), artwork)
                    }
                } else {
                    Label(card.title, Foreground, 18, FontWeight.Bold, Modifier.fillMaxWidth(), maxLines = 2)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Label(card.detail, Foreground, 11, FontWeight.Bold, Modifier.weight(1f).padding(end = 4.dp))
                    Label(card.sender, Secondary, 11, FontWeight.Medium, Modifier.widthIn(max = 100.dp))
                }
            }
        }
        Box(Modifier.matchParentSize().border(if (focused) 2.dp else 1.dp, if (focused) Focus else Color(0xFF404044), shape))
    }
}

@Composable
private fun Team(team: TvTeam, modifier: Modifier, artwork: @Composable (String, Modifier) -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
            if (team.artworkKey != null) ClubArtwork(team.artworkKey, Modifier.fillMaxSize(), artwork)
            else Box(Modifier.size(38.dp).clip(RoundedCornerShape(50)).background(Color(0xFF38383A)), contentAlignment = Alignment.Center) {
                Label(team.name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }, Foreground, 13, FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(5.dp))
        BasicText(team.name, modifier = Modifier.fillMaxWidth(), style = TextStyle(color = Foreground, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Label(text: String, color: Color, size: Int, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier, maxLines: Int = 1) {
    BasicText(text, modifier, style = TextStyle(color = color, fontSize = size.sp, fontWeight = weight), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}
