package com.storescore.app.ui.screens

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.storescore.app.R
import com.storescore.app.core.PlayerStatus
import com.storescore.app.ui.components.*
import com.storescore.app.ui.nav.LocalGraph
import com.storescore.app.ui.nav.LocalNav
import com.storescore.app.ui.theme.*
import com.storescore.app.ui.visual.BurnInShift
import com.storescore.app.ui.visual.CounterLight
import com.storescore.engine.catalog.Styles
import kotlinx.coroutines.delay

/** Holds the window dim, awake and without bars while the counter screen is open, and gives everything back when it closes. */
@Composable
private fun CounterWindow(brightness: Float) {
    val activity = LocalActivity.current; val view = LocalView.current
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    DisposableEffect(activity) {
        val window = activity?.window ?: return@DisposableEffect onDispose { }
        val bars = WindowCompat.getInsetsController(window, view)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            bars.show(WindowInsetsCompat.Type.systemBars())
            window.attributes = window.attributes.apply { screenBrightness = -1f }
        }
    }
    LaunchedEffect(activity, brightness) { activity?.window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = brightness.coerceIn(0.01f, 1f) } } }
}

/** For a phone that lies on the counter all day: black, dim, readable from the other side, one button. */
@Composable
fun CounterScreen() = StoreScoreTheme(ThemeMode.Counter) {
    val graph = LocalGraph.current; val nav = LocalNav.current; val c = StoreTheme.colors
    val dim by library { it.settings.counterModeBrightness }
    var touches by remember { mutableIntStateOf(0) }
    var bright by remember { mutableStateOf(false) }
    LaunchedEffect(touches) { if (touches > 0) { bright = true; delay(8_000); bright = false } }
    CounterWindow(if (bright) maxOf(dim, 0.8f) else dim)

    val now by rememberNow()
    val s by player { it.copy(now = it.now?.copy(positionMs = 0, composed = 0f), audition = null) }
    val room by library { it.settings.type?.picture?.category ?: HouseLight }
    val ready = catalogReady()
    val category = (if (ready) s.now?.request?.styleId?.let { Styles.find(it)?.category } else null) ?: room
    val size = windowDp(); val side = size.width > size.height
    val large = minOf(size.width, size.height) >= 600.dp
    val minute = now.toLocalTime().minuteOfDay
    val clock = TimeText.clock(minute, is24Hour())

    @Composable fun time() = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Row(Modifier.clearAndSetSemantics { contentDescription = clock }, Arrangement.spacedBy(Space.sm)) {
        // The clock is sized by the screen, not by the text setting: it is already the largest thing on it.
        val parts = clock.trim('\u200E').split(' ')
        // "AM" needs its room beside the digits.
        val room = if (parts.size > 1) 0.80f else 1f
        val digits: Dp = if (side) minOf(size.width * 0.19f * room, size.height * 0.34f) else minOf(size.width * 0.345f, 300.dp) * room
        val scale = LocalDensity.current.fontScale
        val style = StoreTheme.type.display.copy(fontSize = (digits.value / scale).sp, lineHeight = (digits.value * 0.92f / scale).sp)
        Text(ltr(parts[0]), Modifier.alignByBaseline(), style = style, color = c.ink, maxLines = 1, softWrap = false)
        if (parts.size > 1) Text(parts[1], Modifier.alignByBaseline(), style = StoreTheme.type.title, color = c.inkMuted, maxLines = 1, softWrap = false)
    } }

    @Composable fun words() = Column(Modifier.widthIn(max = 720.dp), Arrangement.spacedBy(Space.sm)) {
        val n = s.now
        val title = when {
            s.status == PlayerStatus.WAITING -> str(R.string.closed_now)
            s.status == PlayerStatus.ERROR -> str(R.string.player_error)
            n != null -> n.title.text()
            else -> s.sourceTitle?.text() ?: str(R.string.nothing_playing)
        }
        val above = if (s.status == PlayerStatus.PAUSED) str(R.string.paused) else n?.blockName ?: s.sourceTitle?.text()
        if (above != null && n != null) Text(above, style = StoreTheme.type.titleSmall, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        HeroTitle(title, largest = if (side) 30.dp else 40.dp, smallest = 22.dp, maxLines = 2)
        val next = s.next
        if (next != null) Text(
            next.startsAt?.let { str(R.string.next_at, next.blockName ?: next.title.text(), clockText(it)) } ?: str(R.string.next_is, next.blockName ?: next.title.text()),
            style = StoreTheme.type.body, color = c.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (s.status == PlayerStatus.WAITING) s.nextOpening?.let { Text(str(R.string.starts_by_itself_at, clockText(it)), style = StoreTheme.type.body, color = c.inkMuted) }
        else if (s.active) Text(endText(s), style = StoreTheme.type.body, color = c.inkMuted)
    }

    // A tablet is read from farther away than a phone.
    val density = LocalDensity.current
    val read = @Composable { CompositionLocalProvider(LocalDensity provides if (large) Density(density.density * 1.5f, density.fontScale) else density) { words() } }
    val button = @Composable { PlayButton(s.status.button, graph::togglePlay, size = if (side) minOf(size.height * 0.34f, 132.dp) else if (large) 176.dp else 124.dp) }
    Box(Modifier.fillMaxSize().background(c.background).pointerInput(Unit) {
        awaitEachGesture { awaitFirstDown(false, PointerEventPass.Initial); touches++ }
    }) {
        // The light keeps to the part of the wall without words, so both can be seen from the door.
        CounterLight(category, minute, if (side) Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.42f) else Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.5f))
        BurnInShift(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout).padding(Space.xl)) {
            if (side) Row(Modifier.fillMaxSize(), Arrangement.spacedBy(Space.xl), Alignment.CenterVertically) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(Space.md)) { time(); read() }
                Box(Modifier.fillMaxWidth(0.34f), Alignment.Center) { button() }
            } else Column(Modifier.fillMaxSize().padding(top = Space.xl)) {
                time()
                Spacer(Modifier.height(Space.sm))
                read()
                Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { button() }
            }
            StoreIconButton(StoreIcons.Close, str(R.string.counter_exit), nav::back, Modifier.align(Alignment.TopEnd), tint = c.inkMuted)
        }
    }
}
