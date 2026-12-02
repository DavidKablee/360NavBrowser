package com.ceexplorer.browser.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.ceexplorer.browser.data.ColorTheme

/** The hues that make one colour theme: used to re-tint the shared light/dark scheme. */
private class Palette(
    // Light
    val primary: Color, val container: Color, val onContainer: Color,
    val background: Color, val surfaceVariant: Color, val outlineVariant: Color,
    val muted: Color, val onMuted: Color, val inversePrimary: Color,
    // Dark
    val darkPrimary: Color, val darkOnPrimary: Color, val darkContainer: Color, val darkOnContainer: Color
)

private fun c(v: Long) = Color(v)

private val palettes = mapOf(
    ColorTheme.TEAL to Palette(
        c(0xFF0E8C86), c(0xFFD0F2EF), c(0xFF03403C), c(0xFFF2F8F8), c(0xFFE4EEEE), c(0xFFD6E3E3), c(0xFFDAEBEA), c(0xFF0F3533), c(0xFF7FD6CF),
        c(0xFF5FD3CB), c(0xFF00302D), c(0xFF0A4F4B), c(0xFFC8F3F0)
    ),
    ColorTheme.GREEN to Palette(
        c(0xFF2E7D4F), c(0xFFD6F0DE), c(0xFF0A3A1E), c(0xFFF3F8F4), c(0xFFE5EEE7), c(0xFFD8E4DB), c(0xFFDDEBE1), c(0xFF123522), c(0xFF8FD8A9),
        c(0xFF7ED69C), c(0xFF0A3A1E), c(0xFF1D5A36), c(0xFFD3F1DD)
    ),
    ColorTheme.VIOLET to Palette(
        c(0xFF7B45D9), c(0xFFE9DDFF), c(0xFF2E0F6B), c(0xFFF7F4FC), c(0xFFEDE8F6), c(0xFFE2DCEE), c(0xFFE6DFF5), c(0xFF261A4A), c(0xFFCDB4FF),
        c(0xFFC9A9FF), c(0xFF3A1A7A), c(0xFF54309C), c(0xFFEBDDFF)
    ),
    ColorTheme.ROSE to Palette(
        c(0xFFD1356F), c(0xFFFFDCE7), c(0xFF5C0C2B), c(0xFFFCF4F7), c(0xFFF6E8EE), c(0xFFEEDCE4), c(0xFFF8E0E9), c(0xFF4A1630), c(0xFFFFA8C6),
        c(0xFFFF8FB5), c(0xFF5C0C2B), c(0xFF8A1D48), c(0xFFFFDCE7)
    ),
    ColorTheme.ORANGE to Palette(
        c(0xFFD9650F), c(0xFFFFE2CC), c(0xFF5A2600), c(0xFFFCF7F2), c(0xFFF5ECE3), c(0xFFEBDFD2), c(0xFFF8E6D6), c(0xFF4A2A10), c(0xFFFFB680),
        c(0xFFFFA25C), c(0xFF4A2000), c(0xFF7A3A0A), c(0xFFFFE2CC)
    ),
    ColorTheme.GRAPHITE to Palette(
        c(0xFF3D4660), c(0xFFDDE1EE), c(0xFF161C30), c(0xFFF5F6F8), c(0xFFE9EBF0), c(0xFFDEE1E8), c(0xFFE3E6EE), c(0xFF1E2433), c(0xFFB8C0D8),
        c(0xFFB8C0D8), c(0xFF1E2433), c(0xFF3A4259), c(0xFFE0E4F2)
    )
)

/** The swatch shown in the picker: the theme's own primary in the current light/dark mode. */
fun ColorTheme.swatch(dark: Boolean): Color {
    val p = palettes[this] ?: return if (dark) BluePrimaryDark else BluePrimary
    return if (dark) p.darkPrimary else p.primary
}

/** Light-mode page tint the picker previews behind the swatch. */
fun ColorTheme.previewBackground(dark: Boolean): Color {
    val p = palettes[this] ?: return if (dark) DarkBackground else LightBackground
    return if (dark) DarkBackground else p.background
}

/** Re-tints [base] with this theme's hues. The default theme is returned unchanged. */
internal fun ColorTheme.apply(base: ColorScheme, dark: Boolean): ColorScheme {
    val p = palettes[this] ?: return base
    return if (dark) {
        base.copy(
            primary = p.darkPrimary, onPrimary = p.darkOnPrimary,
            primaryContainer = p.darkContainer, onPrimaryContainer = p.darkOnContainer,
            tertiary = p.darkPrimary, onTertiary = p.darkOnPrimary,
            tertiaryContainer = p.darkContainer, onTertiaryContainer = p.darkOnContainer
        )
    } else {
        base.copy(
            primary = p.primary, onPrimary = Color.White,
            primaryContainer = p.container, onPrimaryContainer = p.onContainer,
            inversePrimary = p.inversePrimary,
            secondary = p.primary, secondaryContainer = p.muted, onSecondaryContainer = p.onMuted,
            background = p.background, surfaceVariant = p.surfaceVariant, outlineVariant = p.outlineVariant,
            surfaceTint = p.primary
        )
    }
}
