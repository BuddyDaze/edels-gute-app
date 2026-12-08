package app.edelssport.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.edelssport.shared.Broadcast
import app.edelssport.shared.SportEvent
import app.edelssport.shared.data.ProgrammeState
import app.edelssport.shared.playback.PlaybackRoute
import app.edelssport.shared.playback.selection
import app.edelssport.shared.plannedEnd
import app.edelssport.shared.programmeZone
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** How a broadcast stands against the clock: FigCraft "Sendeplan / Zeile" Zustand=Vorbei | Läuft | Demnächst. */
enum class ScheduleEntryState { PAST, LIVE, UPCOMING }

/** One broadcast as the platform Sendeplan lists it. Labels are ready to show; nothing is cut, long texts wrap. */
data class ScheduleEntry(
    val id: String,
    val start: String,
    /** "bis 23:00", "Ende offen" for a running slot without a known end, else null. */
    val end: String?,
    val competition: String,
    val competitionLogo: String?,
    val title: String,
    /** The plan's "Info / Ersatz" column, e.g. "Ersatz: Edel Mix". */
    val info: String,
    val sender: String,
    val monogram: String,
    val state: ScheduleEntryState,
    val playable: Boolean,
)

/** A day of the plan. [nowAfter] places the "Jetzt" line after that entry (-1 before the first); null on other days. */
data class ScheduleDay(
    val key: String,
    val title: String,
    val chip: String,
    val today: Boolean,
    val entries: List<ScheduleEntry>,
    val nowAfter: Int? = null,
)

data class ScheduleBoard(val days: List<ScheduleDay>, val nowLabel: String, val message: String?)

private val weekdayNames = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")
private val monthNames = listOf(
    "Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember",
)
private val laneName = Regex("""fetz (?:pl|mix(?: \d+)?|\d+)""", RegexOption.IGNORE_CASE)

private fun LocalDateTime.clock() = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
private fun LocalDate.longLabel() = "${weekdayNames[dayOfWeek.ordinal]}, $day. ${monthNames[month.ordinal]}"

/** The published plan grouped by day, with each slot's state at [now] and whether its station can be started. */
fun ProgrammeState.scheduleBoard(now: Instant): ScheduleBoard {
    val programme = programme
    val today = now.toLocalDateTime(programmeZone).date
    val events = programme?.events.orEmpty()
    val live = programme?.live(now).orEmpty().map { it.id }.toSet()
    val clues = SportEvent.all(events)

    fun entry(event: Broadcast): ScheduleEntry {
        val sport = clues[event.id] ?: SportEvent.from(event)
        val competition = matches[event.id]?.competition ?: sport.competition
        val begin = event.start.toLocalDateTime(programmeZone)
        val state = when {
            event.id in live -> ScheduleEntryState.LIVE
            event.start <= now -> ScheduleEntryState.PAST
            else -> ScheduleEntryState.UPCOMING
        }
        val end = event.plannedEnd()?.let { "bis " + it.toLocalDateTime(programmeZone).clock() }
            ?: "Ende offen".takeIf { state == ScheduleEntryState.LIVE }
        // "Fetz HP" carries its lane in the info column; the lane is the station a viewer picks.
        val info = event.info.trim()
        val lane = info.takeIf { event.sender.equals("Fetz HP", true) && laneName.matches(it) }
        val sender = lane ?: event.sender.ifBlank { "Sender offen" }
        val route = selection(event.id)?.route
        return ScheduleEntry(
            id = event.id,
            start = (if (event.approximate) "ca. " else "") + begin.clock(),
            end = end,
            competition = competition?.label ?: sport.sport.label,
            competitionLogo = competition?.logo,
            title = event.title,
            info = info.takeUnless { lane != null || laneName.matches(it) || it.equals(event.title, true) }.orEmpty(),
            sender = sender,
            monogram = stationMonogram(sender),
            state = state,
            playable = route != null && route != PlaybackRoute.Unavailable,
        )
    }

    val days = events.sortedBy { it.start }.groupBy { it.start.toLocalDateTime(programmeZone).date }
        .entries.sortedBy { it.key }.map { (date, slots) ->
            val isToday = date == today
            ScheduleDay(
                key = date.toString(),
                title = date.longLabel(),
                chip = if (isToday) "Heute" else weekdayNames[date.dayOfWeek.ordinal],
                today = isToday,
                entries = slots.map(::entry),
                nowAfter = if (isToday) slots.indexOfLast { it.start <= now } else null,
            )
        }
    return ScheduleBoard(days, "Jetzt · " + now.toLocalDateTime(programmeZone).clock(), scheduleMessage(scheduleStatus(now)))
}

