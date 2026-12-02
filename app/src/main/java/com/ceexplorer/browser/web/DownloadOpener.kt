package com.ceexplorer.browser.web

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.webkit.MimeTypeMap
import android.widget.Toast
import com.ceexplorer.browser.data.DownloadEntry

/** Opens a finished download in whichever app can handle it, with clear feedback when it can't. */
object DownloadOpener {
    const val APK_MIME = "application/vnd.android.package-archive"

    /** The real type of a file: servers often label everything application/octet-stream, so trust the extension first. */
    fun resolveMime(entry: DownloadEntry): String {
        val ext = entry.fileName.substringAfterLast('.', "").lowercase()
        val byExt = if (ext.isNotEmpty()) MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) else null
        val declared = entry.mimeType.substringBefore(';').trim().lowercase()
        val generic = declared.isEmpty() || declared == "application/octet-stream" || declared == "binary/octet-stream"
        return when {
            ext == "apk" -> APK_MIME
            generic -> byExt ?: "*/*"
            else -> declared
        }
    }

    fun open(context: Context, entry: DownloadEntry) {
        val uri = DownloadEngine.openableUri(context, entry)
        if (uri == null) {
            toast(context, "This file is no longer available")
            return
        }
        val mime = resolveMime(entry)
        if (mime == APK_MIME) installApk(context, uri)
        else view(context, uri, mime)
    }

    private fun installApk(context: Context, uri: Uri) {
        // Android 8+: the user must allow this app to install packages, once, in system settings.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            toast(context, "Allow 360 Nav Browser to install apps, then tap Open again")
            val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(settings)
            } catch (e: ActivityNotFoundException) {
                toast(context, "Enable \"Install unknown apps\" for this browser in system settings")
            }
            return
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            toast(context, "No installer available on this device")
        } catch (e: SecurityException) {
            toast(context, "Couldn't start the installer")
        }
    }

    private fun view(context: Context, uri: Uri, mime: String) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // Nothing claims this type: offer every app that can take a generic file instead.
            val any = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                context.startActivity(Intent.createChooser(any, "Open with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e2: ActivityNotFoundException) {
                toast(context, "No app can open this type of file")
            }
        } catch (e: SecurityException) {
            toast(context, "Couldn't open this file")
        }
    }

    private fun toast(context: Context, msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
}
