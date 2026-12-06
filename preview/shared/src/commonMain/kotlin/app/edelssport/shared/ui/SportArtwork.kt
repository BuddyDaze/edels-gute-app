package app.edelssport.shared.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.edelssport.shared.resources.Res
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
