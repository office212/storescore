package com.storescore.app.ui.visual

import android.graphics.Bitmap
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.storescore.app.ui.theme.LocalReducedMotion
import com.storescore.app.ui.theme.Motion
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.theme.world
import com.storescore.engine.model.Rng
import com.storescore.engine.model.StyleCategory
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Frequency bands the light listens to, bass first. Shorter arrays are fine: missing bands rest. */
const val LIGHT_BANDS = 6

/**
 * Light falling through the genre's window onto the wall, the background of every important screen. Shadows sway, water moves, and dust drifts through
 * the beam. Low notes widen the glow on the wall, middle ones stir the air, high ones make the dust glitter. Rise takes over a second and release
 * several, so single beats cannot be seen: this shows the weather of the music, never the hits.
 *
 * [levels] returns 0..1 per band and is polled from the draw loop; it must not block. Null gives one finished picture that stands still, as does a
 * phone whose animations are turned off. Without [playing] the air comes to rest after a while. Text may stand above [calmTop] and below [calmBottom],
 * measured from the top edge: the light is dimmed there.
 */
@Composable
fun LightField(
    category: StyleCategory,
    seed: Long,
    modifier: Modifier = Modifier,
    levels: (() -> FloatArray)? = null,
    playing: Boolean = true,
    calmTop: Dp? = null,
    calmBottom: Dp? = null,
    /** On a wide page: the light falls on the half where reading starts, because the controls are on the other one. */
    atStart: Boolean = false,
) {
    LocalContext.current.let { c -> remember(c) { LightTextures.attach(c); true } }
    val quiet = LocalReducedMotion.current
    Crossfade(category to seed, modifier.clipToBounds().clearAndSetSemantics { }, if (quiet) snap() else tween(Motion.AMBIENT, easing = Motion.Drift), "light") { (c, s) ->
        Wall(c, s, if (quiet) null else levels, playing, calmTop, calmBottom, atStart)
    }
}

@Composable
private fun Wall(category: StyleCategory, seed: Long, levels: (() -> FloatArray)?, playing: Boolean, calmTop: Dp?, calmBottom: Dp?, atStart: Boolean) {
    val day = !StoreTheme.colors.isDark
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val hebrew = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language in setOf("iw", "he")
    val density = LocalDensity.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    val view = remember(category, seed, day, rtl, hebrew, calmTop, calmBottom, atStart, size, density) {
        val world = category.world; val r = Rng(seed)
        val unit = min(size.width.toFloat(), size.height * 0.95f).coerceAtLeast(1f)
        val top = calmTop?.let { with(density) { it.toPx() } / unit } ?: LightView.NO_TOP
        val bottom = calmBottom?.let { with(density) { it.toPx() } / unit } ?: LightView.NO_BOTTOM
        // The light fills what the text leaves free.
        val room = if (calmBottom == null) size.height / unit else bottom
        val fit = (room / 0.95f).coerceIn(0.5f, 1.12f)
        LightView(
            world, if (day) world.day else world.night, day, seed = r.range(0f, 60f), flip = rtl, hebrew = hebrew,
            centre = if (calmBottom == null) room * 0.42f else room * 0.46f, zoom = 1.02f * fit * r.range(0.94f, 1.12f), spread = fit.coerceAtLeast(0.8f),
            tilt = r.range(0.30f, 0.50f), calmTop = top, calmBottom = bottom, across = if (atStart) size.width / unit * 0.74f else 0.5f,
        )
    }
    val air = remember { Air() }
    var clock by remember { mutableFloatStateOf(0f) }
    var onScreen by remember { mutableStateOf(true) }
    val source by rememberUpdatedState(levels)
    val sounding by rememberUpdatedState(playing)
    val owner = LocalLifecycleOwner.current

    if (levels != null && onScreen) LaunchedEffect(owner, playing) {
        // STARTED ends when the screen goes off or the app leaves the foreground, and the loop with it.
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = 0L; var idle = 0f
            while (idle < REST_AFTER) {
                withFrameNanos { now ->
                    val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceIn(0f, 0.25f)
                    last = now
                    if (!sounding) idle += dt
                    air.advance(dt * ((REST_AFTER - idle) / 5f).coerceIn(0f, 1f), if (sounding) source?.invoke() ?: NoSound else NoSound)
                    clock = air.time
                }
                delay(if (sounding) 26L else 60L)
            }
        }
    }

    Box(Modifier.fillMaxSize().onSizeChanged { size = it }.onGloballyPositioned { onScreen = !it.boundsInWindow().isEmpty }) {
        if (size.width == 0 || size.height == 0) return@Box
        if (levels != null) air.fill(view)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Shaded(view, moving = levels != null) { clock; if (levels != null) air.fill(view) }
        else Painted(view, air, levels != null) { clock }
    }
}

private val NoSound = FloatArray(LIGHT_BANDS)
private const val REST_AFTER = 24f

