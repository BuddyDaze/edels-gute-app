package app.edelssport

import android.annotation.SuppressLint
import android.content.res.AssetManager
import android.net.Uri
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import com.luna.browser.data.filter.FilterBuilder
import com.luna.browser.data.filter.FilterEngine
import com.luna.browser.data.filter.Type

internal const val START_URL = "https://edels-stube.eu/sport.html"

internal class SiteFilters(assets: AssetManager) {
    private val engine: FilterEngine
    private val siteRules: FilterEngine

    init {
        val builder = FilterBuilder()
        for (list in listOf("easylist", "easyprivacy", "site-compat")) {
            assets.open("filters/$list.txt").bufferedReader().use {
                check(builder.add(it.lineSequence(), networkOnly = true) > 0) { "Empty $list" }
            }
        }
        engine = builder.build()
        val local = FilterBuilder()
        assets.open("filters/site.txt").bufferedReader().use {
            check(local.add(it.lineSequence(), networkOnly = true) > 0) { "Empty site filters" }
        }
        siteRules = local.build()
    }

    fun intercept(request: WebResourceRequest, currentPage: String, allowedPage: (Uri) -> Boolean): WebResourceResponse? {
        val uri = request.url
        if (request.isForMainFrame && !allowedPage(uri)) return blocked()
        if (uri.scheme != "https") return null
        if (request.isForMainFrame) return null
        val type = request.resourceType()
        val explicit = request.header("Referer") ?: request.header("Origin")
        // WebView does not tell us which frame sent the request. Without a Referer, an image would be
        // judged against the top page and look third-party even inside a player frame on another host,
        // so images then count as same-party and only host-based rules can block them.
        val source = explicit ?: if (type == Type.IMAGE) uri.toString() else currentPage
        val rule = blockingRule(uri.toString(), source, type) ?: return null
        if (type == Type.IMAGE) Log.d(TAG, "blocked image ${uri.host}${uri.path} by $rule (source=${explicit ?: "none"})")
        return blocked()
    }

    private fun blockingRule(url: String, source: String, type: Int): Any? =
        siteRules.match(url, source, type) ?: engine.match(url, source, type)

    fun blockedUrl(url: String, source: String, type: Int): Boolean =
        siteRules.match(url, source, type) != null || engine.match(url, source, type) != null

    private fun blocked() = WebResourceResponse(
        "text/plain", "utf-8", 204, "No Content", emptyMap(), ByteArray(0).inputStream()
    )

    private fun WebResourceRequest.header(name: String): String? =
        requestHeaders[name] ?: requestHeaders.entries.firstOrNull { it.key.equals(name, true) }?.value

    // WebView does not expose a typed resource classification in its interception API.
    private fun WebResourceRequest.resourceType(): Int {
        if (isForMainFrame) return Type.DOCUMENT
        when (header("Sec-Fetch-Dest")) {
            "frame", "iframe", "document" -> return Type.SUBDOCUMENT
            "script", "worker", "sharedworker" -> return Type.SCRIPT
            "image" -> return Type.IMAGE
            "style" -> return Type.STYLESHEET
            "font" -> return Type.FONT
            "audio", "video", "track" -> return Type.MEDIA
            "object", "embed" -> return Type.OBJECT
        }
        val accept = header("Accept").orEmpty().lowercase()
        val extension = url.path.orEmpty().substringAfterLast('.', "").lowercase()
        return when {
            accept.startsWith("text/html") -> Type.SUBDOCUMENT
            accept.startsWith("image/") || extension in imageExtensions -> Type.IMAGE
            accept.startsWith("text/css") || extension == "css" -> Type.STYLESHEET
            accept.startsWith("video/") || accept.startsWith("audio/") || extension in mediaExtensions -> Type.MEDIA
            extension in scriptExtensions -> Type.SCRIPT
            extension in fontExtensions -> Type.FONT
            else -> Type.AMBIGUOUS
        }
    }

    private companion object {
        const val TAG = "SiteFilters"
        val imageExtensions = setOf("png", "jpg", "jpeg", "gif", "webp", "svg", "avif", "ico")
        val mediaExtensions = setOf("mp4", "webm", "m3u8", "mpd", "m4s", "ts", "aac", "mp3", "m4a", "vtt")
        val scriptExtensions = setOf("js", "mjs")
        val fontExtensions = setOf("woff", "woff2", "ttf", "otf", "eot")
    }
}


@SuppressLint("SetJavaScriptEnabled")
internal fun WebView.configureBlockedWebContent() {
    with(settings) {
        javaScriptEnabled = true
        domStorageEnabled = true
        allowFileAccess = false
        allowContentAccess = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        safeBrowsingEnabled = true
        setSupportMultipleWindows(true)
        javaScriptCanOpenWindowsAutomatically = false
    }
    CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
}
