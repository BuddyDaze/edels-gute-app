package app.edelssport.shared.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.edelssport.shared.resources.Res
import app.edelssport.shared.resources.arimo_bold
import app.edelssport.shared.resources.arimo_medium
import app.edelssport.shared.resources.arimo_regular
import org.jetbrains.compose.resources.Font

/**
 * The design sets every TV/… text style in Helvetica Neue, which the app may not ship. Arimo (SIL OFL 1.1, licence in
 * assets/licenses/ARIMO-OFL.txt) has Helvetica's widths, so lines break and fit as in FigCraft on every platform
 * instead of in Roboto or SF Pro. Static Regular, Medium and Bold cut from the variable font, Latin only.
 */
@Composable
internal fun appFont(): FontFamily {
    val regular = Font(Res.font.arimo_regular, FontWeight.Normal)
    val medium = Font(Res.font.arimo_medium, FontWeight.Medium)
    val bold = Font(Res.font.arimo_bold, FontWeight.Bold)
    return remember(regular, medium, bold) { FontFamily(regular, medium, bold) }
}
