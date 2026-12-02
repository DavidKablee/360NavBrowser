package com.ceexplorer.browser.security

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.ceexplorer.browser.data.BrowserRepository
import com.ceexplorer.browser.data.ThemeMode
import com.ceexplorer.browser.ui.components.LockScreen
import com.ceexplorer.browser.ui.theme._360NavBrowserTheme

/**
 * Covers the app when you come back to it. A separate screen, so that open dialogs and menus are hidden too and
 * nothing underneath is thrown away.
 */
class LockActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Back must not reveal the app.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                moveTaskToBack(true)
            }
        })
        val settings = BrowserRepository(this).loadSettings()
        setContent {
            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            _360NavBrowserTheme(darkTheme = dark, colorTheme = settings.colorTheme) {
                LockScreen(title = "360Nav Browser is locked", onUnlock = ::unlock)
            }
        }
    }

    private fun unlock() {
        requestBiometricAuth(
            activity = this,
            title = "Unlock 360Nav Browser",
            onSuccess = {
                PrivacyLock.appLocked = false
                finish()
            }
        )
    }
}
