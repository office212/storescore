package com.storescore.app.ui.visual

import android.util.LruCache
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.theme.Veneer
import com.storescore.engine.model.Rng
import com.storescore.engine.model.StyleCategory
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Identity of a cover. The category decides the pattern, the seed decides cut, scale and woods. Same key, same picture, always. */
@Immutable
data class CoverKey(val category: StyleCategory, val seed: Long) {
    /** For things known by a stable id, such as a style or a preset. */
    constructor(category: StyleCategory, id: String) : this(category, Rng.derive(0x53746F7265L, id))
}

/**
 * An inlaid panel: flat pieces of veneer cut to fit, each with its own grain, joined by a fine seam.
 * Rendered once into a bitmap and then only copied, so long lists stay cheap.
 */
@Composable
fun CoverArt(key: CoverKey, modifier: Modifier = Modifier, shape: Shape = com.storescore.app.ui.theme.Shape.small) {
    val colors = StoreTheme.colors
    val dim = when { colors.isCounter -> 0.62f; colors.isDark -> 0.12f; else -> 0f }
    Box(modifier.clip(shape).drawWithCache {
        val image = CoverCache.get(key, size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1), density)
        onDrawBehind {
            drawImage(image)
            if (dim > 0f) drawRect(Color.Black, alpha = dim)
        }
    })
}

/** The five woods a cover with this key uses, from ground to spark. The flow field borrows them, so the room matches the music. */
fun CoverKey.woods(): List<Color> = palettes(category).let { it[Rng(Rng.derive(seed, "woods")).nextInt(it.size)] }

/** Draws the cover outside Compose UI, for the widget, the notification and lock screen artwork. */
fun renderCover(key: CoverKey, width: Int, height: Int, density: Float = 2f): ImageBitmap {
    val bitmap = ImageBitmap(width, height)
    CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, Canvas(bitmap), Size(width.toFloat(), height.toFloat())) { inlay(key) }
    return bitmap
}

private object CoverCache {
    private data class Entry(val key: CoverKey, val w: Int, val h: Int)
    private val cache = object : LruCache<Entry, ImageBitmap>(24 * 1024) {
        override fun sizeOf(key: Entry, value: ImageBitmap) = max(1, value.width * value.height / 256)
    }

    fun get(key: CoverKey, w: Int, h: Int, density: Float): ImageBitmap {
        val e = Entry(key, w, h)
        return cache.get(e) ?: renderCover(key, w, h, density).also { cache.put(e, it) }
    }
}

