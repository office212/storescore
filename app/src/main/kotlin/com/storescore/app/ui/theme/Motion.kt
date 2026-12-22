package com.storescore.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * Things move as light does when a door opens: at once, then ever slower until they rest. No bounce, no overshoot, and
 * nothing ever follows the beat.
 */
object Motion {
    /** Press feedback, toggles. */
    const val QUICK = 120
    /** Morphs, chips, rows changing place. */
    const val STANDARD = 260
    /** Sheets, screens, banners. */
    const val SLOW = 480
    /** One light giving way to another when the music changes. */
    const val AMBIENT = 2400

    val Settle = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Leave = CubicBezierEasing(0.4f, 0f, 1f, 1f)
    val Drift = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)

    /** A tween that honours reduced motion by jumping straight to the end. */
    @Composable
    @ReadOnlyComposable
    fun <T> spec(millis: Int = STANDARD, easing: CubicBezierEasing = Settle): FiniteAnimationSpec<T> =
        if (LocalReducedMotion.current) snap() else tween(millis, easing = easing)
}

/** True when the person turned animations off in Android settings. */
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
internal fun systemReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
