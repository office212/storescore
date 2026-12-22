package com.storescore.app.ui

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.ui.visual.*
import com.storescore.engine.model.StyleCategory
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VisualTest {
    @org.junit.Before fun light() = LightTextures.attach(androidx.test.core.app.ApplicationProvider.getApplicationContext())
    private fun pixels(key: CoverKey) = renderCover(key, 96, 96).asAndroidBitmap().let { b -> IntArray(96 * 96).also { b.getPixels(it, 0, 96, 0, 0, 96, 96) }.contentHashCode() }

    @Test fun sameKeySamePictureAndOtherKeysDiffer() {
        val seen = HashMap<Int, CoverKey>()
        for (c in StyleCategory.entries) for (i in 0 until 12) {
            val key = CoverKey(c, "style-$i"); val h = pixels(key)
            assertNull("$key looks like ${seen[h]}", seen.put(h, key))
        }
        val k = CoverKey(StyleCategory.JAZZ, "again")
        assertEquals(pixels(k), pixels(k.copy()))
    }

    /** The visual must follow the weather of the music, never the hits. */
    @Test fun aSingleBeatIsInvisible() {
        val f = Air(); val quiet = FloatArray(LIGHT_BANDS); val hit = FloatArray(LIGHT_BANDS) { 1f }
        repeat(2000) { f.advance(0.033f, quiet) }
        val before = f.level[0]
        repeat(3) { f.advance(0.033f, hit) }
        assertTrue(abs(f.level[0] - before) < 0.07f)
        repeat(300) { f.advance(0.033f, hit) }
        assertTrue("a lasting change does show", f.level[0] > 0.9f)
        f.advance(0.033f, floatArrayOf(Float.NaN)); assertTrue(f.level.all { it.isFinite() })
    }

    @Test fun counterModeVisitsManyPlacesEvenly() {
        assertEquals(BurnInPath.size, BurnInPath.toSet().size)
        assertTrue(BurnInPath.all { abs(it.x) <= 1f && abs(it.y) <= 1f })
        assertTrue(abs(BurnInPath.sumOf { it.x.toDouble() }) < 1.0 && abs(BurnInPath.sumOf { it.y.toDouble() }) < 1.0)
    }
}
