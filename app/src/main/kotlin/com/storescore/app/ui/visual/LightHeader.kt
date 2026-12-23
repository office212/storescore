package com.storescore.app.ui.visual

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import com.storescore.app.ui.theme.StoreTheme

/** The window's light over a page of controls. It has no frame: it comes out of the page's ground and goes back into it. */
@Composable
fun LightHeader(cover: CoverKey, height: Dp, modifier: Modifier = Modifier, levels: (() -> FloatArray)? = null, playing: Boolean = false) {
    val ground = StoreTheme.colors.background; val clear = ground.copy(alpha = 0f)
    BoxWithConstraints(modifier.fillMaxWidth().height(height).clipToBounds().drawWithContent {
        drawContent(); drawRect(Brush.verticalGradient(0f to ground, 0.16f to clear, 0.7f to clear, 1f to ground))
    }, Alignment.Center) {
        // The window is drawn as tall as a page would have it and cropped, or it would shrink into a corner of a low, wide strip.
        val whole = maxOf(height, minOf(maxWidth * 0.95f, height * 2.2f))
        LightField(cover.category, cover.seed, Modifier.fillMaxWidth().requiredHeight(whole), levels, playing)
    }
}
