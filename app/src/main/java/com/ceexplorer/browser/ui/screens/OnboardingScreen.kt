package com.ceexplorer.browser.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ceexplorer.browser.data.AddressBarPosition
import com.ceexplorer.browser.data.ThemeMode
import com.ceexplorer.browser.ui.components.AccentIcon
import com.ceexplorer.browser.ui.components.HomeSearchField
import com.ceexplorer.browser.ui.components.OmniboxSuggestion
import com.ceexplorer.browser.ui.components.OmniboxSuggestionList
import com.ceexplorer.browser.ui.components.SuggestionKind
import com.ceexplorer.browser.ui.theme.Accent
import com.composables.icons.lucide.ArrowDown
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.BookOpen
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Hand
import com.composables.icons.lucide.KeyRound
import com.composables.icons.lucide.Languages
import com.composables.icons.lucide.Layers
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Mic
import com.composables.icons.lucide.Monitor
import com.composables.icons.lucide.Moon
import com.composables.icons.lucide.Palette
import com.composables.icons.lucide.ScanQrCode
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Shield
import com.composables.icons.lucide.ShieldCheck
import com.composables.icons.lucide.Smartphone
import com.composables.icons.lucide.Sun
import com.composables.icons.lucide.VenetianMask
import com.composables.icons.lucide.Volume2
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private class TourPage(val accent: Accent, val title: String, val body: String)

private val tourPages = listOf(
    TourPage(Accent.Blue, "Welcome to 360Nav Browser", "Fast, private and beautiful. Take a 30-second tour of what it can do."),
    TourPage(Accent.Cyan, "Search right where you are", "No pop-ups. Type straight into the address bar and suggestions appear instantly."),
    TourPage(Accent.Orange, "Navigate with your thumbs", "Swipe in from an edge to go back or forward, and pull down to refresh. Try it on the page below."),
    TourPage(Accent.Violet, "Private when you need it", "Private tabs leave nothing behind, and one tap on the notification closes them all."),
    TourPage(Accent.Green, "Cleaner, faster pages", "Built-in blocking removes ads and trackers before they load."),
    TourPage(Accent.Pink, "Make it yours", "Pick a look and where the toolbar lives. These two really do change the app."),
    TourPage(Accent.Indigo, "And so much more", "Tap any feature to see what it does."),
    TourPage(Accent.Teal, "You're all set", "Everything is ready. Happy browsing!")
)

