package app.edelssport.shared.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import app.edelssport.shared.data.ProgrammeState
import kotlin.time.Instant

/** What the Wiedergabe page shows: the broadcast or station that plays, and the other broadcasts on air now. */
data class PlaybackView(val current: TvCard, val others: List<TvCard>)

/**
 * The page for [id], a home card or Sendeplan entry ("station:…" for a station tile). A station shows what it airs now,
 * if the plan knows it, and otherwise only its name. Null when the plan no longer knows the entry.
 */
fun ProgrammeState.playbackView(id: String, now: Instant): PlaybackView? {
    val board = tvHome(now, "all")
    val events = board.rows.filter { it.id != "stations" }.flatMap { it.cards }
    val airing = board.rows.firstOrNull { it.id == "airing" }?.cards.orEmpty()
    val station = id.removePrefix("station:").takeIf { id.startsWith("station:") }
    val source = events.firstOrNull { it.id == id }
        ?: station?.let { name -> airing.firstOrNull { it.sender.trim().equals(name.trim(), ignoreCase = true) } }
    val current = when {
        source != null && station == null -> source
        source != null -> source.copy(id = id)
        station != null -> TvCard(id, station, live = true, sender = station)
        else -> return null
    }
    return PlaybackView(current, airing.filter { it.id != id && it.id != source?.id })
}

/** The sidebar's two views (FigCraft "Wiedergabe / Seitenleiste", Ansicht=Chat | Läuft gerade). */
enum class SidePanel { CHAT, LIVE }

private val PanelFill = DesignTokens.Colors.ChipSurface
private val PanelLine = DesignTokens.Colors.Border
private val PageFill = DesignTokens.Colors.CardBase
private val SelectedWash = Color(0x1AFFFFFF)
private val HoverWash = Color(0x0DFFFFFF)
private val Hairline = Color(0x14FFFFFF)
private val Mark = DesignTokens.Inhalt.Primaer
private const val ChatSource = "stube-sport.chatango.com"

/**
 * FigCraft "Plattformen · Wiedergabe": the platform's frame with a back button, the picture, what plays, and the chat or
 * the other live broadcasts beside it (wide screens) or under it (phones). [video] and [chat] hold the platform's own
 * player and the embedded chat page; their defaults are the still and the empty page the design shows. [panel] null
 * hides the sidebar on wide screens; phones always show it. A card in "Läuft gerade" calls [onSelect]. [send] is the
 * platform's button that hands the broadcast to an Apple TV or a Chromecast (see [SendButton]); null where the broadcast
 * can't be sent, and then the page shows none. [onFullscreen] puts the picture over the whole screen (see
 * [FullscreenButton]); null where the host can't, and then the page shows no button for it.
 */