/** Moving light is computed at about half the screen's resolution: it is soft anyway, and a weak phone has a quarter of the work. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Shaded(view: LightView, moving: Boolean, update: () -> Unit) {
    val program = remember(view.world.kind) { LightProgram.compile(view.world.kind) }
    val brush = remember(program) { ShaderBrush(program) }
    val scale = if (moving) (1.35f / LocalDensity.current.density).coerceIn(0.3f, 1f) else 1f
    Canvas(Modifier.layout { m, c ->
        val w = c.maxWidth; val h = c.maxHeight
        val p = m.measure(Constraints.fixed(ceil(w * scale).toInt(), ceil(h * scale).toInt()))
        layout(w, h) {
            if (scale == 1f) p.place(0, 0)
            else p.placeWithLayer(0, 0) { scaleX = 1 / scale; scaleY = 1 / scale; transformOrigin = TransformOrigin(0f, 0f); compositingStrategy = CompositingStrategy.Offscreen }
        }
    }) {
        update()
        LightProgram.set(program, view, size.width, size.height)
        drawRect(brush)
    }
}

/** Without a programmable graphics chip: a small painting every second and a half, each fading into the next, and dust on top at full rate. */
@Composable
private fun Painted(view: LightView, air: Air, moving: Boolean, clock: () -> Unit) {
    var from by remember { mutableStateOf<Bitmap?>(null) }
    var to by remember { mutableStateOf<Bitmap?>(null) }
    var since by remember { mutableFloatStateOf(0f) }
    var span by remember { mutableFloatStateOf(1f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(view, size, moving) {
        if (size.width == 0) return@LaunchedEffect
        val painter = LightPainter()
        val w = if (moving) 132 else 300; val h = (w * size.height.toFloat() / size.width).roundToInt()
        val pixels = IntArray(w * h)
        while (true) {
            // Aim at where the air will be when this picture is fully shown.
            val lead = if (to == null || !moving) 0f else 1.5f
            air.fill(view); view.time += lead
            val next = withContext(Dispatchers.Default) { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { painter.paint(view, w, h, false, pixels); it.setPixels(pixels, 0, w, 0, 0, w, h) } }
            from = to; to = next; since = air.time; span = 1.4f
            if (!moving) return@LaunchedEffect
            delay(1500)
        }
    }
    val shade = view.palette.shade
    Canvas(Modifier.fillMaxSize().onSizeChanged { size = it }) {
        clock()
        drawRect(shade)
        val whole = IntSize(this.size.width.roundToInt(), this.size.height.roundToInt())
        fun picture(b: Bitmap, alpha: Float) = drawImage(b.asImageBitmap(), IntOffset.Zero, IntSize(b.width, b.height), IntOffset.Zero, whole, alpha = alpha, filterQuality = FilterQuality.Medium)
        from?.let { picture(it, 1f) }
        to?.let { picture(it, if (from == null) 1f else ((air.time - since) / span).coerceIn(0f, 1f)) }
        with(air) { dust(if (view.day) Color.White else view.palette.light, view.flip) }
    }
}

/** The air of the room: how long it has moved, and how loud each band has been lately. */
internal class Air {
    var time = 41f
        private set
    private var flow = 41f
    val level = FloatArray(LIGHT_BANDS) { 0.45f }

    fun advance(dt: Float, input: FloatArray) {
        for (i in level.indices) {
            val target = if (i < input.size && input[i].isFinite()) input[i].coerceIn(0f, 1f) else 0f
            val tau = if (target > level[i]) 1.6f else 4.5f
            level[i] += (target - level[i]) * (1f - exp(-dt / tau))
        }
        val body = (level[2] + level[3]) / 2; val top = (level[4] + level[5]) / 2
        // Speeds follow the smoothed music, so the current quickens and calms down without a jump.
        time += dt * (0.75f + 0.75f * body)
        flow += dt * (0.5f + 1.6f * body + 1.2f * top)
    }

    fun fill(v: LightView) {
        v.time = time; v.flow = flow
        v.bass = level[0] * 0.6f + level[1] * 0.4f; v.mid = (level[2] + level[3]) / 2; v.high = (level[4] + level[5]) / 2
    }

    fun DrawScope.dust(color: Color, flip: Boolean) {
        val high = (level[4] + level[5]) / 2; val px = density
        for (i in 0 until 44) {
            val h = i * 0.6180340f % 1f; val k = i * 0.7548777f % 1f; val z = i * 0.5698403f % 1f
            val x = (h + flow * (0.004f + 0.004f * z) + 0.02f * sin(time * 0.21f + i)) % 1f; val y = (k + flow * (0.006f + 0.005f * z)) % 1f
            // Specks are seen in the beam, which runs from the top reading end to the bottom reading start.
            val inBeam = (1f - kotlin.math.abs((1f - x) - y * 0.75f) * 1.9f).coerceIn(0f, 1f)
            val a = (0.08f + 0.85f * inBeam) * (0.55f + 0.45f * sin(time * 0.6f + i * 2.4f)) * (0.35f + 0.65f * high) * sin(y * 3.1416f)
            drawCircle(color, (0.5f + 1.3f * z * z) * px, Offset((if (flip) 1f - x else x) * size.width, y * size.height), alpha = a.coerceIn(0f, 1f))
        }
    }
}