private sealed interface ScheduleLine {
    val key: String
    data class Day(val day: ScheduleDay) : ScheduleLine { override val key get() = "day:${day.key}" }
    data class Entry(val entry: ScheduleEntry) : ScheduleLine { override val key get() = "entry:${entry.id}" }
    data class Now(val day: String) : ScheduleLine { override val key get() = "now:$day" }
}

/**
 * FigCraft "Plattformen · Sendeplan": heading, one chip per day, then the days with their slots. From 720 dp of content
 * the rows are "Breit" (time, programme, info, station, live mark side by side), below that "Schmal". A row whose station
 * has a player starts it with a click or tap ([onPlay] gets the broadcast id); [focusEntryId] scrolls back to a row.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlatformScheduleScreen(
    board: ScheduleBoard,
    metrics: PlatformMetrics,
    onPlay: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    focusEntryId: String? = null,
    artwork: @Composable (String, Modifier) -> Unit = { key, imageModifier -> BundledImage(key, imageModifier) },
) {
    val lines = remember(board) {
        board.days.flatMap { day ->
            buildList {
                add(ScheduleLine.Day(day))
                if (day.nowAfter == -1) add(ScheduleLine.Now(day.key))
                day.entries.forEachIndexed { index, entry ->
                    add(ScheduleLine.Entry(entry))
                    if (day.nowAfter == index) add(ScheduleLine.Now(day.key))
                }
            }
        }
    }
    // The heading and the day chips come first in the list, so the plan's lines start at index 2.
    val firstLine = 2
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val shownDay by remember(lines) {
        derivedStateOf {
            val top = (list.firstVisibleItemIndex - firstLine).coerceAtLeast(0)
            lines.take(top + 1).lastOrNull { it is ScheduleLine.Day }?.let { (it as ScheduleLine.Day).day.key }
        }
    }
    LaunchedEffect(focusEntryId, lines) {
        val index = lines.indexOfFirst { it is ScheduleLine.Entry && it.entry.id == focusEntryId }
        if (index >= 0) list.scrollToItem(index + firstLine)
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val width = maxWidth - metrics.side * 2
        val wide = width >= 720.dp
        // The info column takes 220 dp where there is room; narrower wide rows show it under the title.
        val infoWidth = if (width >= 1000.dp) 220.dp else null
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(start = metrics.side, end = metrics.side, top = metrics.top, bottom = metrics.bottom),
        ) {
            // FigCraft "Inhalt": head, day chips and list 16 pt apart under a pointer, 14 pt on touch screens.
            val blockGap = if (metrics.pointer) 16.dp else 14.dp
            item(key = "head") {
                Column(Modifier.fillMaxWidth().padding(bottom = blockGap)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label("Sendeplan", Foreground, 18, FontWeight.Bold, Modifier.weight(1f))
                        // FigCraft "Hinweis" on wide screens: a click under a pointer, a tap on tablets.
                        if (wide && onPlay != null) {
                            Label(
                                if (metrics.pointer) "Ein Klick auf eine Sendung startet ihren Sender." else "Tippen auf eine Sendung startet ihren Sender.",
                                Secondary, 14, FontWeight.Medium,
                            )
                        }
                    }
                    board.message?.let {
                        Spacer(Modifier.height(6.dp))
                        Label(it, Secondary, 12, FontWeight.Medium, maxLines = 3)
                    }
                }
            }
            item(key = "days") {
                FlowRow(
                    Modifier.fillMaxWidth().padding(bottom = blockGap),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    board.days.forEach { day ->
                        DayChip(day.chip, day.key == (shownDay ?: board.days.firstOrNull()?.key), metrics.chipHeight) {
                            val index = lines.indexOfFirst { it is ScheduleLine.Day && it.day.key == day.key }
                            if (index >= 0) scope.launch { list.animateScrollToItem(index + firstLine) }
                        }
                    }
                }
            }
            if (board.days.isEmpty()) item(key = "empty") {
                Label(
                    if (board.message == null) "Im Sendeplan steht gerade nichts." else "Sobald der Sendeplan da ist, steht er hier.",
                    Secondary, 14, FontWeight.Medium, Modifier.padding(top = 12.dp), maxLines = 3,
                )
            }
            lines.forEach { line ->
                item(key = line.key) {
                    when (line) {
                        is ScheduleLine.Day -> DayHeading(line.day)
                        is ScheduleLine.Now -> NowLine(board.nowLabel)
                        is ScheduleLine.Entry -> EntryRow(line.entry, wide, infoWidth, metrics.pointer, onPlay, artwork)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayChip(text: String, selected: Boolean, height: Dp, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.height(height).onFocusChanged { focused = it.isFocused }
            .interactiveSurface(
                interaction, focused, true, RoundedCornerShape(DesignTokens.Shape.ChipRadius),
                if (selected) Foreground else DesignTokens.Colors.ChipSurface, onClick, filled = selected,
            )
            .semantics { contentDescription = text + if (selected) ", ausgewählt" else "" }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Label(text, if (selected) DesignTokens.Inhalt.PrimaerInvertiert else DesignTokens.Inhalt.Primaer, 12, FontWeight.Bold)
    }
}

/** FigCraft "Sendeplan / Tag": the date in Bold 20 and, for today, the "Heute" pill. */
@Composable
private fun DayHeading(day: ScheduleDay) {
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Label(day.title, Foreground, 20, FontWeight.Bold, Modifier.weight(1f, fill = false), maxLines = 2)
        if (day.today) {
            Box(Modifier.clip(RoundedCornerShape(4.dp)).background(DesignTokens.Colors.ChipSurface).padding(horizontal = 7.dp, vertical = 3.dp)) {
                Label("Heute", Foreground, 12, FontWeight.Bold)
            }
        }
    }
}

