package com.ceexplorer.browser.web

import android.content.Context
import android.os.Build

/**
 * Switches page translation off by itself when the translation service's own toolbar shows up and can't be hidden
 * (it changed something on their side). Translation stays off until the app is updated: the switch-off is tied to the
 * installed version, so a new version tries again.
 */
object TranslateGuard {
    private const val PREFS = "translate_guard"
    private const val KEY = "disabled_for_version"

    private fun version(context: Context): Long = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }.getOrDefault(0L)

    fun isDisabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY, -1L) == version(context)

    fun disable(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY, version(context)).apply()
    }
}
