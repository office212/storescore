package com.storescore.app.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.storescore.app.R
import com.storescore.app.core.LanguageChoice
import com.storescore.app.testing.*
import com.storescore.app.ui.components.StoreDialog
import com.storescore.app.ui.nav.*
import com.storescore.app.ui.screens.*
import com.storescore.app.ui.theme.StoreScoreTheme
import com.storescore.app.ui.theme.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.time.LocalDate

/** Dialogs are windows of their own, so they need a real activity and a picture of the whole screen. */
@RunWith(AndroidJUnit4::class)
class DialogShots {
    @Before fun catalog() = Catalog.warmUp()

    @OptIn(ExperimentalRoborazziApi::class)
    private fun dialog(name: String, landscape: Boolean = false, content: @Composable () -> Unit) {
        val matrix = listOf(Triple(Lang.En, ThemeMode.Light, Shot.Normal), Triple(Lang.He, ThemeMode.Dark, Shot.Normal), Triple(Lang.He, ThemeMode.Light, Shot.Small)) +
            if (landscape) listOf(Triple(Lang.En, ThemeMode.Light, Shot.Landscape)) else emptyList()
        for ((lang, theme, shot) in matrix) {
            RuntimeEnvironment.setQualifiers("${lang.qualifier}-w${shot.widthDp}dp-h${shot.heightDp}dp-${if (theme == ThemeMode.Light) "notnight" else "night"}-${shot.density}")
            val file = File(screenshotDir, "dialog-${name}_${lang.tag}_${theme.tag}_${shot.tag}.png")
            ActivityScenario.launch(ComponentActivity::class.java).use { s ->
                s.onActivity { a ->
                    a.setContent {
                        StoreScoreTheme(theme, reducedMotion = true) {
                            val graph = remember { Shop.graph(lang == Lang.He).graph }
                            CompositionLocalProvider(LocalClock provides SHOP_CLOCK, LocalInstruments provides FakeBank, LocalGraph provides graph) {
                                AppRoot(graph, {}, Route.Day)
                                content()
                            }
                        }
                    }
                }
                ShadowLooper.idleMainLooper(500, java.util.concurrent.TimeUnit.MILLISECONDS)
                captureScreenRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
            }
            assertTrue("$file", file.length() > 0)
        }
    }

    @Test fun name() = dialog("name") { NameDialog(str(R.string.set_business_name), str(R.string.name), if (isHebrew()) "קפה הפינה" else "Corner Cafe", str(R.string.save), {}, {}) }
    @Test fun time() = dialog("time", landscape = true) { TimeDialog(str(R.string.closing_time), 21 * 60 + 30, {}, {}) }
    @Test fun date() = dialog("date") { DateDialog(LocalDate.of(2026, 5, 4), {}, {}) }
    @Test fun choice() = dialog("choice", landscape = true) { ChoiceDialog(str(R.string.sleep_timer), listOf(15, 30, 60, 90, 120).map { it to com.storescore.app.ui.components.durationText(it) }, 60, {}) {} }
    @Test fun question() = dialog("question") { StoreDialog(str(R.string.save_as_template), str(R.string.save), {}, {}, str(R.string.closing_fade_text), dismiss = str(R.string.cancel)) {} }
}
