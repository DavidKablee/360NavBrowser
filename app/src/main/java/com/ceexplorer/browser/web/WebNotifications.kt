package com.ceexplorer.browser.web

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ceexplorer.browser.MainActivity

/**
 * Notifications raised by pages through the Notification API shim. They only work while the page is loaded in a tab:
 * WebView has no push service, so a closed site can't wake the app.
 */
object WebNotifications {
    private const val CHANNEL_ID = "web_notifications"
    const val EXTRA_FOCUS_ORIGIN = "focus_origin"

    fun hasOsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** "https://example.com" for any URL-ish origin string, so stored decisions compare reliably. */
    fun normaliseOrigin(origin: String): String = origin.trimEnd('/')

    fun post(context: Context, origin: String, title: String, body: String, tag: String) {
        if (!hasOsPermission(context)) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Website notifications", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            context, origin.hashCode(),
            Intent(context, MainActivity::class.java).putExtra(EXTRA_FOCUS_ORIGIN, origin)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val host = origin.removePrefix("https://").removePrefix("http://")
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setSubText(host)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(if (tag.isNotEmpty()) (origin + tag).hashCode() else System.nanoTime().toInt(), n)
        }
    }
}
