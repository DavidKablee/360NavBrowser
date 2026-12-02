package com.ceexplorer.browser.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = BluePrimaryDark,
    onPrimary = OnBluePrimaryDark,
    primaryContainer = BluePrimaryContainerDark,
    onPrimaryContainer = OnBluePrimaryContainerDark,
    secondary = MutedDark,
    onSecondary = OnMutedDark,
    secondaryContainer = MutedDark,
    onSecondaryContainer = OnMutedDark,
    tertiary = BluePrimaryDark,
    onTertiary = OnBluePrimaryDark,
    tertiaryContainer = BluePrimaryContainerDark,
    onTertiaryContainer = OnBluePrimaryContainerDark,
    background = DarkBackground,
    surface = DarkSurface,
    onBackground = OnDarkSurface,
    onSurface = OnDarkSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = OnDarkSurfaceVariant,
    outline = DarkOutline,
    error = ErrorRedDark,
    onError = OnErrorRedDark
)

private val LightColorScheme = lightColorScheme(
    primary = BluePrimary,
    onPrimary = OnBluePrimary,
    primaryContainer = BluePrimaryContainer,
    onPrimaryContainer = OnBluePrimaryContainer,
    inversePrimary = LightInversePrimary,
    secondary = Color(0xFF4F5D95),
    onSecondary = Color.White,
    secondaryContainer = Muted,
    onSecondaryContainer = OnMuted,
    tertiary = LightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = OnLightTertiaryContainer,
    background = LightBackground,
    onBackground = OnLightSurface,
    surface = LightSurface,
    onSurface = OnLightSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = OnLightSurfaceVariant,
    surfaceTint = BluePrimary,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    error = ErrorRed,
    onError = OnErrorRed,
    errorContainer = LightErrorContainer,
    onErrorContainer = OnLightErrorContainer,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    scrim = Color.Black,
    surfaceBright = LightSurface,
    surfaceDim = LightSurfaceDim,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest
)

@Composable
fun _360NavBrowserTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Keep the custom brand palette by default rather than letting Material You's
    // wallpaper-derived colors (Android 12+) override it — a browser's chrome should
    // look like 360Nav Browser on every device, not blend into the OS theme.
    dynamicColor: Boolean = false,
    colorTheme: com.ceexplorer.browser.data.ColorTheme = com.ceexplorer.browser.data.ColorTheme.BLUE,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> colorTheme.apply(DarkColorScheme, dark = true)
        else -> colorTheme.apply(LightColorScheme, dark = false)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes
    ) {
        // Screens without recorded content still get liquid glass (specular rim, depth, soft shadow) over their flat background.
        val flatBackdrop = com.kyant.backdrop.backdrops.rememberCanvasBackdrop { drawRect(colorScheme.background) }
        androidx.compose.runtime.CompositionLocalProvider(
            com.ceexplorer.browser.ui.components.LocalBackdrop provides flatBackdrop,
            content = content
        )
    }
}