@Composable
fun PlatformPlaybackPage(
    family: PlatformFamily,
    view: PlaybackView,
    status: String?,
    panel: SidePanel?,
    onPanel: (SidePanel?) -> Unit,
    onBack: () -> Unit,
    onSection: (AppSection) -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    titleBarInset: Dp = 0.dp,
    dragArea: @Composable (@Composable () -> Unit) -> Unit = { it() },
    artwork: @Composable (String, Modifier) -> Unit = { key, imageModifier -> BundledImage(key, imageModifier) },
    video: @Composable (Modifier) -> Unit = { PlaybackPlaceholder(view.current, it) },
    chat: @Composable (Modifier) -> Unit = { PlaybackPlaceholder(null, it) },
    send: (@Composable (Modifier) -> Unit)? = null,
    onFullscreen: (() -> Unit)? = null,
    mac: MacNav? = null,
) {
    PlatformScaffold(
        family = family,
        section = AppSection.PROGRAMME,
        status = status,
        onSection = { if (it == AppSection.PROGRAMME) onBack() else onSection(it) },
        // "Weißer Chat-Knopf = Chat sichtbar": the button shows the chat, or hides the sidebar while the chat is in it.
        onChat = { onPanel(if (panel == SidePanel.CHAT) null else SidePanel.CHAT) },
        modifier = modifier,
        titleBarInset = titleBarInset,
        dragArea = dragArea,
        artwork = artwork,
        onBack = onBack.takeIf { mac == null },
        chatActive = panel == SidePanel.CHAT,
        mac = mac?.let { MacNav(it.page, it.onPage, true) },
    ) { metrics ->
        if (metrics.compactHeight) SidewaysPlayback(view, panel, onPanel, onBack, onSelect, metrics, video, chat, send, onFullscreen)
        else if (metrics.wide) Row(Modifier.fillMaxSize()) {
            BoxWithConstraints(
                Modifier.weight(1f).fillMaxHeight()
                    .padding(start = metrics.side, top = metrics.top, end = metrics.end, bottom = metrics.bottom),
            ) {
                // The picture fills the column at 16:9 and gives way in height so that what plays stays in view.
                val byHeight = (maxHeight - metrics.sectionGap - InfoHeight) * (16f / 9f)
                val width = min(maxWidth, byHeight.coerceAtLeast(maxWidth * .4f))
                Column(verticalArrangement = Arrangement.spacedBy(metrics.sectionGap)) {
                    Box(Modifier.width(width).aspectRatio(16f / 9f).clip(RoundedCornerShape(6.dp)).background(Color.Black)) {
                        video(Modifier.fillMaxSize())
                    }
                    PlaybackInfo(view.current, compact = false, artwork, send, onFullscreen, Modifier.width(width))
                }
            }
            // On the Mac the sidebar stays; its house button replaces the close button and leads home.
            if (panel != null || mac != null) Sidebar(
                view, panel ?: SidePanel.CHAT, onPanel, onSelect, chat, closable = true,
                Modifier.width(340.dp).fillMaxHeight().leftHairline(),
                head = PaddingSet(12.dp, 12.dp, 12.dp, 7.dp), note = PaddingSet(14.dp, 0.dp, 12.dp, 8.dp),
                // Mac and web end the sidebar at the window edge; tablets keep their bottom margin under it too.
                frame = PaddingSet(12.dp, 0.dp, 12.dp, if (metrics.pointer) 12.dp else 12.dp + metrics.bottom),
                onHome = onBack.takeIf { mac != null },
            )
        } else Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)) { video(Modifier.fillMaxSize()) }
            PlaybackInfo(
                view.current, compact = true, artwork, send, onFullscreen,
                Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 4.dp),
            )
            Sidebar(
                view, panel ?: SidePanel.CHAT, onPanel, onSelect, chat, closable = false,
                Modifier.weight(1f).fillMaxWidth(),
                head = PaddingSet(16.dp, 8.dp, 16.dp, 7.dp), note = PaddingSet(18.dp, 0.dp, 16.dp, 8.dp),
                frame = PaddingSet(16.dp, 0.dp, 16.dp, metrics.bottom),
            )
        }
    }
}

/**
 * Phones and handhelds held sideways: the picture as large as the height allows, what plays on one line above it beside
 * the back button, and the chat or the other live broadcasts in a column on the right. Hidden, the column gives its room
 * back and a Chat chip on the line brings it back. No navigation bar while something plays; system Back works as ever.
 */
