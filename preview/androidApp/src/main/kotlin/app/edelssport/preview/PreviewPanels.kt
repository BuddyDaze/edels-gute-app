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
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import app.edelssport.SiteFilters
import app.edelssport.configureBlockedWebContent
import app.edelssport.shared.data.ProgrammeState
import kotlin.time.Instant

@DrawableRes
internal fun crestResource(key: String): Int? = when (key) {
    "edels_mark" -> R.drawable.edels_mark
    "club_schalke" -> R.drawable.club_schalke
    "club_dortmund" -> R.drawable.club_dortmund
    "club_hsv" -> R.drawable.club_hsv
    "club_werder" -> R.drawable.club_werder
    "club_gladbach" -> R.drawable.club_gladbach
    "club_union" -> R.drawable.club_union
    "club_stuttgart" -> R.drawable.club_stuttgart
    "league_bundesliga" -> R.drawable.league_bundesliga
    "league_bundesliga_2" -> R.drawable.league_bundesliga_2
    "league_dfb_pokal" -> R.drawable.league_dfb_pokal
    else -> null
}

internal fun Context.schedulePanel(state: () -> ProgrammeState, now: () -> Instant, close: () -> Unit): ComposeView =
    ComposeView(this).apply {
        setContent {
            val current = state()
            val heading = TextStyle(ComposeColor.White, 22.sp, fontWeight = FontWeight.Bold)
            val text = TextStyle(ComposeColor(0xFFF4F4F5), 14.sp)
            val returnFocus = remember { FocusRequester() }
            Column(Modifier.fillMaxSize().background(ComposeColor(0xFF090909)).padding(32.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    BasicText("Sendeplan", Modifier.weight(1f), style = heading)
                    BasicText(
                        "Zurück",
                        Modifier.focusRequester(returnFocus).background(ComposeColor(0xFF252527))
                            .clickable(onClick = close).padding(10.dp),
                        style = text,
                    )
                }
                scheduleMessage(current.scheduleStatus(now()))?.let {
                    BasicText(it, Modifier.padding(vertical = 10.dp), style = text)
                }
                val entries = current.programme?.rows.orEmpty()
                if (entries.isNotEmpty()) {
                    LazyColumn(Modifier.padding(top = 12.dp).fillMaxWidth()) {
                        itemsIndexed(listOf(listOf("Uhrzeit", "Sender", "Veranstaltung", "Info / Ersatz")) + entries) { index, cells ->
                            var focused by remember { mutableStateOf(false) }
                            val background = when {
                                focused -> ComposeColor(0xFF383222)
                                index % 2 == 0 -> ComposeColor(0xFF1A1A1B)
                                else -> ComposeColor(0xFF090909)
                            }
                            Row(Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
                                .focusable(enabled = index > 0).background(background).padding(8.dp)) {
                                cells.forEachIndexed { column, value ->
                                    BasicText(
                                        value,
                                        Modifier.weight(if (column == 2) 2.7f else 1f).padding(end = 8.dp),
                                        style = if (index == 0) text.copy(color = ComposeColor(0xFFFFDB58), fontWeight = FontWeight.Bold) else text,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            LaunchedEffect(Unit) { returnFocus.requestFocus() }
        }
    }

@SuppressLint("ViewConstructor")
internal class PreviewChat(context: Context, private val filters: SiteFilters, close: () -> Unit) : FrameLayout(context) {
    private val status = TextView(context).apply {
        text = "Sportchat wird geladen …"
        textSize = 17f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
    }
    private var web: WebView? = null
    private var failed = false

    init {
        val back = Button(context).apply {
            text = "Zurück"
            setOnClickListener { close() }
        }
        val header = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            val title = TextView(context).apply { text = "Sportchat"; textSize = 24f; setTextColor(Color.WHITE) }
            addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            addView(back)
        }
        val content = FrameLayout(context)
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val padding = (24 * resources.displayMetrics.density).toInt()
            setPadding(padding, padding, padding, padding)
            addView(header, LinearLayout.LayoutParams(-1, -2))
            addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        addView(column, LayoutParams(-1, -1))
        val view = WebView(context).also { web = it }
        view.configureBlockedWebContent()
        view.setBackgroundColor(PREVIEW_BACKGROUND)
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
        content.addView(view, LayoutParams(-1, -1))
        content.addView(status, LayoutParams(-1, -1))
        view.loadUrl(CHAT_URL)
        post { back.requestFocus() }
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
        const val CHAT_URL = "https://stube-sport.chatango.com/"

        fun chatPage(uri: Uri): Boolean =
            chatHost(uri) && uri.host == "stube-sport.chatango.com" && uri.path.orEmpty() in setOf("", "/", "/group")

        fun chatHost(uri: Uri): Boolean {
            val host = uri.host ?: return false
            return uri.scheme == "https" && uri.userInfo == null && (uri.port == -1 || uri.port == 443) &&
                (host == "chatango.com" || host.endsWith(".chatango.com"))
        }
    }
}
