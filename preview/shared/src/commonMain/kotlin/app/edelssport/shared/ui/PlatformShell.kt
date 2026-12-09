package app.edelssport.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The platforms of FigCraft "Plattformen · Startseite / Sendeplan". Each keeps its own navigation: the Mac a title bar,
 * the web a header, iPhone and iPad a tab bar, Android a navigation bar or, from 600 dp, a rail.
 */
enum class PlatformFamily { MAC, WEB, IOS, ANDROID }

/** What the navigation switches between. The chat is an action of its own: each platform opens it its own way. */
enum class AppSection { PROGRAMME, SCHEDULE }

/**
 * Measures of the content area for one platform frame (design px ÷ 2): side and top padding, room kept free below for a
 * floating bar, the height of chips (26 dp under a pointer, 36 dp for fingers), and whether a pointer hovers.
 */
data class PlatformMetrics(
    val side: Dp,
    val top: Dp,
    val bottom: Dp,
    val chipHeight: Dp,
    val pointer: Boolean,
    val sectionGap: Dp,
    /** Wide screens lay out live cards and stations as grids; phones keep the TV's sideways lanes. */
    val wide: Boolean,
    /** Padding at the end side where it differs from [side] (the tablets' Wiedergabe column). */
    val end: Dp = side,
    /**
     * Phones and handhelds held sideways (under 500 dp of height): the page gets TV-sized lanes and the Wiedergabe page
     * puts the picture beside the chat, so that nothing has to be scrolled to while watching.
     */
    val compactHeight: Boolean = false,
)

/** Below this height a wide screen is a phone or handheld on its side, not a tablet: no rail, a flat header. */
private val CompactHeight = 500.dp

private val Hairline = Color(0x14FFFFFF)
private val BarFill = Color(0xE01E1E20)
private val SelectedWash = Color(0x1AFFFFFF)
/**
 * FigCraft iPhone "Tab-Leiste" is #1E1E20 at 88 % over a 20 pt background blur. Compose has no backdrop blur on every
 * target, so the bar is filled denser instead: the list running on under it must not read through the labels.
 */
private val FloatingBarFill = Color(0xF71E1E20)
private val FloatingBarEdge = Color(0x1FFFFFFF)
/** Transparent to 96 % page colour at three quarters of the height, as FigCraft's fades under the bars. */
private val UnderBarFade = Brush.verticalGradient(0f to Color.Transparent, .75f to Background.copy(alpha = .96f), 1f to Background.copy(alpha = .96f))
private val IndicatorFill = Color(0x331F9DE4)

/**
 * App frame around the start page and the Sendeplan. [content] receives the measures of its area. [status] is the
 * "Aktualisiert vor 4 min" line (or why the plan is a saved one). On the Mac [titleBarInset] keeps room for the window
 * buttons, and [dragArea] wraps the title bar so the window can be moved by it.
 *
 * With [onBack] the frame is the one of FigCraft "Plattformen · Wiedergabe": a back button before the mark, phones
 * without their tab or navigation bar, and the measures of the playback column. [chatActive] fills the Chat button
 * while the chat is visible.
 */
