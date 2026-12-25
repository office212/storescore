package com.storescore.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.window.DialogProperties
import com.storescore.app.R
import com.storescore.app.core.ExportedFile
import com.storescore.app.system.clock24
import com.storescore.app.system.give
import com.storescore.app.system.screenOn
import com.storescore.app.system.still
import com.storescore.app.system.whole
import com.storescore.web.js.warn
import java.util.Locale
import kotlin.math.pow

// The same names as in AndroidPlatform.kt, for a web page.

/** The language of the app, chosen inside it or taken from the browser. */
val LocalUiLocale = compositionLocalOf<Locale> { Locale.getDefault() }

@Composable @ReadOnlyComposable
fun uiLocale(): Locale = LocalUiLocale.current

@Composable @ReadOnlyComposable
fun uiHeightDp(): Int = (LocalWindowInfo.current.containerSize.height / LocalDensity.current.density).toInt()

private val day24 by lazy { clock24() }

@Composable @ReadOnlyComposable
fun is24HourClock(): Boolean = day24

@Composable
fun animationsOff(): Boolean = remember { still() }

/** The frame of the window belongs to the browser. */
@Composable
fun SystemBars(@Suppress("unused") dark: Boolean) = Unit

/** IBM Plex Sans Hebrew draws Hebrew and Latin as one design: upright, exact and calm, and light enough to be set very large. */
val Plex: FontFamily by lazy {
    fun font(id: Int, weight: FontWeight) = Font("plex-$id", Files.resource(id).readBytes(), weight)
    FontFamily(
        font(R.font.plex_light, FontWeight.Light), font(R.font.plex_regular, FontWeight.Normal), font(R.font.plex_medium, FontWeight.Medium),
        font(R.font.plex_semibold, FontWeight.SemiBold), font(R.font.plex_bold, FontWeight.Bold),
    )
}

val NoFontPadding: PlatformTextStyle? = null

/** What the counter screen asks of the page; the page itself looks here. */
object Counter {
    /** Below 1 the whole page is darkened: a page cannot dim the screen itself. */
    var light by mutableFloatStateOf(1f)
    var open by mutableIntStateOf(0)
}

@Composable
fun KeepScreenOn() = DisposableEffect(Unit) { screenOn(true); onDispose { screenOn(false) } }

/** The counter screen fills the screen, stays on, and is dimmed. */
@Composable
fun CounterWindow(brightness: Float) {
    KeepScreenOn()
    // The eye and the screen both work on a curve: half the light is far more than half the number.
    SideEffect { Counter.light = brightness.coerceIn(0.05f, 1f).pow(1 / 2.2f) }
    DisposableEffect(Unit) { Counter.open++; whole(true); onDispose { Counter.open--; Counter.light = 1f; whole(false) } }
}

/** Compose tells of such a touch as if the finger had been lifted. */
fun touchTaken(): Boolean = com.storescore.app.system.touchTaken()

/** For a dialog that covers everything. */
val WholeWindow = DialogProperties(usePlatformDefaultWidth = false)

/** Escape goes to the page before. */
object Back { internal var go: (() -> Unit)? = null; fun press(): Boolean = go?.let { it(); true } ?: false }

@Composable
fun BackKey(back: () -> Unit) = DisposableEffect(back) { Back.go = back; onDispose { if (Back.go === back) Back.go = null } }

/** A page does not hear what else plays on the device. */
val HEARS_OTHERS = false

/** Nobody opens a page when the device is switched on. */
val STARTS_ALONE = false

/** Saves the finished files where the browser saves everything, or offers them to other apps on a phone. */
@Composable
fun rememberShare(): (List<ExportedFile>) -> Unit = { files -> give(files.joinToString("\n") { "${it.name}\t${it.uri}\t${it.mime}" }) }

@Composable
fun rememberCopy(): (String) -> Unit = { com.storescore.app.system.copy(it) }

fun logError(message: String, e: Throwable) = warn("$message: ${e.stackTraceToString().take(1500)}")
