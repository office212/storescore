package com.storescore.app.ui.visual

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.storescore.app.ui.theme.LocalReducedMotion
import com.storescore.app.ui.theme.Motion
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.theme.Veneer
import com.storescore.engine.model.Rng
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class FlowMode {
    /** Up to 30 frames a second. */
    Live,
    /** Dim lines on true black, 10 frames a second, the whole picture creeping a few pixels a minute. */
    Counter,
    /** One finished picture. Also used by itself when the person has turned animations off. */
    Still,
}

/** Frequency bands the field listens to. Shorter arrays are fine: missing bands rest. */
const val FLOW_BANDS = 6

/**
 * Wood grain that flows. Six strata, one per frequency band from bass at the bottom to air at the top, drift on slow
 * sums of sines. A band that has been present for a while makes its stratum swell and its grain glow. Rise takes over a second and
 * release several, so single beats cannot be seen: this shows the weather of the music, never the hits.
 *
 * [levels] returns 0..1 per band and is polled from the draw loop; it must not block. [woods] is a cover's palette, see [woods].
 */
@Composable
fun FlowField(
    levels: () -> FloatArray,
    mode: FlowMode,
    modifier: Modifier = Modifier,
    woods: List<Color>? = null,
) {
    val colors = StoreTheme.colors
    val still = mode == FlowMode.Still || LocalReducedMotion.current
    val counter = mode == FlowMode.Counter || colors.isCounter
    val source by rememberUpdatedState(levels)
    val field = remember { Field() }
    var clock by remember { mutableFloatStateOf(0f) }
    var onScreen by remember { mutableStateOf(true) }
    val owner = LocalLifecycleOwner.current

    val dark = colors.isDark
    val targets = remember(woods, dark) { strata(woods ?: DefaultWoods, dark) }
    val tones = targets.map { target ->
        animateColorAsState(target, if (still) tween(0) else tween(Motion.AMBIENT, easing = Motion.Drift), label = "stratum").value
    }

    if (!still && onScreen) LaunchedEffect(owner, counter) {
        // STARTED ends when the screen goes off or the app leaves the foreground, and the loop with it.
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = 0L
            val rest = if (counter) 95L else 28L
            while (true) {
                withFrameNanos { now ->
                    val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceIn(0f, 0.25f)
                    last = now
                    field.advance(dt, source())
                    clock = field.time.toFloat()
                }
                delay(rest)
            }
        }
    }

    Canvas(
        modifier.clipToBounds().clearAndSetSemantics { }
            .onGloballyPositioned { onScreen = !it.boundsInWindow().isEmpty },
    ) {
        clock // Reading the clock here redraws this canvas only; nothing recomposes.
        if (counter) with(field) { drawCounter() } else with(field) { drawStrata(tones, colors.background, colors.isDark) }
    }
}

private val DefaultWoods = listOf(Veneer.Malachite, Veneer.Verdigris, Veneer.Maple, Veneer.Brass, Veneer.Slate)

/**
 * Orders the woods so tone runs one way down the picture, like distance in a landscape: away from the background at the
 * foot, towards it at the top. Index 0 is the lowest stratum. Pale woods are smoked by night, or they would turn grey.
 */
private fun strata(woods: List<Color>, dark: Boolean): List<Color> {
    val toned = woods.map { w ->
        if (!dark) return@map w
        val warm = if (w.luminance() > 0.45f) lerp(w, Veneer.Brass, 0.45f) else w
        val k = if (w.luminance() > 0.05f) 0.66f else 1.25f
        Color(warm.red * k, warm.green * k, warm.blue * k)
    }
    val sorted = if (dark) toned.sortedByDescending { it.luminance() } else toned.sortedBy { it.luminance() }
    // Five woods, six strata: the second is cut between its neighbours.
    return List(FLOW_BANDS) { i -> if (i == 1) lerp(sorted[0], sorted[1], 0.5f) else sorted[(if (i == 0) 0 else i - 1).coerceAtMost(sorted.lastIndex)] }
}

private const val POINTS = 36
private const val GRAIN = 7
private const val MOTES = 34

internal class Field {
    /** Starts well into the flow, so the very first frame, and the still picture, is already composed. */
    var time = 41.0
        private set
    val level = FloatArray(FLOW_BANDS) { 0.35f }
    private val path = Path()
    private val fill = Path()
    // One row of heights per stratum edge, plus the lower border.
    private val edge = Array(FLOW_BANDS + 1) { FloatArray(POINTS + 1) }
    private val moteX = FloatArray(MOTES); private val moteRow = FloatArray(MOTES); private val moteSpeed = FloatArray(MOTES); private val moteSize = FloatArray(MOTES)

    init {
        val r = Rng(7)
        for (i in 0 until MOTES) {
            moteX[i] = r.nextFloat(); moteRow[i] = r.range(0.3f, FLOW_BANDS - 0.6f); moteSpeed[i] = r.range(0.004f, 0.012f); moteSize[i] = r.range(0.6f, 1.9f)
        }
    }

    fun advance(dt: Float, input: FloatArray) {
        time += dt
        for (i in level.indices) {
            val target = if (i < input.size && input[i].isFinite()) input[i].coerceIn(0f, 1f) else 0f
            val tau = if (target > level[i]) 1.6f else 4.5f
            level[i] += (target - level[i]) * (1f - exp(-dt / tau))
        }
    }

