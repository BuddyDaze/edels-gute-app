package app.edelssport

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Message
import android.view.Gravity
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout

/** The site's public Sport Chat, hosted in a native TV panel. */
@SuppressLint("ViewConstructor")
internal class ChatPane(context: Context, filters: SiteFilters, close: () -> Unit) : FrameLayout(context) {
    private var web: WebView? = null
    private var failed = false
    private val status = context.label("Chat wird geladen …", 15, muted).apply {
        gravity = Gravity.CENTER
    }

    init {
        setBackgroundColor(canvasColor)
        val layout = context.column().apply {
            setPadding(context.dp(38), context.dp(24), context.dp(38), context.dp(24))
        }
        addView(layout, LayoutParams(-1, -1))
        val back = context.action("Zurück", close)
        val header = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(context.label("Sportchat", 31, paper, true), LinearLayout.LayoutParams(0, -2, 1f))
            addView(back, LinearLayout.LayoutParams(-2, context.dp(48)))
        }
        layout.addView(header, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = context.dp(14) })
        val content = FrameLayout(context)
        layout.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        val view = WebView(context).also { web = it }
        view.configureBlockedWebContent()
        view.setBackgroundColor(android.graphics.Color.BLACK)
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                if (request.isForMainFrame) !isChatPage(request.url) else !isChatango(request.url)

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                filters.intercept(request, CHAT_URL, ::isChatPage)

            override fun onPageFinished(view: WebView, url: String) {
                if (!isChatPage(Uri.parse(url))) return
                if (!failed) status.visibility = GONE
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) showError()
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                if (request.isForMainFrame) showError()
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                release()
                showError()
                return true
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(view: WebView, dialog: Boolean, gesture: Boolean, message: Message) = false
            override fun onPermissionRequest(request: PermissionRequest) = request.deny()
        }
        content.addView(view, LayoutParams(-1, -1))
        content.addView(status, LayoutParams(-1, -1))
        view.loadUrl(CHAT_URL)
        post { back.requestFocus() }
    }

    private fun showError() {
        failed = true
        status.text = "Der Sport Chat konnte nicht geladen werden."
        status.visibility = VISIBLE
    }

    fun pauseContent() { web?.onPause() }
    fun resumeContent() { web?.onResume() }

    fun release() {
        val view = web ?: return
        web = null
        (view.parent as? FrameLayout)?.removeView(view)
        view.destroy()
    }

    private companion object {
        // Public room published by the Sport Chat embed on Edels Sport.
        const val CHAT_URL = "https://stube-sport.chatango.com/"

        fun isChatPage(uri: Uri): Boolean = isChatango(uri) &&
            uri.host == "stube-sport.chatango.com" && uri.path.orEmpty() in setOf("", "/", "/group")

        fun isChatango(uri: Uri): Boolean {
            val host = uri.host ?: return false
            return uri.scheme == "https" && uri.userInfo == null && (uri.port == -1 || uri.port == 443) &&
                (host == "chatango.com" || host.endsWith(".chatango.com"))
        }
    }
}
