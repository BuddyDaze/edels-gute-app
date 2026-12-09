package app.edelssport.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt

/**
 * A place in the layout that a native process covers (the Wiedergabe page's picture or chat page). Once laid out,
 * [open] starts [host] over the place's screen rectangle; layout changes move it along, and leaving the composition or a
 * new [key] (another broadcast) closes it. [onError] gets what [open] threw, e.g. a missing native host.
 */
@Composable
internal fun NativeArea(
    window: ComposeWindow,
    host: AppleHost,
    key: Any,
    modifier: Modifier,
    onError: (Throwable) -> Unit,
    open: AppleHost.() -> Unit,
) {
    val density = LocalDensity.current.density
    // Kept across keys: a new broadcast in the same place opens as soon as its key changes.
    var bounds by remember { mutableStateOf<Rect?>(null) }
    Box(modifier.onGloballyPositioned { coordinates ->
        val r = coordinates.boundsInWindow()
        bounds = Rect(r.left / density, r.top / density, r.right / density, r.bottom / density)
    })
    DisposableEffect(key) { onDispose { host.close() } }
    var opened by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key, bounds) {
        val area = bounds?.takeIf { it.width >= 1f && it.height >= 1f } ?: return@LaunchedEffect
        // Compose fills the window's content pane from its top edge (the title bar is the app's own), so a point of
        // the layout is the pane's screen position plus its offset in the window.
        host.frame = {
            val pane = window.contentPane
            if (pane.isShowing) pane.locationOnScreen.let {
                listOf(
                    it.x + area.left.roundToInt(), it.y + area.top.roundToInt(),
                    area.width.roundToInt(), area.height.roundToInt(),
                )
            } else null
        }
        if (opened) host.reposition() else {
            opened = true
            runCatching { host.open() }.onFailure(onError)
        }
    }
}