/** FigCraft "Sendeplan / Jetzt": the clock and a 1 dp line in the live red between what has begun and what is next. */
@Composable
private fun NowLine(label: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Label(label, DesignTokens.Colors.Live, 12, FontWeight.Bold)
        Box(Modifier.weight(1f).height(1.dp).background(DesignTokens.Colors.Live))
    }
}

@Composable
private fun EntryRow(
    entry: ScheduleEntry,
    wide: Boolean,
    infoWidth: Dp?,
    pointer: Boolean,
    onPlay: ((String) -> Unit)?,
    artwork: @Composable (String, Modifier) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }
    val playable = entry.playable && onPlay != null
    val shape = RoundedCornerShape(DesignTokens.Shape.TileRadius)
    // Blue marks focus and, under a pointer, the row a click would start; a running slot sits on the surface tone.
    val framed = focused || (pointer && hovered && playable)
    val past = entry.state == ScheduleEntryState.PAST
    val row = Modifier.padding(top = 2.dp).fillMaxWidth()
        .graphicsLayer { val scale = if (pressed && playable) .99f else 1f; scaleX = scale; scaleY = scale }
        .clip(shape)
        .background(if (entry.state == ScheduleEntryState.LIVE) Surface else Color.Transparent)
        .then(if (framed) Modifier.border(1.5.dp, Focus, shape) else Modifier)
        .onFocusChanged { focused = it.isFocused }
        .hoverable(interaction)
        .then(
            if (playable) Modifier.clickable(interactionSource = interaction, indication = null) { onPlay(entry.id) }
            else Modifier.focusable(interactionSource = interaction)
        )
        .semantics {
            contentDescription = listOfNotNull(
                entry.start, entry.end, entry.competition, entry.title, entry.info.ifBlank { null }, entry.sender,
                "läuft".takeIf { entry.state == ScheduleEntryState.LIVE }, "Sender starten".takeIf { playable },
            ).joinToString(", ")
        }
        .padding(12.dp)
    val strong = if (past) Secondary else Foreground
    if (wide) {
        Row(row, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Times(entry, Modifier.width(88.dp), 18, 13, strong)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Competition(entry, 13, past, artwork)
                Label(entry.title, strong, 17, FontWeight.Bold, maxLines = 4)
                if (infoWidth == null && entry.info.isNotBlank()) Label(entry.info, Secondary, 13, FontWeight.Medium, maxLines = 3)
            }
            infoWidth?.let { Label(entry.info, Secondary, 13, FontWeight.Medium, Modifier.width(it), maxLines = 3) }
            Row(Modifier.width(130.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StationMark(entry.monogram, 20.dp, 11, past)
                Label(entry.sender, strong, 14, FontWeight.Bold, maxLines = 2)
            }
            Box(Modifier.width(60.dp), contentAlignment = Alignment.CenterEnd) {
                if (entry.state == ScheduleEntryState.LIVE) LiveMark()
            }
        }
    } else {
        Row(row, verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Times(entry, Modifier.width(68.dp), 15, 12, strong)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Competition(entry, 12, past, artwork) }
                    if (entry.state == ScheduleEntryState.LIVE) LiveMark()
                }
                Label(entry.title, strong, 16, FontWeight.Bold, maxLines = 4)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    StationMark(entry.monogram, 18.dp, 10, past)
                    Label(entry.sender, strong, 13, FontWeight.Bold, maxLines = 2)
                    if (entry.info.isNotBlank()) Label(entry.info, Secondary, 12, FontWeight.Medium, Modifier.weight(1f), maxLines = 3)
                }
            }
        }
    }
}

