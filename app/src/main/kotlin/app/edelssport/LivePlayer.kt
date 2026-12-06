package app.edelssport

import android.content.Context
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.PlayerView
import com.luna.browser.data.filter.Type
import java.io.IOException

@OptIn(UnstableApi::class)
internal class LivePlayer(context: Context, private val channel: Channel, private val filters: SiteFilters) :
    FrameLayout(context) {

    private val video = PlayerView(context).apply {
        useController = false
        isFocusable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val info = context.column().apply {
        setPadding(context.dp(20), context.dp(14), context.dp(20), context.dp(14))
        background = context.rounded(backgroundColor)
    }
    private val status = context.label("Live-Stream wird geladen …", 15, muted)
    private val retry = context.action("Erneut versuchen", ::start).apply { visibility = GONE }
    private val player = ExoPlayer.Builder(context).build()
    private var resumePlaying = false
    private var failed = false
    private var accessDenied = false
    private val hideInfo = Runnable { if (player.isPlaying) info.visibility = INVISIBLE }

    init {
        setBackgroundColor(android.graphics.Color.BLACK)
        isFocusable = true
        isFocusableInTouchMode = true
        defaultFocusHighlightEnabled = false
        contentDescription = "Live-Player, ${channel.name}"
        addView(video, LayoutParams(-1, -1))
        info.addView(context.label(channel.name, 24, paper, true))
        info.addView(status, LinearLayout.LayoutParams(-1, -2).apply { topMargin = context.dp(7) })
        info.addView(retry, LinearLayout.LayoutParams(-2, context.dp(44)).apply { topMargin = context.dp(12) })
        addView(info, LayoutParams(context.dp(310), -2, Gravity.START or Gravity.BOTTOM).apply {
            marginStart = context.dp(30)
            bottomMargin = context.dp(30)
        })
        video.player = player
        player.setAudioAttributes(AudioAttributes.DEFAULT, true)
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) = updateStatus()
            override fun onIsPlayingChanged(isPlaying: Boolean) = updateStatus()
            override fun onRenderedFirstFrame() {
                android.util.Log.i("EdelsSport", "First live frame: ${channel.name}")
            }
            override fun onPlayerError(error: PlaybackException) {
                android.util.Log.w("EdelsSport", "Live playback: ${channel.name}", error)
                val code = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
                accessDenied = code == 403 || code == 451
                failed = true
                updateStatus()
                retry.requestFocus()
            }
        })
        requestFocus()
        start()
    }

    private fun start() {
        failed = false
        accessDenied = false
        retry.visibility = GONE
        requestFocus()
        val upstream = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(false)
        val filtered = ResolvingDataSource.Factory(upstream) { data ->
            val uri = data.uri
            if (uri.scheme != "https" || uri.host !in channel.allowedHosts ||
                filters.blockedUrl(uri.toString(), channel.stream, Type.MEDIA)
            ) throw IOException("Media source rejected by network policy")
            data
        }
        player.setMediaSource(HlsMediaSource.Factory(filtered).createMediaSource(MediaItem.fromUri(channel.stream)))
        player.prepare()
        player.play()
        updateStatus()
    }

    private fun updateStatus() {
        removeCallbacks(hideInfo)
        keepScreenOn = player.isPlaying || player.playWhenReady && !failed
        info.visibility = VISIBLE
        retry.visibility = if (failed) VISIBLE else GONE
        status.text = when {
            accessDenied -> "Zugriff vom Sender abgelehnt."
            failed -> "Sender derzeit nicht verfügbar."
            player.playbackState != Player.STATE_READY -> "Live-Stream wird geladen …"
            player.isPlaying -> "LIVE  ·  OK pausiert"
            else -> "Pausiert  ·  OK spielt weiter"
        }
        if (player.isPlaying) postDelayed(hideInfo, 3_000)
    }

    fun handle(key: KeyEvent): Boolean {
        if (failed) return false
        if (key.keyCode !in setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE)) return false
        if (key.action == KeyEvent.ACTION_UP && !key.isCanceled) {
            when (key.keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY -> player.play()
                KeyEvent.KEYCODE_MEDIA_PAUSE -> player.pause()
                else -> if (player.playWhenReady) player.pause() else player.play()
            }
        }
        return true
    }

    fun pauseWhenHidden() {
        resumePlaying = player.playWhenReady
        player.pause()
    }

    fun resumeIfPlaying() {
        if (resumePlaying) player.play()
        resumePlaying = false
    }

    fun release() {
        removeCallbacks(hideInfo)
        video.player = null
        player.release()
        keepScreenOn = false
    }

    private companion object {
        const val backgroundColor = 0xff101619.toInt()
    }
}
