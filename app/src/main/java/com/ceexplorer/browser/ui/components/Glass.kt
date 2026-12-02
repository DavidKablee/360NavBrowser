package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Surface used for cards, pills and rows. Dark mode: translucent frosted glass. Light mode: clean white cards that lift off the
 * cool paper background with a hairline edge and a soft navy-tinted shadow.
 */
@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(24.dp), strength: Float = 1f): Modifier {
    if (LocalBackdrop.current == null) return flatGlass(shape, strength)
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    if (dark) {
        val wash = Color.White.copy(alpha = (0.07f * strength).coerceAtMost(0.5f))
        return liquidGlass(shape, blur = 4.dp, refractionHeight = 10.dp, refractionAmount = 18.dp, tint = wash)
    }
    val wash = Color.White.copy(alpha = (0.80f * strength).coerceIn(0.35f, 0.92f))
    return liquidGlass(shape, blur = 6.dp, refractionHeight = 8.dp, refractionAmount = 12.dp, tint = wash)
        .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, shape)
}

@Composable
private fun Modifier.flatGlass(shape: Shape, strength: Float): Modifier {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    if (!dark) {
        return this
            .clip(shape)
            .background(Color.White.copy(alpha = (0.80f * strength).coerceIn(0.35f, 0.95f)))
            .border(0.8.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    }
    val fillTop = Color.White.copy(alpha = 0.12f * strength)
    val fillBottom = Color.White.copy(alpha = 0.05f * strength)
    val edgeLight = Color.White.copy(alpha = 0.30f)
    val edgeDim = Color.White.copy(alpha = 0.06f)
    return this
        .clip(shape)
        .background(Brush.linearGradient(listOf(fillTop, fillBottom), Offset.Zero, Offset(600f, 900f)))
        .border(1.dp, Brush.linearGradient(listOf(edgeLight, edgeDim, edgeLight.copy(alpha = edgeLight.alpha * 0.5f))), shape)
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    strength: Float = 1f,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.glass(shape, strength), content = content)
}

/** Translucent version of a surface colour, for glass bars and menus that sit over page or backdrop content. */
@Composable
fun glassFill(base: Color, alpha: Float = 0.82f): Color = base.copy(alpha = alpha)

/** Hairline rim that catches light on its top-left edge. */
@Composable
fun glassBorder(): androidx.compose.foundation.BorderStroke {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val edge = if (dark) Color.White else MaterialTheme.colorScheme.outlineVariant
    val light = edge.copy(alpha = if (dark) 0.34f else 1f)
    val dim = edge.copy(alpha = if (dark) 0.06f else 0.55f)
    return androidx.compose.foundation.BorderStroke(
        1.dp,
        Brush.linearGradient(listOf(light, dim, light.copy(alpha = light.alpha * 0.5f)))
    )
}

/** What liquid glass refracts. Provided once by the theme as a flat canvas (live WebViews can't be recorded safely). */
val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * Liquid glass: blurs and refracts the content recorded in [LocalBackdrop] (lens-bending at the edges), with a specular
 * highlight rim and a soft drop shadow. Falls back to the flat [glass] look where no backdrop is provided.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    blur: Dp = 8.dp,
    refractionHeight: Dp = 14.dp,
    refractionAmount: Dp = 28.dp,
    tint: Color? = null
): Modifier {
    val backdrop = LocalBackdrop.current ?: return this.flatGlass(shape, 1f)
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val wash = tint ?: if (dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.70f)
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blur.toPx())
            lens(refractionHeight.toPx(), refractionAmount.toPx())
        },
        highlight = { Highlight.Default },
        shadow = { Shadow(radius = if (dark) 16.dp else 14.dp, color = if (dark) Color.Black.copy(alpha = 0.35f) else Color(0xFF1B2A5C).copy(alpha = 0.10f)) },
        onDrawSurface = { drawRect(wash) }
    )
}
