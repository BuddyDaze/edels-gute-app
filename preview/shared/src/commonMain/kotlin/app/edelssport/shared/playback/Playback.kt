package app.edelssport.shared.playback

import app.edelssport.shared.data.ProgrammeState

/** A browser route is only provided by an explicitly authorized registry. */
sealed interface PlaybackRoute {
    data class NativeHls(val url: String) : PlaybackRoute
    data class Browser(val url: String) : PlaybackRoute
    data class PublishedPlayer(val sender: String) : PlaybackRoute
    data object Unavailable : PlaybackRoute
}

class PlaybackResolver(private val browserRoutes: Map<String, String> = emptyMap()) {
    fun resolvePublished(sender: String, replacement: String?, directory: List<String>): PlaybackRoute {
        val name = if (sender.trim().equals("Fetz HP", true)) replacement.orEmpty() else sender
        val channel = directory.firstOrNull { it.trim().equals(name.trim(), true) }
            ?.takeUnless { it.trim().equals("Fetz HP", true) || it.isBlank() } ?: return PlaybackRoute.Unavailable
        return resolve(channel).takeUnless { it == PlaybackRoute.Unavailable } ?: PlaybackRoute.PublishedPlayer(channel)
    }

    fun resolve(channelName: String): PlaybackRoute {
        val name = channelName.trim().lowercase()
        return when (name) {
            "ard", "das erste" -> PlaybackRoute.NativeHls("https://daserste-live.ard-mcdn.de/daserste/live/hls/de/master.m3u8")
            "zdf" -> PlaybackRoute.NativeHls("https://zdf-hls-15.akamaized.net/hls/live/2016498/de/high/master.m3u8")
            else -> browserRoutes.entries.firstOrNull { it.key.trim().lowercase() == name }
                ?.value?.let(PlaybackRoute::Browser) ?: PlaybackRoute.Unavailable
        }
    }
}

sealed interface PlaybackState {
    data object Idle : PlaybackState
    data object Loading : PlaybackState
    data object Buffering : PlaybackState
    data object Ready : PlaybackState
    data object Playing : PlaybackState
    data object Paused : PlaybackState
    data object Ended : PlaybackState
    data class Failed(val error: PlaybackError) : PlaybackState
}

sealed interface PlaybackError {
    data object Unavailable : PlaybackError
    data object Unauthorized : PlaybackError
    data object Forbidden : PlaybackError
    data object GeoRestricted : PlaybackError
    data object Network : PlaybackError
    data object Timeout : PlaybackError
    data object Unsupported : PlaybackError
    data object Browser : PlaybackError
    data object Unknown : PlaybackError
}

interface PlaybackSession {
    fun start(route: PlaybackRoute)
    fun play()
    fun pause()
    fun retry()
    fun stop()
    fun release()
}

data class PlaybackSelection(val title: String, val route: PlaybackRoute)

fun ProgrammeState.selection(id: String, resolver: PlaybackResolver = PlaybackResolver()): PlaybackSelection? {
    val station = senders.firstOrNull { id == "station:$it" }
    val event = programme?.events?.firstOrNull { it.id == id }
    val title = station ?: event?.title ?: return null
    val sender = station ?: event?.sender.orEmpty()
    return PlaybackSelection(title, resolver.resolvePublished(sender, event?.info, senders))
}