@Composable
fun PlatformScaffold(
    family: PlatformFamily,
    section: AppSection,
    status: String?,
    onSection: (AppSection) -> Unit,
    onChat: (() -> Unit)?,
    modifier: Modifier = Modifier,
    titleBarInset: Dp = 0.dp,
    dragArea: @Composable (@Composable () -> Unit) -> Unit = { it() },
    artwork: @Composable (String, Modifier) -> Unit = { key, imageModifier -> BundledImage(key, imageModifier) },
    onBack: (() -> Unit)? = null,
    chatActive: Boolean = false,
    mac: MacNav? = null,
    content: @Composable (PlatformMetrics) -> Unit,
) {
    val playback = onBack != null
    BoxWithConstraints(modifier.fillMaxSize().background(Background)) {
        when (family) {
            PlatformFamily.MAC -> if (mac != null) MacFramed(mac, status, titleBarInset, dragArea, artwork, content)
            else Column(Modifier.fillMaxSize()) {
                dragArea { DesktopBar(52.dp, 20.dp + titleBarInset, 32.dp, section, status, onSection, onChat, artwork, onBack, chatActive) }
                Box(Modifier.weight(1f)) {
                    content(
                        // FigCraft "macOS · Wiedergabe": 20 pt around the column, 16 pt between picture and info.
                        if (playback) PlatformMetrics(20.dp, 20.dp, 20.dp, 26.dp, true, 16.dp, true)
                        else PlatformMetrics(32.dp, 24.dp, 24.dp, 26.dp, true, 24.dp, true),
                    )
                }
            }
            PlatformFamily.WEB -> if (maxWidth >= 720.dp) Column(Modifier.fillMaxSize()) {
                DesktopBar(64.dp, 48.dp, 48.dp, section, status, onSection, onChat, artwork, onBack, chatActive, backLabel = "Programm")
                Box(Modifier.weight(1f)) {
                    content(
                        if (playback) PlatformMetrics(24.dp, 24.dp, 24.dp, 26.dp, true, 16.dp, true)
                        else PlatformMetrics(48.dp, 24.dp, 48.dp, 26.dp, true, 24.dp, true),
                    )
                }
            } else Column(Modifier.fillMaxSize()) {
                // FigCraft "Web Handy · Wiedergabe": back, mark and the Sendeplan; the chat sits under the picture.
                CompactWebBar(section, status.takeUnless { playback }, onSection, onChat.takeUnless { playback }, artwork, onBack)
                Box(Modifier.weight(1f)) {
                    content(
                        if (playback) PlatformMetrics(16.dp, 0.dp, 16.dp, 36.dp, true, 22.dp, false)
                        else PlatformMetrics(16.dp, 16.dp, 32.dp, 36.dp, true, 22.dp, false),
                    )
                }
            }
            PlatformFamily.IOS -> {
                // The background runs edge to edge; the bars keep clear of the status bar, the notch and the home
                // indicator. The lists scroll on under the home indicator, as in the FigCraft frames.
                val safe = WindowInsets.safeDrawing.asPaddingValues()
                val direction = LocalLayoutDirection.current
                val safeBottom = safe.calculateBottomPadding()
                val safeStart = safe.calculateStartPadding(direction)
                val safeEnd = safe.calculateEndPadding(direction)
                val inset = Modifier.padding(start = safeStart, top = safe.calculateTopPadding(), end = safeEnd)
                if (maxWidth >= 700.dp) Column(Modifier.fillMaxSize().then(inset)) {
                    IpadBar(section, status, onSection, onChat, artwork, onBack)
                    Box(Modifier.weight(1f)) {
                        content(
                            // FigCraft "iPad · Wiedergabe": column 12 / 20 / 20 / 24 pt, the last 20 over the home indicator.
                            if (playback) PlatformMetrics(24.dp, 12.dp, safeBottom.coerceAtLeast(20.dp), 36.dp, false, 14.dp, true, end = 20.dp)
                            else PlatformMetrics(24.dp, 16.dp, 24.dp + safeBottom, 36.dp, false, 24.dp, true),
                        )
                    }
                } else if (playback) Column(Modifier.fillMaxSize().then(inset)) {
                    // FigCraft "iPhone · Wiedergabe": no tab bar; the chat ends 6 pt above the home indicator.
                    PlaybackPhoneBar(onBack, artwork, material = false)
                    Box(Modifier.weight(1f)) { content(PlatformMetrics(16.dp, 0.dp, safeBottom + 6.dp, 36.dp, false, 22.dp, false)) }
                } else Box(Modifier.fillMaxSize()) {
                    // FigCraft iPhone: the tab bar ends 29 pt above the screen edge, over the home indicator's area
                    // (34 pt); without a home indicator it keeps its own 6 dp.
                    val lift = (safeBottom - 11.dp).coerceAtLeast(0.dp)
                    Column(Modifier.fillMaxSize().then(inset)) {
                        PhoneHeader(6.dp, status, artwork)
                        // The floating tab bar (64 dp) and the space under it stay free at the end of the scroll.
                        Box(Modifier.weight(1f)) { content(PlatformMetrics(16.dp, 18.dp, 96.dp + lift, 36.dp, false, 22.dp, false)) }
                    }
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(150.dp + lift).background(UnderBarFade))
                    PhoneTabBar(
                        section, onSection, onChat,
                        Modifier.align(Alignment.BottomCenter).padding(start = safeStart, end = safeEnd, bottom = lift),
                    )
                }
            }
            PlatformFamily.ANDROID -> {
                // Edge to edge: the gesture bar or the system buttons lie over the app's bottom edge, and the app's
                // own navigation bar runs on under them, as in FigCraft.
                val navigation = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                // The chat page marks its tab; during playback the Chat button only shows or hides the sidebar.
                val chatTab = chatActive && !playback
                if (maxHeight < CompactHeight) {
                    // Sideways phones and handhelds: one flat header line and the short navigation bar at the bottom,
                    // so that the lanes keep most of the little height. While something plays the page has the
                    // whole screen and brings its own back button.
                    if (playback) Box(Modifier.fillMaxSize()) {
                        content(PlatformMetrics(12.dp, 0.dp, navigation, 36.dp, false, 12.dp, true, compactHeight = true))
                    } else Column(Modifier.fillMaxSize()) {
                        FlatHeader(status, artwork)
                        Box(Modifier.weight(1f)) {
                            if (chatTab) content(PlatformMetrics(24.dp, 4.dp, 12.dp, 36.dp, false, 16.dp, false, compactHeight = true))
                            else {
                                content(PlatformMetrics(24.dp, 4.dp, 28.dp, 36.dp, false, 16.dp, false, compactHeight = true))
                                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(24.dp).background(UnderBarFade))
                            }
                        }
                        NavigationBar(section, onSection, onChat, navigation, chatTab, short = true)
                    }
                } else if (maxWidth >= 600.dp) Row(Modifier.fillMaxSize()) {
                    NavigationRail(section, onSection, onChat, chatTab)
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        TabletHeader(status, artwork, onBack)
                        Box(Modifier.weight(1f)) {
                            content(
                                if (playback) PlatformMetrics(24.dp, 12.dp, navigation.coerceAtLeast(20.dp), 36.dp, false, 14.dp, true, end = 20.dp)
                                else PlatformMetrics(24.dp, 16.dp, 24.dp + navigation, 36.dp, false, 24.dp, true),
                            )
                        }
                    }
                } else if (playback) Column(Modifier.fillMaxSize()) {
                    // FigCraft "Android · Wiedergabe": top app bar with back, no navigation bar; 12 dp above the gesture bar.
                    PlaybackPhoneBar(onBack, artwork, material = true)
                    Box(Modifier.weight(1f)) { content(PlatformMetrics(16.dp, 0.dp, navigation + 12.dp, 36.dp, false, 22.dp, false)) }
                } else Column(Modifier.fillMaxSize()) {
                    PhoneHeader(10.dp, status, artwork)
                    Box(Modifier.weight(1f)) {
                        // The chat page ends at the bar: its input line must not sit under a fade.
                        if (chatTab) content(PlatformMetrics(16.dp, 12.dp, 12.dp, 36.dp, false, 22.dp, false))
                        else {
                            // FigCraft "Verlauf unter der Tab-Leiste": the list fades out over the last 80 dp, and its end scrolls clear of it.
                            content(PlatformMetrics(16.dp, 18.dp, 80.dp, 36.dp, false, 22.dp, false))
                            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(80.dp).background(UnderBarFade))
                        }
                    }
                    NavigationBar(section, onSection, onChat, navigation, chatTab)
                }
            }
        }
    }
}

