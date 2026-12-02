package com.ceexplorer.browser.security

import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

private const val ALLOWED_AUTHENTICATORS =
    BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL

/**
 * Prompts for fingerprint/face/device PIN. If the device has no screen lock enrolled at all,
 * there's nothing to authenticate against, so we warn and let the caller proceed rather than
 * permanently locking the user out — this is a soft gate, not a hard security boundary.
 */
fun requestBiometricAuth(
    activity: FragmentActivity,
    title: String,
    onSuccess: () -> Unit,
    onFailure: () -> Unit = {}
) {
    val manager = BiometricManager.from(activity)
    if (manager.canAuthenticate(ALLOWED_AUTHENTICATORS) != BiometricManager.BIOMETRIC_SUCCESS) {
        Toast.makeText(activity, "No screen lock set up on this device — skipping lock", Toast.LENGTH_SHORT).show()
        onSuccess()
        return
    }
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                PrivacyLock.authInProgress = false
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                PrivacyLock.authInProgress = false
                onFailure()
            }
        }
    )
    val promptInfo = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
        .build()
    // After the app has been put away the prompt would never appear, nor report back.
    if (activity.supportFragmentManager.isStateSaved) return
    PrivacyLock.authInProgress = true
    prompt.authenticate(promptInfo)
}
