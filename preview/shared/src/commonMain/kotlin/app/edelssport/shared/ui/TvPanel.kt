package app.edelssport.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/**
 * The TV start page's frame for every full-screen TV page: the 960 x 540 dp design canvas scaled to the display,
 * TV overscan (48 dp at the sides, 27 dp top and bottom) and the same header: title left, [status] muted on the
 * right, then the "Zurück" chip in the start page's chip style.
 */
@Composable
fun TvPanel(
    title: String,
    status: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    requestInitialFocus: Boolean = true,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    BoxWithConstraints(modifier.fillMaxSize().background(Background)) {
        val base = LocalDensity.current
        val scale = minOf(maxWidth / 960.dp, maxHeight / 540.dp).coerceIn(.6f, 3f)
        CompositionLocalProvider(LocalDensity provides Density(base.density * scale, base.fontScale)) {
            Column(Modifier.fillMaxSize().padding(horizontal = DesignTokens.Space.SafeTv, vertical = 27.dp)) {
                TvPanelHeader(title, status, onBack, requestInitialFocus)
                content()
            }
        }
    }
}

@Composable
private fun TvPanelHeader(title: String, status: String?, onBack: () -> Unit, requestInitialFocus: Boolean) {
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Row(Modifier.fillMaxWidth().height(26.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(title, Foreground, 20, FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        status?.let {
            Label(it, Secondary, 12, FontWeight.Medium)
            Spacer(Modifier.width(12.5.dp))
        }
        Row(
            Modifier.height(26.dp).focusRequester(requester).onFocusChanged { focused = it.isFocused }
                .interactiveSurface(
                    interaction, focused, true, RoundedCornerShape(DesignTokens.Shape.ChipRadius),
                    DesignTokens.Colors.ChipSurface, onBack,
                )
                .padding(horizontal = 8.5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { Label("Zurück", DesignTokens.Inhalt.Primaer, 12, FontWeight.Bold) }
    }
    LaunchedEffect(requestInitialFocus) { if (requestInitialFocus) runCatching { requester.requestFocus() } }
}
