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

/** A thing is either a panel with a slightly softened corner or a pill a finger presses. Nothing in between. */
object Shape {
    /** Covers inside rows, time blocks. */
    val small = RoundedCornerShape(4.dp)
    /** Panels, fields. */
    val medium = RoundedCornerShape(8.dp)
    /** Dialogs, large covers, certificate. */
    val large = RoundedCornerShape(12.dp)
    val sheet = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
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
