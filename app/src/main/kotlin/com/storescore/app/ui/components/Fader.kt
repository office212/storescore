package com.storescore.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.theme.StoreTheme

private val DefaultMarks = List(11) { it / 10f }

/**
 * Our slider, drawn as a mixing-desk fader: groove, engraved marks, metal cap. Position is 0..1 and grows in reading
 * direction, so it mirrors in Hebrew. [valueText] is what a screen reader says; give it in the unit people think in.
 */
@Composable
fun Fader(
    position: Float,
    onPositionChange: (Float) -> Unit,
    description: String,
    valueText: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    marks: List<Float> = DefaultMarks,
    keyStep: Float = 0.05f,
    onRelease: () -> Unit = {},
) {
    val c = StoreTheme.colors
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val change by rememberUpdatedState(onPositionChange)
    val release by rememberUpdatedState(onRelease)
    val now by rememberUpdatedState(position)
    var focused by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }

    Canvas(
        modifier.fillMaxWidth().height(Space.touch)
            .semantics {
                contentDescription = description
                stateDescription = valueText
                progressBarRangeInfo = ProgressBarRangeInfo(position.coerceIn(0f, 1f), 0f..1f)
                if (enabled) setProgress { change(it.coerceIn(0f, 1f)); release(); true } else disabled()
            }
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { e ->
                val step = when (e.key) { Key.DirectionRight -> if (rtl) -keyStep else keyStep; Key.DirectionLeft -> if (rtl) keyStep else -keyStep; else -> 0f }
                if (!enabled || step == 0f) false else { if (e.type == KeyEventType.KeyDown) change((now + step).coerceIn(0f, 1f)) else release(); true }
            }
            .focusable(enabled)
            .pointerInput(enabled, rtl) {
                if (!enabled) return@pointerInput
                fun at(x: Float): Float {
                    val pad = CAP_HALF.toPx()
                    val f = ((x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f)
                    return if (rtl) 1f - f else f
                }
                // A tap jumps; a sideways drag follows; a vertical move is left for the scrolling list.
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { p, _ -> p.consume(); change(at(p.position.x)) }
                    if (drag != null) {
                        held = true
                        horizontalDrag(drag.id) { it.consume(); change(at(it.position.x)) }
                        held = false
                        release()
                    } else currentEvent.changes.firstOrNull { it.id == down.id }?.takeIf { !it.pressed && !it.isConsumed }?.let {
                        it.consume(); change(at(it.position.x)); release()
                    }
                }
            },
    ) {
        val pad = CAP_HALF.toPx(); val span = size.width - 2 * pad; val y = center.y
        fun x(f: Float) = pad + span * (if (rtl) 1f - f else f)
        val alpha = if (enabled) 1f else 0.4f
        val f = position.coerceIn(0f, 1f)
        for (m in marks) drawLine(c.edge, Offset(x(m), y + 13.dp.toPx()), Offset(x(m), y + 17.dp.toPx()), 1.dp.toPx(), alpha = alpha * 0.75f)
        val groove = 4.dp.toPx()
        drawLine(if (c.isDark) c.recessed else c.seam, Offset(pad, y), Offset(size.width - pad, y), groove, StrokeCap.Round)
        if (f > 0f) drawLine(c.primary, Offset(x(0f), y), Offset(x(f), y), groove, StrokeCap.Round, alpha = alpha)
        val w = (if (held) 16.dp else 14.dp).toPx(); val h = 26.dp.toPx(); val r = CornerRadius(4.dp.toPx())
        val topLeft = Offset(x(f) - w / 2, y - h / 2)
        drawRoundRect(c.background, topLeft - Offset(2.dp.toPx(), 2.dp.toPx()), Size(w + 4.dp.toPx(), h + 4.dp.toPx()), CornerRadius(6.dp.toPx()))
        drawRoundRect(if (enabled) c.metal else c.edge, topLeft, Size(w, h), r)
        drawRoundRect(Color.White, topLeft, Size(w, h), r, alpha = if (c.isCounter) 0.06f else 0.25f, style = Stroke(1.dp.toPx()))
        drawLine(Color(0xFF2A1D06), Offset(x(f), y - 7.dp.toPx()), Offset(x(f), y + 7.dp.toPx()), 1.75.dp.toPx(), StrokeCap.Round, alpha = 0.85f)
        if (focused) drawRoundRect(c.accent, topLeft - Offset(5.dp.toPx(), 5.dp.toPx()), Size(w + 10.dp.toPx(), h + 10.dp.toPx()), CornerRadius(9.dp.toPx()), style = Stroke(2.dp.toPx()))
    }
}

private val CAP_HALF = 8.dp