private fun palettes(c: StyleCategory): List<List<Color>> = with(Veneer) {
    when (c) {
        StyleCategory.CAFE -> listOf(listOf(Walnut, Maple, Chestnut, Bone, Brass), listOf(Ebony, Chestnut, Maple, Bone, Saffron), listOf(Maple, Walnut, Bone, Rosewood, Malachite), listOf(Rosewood, Rose, Walnut, Bone, Brass))
        StyleCategory.RETAIL -> listOf(listOf(Ebony, Bone, Rose, Slate, Coral), listOf(Bone, Ebony, Mist, Lapis, Brass), listOf(Plum, Rose, Bone, Ebony, Saffron), listOf(Slate, Bone, Sage, Ebony, Coral))
        StyleCategory.SPA -> listOf(listOf(Verdigris, Mist, Sage, Bone, Malachite), listOf(Mist, Bone, Verdigris, Slate, Maple), listOf(Sage, Bone, Verdigris, Malachite, Rose), listOf(Slate, Verdigris, Mist, Bone, Brass))
        StyleCategory.HOTEL -> listOf(listOf(Malachite, Brass, Ebony, Bone, Maple), listOf(Lapis, Bone, Slate, Brass, Rose), listOf(Rosewood, Maple, Ebony, Brass, Bone), listOf(Plum, Rose, Ebony, Brass, Bone))
        StyleCategory.OFFICE -> listOf(listOf(Mist, Bone, Slate, Lapis, Brass), listOf(Sage, Bone, Malachite, Slate, Saffron), listOf(Bone, Mist, Maple, Slate, Coral), listOf(Slate, Mist, Lapis, Bone, Saffron))
        StyleCategory.KIDS -> listOf(listOf(Bone, Coral, Saffron, Verdigris, Lapis), listOf(Mist, Saffron, Coral, Bone, Malachite), listOf(Maple, Verdigris, Coral, Lapis, Bone), listOf(Rose, Saffron, Lapis, Bone, Verdigris))
        StyleCategory.MIDDLE_EASTERN -> listOf(listOf(Lapis, Bone, Verdigris, Brass, Ebony), listOf(Rosewood, Maple, Ebony, Brass, Bone), listOf(Malachite, Bone, Brass, Ebony, Maple), listOf(Walnut, Bone, Saffron, Rosewood, Ebony))
        StyleCategory.HASIDIC -> listOf(listOf(Ebony, Brass, Saffron, Bone, Lapis), listOf(Lapis, Saffron, Maple, Bone, Brass), listOf(Rosewood, Saffron, Maple, Bone, Ebony), listOf(Slate, Brass, Bone, Saffron, Ebony))
        StyleCategory.MEDITERRANEAN -> listOf(listOf(Mist, Lapis, Verdigris, Bone, Saffron), listOf(Bone, Lapis, Mist, Verdigris, Coral), listOf(Rose, Lapis, Slate, Mist, Saffron), listOf(Maple, Malachite, Verdigris, Bone, Coral))
        StyleCategory.JAZZ -> listOf(listOf(Ebony, Rosewood, Brass, Slate, Bone), listOf(Lapis, Ebony, Coral, Mist, Saffron), listOf(Plum, Ebony, Rose, Brass, Bone), listOf(Malachite, Ebony, Saffron, Verdigris, Bone))
        StyleCategory.CLASSICAL -> listOf(listOf(Bone, Walnut, Maple, Chestnut, Brass), listOf(Malachite, Maple, Bone, Verdigris, Brass), listOf(Lapis, Bone, Mist, Slate, Brass), listOf(Ebony, Maple, Chestnut, Walnut, Bone))
        StyleCategory.LOFI -> listOf(listOf(Plum, Rose, Coral, Slate, Saffron), listOf(Slate, Rose, Mist, Plum, Coral), listOf(Lapis, Verdigris, Rose, Slate, Saffron), listOf(Walnut, Coral, Rose, Plum, Maple))
        StyleCategory.ELECTRONIC -> listOf(listOf(Ebony, Verdigris, Slate, Mist, Coral), listOf(Lapis, Mist, Ebony, Verdigris, Saffron), listOf(Slate, Coral, Ebony, Mist, Bone), listOf(Malachite, Mist, Ebony, Verdigris, Saffron))
        StyleCategory.ACOUSTIC -> listOf(listOf(Chestnut, Maple, Ebony, Walnut, Bone), listOf(Maple, Chestnut, Ebony, Malachite, Brass), listOf(Walnut, Chestnut, Ebony, Maple, Bone), listOf(Sage, Maple, Walnut, Bone, Brass))
        StyleCategory.WORLD -> listOf(listOf(Coral, Bone, Ebony, Saffron, Malachite), listOf(Bone, Rosewood, Saffron, Ebony, Verdigris), listOf(Saffron, Lapis, Bone, Rosewood, Ebony), listOf(Verdigris, Ebony, Bone, Coral, Maple))
        StyleCategory.SEASONAL -> listOf(listOf(Malachite, Bone, Rosewood, Sage, Brass), listOf(Lapis, Bone, Mist, Slate, Brass), listOf(Rosewood, Bone, Maple, Malachite, Brass), listOf(Mist, Lapis, Bone, Verdigris, Brass))
    }
}

/** Works in a 100 x 100 space, scaled to cover the panel. */
private class Bench(private val scope: DrawScope, private val rng: Rng, private val coarse: Boolean) {
    private val whole = Rect(-30f, -30f, 130f, 130f)

