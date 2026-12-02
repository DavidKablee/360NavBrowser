package com.ceexplorer.browser.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Positive / "all good" colour that stays readable on the current background. */
@Composable
fun successColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() > 0.5f) LightSuccess else DarkSuccess

/**
 * A hue for an icon chip: [top] to [bottom] is a soft vertical gradient behind a white glyph. The same hues are used in
 * light and dark so each setting keeps its colour identity.
 */
class Accent(val top: Color, val bottom: Color) {
    companion object {
        val Blue = Accent(Color(0xFF5B8CFF), Color(0xFF2F5BEA))
        val Indigo = Accent(Color(0xFF8B8CFF), Color(0xFF5750E0))
        val Violet = Accent(Color(0xFFB07CFF), Color(0xFF8545E3))
        val Pink = Accent(Color(0xFFFF7CAD), Color(0xFFE03F7D))
        val Red = Accent(Color(0xFFFF7A78), Color(0xFFE5484D))
        val Orange = Accent(Color(0xFFFFB05A), Color(0xFFF07F1D))
        val Amber = Accent(Color(0xFFFFCF4D), Color(0xFFE0A100))
        val Green = Accent(Color(0xFF58D68D), Color(0xFF229E5A))
        val Teal = Accent(Color(0xFF3FD0C0), Color(0xFF0F9488))
        val Cyan = Accent(Color(0xFF4CCBF0), Color(0xFF0A98C4))
        val Slate = Accent(Color(0xFF8E9AB8), Color(0xFF5E6A8A))

        private val cycle = listOf(Blue, Indigo, Violet, Pink, Red, Orange, Amber, Green, Teal, Cyan)

        /** Stable accent for any key, so icons without an explicit colour still get a consistent one. */
        fun forKey(key: String): Accent = cycle[(key.hashCode() and 0x7fffffff) % cycle.size]
    }
}
