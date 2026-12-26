package com.storescore.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.core.Tune
import com.storescore.app.core.Tunes
import com.storescore.app.platform.keepsEdges
import com.storescore.app.platform.touchTaken
import com.storescore.app.ui.theme.LocalReducedMotion
import com.storescore.app.ui.theme.Motion
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverCache
import com.storescore.engine.model.PieceRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

/** The tune of [request], or null until it has been read from the composed notes. */
@Composable
fun rememberTune(tunes: Tunes, request: PieceRequest?): Tune? = produceState(request?.let { if (CoverCache.atOnce) tunes.of(it) else tunes.peek(it) }, request) {
    value = request?.let { tunes.peek(it) ?: runCatching { tunes.find(it) }.getOrNull() }
}.value

/** A place that somebody has chosen in a piece. It is shown at once, and until the player says the same. */
@Stable
private class Choice {
    /** 0..1, or NaN while only the player knows where the music is. */
    var at by mutableFloatStateOf(Float.NaN)
    /** A finger or a mouse has hold of the dot. */
    var held by mutableStateOf(false)
    /** Steps taken with a key or by a screen reader, and places handed to the player. */
    var steps by mutableIntStateOf(0)
    var asked by mutableIntStateOf(0)
    val none get() = at.isNaN()
}

/** Several steps in a row are one wish. */
private const val STEPS_MS = 350L
/** A place close to the old one would otherwise count as reached before the player has heard of it. */
private const val ANSWER_MS = 300L
private const val PATIENCE_MS = 2_000L

/** Where a key takes the dot, or null for a key that means something else. Left is earlier in both languages. [total] in seconds. */
internal fun keyPlace(key: Key, at: Float, total: Int): Float? {
    val step = maxOf(5f / total, 0.01f)
    return when (key) {
        Key.DirectionLeft -> at - step
        Key.DirectionRight -> at + step
        Key.MoveHome -> 0f
        Key.MoveEnd -> 1f
        else -> null
    }
}

/**
 * Track time, drawn as the melody itself: this is how the leading voice rises and falls from the first second to the last, barely visible where it rests.
 * The part already heard is lit. [rendered] dims what is not composed yet in very long pieces.
 *
 * With [onSeek] the dot can be taken to another place, 0..1 and not beyond [last]; the music follows when it is let go. Music that is beyond it already can only go
 * back. [piece] tells one piece from another: a place that was chosen in one means nothing in the next.
 */