    fun ground(color: Color, angle: Float) = cut(Path().apply { addRect(whole) }, color, angle)

    /** Lays one piece: colour with a slight natural tone shift, grain along [angle] degrees, seam around it. */
    fun cut(path: Path, color: Color, angle: Float = 0f, seam: Boolean = true) {
        val tone = rng.range(-0.06f, 0.06f)
        val wood = if (tone > 0) lerp(color, Color.White, tone) else lerp(color, Color.Black, -tone)
        scope.drawPath(path, wood)
        val b = path.getBounds().intersect(whole)
        if (b.width > 1f && b.height > 1f) scope.clipPath(path) { grain(b, wood, angle) }
        if (seam) scope.drawPath(path, Color(0xFF0E0C0A), alpha = 0.42f, style = Stroke(if (coarse) 0.9f else 0.45f))
    }

    private fun DrawScope.grain(b: Rect, wood: Color, angle: Float) {
        val a = angle * PI.toFloat() / 180f
        val ux = cos(a); val uy = sin(a)
        val half = (abs(b.width * ux) + abs(b.height * uy)) / 2 + 2f
        val across = (abs(b.width * uy) + abs(b.height * ux)) / 2 + 2f
        val dark = wood.luminance() < 0.12f
        val line = if (dark) Color(0xFFFFE9C8) else Color(0xFF1A0F08)
        val step = if (coarse) 4.5f else 1.9f
        var d = -across
        while (d < across) {
            val drift = rng.range(-1.2f, 1.2f)
            val cx = b.center.x - uy * d; val cy = b.center.y + ux * d
            drawLine(
                line, Offset(cx - ux * half, cy - uy * half), Offset(cx + ux * half - uy * drift, cy + uy * half + ux * drift),
                strokeWidth = rng.range(0.15f, if (coarse) 0.8f else 0.65f), alpha = rng.range(0.03f, if (dark) 0.10f else 0.17f),
            )
            d += step * rng.range(0.5f, 1.5f)
        }
    }
}

private fun poly(vararg xy: Float) = Path().apply {
    moveTo(xy[0], xy[1])
    for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
    close()
}
private fun box(l: Float, t: Float, w: Float, h: Float) = Path().apply { addRect(Rect(l, t, l + w, t + h)) }
private fun disc(cx: Float, cy: Float, r: Float) = Path().apply { addOval(Rect(cx - r, cy - r, cx + r, cy + r)) }
private fun wedge(cx: Float, cy: Float, r: Float, start: Float, sweep: Float) = Path().apply {
    moveTo(cx, cy); arcTo(Rect(cx - r, cy - r, cx + r, cy + r), start, sweep, false); close()
}
private infix fun Path.cutBy(o: Path) = Path().also { it.op(this, o, androidx.compose.ui.graphics.PathOperation.Intersect) }

private fun DrawScope.inlay(key: CoverKey) {
    val rng = Rng(Rng.derive(key.seed, "cut"))
    val scale = max(size.width, size.height) / 100f
    val woods = key.woods()
    withTransform({
        translate((size.width - 100f * scale) / 2, (size.height - 100f * scale) / 2)
        scale(scale, scale, Offset.Zero)
    }) {
        val bench = Bench(this, rng, coarse = size.minDimension / density < 72f)
        when (key.category) {
            StyleCategory.CAFE -> bench.saucers(rng, woods)
            StyleCategory.RETAIL -> bench.herringbone(rng, woods)
            StyleCategory.SPA -> bench.ripples(rng, woods)
            StyleCategory.HOTEL -> bench.arches(rng, woods)
            StyleCategory.OFFICE -> bench.desks(rng, woods)
            StyleCategory.KIDS -> bench.blocks(rng, woods)
            StyleCategory.MIDDLE_EASTERN -> bench.khatam(rng, woods)
            StyleCategory.HASIDIC -> bench.flames(rng, woods)
            StyleCategory.MEDITERRANEAN -> bench.waves(rng, woods)
            StyleCategory.JAZZ -> bench.syncopation(rng, woods)
            StyleCategory.CLASSICAL -> bench.sunburst(rng, woods)
            StyleCategory.LOFI -> bench.slicedSun(rng, woods)
            StyleCategory.ELECTRONIC -> bench.circuit(rng, woods)
            StyleCategory.ACOUSTIC -> bench.soundboard(rng, woods)
            StyleCategory.WORLD -> bench.weave(rng, woods)
            StyleCategory.SEASONAL -> bench.crystal(rng, woods)
        }
    }
    // Lacquer: one soft light from above.
    drawRect(Brush.linearGradient(listOf(Color(0x1FFFFFFF), Color(0x00FFFFFF), Color(0x24000000)), Offset.Zero, Offset(size.width * 0.35f, size.height)))
}

