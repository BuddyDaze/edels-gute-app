package app.edelssport.preview.playback

import android.os.Bundle
import android.util.Log
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.webkit.WebViewAssetLoader
import app.edelssport.shared.playback.PlaybackResolver
import app.edelssport.shared.playback.PlaybackRoute

/** Debug-only, offline Media3 fixture. Inspect PlaybackVerification in logcat. */
@OptIn(UnstableApi::class)
class PlaybackVerificationActivity : ComponentActivity() {
    private var controller: PlaybackController? = null
    private lateinit var surface: FrameLayout
    private var browser: BrowserPlayer? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        surface = FrameLayout(this)
        setContentView(surface)
        val scenario = intent.getStringExtra("scenario") ?: "hls"
        val segment = assets.open("playback/sample.ts").use { it.readBytes() }
        val playlist = "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:4\n#EXT-X-MEDIA-SEQUENCE:0\n#EXTINF:4.0,\nsample.ts\n#EXT-X-ENDLIST\n".toByteArray()
        val forbidden = scenario == "403"
        val factory = DataSource.Factory {
            val source = ByteArrayDataSource { uri -> if (uri.lastPathSegment == "sample.ts") segment else playlist }
            object : DataSource by source {
                override fun open(dataSpec: DataSpec): Long {
                    if (forbidden) throw HttpDataSource.InvalidResponseCodeException(403, "Forbidden", null, emptyMap(), dataSpec, byteArrayOf())
                    return source.open(dataSpec)
                }
            }
        }
        val localPages = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
        controller = PlaybackController(surface, factory, { Log.i("PlaybackVerification", "first_frame") }, localPages) {
            Log.i("PlaybackVerification", "state=$it children=${surface.childCount}")
        }
        val fixtureUrl = "https://appassets.androidplatform.net/assets/playback/player.html"
        val route = if (scenario == "browser") PlaybackResolver(mapOf("Fixture" to fixtureUrl)).resolve("Fixture")
        else PlaybackRoute.NativeHls("https://fixture.invalid/master.m3u8")
        Log.i("PlaybackVerification", "start scenario=$scenario")
        controller?.start(route)
        onBackPressedDispatcher.addCallback(this) {
            Log.i("PlaybackVerification", "back")
            controller?.stop()
            finish()
        }
    }

    override fun onDestroy() {
        controller?.release()
        browser?.release()
        Log.i("PlaybackVerification", "released children=${surface.childCount}")
        super.onDestroy()
    }
}
