package app.edelssport.preview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.net.Uri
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
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.edelssport.shared.ui.DesignTokens
import app.edelssport.shared.ui.TvPanel
import app.edelssport.SiteFilters
import app.edelssport.configureBlockedWebContent
import app.edelssport.shared.data.ProgrammeState
import androidx.compose.runtime.remember
import app.edelssport.shared.ui.AppSection
import app.edelssport.shared.ui.PlatformFamily
import app.edelssport.shared.ui.PlatformScaffold
import app.edelssport.shared.ui.PlatformScheduleScreen
import app.edelssport.shared.ui.ScheduleScreen
import app.edelssport.shared.ui.scheduleBoard
import app.edelssport.shared.ui.tvHome
import kotlin.time.Instant

/**
 * The plan: a table on the TV, the FigCraft "Android · Sendeplan" list on phones and tablets. [play] starts the station
 * behind an entry, [focusEventId] is the entry to land on again, [chat] opens the chat from the navigation bar.
 */
internal fun Context.schedulePanel(
    state: () -> ProgrammeState,
    now: () -> Instant,
    tv: Boolean,
    close: () -> Unit,
    play: (String) -> Unit,
    focusEventId: String? = null,
    chat: () -> Unit = {},
): ComposeView =
    ComposeView(this).apply {
        setContent {
            if (tv) {
                ScheduleScreen(state(), now(), close, requestInitialFocus = true, onPlay = play, focusEventId = focusEventId)
            } else {
                val programme = state()
                val at = now()
                val status = remember(programme, at) { programme.tvHome(at, "all").let { it.message ?: it.updatedLabel } }
                val plan = remember(programme, at) { programme.scheduleBoard(at) }
                PlatformScaffold(
                    PlatformFamily.ANDROID, AppSection.SCHEDULE, status,
                    onSection = { if (it == AppSection.PROGRAMME) close() }, onChat = chat,
                ) { metrics ->
                    PlatformScheduleScreen(plan, metrics, onPlay = play, focusEntryId = focusEventId)
                }
            }
        }
    }

/**
 * The Sportchat page. Full screen it brings its own title and back button; [embedded] in the Wiedergabe page's
 * sidebar it is only the page, as FigCraft "Eingebettete Seite".
 */
@SuppressLint("ViewConstructor")
internal class PreviewChat(
    context: Context, private val filters: SiteFilters, close: () -> Unit, embedded: Boolean = false,
) : FrameLayout(context) {
    private val status = TextView(context).apply {
        text = "Sportchat wird geladen …"
        textSize = 17f
        setTextColor(0xFFC9C9CB.toInt())
        gravity = Gravity.CENTER
    }
    private val content = FrameLayout(context)
    private var web: WebView? = null
    private var failed = false

    init {
        if (embedded) {
            addView(content, LayoutParams(-1, -1))
        } else {
            // Full screen on the TV: the start page's frame and header, the page in its "Eingebettete Seite" surface.
            addView(ComposeView(context).apply {
                setContent {
                    TvPanel("Sportchat", null, close) {
                        AndroidView(
                            { content },
                            Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)
                                .clip(RoundedCornerShape(DesignTokens.Shape.TileRadius)),
                        )
                    }
                }
            }, LayoutParams(-1, -1))
        }
        val view = WebView(context).also { web = it }
        view.configureBlockedWebContent()
        view.setBackgroundColor(EMBEDDED_PAGE)
        view.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                if (request.isForMainFrame) !chatPage(request.url) else !chatHost(request.url)

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest) =
                filters.intercept(request, CHAT_URL, ::chatPage)

            override fun onPageFinished(view: WebView, url: String) {
                if (!failed && chatPage(Uri.parse(url))) status.visibility = View.GONE
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) error()
            }

            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                if (request.isForMainFrame) error()
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                release()
                error()
                return true
            }
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) = request.deny()
        }
        // The chat lives in a cross-origin frame, so page zoom cannot reach it. Lay the page out on a canvas
        // 1/scale larger and shrink the whole view instead: more, older messages fit on one screen.
        view.pivotX = 0f
        view.pivotY = 0f
        view.scaleX = CHAT_SCALE
        view.scaleY = CHAT_SCALE
        content.addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
            val width = ((right - left) / CHAT_SCALE).toInt()
            val height = ((bottom - top) / CHAT_SCALE).toInt()
            val params = view.layoutParams
            if (width > 0 && height > 0 && (params.width != width || params.height != height)) {
                params.width = width
                params.height = height
                view.layoutParams = params
            }
        }
        content.addView(view, LayoutParams(-1, -1))
        content.addView(status, LayoutParams(-1, -1))
        view.loadUrl(CHAT_URL)
    }

    private fun error() {
        failed = true
        status.text = "Sportchat derzeit nicht verfügbar"
        status.visibility = View.VISIBLE
    }

    fun pause() { web?.onPause() }
    fun resume() { web?.onResume() }

    fun release() {
        val view = web ?: return
        web = null
        (view.parent as? FrameLayout)?.removeView(view)
        view.stopLoading()
        view.destroy()
    }

    private companion object {
        /** FigCraft "Eingebettete Seite" (#181819). */
        const val EMBEDDED_PAGE = 0xFF181819.toInt()
        const val CHAT_URL = "https://stube-sport.chatango.com/"
        const val CHAT_SCALE = .62f

        fun chatPage(uri: Uri): Boolean =
            chatHost(uri) && uri.host == "stube-sport.chatango.com" && uri.path.orEmpty() in setOf("", "/", "/group")

        fun chatHost(uri: Uri): Boolean {
            val host = uri.host ?: return false
            return uri.scheme == "https" && uri.userInfo == null && (uri.port == -1 || uri.port == 443) &&
                (host == "chatango.com" || host.endsWith(".chatango.com"))
        }
    }
}