@Composable
private fun SidewaysPlayback(
    view: PlaybackView, panel: SidePanel?, onPanel: (SidePanel?) -> Unit, onBack: () -> Unit, onSelect: (String) -> Unit,
    metrics: PlatformMetrics,
    video: @Composable (Modifier) -> Unit, chat: @Composable (Modifier) -> Unit, send: (@Composable (Modifier) -> Unit)?,
    onFullscreen: (() -> Unit)?,
) {
    val bottom = metrics.bottom.coerceAtLeast(12.dp)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sidebarWidth = min(320.dp, maxWidth * .4f)
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Row(
                    Modifier.fillMaxWidth().height(52.dp).padding(start = 4.dp, end = metrics.side),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundBack(onBack, material = true)
                    Spacer(Modifier.width(4.dp))
                    NowLine(view.current, Modifier.weight(1f))
                    // Sideways the send and fullscreen buttons take the height of the chips on this line.
                    onFullscreen?.let {
                        Spacer(Modifier.width(8.dp))
                        FullscreenButton(it, Modifier.size(36.dp))
                    }
                    send?.let {
                        Spacer(Modifier.width(8.dp))
                        it(Modifier.size(36.dp))
                    }
                    if (panel == null) {
                        Spacer(Modifier.width(8.dp))
                        ChatChip { onPanel(SidePanel.CHAT) }
                    }
                }
                BoxWithConstraints(
                    Modifier.weight(1f).fillMaxWidth().padding(start = metrics.side, end = metrics.side, bottom = bottom),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val width = min(maxWidth, maxHeight * (16f / 9f))
                    Box(Modifier.width(width).aspectRatio(16f / 9f).clip(RoundedCornerShape(6.dp)).background(Color.Black)) {
                        video(Modifier.fillMaxSize())
                    }
                }
            }
            if (panel != null) Sidebar(
                view, panel, onPanel, onSelect, chat, closable = true,
                Modifier.width(sidebarWidth).fillMaxHeight().leftHairline(),
                head = PaddingSet(12.dp, 7.dp, 12.dp, 6.dp), note = PaddingSet(14.dp, 0.dp, 12.dp, 6.dp),
                frame = PaddingSet(12.dp, 0.dp, 12.dp, bottom),
            )
        }
    }
}

/** What plays, in one line: Live, the pairing (short forms when tight) and the station. */
@Composable
private fun NowLine(card: TvCard, modifier: Modifier) {
    Row(modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        if (card.live) {
            LiveMark()
            Spacer(Modifier.width(8.dp))
        }
        PairingTitle(card, 16, Modifier.weight(1f, fill = false))
        if (card.sender.isNotBlank() && card.sender != card.title) {
            Spacer(Modifier.width(8.dp))
            Label("·", Secondary, 14, FontWeight.Medium)
            Spacer(Modifier.width(8.dp))
            StationMark(card.sender)
        }
    }
}

/** Brings the hidden chat column back on sideways screens; the chip of the bars, 36 dp for fingers. */
@Composable
private fun ChatChip(onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier.height(36.dp).onFocusChanged { focused = it.isFocused }
            .interactiveSurface(
                interaction, focused, true, RoundedCornerShape(DesignTokens.Shape.ChipRadius), DesignTokens.Colors.ChipSurface, onClick,
            )
            .semantics { contentDescription = "Chat einblenden"; role = Role.Button }
            .padding(start = 10.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeaderIconMark(HeaderIcon.CHAT, DesignTokens.Inhalt.Primaer, 16.dp)
        Spacer(Modifier.width(6.dp))
        Label("Chat", DesignTokens.Inhalt.Primaer, 13, FontWeight.Bold)
    }
}

/** Height of FigCraft "Wiedergabe / Sendungsinfo" on wide screens (164 px). */
private val InfoHeight = 82.dp

private data class PaddingSet(val start: Dp, val top: Dp, val end: Dp, val bottom: Dp)

private fun Modifier.padding(set: PaddingSet) = padding(start = set.start, top = set.top, end = set.end, bottom = set.bottom)

private fun Modifier.leftHairline() = drawBehind {
    val x = .5.dp.toPx() / 2
    drawLine(Hairline, Offset(x, 0f), Offset(x, size.height), .5.dp.toPx())
}

/**
 * FigCraft "Wiedergabe / Sendungsinfo": competition, the pairing between both crests, and Live · since/until · station.
 * Phones set the pairing in 20 instead of 24 and the crests at 26 instead of 30. No scores (decision of 7 Dec 2026).
 * The fullscreen and send buttons, where there are any, close the block on the right.
 */
@Composable
private fun PlaybackInfo(
    card: TvCard, compact: Boolean, artwork: @Composable (String, Modifier) -> Unit, send: (@Composable (Modifier) -> Unit)?,
    onFullscreen: (() -> Unit)?, modifier: Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        PlaybackFacts(card, compact, artwork, Modifier.weight(1f))
        onFullscreen?.let {
            Spacer(Modifier.width(12.dp))
            FullscreenButton(it, Modifier.size(SendSize))
        }
        send?.let {
            Spacer(Modifier.width(12.dp))
            it(Modifier.size(SendSize))
        }
    }
}

