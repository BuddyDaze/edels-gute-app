package app.edelssport.preview.playback

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.webkit.WebViewAssetLoader
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import app.edelssport.shared.playback.PlaybackError
import app.edelssport.shared.playback.PlaybackRoute
import app.edelssport.shared.playback.PlaybackSession
import app.edelssport.shared.playback.PlaybackState

/** Owns only the child it installs; the host owns [container] and calls release on teardown. */
@OptIn(UnstableApi::class)
class PlaybackController(
    private val container: FrameLayout,
    private val dataSourceFactory: DataSource.Factory? = null,
    private val onFirstFrame: () -> Unit = {},
    private val browserAssets: WebViewAssetLoader? = null,
    private val onState: (PlaybackState) -> Unit,
) : PlaybackSession {
    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private var web: WebView? = null
    private var released = false
    private var generation = 0
    private var lastRoute: PlaybackRoute? = null
    private var canRetry = false
    private val handler = Handler(Looper.getMainLooper())
    private var stallToken = 0

    override fun start(route: PlaybackRoute) {
        check(!released) { "PlaybackController has been released" }
        clear()
        canRetry = false
        lastRoute = route
        when (route) {
            is PlaybackRoute.NativeHls -> startNative(route.url)
            is PlaybackRoute.Browser -> startBrowser(route.url)
            is PlaybackRoute.PublishedPlayer -> onState(PlaybackState.Failed(PlaybackError.Unsupported))
            PlaybackRoute.Unavailable -> onState(PlaybackState.Failed(PlaybackError.Unavailable))
        }
    }

    private fun startNative(url: String) {
        if (!isHttps(url)) {
            onState(PlaybackState.Failed(PlaybackError.Unsupported))
            return
        }
        val current = generation
        val builder = ExoPlayer.Builder(container.context)
        val sourceFactory = dataSourceFactory ?: ResolvingDataSource.Factory(
            DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(false)
        ) { spec ->
            if (!isHttps(spec.uri.toString())) throw java.io.IOException("Unsupported resource URI")
            spec
        }
        builder.setMediaSourceFactory(DefaultMediaSourceFactory(sourceFactory).setLoadErrorHandlingPolicy(object : DefaultLoadErrorHandlingPolicy() {
            override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
                val error = loadErrorInfo.exception
                if (error is HttpDataSource.InvalidResponseCodeException && error.responseCode in setOf(401, 403, 451)) return C.TIME_UNSET
                return super.getRetryDelayMsFor(loadErrorInfo)
            }
        }))
        val exo = builder.build()
        exo.setAudioAttributes(AudioAttributes.DEFAULT, true)
        player = exo
        val view = PlayerView(container.context).also {
            playerView = it
            it.player = exo
            it.isFocusable = true
            it.keepScreenOn = true
            it.controllerShowTimeoutMs = 3_000
            container.addView(it, FrameLayout.LayoutParams(-1, -1))
        }
        exo.addListener(object : Player.Listener {
            private var failed = false
            override fun onRenderedFirstFrame() { if (current == generation) onFirstFrame() }
            override fun onPlayerError(error: PlaybackException) {
                if (current != generation) return
                failed = true
                val mapped = mapError(error)
                canRetry = true
                handler.removeCallbacksAndMessages(null)
                onState(PlaybackState.Failed(mapped))
            }
            override fun onPlaybackStateChanged(playbackState: Int) = publish()
            override fun onIsPlayingChanged(isPlaying: Boolean) = publish()
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = publish()
            private fun publish() {
                if (current != generation || failed) return
                val state = when (exo.playbackState) {
                    Player.STATE_BUFFERING -> PlaybackState.Buffering
                    Player.STATE_READY -> if (exo.isPlaying) PlaybackState.Playing else PlaybackState.Paused
                    Player.STATE_ENDED -> PlaybackState.Ended
                    else -> PlaybackState.Loading
                }
                armWatchdog(state == PlaybackState.Loading || state == PlaybackState.Buffering)
                onState(state)
            }
        })
        onState(PlaybackState.Loading)
        armWatchdog(true)
        exo.setMediaItem(MediaItem.fromUri(url))
        exo.prepare()
        exo.playWhenReady = true
        view.requestFocus()
    }

    /** A stream that neither renders nor fails would otherwise leave the viewer on a spinner forever. */
    private fun armWatchdog(waiting: Boolean) {
        handler.removeCallbacksAndMessages(null)
        if (!waiting) return
        val current = generation
        handler.postDelayed({
            if (current == generation && !released) {
                canRetry = true
                playerView?.player = null
                player?.release()
                player = null
                onState(PlaybackState.Failed(PlaybackError.Timeout))
            }
        }, STALL_TIMEOUT_MS)
    }

    @SuppressLint("SetJavaScriptEnabled") // Authorized player pages may require JavaScript.
    private fun startBrowser(url: String) {
        val origin = origin(url)
        if (origin == null) {
            onState(PlaybackState.Failed(PlaybackError.Unsupported))
            return
        }
        val current = generation
        val view = WebView(container.context)
        web = view
        view.settings.javaScriptEnabled = true
        view.settings.domStorageEnabled = true
        view.settings.allowFileAccess = false
        view.settings.allowContentAccess = false
        view.settings.safeBrowsingEnabled = true
        view.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) = request.deny()
        }
        view.webViewClient = object : WebViewClient() {
            private var failed = false
            override fun onPageFinished(view: WebView, url: String) {
                if (current == generation && !failed && origin(url) == origin) onState(PlaybackState.Ready)
            }
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                origin(request.url.toString()) != origin
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                if (origin(request.url.toString()) != origin) {
                    return WebResourceResponse("text/plain", "utf-8", 403, "Forbidden", emptyMap(), ByteArray(0).inputStream())
                }
                return browserAssets?.shouldInterceptRequest(request.url)
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (current == generation && request.isForMainFrame) { failed = true; onState(PlaybackState.Failed(PlaybackError.Browser)) }
            }
            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                if (current == generation && request.isForMainFrame) { failed = true; onState(PlaybackState.Failed(httpError(response.statusCode))) }
            }
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                if (current == generation) {
                    clear()
                    onState(PlaybackState.Failed(PlaybackError.Browser))
                }
                return true
            }
        }
        container.addView(view, FrameLayout.LayoutParams(-1, -1))
        onState(PlaybackState.Loading)
        view.loadUrl(url)
        view.requestFocus()
    }

    override fun play() { player?.play() }
    override fun pause() { player?.pause() }
    override fun retry() {
        if (canRetry) lastRoute?.let(::start)
    }

    private companion object {
        const val STALL_TIMEOUT_MS = 30_000L
    }

    override fun stop() {
        if (released) return
        clear()
        lastRoute = null
        onState(PlaybackState.Idle)
    }

    override fun release() {
        if (released) return
        clear()
        lastRoute = null
        released = true
    }

    private fun clear() {
        generation++
        handler.removeCallbacksAndMessages(null)
        playerView?.let { it.player = null; container.removeView(it) }
        playerView = null
        player?.release()
        player = null
        web?.let { it.stopLoading(); container.removeView(it); it.destroy() }
        web = null
    }
}

private fun isHttps(url: String): Boolean = origin(url) != null
private fun origin(url: String): String? {
    val uri = Uri.parse(url)
    val host = uri.host?.takeIf(String::isNotBlank) ?: return null
    if (!uri.scheme.equals("https", true) || uri.userInfo != null) return null
    return "https://${host.lowercase()}:${if (uri.port == -1) 443 else uri.port}"
}

private fun httpError(status: Int): PlaybackError = when (status) {
    401 -> PlaybackError.Unauthorized
    403 -> PlaybackError.Forbidden
    451 -> PlaybackError.GeoRestricted
    else -> PlaybackError.Network
}

private fun mapError(error: PlaybackException): PlaybackError {
    var cause: Throwable? = error
    while (cause != null) {
        if (cause is HttpDataSource.InvalidResponseCodeException) return httpError(cause.responseCode)
        cause = cause.cause
    }
    return when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> PlaybackError.Timeout
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> PlaybackError.Network
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> PlaybackError.Unsupported
        else -> PlaybackError.Unknown
    }
}