@Composable
private fun Times(entry: ScheduleEntry, modifier: Modifier, startSize: Int, endSize: Int, color: Color) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Label(entry.start, color, startSize, FontWeight.Bold, maxLines = 2)
        entry.end?.let { Label(it, Secondary, endSize, FontWeight.Medium, maxLines = 2) }
    }
}

/** The league emblem on its light plate (as on the cards), then the competition or sport in Bold. */
@Composable
private fun Competition(entry: ScheduleEntry, size: Int, past: Boolean, artwork: @Composable (String, Modifier) -> Unit) {
    Row(
        Modifier.alpha(if (past) .6f else 1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        entry.competitionLogo?.let { logo ->
            Box(
                Modifier.height(14.5.dp).clip(RoundedCornerShape(2.5.dp)).background(DesignTokens.Colors.LogoPlate)
                    .padding(horizontal = 2.dp, vertical = 1.5.dp),
                contentAlignment = Alignment.Center,
            ) { artwork(logo, Modifier.size(14.dp, 11.5.dp)) }
        }
        Label(entry.competition, Secondary, size, FontWeight.Bold, maxLines = 2)
    }
}

/** FigCraft "Kürzel": the station's short mark on the badge tone ("1" for Fetz 1, "EM" for Edel Mix). */
@Composable
private fun StationMark(text: String, extent: Dp, size: Int, past: Boolean) {
    Box(
        Modifier.alpha(if (past) .6f else 1f).height(extent).widthIn(min = extent).clip(RoundedCornerShape(4.dp))
            .background(DesignTokens.Colors.Badge).padding(horizontal = extent / 4),
        contentAlignment = Alignment.Center,
    ) { Label(text, Foreground, size, FontWeight.Bold) }
}