@Composable
private fun PlaybackFacts(card: TvCard, compact: Boolean, artwork: @Composable (String, Modifier) -> Unit, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        if (card.subtitle.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
            if (card.badgeArtworkKey != null) {
                Box(
                    Modifier.height(14.5.dp).clip(RoundedCornerShape(2.5.dp)).background(DesignTokens.Colors.LogoPlate)
                        .padding(horizontal = 2.dp, vertical = 1.5.dp),
                    contentAlignment = Alignment.Center,
                ) { artwork(card.badgeArtworkKey, Modifier.size(14.dp, 11.5.dp)) }
                Spacer(Modifier.width(6.dp))
            } else card.icon?.let {
                FilterIcon(it, Mark, 14.dp)
                Spacer(Modifier.width(6.dp))
            }
            Label(card.subtitle, Secondary, 13, FontWeight.Bold)
        }
        val crest = if (compact) 26.dp else 30.dp
        Row(verticalAlignment = Alignment.CenterVertically) {
            card.home?.artworkKey?.let {
                ClubArtwork(it, Modifier.size(crest), artwork)
                Spacer(Modifier.width(8.dp))
            }
            PairingTitle(card, if (compact) 20 else 24, Modifier.weight(1f, fill = false))
            card.away?.artworkKey?.let {
                Spacer(Modifier.width(8.dp))
                ClubArtwork(it, Modifier.size(crest), artwork)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (card.live) {
                LiveMark()
                Spacer(Modifier.width(8.dp))
            }
            if (card.detail.isNotBlank()) Label(card.detail, Secondary, 14, FontWeight.Medium)
            if (card.sender.isNotBlank()) {
                if (card.detail.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Label("·", Secondary, 14, FontWeight.Medium)
                    Spacer(Modifier.width(8.dp))
                }
                StationMark(card.sender)
            }
        }
    }
}

/** The pairing in full when it fits on one line, otherwise with the teams' catalogue short forms ("Man City"). */
@Composable
private fun PairingTitle(card: TvCard, size: Int, modifier: Modifier) {
    val style = TextStyle(color = Foreground, fontSize = size.sp, fontWeight = FontWeight.Bold, fontFamily = appFont())
    val home = card.home
    val away = card.away
    if (home == null || away == null) {
        BasicText(card.title, modifier, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val full = "${home.name} – ${away.name}"
        val short = "${home.shortName ?: home.name} – ${away.shortName ?: away.name}"
        val text = if (measurer.measure(full, style, maxLines = 1).size.width > constraints.maxWidth) short else full
        BasicText(text, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** FigCraft "Sender": the station's short mark on a 20 dp tile, then its name. */
@Composable
private fun StationMark(name: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val mark = stationMonogram(name)
        if (mark.isNotBlank() && !mark.equals(name, ignoreCase = true)) {
            Box(
                Modifier.height(20.dp).width(20.dp).clip(RoundedCornerShape(4.dp)).background(DesignTokens.Colors.Badge),
                contentAlignment = Alignment.Center,
            ) { Label(mark, Foreground, 11, FontWeight.Bold) }
            Spacer(Modifier.width(5.dp))
        }
        Label(name, Foreground, 14, FontWeight.Medium)
    }
}

/**
 * FigCraft "Wiedergabe / Seitenleiste": the Chat | Läuft gerade switch (with the close button on wide screens), a note,
 * and the embedded chat page or the list of the other live broadcasts.
 */
@Composable
private fun Sidebar(
    view: PlaybackView, panel: SidePanel, onPanel: (SidePanel?) -> Unit, onSelect: (String) -> Unit,
    chat: @Composable (Modifier) -> Unit, closable: Boolean, modifier: Modifier,
    head: PaddingSet, note: PaddingSet, frame: PaddingSet, onHome: (() -> Unit)? = null,
) {
    Column(modifier.background(Background)) {
        Row(Modifier.fillMaxWidth().padding(head), verticalAlignment = Alignment.CenterVertically) {
            Switch(panel, onPanel, Modifier.weight(1f))
            if (closable) {
                Spacer(Modifier.width(8.dp))
                if (onHome != null) HomeButton(onHome) else CloseButton { onPanel(null) }
            }
        }
        val others = view.others.size
        Label(
            when {
                panel == SidePanel.CHAT -> "Sportchat der Edels Stube · öffentlicher Raum"
                others == 0 -> "Gerade läuft nichts anderes"
                others == 1 -> "1 weitere Sendung live"
                else -> "$others weitere Sendungen live"
            },
            Secondary, 11, FontWeight.Medium, Modifier.padding(note),
        )
        Box(Modifier.weight(1f).fillMaxWidth().padding(frame)) {
            if (panel == SidePanel.CHAT) {
                Box(Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)).background(PageFill)) { chat(Modifier.fillMaxSize()) }
            } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                view.others.forEach { LiveEntry(it) { onSelect(it.id) } }
            }
        }
    }
}

