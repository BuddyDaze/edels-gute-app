package app.edelssport.desktop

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
import app.edelssport.shared.ui.SendPlate
import kotlin.math.roundToInt

/**
 * The Wiedergabe page's send button on the Mac. Compose draws the button's plate; the native player [host] lays the
 * system AirPlay button over it in a window of its own, because only the process that plays the stream can send it to
 * an Apple TV. Layout changes move the button along, and leaving the page takes it away.
 */
@Composable
internal fun AirPlaySlot(window: ComposeWindow, host: AppleHost, modifier: Modifier) {
    val density = LocalDensity.current.density
    var bounds by remember { mutableStateOf<Rect?>(null) }
    SendPlate(modifier.onGloballyPositioned { coordinates ->
        val r = coordinates.boundsInWindow()
        bounds = Rect(r.left / density, r.top / density, r.right / density, r.bottom / density)
    })
    LaunchedEffect(bounds) {
        val area = bounds?.takeIf { it.width >= 1f && it.height >= 1f } ?: return@LaunchedEffect
        // As in NativeArea: a point of the layout is the content pane's screen position plus its offset in the window.
        host.pickerFrame = {
            val pane = window.contentPane
            if (pane.isShowing) pane.locationOnScreen.let {
                listOf(
                    it.x + area.left.roundToInt(), it.y + area.top.roundToInt(),
                    area.width.roundToInt(), area.height.roundToInt(),
                )
            } else null
        }
        host.reposition()
    }
    DisposableEffect(host) {
        onDispose {
            host.pickerFrame = { null }
            host.reposition()
        }
    }
}
