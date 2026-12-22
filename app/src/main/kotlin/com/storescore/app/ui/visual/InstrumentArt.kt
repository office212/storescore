package com.storescore.app.ui.visual

import android.content.Context
import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.PathParser
import com.storescore.app.R
import com.storescore.app.ui.theme.LightPalette
import com.storescore.app.ui.theme.Motion
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.theme.world
import com.storescore.engine.model.InstrumentCategory
import com.storescore.engine.model.StyleCategory

/** One part of a drawing. Tones: b body, n neck and fittings, k opening, s string or edge of light. */
internal class Layer(val tone: Char, val width: Float, val path: Path)

/** Our instruments, drawn on a grid of 100 by 120 and standing on 114. Made by docs/design/instruments.py. */
internal object InstrumentDrawings {
    private var lines: Map<String, String> = emptyMap()
    private var names: Map<String, String> = emptyMap()
    private val parsed = HashMap<String, List<Layer>>()

    @Synchronized fun load(context: Context) {
        if (lines.isNotEmpty()) return
        val (art, map) = context.resources.openRawResource(R.raw.instruments).bufferedReader().use { it.readText() }.split("\n--\n")
        names = map.lineSequence().filter { it.isNotBlank() }.associate { it.substringBefore(' ') to it.substringAfter(' ') }
        lines = art.lineSequence().associate { it.substringBefore('\t') to it.substringAfter('\t') }
    }

    /** The drawing for an instrument: its own, that of its nearest relative ("oud_soft" is an oud), or the plainest of its family. */
    fun nameOf(id: String, family: InstrumentCategory?): String {
        var key = id
        while (true) {
            names[key]?.let { return it }
            if ('_' !in key) break
            key = key.substringBeforeLast('_')
        }
        return when (family) {
            InstrumentCategory.PIANO_KEYS -> "grand"; InstrumentCategory.STRINGS -> "violin"; InstrumentCategory.EASTERN_STRINGS -> "oud"; InstrumentCategory.WINDS -> "flute"
            InstrumentCategory.BRASS -> "trumpet"; InstrumentCategory.GUITAR_PLUCKED -> "guitar"; InstrumentCategory.BASS -> "ebass"; InstrumentCategory.DRUMS -> "drumkit"
            InstrumentCategory.EASTERN_PERCUSSION -> "darbuka"; InstrumentCategory.SYNTH_PADS -> "synth"; InstrumentCategory.CHOIR -> "choir"; InstrumentCategory.BELLS_MALLETS -> "vibraphone"
            InstrumentCategory.WORLD, null -> "koto"
        }
    }

    /** How tall a drawing stands beside the others. Relatives look alike, and their size is what tells them apart. */
    fun stature(name: String): Float = when (name) { "violin", "kemence", "rebab" -> 0.76f; "viola" -> 0.86f; "ukulele", "mandolin", "cumbus" -> 0.84f; "piccolo", "ocarina", "whistle", "zills" -> 0.8f; else -> 1f }

    fun known(id: String): Boolean { var k = id; while (k !in names) { if ('_' !in k) return false; k = k.substringBeforeLast('_') }; return true }

    @Synchronized fun layers(name: String): List<Layer> = parsed.getOrPut(name) {
        lines.getValue(name).split('\t').map { l ->
            Layer(l[0], l.substring(1, l.indexOf(' ')).toFloat(), PathParser.createPathFromPathData(l.substring(l.indexOf(' ') + 1))!!.asComposePath())
        }
    }
}

/** Colours of one instrument: in the light, or waiting in the shade. */
internal class InstrumentInk(val bodyTop: Color, val bodyFoot: Color, val neckTop: Color, val neckFoot: Color, val hole: Color, val string: Color)

private val Umber = Color(0xFF6B2A12)
internal fun lit(p: LightPalette, day: Boolean) =
    if (day) InstrumentInk(lerp(p.glow, Umber, 0.12f), lerp(lerp(p.glow, p.shade, 0.35f), Umber, 0.42f), lerp(lerp(p.shade, Umber, 0.55f), Color.Black, 0.30f), lerp(lerp(p.shade, Umber, 0.45f), Color.Black, 0.62f), lerp(p.shade, Color.Black, 0.84f), lerp(p.light, p.glow, 0.15f))
    else InstrumentInk(lerp(p.light, Color.White, 0.30f), p.glow, lerp(p.glow, p.shade, 0.30f), lerp(p.glow, p.shade, 0.72f), p.shade, lerp(p.light, Color.White, 0.55f))

/** At rest: the same wood and brass outside the beam. Dimmer than the chosen ones, never grey. */
internal fun unlit(p: LightPalette, day: Boolean): InstrumentInk {
    val l = lit(p, day); val room = if (day) p.bounce else p.shade
    return if (day) InstrumentInk(lerp(l.bodyTop, room, 0.30f), lerp(l.bodyFoot, room, 0.28f), lerp(l.neckTop, room, 0.22f), lerp(l.neckFoot, room, 0.18f), lerp(l.hole, room, 0.12f), l.string)
    else InstrumentInk(lerp(lerp(p.light, p.glow, 0.62f), Umber, 0.18f), lerp(p.glow, Umber, 0.50f), lerp(p.glow, Umber, 0.62f), lerp(lerp(p.glow, Umber, 0.85f), Color.Black, 0.30f), lerp(room, Color.Black, 0.2f), lerp(p.light, Umber, 0.12f))
}