/** Counterchanged rings seen from above, split along one straight joint. */
private fun Bench.saucers(r: Rng, w: List<Color>) {
    val a = r.pick(listOf(0f, 90f, 45f, -45f))
    val cx = r.range(38f, 62f); val cy = r.range(38f, 62f)
    ground(w[0], a)
    val rad = a * PI.toFloat() / 180f
    val ux = cos(rad); val uy = sin(rad)
    val half = poly(cx - ux * 200, cy - uy * 200, cx + ux * 200, cy + uy * 200, cx + ux * 200 - uy * 200, cy + uy * 200 + ux * 200, cx - ux * 200 - uy * 200, cy - uy * 200 + ux * 200)
    cut(half, w[1], a + 90f)
    var radius = r.range(40f, 47f)
    val order = listOf(w[2], w[3], w[0], w[1])
    var i = 0
    while (radius > 9f) {
        val d = disc(cx, cy, radius)
        cut(d, order[i % 4], a + 90f)
        cut(d cutBy half, order[(i + 2) % 4], a)
        radius -= r.range(8f, 13f); i++
    }
    cut(disc(cx, cy, 6.5f), w[4], a)
}

private fun Bench.herringbone(r: Rng, w: List<Color>) {
    val n = r.range(4, 6); val col = 100f / n; val h = r.range(9f, 14f); val lift = col * r.range(0.6f, 1f)
    ground(w[0], 0f)
    val special = r.nextInt(n); val beat = r.range(2, 3)
    for (c in 0 until n) {
        val up = c % 2 == 0
        val x = c * col
        var y = -30f; var k = 0
        while (y < 130f) {
            val l = if (up) y + lift else y; val e = if (up) y else y + lift
            val tone = if (c == special && k % 3 == 0) w[4] else when ((k + c / 2) % (beat + 1)) { 0 -> w[0]; 1 -> w[1]; 2 -> w[2]; else -> w[3] }
            cut(poly(x, l, x + col, e, x + col, e + h, x, l + h), tone, if (up) -40f else 40f)
            y += h; k++
        }
    }
}

private fun Bench.ripples(r: Rng, w: List<Color>) {
    val cx = r.range(20f, 80f); val cy = r.range(62f, 84f)
    ground(w[0], 0f)
    val ring = r.range(10f, 14f)
    val tones = listOf(w[0], w[1], w[2], w[1], w[3], w[2], w[1], w[0])
    for (i in 8 downTo 1) cut(Path().apply { addOval(Rect(cx - i * ring * 1.15f, cy - i * ring, cx + i * ring * 1.15f, cy + i * ring)) }, tones[i % tones.size], 0f)
    cut(disc(cx, cy, 5f), w[4], 0f)
    val sx = if (cx > 50) r.range(16f, 34f) else r.range(66f, 84f)
    cut(disc(sx, r.range(16f, 28f), r.range(7f, 11f)), w[4], 90f)
}

private fun arch(l: Float, t: Float, width: Float, bottom: Float) = Path().apply {
    moveTo(l, bottom); lineTo(l, t + width / 2)
    arcTo(Rect(l, t, l + width, t + width), 180f, 180f, false)
    lineTo(l + width, bottom); close()
}

