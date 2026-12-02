package com.ceexplorer.browser.ui.components

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.ceexplorer.browser.data.Bookmark
import com.ceexplorer.browser.data.HistoryEntry
import com.ceexplorer.browser.data.Tab
import com.ceexplorer.browser.data.displayHost
import com.ceexplorer.browser.ui.theme.OmniboxShape
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Mic
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.X

@Composable
fun AddressBar(
    tab: Tab,
    history: List<HistoryEntry> = emptyList(),
    bookmarks: List<Bookmark> = emptyList(),
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusTrigger: Int = 0,
    onEditingChange: (Boolean) -> Unit = {},
    drawOwnBackground: Boolean = true,
    onSiteInfo: (() -> Unit)? = null,
    sheetAtTop: Boolean = false
) {
    var isEditing by remember { mutableStateOf(false) }
    var hadFocus by remember { mutableStateOf(false) }
    var draftValue by remember(tab.id) {
        mutableStateOf(TextFieldValue(if (tab.isHome) "" else tab.url))
    }
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val context = LocalContext.current

    fun startEditing() {
        draftValue = TextFieldValue(
            text = if (tab.isHome) "" else tab.url,
            selection = TextRange(0, if (tab.isHome) 0 else tab.url.length)
        )
        hadFocus = false
        isEditing = true
    }

    fun stopEditing() {
        isEditing = false
        focusManager.clearFocus()
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            draftValue = TextFieldValue(spoken, selection = TextRange(spoken.length))
        }
    }
    fun launchVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Voice search isn't available on this device", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(tab.url, tab.id, isEditing) {
        if (!isEditing) {
            draftValue = TextFieldValue(if (tab.isHome) "" else tab.url)
        }
    }

    // The New Tab Page's decorative search pill forwards taps here via an
    // incrementing counter so there's a single source of truth for editing.
    var hasHandledInitialTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(focusTrigger) {
        if (!hasHandledInitialTrigger) {
            hasHandledInitialTrigger = true
            return@LaunchedEffect
        }
        startEditing()
    }

    val suggestions = rememberOmniboxSuggestions(draftValue.text, history, bookmarks)

    val fieldColor = if (drawOwnBackground) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        Color.Transparent
    }

    var fieldBounds by remember { mutableStateOf<IntRect?>(null) }
    BackHandler(enabled = isEditing) { stopEditing() }
    LaunchedEffect(isEditing) {
        onEditingChange(isEditing)
        if (isEditing) focusRequester.requestFocus()
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { c ->
                val p = c.positionInWindow()
                fieldBounds = IntRect(p.x.toInt(), p.y.toInt(), (p.x + c.size.width).toInt(), (p.y + c.size.height).toInt())
            },
        shape = OmniboxShape,
        color = fieldColor,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isEditing) Modifier else Modifier.clickable { startEditing() })
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                isEditing || tab.isHome -> Icon(
                    Lucide.Search,
                    contentDescription = null,
                    tint = if (isEditing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                tab.isSecure -> Icon(
                    Lucide.Lock,
                    contentDescription = "Secure",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp).clickable(enabled = onSiteInfo != null) { onSiteInfo?.invoke() }
                )
                else -> Icon(
                    Lucide.Info,
                    contentDescription = "Not secure",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp).clickable(enabled = onSiteInfo != null) { onSiteInfo?.invoke() }
                )
            }

            if (isEditing) {
                Box(modifier = Modifier.padding(start = 10.dp).weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (draftValue.text.isEmpty()) {
                        Text(
                            "Search or type URL",
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    BasicTextField(
                        value = draftValue,
                        onValueChange = { draftValue = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = KeyboardType.Uri),
                        keyboardActions = KeyboardActions(onGo = {
                            if (draftValue.text.isNotBlank()) onSubmit(draftValue.text.trim())
                            stopEditing()
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { state ->
                                if (state.isFocused) hadFocus = true
                                else if (hadFocus && isEditing) stopEditing()
                            }
                    )
                }
                if (draftValue.text.isNotEmpty()) {
                    IconButton(onClick = { draftValue = TextFieldValue("") }, modifier = Modifier.size(36.dp)) {
                        Icon(Lucide.X, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                    }
                } else {
                    IconButton(onClick = ::launchVoiceSearch, modifier = Modifier.size(36.dp)) {
                        Icon(Lucide.Mic, contentDescription = "Voice search", modifier = Modifier.size(18.dp))
                    }
                }
            } else {
                Text(
                    text = if (tab.isHome) "Search or type URL" else displayHost(tab.url),
                    modifier = Modifier
                        .padding(start = 10.dp)
                        .weight(1f),
                    maxLines = 1,
                    color = if (tab.isHome) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }

    // Suggestions drop out of the toolbar (or rise above it for a bottom toolbar) without taking focus from the field.
    val bounds = fieldBounds
    if (isEditing && suggestions.isNotEmpty() && bounds != null) {
        val density = LocalDensity.current
        val windowWidthDp = LocalConfiguration.current.screenWidthDp.dp
        val sideInset = 16.dp
        val popupWidth = (windowWidthDp - sideInset * 2).coerceAtMost(760.dp)
        Popup(
            popupPositionProvider = remember(sheetAtTop, density) {
                OmniboxPopupPosition(
                    atTop = sheetAtTop,
                    centerPx = (bounds.left + bounds.right) / 2,
                    gapPx = with(density) { 14.dp.roundToPx() }
                )
            },
            properties = PopupProperties(focusable = false, clippingEnabled = false)
        ) {
            Surface(
                modifier = Modifier.width(popupWidth),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                border = glassBorder(),
                shadowElevation = 14.dp
            ) {
                OmniboxSuggestionList(
                    suggestions = suggestions,
                    onPick = { input ->
                        onSubmit(input)
                        stopEditing()
                    }
                )
            }
        }
    }
}

/** Centres the dropdown on the address field, directly below it (top toolbar) or above it (bottom toolbar). */
private class OmniboxPopupPosition(val atTop: Boolean, val centerPx: Int, val gapPx: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (windowSize.width / 2 - popupContentSize.width / 2).coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val y = if (atTop) anchorBounds.bottom + gapPx else anchorBounds.top - popupContentSize.height - gapPx
        return IntOffset(x, y.coerceAtLeast(0))
    }
}
