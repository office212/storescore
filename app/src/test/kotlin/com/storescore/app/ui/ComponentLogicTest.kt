package com.storescore.app.ui

import com.storescore.app.ui.components.*
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.model.StyleCategory
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.util.Locale

class ComponentLogicTest {
    private val key = CoverKey(StyleCategory.CAFE, 1)
    private fun block(s: Int, e: Int) = TimeBlock("$s", s, e, "", "", key)

    @Test fun durationScaleCoversTheRangeAndKeepsQuickChoices() {
        assertEquals(0f, DurationScale.toPosition(1), 1e-6f); assertEquals(1f, DurationScale.toPosition(240), 1e-6f)
        assertEquals(1, DurationScale.toMinutes(0f)); assertEquals(240, DurationScale.toMinutes(1f))
        for (q in DurationScale.quick) assertEquals(q, DurationScale.toMinutes(DurationScale.toPosition(q)))
        var last = 0
        for (i in 0..1000) DurationScale.toMinutes(i / 1000f).let { assertTrue(it >= last); last = it }
        for (m in 1..29) assertEquals("every short length can be reached", m, DurationScale.toMinutes(DurationScale.toPosition(m)))
    }

    @Test fun typedMinutesAreValidated() {
        assertEquals(75, DurationScale.parse(" 75 "))
        for (bad in listOf("", "0", "241", "abc", "1.5", "-3")) assertNull(bad, DurationScale.parse(bad))
    }

    @Test fun weekStartsWhereTheReaderExpects() {
        assertEquals(DayOfWeek.SUNDAY, weekOrder(Locale.forLanguageTag("he-IL")).first())
        assertEquals(DayOfWeek.SUNDAY, weekOrder(Locale.forLanguageTag("he")).first())
        assertEquals(DayOfWeek.SUNDAY, weekOrder(Locale.US).first())
        assertEquals(DayOfWeek.MONDAY, weekOrder(Locale.UK).first())
        assertEquals(7, weekOrder(Locale.UK).toSet().size)
    }

    @Test fun rulerStretchesShortBlocksAndStaysInOrder() {
        val r = TimeRuler(listOf(block(600, 615), block(480, 600)), 420, 720, perHour = 60f, minBlock = 48f)
        assertEquals(0f, r.y(420), 0f); assertEquals(60f, r.y(480), .01f); assertEquals(180f, r.y(600), .01f)
        assertEquals(228f, r.y(615), .01f); assertEquals(228f + 105f, r.height, .01f)
        for (m in 421..720) assertTrue(r.y(m) >= r.y(m - 1))
    }

    @Test fun rulerSurvivesOddInput() {
        val r = TimeRuler(listOf(block(0, 100), block(90, 130), block(200, 200), block(1430, 1500)), 60, 1440, 60f, 48f)
        for (m in 61..1440) assertTrue(r.y(m) >= r.y(m - 1))
        assertEquals(0f, TimeRuler(emptyList(), 0, 60, 60f, 48f).y(-5), 0f)
    }

    @Test fun timesAreIsolatedAndShort() {
        fun bare(s: String) = s.replace("\u200E", "")
        assertEquals("09:05", bare(TimeText.clock(545, true))); assertEquals("12:00 AM", bare(TimeText.clock(1440, false))); assertEquals("12:30 PM", bare(TimeText.clock(750, false)))
        assertEquals("9:00–11:30 AM", bare(TimeText.range(540, 690, false))); assertEquals("11:30 AM–12:00 PM", bare(TimeText.range(690, 720, false)))
        assertEquals("1:02:09", bare(TimeText.elapsed(3729)))
        assertTrue(TimeText.range(540, 720, true).startsWith("\u200E"))
    }
}