private fun Bench.arches(r: Rng, w: List<Color>) {
    ground(w[0], 90f)
    val n = r.range(1, 3); val span = 100f / n; val inset = span * 0.14f
    for (c in -1..n) {
        val x = c * span; val tall = if (c % 2 == 0) r.range(8f, 18f) else r.range(20f, 34f)
        cut(arch(x + span * 0.05f, tall, span * 0.9f, 130f), w[1], 90f)
        cut(arch(x + span * 0.05f + inset, tall + inset, span * 0.9f - 2 * inset, 130f), w[2], 0f)
        cut(arch(x + span * 0.05f + inset * 1.9f, tall + inset * 1.9f, span * 0.9f - 3.8f * inset, 130f), if (c % 2 == 0) w[3] else w[0], 90f)
    }
    val floor = r.range(80f, 88f)
    cut(box(-30f, floor, 160f, 50f), w[4], 0f)
}

private fun Bench.desks(r: Rng, w: List<Color>) {
    ground(w[0], 0f)
    val xs = listOf(-30f, r.range(18f, 30f), r.range(46f, 58f), r.range(72f, 84f), 130f)
    val accent = r.nextInt(4)
    for (c in 0 until 4) {
        var y = -30f; var k = r.nextInt(4)
        val left = xs[c]; val width = xs[c + 1] - xs[c]
        while (y < 130f) {
            val h = r.range(18f, 46f)
            cut(box(left, y, width, h), w[k % 4], if (k % 2 == 0) 0f else 90f)
            y += h; k++
        }
        if (c == accent) {
            val cy = r.range(25f, 75f); val cx = (max(left, 0f) + min(left + width, 100f)) / 2
            cut(disc(cx, cy, r.range(9f, 13f)), w[4], 0f)
        }
    }
}

private fun Bench.blocks(r: Rng, w: List<Color>) {
    ground(w[0], 0f)
    val n = 3; val s = 100f / n
    for (y in 0 until n) for (x in 0 until n) {
        val l = x * s; val t = y * s
        val back = (x + y + r.nextInt(2)) % 5
        val front = (back + 1 + r.nextInt(3)) % 5
        cut(box(l, t, s, s), w[back], if ((x + y) % 2 == 0) 0f else 90f)
        val p = when (r.nextInt(5)) {
            0 -> disc(l + s / 2, t + s / 2, s * 0.36f)
            1 -> poly(l + s / 2, t + s * 0.16f, l + s * 0.86f, t + s * 0.82f, l + s * 0.14f, t + s * 0.82f)
            2 -> wedge(l, t + s, s, -90f, 90f)
            3 -> wedge(l + s / 2, t + s * 0.68f, s * 0.42f, 180f, 180f)
            else -> poly(l + s / 2, t + s * 0.1f, l + s * 0.9f, t + s / 2, l + s / 2, t + s * 0.9f, l + s * 0.1f, t + s / 2)
        }
        cut(p, w[front], 45f)
    }
}

