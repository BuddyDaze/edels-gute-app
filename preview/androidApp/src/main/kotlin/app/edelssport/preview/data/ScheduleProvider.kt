package app.edelssport.preview.data

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ServiceWorkerClient
import android.webkit.ServiceWorkerController
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import app.edelssport.START_URL
import app.edelssport.SiteFilters
import app.edelssport.configureBlockedWebContent
import org.jsoup.Jsoup
import java.net.HttpURLConnection
import java.net.URI

internal data class SchedulePublication(val embed: String?, val senders: List<String>) {
    companion object {
        fun parse(html: String): SchedulePublication {
            val document = Jsoup.parse(html)
            val embed = document.select("iframe[src]").map { it.attr("src") }
                .firstOrNull(::validScheduleEmbed)
            val senders = document.select("a").mapNotNull { anchor ->
                val label = anchor.text().trim()
                when {
                    label.isBlank() || label.equals("Player-Off", true) -> null
                    label.equals("Fetz HP", true) || anchor.attr("target").equals("player", true) -> label
                    else -> null
                }
            }.distinct()
            return SchedulePublication(embed, senders)
        }
    }
}

private fun validScheduleEmbed(value: String): Boolean {
    val uri = runCatching { URI(value) }.getOrNull() ?: return false
    val fragment = uri.fragment.orEmpty()
    return uri.scheme == "https" && uri.host == "cryptpad.fr" && uri.userInfo == null &&
        (uri.port == -1 || uri.port == 443) && uri.path == "/pad/" &&
        fragment.startsWith("/2/pad/view/") && fragment.endsWith("/embed/")
}

internal class ScheduleProvider(private val parent: ViewGroup, private val filters: SiteFilters) {
    private val handler = Handler(Looper.getMainLooper())
    private var web: WebView? = null
    private var readerHost: FrameLayout? = null

    @SuppressLint("RequiresFeature") // Both required WebView features are checked below.
    fun read(url: String, onRows: (List<List<String>>?) -> Unit) {
        close()
        if (!validScheduleEmbed(url) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)
        ) {
            onRows(null)
            return
        }
        val view = WebView(parent.context).also { web = it }
        view.isFocusable = false
        view.isFocusableInTouchMode = false
        view.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        view.configureBlockedWebContent()
        val workers = ServiceWorkerController.getInstance()
        workers.serviceWorkerWebSettings.allowFileAccess = false
        workers.serviceWorkerWebSettings.allowContentAccess = false
        workers.setServiceWorkerClient(object : ServiceWorkerClient() {
            override fun shouldInterceptRequest(request: WebResourceRequest) =
                filters.intercept(request, url, ::isPadDocument)
        })
        view.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) = request.deny()
        }

        fun finish(rows: List<List<String>>?, reason: String? = null) {
            if (web !== view) return
            reason?.let { Log.w(TAG, "Planleser: $it") }
            close()
            onRows(rows)
        }

        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                if (request.isForMainFrame) !validScheduleEmbed(request.url.toString())
                else request.url.scheme !in setOf("https", "about", "blob")

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                filters.intercept(request, url, ::isPadDocument)

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) handler.post { finish(null, "Seite nicht geladen (${error.errorCode})") }
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                if (request.isForMainFrame) handler.post { finish(null, "HTTP ${response.statusCode}") }
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                finish(null, "WebView-Prozess beendet")
                return true
            }
        }
        WebViewCompat.addWebMessageListener(view, "edelsSchedule", origins) { sender, message, origin, mainFrame, _ ->
            val expected = if (mainFrame) "https://cryptpad.fr" else "https://sandbox.cryptpad.info"
            if (sender === web && origin.toString() == expected) {
                val rows = decodeRows(message.data) ?: return@addWebMessageListener
                handler.post { finish(rows) }
            }
        }
        val script = parent.context.assets.open("read-schedule.js").bufferedReader().use { it.readText() }
        WebViewCompat.addDocumentStartJavaScript(view, script, origins)
        // CryptPad's scripts need an attached WebView. Keep its rendering and focus out of the TV UI.
        val host = FrameLayout(parent.context).apply {
            alpha = 0f
            isFocusable = false
            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            addView(view, FrameLayout.LayoutParams(-1, -1))
        }
        readerHost = host
        parent.addView(host, 0, ViewGroup.LayoutParams(-1, -1))
        view.loadUrl(url)
        handler.postDelayed({ finish(null, "keine Tabelle nach ${READ_TIMEOUT_MS / 1000} s") }, READ_TIMEOUT_MS)
    }

    fun close() {
        handler.removeCallbacksAndMessages(null)
        val view = web ?: return
        web = null
        readerHost?.let { host ->
            parent.removeView(host)
            host.removeView(view)
        }
        readerHost = null
        view.destroy()
        ServiceWorkerController.getInstance().setServiceWorkerClient(null)
    }

    companion object {
        private const val TAG = "EdelsSportPreview"
        private const val READ_TIMEOUT_MS = 25_000L
        private val origins = setOf("https://cryptpad.fr", "https://sandbox.cryptpad.info")

        private fun isPadDocument(uri: Uri): Boolean =
            uri.scheme == "https" && uri.host == "cryptpad.fr" && uri.userInfo == null &&
                uri.port in listOf(-1, 443) && uri.path == "/pad/"

        fun discover(): SchedulePublication = SchedulePublication.parse(fetchText(START_URL, 256_000))
    }
}

internal fun fetchText(url: String, limit: Int, userAgent: String? = null): String {
    val uri = URI(url)
    require(uri.scheme == "https" && uri.userInfo == null && uri.host != null)
    val connection = uri.toURL().openConnection() as HttpURLConnection
    try {
        connection.instanceFollowRedirects = false
        userAgent?.let { connection.setRequestProperty("User-Agent", it) }
        connection.connectTimeout = 8_000
        connection.readTimeout = 10_000
        check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
        return connection.inputStream.use {
            val result = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = it.read(buffer)
                if (count < 0) break
                check(result.size() + count <= limit) { "Response too large" }
                result.write(buffer, 0, count)
            }
            result.toByteArray().decodeToString()
        }
    } finally {
        connection.disconnect()
    }
}
