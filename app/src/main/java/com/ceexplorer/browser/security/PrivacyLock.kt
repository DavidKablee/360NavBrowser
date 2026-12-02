package com.ceexplorer.browser.security

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What is currently locked. Held in memory only, so a fresh start is always locked. */
object PrivacyLock {
    /** Set when the app is left with "Lock app with biometrics" on; cleared only by unlocking. */
    var appLocked by mutableStateOf(false)

    /** Incognito tabs have been unlocked since the app was last left. */
    var incognitoUnlocked by mutableStateOf(false)

    /** A fingerprint or screen-lock prompt (or certificate chooser) is up; it can look like leaving the app. */
    @Volatile
    var authInProgress = false
}
