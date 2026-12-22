package com.storescore.app.ui.visual

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.storescore.app.ui.theme.LightPalette
import com.storescore.app.ui.theme.LocalReducedMotion
import com.storescore.app.ui.theme.Motion
import com.storescore.app.ui.theme.world
import com.storescore.engine.model.StyleCategory
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The room's light on a wall that is truly black, for a screen that is on all day. One quiet picture a [minute], cross-faded: the light wanders over the
 * wall as it does in a real room, so no pixel is lit for long, and between two pictures nothing is drawn at all.
 */
@Composable
fun CounterLight(category: StyleCategory, minute: Int, modifier: Modifier = Modifier) {
    LocalContext.current.let { c -> remember(c) { LightTextures.attach(c); true } }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    LaunchedEffect(category, minute, size, rtl) {
        if (size.width == 0 || size.height == 0) return@LaunchedEffect
        val k = 260f / max(size.width, size.height); val w = (size.width * k).roundToInt(); val h = (size.height * k).roundToInt()
        fun paint(): ImageBitmap = LightPainter().paint(wall(category, minute, w, h, rtl), w, h).also { it.setHasAlpha(false) }.asImageBitmap()
        picture = if (CoverCache.atOnce) paint() else withContext(Dispatchers.Default) { paint() }
    }
    // The wall ends nowhere: at its edges the picture has long gone out.
    Box(modifier.onSizeChanged { size = it }.drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(0f to Color.Black, 0.22f to Color.Transparent, 0.86f to Color.Transparent, 1f to Color.Black))
        drawRect(Brush.horizontalGradient(0f to Color.Black, 0.14f to Color.Transparent, 0.86f to Color.Transparent, 1f to Color.Black))
    }) {
        Crossfade(picture, Modifier.fillMaxSize(), if (LocalReducedMotion.current) snap() else tween(Motion.AMBIENT, easing = Motion.Drift), "counter light") { p ->
            if (p != null) Image(p, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Medium)
        }
    }
}

/** Steps of the golden ratio visit the wall evenly without ever repeating a place. */
private fun wall(category: StyleCategory, minute: Int, w: Int, h: Int, rtl: Boolean): LightView {
    val night = category.world.night
    val dim = LightPalette(Color.Black, lerp(night.light, Color.Black, 0.42f), lerp(night.glow, Color.Black, 0.46f), lerp(night.bounce, Color.Black, 0.86f))
    val hu = h / kotlin.math.min(w.toFloat(), h * 0.95f)
    val a = minute * 0.6180340f % 1f; val b = minute * 0.7548777f % 1f
    return LightView(category.world, dim, day = false, seed = 7f, flip = rtl, centre = hu * (0.42f + 0.16f * a), zoom = 0.86f + 0.22f * b, spread = 0.95f, dust = 0.3f, tilt = 0.28f + 0.24f * b).also { it.time = 41f + minute * 60f }
}