@Composable
fun MelodyLine(
    tune: Tune?, played: () -> Float, seconds: Int, total: Int, modifier: Modifier = Modifier, height: Dp = 56.dp, rendered: () -> Float = { 1f },
    piece: Any? = null, last: Float = 1f, onSeek: ((Float) -> Unit)? = null,
) = TapeDirection {
    val c = StoreTheme.colors
    val label = stringResource(R.string.cmp_playback_position)
    val quiet = LocalReducedMotion.current
    val drawn = remember { Animatable(if (tune != null) 1f else 0f) }
    LaunchedEffect(tune != null) { if (tune != null) { if (quiet) drawn.snapTo(1f) else drawn.animateTo(1f, tween(Motion.SLOW * 2, easing = Motion.Settle)) } }

    val movable = onSeek != null && total > 0
    val choice = remember(piece) { Choice() }
    val seek by rememberUpdatedState(onSeek); val limit by rememberUpdatedState(last.coerceIn(0f, 1f)); val length by rememberUpdatedState(total.coerceAtLeast(1))
    val heard by rememberUpdatedState(played); val second by rememberUpdatedState(seconds)
    val place = { if (choice.none) heard().coerceIn(0f, 1f) else choice.at }
    /** The time at the start of the line: that of the chosen place, or else of what is heard. */
    val shown = remember(choice) { derivedStateOf { if (choice.none) second else (choice.at * length * 1000).roundToInt() / 1000 } }
    fun reach(to: Float): Float { val now = heard().coerceIn(0f, 1f); return if (now > limit && to >= now) now else to.coerceIn(0f, limit) }
    fun ask() { if (choice.at > limit) choice.at = Float.NaN else if (!choice.none) { seek?.invoke(choice.at); choice.asked++ } }
    fun step(to: Float): Boolean {
        val at = reach(to)
        if (!movable || at == place()) return false
        choice.at = at; choice.steps++
        return true
    }
    LaunchedEffect(choice, choice.steps) { if (choice.steps > 0) { delay(STEPS_MS); if (!choice.held) ask() } }
    // The dot waits at its new place until the player is there too, and with it the picture, whose second may still be the old one. If the player does not come, its word counts.
    LaunchedEffect(choice, choice.asked) {
        if (choice.asked == 0) return@LaunchedEffect
        val steps = choice.steps
        delay(ANSWER_MS)
        withTimeoutOrNull(PATIENCE_MS) { snapshotFlow { maxOf(abs(heard() * length - choice.at * length), abs(second - choice.at * length)) }.first { it < 2f } }
        if (!choice.held && choice.steps == steps) choice.at = Float.NaN
    }
    // A reader that rests on the line speaks at every change. It is told at once what the person did, and otherwise every ten seconds.
    var told by remember(choice) { mutableIntStateOf(seconds) }
    LaunchedEffect(choice) { snapshotFlow { shown.value to (choice.none || choice.held) }.collect { (now, alone) -> if (!alone || abs(now - told) >= 10) told = now } }
    val words = stringResource(R.string.cmp_position_of, TimeText.elapsed(told), TimeText.elapsed(total))

    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }; var clicked by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    Column(
        modifier.fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = label; stateDescription = words
                // In seconds, because on a computer this number is all that a reader gets.
                progressBarRangeInfo = ProgressBarRangeInfo(told.coerceIn(0, length).toFloat(), 0f..length.toFloat())
                // A reader adds to the number it was told, and the music has moved on since then.
                if (movable) setProgress { to -> step(if (to <= 0f) 0f else place() + (to - told) / length) }
            }
            // Who clicked sees where the dot is. The ring is for those who come with the Tab key, also after a click.
            .onFocusChanged { focused = it.isFocused; if (!focused) clicked = false }
            .onKeyEvent { e ->
                // Together with Alt or Ctrl these keys belong to the browser.
                val to = if (!movable || e.isAltPressed || e.isCtrlPressed || e.isMetaPressed) null else keyPlace(e.key, place(), length)
                if (to != null && e.type == KeyEventType.KeyDown) { clicked = false; step(to) }
                to != null
            }
            .focusRequester(focus).focusable(movable),
    ) {
        val cache = remember(tune) { TunePath(tune) }
        val grip by animateFloatAsState(if (choice.held) 1f else 0f, Motion.spec(Motion.QUICK), label = "grip")
        Canvas(
            Modifier.fillMaxWidth().height(height).then(if (movable) Modifier.keepsEdges().pointerHoverIcon(PointerIcon.Hand) else Modifier)
                // A tap jumps, a sideways drag follows. Every other way of a finger belongs to the page, which scrolls or turns.
                .pointerInput(choice, movable) {
                    if (!movable) return@pointerInput
                    fun take(x: Float) { choice.at = reach(x / size.width) }
                    awaitEachGesture {
                        val down = awaitFirstDown(); val mouse = down.type == PointerType.Mouse
                        // On Android the other buttons arrive here as well.
                        if (mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                        // A mouse is exact and scrolls nothing by dragging: it has the dot from the moment it is pressed.
                        val start = if (mouse) { down.consume(); clicked = true; focus.requestFocus(); take(down.position.x); down }
                        else awaitHorizontalTouchSlopOrCancellation(down.id) { p, _ ->
                            // A quick swipe up is rarely straight, and the line is asked before the page is.
                            val way = p.position - down.position
                            if (abs(way.x) > abs(way.y)) { p.consume(); take(p.position.x); haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
                        }
                        if (start == null) {
                            // A flick can arrive as a single movement, which the page takes after the line was asked. A finger that is lifted far away has not tapped.
                            fun PointerInputChange.taps() = !pressed && !isConsumed && (position - down.position).getDistance() < viewConfiguration.touchSlop && !touchTaken()
                            currentEvent.changes.firstOrNull { it.id == down.id }?.takeIf { it.taps() }?.let { it.consume(); take(it.position.x); ask() }
                            return@awaitEachGesture
                        }
                        // Not lifted means taken away, by the system or because another piece began. Then nobody has chosen anything. Movements straight up or
                        // down are taken too, or the page would turn under the finger that holds the dot.
                        var lifted = false
                        choice.held = true
                        try { lifted = drag(start.id) { it.consume(); take(it.position.x) } && !touchTaken() } finally { choice.held = false; if (!lifted) choice.at = Float.NaN }
                        if (lifted) ask()
                    }
                },
        ) {
            val at = place(); val x = at * size.width
            val ready = rendered().coerceIn(0f, 1f) * size.width
            cache.fit(size.width, size.height, 5.dp.toPx())
            val lit = if (c.isDark) c.metal else c.accent
            val thin = Stroke(1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round); val thick = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val end = size.width * drawn.value
            clipRect(right = end) { drawPath(cache.rests, c.ink, 0.32f, thin) }
            clipRect(left = x, right = maxOf(x, minOf(end, ready))) { drawPath(cache.path, c.ink, if (c.isDark) 0.70f else 0.85f, thin) }
            if (ready < size.width) clipRect(left = maxOf(x, ready), right = maxOf(x, ready, end)) { drawPath(cache.path, c.ink, 0.28f, thin) }
            if (at > 0f) clipRect(right = minOf(x, end), top = -size.height, bottom = size.height * 2) { drawPath(cache.path, lit, 1f, thick) }
            // What can be moved has to be there at 0:00 too.
            if (at > 0f || movable) {
                val spot = Offset(x, cache.y(at))
                drawCircle(c.metal, (11f + 5f * grip).dp.toPx(), spot, alpha = 0.22f)
                drawCircle(c.ink, (4.5f + 2.5f * grip).dp.toPx(), spot)
                if (focused && !clicked) drawCircle(c.accent, 11.dp.toPx(), spot, style = Stroke(2.dp.toPx()))
            }
        }
        Times(shown, total)
    }
}

/** Apart from the rest, so that a moving finger changes only these words. */
@Composable
private fun Times(seconds: State<Int>, total: Int) {
    val c = StoreTheme.colors
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, Arrangement.SpaceBetween) {
        Text(TimeText.elapsed(seconds.value), style = StoreTheme.type.caption, color = c.inkMuted)
        Text(TimeText.elapsed(total), style = StoreTheme.type.caption, color = c.inkMuted)
    }
}

