package com.storescore.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Steps of 4 dp. Within a component use xs..md, between components md..lg, between sections xl. */
object Space {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp

    /** Smallest touch target. */
    val touch = 48.dp
}

/** Corners are tight, like a routed edge, not pillowy. Only things a finger grabs or toggles are fully round. */
object Shape {
    /** Covers inside rows, time blocks. */
    val small = RoundedCornerShape(6.dp)
    /** Cards, fields, buttons. */
    val medium = RoundedCornerShape(10.dp)
    /** Dialogs, large covers, certificate. */
    val large = RoundedCornerShape(16.dp)
    val sheet = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val round = RoundedCornerShape(percent = 50)
}

/** Depth is tone first; a shadow appears only on things that float over scrolling content. */
object Elevation {
    val flat = 0.dp
    val floating = 6.dp
    val dialog = 16.dp
}

internal val MaterialShapes = Shapes(
    extraSmall = Shape.small, small = Shape.small, medium = Shape.medium, large = Shape.large, extraLarge = Shape.large,
)
