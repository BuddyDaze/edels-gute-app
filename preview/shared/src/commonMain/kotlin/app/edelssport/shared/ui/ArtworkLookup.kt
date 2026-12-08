package app.edelssport.shared.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.edelssport.shared.resources.Res
import app.edelssport.shared.resources.club_schalke
import app.edelssport.shared.resources.club_dortmund
import app.edelssport.shared.resources.club_hsv
import app.edelssport.shared.resources.club_werder
import app.edelssport.shared.resources.club_gladbach
import app.edelssport.shared.resources.club_union
import app.edelssport.shared.resources.club_stuttgart
import app.edelssport.shared.resources.competition_bundesliga
import app.edelssport.shared.resources.competition_dfb_pokal
import app.edelssport.shared.resources.competition_champions_league
import app.edelssport.shared.resources.competition_europa_league
import app.edelssport.shared.resources.competition_conference_league
import app.edelssport.shared.resources.competition_serie_a
import app.edelssport.shared.resources.competition_bundesliga_2
import app.edelssport.shared.resources.competition_liga_3
import app.edelssport.shared.resources.competition_admiral
import app.edelssport.shared.resources.station_das_erste
import app.edelssport.shared.resources.station_zdf
import app.edelssport.shared.resources.station_sport1
import app.edelssport.shared.resources.competition_la_liga
import app.edelssport.shared.resources.competition_premier_league
import app.edelssport.shared.resources.competition_nhl
import app.edelssport.shared.resources.competition_formula_1
import app.edelssport.shared.resources.edels_mark
import app.edelssport.shared.resources.league_bundesliga
import app.edelssport.shared.resources.league_bundesliga_2
import app.edelssport.shared.resources.league_dfb_pokal
import org.jetbrains.compose.resources.painterResource

@Composable
fun BundledImage(key: String, modifier: Modifier) {
    val resource = when (key) {
        "edels_mark" -> Res.drawable.edels_mark
        "station_das_erste" -> Res.drawable.station_das_erste
        "station_zdf" -> Res.drawable.station_zdf
        "station_sport1" -> Res.drawable.station_sport1
        "competition_bundesliga" -> Res.drawable.competition_bundesliga
        "competition_dfb_pokal" -> Res.drawable.competition_dfb_pokal
        "competition_champions_league" -> Res.drawable.competition_champions_league
        "competition_europa_league" -> Res.drawable.competition_europa_league
        "competition_conference_league" -> Res.drawable.competition_conference_league
        "competition_serie_a" -> Res.drawable.competition_serie_a
        "competition_bundesliga_2" -> Res.drawable.competition_bundesliga_2
        "competition_liga_3" -> Res.drawable.competition_liga_3
        "competition_admiral" -> Res.drawable.competition_admiral
        "competition_la_liga" -> Res.drawable.competition_la_liga
        "competition_premier_league" -> Res.drawable.competition_premier_league
        "competition_nhl" -> Res.drawable.competition_nhl
        "competition_formula_1" -> Res.drawable.competition_formula_1
        "league_bundesliga" -> Res.drawable.league_bundesliga
        "league_bundesliga_2" -> Res.drawable.league_bundesliga_2
        "league_dfb_pokal" -> Res.drawable.league_dfb_pokal
        "club_schalke" -> Res.drawable.club_schalke
        "club_dortmund" -> Res.drawable.club_dortmund
        "club_hsv" -> Res.drawable.club_hsv
        "club_werder" -> Res.drawable.club_werder
        "club_gladbach" -> Res.drawable.club_gladbach
        "club_union" -> Res.drawable.club_union
        "club_stuttgart" -> Res.drawable.club_stuttgart
        else -> catalogueArtwork(key)
    }
    resource?.let { Image(painterResource(it), null, modifier, contentScale = ContentScale.Fit) }
}
