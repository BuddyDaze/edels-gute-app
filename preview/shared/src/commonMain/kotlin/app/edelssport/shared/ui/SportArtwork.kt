package app.edelssport.shared.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import app.edelssport.shared.Sport
import app.edelssport.shared.resources.Res
import app.edelssport.shared.resources.darts
import app.edelssport.shared.resources.combat
import app.edelssport.shared.resources.american_football
import app.edelssport.shared.resources.handball
import app.edelssport.shared.resources.club_darmstadt
import app.edelssport.shared.resources.club_heidenheim
import app.edelssport.shared.resources.club_magdeburg
import app.edelssport.shared.resources.club_wolfsburg
import app.edelssport.shared.resources.hockey
import app.edelssport.shared.resources.pitch_amber
import app.edelssport.shared.resources.pitch_dusk
import app.edelssport.shared.resources.pitch_rain
import app.edelssport.shared.resources.racing
import app.edelssport.shared.resources.winter
import app.edelssport.shared.resources.tennis
import app.edelssport.shared.resources.basketball
import app.edelssport.shared.resources.cycling
import org.jetbrains.compose.resources.painterResource

fun Sport.actionArtworkKey(id: String): String? = when (this) {
    // The design rotates three football motifs (net at dusk, floodlit ball, players in the rain).
    Sport.FOOTBALL -> footballMotifs[id.hashCode().mod(footballMotifs.size)]
    Sport.RACING -> "racing"
    Sport.HOCKEY -> "hockey"
    Sport.WINTER -> "winter"
    Sport.HANDBALL -> "handball"
    Sport.AMERICAN_FOOTBALL -> "american_football"
    Sport.COMBAT -> "combat"
    Sport.DARTS -> "darts"
    // Generated on 8 December for the DS symbols without a motif; in FigCraft under "Kachel · Motive" (DS · Komponenten).
    Sport.TENNIS -> "tennis"
    Sport.BASKETBALL -> "basketball"
    Sport.CYCLING -> "cycling"
    Sport.OTHER -> null
}

private val footballMotifs = listOf("pitch_amber", "pitch_dusk", "pitch_rain")

@Composable
internal fun SportArtwork(key: String, modifier: Modifier) {
    val resource = when (key) {
        "pitch_amber" -> Res.drawable.pitch_amber
        "pitch_dusk" -> Res.drawable.pitch_dusk
        "pitch_rain" -> Res.drawable.pitch_rain
        "racing" -> Res.drawable.racing
        "hockey" -> Res.drawable.hockey
        "winter" -> Res.drawable.winter
        "handball" -> Res.drawable.handball
        "american_football" -> Res.drawable.american_football
        "combat" -> Res.drawable.combat
        "darts" -> Res.drawable.darts
        "tennis" -> Res.drawable.tennis
        "basketball" -> Res.drawable.basketball
        "cycling" -> Res.drawable.cycling
        else -> return
    }
    Image(painterResource(resource), null, modifier, contentScale = ContentScale.Crop)
}

@Composable
internal fun ClubArtwork(key: String, modifier: Modifier, legacy: @Composable (String, Modifier) -> Unit) {
    val resource = catalogueArtwork(key) ?: when (key) {
        "club_darmstadt" -> Res.drawable.club_darmstadt
        "club_heidenheim" -> Res.drawable.club_heidenheim
        "club_magdeburg" -> Res.drawable.club_magdeburg
        "club_wolfsburg" -> Res.drawable.club_wolfsburg
        else -> null
    }
    if (resource != null) Image(
        painterResource(resource), null, modifier, contentScale = ContentScale.Fit,
        colorFilter = if (key == "club_juventus") ColorFilter.tint(Color.White) else null,
    )
    else legacy(key, modifier)
}
