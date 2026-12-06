package app.edelssport.shared.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.edelssport.shared.resources.Res
import app.edelssport.shared.resources.club_darmstadt
import app.edelssport.shared.resources.club_heidenheim
import app.edelssport.shared.resources.club_magdeburg
import app.edelssport.shared.resources.club_wolfsburg
import app.edelssport.shared.resources.hockey
import app.edelssport.shared.resources.pitch_amber
import app.edelssport.shared.resources.pitch_dusk
import app.edelssport.shared.resources.racing
import app.edelssport.shared.resources.winter
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun SportArtwork(key: String, modifier: Modifier) {
    val resource = when (key) {
        "pitch_amber" -> Res.drawable.pitch_amber
        "pitch_dusk" -> Res.drawable.pitch_dusk
        "racing" -> Res.drawable.racing
        "hockey" -> Res.drawable.hockey
        "winter" -> Res.drawable.winter
        else -> return
    }
    Image(painterResource(resource), null, modifier, contentScale = ContentScale.Crop)
}

@Composable
internal fun ClubArtwork(key: String, modifier: Modifier, legacy: @Composable (String, Modifier) -> Unit) {
    val resource = when (key) {
        "club_darmstadt" -> Res.drawable.club_darmstadt
        "club_heidenheim" -> Res.drawable.club_heidenheim
        "club_magdeburg" -> Res.drawable.club_magdeburg
        "club_wolfsburg" -> Res.drawable.club_wolfsburg
        else -> null
    }
    if (resource != null) Image(painterResource(resource), null, modifier, contentScale = ContentScale.Fit)
    else legacy(key, modifier)
}