/** FigCraft "Marke": the Edelweiß mark (26 dp) and the word mark in Bold 20. */
@Composable
private fun Brand(artwork: @Composable (String, Modifier) -> Unit, wordmark: Boolean = true, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.then(if (onClick != null) Modifier.clickable(onClickLabel = "Programm", onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        artwork("edels_mark", Modifier.size(26.dp))
        if (wordmark) {
            Spacer(Modifier.width(7.5.dp))
            Label("Edels Gute App", Foreground, 20, FontWeight.Bold)
        }
    }
}

private fun Modifier.bottomHairline() = drawBehind {
    val y = size.height - .5.dp.toPx() / 2
    drawLine(Hairline, Offset(0f, y), Offset(size.width, y), .5.dp.toPx())
}

/** Mac title bar and web header: mark, status, and the Sendeplan and Chat chips (Aktiv while the Sendeplan shows). */
@Composable
private fun DesktopBar(
    height: Dp, start: Dp, end: Dp, section: AppSection, status: String?, onSection: (AppSection) -> Unit,
    onChat: (() -> Unit)?, artwork: @Composable (String, Modifier) -> Unit, onBack: (() -> Unit)? = null,
    chatActive: Boolean = false, backLabel: String? = null,
) {
    Row(
        Modifier.fillMaxWidth().height(height).background(Background).bottomHairline().padding(start = start, end = end),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        onBack?.let {
            BackChip(backLabel, it)
            Spacer(Modifier.width(12.dp))
        }
        Brand(artwork) { onSection(AppSection.PROGRAMME) }
        Spacer(Modifier.weight(1f))
        status?.let {
            Label(it, Secondary, 12, FontWeight.Medium)
            Spacer(Modifier.width(12.dp))
        }
        val schedule = section == AppSection.SCHEDULE
        NavChip("Sendeplan", HeaderIcon.SCHEDULE, schedule) {
            onSection(if (schedule) AppSection.PROGRAMME else AppSection.SCHEDULE)
        }
        onChat?.let {
            Spacer(Modifier.width(7.dp))
            NavChip("Chat", HeaderIcon.CHAT, chatActive, it)
        }
    }
}

/**
 * FigCraft "Zurück zum Programm" in the Mac title bar (a 26 pt symbol chip) and the web header (the chip with
 * "Programm" after the arrow).
 */
@Composable
private fun BackChip(label: String?, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier.height(26.dp).onFocusChanged { focused = it.isFocused }
            .interactiveSurface(
                interaction, focused, true, RoundedCornerShape(DesignTokens.Shape.ChipRadius), DesignTokens.Colors.ChipSurface, onClick,
            )
            .semantics { contentDescription = "Zurück zum Programm"; role = Role.Button }
            .then(if (label == null) Modifier.width(26.dp) else Modifier.padding(start = 8.dp, end = 10.dp)),
        horizontalArrangement = if (label == null) Arrangement.Center else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (label == null) BackChevron(DesignTokens.Inhalt.Primaer, 5.dp, 10.dp, 1.75.dp)
        else {
            BackChevron(DesignTokens.Inhalt.Primaer, 4.5.dp, 9.dp, 1.75.dp)
            Spacer(Modifier.width(6.dp))
            Label(label, DesignTokens.Inhalt.Primaer, 12, FontWeight.Bold)
        }
    }
}

