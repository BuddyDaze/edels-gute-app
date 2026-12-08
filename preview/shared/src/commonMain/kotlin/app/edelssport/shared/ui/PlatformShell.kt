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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
)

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
    content: @Composable (PlatformMetrics) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize().background(Background)) {
        when (family) {
            PlatformFamily.MAC -> Column(Modifier.fillMaxSize()) {
                dragArea { DesktopBar(52.dp, 20.dp + titleBarInset, 32.dp, section, status, onSection, onChat, artwork) }
                Box(Modifier.weight(1f)) { content(PlatformMetrics(32.dp, 24.dp, 24.dp, 26.dp, true, 24.dp, true)) }
            }
            PlatformFamily.WEB -> if (maxWidth >= 720.dp) Column(Modifier.fillMaxSize()) {
                DesktopBar(64.dp, 48.dp, 48.dp, section, status, onSection, onChat, artwork)
                Box(Modifier.weight(1f)) { content(PlatformMetrics(48.dp, 24.dp, 48.dp, 26.dp, true, 24.dp, true)) }
            } else Column(Modifier.fillMaxSize()) {
                CompactWebBar(section, status, onSection, onChat, artwork)
                Box(Modifier.weight(1f)) { content(PlatformMetrics(16.dp, 16.dp, 32.dp, 36.dp, true, 22.dp, false)) }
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
                    IpadBar(section, status, onSection, onChat, artwork)
                    Box(Modifier.weight(1f)) { content(PlatformMetrics(24.dp, 16.dp, 24.dp + safeBottom, 36.dp, false, 24.dp, true)) }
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
            PlatformFamily.ANDROID -> if (maxWidth >= 600.dp) Row(Modifier.fillMaxSize()) {
                NavigationRail(section, onSection, onChat)
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    TabletHeader(status, artwork)
                    Box(Modifier.weight(1f)) { content(PlatformMetrics(24.dp, 16.dp, 24.dp, 36.dp, false, 24.dp, true)) }
                }
            } else Column(Modifier.fillMaxSize()) {
                PhoneHeader(10.dp, status, artwork)
                Box(Modifier.weight(1f)) {
                    // FigCraft "Verlauf unter der Tab-Leiste": the list fades out over the last 80 dp, and its end scrolls clear of it.
                    content(PlatformMetrics(16.dp, 18.dp, 80.dp, 36.dp, false, 22.dp, false))
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(80.dp).background(UnderBarFade))
                }
                NavigationBar(section, onSection, onChat)
            }
        }
    }
}

/** FigCraft "Marke": the Edelweiß mark (26 dp) and the word mark in Bold 20. */
@Composable
private fun Brand(artwork: @Composable (String, Modifier) -> Unit, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.then(if (onClick != null) Modifier.clickable(onClickLabel = "Programm", onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        artwork("edels_mark", Modifier.size(26.dp))
        Spacer(Modifier.width(7.5.dp))
        Label("Edels Gute App", Foreground, 20, FontWeight.Bold)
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
    onChat: (() -> Unit)?, artwork: @Composable (String, Modifier) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(height).background(Background).bottomHairline().padding(start = start, end = end),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
            NavChip("Chat", HeaderIcon.CHAT, false, it)
        }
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
    artwork: @Composable (String, Modifier) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().background(Background).bottomHairline().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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

@Composable
private fun TabletHeader(status: String?, artwork: @Composable (String, Modifier) -> Unit) {
    Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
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
    artwork: @Composable (String, Modifier) -> Unit,
) {
    Box(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 24.dp)) {
        Box(Modifier.align(Alignment.CenterStart)) { Brand(artwork) }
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

/** FigCraft Android "Navigationsleiste": three destinations, the chosen one on a blue indicator (64 × 32 dp). */
@Composable
private fun NavigationBar(section: AppSection, onSection: (AppSection) -> Unit, onChat: (() -> Unit)?) {
    // Material 3 / FigCraft "Navigationsleiste": 80 dp, the destinations 12 dp from the top.
    Row(Modifier.fillMaxWidth().height(80.dp).background(Surface).padding(top = 12.dp)) {
        navItems(onSection, onChat).forEach { item ->
            val selected = item.section == section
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
private fun NavigationRail(section: AppSection, onSection: (AppSection) -> Unit, onChat: (() -> Unit)?) {
    Column(
        Modifier.width(80.dp).fillMaxHeight().padding(top = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        navItems(onSection, onChat).forEach { item ->
            val selected = item.section == section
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
