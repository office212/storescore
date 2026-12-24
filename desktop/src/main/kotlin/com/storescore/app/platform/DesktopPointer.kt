package com.storescore.app.platform

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

// What a mouse does in rows and pages that were made for fingers. Also part of the web version.

/** Rows that run off the edge follow the mouse as they follow a finger, and turn with its wheel. */
fun Modifier.mouseDrag(state: ScrollableState): Modifier = composed {
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    pointerInput(state, rtl) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.type != PointerType.Mouse) return@awaitEachGesture
            fun move(by: Float) { val d = if (rtl) by else -by; scope.launch(start = CoroutineStart.UNDISPATCHED) { state.scrollBy(d) } }
            val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over -> change.consume(); move(over) } ?: return@awaitEachGesture
            horizontalDrag(start.id) { move(it.positionChange().x); it.consume() }
        }
    }
}

/** Nothing waits at the edges of a window. In a browser on a phone the way back does, but there a page has no say in it. */
fun Modifier.keepsEdges(): Modifier = this

/** One notch of the wheel turns one page. A touchpad sends many small ones, so whatever arrives while a page turns belongs to the same movement. */
@Composable
fun Modifier.wheelTurnsPages(state: PagerState): Modifier {
    val scope = rememberCoroutineScope()
    return pointerInput(state) {
        var sum = 0f; var last = 0L; var busyUntil = 0L
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                if (e.type != PointerEventType.Scroll) continue
                val change = e.changes.first(); val dy = change.scrollDelta.y
                if (dy == 0f || abs(change.scrollDelta.x) > abs(dy)) continue
                val now = change.uptimeMillis
                change.consume()
                if (now < busyUntil) { busyUntil = maxOf(busyUntil, now + 120); continue }
                if (now - last > 300 || sum.sign != dy.sign) sum = 0f
                sum += dy; last = now
                if (abs(sum) >= 1f) {
                    val to = state.currentPage + sum.sign.toInt()
                    sum = 0f; busyUntil = now + 420
                    if (to in 0 until state.pageCount) scope.launch { state.animateScrollToPage(to) }
                }
            }
        }
    }
}
