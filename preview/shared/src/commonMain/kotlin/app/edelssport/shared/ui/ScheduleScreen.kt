package app.edelssport.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.edelssport.shared.data.ProgrammeState
import app.edelssport.shared.playback.PlaybackRoute
import app.edelssport.shared.playback.selection
import kotlin.time.Instant

/**
 * The published plan as a table. A row whose station has a player starts it on OK or a click ([onPlay] gets the
 * broadcast id, as a home card would pass it); rows without one stay readable but do nothing. [focusEventId] puts
 * the focus back on the row a player was opened from.
 */
@Composable
fun ScheduleScreen(
    state: ProgrammeState,
    now: Instant,
    close: () -> Unit,
    compact: Boolean = false,
    requestInitialFocus: Boolean = false,
    onPlay: ((String) -> Unit)? = null,
    focusEventId: String? = null,
) {
    val status = scheduleMessage(state.scheduleStatus(now))
    if (!compact) {
        // The TV page shares the start page's frame and header; the key hint sits above the table.
        TvPanel("Sendeplan", status, close, requestInitialFocus = requestInitialFocus && focusEventId == null) {
            ScheduleTable(state, now, compact, onPlay, focusEventId, if (onPlay != null) "OK startet den Sender der markierten Sendung." else null)
        }
        return
    }
    val returnFocus = remember { FocusRequester() }
    val font = appFont()
    Column(Modifier.fillMaxSize().background(Background).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicText("Sendeplan", Modifier.weight(1f), TextStyle(Foreground, 22.sp, fontFamily = font, fontWeight = FontWeight.Bold))
            var focused by remember { mutableStateOf(false) }
            val interaction = remember { MutableInteractionSource() }
            Row(
                Modifier.height(26.dp).focusRequester(returnFocus).onFocusChanged { focused = it.isFocused }
                    .interactiveSurface(interaction, focused, true, RoundedCornerShape(DesignTokens.Shape.ChipRadius), DesignTokens.Colors.ChipSurface, close)
                    .padding(horizontal = 8.5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) { Label("Zurück", DesignTokens.Inhalt.Primaer, 12, FontWeight.Bold) }
        }
        status?.let {
            BasicText(it, Modifier.padding(vertical = 10.dp), TextStyle(Secondary, 12.sp, fontFamily = font, fontWeight = FontWeight.Medium))
        }
        ScheduleTable(state, now, compact, onPlay, focusEventId, null)
    }
    LaunchedEffect(requestInitialFocus) { if (requestInitialFocus && focusEventId == null) returnFocus.requestFocus() }
}

@Composable
private fun ScheduleTable(
    state: ProgrammeState, now: Instant, compact: Boolean, onPlay: ((String) -> Unit)?, focusEventId: String?, hint: String?,
) {
    val font = appFont()
    val text = TextStyle(Foreground, 14.sp, fontFamily = font, fontWeight = FontWeight.Medium)
    val programme = state.programme
    run {
        hint?.let { BasicText(it, Modifier.padding(top = 8.dp), text.copy(color = Secondary, fontSize = 12.sp)) }
        val entries = programme?.rows.orEmpty()
        if (entries.isNotEmpty()) {
            // The table header is row -1, so plan row i keeps its index for Programme.eventAt(i).
            val rows = if (compact) entries.withIndex().toList() else listOf(IndexedValue(-1, listOf("Uhrzeit", "Sender", "Veranstaltung", "Info / Ersatz"))) + entries.withIndex()
            val list = rememberLazyListState()
            val target = remember(focusEventId, programme) {
                focusEventId?.let { id -> entries.indices.firstOrNull { programme?.eventAt(it)?.id == id } }
            }
            LaunchedEffect(target) { target?.let { list.scrollToItem(if (compact) it else it + 1) } }
            LazyColumn(Modifier.padding(top = 12.dp).fillMaxWidth(), state = list) {
                itemsIndexed(rows, key = { _, row -> row.index }) { position, (index, cells) ->
                    val event = programme?.eventAt(index)
                    val playable = onPlay != null && event != null &&
                        state.selection(event.id)?.route.let { it != null && it != PlaybackRoute.Unavailable }
                    var focused by remember { mutableStateOf(false) }
                    val requester = remember { FocusRequester() }
                    LaunchedEffect(target, index) { if (target == index) runCatching { requester.requestFocus() } }
                    val shape = RoundedCornerShape(DesignTokens.Shape.ChipRadius)
                    val row = Modifier.fillMaxWidth()
                        .background(if (position % 2 == 1) Surface else Background, shape)
                        .then(if (focused) Modifier.border(1.5.dp, Focus, shape) else Modifier)
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                    val select = Modifier.focusRequester(requester).onFocusChanged { focused = it.isFocused }
                        .then(
                            if (playable) Modifier.clickable { onPlay?.invoke(event!!.id) }
                            else Modifier.focusable(enabled = index >= 0)
                        )
                        .semantics { if (playable) contentDescription = cells.filter(String::isNotBlank).joinToString(", ") + ", Sender starten" }
                    if (compact) {
                        Column(select.then(row)) {
                            val title = cells.getOrNull(2).orEmpty().ifBlank { cells.firstOrNull().orEmpty() }
                            val detail = cells.filterIndexed { column, value -> column != 2 && value.isNotBlank() && value != title }
                            BasicText(title, style = text.copy(fontWeight = FontWeight.Bold))
                            if (detail.isNotEmpty()) BasicText(detail.joinToString(" · "), style = text.copy(color = Secondary))
                        }
                    } else {
                        Row(select.then(row), verticalAlignment = Alignment.CenterVertically) {
                            cells.forEachIndexed { column, value ->
                                val style = when {
                                    index < 0 -> text.copy(color = Secondary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    // The station is what OK starts: bright where a player exists, muted where not.
                                    column == 1 -> text.copy(color = if (playable) Foreground else Secondary, fontWeight = if (playable) FontWeight.Bold else FontWeight.Medium)
                                    column == 2 -> text.copy(fontWeight = FontWeight.Bold)
                                    column == 3 -> text.copy(color = Secondary)
                                    else -> text
                                }
                                BasicText(value, Modifier.weight(if (column == 2) 2.7f else 1f).padding(end = 8.dp), style)
                            }
                        }
                    }
                    if (!compact) Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}
