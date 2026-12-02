package com.ceexplorer.browser.web

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ceexplorer.browser.MainActivity
import com.ceexplorer.browser.data.DownloadEntry
import com.ceexplorer.browser.data.DownloadStatus
import com.ceexplorer.browser.data.formatBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/** Foreground service that keeps the process alive and shows progress while [DownloadEngine] has transfers running. */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        DownloadEngine.init(this)
        DownloadEngine.ensureChannel(this)
        if (intent?.action == ACTION_PAUSE_ALL) DownloadEngine.pauseAll()

        val running = DownloadEngine.entries.value.filter { it.status == DownloadStatus.RUNNING }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(running), type)

        scope.coroutineContext[kotlinx.coroutines.Job]?.children?.forEach { it.cancel() }
        DownloadEngine.entries.onEach { all ->
            val active = all.filter { it.status == DownloadStatus.RUNNING }
            if (active.isEmpty()) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            } else {
                (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                    .notify(NOTIFICATION_ID, buildNotification(active))
            }
        }.launchIn(scope)
        return START_NOT_STICKY
    }

    private fun buildNotification(active: List<DownloadEntry>): android.app.Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pause = PendingIntent.getService(
            this, 1, Intent(this, DownloadService::class.java).setAction(ACTION_PAUSE_ALL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val done = active.sumOf { it.downloadedBytes }
        val total = active.sumOf { it.totalBytes.coerceAtLeast(0) }
        val known = active.isNotEmpty() && active.all { it.totalBytes > 0 }
        val title = if (active.size == 1) active.first().fileName else "${active.size} downloads"
        return NotificationCompat.Builder(this, DownloadEngine.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(if (known) "${formatBytes(done)} of ${formatBytes(total)}" else "Downloading…")
            .setProgress(if (known) 100 else 0, if (known) (done * 100 / total).toInt() else 0, !known)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, "Pause", pause)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 4101
        private const val ACTION_PAUSE_ALL = "com.ceexplorer.browser.PAUSE_ALL_DOWNLOADS"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java))
        }
    }
}
