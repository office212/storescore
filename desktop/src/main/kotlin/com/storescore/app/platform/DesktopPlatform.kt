package com.storescore.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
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
import com.storescore.app.system.Computer
import kotlin.math.pow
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

/** Nobody takes a movement away from the window halfway. */
fun touchTaken(): Boolean = false

/** For a dialog that covers everything. */
val WholeWindow = DialogProperties(usePlatformDefaultWidth = false)

/** Escape, and the back button of a mouse, go to the page before. The window asks here. */
object Back { internal var go: (() -> Unit)? = null; fun press(): Boolean = go?.let { it(); true } ?: false }

@Composable
fun BackKey(back: () -> Unit) = DisposableEffect(back) { Back.go = back; onDispose { if (Back.go === back) Back.go = null } }

/** Programs on a computer do not tell each other when they speak. */
val HEARS_OTHERS = false

/** Whether the program can come back by itself when the computer is switched on. */
val STARTS_ALONE = true

/** A computer has no sheet for sharing. The finished files are shown in their folder, from where they go anywhere. */
@Composable
fun rememberShare(): (List<ExportedFile>) -> Unit = { files -> Computer.showFiles(files.map { it.uri }) }

@Composable
fun rememberCopy(): (String) -> Unit = { text -> Computer.quietly("clipboard") { java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(text), null) } }

fun logError(message: String, e: Throwable) = com.storescore.app.system.Log.error(message, e)
