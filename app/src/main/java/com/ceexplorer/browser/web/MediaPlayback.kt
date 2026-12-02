package com.ceexplorer.browser.web

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ceexplorer.browser.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** What the page's active <audio>/<video> element is doing, as last reported by the injected media hook. */
data class MediaInfo(
    val playing: Boolean,
    val title: String,
    val artist: String,
    val artUrl: String,
    val isVideo: Boolean,
    val durationSec: Double,
    val positionSec: Double,
    val host: String,
    val reportedAt: Long = System.currentTimeMillis()
)

/** Bridge between the page (which reports state) and the notification/lock-screen session (which sends commands back). */
object MediaHub {
    private val _state = MutableStateFlow<MediaInfo?>(null)
    val state: StateFlow<MediaInfo?> = _state.asStateFlow()

    /** Set by the WebView container; runs a command ("toggle", "play", "pause", "seek", "seekto", "stop") in the page. */
    @Volatile
    var commandSink: ((String, Double) -> Unit)? = null

    fun report(context: Context, info: MediaInfo, backgroundPlayback: Boolean) {
        _state.value = info
        if (backgroundPlayback && info.playing) MediaPlaybackService.start(context)
    }

    fun clear() { _state.value = null }

    fun command(name: String, arg: Double = 0.0) {
        commandSink?.invoke(name, arg)
    }
}

/**
 * Foreground media service: shows playback controls in the notification shade and on the lock screen, and keeps the
 * process alive so audio continues when the app is in the background.
 */
class MediaPlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var session: MediaSession? = null
    private var observer: Job? = null
    private var artFor: String = ""
    private var art: Bitmap? = null
    private var foreground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        session = MediaSession(this, "360 Nav").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { MediaHub.command("play") }
                override fun onPause() { MediaHub.command("pause") }
                override fun onStop() { MediaHub.command("stop") }
                override fun onFastForward() { MediaHub.command("seek", 10.0) }
                override fun onRewind() { MediaHub.command("seek", -10.0) }
                override fun onSeekTo(pos: Long) { MediaHub.command("seekto", pos / 1000.0) }
            })
            isActive = true
        }
        observer = scope.launch { MediaHub.state.collect { render(it) } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> MediaHub.command("toggle")
            ACTION_REWIND -> MediaHub.command("seek", -10.0)
            ACTION_FORWARD -> MediaHub.command("seek", 10.0)
            ACTION_STOP -> { MediaHub.command("stop"); MediaHub.clear(); stopSelf(); return START_NOT_STICKY }
        }
        // startForegroundService() requires a startForeground() call promptly, even before state arrives.
        if (!foreground) {
            promote(buildNotification(MediaHub.state.value))
        }
        return START_NOT_STICKY
    }

    private fun promote(n: Notification) {
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        runCatching { ServiceCompat.startForeground(this, NOTIFICATION_ID, n, type) }
        foreground = true
    }

    private fun render(info: MediaInfo?) {
        if (info == null) { stopSelf(); return }
        session?.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, info.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, info.artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, (info.durationSec * 1000).toLong())
                .apply { art?.let { putBitmap(MediaMetadata.METADATA_KEY_ART, it) } }
                .build()
        )
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_FAST_FORWARD or PlaybackState.ACTION_REWIND or PlaybackState.ACTION_SEEK_TO or PlaybackState.ACTION_STOP
                )
                .setState(
                    if (info.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    (info.positionSec * 1000).toLong(), if (info.playing) 1f else 0f
                )
                .build()
        )
        val n = buildNotification(info)
        if (!foreground) promote(n) else getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, n)
        if (!info.playing && foreground) {
            // Paused: keep the controls but let the system reclaim us if it needs to.
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            foreground = false
        }
        if (info.artUrl.isNotBlank() && info.artUrl != artFor) {
            artFor = info.artUrl
            scope.launch {
                art = withContext(Dispatchers.IO) { fetchArt(info.artUrl) }
                if (art != null) render(MediaHub.state.value)
            }
        }
    }

    private fun fetchArt(url: String): Bitmap? = runCatching {
        if (!url.startsWith("http")) return null
        val c = ProxyManager.open(URL(url))
        c.connectTimeout = 6000; c.readTimeout = 6000
        c.inputStream.use { BitmapFactory.decodeStream(it)?.let { b -> Bitmap.createScaledBitmap(b, 256, (256f * b.height / b.width).toInt().coerceAtLeast(1), true) } }
    }.getOrNull()

    private fun action(name: String, label: String, icon: Int): Notification.Action {
        val pi = PendingIntent.getService(
            this, name.hashCode(), Intent(this, MediaPlaybackService::class.java).setAction(name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Action.Builder(Icon.createWithResource(this, icon), label, pi).build()
    }

    private fun buildNotification(info: MediaInfo?): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val playing = info?.playing == true
        val b = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(info?.title?.ifBlank { "Playing" } ?: "Playing")
            .setContentText(info?.artist.orEmpty())
            .setContentIntent(open)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setOngoing(playing)
            .addAction(action(ACTION_REWIND, "Back 10 seconds", android.R.drawable.ic_media_rew))
            .addAction(
                action(
                    ACTION_TOGGLE, if (playing) "Pause" else "Play",
                    if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
                )
            )
            .addAction(action(ACTION_FORWARD, "Forward 10 seconds", android.R.drawable.ic_media_ff))
            .addAction(action(ACTION_STOP, "Stop", android.R.drawable.ic_menu_close_clear_cancel))
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(session?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        art?.let { b.setLargeIcon(it) }
        return b.build()
    }

    override fun onDestroy() {
        observer?.cancel()
        session?.run { isActive = false; release() }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "media_playback"
        private const val NOTIFICATION_ID = 4101
        const val ACTION_TOGGLE = "com.ceexplorer.browser.MEDIA_TOGGLE"
        const val ACTION_REWIND = "com.ceexplorer.browser.MEDIA_REWIND"
        const val ACTION_FORWARD = "com.ceexplorer.browser.MEDIA_FORWARD"
        const val ACTION_STOP = "com.ceexplorer.browser.MEDIA_STOP"

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Media playback", NotificationManager.IMPORTANCE_LOW))
            }
        }

        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, MediaPlaybackService::class.java)) }
        }
    }
}