private fun star(cx: Float, cy: Float, r: Float, points: Int, inner: Float, turn: Float = 0f) = Path().apply {
    for (i in 0 until points * 2) {
        val a = (turn + i * 180f / points) * PI.toFloat() / 180f
        val q = if (i % 2 == 0) r else r * inner
        val x = cx + cos(a) * q; val y = cy + sin(a) * q
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Star-and-cross, the lattice of Damascene inlay and of the oud rosette. */
private fun Bench.khatam(r: Rng, w: List<Color>) {
    val n = r.range(1, 3); val s = 100f / n; val off = if (r.chance(0.5f)) s / 2 else 0f
    ground(w[0], 45f)
    // The eight-point star made of two squares has this inner radius.
    val inner = 0.7654f
    for (y in -1..n) for (x in -1..n) {
        val cx = x * s + s / 2 + off; val cy = y * s + s / 2 + off; val rad = s / 2
        cut(star(cx, cy, rad, 8, inner), w[1], 0f)
        cut(star(cx, cy, rad * 0.8f, 8, inner), if ((x + y) % 2 == 0) w[2] else w[4], 90f)
        cut(star(cx, cy, rad * 0.58f, 8, 0.52f, 22.5f), w[3], 0f)
        cut(star(cx, cy, rad * 0.24f, 8, inner), w[1], 45f)
        cut(star(cx + s / 2, cy + s / 2, rad * 0.24f, 4, 0.6f), w[3], 0f)
    }
}

private fun Bench.flames(r: Rng, w: List<Color>) {
    ground(w[0], 90f)
    val n = r.range(3, 5); val s = 100f / n; val h = s * r.range(1.7f, 2.2f)
    var row = 0; var y = -h * 0.75f
    while (y < 110f) {
        for (c in -1..n) {
            val cx = c * s + s / 2 + if (row % 2 == 0) 0f else s / 2
            fun flame(k: Float) = Path().apply {
                val t = y + h * (1 - k) * 0.62f; val b = y + h * (1 - (1 - k) * 0.22f); val hw = s * 0.5f * k
                moveTo(cx, t)
                cubicTo(cx + hw * 0.25f, t + (b - t) * 0.32f, cx + hw * 1.05f, t + (b - t) * 0.42f, cx + hw, t + (b - t) * 0.68f)
                cubicTo(cx + hw * 0.92f, b - (b - t) * 0.1f, cx + hw * 0.4f, b, cx, b)
                cubicTo(cx - hw * 0.4f, b, cx - hw * 0.92f, b - (b - t) * 0.1f, cx - hw, t + (b - t) * 0.68f)
                cubicTo(cx - hw * 1.05f, t + (b - t) * 0.42f, cx - hw * 0.25f, t + (b - t) * 0.32f, cx, t)
                close()
            }
            val outer = flame(0.94f); val mid = flame(0.6f); val right = box(cx, y - 5f, s, h + 10f)
            cut(outer, w[1], 80f); cut(outer cutBy right, w[4], 100f)
            cut(mid, w[2], 80f); cut(mid cutBy right, w[3], 100f)
        }
        y += h * 0.76f; row++
    }
}

private fun Bench.waves(r: Rng, w: List<Color>) {
    ground(w[0], 0f)
    cut(disc(r.range(25f, 75f), r.range(24f, 34f), r.range(13f, 19f)), w[4], 0f)
    val s = r.range(17f, 26f)
    var y = r.range(42f, 52f); var row = 0
    while (y < 125f) {
        var x = -s * 1.5f + if (row % 2 == 0) 0f else s / 2
        while (x < 100f + s) {
            cut(disc(x, y + s * 0.5f, s * 0.53f), w[1 + row % 3], 0f)
            cut(disc(x, y + s * 0.5f, s * 0.33f), w[1 + (row + 1) % 3], 0f)
            cut(disc(x, y + s * 0.5f, s * 0.14f), w[1 + (row + 2) % 3], 0f)
            x += s
        }
        y += s * 0.42f; row++
    }
}

private fun Bench.syncopation(r: Rng, w: List<Color>) {
    ground(w[0], 90f)
    val n = r.range(5, 7); val cw = 100f / n
    val circle = disc(r.range(38f, 62f), r.range(38f, 62f), r.range(26f, 34f))
    var last = -1
    for (c in 0 until n) {
        var y = -30f
        while (y < 130f) {
            val h = r.pick(listOf(16f, 24f, 34f, 48f)); val slope = r.pick(listOf(-10f, 0f, 10f))
            var k = r.nextInt(4); if (k == last) k = (k + 1) % 4
            last = k
            val slab = poly(c * cw, y, (c + 1) * cw, y + slope, (c + 1) * cw, 160f, c * cw, 160f)
            cut(slab, w[k], 90f)
            cut(slab cutBy circle, if (k == 2 || k == 3) w[0] else w[4], 0f)
            y += h
        }
    }
}

private fun Bench.sunburst(r: Rng, w: List<Color>) {
    ground(w[0], 0f)
    val cx = r.pick(listOf(50f, 50f, 0f, 100f)); val cy = r.range(86f, 100f)
    val n = if (cx == 50f) r.range(6, 8) * 2 + 1 else r.range(12, 14) * 2
    val sweep = (if (cx == 50f) 180f else 360f) / n
    for (i in 0 until n) cut(wedge(cx, cy, 150f, 180f + i * sweep, sweep), if (i % 2 == 0) w[1] else w[2], 180f + (i + 0.5f) * sweep)
    val rr = r.range(44f, 56f)
    for (i in 0 until n) cut(wedge(cx, cy, rr, 180f + i * sweep, sweep), if (i % 2 == 0) w[0] else w[3], 180f + (i + 0.5f) * sweep)
    cut(disc(cx, cy, r.range(15f, 21f)), w[4], 0f)
    if (cx == 50f) cut(box(-30f, cy, 160f, 60f), w[3], 0f)
}

private fun Bench.slicedSun(r: Rng, w: List<Color>) {
    val horizon = r.range(60f, 70f); val cx = r.range(40f, 60f); val rad = r.range(27f, 34f); val cy = horizon - r.range(8f, 18f)
    ground(w[0], 0f)
    cut(box(-30f, -30f, 160f, 30f + r.range(18f, 30f)), w[3], 0f)
    val sun = disc(cx, cy, rad)
    cut(sun, w[1], 0f)
    var y = cy - rad * 0.25f; var gap = 1.6f; var step = 9f; var i = 0
    while (y < cy + rad) {
        cut(sun cutBy box(-30f, y, 160f, step), if (i % 2 == 0) w[2] else w[4], 0f)
        cut(sun cutBy box(-30f, y, 160f, gap), w[0], 0f, seam = false)
        y += step; gap += 0.9f; step *= 0.94f; i++
    }
    var hill = horizon + rad * 0.35f
    for (k in 0 until 3) {
        val peak = r.range(10f, 90f); val lift = r.range(6f, 14f)
        cut(Path().apply { moveTo(-30f, hill + 6f); cubicTo(peak - 45f, hill + 4f, peak - 25f, hill - lift, peak, hill - lift); cubicTo(peak + 25f, hill - lift, peak + 45f, hill + 4f, 130f, hill + 6f); lineTo(130f, 140f); lineTo(-30f, 140f); close() }, listOf(w[2], w[3], w[0])[k], 0f)
        hill += r.range(9f, 13f)
    }
}

private fun Bench.circuit(r: Rng, w: List<Color>) {
    val n = r.range(3, 4); val s = 100f / n
    ground(w[0], 0f)
    for (y in 0 until n) for (x in 0 until n) {
        val l = x * s; val t = y * s; val flip = r.chance(0.5f); val odd = (x + y) % 2 == 0
        val cell = box(l, t, s, s)
        cut(cell, if (odd) w[0] else w[2], 0f)
        val a = if (flip) l to t else l + s to t; val b = if (flip) l + s to t + s else l to t + s
        for ((c, first) in listOf(a to true, b to false)) {
            cut(disc(c.first, c.second, s * 0.68f) cutBy cell, if (first) w[1] else w[3], if (flip) 45f else -45f)
            cut(disc(c.first, c.second, s * 0.34f) cutBy cell, if (odd) w[0] else w[2], 0f)
        }
        if (r.chance(0.16f)) cut(disc(l + s / 2, t + s / 2, s * 0.17f), w[4], 0f)
    }
}

/** A guitar top: book-matched wood, a rosette, strings of metal. */
private fun Bench.soundboard(r: Rng, w: List<Color>) {
    val cx = r.range(44f, 56f); val cy = r.range(42f, 64f); val rad = r.range(20f, 26f)
    ground(w[0], 86f)
    cut(box(cx, -30f, 130f, 160f), w[1], 94f)
    cut(disc(cx, cy, rad + 12f), w[4], 45f)
    val n = 24
    for (i in 0 until n) cut(wedge(cx, cy, rad + 10f, i * 360f / n, 360f / n), if (i % 2 == 0) w[3] else w[1], i * 360f / n)
    cut(disc(cx, cy, rad + 3f), w[4], 0f)
    cut(disc(cx, cy, rad), w[2], 0f)
    for (i in 0 until 6) cut(box(cx - 13f + i * 5f, -30f, 1f - i * 0.1f, 160f), Veneer.Bone, 90f, seam = true)
}

private fun Bench.weave(r: Rng, w: List<Color>) {
    ground(w[0], 0f)
    var y = -4f; var row = r.nextInt(3)
    while (y < 100f) {
        val h = r.range(13f, 24f); val n = r.range(3, 7); val s = 100f / n
        val a = w[row % 5]; val b = w[(row + 1 + r.nextInt(3)) % 5]; val c = w[(row + 4) % 5]
        cut(box(-30f, y, 160f, h), a, 0f)
        for (i in -1..n) {
            val x = i * s
            when (row % 3) {
                0 -> cut(poly(x, y + h, x + s / 2, y, x + s, y + h), b, 60f)
                1 -> { cut(poly(x, y + h / 2, x + s / 2, y, x + s, y + h / 2, x + s / 2, y + h), b, 0f); cut(poly(x + s * 0.28f, y + h / 2, x + s / 2, y + h * 0.28f, x + s * 0.72f, y + h / 2, x + s / 2, y + h * 0.72f), c, 90f) }
                else -> cut(poly(x, y, x + s / 2, y, x + s, y + h, x + s / 2, y + h), b, 30f)
            }
        }
        y += h
        cut(box(-30f, y, 160f, 3f), w[(row + 2) % 5], 0f)
        y += 3f; row++
    }
}

/** A six-fold star of rhombs. */
private fun Bench.crystal(r: Rng, w: List<Color>) {
    ground(w[0], 0f)
    val cx = r.range(42f, 58f); val cy = r.range(42f, 58f); val turn = if (r.chance(0.5f)) 0f else 30f
    fun at(deg: Float, d: Float) = Offset(cx + cos(deg * PI.toFloat() / 180f) * d, cy + sin(deg * PI.toFloat() / 180f) * d)
    val q = r.range(19f, 24f); val long = q * 1.7320508f
    for (i in 0 until 6) {
        val a = turn + i * 60f + 30f
        val p1 = at(a - 30f, q * 2f); val p2 = at(a, long); val p3 = at(a + 30f, q * 2f); val tip = at(a, long * 2f)
        cut(poly(p1.x, p1.y, tip.x, tip.y, p3.x, p3.y, p2.x, p2.y), if (i % 2 == 0) w[3] else w[2], a)
    }
    for (i in 0 until 6) {
        val a = turn + i * 60f
        val l = at(a - 30f, q); val tip = at(a, long); val e = at(a + 30f, q)
        val far = at(a, q * 2.1f)
        cut(poly(cx, cy, l.x, l.y, far.x, far.y), w[1], a - 15f)
        cut(poly(cx, cy, far.x, far.y, e.x, e.y), lerp(w[1], w[0], 0.35f), a + 15f)
        cut(poly(cx, cy, at(a - 14f, q * 0.62f).x, at(a - 14f, q * 0.62f).y, tip.x * 0.55f + cx * 0.45f, tip.y * 0.55f + cy * 0.45f, at(a + 14f, q * 0.62f).x, at(a + 14f, q * 0.62f).y), w[4], a)
    }
    cut(star(cx, cy, 5f, 6, 0.6f, turn), w[0], 0f)
    for (i in 0 until r.range(5, 9)) cut(star(r.range(4f, 96f), r.range(4f, 96f), r.range(1.2f, 2.6f), 6, 0.5f, turn), w[1], 0f, seam = false)
}
