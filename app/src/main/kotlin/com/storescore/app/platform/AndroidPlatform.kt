package com.storescore.app.platform

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.storescore.app.R
import com.storescore.app.core.ExportedFile
import java.util.Locale

// What the shared screens need from the system they run on. The desktop module defines the same names in DesktopPlatform.kt,
// and its build leaves out every file here that is called Android*.kt.

@Composable @ReadOnlyComposable
fun uiLocale(): Locale = LocalConfiguration.current.locales[0]

@Composable @ReadOnlyComposable
fun uiHeightDp(): Int = LocalConfiguration.current.screenHeightDp

@Composable @ReadOnlyComposable
fun is24HourClock(): Boolean = android.text.format.DateFormat.is24HourFormat(LocalContext.current)

/** True when the person turned animations off in Android settings. */
@Composable
fun animationsOff(): Boolean {
    val context = LocalContext.current
    return remember(context) { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/** The system's own bars follow the theme that is shown, not the one the phone is set to. */
@Composable
fun SystemBars(dark: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        view.context.activity()?.window?.let {
            val bars = WindowCompat.getInsetsController(it, view)
            bars.isAppearanceLightStatusBars = !dark
            bars.isAppearanceLightNavigationBars = !dark
        }
    }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** IBM Plex Sans Hebrew draws Hebrew and Latin as one design: upright, exact and calm, and light enough to be set very large. */
val Plex = FontFamily(
    Font(R.font.plex_light, FontWeight.Light), Font(R.font.plex_regular, FontWeight.Normal), Font(R.font.plex_medium, FontWeight.Medium),
    Font(R.font.plex_semibold, FontWeight.SemiBold), Font(R.font.plex_bold, FontWeight.Bold),
)

val NoFontPadding = PlatformTextStyle(includeFontPadding = false)

@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
}

/** Holds the window dim, awake and without bars while the counter screen is open, and gives everything back when it closes. */
@Composable
fun CounterWindow(brightness: Float) {
    val activity = LocalActivity.current; val view = LocalView.current
    KeepScreenOn()
    DisposableEffect(activity) {
        val window = activity?.window ?: return@DisposableEffect onDispose { }
        val bars = WindowCompat.getInsetsController(window, view)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            bars.show(WindowInsetsCompat.Type.systemBars())
            window.attributes = window.attributes.apply { screenBrightness = -1f }
        }
    }
    LaunchedEffect(activity, brightness) { activity?.window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = brightness.coerceIn(0.01f, 1f) } } }
}

/** Hands finished files to another app: mail, messages, a drive. */
@Composable
fun rememberShare(): (List<ExportedFile>) -> Unit {
    val context = LocalContext.current
    return { files -> share(context, files) }
}

/** Puts text where other apps can paste it. */
@Composable
fun rememberCopy(): (String) -> Unit {
    val context = LocalContext.current
    return { text -> context.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("StoreScore", text)) }
}

private fun share(context: Context, files: List<ExportedFile>) {
    val uris = ArrayList(files.map { it.uri.toUri() })
    val mime = files.map { it.mime }.distinct().singleOrNull() ?: "*/*"
    val send = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).setType(mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    if (uris.size == 1) send.putExtra(Intent.EXTRA_STREAM, uris[0]) else send.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    context.startActivity(Intent.createChooser(send, null))
}

/** For a dialog that covers everything, also the space behind the system's bars. */
val WholeWindow = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)

/** The navigation library already listens to Android's own way back. */
@Composable
fun BackKey(@Suppress("unused") back: () -> Unit) = Unit

/** Android tells an app that another one speaks, so the music can make room for it. */
val HEARS_OTHERS = true

/** Whether the app can come back by itself when the device is switched on. */
val STARTS_ALONE = true

/** A finger already moves rows and pages; only a computer's mouse needs help. */
fun Modifier.mouseDrag(@Suppress("unused") state: ScrollableState): Modifier = this
@Composable fun Modifier.wheelTurnsPages(@Suppress("unused") state: PagerState): Modifier = this
/** For a line that a finger drags along. Android's way back begins at both edges of the screen, where the line begins and ends. */
fun Modifier.keepsEdges(): Modifier = systemGestureExclusion()

/** Here a touch that the system takes away for itself ends the gesture without a word. In a browser it looks like any other, and has to be asked about. */
fun touchTaken(): Boolean = false

fun logError(message: String, e: Throwable) { Log.e("StoreScore", message, e) }
