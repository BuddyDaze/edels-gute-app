package app.edelssport.preview.cast

import android.content.Context
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.appcompat.view.ContextThemeWrapper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.mediarouter.app.MediaRouteChooserDialog
import androidx.mediarouter.app.MediaRouteControllerDialog
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.HlsSegmentFormat
import com.google.android.gms.cast.HlsVideoSegmentFormat
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.CastState
import com.google.android.gms.cast.framework.CastStateListener
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.SessionProvider

/**
 * Google Cast for the Wiedergabe page on phones and tablets. While the page is open it looks for Chromecasts and Google
 * TVs in the network, [choose] opens the system's device dialog, and [play] hands a direct HLS stream to Google's Default
 * Media Receiver, which loads it from the station itself. The stations' web players can't be cast: they publish no stream
 * address (docs/SENDEN-AIRPLAY-CAST.md). Without Google Play services (Fire TV, Huawei, emulators without Google APIs)
 * nothing is found, [available] stays false and the page shows no button.
 */
internal class CastSender(private val activity: ComponentActivity) {
    /** True while a receiver is in reach: Google's guidelines show the Cast button only then. */
    var available by mutableStateOf(false)
        private set

    /** The receiver's name while a session is connected, else null. */
    var device by mutableStateOf<String?>(null)
        private set

    /** Gets the receiver's name once a session is up (started or resumed) and null once it has ended. */
    var onSession: (String?) -> Unit = {}

    private var context: CastContext? = null
    private var wantDiscovery = false
    private var discovering = false
    private var released = false
    private val router by lazy { MediaRouter.getInstance(activity) }
    private val discovery = object : MediaRouter.Callback() {}
    private val states = CastStateListener { state -> available = state != CastState.NO_DEVICES_AVAILABLE }
    private val sessions = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(session: CastSession, sessionId: String) = connected(session)
        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) = connected(session)
        override fun onSessionEnded(session: CastSession, error: Int) = disconnected()
        override fun onSessionStartFailed(session: CastSession, error: Int) = disconnected()
        override fun onSessionResumeFailed(session: CastSession, error: Int) = disconnected()
        override fun onSessionStarting(session: CastSession) {}
        override fun onSessionEnding(session: CastSession) {}
        override fun onSessionResuming(session: CastSession, sessionId: String) {}
        // A suspended session (the phone lost the network) may come back; the receiver keeps playing meanwhile.
        override fun onSessionSuspended(session: CastSession, reason: Int) {}
    }

    init {
        runCatching {
            CastContext.getSharedInstance(activity, ContextCompat.getMainExecutor(activity))
                .addOnSuccessListener(::ready)
                .addOnFailureListener { Log.i(TAG, "Google Cast ist nicht verfügbar: ${it.message}") }
        }.onFailure { Log.i(TAG, "Google Cast ist nicht verfügbar: ${it.message}") }
    }

    private fun ready(cast: CastContext) {
        if (released) return
        context = cast
        cast.addCastStateListener(states)
        states.onCastStateChanged(cast.castState)
        cast.sessionManager.addSessionManagerListener(sessions, CastSession::class.java)
        cast.sessionManager.currentCastSession?.takeIf { it.isConnected }?.let(::connected)
        if (wantDiscovery) startDiscovery()
    }

    /** Looks for receivers actively while [on] (the Wiedergabe page is open and in front). */
    fun discover(on: Boolean) {
        wantDiscovery = on
        if (on) startDiscovery() else stopDiscovery()
    }

    private fun startDiscovery() {
        val selector = context?.mergedSelector ?: return
        if (discovering || released) return
        router.addCallback(selector, discovery, MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY)
        discovering = true
    }

    private fun stopDiscovery() {
        if (!discovering) return
        router.removeCallback(discovery)
        discovering = false
    }

    /** The device dialog: the receivers in reach, or while connected the receiver's volume and "Stop casting". */
    fun choose() {
        val cast = context ?: return
        // The dialogs come from AndroidX MediaRouter and need an AppCompat theme; the activity keeps its own.
        val themed = ContextThemeWrapper(activity, androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)
        if (device != null) {
            MediaRouteControllerDialog(themed).show()
            return
        }
        val selector = cast.mergedSelector ?: return
        MediaRouteChooserDialog(themed).apply { setRouteSelector(selector) }.show()
    }

    /** Plays the live HLS stream at [url] on the connected receiver; [onFailure] when it refuses or there is none. */
    fun play(url: String, title: String, onFailure: () -> Unit) {
        val client = context?.sessionManager?.currentCastSession?.remoteMediaClient ?: return onFailure()
        val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_GENERIC).apply {
            putString(MediaMetadata.KEY_TITLE, title)
            putString(MediaMetadata.KEY_SUBTITLE, "Edels Gute App")
        }
        // ARD and ZDF deliver MPEG-TS segments; the receiver needs to know that for HLS.
        val media = MediaInfo.Builder(url)
            .setContentUrl(url)
            .setStreamType(MediaInfo.STREAM_TYPE_LIVE)
            .setContentType("application/x-mpegURL")
            .setHlsSegmentFormat(HlsSegmentFormat.TS)
            .setHlsVideoSegmentFormat(HlsVideoSegmentFormat.MPEG2_TS)
            .setMetadata(metadata)
            .build()
        client.load(MediaLoadRequestData.Builder().setMediaInfo(media).setAutoplay(true).build())
            .setResultCallback { result ->
                if (!result.status.isSuccess) {
                    Log.w(TAG, "Cast-Empfänger lehnt den Stream ab: ${result.status.statusCode}")
                    onFailure()
                }
            }
    }

    /** Ends the session and stops the receiver app (the page closed, or the broadcast can't be sent). */
    fun end() {
        context?.sessionManager?.endCurrentSession(true)
    }

    fun release() {
        if (released) return
        released = true
        stopDiscovery()
        context?.let {
            it.removeCastStateListener(states)
            it.sessionManager.removeSessionManagerListener(sessions, CastSession::class.java)
        }
        context = null
    }

    private fun connected(session: CastSession) {
        val name = session.castDevice?.friendlyName?.takeIf(String::isNotBlank) ?: "Chromecast"
        device = name
        onSession(name)
    }

    private fun disconnected() {
        if (device == null) return
        device = null
        onSession(null)
    }

    private companion object {
        const val TAG = "EdelsCast"
    }
}

/**
 * Tells the Cast framework which receiver app to start: Google's Default Media Receiver, which plays HLS without an
 * app of its own. Named in the manifest; release builds keep it through proguard-rules.pro.
 */
class CastOptionsProvider : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions = CastOptions.Builder()
        .setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID)
        .setStopReceiverApplicationWhenEndingSession(true)
        .build()

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}