/**
 * The first-run welcome tour. A pager of eight pages, each with a small interactive demo of one major feature. The
 * "Make it yours" page changes the real theme and toolbar position; every other demo is a safe sandbox.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    themeMode: ThemeMode,
    addressBarPosition: AddressBarPosition,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAddressBarPositionChange: (AddressBarPosition) -> Unit,
    onFinish: () -> Unit
) {
    val pagerState = rememberPagerState { tourPages.size }
    val scope = rememberCoroutineScope()
    val current = pagerState.currentPage
    val isLast = current == tourPages.lastIndex
    val c = MaterialTheme.colorScheme

    BackHandler(enabled = current > 0) { scope.launch { pagerState.animateScrollToPage(current - 1) } }

    val glow by animateColorAsState(tourPages[current].accent.top, tween(600), label = "glow")
    val buttonTop by animateColorAsState(tourPages[current].accent.top, tween(500), label = "buttonTop")
    val buttonBottom by animateColorAsState(tourPages[current].accent.bottom, tween(500), label = "buttonBottom")

    Box(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(glow.copy(alpha = 0.30f), Color.Transparent),
                        center = Offset(size.width * 0.5f, 0f),
                        radius = size.width * 0.95f
                    )
                )
            }
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp).height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${current + 1} / ${tourPages.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                AnimatedVisibility(visible = !isLast, enter = fadeIn(), exit = fadeOut()) {
                    TextButton(onClick = onFinish) { Text("Skip", fontWeight = FontWeight.SemiBold) }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                beyondViewportPageCount = 1
            ) { index ->
                TourPageContent(
                    index = index,
                    pagerState = pagerState,
                    isCurrent = index == current,
                    themeMode = themeMode,
                    addressBarPosition = addressBarPosition,
                    onThemeModeChange = onThemeModeChange,
                    onAddressBarPositionChange = onAddressBarPositionChange
                )
            }

            Row(
                Modifier.fillMaxWidth().padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(tourPages.size) { i ->
                    val selected = i == current
                    val w by animateDpAsState(if (selected) 26.dp else 8.dp, spring(Spring.DampingRatioMediumBouncy), label = "dot")
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .height(8.dp)
                            .width(w)
                            .clip(CircleShape)
                            .background(if (selected) buttonBottom else c.outlineVariant)
                            .clickable { scope.launch { pagerState.animateScrollToPage(i) } }
                    )
                }
            }

            Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 20.dp), contentAlignment = Alignment.Center) {
                Row(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { scope.launch { pagerState.animateScrollToPage(current - 1) } },
                        enabled = current > 0,
                        modifier = Modifier.alpha(if (current > 0) 1f else 0f)
                    ) { Text("Back", fontWeight = FontWeight.SemiBold) }
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier
                            .height(56.dp)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(buttonTop, buttonBottom)))
                            .clickable {
                                if (isLast) onFinish() else scope.launch { pagerState.animateScrollToPage(current + 1) }
                            }
                            .padding(horizontal = 28.dp)
                            .animateContentSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimatedContent(isLast, label = "ctaLabel") { last ->
                            Text(
                                if (last) "Start browsing" else "Next",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Icon(Lucide.ArrowRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TourPageContent(
    index: Int,
    pagerState: PagerState,
    isCurrent: Boolean,
    themeMode: ThemeMode,
    addressBarPosition: AddressBarPosition,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAddressBarPositionChange: (AddressBarPosition) -> Unit
) {
    val page = tourPages[index]
    val c = MaterialTheme.colorScheme
    BoxWithConstraints(
        Modifier.fillMaxSize().graphicsLayer {
            val offset = abs(pagerState.getOffsetDistanceInPages(index)).coerceIn(0f, 1f)
            alpha = 1f - offset * 0.75f
            scaleX = 1f - offset * 0.05f
            scaleY = 1f - offset * 0.05f
        },
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxSize().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))
            // Every demo gets the same height so the title and text sit in the same place on every page.
            val demoHeight = (this@BoxWithConstraints.maxHeight - 210.dp).coerceIn(260.dp, 400.dp)
            Box(
                Modifier.fillMaxWidth().height(demoHeight).graphicsLayer {
                    // The demo lags slightly behind the page as it slides, which gives the swipe some depth.
                    translationX = -pagerState.getOffsetDistanceInPages(index) * size.width * 0.35f
                },
                contentAlignment = Alignment.Center
            ) {
                when (index) {
                    0 -> WelcomeDemo(page.accent, isCurrent)
                    1 -> SearchDemo(page.accent)
                    2 -> GestureDemo(page.accent)
                    3 -> PrivateDemo()
                    4 -> BlockerDemo()
                    5 -> CustomiseDemo(themeMode, onThemeModeChange, addressBarPosition, onAddressBarPositionChange)
                    6 -> FeaturesDemo()
                    else -> DoneDemo(isCurrent)
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(
                page.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = c.onSurface
            )
            Spacer(Modifier.height(10.dp))
            Text(
                page.body,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp).heightIn(min = 72.dp)
            )
            Spacer(Modifier.weight(1f))
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Shared bits
// ---------------------------------------------------------------------------------------------------------------------

/** A flat card in the app's current style: solid fill and a hairline border, no shadow. */
@Composable
private fun DemoCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable BoxScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = color,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) { Box(content = content) }
}

@Composable
private fun SkeletonBar(fraction: Float, height: Dp = 10.dp, color: Color = MaterialTheme.colorScheme.outlineVariant) {
    Box(Modifier.fillMaxWidth(fraction).height(height).clip(CircleShape).background(color))
}

