package com.storescore.app.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.R
import com.storescore.app.ui.theme.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment

@RunWith(AndroidJUnit4::class)
class ThemeTest {
    private fun ratio(a: Color, b: Color): Float {
        val x = a.luminance() + 0.05f; val y = b.luminance() + 0.05f
        return maxOf(x, y) / minOf(x, y)
    }

    @Test fun textContrast() {
        for ((name, c) in mapOf("light" to LightStoreColors, "dark" to DarkStoreColors, "counter" to CounterStoreColors)) {
            val grounds = listOf(c.background, c.surface, c.raised, c.recessed)
            val pairs = grounds.flatMap { g -> listOf("ink" to (c.ink to g), "inkMuted" to (c.inkMuted to g), "accent" to (c.accent to g)) } + listOf(
                "onPrimary" to (c.onPrimary to c.primary), "onPrimarySoft" to (c.onPrimarySoft to c.primarySoft),
                "onWarningSoft" to (c.onWarningSoft to c.warningSoft), "warning" to (c.warning to c.warningSoft), "onDanger" to (c.onDanger to c.danger),
                "danger" to (c.danger to c.raised), "danger on room" to (c.danger to c.background), "success" to (c.success to c.surface),
            )
            for ((what, p) in pairs) println("$name $what ${"%.2f".format(ratio(p.first, p.second))}")
            for ((what, p) in pairs) assertTrue("$name $what ${ratio(p.first, p.second)}", ratio(p.first, p.second) >= 4.5f)
            for (g in listOf(c.background, c.surface)) assertTrue("$name edge ${ratio(c.edge, g)}", ratio(c.edge, g) >= 3f)
        }
        assertEquals(Color.Black, CounterStoreColors.background)
    }

    @Test fun windowColoursMatchTokens() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        RuntimeEnvironment.setQualifiers("notnight")
        assertEquals(LightStoreColors.background.toArgb(), app.getColor(R.color.window_background))
        RuntimeEnvironment.setQualifiers("night")
        assertEquals(DarkStoreColors.background.toArgb(), app.getColor(R.color.window_background))
    }
}