/** FigCraft iOS "Zurück zum Programm" (a 44 pt round button on the bar fill) and the Material back button (48 dp). */
@Composable
internal fun RoundBack(onClick: () -> Unit, material: Boolean) {
    Box(
        Modifier.size(if (material) 48.dp else 44.dp).clip(RoundedCornerShape(50))
            .then(if (material) Modifier else Modifier.background(BarFill))
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Zurück zum Programm"; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) { if (material) BackArrow(Foreground) else BackChevron(Foreground, 6.dp, 12.dp, 2.dp) }
}

/** iPhone and Android phone during playback: back and mark under the system bar, without the status line. */
@Composable
private fun PlaybackPhoneBar(onBack: () -> Unit, artwork: @Composable (String, Modifier) -> Unit, material: Boolean) {
    Row(
        Modifier.fillMaxWidth().then(
            if (material) Modifier.padding(start = 8.dp, end = 12.dp, bottom = 8.dp)
            else Modifier.padding(start = 16.dp, top = 2.dp, end = 16.dp, bottom = 10.dp),
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundBack(onBack, material)
        Spacer(Modifier.width(if (material) 4.dp else 10.dp))
        Brand(artwork)
    }
}

/** The design's chip set in "Aktiv" (light fill) or "Standard" state, with the header symbol before the label. */
@Composable
private fun NavChip(text: String, icon: HeaderIcon, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val ink = if (selected) DesignTokens.Inhalt.PrimaerInvertiert else DesignTokens.Inhalt.Primaer
    Row(
        Modifier.height(26.dp).onFocusChanged { focused = it.isFocused }
            .interactiveSurface(
                interaction, focused, true, RoundedCornerShape(DesignTokens.Shape.ChipRadius),
                if (selected) Foreground else DesignTokens.Colors.ChipSurface, onClick, filled = selected,
            )
            .semantics { this.selected = selected; role = Role.Tab }
            .padding(start = 6.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeaderIconMark(icon, ink)
        Spacer(Modifier.width(4.dp))
        Label(text, ink, 12, FontWeight.Bold)
    }
}

/** Web at phone width: mark and status on the left, the two symbol buttons (44 dp) on the right. */
@Composable
private fun CompactWebBar(
    section: AppSection, status: String?, onSection: (AppSection) -> Unit, onChat: (() -> Unit)?,
    artwork: @Composable (String, Modifier) -> Unit, onBack: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().background(Background).bottomHairline().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        onBack?.let {
            BackSymbol(it)
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Brand(artwork) { onSection(AppSection.PROGRAMME) }
            status?.let { Label(it, Secondary, 12, FontWeight.Medium, maxLines = 2) }
        }
        Spacer(Modifier.width(8.dp))
        val schedule = section == AppSection.SCHEDULE
        SymbolButton("Sendeplan", HeaderIcon.SCHEDULE, schedule) {
            onSection(if (schedule) AppSection.PROGRAMME else AppSection.SCHEDULE)
        }
        onChat?.let {
            Spacer(Modifier.width(8.dp))
            SymbolButton("Chat", HeaderIcon.CHAT, false, it)
        }
    }
}

@Composable
private fun SymbolButton(label: String, icon: HeaderIcon, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.size(44.dp).onFocusChanged { focused = it.isFocused }
            .interactiveSurface(
                interaction, focused, true, RoundedCornerShape(8.dp),
                if (selected) Foreground else DesignTokens.Colors.ChipSurface, onClick, filled = selected, radius = 8.dp,
            )
            .semantics { contentDescription = label; this.selected = selected; role = Role.Tab },
        contentAlignment = Alignment.Center,
    ) {
        HeaderIconMark(icon, if (selected) DesignTokens.Inhalt.PrimaerInvertiert else DesignTokens.Inhalt.Primaer, 21.dp)
    }
}

/** FigCraft "Zurück zum Programm (Symbolknopf)" of the web at phone width. */
@Composable
private fun BackSymbol(onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.size(44.dp).onFocusChanged { focused = it.isFocused }
            .interactiveSurface(interaction, focused, true, RoundedCornerShape(8.dp), DesignTokens.Colors.ChipSurface, onClick, radius = 8.dp)
            .semantics { contentDescription = "Zurück zum Programm"; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) { BackChevron(DesignTokens.Inhalt.Primaer, 5.5.dp, 11.dp, 1.75.dp) }
}

/** iPhone and Android phone: mark and status under the system bar. */
@Composable
private fun PhoneHeader(top: Dp, status: String?, artwork: @Composable (String, Modifier) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = top, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Brand(artwork)
        status?.let { Label(it, Secondary, 12, FontWeight.Medium, maxLines = 2) }
    }
}

