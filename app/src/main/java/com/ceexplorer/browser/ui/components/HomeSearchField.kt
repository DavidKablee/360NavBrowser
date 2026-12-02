package com.ceexplorer.browser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.X

/** Colours for [HomeSearchField]. The defaults follow the app theme; the incognito home passes its own dark look. */
class HomeSearchColors(val container: Color, val border: Color, val text: Color, val hint: Color, val accent: Color) {
    companion object {
        @Composable
        fun themed(): HomeSearchColors {
            val c = MaterialTheme.colorScheme
            val light = c.background.luminance() > 0.5f
            return HomeSearchColors(
                container = if (light) c.surface else c.surfaceVariant,
                border = c.outlineVariant,
                text = c.onSurface,
                hint = c.onSurfaceVariant,
                accent = c.primary
            )
        }
    }
}

/**
 * The home-screen search box: a flat, clean field (solid fill + hairline border, no shadow, blur or glass haze) that you
 * type into directly.
 */
@Composable
fun HomeSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    colors: HomeSearchColors = HomeSearchColors.themed()
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        color = colors.container,
        border = BorderStroke(1.dp, colors.border),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 4.dp).heightIn(min = 54.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Lucide.Search, contentDescription = null, tint = colors.hint, modifier = Modifier.size(20.dp))
            Box(modifier = Modifier.weight(1f).padding(start = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text("Search or type web address", style = MaterialTheme.typography.bodyLarge, color = colors.hint)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.text),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = KeyboardType.Uri),
                    keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                    modifier = Modifier.fillMaxWidth().onFocusChanged { onFocusChange(it.isFocused) }
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(36.dp)) {
                    Icon(Lucide.X, contentDescription = "Clear", tint = colors.hint, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