private class TunePath(private val tune: Tune?) {
    val path = Path()
    /** From the last note before a rest to the first one after it. */
    val rests = Path()
    private var w = 0f; private var h = 0f; private var pad = 0f

    fun fit(width: Float, height: Float, pad: Float) {
        if (width == w && height == h) return
        w = width; h = height; this.pad = pad
        path.reset(); rests.reset()
        val s = tune?.steps
        if (s == null) { path.moveTo(0f, h / 2); path.lineTo(w, h / 2); return }
        fun x(i: Int) = w * (i + 0.5f) / s.size
        fun y(i: Int) = h - pad - (h - 2 * pad) * s[i]
        var open = false; var last = -1
        for (i in s.indices) {
            if (s[i].isNaN()) { open = false; continue }
            if (last in 0 until i - 1) { val m = (x(last) + x(i)) / 2; rests.moveTo(x(last), y(last)); rests.cubicTo(m, y(last), m, y(i), x(i), y(i)) }
            last = i
            val next = i + 1 < s.size && !s[i + 1].isNaN()
            if (!open) { path.moveTo(x(i), y(i)); open = true; if (!next) path.lineTo(x(i) + 0.1f, y(i)) }
            // From height to height without a corner, never beyond either: the line may not invent notes.
            if (next) { val m = (x(i) + x(i + 1)) / 2; path.cubicTo(m, y(i), m, y(i + 1), x(i + 1), y(i + 1)) }
        }
    }

    /** Where the tune is at this moment; in a rest, where it was last. */
    fun y(at: Float): Float {
        val s = tune?.steps ?: return h / 2
        var i = (at * s.size).toInt().coerceIn(0, s.size - 1)
        while (i > 0 && s[i].isNaN()) i--
        return if (s[i].isNaN()) h / 2 else h - pad - (h - 2 * pad) * s[i]
    }
}