/** Sideways phones: mark and status on one 44 dp line instead of the two-line phone header or the 60 dp tablet bar. */
@Composable
private fun FlatHeader(status: String?, artwork: @Composable (String, Modifier) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Brand(artwork)
        Spacer(Modifier.weight(1f))
        status?.let { Label(it, Secondary, 12, FontWeight.Medium) }
    }
}

@Composable
private fun TabletHeader(status: String?, artwork: @Composable (String, Modifier) -> Unit, onBack: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().height(60.dp).padding(start = if (onBack != null) 12.dp else 24.dp, end = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        onBack?.let {
            RoundBack(it, material = true)
            Spacer(Modifier.width(8.dp))
        }
        Brand(artwork)
        Spacer(Modifier.weight(1f))
        status?.let { Label(it, Secondary, 12, FontWeight.Medium) }
    }
}

private data class NavItem(val label: String, val section: AppSection?, val onClick: () -> Unit)

private fun navItems(onSection: (AppSection) -> Unit, onChat: (() -> Unit)?) = listOfNotNull(
    NavItem("Programm", AppSection.PROGRAMME) { onSection(AppSection.PROGRAMME) },
    NavItem("Sendeplan", AppSection.SCHEDULE) { onSection(AppSection.SCHEDULE) },
    onChat?.let { NavItem("Chat", null, it) },
)

