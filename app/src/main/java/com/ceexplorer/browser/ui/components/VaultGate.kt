package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.ceexplorer.browser.security.requestBiometricAuth
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide

/** Gates sensitive vault content (passwords, cards, addresses, IDs) behind a biometric prompt. */
@Composable
fun VaultGate(title: String, content: @Composable () -> Unit) {
    val context = LocalContext.current
    var unlocked by remember { mutableStateOf(false) }

    fun attemptUnlock() {
        val activity = context as? FragmentActivity
        if (activity != null) {
            requestBiometricAuth(
                activity = activity,
                title = title,
                onSuccess = { unlocked = true },
                onFailure = { unlocked = false }
            )
        } else {
            unlocked = true
        }
    }

    LaunchedEffect(Unit) { attemptUnlock() }

    if (unlocked) {
        content()
    } else {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Lucide.Lock, contentDescription = null, modifier = Modifier.padding(bottom = 16.dp))
                Text("Unlock to view", style = MaterialTheme.typography.titleMedium)
                Button(onClick = ::attemptUnlock, modifier = Modifier.padding(top = 16.dp)) {
                    Text("Unlock")
                }
            }
        }
    }
}
