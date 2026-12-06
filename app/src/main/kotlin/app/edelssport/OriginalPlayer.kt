package app.edelssport

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Message
import android.view.Gravity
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
import org.json.JSONObject

/** Opens the selected entry inside the original page's named player frame. */
@SuppressLint("ViewConstructor")
internal class OriginalPlayer(context: Context, sender: String, filters: SiteFilters) : FrameLayout(context) {
    private var web: WebView? = null
    private var fullscreen: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null

    init {
        setBackgroundColor(Color.BLACK)
        val asset = context.assets.open("open-original-player.js").bufferedReader().use { it.readText() }
        val script = "(function(sender) {\n$asset\n})(${JSONObject.quote(sender)});"
        val playerCleanup = context.assets.open("clean-ep10-player.js").bufferedReader().use { it.readText() }
        val view = WebView(context).also { web = it }
        view.configureBlockedWebContent()
        view.settings.mediaPlaybackRequiresUserGesture = false
        view.setBackgroundColor(Color.BLACK)
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        val injectOnFinish = !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(view, script, origins)
            WebViewCompat.addDocumentStartJavaScript(view, playerCleanup, setOf("https://ep10.top"))
        }
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                if (request.isForMainFrame) !isSportPage(request.url)
                else request.url.scheme !in setOf("https", "about", "blob")

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                filters.intercept(request, START_URL, ::isSportPage)

            override fun onPageFinished(view: WebView, url: String) {
                if (injectOnFinish && isSportPage(Uri.parse(url))) view.evaluateJavascript(script, null)
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) showError()
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                if (request.isForMainFrame) showError()
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                closeFullscreen(notify = false)
                release()
                showError()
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
                addView(view, LayoutParams(-1, -1))
                view.requestFocus()
            }

            override fun onHideCustomView() = closeFullscreen(notify = false)
        }
        addView(view, LayoutParams(-1, -1))
        keepScreenOn = true
        view.requestFocus()
        view.loadUrl(START_URL)
    }

    private fun showError() {
        addView(context.label("Die Sportseite konnte nicht geladen werden.", 19), LayoutParams(-2, -2, Gravity.CENTER))
    }

    private fun closeFullscreen(notify: Boolean) {
        val content = fullscreen ?: return
        val callback = fullscreenCallback
        fullscreen = null
        fullscreenCallback = null
        removeView(content)
        web?.visibility = VISIBLE
        if (notify) callback?.onCustomViewHidden()
    }

    fun pauseContent() {
        web?.onPause()
    }

    fun resumeContent() {
        web?.onResume()
    }

    fun release() {
        closeFullscreen(notify = true)
        val view = web ?: return
        web = null
        removeView(view)
        view.destroy()
        keepScreenOn = false
    }

    private companion object {
        val origins = setOf("https://edels-stube.eu", "https://www.edels-stube.eu")

        fun isSportPage(uri: Uri): Boolean =
            uri.scheme == "https" && uri.host in setOf("edels-stube.eu", "www.edels-stube.eu") &&
                uri.userInfo == null && (uri.port == -1 || uri.port == 443) && uri.path == "/sport.html"
    }
}
