package app.edelssport

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.ServiceWorkerClient
import android.webkit.ServiceWorkerController
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONArray

internal class ScheduleReader(private val parent: ViewGroup, private val filters: SiteFilters) {
    private val context = parent.context
    private val handler = Handler(Looper.getMainLooper())
    private var web: WebView? = null
    @SuppressLint("RequiresFeature") // Both required WebView features are checked before setup.
    fun read(url: String, result: (List<List<String>>?) -> Unit) {
        close()
        if (!isEmbed(Uri.parse(url)) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)
        ) {
            result(null)
            return
        }
        val view = WebView(context).also { web = it }
        view.isFocusable = false
        view.importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        view.configureBlockedWebContent()
        val workers = ServiceWorkerController.getInstance()
        workers.serviceWorkerWebSettings.allowFileAccess = false
        workers.serviceWorkerWebSettings.allowContentAccess = false
        workers.setServiceWorkerClient(object : ServiceWorkerClient() {
            override fun shouldInterceptRequest(request: WebResourceRequest) =
                filters.intercept(request, url, ::isPadDocument)
        })
        view.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(view: WebView, dialog: Boolean, gesture: Boolean, message: android.os.Message) = false
            override fun onPermissionRequest(request: android.webkit.PermissionRequest) = request.deny()
        }
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                if (request.isForMainFrame) !isEmbed(request.url)
                else request.url.scheme !in setOf("https", "about", "blob")

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                filters.intercept(request, url, ::isPadDocument)

            override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                if (web === view) {
                    close()
                    result(null)
                }
                return true
            }
        }
        WebViewCompat.addWebMessageListener(view, "edelsSchedule", origins) { sender, message, origin, _, _ ->
            if (sender !== web || origin.toString() !in origins) return@addWebMessageListener
            val data = message.data.orEmpty()
            val rows = parse(data) ?: return@addWebMessageListener
            // Finish outside the JavaScript message callback.
            handler.post {
                if (sender === web) {
                    close()
                    result(rows)
                }
            }
        }
        val script = context.assets.open("read-schedule.js").bufferedReader().use { it.readText() }
        WebViewCompat.addDocumentStartJavaScript(view, script, origins)
        parent.addView(view, 0, ViewGroup.LayoutParams(-1, -1))
        view.loadUrl(url)
        handler.postDelayed({
            if (web === view) {
                close()
                result(null)
            }
        }, 25_000)
    }

    fun close() {
        handler.removeCallbacksAndMessages(null)
        val view = web ?: return
        web = null
        parent.removeView(view)
        view.destroy()
        ServiceWorkerController.getInstance().setServiceWorkerClient(null)
    }

    companion object {
      internal fun parse(json: String): List<List<String>>? = runCatching {
        require(json.length <= 320_000)
        val rows = JSONArray(json)
        require(rows.length() in 1..250)
        (0 until rows.length()).map { index ->
            val cells = rows.getJSONArray(index)
            (0 until 4).map { cells.optString(it).take(300) }
        }
    }.getOrNull()

        private val origins = setOf("https://cryptpad.fr", "https://sandbox.cryptpad.info")

        private fun isPadDocument(uri: Uri): Boolean =
            uri.scheme == "https" && uri.host == "cryptpad.fr" && uri.userInfo == null &&
                uri.port in listOf(-1, 443) && uri.path == "/pad/"

        private fun isEmbed(uri: Uri): Boolean =
            isPadDocument(uri) && uri.fragment.orEmpty().startsWith("/2/pad/view/") &&
                uri.fragment.orEmpty().endsWith("/embed/")

        data class Source(val url: String, val senders: List<String>)

        fun discover(): Source {
            val html = fetchBytes(START_URL, 256_000).decodeToString()
            val sources = Regex("""<iframe\b[^>]*\bsrc\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            val url = sources.findAll(html).map { it.groupValues[1].replace("&amp;", "&") }
                .first { isEmbed(Uri.parse(it)) }
            val anchors = Regex("""<a\b([^>]*)>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            val playerTarget = Regex("""\btarget\s*=\s*["']player["']""", RegexOption.IGNORE_CASE)
            val senders = anchors.findAll(html).mapNotNull { anchor ->
                val label = android.text.Html.fromHtml(anchor.groupValues[2], 0).toString().trim()
                if (label.isBlank() || label.equals("Player-Off", true)) null
                else if (playerTarget.containsMatchIn(anchor.groupValues[1]) || label.equals("Fetz HP", true)) label
                else null
            }.distinct().toList()
            return Source(url, senders)
        }
    }
}