@Composable
private fun Switch(panel: SidePanel, onPanel: (SidePanel?) -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(11.dp)
    Row(modifier.height(38.dp).clip(shape).background(PanelFill).border(1.dp, PanelLine, shape).padding(3.dp)) {
        listOf(SidePanel.CHAT to "Chat", SidePanel.LIVE to "Läuft gerade").forEach { (target, label) ->
            val selected = panel == target
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp))
                    .background(if (selected) SelectedWash else Color.Transparent)
                    .clickable { onPanel(target) }
                    .semantics { this.selected = selected; role = Role.Tab },
                contentAlignment = Alignment.Center,
            ) { Label(label, if (selected) Focus else Foreground, 13, FontWeight.Bold) }
        }
    }
}

/** Closes the player and leads back to the start page: the square of "Ausblenden" with a house. */
@Composable
private fun HomeButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        Modifier.size(38.dp).clip(shape).background(PanelFill).border(1.dp, PanelLine, shape).clickable(onClick = onClick)
            .semantics { contentDescription = "Zurück zur Startseite"; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) { HouseMark(Mark, 18.dp) }
}

/** FigCraft "Ausblenden": hides the sidebar, the picture takes its room. */
@Composable
private fun CloseButton(onClick: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        Modifier.size(38.dp).clip(shape).background(PanelFill).border(1.dp, PanelLine, shape).clickable(onClick = onClick)
            .semantics { contentDescription = "Seitenleiste ausblenden"; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(10.dp)) {
            val stroke = 1.5.dp.toPx()
            drawLine(Mark, Offset.Zero, Offset(size.width, size.height), stroke, StrokeCap.Round)
            drawLine(Mark, Offset(size.width, 0f), Offset(0f, size.height), stroke, StrokeCap.Round)
        }
    }
}

/** What a send button hands the broadcast to: an Apple TV (AirPlay) or a Chromecast or Google TV (Google Cast). */
enum class SendTarget { AIRPLAY, CAST }

/** The send button's edge beside "Wiedergabe / Sendungsinfo": the square of "Ausblenden". */
private val SendSize = 38.dp
private val SendShape = RoundedCornerShape(11.dp)

/**
 * The Wiedergabe page's send button. FigCraft has no send button yet, so it takes the square of "Ausblenden" (38 dp,
 * corners 11, chip fill and line) with the platform's symbol: AirPlay on Apple platforms and in Safari, Google Cast on
 * Android and in Chrome. The symbol turns blue while the broadcast plays on the receiver. Hosts pass one to the page
 * only for broadcasts a receiver can play.
 */
@Composable
fun SendButton(target: SendTarget, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier.onFocusChanged { focused = it.isFocused }
            .interactiveSurface(interaction, focused, true, SendShape, PanelFill, onClick, radius = 11.dp)
            .semantics {
                contentDescription = when {
                    active -> "Wird gesendet · Gerät wechseln oder Senden beenden"
                    target == SendTarget.AIRPLAY -> "Per AirPlay an ein Apple TV senden"
                    else -> "An Chromecast oder Google TV senden"
                }
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) { SendGlyph(target, if (active) Focus else Mark, Modifier.size(20.dp)) }
}

