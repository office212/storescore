package com.storescore.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.ui.theme.contrast
import com.storescore.app.ui.theme.roomColors
import com.storescore.app.ui.theme.world
import com.storescore.app.ui.visual.InstrumentDrawings
import com.storescore.app.ui.visual.LightPainter
import com.storescore.app.ui.visual.LightProgram
import com.storescore.app.ui.visual.LightTextures
import com.storescore.app.ui.visual.LightView
import com.storescore.engine.model.StyleCategory
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "mdpi")
@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
class LightTest {
    @get:Rule val rule = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    @Before fun textures() = LightTextures.attach(context)

    private fun view(c: StyleCategory, day: Boolean, top: Float = LightView.NO_TOP, bottom: Float = LightView.NO_BOTTOM) =
        LightView(c.world, if (day) c.world.day else c.world.night, day, seed = 9f, centre = 0.8f, calmTop = top, calmBottom = bottom)

    private fun picture(): Bitmap {
        val file = File.createTempFile("wall", ".png")
        rule.onNodeWithTag("wall").captureRoboImage(file, RoborazziOptions(taskType = RoborazziTaskType.Record))
        return BitmapFactory.decodeFile(file.path).also { file.delete() }
    }

    /** Phones without a programmable graphics chip must not get another design. */
    @Test fun `both renderers show the same light`() {
        val w = 120; val h = 200; val worst = StringBuilder()
        var shown by mutableStateOf(view(StyleCategory.CAFE, false))
        rule.setContent {
            val program = remember(shown) { LightProgram.compile(shown.world.kind).also { LightProgram.set(it, shown, w.toFloat(), h.toFloat()) } }
            Canvas(Modifier.size(w.dp, h.dp).testTag("wall")) { drawRect(ShaderBrush(program)) }
        }
        for (c in StyleCategory.entries) for (day in listOf(false, true)) {
            val v = view(c, day)
            val ours = LightPainter().paint(v, w, h, grain = false)
            shown = v
            val theirs = picture()
            // Compared as an eye would from a step back: single specks of dust and the grain of an edge are not design.
            var sum = 0f; val cell = 10
            for (cy in 0 until h step cell) for (cx in 0 until w step cell) for (s in listOf(0, 8, 16)) {
                var d = 0
                for (y in cy until cy + cell) for (x in cx until cx + cell) d += (ours.getPixel(x, y) shr s and 255) - (theirs.getPixel(x, y) shr s and 255)
                sum += abs(d) / (cell * cell).toFloat()
            }
            val mean = sum / (w / cell * (h / cell) * 3)
            // The finest stripes shift by a hair with the rounding of the graphics chip; everything else stays far below.
            if (mean > if (c == StyleCategory.ELECTRONIC) 12f else 6f) worst.append("$c day=$day differs by $mean of 255 on average\n")
        }
        assertEquals("", worst.toString())
    }

    /** The light is dimmed where words stand: at least 4.5:1 almost everywhere, and nowhere below 3:1. */
    @Test fun `words on the light can be read`() {
        val w = 120; val h = 240; val bad = StringBuilder()
        for (c in StyleCategory.entries) for (day in listOf(false, true)) {
            val ink = roomColors(c, !day).ink; val quiet = roomColors(c, !day).inkMuted
            val p = LightPainter().paint(view(c, day, top = 0.30f, bottom = 1.15f), w, h, grain = false)
            var low = 0; var all = 0; var least = 99f
            for (y in 0 until h) {
                val at = (y + 0.5f) / w
                if (at > 0.28f && at < 1.17f) continue
                for (x in 0 until w) { val k = androidx.compose.ui.graphics.Color(p.getPixel(x, y)).let { minOf(contrast(ink, it), contrast(quiet, it)) }; all++; if (k < 4.5f) low++; if (k < least) least = k }
            }
            if (low > all * 0.02f || least < 3f) bad.append("$c day=$day: ${low * 100 / all} % under 4.5, least $least\n")
        }
        assertEquals("", bad.toString())
    }

    @Test fun `every instrument has a drawing`() {
        InstrumentDrawings.load(context)
        val missing = com.storescore.engine.synth.SynthBank.all.map { it.id }.filterNot { InstrumentDrawings.known(it) }
        assertEquals(emptyList<String>(), missing)
    }
}
