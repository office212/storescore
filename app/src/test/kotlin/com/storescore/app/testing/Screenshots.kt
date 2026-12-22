package com.storescore.app.testing

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.runAndroidComposeUiTest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.storescore.app.ui.theme.StoreScoreTheme
import com.storescore.app.ui.theme.StoreTheme
import com.storescore.app.ui.theme.ThemeMode
import org.robolectric.RuntimeEnvironment
import java.io.File

enum class Shot(val tag: String, val widthDp: Int, val heightDp: Int, val density: String) {
    Small("small", 360, 640, "xhdpi"), Normal("normal", 412, 915, "xhdpi"), Tablet("tablet", 800, 1280, "hdpi"),
    /** Not part of the matrix: a phone lying on its side must not break. */
    Landscape("landscape", 780, 360, "xhdpi"),
}

enum class Lang(val tag: String, val qualifier: String) { En("en", "en-rUS-ldltr"), He("iw", "iw-rIL-ldrtl") }

val ThemeMode.tag get() = name.lowercase()

/** Which pictures to take. [Full] is the design QA matrix of 12; [Compact] covers both languages and themes with two. */
class Matrix(val shots: List<Triple<Lang, ThemeMode, Shot>>) {
    companion object {
        val Full = Matrix(Lang.entries.flatMap { l -> listOf(ThemeMode.Light, ThemeMode.Dark).flatMap { t -> listOf(Shot.Small, Shot.Normal, Shot.Tablet).map { s -> Triple(l, t, s) } } })
        val Compact = Matrix(listOf(Triple(Lang.En, ThemeMode.Light, Shot.Normal), Triple(Lang.He, ThemeMode.Dark, Shot.Normal)))
        val Counter = Matrix(Lang.entries.map { Triple(it, ThemeMode.Counter, Shot.Normal) })
        fun of(vararg s: Triple<Lang, ThemeMode, Shot>) = Matrix(s.toList())
    }
}

val screenshotDir = File("build/outputs/screenshots")

/**
 * Renders [content] inside the app theme and writes `<name>_<locale>_<theme>_<size>.png` into app/build/outputs/screenshots.
 * [heightDp] makes the window taller than the device so a long page fits one picture. Animations are off, so results are stable.
 * [act] can scroll or tap once the page stands. The test class needs `@RunWith(AndroidJUnit4::class)`; SDK and native graphics come from robolectric.properties.
 */
@OptIn(ExperimentalRoborazziApi::class, ExperimentalTestApi::class)
fun capture(name: String, matrix: Matrix = Matrix.Full, heightDp: Int? = null, fontScale: Float = 1f, act: SemanticsNodeInteractionsProvider.() -> Unit = {}, content: @Composable () -> Unit) {
    com.storescore.app.ui.visual.CoverCache.atOnce = true
    for ((lang, theme, shot) in matrix.shots) {
        val night = if (theme == ThemeMode.Light) "notnight" else "night"
        RuntimeEnvironment.setQualifiers("${lang.qualifier}-w${shot.widthDp}dp-h${heightDp ?: shot.heightDp}dp-$night-${shot.density}")
        val file = File(screenshotDir, "${name}_${lang.tag}_${theme.tag}_${shot.tag}.png")
        runAndroidComposeUiTest<ComponentActivity> {
            setContent {
                val d = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
                    StoreScoreTheme(theme, reducedMotion = true) {
                        Box((if (heightDp == null) Modifier.fillMaxSize() else Modifier.fillMaxWidth()).background(StoreTheme.colors.background)) { content() }
                    }
                }
            }
            // Pages open, read and compose in the background; a picture is taken of the finished page.
            val settle = { repeat(10) { waitForIdle(); Thread.sleep(15); mainClock.advanceTimeBy(120) }; waitForIdle() }
            settle(); act(); settle()
            onAllNodes(isRoot()).onLast().captureRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
        }
        check(file.length() > 0) { "No picture was written to $file" }
    }
}
