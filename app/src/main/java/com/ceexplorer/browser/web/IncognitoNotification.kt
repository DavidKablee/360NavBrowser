package com.ceexplorer.browser.web

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ceexplorer.browser.MainActivity

/** Ongoing notification that offers to close every incognito tab in one tap. */
object IncognitoNotification {
    private const val CHANNEL_ID = "incognito_tabs"
    private const val NOTIFICATION_ID = 7301
    const val EXTRA_CLOSE_INCOGNITO = "close_incognito_tabs"

    fun update(context: Context, count: Int) {
        val nm = NotificationManagerCompat.from(context)
        if (count <= 0) {
            nm.cancel(NOTIFICATION_ID)
            return
        }
        if (!WebNotifications.hasOsPermission(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Incognito tabs", NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_SECRET
                }
            )
        }
        val close = PendingIntent.getActivity(
            context, NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).putExtra(EXTRA_CLOSE_INCOGNITO, true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(if (count == 1) "1 incognito tab open" else "$count incognito tabs open")
            .setContentText("Tap to close all incognito tabs")
            .setContentIntent(close)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .build()
        runCatching { nm.notify(NOTIFICATION_ID, n) }
    }
}
