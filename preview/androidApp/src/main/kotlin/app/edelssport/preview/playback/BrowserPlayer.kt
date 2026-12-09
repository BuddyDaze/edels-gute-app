package app.edelssport.preview.playback

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.webkit.WebViewAssetLoader
import com.luna.browser.data.filter.Type
import app.edelssport.START_URL
import app.edelssport.SiteFilters
import app.edelssport.configureBlockedWebContent
import app.edelssport.shared.playback.PlaybackError
import app.edelssport.shared.playback.PlaybackState
import org.json.JSONObject

/**
 * Embedded player for sources that are only published as a browser page. It reports the same
 * [PlaybackState] values as the native player, so the host shows one consistent loading, error
 * and retry interface. The top-level page stays on the published player origin.
 */
@SuppressLint("ViewConstructor")
internal class BrowserPlayer(
    context: Context,
    page: Page,
    filters: SiteFilters,
    private val browserAssets: WebViewAssetLoader? = null,
    /**
     * Where the page's fullscreen video goes on phones and tablets, where this player is only the picture area of the
     * Wiedergabe page: the host shows the view over the whole screen, and takes it down again on null. Without it (TV,
     * where the player already fills the screen) the view covers this player.
     */
    private val onFullscreen: ((View?) -> Unit)? = null,
    private val onState: (PlaybackState) -> Unit,
) : FrameLayout(context) {
    sealed interface Page {
        data class Sender(val name: String) : Page
        data class Link(val url: String) : Page
    }

    private var web: WebView? = null
    private var fullscreen: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private val handler = Handler(Looper.getMainLooper())
    private var settled = false
    private var released = false
    private val timeout = Runnable { fail(PlaybackError.Timeout) }
    private val link = (page as? Page.Link)?.url?.let(Uri::parse)
    @Volatile private var entry = link ?: Uri.parse(START_URL)
    private var redirectCount = 0
    private var challengePage = false

    init {
        setBackgroundColor(Color.BLACK)
        val script = (page as? Page.Sender)?.let { sender ->
            val open = context.assets.open("open-original-player.js").bufferedReader().use { it.readText() }
            "(function(sender) {\n$open\n})(${JSONObject.quote(sender.name)});"
        }
        val view = WebView(context).also { web = it }
        view.configureBlockedWebContent()
        view.settings.mediaPlaybackRequiresUserGesture = false
        view.setBackgroundColor(Color.BLACK)
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        val injectOnFinish = !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        if (!injectOnFinish) {
            if (script != null) {
                WebViewCompat.addDocumentStartJavaScript(view, script, ORIGINS)
                WebViewCompat.addDocumentStartJavaScript(view, asset("clean-ep10-player.js"), setOf("https://ep10.top"))
            }
            val autoplay = if (link == null) asset("autoplay.js") else PLAY_PUBLISHED_VIDEO
            WebViewCompat.addDocumentStartJavaScript(view, "if (location.protocol === 'https:') {\n$autoplay\n}", setOf("*"))
        }
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url
                if (!request.isForMainFrame) return url.scheme !in setOf("https", "about", "blob")
                if (allowedPage(url)) return false
                if (link != null && !settled && request.isRedirect && isHttpsPage(url) && redirectCount < 5 &&
                    !filters.blockedUrl(url.toString(), entry.toString(), Type.DOCUMENT)
                ) {
                    entry = url
                    redirectCount++
                    return false
                }
                return true
            }

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                browserAssets?.shouldInterceptRequest(request.url)
                    ?: filters.intercept(request, entry.toString(), ::allowedPage)

            override fun onPageFinished(view: WebView, url: String) {
                if (!allowedPage(Uri.parse(url)) || released) return
                if (injectOnFinish) view.evaluateJavascript(script ?: PLAY_PUBLISHED_VIDEO, null)
                settle(PlaybackState.Ready)
            }

            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                challengePage = false
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) fail(PlaybackError.Network)
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                if (!request.isForMainFrame) return
                if (link != null && response.responseHeaders.orEmpty().any { (key, value) ->
                    key.equals("cf-mitigated", true) && value.equals("challenge", true)
                }) {
                    challengePage = true
                    settle(PlaybackState.Ready)
                    return
                }
                fail(when (response.statusCode) {
                    401 -> PlaybackError.Unauthorized
                    403 -> PlaybackError.Forbidden
                    451 -> PlaybackError.GeoRestricted
                    else -> PlaybackError.Network
                })
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                teardown()
                fail(PlaybackError.Browser)
                return true
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(view: WebView, dialog: Boolean, gesture: Boolean, message: Message) = false
            override fun onPermissionRequest(request: PermissionRequest) = request.deny()

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (fullscreen != null) {
                    callback.onCustomViewHidden()
                    return
                }
                fullscreen = view
                fullscreenCallback = callback
                view.defaultFocusHighlightEnabled = false
                web?.visibility = INVISIBLE
                val host = onFullscreen
                if (host != null) host(view) else addView(view, LayoutParams(-1, -1))
                view.requestFocus()
            }

            override fun onHideCustomView() = closeFullscreen(notify = false)
        }
        addView(view, LayoutParams(-1, -1))
        keepScreenOn = true
        onState(PlaybackState.Loading)
        handler.postDelayed(timeout, LOAD_TIMEOUT_MS)
        view.requestFocus()
        view.loadUrl(entry.toString())
    }

    private fun asset(name: String) = context.assets.open(name).bufferedReader().use { it.readText() }

    private fun allowedPage(uri: Uri): Boolean = if (link == null) isSportPage(uri)
        else isHttpsPage(uri) && uri.host.equals(entry.host, ignoreCase = true)

    private fun settle(state: PlaybackState) {
        if (settled || released) return
        settled = true
        handler.removeCallbacks(timeout)
        onState(state)
    }

    private fun fail(error: PlaybackError) {
        if (released) return
        handler.removeCallbacks(timeout)
        settled = true
        web?.stopLoading()
        onState(PlaybackState.Failed(error))
    }

    /** Leaves the page's fullscreen video first; returns false when nothing was consumed. */
    fun handleBack(): Boolean {
        if (fullscreen == null) return false
        closeFullscreen(notify = true)
        return true
    }

    /**
     * A remote has no pointer. The centre key is therefore translated into one tap in the middle of
     * the player, which starts playback and toggles the page's controls like a touch would.
     * Arrow keys remain native page focus navigation.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val select = event.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || event.keyCode == KeyEvent.KEYCODE_ENTER ||
            event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER || event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        val target = web
        if (select && !challengePage && fullscreen == null && target != null && target.visibility == VISIBLE) {
            if (event.action == KeyEvent.ACTION_UP && event.repeatCount == 0) tapCenter(target)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun tapCenter(view: WebView) {
        val x = view.width / 2f
        val y = view.height / 2f
        val down = SystemClock.uptimeMillis()
        for (action in intArrayOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val motion = MotionEvent.obtain(down, down + if (action == MotionEvent.ACTION_UP) 60 else 0, action, x, y, 0)
            motion.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
            view.dispatchTouchEvent(motion)
            motion.recycle()
        }
    }

    private fun closeFullscreen(notify: Boolean) {
        val content = fullscreen ?: return
        val callback = fullscreenCallback
        fullscreen = null
        fullscreenCallback = null
        val host = onFullscreen
        if (host != null) host(null) else removeView(content)
        web?.visibility = VISIBLE
        web?.requestFocus()
        if (notify) callback?.onCustomViewHidden()
    }

    fun pauseContent() = web?.onPause()
    fun resumeContent() = web?.onResume()

    private fun teardown() {
        handler.removeCallbacks(timeout)
        closeFullscreen(notify = true)
        val view = web ?: return
        web = null
        view.stopLoading()
        view.loadUrl("about:blank")
        removeView(view)
        view.destroy()
        keepScreenOn = false
    }

    fun release() {
        if (released) return
        teardown()
        released = true
    }

    private companion object {
        const val LOAD_TIMEOUT_MS = 25_000L
        val ORIGINS = setOf("https://edels-stube.eu", "https://www.edels-stube.eu")
        val PLAY_PUBLISHED_VIDEO = """
            (() => {
                const seen = new WeakSet();
                const play = video => {
                    if (!(video instanceof HTMLVideoElement) || seen.has(video)) return;
                    seen.add(video);
                    if (video.paused) video.play().catch(() => {});
                };
                document.addEventListener('loadedmetadata', event => play(event.target), true);
                const start = () => document.querySelectorAll('video').forEach(play);
                if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', start, {once:true});
                else start();
            })();
        """.trimIndent()

        fun isSportPage(uri: Uri): Boolean =
            uri.scheme == "https" && uri.host in setOf("edels-stube.eu", "www.edels-stube.eu") &&
                uri.userInfo == null && (uri.port == -1 || uri.port == 443) && uri.path == "/sport.html"
    }
}

internal fun isHttpsPage(uri: Uri): Boolean =
    uri.scheme.equals("https", true) && !uri.host.isNullOrBlank() && uri.userInfo == null &&
        (uri.port == -1 || uri.port == 443)
