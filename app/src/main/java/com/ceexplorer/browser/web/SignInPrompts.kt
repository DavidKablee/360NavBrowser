package com.ceexplorer.browser.web

import android.app.Activity
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.security.KeyChain
import android.webkit.ClientCertRequest
import android.webkit.HttpAuthHandler
import android.webkit.SslErrorHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.data.filter.registrableDomain
import com.ceexplorer.browser.security.PrivacyLock

private class HttpPrompt(val handler: HttpAuthHandler, val host: String, val encrypted: Boolean)

private class CertificatePrompt(val handler: SslErrorHandler, val host: String, val reason: String, val onRefused: () -> Unit)

/**
 * The questions a site's server can ask before it shows a page, which a WebView leaves to the app: a username and
 * password box, an untrusted certificate, and a request for the user's own certificate.
 */
class SignInPrompts {
    companion object {
        /** Hosts let through despite a bad certificate. WebView remembers the choice, so the "secure" mark has to as well. */
        private val overridden = HashSet<String>()

        fun isTrusted(url: String): Boolean =
            runCatching { android.net.Uri.parse(url).host?.lowercase() }.getOrNull() !in overridden
    }

    private var http by mutableStateOf<HttpPrompt?>(null)
    private var certificate by mutableStateOf<CertificatePrompt?>(null)

    /** HTTP Basic / Digest sign-in. Only the site being visited may ask, not something embedded from elsewhere. */
    fun httpAuth(handler: HttpAuthHandler, host: String, pageHost: String, encrypted: Boolean) {
        val asking = host.substringBefore(':')
        if (pageHost.isNotEmpty() && registrableDomain(asking) != registrableDomain(pageHost)) {
            handler.cancel()
            return
        }
        http?.handler?.cancel()
        http = HttpPrompt(handler, host, encrypted)
    }

    fun certificateError(handler: SslErrorHandler, error: SslError, host: String, onRefused: () -> Unit) {
        certificate?.handler?.cancel()
        val reason = when (error.primaryError) {
            SslError.SSL_EXPIRED -> "Its certificate has expired."
            SslError.SSL_IDMISMATCH -> "Its certificate was issued for a different address."
            SslError.SSL_NOTYETVALID, SslError.SSL_DATE_INVALID -> "Its certificate's dates are wrong. Check this device's date and time."
            else -> "Its certificate isn't from an authority this device trusts."
        }
        certificate = CertificatePrompt(handler, host, reason, onRefused)
    }

    /** Shows Android's own chooser for certificates installed on this device. */
    fun clientCertificate(activity: Activity, request: ClientCertRequest) {
        val main = Handler(Looper.getMainLooper())
        PrivacyLock.authInProgress = true
        KeyChain.choosePrivateKeyAlias(activity, { alias ->
            PrivacyLock.authInProgress = false
            if (alias == null) {
                main.post { request.ignore() }
            } else {
                // Called off the main thread, which is where reading the key belongs.
                runCatching {
                    val key = KeyChain.getPrivateKey(activity.applicationContext, alias)
                    val chain = KeyChain.getCertificateChain(activity.applicationContext, alias)
                    main.post { request.proceed(key, chain) }
                }.onFailure { main.post { request.ignore() } }
            }
        }, request.keyTypes, request.principals, request.host, request.port, null)
    }

    fun cancelAll() {
        http?.handler?.cancel()
        http = null
        certificate?.handler?.cancel()
        certificate = null
    }

    @Composable
    fun Dialogs() {
        val signIn = http
        if (signIn != null) {
            var user by remember(signIn) { mutableStateOf("") }
            var password by remember(signIn) { mutableStateOf("") }
            fun cancel() {
                signIn.handler.cancel()
                http = null
            }
            AlertDialog(
                onDismissRequest = ::cancel,
                title = { Text("Sign in") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${signIn.host} asks for a username and password.")
                        if (!signIn.encrypted) {
                            Text("This connection isn't encrypted, so others on the network could read them.", color = MaterialTheme.colorScheme.error)
                        }
                        OutlinedTextField(value = user, onValueChange = { user = it }, singleLine = true, label = { Text("Username") })
                        OutlinedTextField(
                            value = password, onValueChange = { password = it }, singleLine = true, label = { Text("Password") },
                            visualTransformation = PasswordVisualTransformation()
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        signIn.handler.proceed(user, password)
                        http = null
                    }) { Text("Sign in") }
                },
                dismissButton = { TextButton(onClick = ::cancel) { Text("Cancel") } }
            )
        }
        val warning = certificate
        if (warning != null) {
            fun refuse() {
                warning.handler.cancel()
                certificate = null
                warning.onRefused()
            }
            AlertDialog(
                onDismissRequest = ::refuse,
                title = { Text("Your connection is not private") },
                text = {
                    Text("${warning.host}: ${warning.reason}\n\nSomeone could be pretending to be this site. Continue only if it is your own or one you know uses such a certificate, like a work server or router.")
                },
                confirmButton = {
                    TextButton(onClick = {
                        overridden.add(warning.host.lowercase())
                        warning.handler.proceed()
                        certificate = null
                    }) { Text("Continue anyway") }
                },
                dismissButton = { TextButton(onClick = ::refuse) { Text("Go back") } }
            )
        }
    }
}
