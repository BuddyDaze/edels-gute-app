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
}
