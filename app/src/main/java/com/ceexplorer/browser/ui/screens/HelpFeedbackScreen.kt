package com.ceexplorer.browser.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.ceexplorer.browser.ui.components.ChromeTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.ui.components.SettingsIcon
import com.ceexplorer.browser.ui.components.SettingsRowColor
import com.ceexplorer.browser.ui.components.SettingsSection
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.CircleQuestionMark
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Mail
import com.composables.icons.lucide.MessageSquareText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpFeedbackScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }

    fun sendFeedback() {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_SUBJECT, "360Nav Browser feedback (v$versionName)")
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Send feedback"))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No email app found", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            ChromeTopAppBar(
                title = { Text("Help & feedback") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Lucide.ArrowLeft, contentDescription = "Back") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSection(title = "Get help") {
                ListItem(
                    headlineContent = { Text("Tips for using 360Nav Browser") },
                    supportingContent = { Text("Long-press the back/forward edges to go back or forward, swipe up on the toolbar for quick actions, and use the overflow menu for find-in-page, translate and more") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor)
                )
            }
            SettingsSection(title = "Feedback") {
                ListItem(
                    headlineContent = { Text("Send feedback") },
                    supportingContent = { Text("Report a bug or suggest an improvement by email") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor),
                    modifier = Modifier.clickable { sendFeedback() }
                )
                ListItem(
                    headlineContent = { Text("360Nav Browser") },
                    supportingContent = { Text("Version $versionName") },
                    colors = ListItemDefaults.colors(containerColor = SettingsRowColor)
                )
            }
        }
    }
}