@Composable
private fun NavSymbol(item: NavItem, color: Color, extent: Dp) = when (item.section) {
    AppSection.PROGRAMME -> FilterIcon(TvFilterIcon.ALL, color, extent)
    AppSection.SCHEDULE -> HeaderIconMark(HeaderIcon.SCHEDULE, color, extent)
    null -> HeaderIconMark(HeaderIcon.CHAT, color, extent)
}

private fun Modifier.navSemantics(item: NavItem, selected: Boolean) =
    semantics { this.selected = selected; role = Role.Tab; contentDescription = item.label }

/** FigCraft iPhone "Tab-Leiste": a floating 64 dp bar, 20 dp from the sides; the chosen tab blue on a light wash. */
@Composable
private fun PhoneTabBar(section: AppSection, onSection: (AppSection) -> Unit, onChat: (() -> Unit)?, modifier: Modifier) {
    Row(
        modifier.padding(start = 20.dp, end = 20.dp, bottom = 6.dp).fillMaxWidth().height(64.dp)
            .shadow(16.dp, RoundedCornerShape(32.dp), ambientColor = Color.Black, spotColor = Color.Black)
            .background(FloatingBarFill, RoundedCornerShape(32.dp)).border(.5.dp, FloatingBarEdge, RoundedCornerShape(32.dp)).padding(4.dp),
    ) {
        navItems(onSection, onChat).forEach { item ->
            val selected = item.section == section
            val ink = if (selected) Focus else DesignTokens.Inhalt.Primaer
            Column(
                Modifier.weight(1f).fillMaxHeight().background(if (selected) SelectedWash else Color.Transparent, RoundedCornerShape(28.dp))
                    .clickable(onClick = item.onClick).navSemantics(item, selected),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                NavSymbol(item, ink, 22.dp)
                Label(item.label, ink, 10.5, FontWeight.Bold)
            }
        }
    }
}

/** FigCraft iPad: the tab bar sits in the top bar, centred between the mark and the status. */
@Composable
private fun IpadBar(
    section: AppSection, status: String?, onSection: (AppSection) -> Unit, onChat: (() -> Unit)?,
    artwork: @Composable (String, Modifier) -> Unit, onBack: (() -> Unit)? = null,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 24.dp)) {
        // Beside the centred tabs (338 pt) the back button, mark and name need about 240 pt: on a portrait iPad the
        // Wiedergabe page keeps only the mark there, so the name never runs under the tabs.
        val roomBeside = (maxWidth - 338.dp) / 2 - 16.dp
        Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
            onBack?.let {
                RoundBack(it, material = false)
                Spacer(Modifier.width(12.dp))
            }
            Brand(artwork, wordmark = onBack == null || roomBeside >= 240.dp)
        }
        status?.let { Box(Modifier.align(Alignment.CenterEnd)) { Label(it, Secondary, 12, FontWeight.Medium) } }
        // FigCraft iPad "Tab-Leiste": 338 × 44 pt with a hairline, three equal 110 pt segments, Bold 15.
        Row(
            Modifier.align(Alignment.Center).height(44.dp).background(BarFill, RoundedCornerShape(22.dp))
                .border(.5.dp, FloatingBarEdge, RoundedCornerShape(22.dp)).padding(4.dp),
        ) {
            navItems(onSection, onChat).forEach { item ->
                val selected = item.section == section
                Box(
                    Modifier.width(110.dp).fillMaxHeight().background(if (selected) SelectedWash else Color.Transparent, RoundedCornerShape(18.dp))
                        .clickable(onClick = item.onClick).navSemantics(item, selected),
                    contentAlignment = Alignment.Center,
                ) { Label(item.label, if (selected) Focus else DesignTokens.Inhalt.Primaer, 15, FontWeight.Bold) }
            }
        }
    }
}

