package com.storescore.app.ui

import androidx.compose.ui.input.key.Key
import com.storescore.app.testing.Shop
import com.storescore.app.ui.components.*
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.play.placeFor
import java.time.DayOfWeek
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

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

    @Test fun keysMoveTheMusicByFiveSecondsOrMoreInALongPiece() {
        for ((total, step) in listOf(60 to 5f, 263 to 5f, 14_400 to 144f)) {
            assertEquals(step, (keyPlace(Key.DirectionRight, .5f, total)!! - .5f) * total, .1f); assertEquals(step, (.5f - keyPlace(Key.DirectionLeft, .5f, total)!!) * total, .1f)
            assertEquals(0f, keyPlace(Key.MoveHome, .5f, total)); assertEquals(1f, keyPlace(Key.MoveEnd, .5f, total))
            // The page is scrolled with these, also by somebody who has just clicked on the line.
            for (k in listOf(Key.PageUp, Key.PageDown, Key.DirectionUp, Key.DirectionDown, Key.Spacebar, Key.Escape, Key.Tab, Key.Enter)) assertNull(keyPlace(k, .5f, total))
        }
    }

    @Test fun theLastPlaceLeavesSomethingToHear() {
        for ((seconds, last) in listOf(263 to 233, 60 to 30, 30 to 0, 4 to 0)) {
            assertEquals(last * 1000L, Shop.now(seconds = seconds).lastMs); val length = seconds * 1000L
            assertEquals("the player goes as far as the dot", last * 1000L, placeFor(Long.MAX_VALUE, 0, length)); assertEquals(0L, placeFor(-5, 0, length))
            // From within the last seconds one only gets back.
            val now = length - 1000; assertNull(placeFor(now, now, length)); assertNull(placeFor(length, now, length)); assertEquals(last * 1000L, placeFor(now - 1, now, length))
        }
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