    /** Sum of slow sines, about -1..1. Periods are minutes long and unrelated, so the picture does not come round again. */
    private fun swell(x: Float, row: Int): Float {
        val t = time
        val a = sin(x * 2.1 + row * 0.9 + t * 0.047)
        val b = sin(x * 4.3 - row * 1.7 - t * 0.031 + 1.3)
        val c = sin(x * 7.9 + row * 2.3 + t * 0.071 + a)
        return (a * 0.58 + b * 0.30 + c * 0.12).toFloat()
    }

    private fun DrawScope.shape(top: Float, spread: Float) {
        for (row in 0..FLOW_BANDS) {
            // Row 0 is the top edge (air), the last is below the picture. Band 0 (bass) drives the lowest stratum.
            val band = (FLOW_BANDS - 1 - row).coerceIn(0, FLOW_BANDS - 1)
            val y0 = size.height * (top + spread * row / FLOW_BANDS)
            val amp = size.height * (0.045f + 0.060f * level[band]) * (1f + row * 0.10f)
            val lift = size.height * 0.05f * (level[band] - 0.35f)
            for (p in 0..POINTS) edge[row][p] = y0 - lift + amp * swell(p / POINTS.toFloat() * 2.4f, row)
        }
    }

    private fun DrawScope.trace(target: Path, row: Int, between: Float) {
        target.rewind()
        val a = edge[row]; val b = edge[(row + 1).coerceAtMost(FLOW_BANDS)]
        val step = size.width / POINTS
        var px = 0f; var py = a[0] + (b[0] - a[0]) * between
        target.moveTo(px, py)
        for (p in 1..POINTS) {
            val x = p * step; val y = a[p] + (b[p] - a[p]) * between
            target.quadraticTo(px, py, (px + x) / 2, (py + y) / 2)
            px = x; py = y
        }
        target.lineTo(px, py)
    }

    fun DrawScope.drawStrata(tones: List<Color>, background: Color, dark: Boolean) {
        shape(0.16f, 0.94f)
        drawRect(background)
        val hair = 0.8.dp.toPx()
        val light = if (dark) Color(0xFFFFE6B8) else Color.White
        val shade = if (dark) Color.Black else Color(0xFF17322B)
        for (row in 0 until FLOW_BANDS) {
            val tone = tones[FLOW_BANDS - 1 - row]
            trace(fill, row, 0f)
            fill.lineTo(size.width, size.height); fill.lineTo(0f, size.height); fill.close()
            val y = size.height * (0.10f + 0.94f * row / FLOW_BANDS)
            drawPath(fill, Brush.linearGradient(listOf(lerp(tone, light, 0.16f), tone, lerp(tone, shade, 0.34f)), Offset(size.width * 0.2f, y), Offset(size.width * 0.8f, y + size.height * 0.42f)))
            val glow = level[FLOW_BANDS - 1 - row]
            for (g in 1 until GRAIN) {
                val f = g / GRAIN.toFloat()
                trace(path, row, f * f * 0.5f + f * 0.5f)
                drawPath(path, if (g % 2 == 0) light else shade, alpha = (0.10f + 0.22f * glow) * (1f - f * 0.55f), style = Stroke(hair, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            // The lit edge of the veneer.
            trace(path, row, 0f)
            drawPath(path, light, alpha = 0.22f + 0.28f * glow, style = Stroke(hair * 1.3f))
        }
        motes(if (dark) Color(0xFFF3CF86) else Color(0xFFFFF7E2), if (dark) 0.75f else 0.9f, MOTES)
    }

    /** Brass dust carried along the grain. */
    private fun DrawScope.motes(color: Color, strength: Float, count: Int) {
        for (i in 0 until count) {
            val x = ((moteX[i] + time * moteSpeed[i]) % 1.0).toFloat()
            val row = moteRow[i].toInt(); val f = moteRow[i] - row
            val p = x * POINTS; val k = p.toInt().coerceAtMost(POINTS - 1); val q = p - k
            val a = edge[row][k] + (edge[row][k + 1] - edge[row][k]) * q
            val b = edge[row + 1][k] + (edge[row + 1][k + 1] - edge[row + 1][k]) * q
            // Fade in and out at the sides, and breathe very slowly.
            val fade = sin(x * PI).toFloat() * (0.6f + 0.4f * sin(time * 0.21 + i * 1.7).toFloat())
            val glow = 0.45f + 0.55f * level[(FLOW_BANDS - 1 - row).coerceAtLeast(0)]
            drawCircle(color, moteSize[i].dp.toPx(), Offset(x * size.width, a + (b - a) * f), alpha = (strength * fade * glow).coerceIn(0f, 1f))
        }
    }

    fun DrawScope.drawCounter() {
        shape(0.22f, 0.66f)
        drawRect(Color.Black)
        // One full loop takes about nine minutes, so no pixel stays lit under a line.
        val dx = (sin(time * 2 * PI / 540) * 10.dp.toPx()).toFloat(); val dy = (sin(time * 2 * PI / 410) * 10.dp.toPx()).toFloat()
        drawContext.transform.translate(dx, dy)
        for (row in 0 until FLOW_BANDS) for (g in 0 until 3) {
            val glow = level[FLOW_BANDS - 1 - row]
            trace(path, row, g / 3f)
            drawPath(path, Color(0xFFB08B4C), alpha = (0.22f + 0.30f * glow) * (1f - g * 0.28f), style = Stroke(1.dp.toPx()))
        }
        motes(Color(0xFFB08B4C), 0.4f, MOTES / 2)
        drawContext.transform.translate(-dx, -dy)
    }
}