/** Whether [item] is the page on screen: the chat page marks Chat, every other page its section. */
private fun NavItem.isSelected(section: AppSection, chatTab: Boolean) = if (chatTab) this.section == null else this.section == section

/**
 * FigCraft Android "Navigationsleiste": three destinations, the chosen one on a blue indicator (64 × 32 dp). [short] is
 * Material 3's short bar for sideways screens: 56 dp, symbol and label side by side in one 40 dp indicator, the three
 * destinations centred instead of spread over the whole width.
 */
@Composable
private fun NavigationBar(
    section: AppSection, onSection: (AppSection) -> Unit, onChat: (() -> Unit)?, systemBottom: Dp,
    chatTab: Boolean = false, short: Boolean = false,
) {
    if (short) {
        Box(Modifier.fillMaxWidth().background(Surface).padding(bottom = systemBottom).height(56.dp), contentAlignment = Alignment.Center) {
            Row(Modifier.widthIn(max = 480.dp).fillMaxWidth().fillMaxHeight()) {
                navItems(onSection, onChat).forEach { item ->
                    val selected = item.isSelected(section, chatTab)
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clickable(onClick = item.onClick).navSemantics(item, selected),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            Modifier.height(40.dp).background(if (selected) IndicatorFill else Color.Transparent, RoundedCornerShape(20.dp))
                                .padding(start = 14.dp, end = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NavSymbol(item, if (selected) Foreground else DesignTokens.Inhalt.Primaer, 22.dp)
                            Spacer(Modifier.width(8.dp))
                            Label(item.label, if (selected) Foreground else Secondary, 13, if (selected) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
        }
        return
    }
    // Material 3 / FigCraft "Navigationsleiste": 80 dp, the destinations 12 dp from the top; its fill runs on under
    // the gesture bar ([systemBottom]).
    Row(Modifier.fillMaxWidth().background(Surface).padding(bottom = systemBottom).height(80.dp).padding(top = 12.dp)) {
        navItems(onSection, onChat).forEach { item ->
            val selected = item.isSelected(section, chatTab)
            Column(
                Modifier.weight(1f).clickable(onClick = item.onClick).navSemantics(item, selected),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    Modifier.size(64.dp, 32.dp).background(if (selected) IndicatorFill else Color.Transparent, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) { NavSymbol(item, if (selected) Foreground else DesignTokens.Inhalt.Primaer, 24.dp) }
                Label(item.label, if (selected) Foreground else Secondary, 12, if (selected) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

/** FigCraft Android tablet "Navigationsleiste (Rail)": 80 dp wide, destinations from the top. */
@Composable
private fun NavigationRail(section: AppSection, onSection: (AppSection) -> Unit, onChat: (() -> Unit)?, chatTab: Boolean = false) {
    Column(
        Modifier.width(80.dp).fillMaxHeight().padding(top = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        navItems(onSection, onChat).forEach { item ->
            val selected = item.isSelected(section, chatTab)
            Column(
                Modifier.clickable(onClick = item.onClick).navSemantics(item, selected),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    Modifier.size(56.dp, 32.dp).background(if (selected) IndicatorFill else Color.Transparent, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) { NavSymbol(item, if (selected) Foreground else DesignTokens.Inhalt.Primaer, 22.dp) }
                Label(item.label, if (selected) Foreground else Secondary, 12, if (selected) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

/** The Mac's pages: the start page, the Sendeplan and the chat. A broadcast opened from the start page belongs to HOME. */
enum class MacPage { HOME, SCHEDULE, CHAT }

/**
 * Navigation of the Mac frame: [page] marks the chip of the title bar, [onPage] switches pages. While a broadcast plays
 * ([playing]) the title bar shows no navigation; the player's own sidebar leads home.
 */
class MacNav(val page: MacPage, val onPage: (MacPage) -> Unit, val playing: Boolean = false)

/** The Mac frame: one title bar with Home, Sendeplan and Chat, and the page under it. */
@Composable
private fun MacFramed(
    nav: MacNav, status: String?, titleBarInset: Dp, dragArea: @Composable (@Composable () -> Unit) -> Unit,
    artwork: @Composable (String, Modifier) -> Unit, content: @Composable (PlatformMetrics) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        dragArea {
            Row(
                Modifier.fillMaxWidth().height(52.dp).background(Background).bottomHairline()
                    .padding(start = 20.dp + titleBarInset, end = 32.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Brand(artwork) { nav.onPage(MacPage.HOME) }
                Spacer(Modifier.weight(1f))
                status?.let { Label(it, Secondary, 12, FontWeight.Medium) }
                if (!nav.playing) {
                    Spacer(Modifier.width(12.dp))
                    MacChip("Home", nav.page == MacPage.HOME, { HouseMark(it, 13.dp) }) { nav.onPage(MacPage.HOME) }
                    Spacer(Modifier.width(7.dp))
                    MacChip("Sendeplan", nav.page == MacPage.SCHEDULE, { HeaderIconMark(HeaderIcon.SCHEDULE, it) }) { nav.onPage(MacPage.SCHEDULE) }
                    Spacer(Modifier.width(7.dp))
                    MacChip("Chat", nav.page == MacPage.CHAT, { HeaderIconMark(HeaderIcon.CHAT, it) }) { nav.onPage(MacPage.CHAT) }
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            content(
                if (nav.playing) PlatformMetrics(20.dp, 20.dp, 20.dp, 26.dp, true, 16.dp, true)
                else PlatformMetrics(32.dp, 24.dp, 24.dp, 26.dp, true, 24.dp, true),
            )
        }
    }
}

@Composable
private fun MacChip(text: String, selected: Boolean, icon: @Composable (Color) -> Unit, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val ink = if (selected) DesignTokens.Inhalt.PrimaerInvertiert else DesignTokens.Inhalt.Primaer
    Row(
        Modifier.height(26.dp).onFocusChanged { focused = it.isFocused }
            .interactiveSurface(
                interaction, focused, true, RoundedCornerShape(DesignTokens.Shape.ChipRadius),
                if (selected) Foreground else DesignTokens.Colors.ChipSurface, onClick, filled = selected,
            )
            .semantics { this.selected = selected; role = Role.Tab }
            .padding(start = 6.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon(ink)
        Spacer(Modifier.width(4.dp))
        Label(text, ink, 12, FontWeight.Bold)
    }
}

/** A house in outline: roof and walls, drawn with strokes like the other bar symbols. */
@Composable
internal fun HouseMark(color: Color, extent: Dp) {
    androidx.compose.foundation.Canvas(Modifier.size(extent)) {
        val w = size.width
        val h = size.height
        val stroke = 1.6.dp.toPx()
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * .08f, h * .48f)
            lineTo(w * .5f, h * .1f)
            lineTo(w * .92f, h * .48f)
            moveTo(w * .2f, h * .42f)
            lineTo(w * .2f, h * .9f)
            lineTo(w * .8f, h * .9f)
            lineTo(w * .8f, h * .42f)
        }
        drawPath(
            path, color,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
    }
}
