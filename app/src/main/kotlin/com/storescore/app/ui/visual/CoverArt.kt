package com.storescore.app.ui.visual

import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.storescore.app.ui.theme.LightPalette
import com.storescore.app.ui.theme.LocalReducedMotion
import com.storescore.app.ui.theme.Motion
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.theme.world
import com.storescore.engine.model.Rng
import com.storescore.engine.model.StyleCategory
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Identity of a cover. The category decides the window, the seed how its light falls. Same key, same picture, always. */
@Immutable
data class CoverKey(val category: StyleCategory, val seed: Long) {
    /** For things known by a stable id, such as a style or a preset. */
    constructor(category: StyleCategory, id: String) : this(category, Rng.derive(0x53746F7265L, id))
}

/** A photograph of the light: painted once in the background, then only copied, so long lists stay cheap. */
@Composable
fun CoverArt(key: CoverKey, modifier: Modifier = Modifier, shape: Shape = com.storescore.app.ui.theme.Shape.small) {
    val dim = if (StoreTheme.colors.isCounter) 0.55f else 0f
    val palette = key.category.world.night
    var size by remember { mutableStateOf(IntSize.Zero) }
    var image by remember(key) { mutableStateOf<ImageBitmap?>(null) }
    val shown = remember(key) { Animatable(0f) }
    val quiet = LocalReducedMotion.current
    val hebrew = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language in setOf("iw", "he")
    LaunchedEffect(key, size, hebrew) {
        if (size.width == 0 || size.height == 0) return@LaunchedEffect
        val (w, h) = CoverCache.resolution(size)
        val ready = CoverCache.peek(key, w, h, hebrew)
        if (ready != null) { image = ready; shown.snapTo(1f); return@LaunchedEffect }
        image = if (CoverCache.atOnce) CoverCache.get(key, w, h, hebrew) else withContext(Dispatchers.Default) { CoverCache.get(key, w, h, hebrew) }
        if (quiet || CoverCache.atOnce) shown.snapTo(1f) else shown.animateTo(1f, tween(Motion.STANDARD))
    }
    Box(modifier.clip(shape).onSizeChanged { size = it }.drawBehind {
        if (shown.value < 1f) drawRect(Brush.linearGradient(listOf(palette.glow, palette.bounce, palette.shade), androidx.compose.ui.geometry.Offset(this.size.width, 0f), androidx.compose.ui.geometry.Offset(0f, this.size.height)))
        image?.let { drawImage(it, IntOffset.Zero, IntSize(it.width, it.height), IntOffset.Zero, IntSize(this.size.width.roundToInt(), this.size.height.roundToInt()), alpha = shown.value, filterQuality = FilterQuality.Medium) }
        if (dim > 0f) drawRect(Color.Black, alpha = dim)
    })
}

/** Paints the cover outside Compose UI, for the widget, the notification and lock screen artwork. Takes a while; not for the main thread. */
fun renderCover(key: CoverKey, width: Int, height: Int, hebrew: Boolean = false): ImageBitmap = LightPainter().paint(key.view(width, height, hebrew), width, height).asImageBitmap()

/** How the light falls on this cover: nearer or farther, steeper or flatter, from the left or the right, a little warmer or cooler. */
internal fun CoverKey.view(width: Int, height: Int, hebrew: Boolean = false): LightView {
    val r = Rng(seed); val world = category.world
    val hu = height / kotlin.math.min(width.toFloat(), height * 0.95f)
    val near = r.nextFloat()
    val wu = width / kotlin.math.min(width.toFloat(), height * 0.95f)
    // On a strip the window lies across the whole wall and runs over its edges.
    if (wu > 2f) return LightView(world, world.night.turned(r.range(-13f, 13f), r.range(-16f, 16f)), day = false, seed = r.range(0f, 60f), centre = hu * r.range(0.3f, 0.7f), zoom = wu * 0.72f, across = wu * r.range(0.40f, 0.52f), spread = wu * 0.8f, dust = 0.5f, tilt = r.range(0.10f, 0.40f), hebrew = hebrew)
    return LightView(
        world, world.night.turned(r.range(-13f, 13f), r.range(-16f, 16f)), day = false, seed = r.range(0f, 60f), flip = r.nextFloat() < 0.4f,
        centre = hu * r.range(0.42f, 0.56f), zoom = 0.74f + 0.62f * near * near, spread = 1.12f, dust = 0.5f, tilt = r.range(0.10f, 0.62f), hebrew = hebrew,
    )
}

/** The same light on a wide or tall wall with words on it, entering at the reading end. */
internal fun CoverKey.wall(width: Int, height: Int, rtl: Boolean, hebrew: Boolean): LightView {
    val r = Rng(seed); val hu = height / kotlin.math.min(width.toFloat(), height * 0.95f)
    return LightView(category.world, category.world.night, day = false, seed = r.range(0f, 60f), flip = rtl, hebrew = hebrew, centre = hu * 0.5f, zoom = r.range(0.9f, 1.15f), spread = 1.2f, dust = 0.4f)
}

private fun LightPalette.turned(light: Float, wall: Float) = LightPalette(shade.turned(wall), this.light.turned(light), glow.turned(light), bounce.turned(wall))

private fun Color.turned(degrees: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.RGBToHSV((red * 255).roundToInt(), (green * 255).roundToInt(), (blue * 255).roundToInt(), hsv)
    hsv[0] = (hsv[0] + degrees + 360f) % 360f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

internal object CoverCache {
    /** Set by picture tests, which do not wait for background work. */
    var atOnce = false

    private data class Entry(val key: CoverKey, val w: Int, val h: Int, val hebrew: Boolean)
    private val cache = object : LruCache<Entry, ImageBitmap>(20 * 1024) {
        override fun sizeOf(key: Entry, value: ImageBitmap) = max(1, value.width * value.height / 256)
    }

    /** Soft light needs few pixels: 200 on the longer side look finished at any size a cover is shown in. */
    fun resolution(size: IntSize): Pair<Int, Int> {
        val k = (200f / max(size.width, size.height)).coerceAtMost(1f)
        return (size.width * k).roundToInt().coerceAtLeast(2) to (size.height * k).roundToInt().coerceAtLeast(2)
    }

    fun peek(key: CoverKey, w: Int, h: Int, hebrew: Boolean): ImageBitmap? = cache.get(Entry(key, w, h, hebrew))
    fun get(key: CoverKey, w: Int, h: Int, hebrew: Boolean): ImageBitmap = peek(key, w, h, hebrew) ?: renderCover(key, w, h, hebrew).also { cache.put(Entry(key, w, h, hebrew), it) }
}