private fun mix(a: InstrumentInk, b: InstrumentInk, t: Float) = if (t <= 0f) a else if (t >= 1f) b else
    InstrumentInk(lerp(a.bodyTop, b.bodyTop, t), lerp(a.bodyFoot, b.bodyFoot, t), lerp(a.neckTop, b.neckTop, t), lerp(a.neckFoot, b.neckFoot, t), lerp(a.hole, b.hole, t), lerp(a.string, b.string, t))

private const val W = 100f
private const val H = 120f

/**
 * An instrument as an object standing in the room. Choosing it turns the light on: it warms up, a pool of light opens behind it and it throws a
 * shadow away from the window. [stage] draws pool and shadow, for the large ones on a shelf.
 */
@Composable
fun InstrumentArt(id: String, family: InstrumentCategory?, modifier: Modifier = Modifier, on: Boolean = true, stage: Boolean = false, light: StyleCategory? = null) {
    val context = LocalContext.current
    val colors = StoreTheme.colors
    val category = light ?: com.storescore.app.ui.theme.LocalLight.current
    val glow by animateFloatAsState(if (on) 1f else 0f, Motion.spec(Motion.SLOW), label = "lamp")
    val name = remember(id, family) { InstrumentDrawings.load(context); InstrumentDrawings.nameOf(id, family) }
    val layers = remember(name) { InstrumentDrawings.layers(name) }
    val palette = if (colors.isDark) category.world.night else category.world.day
    val inks = remember(palette, colors.isDark, colors.isCounter) { unlit(palette, !colors.isDark) to lit(palette, !colors.isDark) }
    Canvas(modifier.aspectRatio(W / H)) {
        val k = size.height / H; val tall = InstrumentDrawings.stature(name)
        if (stage && glow > 0f) {
            val c = Offset(size.width / 2, size.height * 0.56f); val r = size.height * 0.74f
            val pool = if (colors.isDark) palette.glow.copy(alpha = 0.55f) else lerp(palette.light, palette.glow, 0.25f)
            drawCircle(Brush.radialGradient(listOf(pool, pool.copy(alpha = pool.alpha * 0.45f), pool.copy(alpha = 0f)), c, r), r, c, alpha = glow)
            withTransform({ scale(tall, tall, Offset(size.width / 2, 114f * k)) }) { shadow(layers, k, if (colors.isDark) Color.Black.copy(alpha = 0.50f * glow) else lerp(palette.shade, Color.Black, 0.35f).copy(alpha = 0.55f * glow)) }
        }
        withTransform({ scale(k, k, Offset.Zero); scale(tall, tall, Offset(W / 2, 114f)) }) { figure(layers, mix(inks.first, inks.second, glow)) }
    }
}

/** The outline laid down on the floor, away from the light. */
private fun DrawScope.shadow(layers: List<Layer>, k: Float, color: Color) = drawIntoCanvas { canvas ->
    canvas.saveLayer(Rect(-size.width, -size.height, size.width * 2, size.height * 1.3f), Paint().apply { alpha = color.alpha })
    canvas.scale(k, k)
    val foot = 114f; val lean = 0.95f; val flat = 0.42f
    canvas.concat(Matrix().apply { values[Matrix.ScaleY] = flat; values[Matrix.SkewX] = lean; values[Matrix.TranslateX] = -lean * foot; values[Matrix.TranslateY] = foot * (1 - flat) })
    val paint = Paint().apply { this.color = color.copy(alpha = 1f); strokeCap = StrokeCap.Round; strokeJoin = StrokeJoin.Round }
    // Older versions cannot blur on the graphics chip and would drop the shadow altogether.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) paint.asFrameworkPaint().maskFilter = BlurMaskFilter(2.6f, BlurMaskFilter.Blur.NORMAL)
    for (l in layers) if (l.tone == 'b' || l.tone == 'n') {
        paint.style = if (l.width > 0f) androidx.compose.ui.graphics.PaintingStyle.Stroke else androidx.compose.ui.graphics.PaintingStyle.Fill
        paint.strokeWidth = l.width
        canvas.drawPath(l.path, paint)
    }
    canvas.restore()
}

private fun DrawScope.figure(layers: List<Layer>, ink: InstrumentInk) {
    val body = Brush.linearGradient(listOf(ink.bodyTop, ink.bodyFoot), Offset(80f, 0f), Offset(20f, H))
    val neck = Brush.linearGradient(listOf(ink.neckTop, ink.neckFoot), Offset(80f, 0f), Offset(20f, H))
    for (l in layers) {
        val style = if (l.width > 0f) Stroke(l.width, cap = StrokeCap.Round, join = StrokeJoin.Round) else androidx.compose.ui.graphics.drawscope.Fill
        when (l.tone) {
            'b' -> drawPath(l.path, body, style = style)
            'n' -> drawPath(l.path, neck, style = style)
            'k' -> drawPath(l.path, ink.hole, style = style)
            else -> drawPath(l.path, ink.string, style = style)
        }
    }
}
