package com.ceexplorer.browser.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ceexplorer.browser.APP_USER_AGENT
import com.ceexplorer.browser.BuildConfig
import com.ceexplorer.browser.MainActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.RemoteMessage
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.Executors

/**
 * Announcements the 360Nav team broadcasts to everyone who has the app.
 *
 * The app holds no push credentials. It only tells our own gateway (`BuildConfig.PUSH_URL`) its
 * Firebase token under a random install id, and the gateway registers it with the push provider.
 * Nothing here identifies the person: the install id is random and is never tied to an account.
 *
 * Everything quietly does nothing until a gateway address is configured and `google-services.json`
 * is present, so builds without them behave exactly as before.
 */
object Announcements {
    const val CHANNEL_ID = "announcements"
    private const val PREFS = "announcements"
    private const val KEY_INSTALL_ID = "install_id"
    private const val KEY_TOKEN = "registered_token"
    private const val KEY_REGISTERED_AT = "registered_at"
    private const val KEY_ASKED = "asked_permission"
    private const val RE_REGISTER_MS = 3L * 24 * 60 * 60 * 1000
    private const val EXTRA_ID = "lwn_id"
    private const val EXTRA_SIG = "lwn_sig"
    private const val EXTRA_API = "lwn_api"

    private val io = Executors.newSingleThreadExecutor()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun firebaseReady(context: Context): Boolean =
        runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    private fun gatewayReady(context: Context): Boolean = BuildConfig.PUSH_URL.startsWith("https://") && firebaseReady(context)

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Announcements", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "News and updates from 360Nav Browser"
            })
        }
    }

    fun hasOsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** True only the first time, so the system permission prompt is asked once by us, not on every launch. */
    fun shouldAskPermission(context: Context): Boolean {
        if (!gatewayReady(context) || hasOsPermission(context)) return false
        val p = prefs(context)
        if (p.getBoolean(KEY_ASKED, false)) return false
        p.edit().putBoolean(KEY_ASKED, true).apply()
        return true
    }

    private fun installId(context: Context): String {
        val p = prefs(context)
        return p.getString(KEY_INSTALL_ID, null) ?: UUID.randomUUID().toString().also { p.edit().putString(KEY_INSTALL_ID, it).apply() }
    }

    /** Registers this install for announcements. Safe to call as often as you like. */
    fun register(context: Context) {
        val app = context.applicationContext
        if (!gatewayReady(app)) return
        ensureChannel(app)
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token -> registerToken(app, token) }
        }
    }

    /** Called with a fresh token from Firebase, which happens on first run and whenever Firebase rotates it. */
    fun registerToken(context: Context, token: String) {
        val app = context.applicationContext
        if (!gatewayReady(app) || token.isBlank()) return
        val p = prefs(app)
        val unchanged = p.getString(KEY_TOKEN, null) == token &&
            System.currentTimeMillis() - p.getLong(KEY_REGISTERED_AT, 0L) < RE_REGISTER_MS
        if (unchanged) return
        val id = installId(app)
        io.execute {
            val ok = runCatching {
                val conn = URL(BuildConfig.PUSH_URL + "/push/subscribe").openConnection() as HttpURLConnection
                try {
                    conn.requestMethod = "POST"
                    conn.connectTimeout = 10_000
                    conn.readTimeout = 10_000
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.setRequestProperty("User-Agent", APP_USER_AGENT)
                    if (BuildConfig.PUSH_KEY.isNotEmpty()) conn.setRequestProperty("X-App-Key", BuildConfig.PUSH_KEY)
                    val body = JSONObject().put("installId", id).put("fcmToken", token).toString()
                    conn.outputStream.use { it.write(body.toByteArray()) }
                    conn.responseCode in 200..299
                } finally {
                    conn.disconnect()
                }
            }.getOrDefault(false)
            // Only remember a registration that really happened, so a failure is retried next launch.
            if (ok) p.edit().putString(KEY_TOKEN, token).putLong(KEY_REGISTERED_AT, System.currentTimeMillis()).apply()
        }
    }

    /** A link the announcement wants opened, but only ever a web address. */
    private fun webLink(value: String?): String? =
        value?.trim()?.takeIf { it.startsWith("https://") || it.startsWith("http://") }

    /** Shows a message that reached us while the app is open. Messages that arrive while it is closed are drawn by Android itself. */
    fun show(context: Context, message: RemoteMessage) {
        val data = message.data
        report(data[EXTRA_API], data[EXTRA_ID], data[EXTRA_SIG], "delivered")
        if (!hasOsPermission(context)) return
        val title = message.notification?.title ?: data["title"] ?: return
        val body = message.notification?.body ?: data["body"].orEmpty()
        val link = webLink(data["url"]) ?: webLink(data["route"])
        ensureChannel(context)

        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        if (link != null) open.putExtra("url", link)
        data[EXTRA_ID]?.let { open.putExtra(EXTRA_ID, it) }
        data[EXTRA_SIG]?.let { open.putExtra(EXTRA_SIG, it) }
        data[EXTRA_API]?.let { open.putExtra(EXTRA_API, it) }
        val key = (data[EXTRA_ID] ?: System.nanoTime().toString()).hashCode()
        val pending = PendingIntent.getActivity(context, key, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(key, n) }
    }

    /**
     * Called for every intent the browser is started with. If it came from tapping an announcement this reports the
     * tap and returns the address to open (if any), then strips the extras so the same tap is never handled twice.
     */
    fun consumeTap(intent: Intent): String? {
        val id = intent.getStringExtra(EXTRA_ID)
        val link = webLink(intent.getStringExtra("url")) ?: webLink(intent.getStringExtra("route"))
        if (id == null && link == null) return null
        report(intent.getStringExtra(EXTRA_API), id, intent.getStringExtra(EXTRA_SIG), "clicked")
        listOf(EXTRA_ID, EXTRA_SIG, EXTRA_API, "url", "route").forEach { intent.removeExtra(it) }
        return link
    }

    /** Tells the push provider a notification arrived or was tapped. The signature is the proof, so there is no key. */
    private fun report(api: String?, id: String?, sig: String?, event: String) {
        if (api == null || id == null || sig == null) return
        val base = runCatching { Uri.parse(api) }.getOrNull() ?: return
        // The address comes from the message, so only ever talk to the provider over https.
        if (base.scheme != "https" || base.host?.endsWith(".lwnotifications.com") != true) return
        io.execute {
            runCatching {
                val conn = URL("https://${base.host}/public/v1/track/$event").openConnection() as HttpURLConnection
                try {
                    conn.requestMethod = "POST"
                    conn.connectTimeout = 8_000
                    conn.readTimeout = 8_000
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.outputStream.use { it.write(JSONObject().put("id", id).put("sig", sig).toString().toByteArray()) }
                    conn.responseCode
                } finally {
                    conn.disconnect()
                }
            }
        }
    }
}
