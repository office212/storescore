package com.storescore.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.storescore.app.R
import com.storescore.app.core.Tune
import com.storescore.app.core.Tunes
import com.storescore.app.ui.theme.LocalReducedMotion
import com.storescore.app.ui.theme.Motion
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.visual.CoverCache
import com.storescore.engine.model.PieceRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The tune of [request], or null until it has been read from the composed notes. */
@Composable
fun rememberTune(tunes: Tunes, request: PieceRequest?): Tune? = produceState(request?.let { if (CoverCache.atOnce) tunes.of(it) else tunes.peek(it) }, request) {
    value = request?.let { tunes.peek(it) ?: withContext(Dispatchers.Default) { runCatching { tunes.of(it) }.getOrNull() } }
}.value

/**
 * Track time, drawn as the melody itself: this is how the leading voice rises and falls from the first second to the last, barely visible where it rests.
 * The part already heard is lit. [rendered] dims what is not composed yet in very long pieces.
 */
@Composable
fun MelodyLine(tune: Tune?, played: () -> Float, elapsedText: String, totalText: String, modifier: Modifier = Modifier, height: Dp = 56.dp, rendered: () -> Float = { 1f }) = TapeDirection {
    val c = StoreTheme.colors
    val label = stringResource(R.string.cmp_playback_position)
    val quiet = LocalReducedMotion.current
    val drawn = remember { Animatable(if (tune != null) 1f else 0f) }
    LaunchedEffect(tune != null) { if (tune != null) { if (quiet) drawn.snapTo(1f) else drawn.animateTo(1f, tween(Motion.SLOW * 2, easing = Motion.Settle)) } }
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {
        contentDescription = label; stateDescription = "$elapsedText / $totalText"
        progressBarRangeInfo = ProgressBarRangeInfo(played().coerceIn(0f, 1f), 0f..1f)
    }) {
        val cache = remember(tune) { TunePath(tune) }
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val at = played().coerceIn(0f, 1f); val x = at * size.width
            val ready = rendered().coerceIn(0f, 1f) * size.width
            cache.fit(size.width, size.height, 5.dp.toPx())
            val lit = if (c.isDark) c.metal else c.accent
            val thin = Stroke(1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round); val thick = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val end = size.width * drawn.value
            clipRect(right = end) { drawPath(cache.rests, c.ink, 0.32f, thin) }
            clipRect(left = x, right = maxOf(x, minOf(end, ready))) { drawPath(cache.path, c.ink, if (c.isDark) 0.70f else 0.85f, thin) }
            if (ready < size.width) clipRect(left = maxOf(x, ready), right = maxOf(x, ready, end)) { drawPath(cache.path, c.ink, 0.28f, thin) }
            if (at > 0f) {
                clipRect(right = minOf(x, end), top = -size.height, bottom = size.height * 2) { drawPath(cache.path, lit, 1f, thick) }
                val y = cache.y(at)
                drawCircle(c.metal, 11.dp.toPx(), Offset(x, y), alpha = 0.22f)
                drawCircle(c.ink, 4.5.dp.toPx(), Offset(x, y))
            }
        }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, Arrangement.SpaceBetween) {
            Text(elapsedText, style = StoreTheme.type.caption, color = c.inkMuted)
            Text(totalText, style = StoreTheme.type.caption, color = c.inkMuted)
        }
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
