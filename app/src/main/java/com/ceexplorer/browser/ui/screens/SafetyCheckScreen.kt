package com.ceexplorer.browser.ui.screens

import com.ceexplorer.browser.ui.components.glass
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ceexplorer.browser.viewmodel.BrowserViewModel
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.TriangleAlert

private data class SafetyResult(val title: String, val detail: String, val ok: Boolean)

/** Runs real checks against this app's own data and settings — no remote scanning. */
@Composable
fun SafetyCheckScreen(viewModel: BrowserViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val passwords by viewModel.passwords.collectAsStateWithLifecycle()
    val permissions by viewModel.sitePermissions.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var runId by remember { mutableStateOf(0) }

    val results = remember(passwords, permissions, settings, runId) {
        val reused = passwords.groupBy { it.password }.filter { it.value.size > 1 }.values.sumOf { it.size }
        val weak = passwords.count { it.password.length < 8 }
        val allowed = permissions.count { it.granted }
        val isDefault = runCatching {
            val info = context.packageManager.resolveActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
                PackageManager.MATCH_DEFAULT_ONLY
            )
            info?.activityInfo?.packageName == context.packageName
        }.getOrDefault(false)
        listOf(
            SafetyResult(
                "Passwords",
                when {
                    passwords.isEmpty() -> "No saved passwords"
                    reused == 0 && weak == 0 -> "No reused or weak passwords found"
                    else -> "$reused reused, $weak weak (under 8 characters)"
                },
                reused == 0 && weak == 0
            ),
            SafetyResult(
                "Site permissions",
                if (allowed == 0) "No sites are allowed to use camera, microphone or location" else "$allowed site permissions are allowed",
                allowed == 0
            ),
            SafetyResult(
                "App lock",
                if (settings.biometricLockApp) "Biometric lock is on" else "Biometric lock is off",
                settings.biometricLockApp
            ),
            SafetyResult(
                "Default browser",
                if (isDefault) "360Nav Browser is your default browser" else "360Nav Browser isn't your default browser",
                isDefault
            ),
            SafetyResult(
                "Ad blocking",
                if (settings.adBlockEnabled) "Ad blocking is on" else "Ad blocking is off",
                settings.adBlockEnabled
            )
        )
    }
    val issues = results.count { !it.ok }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(modifier = Modifier.padding(start = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                Text("Safety check", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 8.dp))
            }
            Text(
                if (issues == 0) "Everything looks good" else "$issues ${if (issues == 1) "item needs" else "items need"} attention",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
            )
            Column(modifier = Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                results.forEach { r ->
                    Surface(shape = RoundedCornerShape(20.dp), color = androidx.compose.ui.graphics.Color.Transparent, modifier = Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp))) {
                        Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (r.ok) Lucide.Check else Lucide.TriangleAlert,
                                contentDescription = if (r.ok) "OK" else "Needs attention",
                                tint = if (r.ok) com.ceexplorer.browser.ui.theme.successColor() else MaterialTheme.colorScheme.error
                            )
                            Column(modifier = Modifier.padding(start = 20.dp)) {
                                Text(r.title, style = MaterialTheme.typography.titleMedium)
                                Text(r.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Button(onClick = { runId++ }, modifier = Modifier.padding(24.dp)) { Text("Check now") }
        }
    }
}