/** A two-or-more way pill switch whose selected segment fills with the accent gradient. */
@Composable
private fun SegmentedToggle(options: List<String>, selected: Int, accent: Accent, onSelect: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.clip(CircleShape).background(c.surfaceContainerHigh).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { i, label ->
            val isSel = i == selected
            val text by animateColorAsState(if (isSel) Color.White else c.onSurfaceVariant, tween(250), label = "segText")
            Box(
                Modifier
                    .clip(CircleShape)
                    .then(if (isSel) Modifier.background(Brush.verticalGradient(listOf(accent.top, accent.bottom))) else Modifier)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 26.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) { Text(label, color = text, fontWeight = FontWeight.SemiBold) }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// 1. Welcome
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun WelcomeDemo(accent: Accent, isCurrent: Boolean) {
    val c = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "welcome")
    val spin by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(26000, easing = LinearEasing)), label = "spin")
    val pulse by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(2800, easing = LinearOutSlowInEasing)), label = "pulse")
    val logoScale = remember { Animatable(0.6f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(isCurrent) {
        if (isCurrent) {
            logoScale.snapTo(0.6f)
            logoScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
        }
    }
    val orbit = remember {
        listOf(
            Lucide.Search to Accent.Cyan,
            Lucide.Shield to Accent.Green,
            Lucide.Layers to Accent.Violet,
            Lucide.Palette to Accent.Pink,
            Lucide.Hand to Accent.Orange
        )
    }
    val radiusPx = with(LocalDensity.current) { 118.dp.toPx() }

    Box(Modifier.size(300.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            for (k in 0..1) {
                val p = (pulse + k * 0.5f) % 1f
                drawCircle(accent.top.copy(alpha = (1f - p) * 0.30f), radius = 56.dp.toPx() + p * 90.dp.toPx(), center = center, style = Stroke(2.dp.toPx()))
            }
            drawCircle(
                c.outlineVariant,
                radius = 118.dp.toPx(),
                center = center,
                style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 8.dp.toPx())))
            )
        }
        orbit.forEachIndexed { i, (icon, acc) ->
            val angle = Math.toRadians((spin + i * 72.0))
            Box(Modifier.offset { IntOffset((cos(angle) * radiusPx).roundToInt(), (sin(angle) * radiusPx).roundToInt()) }) {
                AccentIcon(icon, acc, 40.dp)
            }
        }
        Box(
            Modifier
                .size(112.dp)
                .scale(logoScale.value)
                .clip(CircleShape)
                .background(c.surface)
                .border(1.dp, c.outlineVariant, CircleShape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    scope.launch {
                        logoScale.animateTo(0.86f, tween(90))
                        logoScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
                    }
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    android.widget.ImageView(ctx).apply {
                        setImageResource(com.ceexplorer.browser.R.mipmap.ic_launcher_round)
                        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                    }
                },
                modifier = Modifier.fillMaxSize().padding(10.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// 2. Search in place
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun SearchDemo(accent: Accent) {
    val c = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    var done by remember { mutableStateOf<String?>(null) }
    val samples = remember {
        listOf(
            OmniboxSuggestion("Weather today", "Recent search", "weather today", SuggestionKind.History),
            OmniboxSuggestion("wikipedia.org", "Bookmark", "wikipedia.org", SuggestionKind.Bookmark),
            OmniboxSuggestion("Best pizza near me", "Recent search", "best pizza near me", SuggestionKind.History),
            OmniboxSuggestion("duckduckgo.com", "Bookmark", "duckduckgo.com", SuggestionKind.Bookmark)
        )
    }
    val q = query.trim()
    val suggestions = if (q.isEmpty()) {
        samples.take(3)
    } else {
        val isAddress = !q.contains(' ') && q.contains('.')
        listOf(OmniboxSuggestion(q, if (isAddress) "Go to site" else "Search", q, if (isAddress) SuggestionKind.Site else SuggestionKind.Search)) +
            samples.filter { it.title.contains(q, ignoreCase = true) }.take(3)
    }
    LaunchedEffect(done) {
        if (done != null) {
            delay(2600)
            done = null
        }
    }

    Column(Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
        Text(
            "Try it — type anything",
            style = MaterialTheme.typography.labelLarge,
            color = accent.bottom,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 20.dp, bottom = 8.dp)
        )
        HomeSearchField(
            query = query,
            onQueryChange = { query = it; done = null },
            onSubmit = { if (query.isNotBlank()) done = query.trim() },
            onFocusChange = {}
        )
        Spacer(Modifier.height(12.dp))
        DemoCard(Modifier.fillMaxWidth().animateContentSize(), shape = RoundedCornerShape(24.dp)) {
            OmniboxSuggestionList(
                suggestions = suggestions,
                onPick = { picked -> query = picked; done = picked }
            )
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.height(44.dp).fillMaxWidth()) {
            androidx.compose.animation.AnimatedVisibility(visible = done != null, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut()) {
                Row(
                    Modifier.clip(CircleShape).background(c.surfaceContainerHigh).padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccentIcon(Lucide.Check, Accent.Green, 28.dp)
                    Text("Off we go! \"${done.orEmpty()}\" opens right away.", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// 3. Gestures
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun GestureDemo(accent: Accent) {
    val c = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    var pageNo by remember { mutableIntStateOf(2) }
    var mode by remember { mutableIntStateOf(0) } // 0 idle, 1 back, 2 forward, 3 refresh
    var dragIn by remember { mutableFloatStateOf(0f) }
    var refreshing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Swipe in from the left or right edge, or pull down.") }
    val edgePx = with(density) { 44.dp.toPx() }
    val triggerPx = with(density) { 80.dp.toPx() }
    val refreshPx = with(density) { 90.dp.toPx() }
    val pulse by rememberInfiniteTransition(label = "edgeHint").animateFloat(
        0.25f, 0.85f, infiniteRepeatable(tween(1100, easing = LinearEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "edgeHintAlpha"
    )
    LaunchedEffect(refreshing) {
        if (refreshing) {
            delay(1200)
            refreshing = false
            message = "Refreshed! Pull down on any page to reload it."
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(300.dp).height(260.dp)) {
            DemoCard(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    var armed = false
                    detectDragGestures(
                        onDragStart = { o ->
                            mode = when {
                                o.x < edgePx -> 1
                                o.x > size.width - edgePx -> 2
                                else -> 3
                            }
                            dragIn = 0f
                            armed = false
                        },
                        onDragEnd = {
                            when {
                                mode == 1 && dragIn >= triggerPx ->
                                    if (pageNo > 1) { pageNo--; message = "Back to page $pageNo. Nice!" } else message = "That's the first page, nothing further back."
                                mode == 2 && dragIn >= triggerPx ->
                                    if (pageNo < 3) { pageNo++; message = "Forward to page $pageNo. Nice!" } else message = "That's the last page, nothing further ahead."
                                mode == 3 && dragIn >= refreshPx -> { refreshing = true; message = "Refreshing…" }
                            }
                            mode = 0
                            dragIn = 0f
                        },
                        onDragCancel = { mode = 0; dragIn = 0f },
                        onDrag = { change, amount ->
                            change.consume()
                            dragIn = when (mode) {
                                1 -> dragIn + amount.x
                                2 -> dragIn - amount.x
                                else -> dragIn + amount.y
                            }.coerceIn(0f, refreshPx * 1.4f)
                            val now = dragIn >= (if (mode == 3) refreshPx else triggerPx)
                            if (now && !armed) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            armed = now
                        }
                    )
                }
            ) {
                AnimatedContent(
                    targetState = pageNo,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally { it } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                        } else {
                            (slideInHorizontally { -it } + fadeIn()) togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "demoPage"
                ) { n ->
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 36.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AccentIcon(Lucide.Globe, accent, 52.dp)
                        Spacer(Modifier.height(14.dp))
                        Text("Page $n", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(14.dp))
                        SkeletonBar(0.9f)
                        Spacer(Modifier.height(8.dp))
                        SkeletonBar(0.65f)
                        Spacer(Modifier.height(8.dp))
                        SkeletonBar(0.8f)
                    }
                }
                // Little pulsing handles that show where the edge zones are.
                Box(Modifier.align(Alignment.CenterStart).padding(start = 5.dp).size(width = 4.dp, height = 56.dp).clip(CircleShape).background(accent.bottom.copy(alpha = pulse)))
                Box(Modifier.align(Alignment.CenterEnd).padding(end = 5.dp).size(width = 4.dp, height = 56.dp).clip(CircleShape).background(accent.bottom.copy(alpha = pulse)))
            }

            if (mode == 1 || mode == 2) {
                val armedNow = dragIn >= triggerPx
                val fraction = (dragIn / triggerPx).coerceIn(0f, 1f)
                val travel = dragIn.coerceAtMost(triggerPx * 1.15f)
                Surface(
                    shape = CircleShape,
                    color = if (armedNow) accent.bottom else c.surface,
                    contentColor = if (armedNow) Color.White else c.onSurface,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(if (mode == 1) Alignment.CenterStart else Alignment.CenterEnd)
                        .size(40.dp)
                        .offset { IntOffset(((if (mode == 1) 1 else -1) * (travel - 20.dp.toPx())).roundToInt(), 0) }
                        .graphicsLayer { val s = 0.7f + 0.3f * fraction; scaleX = s; scaleY = s; alpha = 0.3f + 0.7f * fraction }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(if (mode == 1) Lucide.ChevronLeft else Lucide.ChevronRight, contentDescription = null, modifier = Modifier.size(22.dp))
                    }
                }
            }
            if ((mode == 3 && dragIn > 8f) || refreshing) {
                val armedNow = dragIn >= refreshPx
                Surface(
                    shape = CircleShape,
                    color = c.surface,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(40.dp)
                        .offset { IntOffset(0, (if (refreshing) 14.dp.toPx() else dragIn.coerceAtMost(refreshPx) - 34.dp.toPx()).roundToInt()) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (refreshing) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp, color = accent.bottom)
                        } else {
                            Icon(
                                Lucide.ArrowDown,
                                contentDescription = null,
                                tint = if (armedNow) accent.bottom else c.onSurfaceVariant,
                                modifier = Modifier.size(20.dp).rotate(if (armedNow) 180f else 0f)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        AnimatedContent(message, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "gestureMessage") { m ->
            Text(m, style = MaterialTheme.typography.labelLarge, color = accent.bottom, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// 4. Private browsing
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun PrivateDemo() {
    val c = MaterialTheme.colorScheme
    var priv by remember { mutableStateOf(false) }
    val frame by animateColorAsState(if (priv) Color(0xFF1A1433) else c.surface, tween(450), label = "frame")
    val ink by animateColorAsState(if (priv) Color(0xFFEDE7FF) else c.onSurface, tween(450), label = "ink")
    val sub by animateColorAsState(if (priv) Color(0xFFB9A9F0) else c.onSurfaceVariant, tween(450), label = "sub")
    val line by animateColorAsState(if (priv) Color(0x33FFFFFF) else c.outlineVariant, tween(450), label = "line")

    @Composable
    fun InfoRow(label: String, normal: String, private: String) {
        Column {
            Box(Modifier.fillMaxWidth().height(1.dp).background(line))
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = sub, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                AnimatedContent(if (priv) private else normal, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "infoValue") { v ->
                    Text(v, color = ink, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End)
                }
            }
        }
    }

    Column(Modifier.widthIn(max = 380.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        SegmentedToggle(listOf("Normal", "Private"), if (priv) 1 else 0, Accent.Violet) { priv = it == 1 }
        Spacer(Modifier.height(20.dp))
        DemoCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = frame) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AccentIcon(if (priv) Lucide.VenetianMask else Lucide.Globe, if (priv) Accent.Violet else Accent.Blue, 46.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(if (priv) "Private tab" else "Normal tab", color = ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(if (priv) "Nothing is kept" else "Saved as you browse", color = sub, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(14.dp))
                InfoRow("History", "Saved", "Never saved")
                InfoRow("Cookies", "Kept", "Cleared on close")
                InfoRow("Suggestions", "History + bookmarks", "Bookmarks only")
                InfoRow("Closing", "One tab at a time", "All at once, from the notification")
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// 5. Ad and tracker blocking
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun BlockerDemo() {
    val c = MaterialTheme.colorScheme
    var on by remember { mutableStateOf(false) }
    val blocked by animateIntAsState(if (on) 14 else 0, tween(900), label = "blocked")

    @Composable
    fun AdSlot(label: String) {
        AnimatedVisibility(visible = !on, exit = shrinkVertically(tween(450)) + fadeOut(tween(300))) {
            Column {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.horizontalGradient(listOf(Accent.Amber.top.copy(alpha = 0.35f), Accent.Orange.top.copy(alpha = 0.35f)))),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = c.onSurface.copy(alpha = 0.7f))
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }

    Column(Modifier.widthIn(max = 380.dp).fillMaxWidth()) {
        DemoCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                AccentIcon(Lucide.ShieldCheck, Accent.Green, 42.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Block ads & trackers", fontWeight = FontWeight.SemiBold)
                    Text(
                        if (on) "$blocked blocked on this page" else "Off. Flip the switch!",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (on) Accent.Green.bottom else c.onSurfaceVariant
                    )
                }
                Switch(checked = on, onCheckedChange = { on = it })
            }
        }
        Spacer(Modifier.height(14.dp))
        DemoCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
            Column(Modifier.padding(18.dp).animateContentSize(tween(450))) {
                SkeletonBar(0.55f, 14.dp, c.onSurface.copy(alpha = 0.18f))
                Spacer(Modifier.height(14.dp))
                AdSlot("AD · Sponsored")
                SkeletonBar(1f)
                Spacer(Modifier.height(8.dp))
                SkeletonBar(0.9f)
                Spacer(Modifier.height(8.dp))
                SkeletonBar(0.7f)
                Spacer(Modifier.height(14.dp))
                AdSlot("AD · You won't believe this")
                SkeletonBar(0.95f)
                Spacer(Modifier.height(8.dp))
                SkeletonBar(0.6f)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// 6. Customise (changes the real settings)
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun OptionTile(selected: Boolean, accent: Accent, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    val border by animateColorAsState(if (selected) accent.bottom else c.outlineVariant, tween(250), label = "tileBorder")
    val fill by animateColorAsState(if (selected) accent.top.copy(alpha = 0.14f) else c.surface, tween(250), label = "tileFill")
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = fill,
        border = BorderStroke(if (selected) 2.dp else 1.dp, border)
    ) { content() }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = androidx.compose.ui.unit.TextUnit(1.2f, androidx.compose.ui.unit.TextUnitType.Sp),
        modifier = Modifier.padding(bottom = 10.dp)
    )
}

@Composable
private fun CustomiseDemo(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    position: AddressBarPosition,
    onPositionChange: (AddressBarPosition) -> Unit
) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
        SectionLabel("Theme")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                Triple(ThemeMode.LIGHT, "Light", Lucide.Sun to Accent.Amber),
                Triple(ThemeMode.DARK, "Dark", Lucide.Moon to Accent.Indigo),
                Triple(ThemeMode.SYSTEM, "Auto", Lucide.Smartphone to Accent.Teal)
            ).forEach { (mode, label, iconAccent) ->
                OptionTile(themeMode == mode, iconAccent.second, { onThemeModeChange(mode) }, Modifier.weight(1f)) {
                    Column(Modifier.padding(vertical = 16.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        AccentIcon(iconAccent.first, iconAccent.second, 44.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(label, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        SectionLabel("Toolbar position")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(AddressBarPosition.TOP to "Top", AddressBarPosition.BOTTOM to "Bottom").forEach { (pos, label) ->
                OptionTile(position == pos, Accent.Pink, { onPositionChange(pos) }, Modifier.weight(1f)) {
                    Column(Modifier.padding(vertical = 14.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(width = 72.dp, height = 112.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(c.surfaceContainerHigh)
                                .border(1.5.dp, c.onSurfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                .padding(7.dp)
                        ) {
                            Column(Modifier.align(if (pos == AddressBarPosition.TOP) Alignment.BottomCenter else Alignment.TopCenter), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SkeletonBar(0.9f, 6.dp)
                                SkeletonBar(0.6f, 6.dp)
                                SkeletonBar(0.8f, 6.dp)
                            }
                            Box(
                                Modifier
                                    .align(if (pos == AddressBarPosition.TOP) Alignment.TopCenter else Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(16.dp)
                                    .clip(CircleShape)
                                    .background(Accent.Pink.bottom)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(label, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// 7. More features
// ---------------------------------------------------------------------------------------------------------------------

private class TourFeature(val icon: androidx.compose.ui.graphics.vector.ImageVector, val accent: Accent, val name: String, val description: String)

private val tourFeatures = listOf(
    TourFeature(Lucide.BookOpen, Accent.Orange, "Reader mode", "Strips a page down to clean, comfortable text."),
    TourFeature(Lucide.Languages, Accent.Teal, "Translate", "Translate the page you're on from the menu in one tap."),
    TourFeature(Lucide.ScanQrCode, Accent.Blue, "QR scanner", "Point the camera at a code and jump straight to it."),
    TourFeature(Lucide.Mic, Accent.Red, "Voice search", "Tap the mic in the address bar and just say it."),
    TourFeature(Lucide.Layers, Accent.Violet, "Tab groups", "Sort tabs into colour groups and switch between them fast."),
    TourFeature(Lucide.Volume2, Accent.Pink, "Read aloud", "Have the page read out to you while you do something else."),
    TourFeature(Lucide.KeyRound, Accent.Amber, "Vault", "Passwords, cards and IDs locked behind your fingerprint."),
    TourFeature(Lucide.Search, Accent.Cyan, "Find in page", "Search for any word on the page you're reading."),
    TourFeature(Lucide.Monitor, Accent.Slate, "Desktop site", "Switch to the full desktop version, remembered per site.")
)

@Composable
private fun FeaturesDemo() {
    var selected by remember { mutableIntStateOf(0) }
    val c = MaterialTheme.colorScheme
    Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        tourFeatures.chunked(3).forEachIndexed { row, items ->
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items.forEachIndexed { col, f ->
                    val i = row * 3 + col
                    OptionTile(selected == i, f.accent, { selected = i }, Modifier.weight(1f)) {
                        Column(Modifier.padding(vertical = 14.dp, horizontal = 4.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            AccentIcon(f.icon, f.accent, 42.dp)
                            Spacer(Modifier.height(8.dp))
                            Text(f.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        DemoCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            AnimatedContent(selected, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "featureDetail") { i ->
                val f = tourFeatures[i]
                Row(Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    AccentIcon(f.icon, f.accent, 40.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(f.name, fontWeight = FontWeight.Bold)
                        Text(f.description, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// 8. Done
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun DoneDemo(isCurrent: Boolean) {
    val c = MaterialTheme.colorScheme
    val badge = remember { Animatable(0f) }
    LaunchedEffect(isCurrent) {
        if (isCurrent) {
            badge.snapTo(0f)
            badge.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
        }
    }
    val items = listOf(
        "Search right in the address bar",
        "Swipe the edges to go back and forward",
        "Go private or block ads in a tap",
        "Find everything else in the ⋮ menu",
        "Replay this tour any time: Settings → App tour"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(112.dp)
                .scale(badge.value)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Accent.Teal.top, Accent.Teal.bottom))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Lucide.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(58.dp))
        }
        Spacer(Modifier.height(26.dp))
        items.forEachIndexed { i, text ->
            var shown by remember { mutableStateOf(false) }
            LaunchedEffect(isCurrent) {
                shown = false
                if (isCurrent) {
                    delay(350L + i * 220L)
                    shown = true
                }
            }
            Box(Modifier.heightIn(min = 34.dp)) {
                androidx.compose.animation.AnimatedVisibility(shown, enter = fadeIn() + slideInVertically { it / 2 }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccentIcon(Lucide.Check, Accent.Green, 22.dp)
                        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.onSurface)
                    }
                }
            }
        }
    }
}
