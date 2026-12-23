package com.storescore.app.platform

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.DialogProperties
import com.storescore.app.R
import com.storescore.app.core.ExportedFile
import com.storescore.app.system.Computer
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

// The same names as in AndroidPlatform.kt, for a computer.

/** The language of the app, chosen inside it or taken from the computer. */
val LocalUiLocale = compositionLocalOf<Locale> { Locale.getDefault() }

@Composable @ReadOnlyComposable
fun uiLocale(): Locale = LocalUiLocale.current

@Composable @ReadOnlyComposable
fun uiHeightDp(): Int = (LocalWindowInfo.current.containerSize.height / LocalDensity.current.density).toInt()

/** By the region the computer is set to, not by the language of the app: an Israeli shop reads 18:00 in English too. */
private val clock24: Boolean by lazy {
    val l = Locale.getDefault(Locale.Category.FORMAT)
    DateTimeFormatterBuilder.getLocalizedDateTimePattern(null, FormatStyle.SHORT, IsoChronology.INSTANCE, l).none { it == 'a' || it == 'h' || it == 'B' }
}

@Composable @ReadOnlyComposable
fun is24HourClock(): Boolean = clock24

@Composable
fun animationsOff(): Boolean = remember { Computer.animationsOff() }

/** The frame of the window belongs to the computer. */
@Composable
fun SystemBars(@Suppress("unused") dark: Boolean) = Unit

/** IBM Plex Sans Hebrew draws Hebrew and Latin as one design: upright, exact and calm, and light enough to be set very large. */
val Plex: FontFamily by lazy {
    fun font(id: Int, weight: FontWeight) = Font("plex-$id", Files.resource(id).use { it.readBytes() }, weight)
    FontFamily(
        font(R.font.plex_light, FontWeight.Light), font(R.font.plex_regular, FontWeight.Normal), font(R.font.plex_medium, FontWeight.Medium),
        font(R.font.plex_semibold, FontWeight.SemiBold), font(R.font.plex_bold, FontWeight.Bold),
    )
}

val NoFontPadding: PlatformTextStyle? = null

/** What the counter screen asks of the window; the window itself looks here. */
object Counter {
    /** Below 1 the whole window is darkened: a program cannot dim the monitor itself. */
    var light by mutableFloatStateOf(1f)
    var open by mutableIntStateOf(0)
}

@Composable
fun KeepScreenOn() = DisposableEffect(Unit) { Computer.screenOn(true); onDispose { Computer.screenOn(false) } }

/** The counter screen fills the monitor, stays on, and is dimmed. */
@Composable
fun CounterWindow(brightness: Float) {
    KeepScreenOn()
    // The eye and the monitor both work on a curve: half the light is far more than half the number.
    SideEffect { Counter.light = brightness.coerceIn(0.05f, 1f).pow(1 / 2.2f) }
    DisposableEffect(Unit) { Counter.open++; onDispose { Counter.open--; Counter.light = 1f } }
}

/** For a dialog that covers everything. */
val WholeWindow = DialogProperties(usePlatformDefaultWidth = false)

/** Escape, and the back button of a mouse, go to the page before. The window asks here. */
object Back { internal var go: (() -> Unit)? = null; fun press(): Boolean = go?.let { it(); true } ?: false }

@Composable
fun BackKey(back: () -> Unit) = DisposableEffect(back) { Back.go = back; onDispose { if (Back.go === back) Back.go = null } }

/** Programs on a computer do not tell each other when they speak. */
val HEARS_OTHERS = false

/** A computer has no sheet for sharing. The finished files are shown in their folder, from where they go anywhere. */
@Composable
fun rememberShare(): (List<ExportedFile>) -> Unit = { files -> Computer.showFiles(files.map { it.uri }) }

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

fun logError(message: String, e: Throwable) = com.storescore.app.system.Log.error(message, e)
