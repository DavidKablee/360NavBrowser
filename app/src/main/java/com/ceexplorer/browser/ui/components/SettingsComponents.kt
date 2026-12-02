package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import com.ceexplorer.browser.ui.theme.Accent

/** A rounded-square icon chip: soft vertical gradient in the [accent] hue behind a white glyph. */
@Composable
fun AccentIcon(icon: ImageVector, accent: Accent, size: Dp = 36.dp, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(Brush.verticalGradient(listOf(accent.top, accent.bottom)))
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.56f))
    }
}

/** Leading icon for a settings row; picks a stable accent from the icon's name unless one is given. */
@Composable
fun SettingsIcon(icon: ImageVector, accent: Accent = Accent.forKey(icon.name)) {
    AccentIcon(icon, accent)
}

/** Small section heading shown above a card of settings. */
@Composable
fun SettingsHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = modifier.padding(start = 24.dp, bottom = 8.dp)
    )
}

@Composable
fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column {
        SettingsHeader(title)
        val shape = RoundedCornerShape(24.dp)
        Surface(
            shape = shape,
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth().glass(shape).clip(shape)
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                content()
            }
        }
    }
}

/** Flat Chrome-style top bar: background-coloured, headline-sized title. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChromeTopAppBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            ProvideTextStyle(MaterialTheme.typography.headlineSmall) { title() }
        },
        navigationIcon = navigationIcon,
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.background
        )
    )
}

/** Shared transparent-background ListItem container color, so rows blend into [SettingsSection]'s surface. */
val SettingsRowColor = Color.Transparent
