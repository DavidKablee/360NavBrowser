package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide

/** An opaque cover that asks to be unlocked, and swallows touches so nothing under it can be used. */
@Composable
fun LockScreen(
    title: String,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
    otherLabel: String? = null,
    onOther: () -> Unit = {}
) {
    // The system prompt is silently dropped if asked for before the app is back in front, so wait for that.
    val owner = LocalLifecycleOwner.current
    val unlock by rememberUpdatedState(onUnlock)
    LaunchedEffect(owner) { owner.lifecycle.withResumed { unlock() } }
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().padding(32.dp)
        ) {
            Icon(Lucide.Lock, contentDescription = null, modifier = Modifier.padding(bottom = 16.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Button(onClick = onUnlock, modifier = Modifier.padding(top = 16.dp)) { Text("Unlock") }
            if (otherLabel != null) TextButton(onClick = onOther, modifier = Modifier.padding(top = 8.dp)) { Text(otherLabel) }
        }
    }
}
