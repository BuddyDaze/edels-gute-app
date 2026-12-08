package app.edelssport.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun TouchHomeScreen(
    state: TvHomeState,
    onFilterSelected: (String) -> Unit,
    onCardSelected: (String) -> Unit,
    onSchedule: () -> Unit,
    onChat: (() -> Unit)?,
    modifier: Modifier = Modifier,
    artwork: @Composable (String, Modifier) -> Unit = { key, imageModifier -> BundledImage(key, imageModifier) },
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(260.dp),
        modifier = modifier.fillMaxSize().background(Background),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    artwork("edels_mark", Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    Label("Edels Gute App", Foreground, 22, FontWeight.Bold)
                }
                Label(if (state.clockLabel.isEmpty()) state.dateLabel else "${state.dateLabel} | ${state.clockLabel}", Foreground, 18, FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeaderAction("Sendeplan", onSchedule, state, SCHEDULE_FOCUS_ID, 48.dp)
                    onChat?.let { HeaderAction("Chat", it, state, CHAT_FOCUS_ID, 48.dp) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.filters, key = { it.id }) { filter ->
                        FilterChip(filter, filter.id == state.selectedFilterId, 48.dp) {
                            onFilterSelected(filter.id)
                        }
                    }
                }
                state.message?.let { Label(it, Secondary, 14, maxLines = 2) }
            }
        }
        state.rows.forEach { row ->
            item(key = "heading:${row.id}", span = { GridItemSpan(maxLineSpan) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(row.title, Foreground, 19, FontWeight.Bold, Modifier.weight(1f))
                    row.detail?.let { Label(it, Secondary, 13) }
                }
            }
            items(row.cards, key = { "${row.id}:${it.id}" }) { card ->
                val station = row.id == "stations"
                EventCard(
                    card, if (station) 52.dp else 164.dp, station,
                    remember { FocusRequester() }, {}, onCardSelected, artwork, Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
