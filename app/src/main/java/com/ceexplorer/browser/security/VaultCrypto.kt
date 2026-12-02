package com.ceexplorer.browser.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Separate, encrypted-at-rest SharedPreferences file for the autofill vault
 * (passwords, payment cards, addresses, ID documents) — kept apart from the
 * plain `browser_prefs` file that holds tabs/history/settings, since this
 * data is sensitive even on-device.
 */
fun vaultPrefs(context: Context): SharedPreferences {
    val masterKey = MasterKey.Builder(context.applicationContext)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    return EncryptedSharedPreferences.create(
        context.applicationContext,
        "vault_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
}