/**
 * Puts the picture over the whole screen, whatever the station's own player offers. The square of the send button,
 * with four corners pointing outwards.
 */
@Composable
fun FullscreenButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier.onFocusChanged { focused = it.isFocused }
            .interactiveSurface(interaction, focused, true, SendShape, PanelFill, onClick, radius = 11.dp)
            .semantics { contentDescription = "Vollbild"; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val u = size.minDimension / 24f
            val line = 2f * u
            val corners = listOf(
                Triple(Offset(3f, 9f), Offset(3f, 3f), Offset(9f, 3f)),
                Triple(Offset(15f, 3f), Offset(21f, 3f), Offset(21f, 9f)),
                Triple(Offset(21f, 15f), Offset(21f, 21f), Offset(15f, 21f)),
                Triple(Offset(9f, 21f), Offset(3f, 21f), Offset(3f, 15f)),
            )
            corners.forEach { (a, b, c) ->
                drawLine(Mark, a * u, b * u, line, StrokeCap.Round)
                drawLine(Mark, b * u, c * u, line, StrokeCap.Round)
            }
        }
    }
}

/** The send button without its symbol, for a host whose own picker draws the symbol over it (the Mac's AirPlay). */
@Composable
fun SendPlate(modifier: Modifier = Modifier) {
    Box(modifier.clip(SendShape).background(PanelFill).border(.5.dp, PanelLine, SendShape))
}

/** AirPlay: a screen open at the bottom with a triangle rising into it. Cast: a screen with waves from its corner. */
@Composable
private fun SendGlyph(target: SendTarget, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val line = Stroke(width = 1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (target) {
            SendTarget.AIRPLAY -> {
                val screen = Path().apply {
                    moveTo(7.5f * u, 17f * u)
                    lineTo(4.5f * u, 17f * u)
                    quadraticTo(2.5f * u, 17f * u, 2.5f * u, 15f * u)
                    lineTo(2.5f * u, 5.5f * u)
                    quadraticTo(2.5f * u, 3.5f * u, 4.5f * u, 3.5f * u)
                    lineTo(19.5f * u, 3.5f * u)
                    quadraticTo(21.5f * u, 3.5f * u, 21.5f * u, 5.5f * u)
                    lineTo(21.5f * u, 15f * u)
                    quadraticTo(21.5f * u, 17f * u, 19.5f * u, 17f * u)
                    lineTo(16.5f * u, 17f * u)
                }
                drawPath(screen, color, style = line)
                val triangle = Path().apply {
                    moveTo(12f * u, 13.5f * u)
                    lineTo(17.5f * u, 21f * u)
                    lineTo(6.5f * u, 21f * u)
                    close()
                }
                drawPath(triangle, color)
            }
            SendTarget.CAST -> {
                val screen = Path().apply {
                    moveTo(2.5f * u, 8f * u)
                    lineTo(2.5f * u, 6f * u)
                    quadraticTo(2.5f * u, 4f * u, 4.5f * u, 4f * u)
                    lineTo(19.5f * u, 4f * u)
                    quadraticTo(21.5f * u, 4f * u, 21.5f * u, 6f * u)
                    lineTo(21.5f * u, 18f * u)
                    quadraticTo(21.5f * u, 20f * u, 19.5f * u, 20f * u)
                    lineTo(14f * u, 20f * u)
                }
                drawPath(screen, color, style = line)
                val corner = Offset(2.5f * u, 20f * u)
                for (radius in listOf(6f * u, 10f * u)) drawArc(
                    color, 270f, 90f, useCenter = false, topLeft = corner - Offset(radius, radius),
                    size = Size(radius * 2, radius * 2), style = line,
                )
                val dot = 2.6f * u
                drawArc(color, 270f, 90f, useCenter = true, topLeft = corner - Offset(dot, dot), size = Size(dot * 2, dot * 2))
            }
        }
    }
}

