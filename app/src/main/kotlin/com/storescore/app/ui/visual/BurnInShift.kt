package com.storescore.app.ui.visual

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.storescore.app.ui.theme.LocalReducedMotion
import com.storescore.app.ui.theme.Motion
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Positions, as shares of the reach, visited in order. No two neighbours overlap a text stroke, and the centre is not favoured. */
internal val BurnInPath = listOf(
    Offset(0f, 0f), Offset(0.7f, -0.5f), Offset(-0.4f, 0.9f), Offset(1f, 0.6f), Offset(-0.9f, -0.2f), Offset(0.3f, 1f),
    Offset(-0.6f, -1f), Offset(0.9f, 0.1f), Offset(-1f, 0.5f), Offset(0.1f, -0.8f), Offset(0.5f, 0.4f), Offset(-0.2f, -0.4f),
)

/**
 * Moves everything inside by up to [reach] once a minute, so nothing stays lit on the same pixels all day.
 * Leave at least [reach] of empty space around the content.
 */
@Composable
fun BurnInShift(modifier: Modifier = Modifier, reach: Dp = 14.dp, everyMillis: Long = 60_000, content: @Composable BoxScope.() -> Unit) {
    val at = remember { Animatable<Offset, AnimationVector2D>(BurnInPath[0], Offset.VectorConverter) }
    val px = with(LocalDensity.current) { reach.toPx() }
    val reduced = LocalReducedMotion.current
    LaunchedEffect(everyMillis, reduced) {
        var i = 0
        while (true) {
            delay(everyMillis)
            i = (i + 1) % BurnInPath.size
            // The move protects the screen, so reduced motion makes it a jump rather than cancelling it.
            if (reduced) at.snapTo(BurnInPath[i]) else at.animateTo(BurnInPath[i], tween(Motion.AMBIENT, easing = Motion.Drift))
        }
    }
    Box(modifier.offset { IntOffset((at.value.x * px).roundToInt(), (at.value.y * px).roundToInt()) }, content = content)
}
