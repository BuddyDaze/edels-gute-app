package app.edelssport.shared.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PlaybackTest {
    @Test fun publicChannelsAreResolvedCaseInsensitively() {
        val resolver = PlaybackResolver()
        assertEquals(resolver.resolve("ARD"), resolver.resolve("  Das Erste "))
        assertIs<PlaybackRoute.NativeHls>(resolver.resolve("zDf"))
    }
    @Test fun unknownChannelsDoNotImplicitlyOpenBrowser() {
        assertEquals(PlaybackRoute.Unavailable, PlaybackResolver().resolve("unknown"))
    }
    @Test fun browserRequiresExplicitRegistryAndCannotOverridePublicChannels() {
        val resolver = PlaybackResolver(mapOf(" Example " to "https://example.org/player", "ARD" to "https://example.org"))
        assertEquals(PlaybackRoute.Browser("https://example.org/player"), resolver.resolve("example"))
        assertIs<PlaybackRoute.NativeHls>(resolver.resolve("ard"))
    }

    @Test fun publishedStationsAndExplicitReplacementsUseTheOriginalPlayer() {
        val resolver = PlaybackResolver()
        val directory = listOf("Fetz 2", "Sport 1", "ARD", "Fetz HP")
        assertEquals(PlaybackRoute.PublishedPlayer("Fetz 2"), resolver.resolvePublished(" fetz 2 ", null, directory))
        assertEquals(PlaybackRoute.PublishedPlayer("Sport 1"), resolver.resolvePublished("Fetz HP", "Sport 1", directory))
        assertEquals(PlaybackRoute.Unavailable, resolver.resolvePublished("Fetz HP", "Ersatz später", directory))
        assertEquals(PlaybackRoute.Unavailable, resolver.resolvePublished("Unbekannt", "Fetz 2", directory))
        assertIs<PlaybackRoute.NativeHls>(resolver.resolvePublished("ARD", null, directory))
    }
}