/** FigCraft "Wiedergabe / Sendung kompakt"; under a pointer or in focus with the blue frame of "Zeiger darüber". */
@Composable
private fun LiveEntry(card: TvCard, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    val active = hovered || focused
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (active) HoverWash else Color.Transparent)
            .then(if (active) Modifier.border(1.5.dp, Focus, shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(96.dp, 54.dp).clip(RoundedCornerShape(5.dp)).background(DesignTokens.Colors.CardBase)) {
            card.artworkKey?.let { SportArtwork(it, Modifier.fillMaxSize()) }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(DesignTokens.Colors.Live))
                Spacer(Modifier.width(4.dp))
                Label(card.sender, Secondary, 11, FontWeight.Bold)
            }
            val title = if (card.home != null && card.away != null) "${card.home.name} – ${card.away.name}" else card.title
            Label(title, Foreground, 13, FontWeight.Bold, maxLines = 2)
            Label(card.detail, Secondary, 11, FontWeight.Medium)
        }
    }
}

/**
 * The Sportchat as a page of its own (the Chat tab on phones and tablets): the embedded page on its own fill with the
 * Wiedergabe sidebar's corner, inside the area [metrics] leaves between header and navigation bar.
 */
@Composable
fun ChatPageFrame(metrics: PlatformMetrics, content: @Composable (Modifier) -> Unit) {
    Box(
        Modifier.fillMaxSize().padding(start = metrics.side, top = metrics.top, end = metrics.end, bottom = metrics.bottom)
            .clip(RoundedCornerShape(8.dp)).background(PageFill),
    ) { content(Modifier.fillMaxSize()) }
}

/**
 * What a slot shows before the platform's own view covers it: for the picture the broadcast's motif, for the chat
 * ([card] null) the empty page with its source, as in FigCraft. Hosts without an embedded view keep it.
 */
@Composable
fun PlaybackPlaceholder(
    card: TvCard?, modifier: Modifier, message: String? = null, action: String? = null, onAction: () -> Unit = {},
) {
    Box(modifier) {
        if (card != null) {
            card.artworkKey?.let { SportArtwork(it, Modifier.fillMaxSize()) }
        } else Label("Eingebettete Seite · $ChatSource", Color(0xFF8E8E93), 10, FontWeight.Medium, Modifier.padding(12.dp))
        message?.let {
            Column(
                Modifier.fillMaxSize().background(Color(0x99000000)).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Label(it, Foreground, 14, FontWeight.Medium, maxLines = 3)
                action?.let { label -> PlaceholderAction(label, onAction) }
            }
        }
    }
}

/** The way out of a placeholder message, e.g. "Beim Sender öffnen": a chip of the platform bar's kind. */
@Composable
private fun PlaceholderAction(label: String, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.height(32.dp).onFocusChanged { focused = it.isFocused }
            .interactiveSurface(
                interaction, focused, true, RoundedCornerShape(DesignTokens.Shape.ChipRadius), DesignTokens.Colors.ChipSurface, onClick,
            )
            .semantics { role = Role.Button }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Label(label, DesignTokens.Inhalt.Primaer, 13, FontWeight.Bold) }
}

/** FigCraft "Pfeil" of the back buttons: a chevron pointing left, round caps and joins. */
@Composable
internal fun BackChevron(color: Color, width: Dp, height: Dp, stroke: Dp) {
    Canvas(Modifier.size(width, height)) {
        val line = stroke.toPx()
        val inset = line / 2
        drawLine(color, Offset(size.width - inset, inset), Offset(inset, size.height / 2), line, StrokeCap.Round)
        drawLine(color, Offset(inset, size.height / 2), Offset(size.width - inset, size.height - inset), line, StrokeCap.Round)
    }
}

/** Material "arrow_back" of the Android back button (FigCraft 17 × 16 dp, stroke 2). */
@Composable
internal fun BackArrow(color: Color) {
    Canvas(Modifier.size(17.dp, 16.dp)) {
        val line = 2.dp.toPx()
        val inset = line / 2
        val middle = size.height / 2
        drawLine(color, Offset(inset, middle), Offset(size.width - inset, middle), line, StrokeCap.Round)
        drawLine(color, Offset(inset, middle), Offset(size.height / 2, inset), line, StrokeCap.Round)
        drawLine(color, Offset(inset, middle), Offset(size.height / 2, size.height - inset), line, StrokeCap.Round)
    }
}
