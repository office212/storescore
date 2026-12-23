package com.storescore.app.ui.visual

import com.storescore.app.R
import com.storescore.app.ui.theme.LightPalette
import com.storescore.app.ui.theme.LightWorld
import kotlin.math.min
import kotlin.math.sin

/** Everything that decides one picture of light. Mutable, because one instance is reused for every frame of a moving picture. */
internal class LightView(
    val world: LightWorld,
    val palette: LightPalette,
    val day: Boolean,
    /** Which of the endless variations of this light. */
    val seed: Float,
    /** Mirrored for right-to-left screens: the light always comes from the reading end, so text at the reading start lies in the shade. */
    val flip: Boolean = false,
    val hebrew: Boolean = false,
    /** Height of the middle of the light, in window widths. */
    val centre: Float = 0.44f,
    val zoom: Float = 1.02f,
    /** Distance of its middle from the edge it comes from, in window widths. */
    val across: Float = 0.5f,
    val spread: Float = 1f,
    val dust: Float = 1f,
    val tilt: Float = 0.40f + 0.10f * sin(seed * 3.7f),
    /** Above this height and below [calmBottom] the light is dimmed, so that text on it can be read. */
    val calmTop: Float = NO_TOP,
    val calmBottom: Float = NO_BOTTOM,
) {
    /** Seconds. Starts well into the movement, so that the very first picture is a finished one. */
    var time = 41f
    /** How far the air has carried the dust. */
    var flow = 41f
    var bass = 0.6f
    var mid = 0.42f
    var high = 0.6f

    fun unit(width: Float, height: Float) = min(width, height * 0.95f)

    companion object { const val NO_TOP = -0.4f; const val NO_BOTTOM = 9f }
}

/** The lettering on the shop window is in the language of the app, and must not be mirrored. */
internal fun LightView.windowId() = if (hebrew && world.window == R.drawable.light_retail) R.drawable.light_retail_he else world.window
