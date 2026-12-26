package com.storescore.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.ui.components.*
import com.storescore.app.ui.theme.StoreScoreTheme
import com.storescore.app.ui.theme.ThemeMode
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.model.StyleCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
class InteractionTest {
    @get:Rule val rule = createComposeRule()

    private fun show(rtl: Boolean = false, content: @Composable () -> Unit) = rule.setContent {
        CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) { StoreScoreTheme(ThemeMode.Light, reducedMotion = true, content = content) }
    }

    private fun faderAt(rtl: Boolean, xShare: Float): Float {
        var v by mutableFloatStateOf(0.5f)
        show(rtl) { Fader(v, { v = it }, "vol", "", Modifier.width(300.dp)) }
        rule.onNodeWithContentDescription("vol").performTouchInput { click(Offset(width * xShare, centerY)) }
        rule.waitForIdle()
        return v
    }

    @Test fun faderGrowsRightwardInEnglish() = assertTrue(faderAt(false, 0.9f) > 0.8f)
    @Test fun faderGrowsLeftwardInHebrew() = assertTrue(faderAt(true, 0.9f) < 0.2f)

    @Test fun faderDragsAndAnswersScreenReader() {
        var v by mutableFloatStateOf(0.2f); var releases = 0
        show { Fader(v, { v = it }, "vol", "", Modifier.width(300.dp), onRelease = { releases++ }) }
        val node = rule.onNodeWithContentDescription("vol")
        node.performTouchInput { swipe(Offset(width * 0.2f, centerY), Offset(width * 0.7f, centerY)) }
        rule.waitForIdle(); assertEquals(0.7f, v, 0.05f); assertEquals(1, releases)
        node.performSemanticsAction(SemanticsActions.SetProgress) { it(0.4f) }
        rule.waitForIdle(); assertEquals(0.4f, v, 0.001f)
    }

    @Test fun typedLengthWinsOnlyWhenValid() {
        var m by mutableIntStateOf(30)
        show { DurationPicker(m, { m = it }) }
        val field = rule.onNodeWithContentDescription("Minutes")
        field.performTextReplacement("95"); rule.waitForIdle(); assertEquals(95, m)
        field.performTextReplacement("999"); rule.waitForIdle(); assertEquals(95, m)
        rule.onNodeWithText("Enter a number from 1 to 240").assertExists()
        rule.onNodeWithText("1 hour").performClick(); rule.waitForIdle(); assertEquals(60, m)
        rule.onNodeWithText("Enter a number from 1 to 240").assertDoesNotExist()
    }

    // ---- the place in a piece, chosen on its melody ----

    /** Music of 4:23 that is heard at 1:35, and a player that goes where it is asked to, unless it does not [answer]. */
    private inner class Ride(at: Float = 95f, private val answer: Boolean = true) {
        var at by mutableFloatStateOf(at); var piece by mutableStateOf("a"); val asked = ArrayList<Float>()
        /** The second of the last picture, where the next one takes long. */
        var drawn by mutableStateOf<Int?>(null)
        @Composable fun Line(modifier: Modifier = Modifier.width(300.dp), height: Dp = 56.dp, movable: Boolean = true) =
            MelodyLine(null, { at / 263 }, drawn ?: at.toInt(), 263, modifier, height, piece = piece, last = 233f / 263, onSeek = if (movable) { to -> asked += to * 263; if (answer) this.at = to * 263 } else null)
        fun asked(vararg seconds: Float) { rule.waitForIdle(); assertEquals("$asked", seconds.size, asked.size); for ((a, b) in seconds.zip(asked)) assertEquals("$asked", a, b, 1f) }
    }
    private val dot get() = rule.onNodeWithContentDescription("Position in track")
    private fun told() = dot.fetchSemanticsNode().config[SemanticsProperties.StateDescription].replace("\u200E", "")
    private fun number() = dot.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
    private fun pass(ms: Long) { rule.waitForIdle(); rule.mainClock.advanceTimeBy(ms); rule.waitForIdle() }

    private fun dragged(rtl: Boolean) {
        val r = Ride(); show(rtl) { r.Line() }
        dot.performTouchInput { down(Offset(width * .36f, centerY)); moveTo(Offset(width * .5f, centerY)); moveTo(Offset(width * .7f, centerY)) }
        r.asked(); assertEquals("the time follows the finger", "3:04 of 4:23", told())
        dot.performTouchInput { up() }; r.asked(184f)
        dot.performTouchInput { click(Offset(width * .2f, centerY)) }; r.asked(184f, 52.6f)
    }
    @Test fun theDotFollowsAFingerAndJumpsWithATap() = dragged(false)
    /** Unlike a volume, time runs to the right in Hebrew too, as on every other player there. */
    @Test fun timeRunsTheSameWayInHebrew() = dragged(true)

    @Test fun aFingerThatScrollsThePageLeavesTheMusicAlone() {
        val r = Ride(); val page = ScrollState(0)
        show { Column(Modifier.height(220.dp).verticalScroll(page)) { Spacer(Modifier.height(120.dp)); r.Line(); Spacer(Modifier.height(900.dp)) } }
        dot.performTouchInput { down(Offset(centerX, 20.dp.toPx())); repeat(6) { moveBy(Offset(0f, -10.dp.toPx())) }; up() }
        rule.waitForIdle(); val far = page.value; assertTrue("$far", far > 0); r.asked()
        // A quick flick arrives as one movement, and it is rarely straight.
        dot.performTouchInput { down(Offset(centerX, 20.dp.toPx())); moveBy(Offset(30.dp.toPx(), -70.dp.toPx())); up() }
        rule.waitForIdle(); assertTrue("${page.value}", page.value > far); r.asked()
    }

    /** On the pages that are turned upwards. A hand that looks for the exact place also moves straight up, without a hair to the side. */
    @Test fun aFingerThatHoldsTheDotTurnsNoPage() {
        val r = Ride(); lateinit var pages: PagerState
        show { pages = rememberPagerState { 3 }; VerticalPager(pages, Modifier.width(360.dp).height(640.dp)) { page -> Column { Spacer(Modifier.height(400.dp)); if (page == 0) r.Line() } } }
        dot.performTouchInput { down(Offset(width * .36f, centerY)); repeat(4) { moveBy(Offset(15.dp.toPx(), 0f)) } }
        repeat(8) { dot.performTouchInput { moveBy(Offset(0f, -30.dp.toPx())) }; rule.waitForIdle(); assertEquals("$it", 0f, pages.currentPage + pages.currentPageOffsetFraction, 0f) }
        dot.performTouchInput { up() }; pass(1500); assertEquals(0, pages.currentPage); r.asked(147.3f)
    }

    /** The mixer is a long list. */
    @Test fun aHeldFaderDoesNotLetTheListScrollAway() {
        val list = ScrollState(0); var v by mutableFloatStateOf(0.5f)
        show { Column(Modifier.width(360.dp).height(400.dp).verticalScroll(list)) { Spacer(Modifier.height(250.dp)); Fader(v, { v = it }, "vol", "", Modifier.width(300.dp)); Spacer(Modifier.height(2000.dp)) } }
        val fader = rule.onNodeWithContentDescription("vol")
        fader.performTouchInput { down(center); repeat(4) { moveBy(Offset(12.dp.toPx(), 0f)) } }; val held = v; assertTrue("$held", held > 0.55f)
        repeat(8) { fader.performTouchInput { moveBy(Offset(0f, -20.dp.toPx())) }; rule.waitForIdle(); assertEquals("$it", 0, list.value) }
        fader.performTouchInput { up() }; assertEquals(held, v, 0.001f)
        // A finger that has hold of nothing still scrolls the list.
        fader.performTouchInput { swipe(center, center - Offset(0f, 200.dp.toPx())) }; rule.waitForIdle(); assertTrue("${list.value}", list.value > 100)
    }

    @Test fun aFingerThatIsTakenAwayHasChosenNothing() {
        val r = Ride(); show { r.Line() }
        dot.performTouchInput { down(Offset(width * .36f, centerY)); moveBy(Offset(60.dp.toPx(), 0f)); cancel() }
        r.asked(); pass(3000); assertEquals("1:35 of 4:23", told())
        dot.performTouchInput { swipe(Offset(width * .36f, centerY), Offset(width * .8f, centerY)) }; r.asked(210.4f)
    }

    @Test fun aPlaceInOnePieceMeansNothingInTheNext() {
        val r = Ride(); show { r.Line() }
        dot.performTouchInput { down(Offset(width * .36f, centerY)); moveBy(Offset(60.dp.toPx(), 0f)) }; rule.waitForIdle()
        r.piece = "b"; r.at = 0f; rule.waitForIdle(); assertEquals("0:00 of 4:23", told())
        dot.performTouchInput { moveBy(Offset(30.dp.toPx(), 0f)); up() }; r.asked(); assertEquals("0:00 of 4:23", told())
        dot.performTouchInput { click(Offset(width * .5f, centerY)) }; r.asked(131.5f)
    }

    @Test fun theDotWaitsForThePlayerButNotForEver() {
        val r = Ride(answer = false); show { r.Line() }
        dot.performTouchInput { click(Offset(width * .6f, centerY)) }; r.asked(157.8f)
        pass(1500); assertEquals("2:37 of 4:23", told())
        dot.performTouchInput { click(Offset(width * .8f, centerY)) }; r.asked(157.8f, 210.4f)
        pass(1500); assertEquals("a second choice has time of its own", "3:30 of 4:23", told())
        pass(1500); assertEquals("1:35 of 4:23", told())
    }

    @Test fun theLastSecondsCannotBeChosen() {
        val r = Ride(); show { r.Line() }
        dot.performTouchInput { down(Offset(width * .5f, centerY)); moveTo(Offset(width * .9f, centerY)); moveTo(Offset(width * 1.5f, centerY)); up() }; r.asked(233f)
        dot.performTouchInput { down(Offset(width * .5f, centerY)); moveTo(Offset(width * .1f, centerY)); moveTo(Offset(-width * .5f, centerY)); up() }; r.asked(233f, 0f)
        dot.performSemanticsAction(SemanticsActions.SetProgress) { it(263f) }; pass(500); r.asked(233f, 0f, 233f)
        assertTrue("${r.asked}", r.asked.all { it <= 233.01f })
    }

    /** Otherwise the key for forward, or a hand that pulls the dot on, would throw the music back. */
    @OptIn(ExperimentalTestApi::class)
    @Test fun musicInItsLastSecondsOnlyGoesBack() {
        val r = Ride(at = 245f); show { r.Line() }; dot.requestFocus()
        for (k in listOf(Key.DirectionRight, Key.MoveEnd)) dot.performKeyInput { pressKey(k) }; pass(500)
        dot.performSemanticsAction(SemanticsActions.SetProgress) { it(258f) }; pass(500)
        dot.performTouchInput { down(Offset(width * .8f, centerY)); moveTo(Offset(width * .9f, centerY)); moveTo(Offset(width * .99f, centerY)) }; rule.waitForIdle(); assertEquals("the dot stays with the music", "4:05 of 4:23", told())
        r.at = 247f; dot.performTouchInput { up() }; r.asked(); r.at = 256f; rule.waitForIdle(); assertEquals("and goes on with it", "4:16 of 4:23", told()); r.at = 247f
        dot.performTouchInput { click(Offset(width * .98f, centerY)) }; r.asked()
        dot.performKeyInput { pressKey(Key.DirectionLeft) }; pass(500); r.asked(233f)
        r.at = 250f; dot.performTouchInput { click(Offset(width * .92f, centerY)) }; r.asked(233f, 233f); r.at = 250f; dot.performTouchInput { click(Offset(width * .5f, centerY)) }; r.asked(233f, 233f, 131.5f)
    }

    @Test fun readersMoveTheDotAndAreNotTalkedTo() {
        val r = Ride(); show { r.Line() }
        assertEquals(263f, dot.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].range.endInclusive, 0f); assertEquals("1:35 of 4:23", told())
        // The music goes on, and only every ten seconds is anything new to be read out.
        repeat(9) { r.at++; rule.waitForIdle(); assertEquals("1:35 of 4:23", told()) }
        // A reader counts from the number that it was told, and the music has moved on since then: a step ahead must not lead back.
        repeat(3) { dot.performSemanticsAction(SemanticsActions.SetProgress) { it(number() + 13) }; rule.waitForIdle() }
        r.asked(); assertEquals("2:23 of 4:23", told())
        pass(500); r.asked(143f); assertEquals("several steps are one wish", "2:23 of 4:23", told()); pass(500)
        repeat(9) { r.at++; rule.waitForIdle() }; assertEquals("2:23 of 4:23", told()); r.at++; rule.waitForIdle(); assertEquals("2:33 of 4:23", told())
    }

    /** Or the next step would count from there. */
    @Test fun readersAreNotToldTheOldPlaceAgainWhileThePictureIsLate() {
        val r = Ride(at = 223f); r.drawn = 223; show { r.Line() }; assertEquals("3:43 of 4:23", told())
        dot.performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }; pass(500); r.asked(0f)
        repeat(10) { pass(100); assertEquals("0:00 of 4:23", told()) }
        r.drawn = null; pass(500); assertEquals("0:00 of 4:23", told())
        dot.performSemanticsAction(SemanticsActions.SetProgress) { it(number() + 39) }; pass(500); r.asked(0f, 39f)
    }

    @Test fun whatCannotBeMovedSaysSo() {
        val r = Ride(); show { r.Line(movable = false) }
        assertNull(dot.fetchSemanticsNode().config.getOrNull(SemanticsActions.SetProgress)); dot.performTouchInput { click(Offset(width * .6f, centerY)) }; r.asked(); assertEquals("1:35 of 4:23", told())
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun arrowKeysMoveTheDot() {
        val r = Ride(); show(rtl = true) { r.Line() }; dot.requestFocus()
        fun press(keys: List<Key>) { dot.performKeyInput { for (k in keys) pressKey(k) }; pass(500) }
        press(listOf(Key.DirectionRight)); r.asked(100f); press(listOf(Key.DirectionRight, Key.DirectionRight, Key.DirectionRight, Key.DirectionLeft)); r.asked(100f, 110f)
        for (k in listOf(Key.MoveHome, Key.MoveEnd)) press(listOf(k)); r.asked(100f, 110f, 0f, 233f)
        dot.performKeyInput { withKeyDown(Key.AltLeft) { pressKey(Key.DirectionLeft) } }; press(listOf(Key.DirectionUp, Key.PageUp, Key.PageDown)); r.asked(100f, 110f, 0f, 233f)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun aMouseHasTheDotFromTheFirstMoment() {
        val r = Ride(); show { r.Line() }
        dot.performMouseInput { moveTo(Offset(width * .6f, centerY)); press() }; rule.waitForIdle(); assertEquals("2:37 of 4:23", told())
        dot.performMouseInput { moveTo(Offset(width * .75f, centerY)) }; r.asked(); dot.performMouseInput { release() }; r.asked(197.2f)
        dot.performKeyInput { pressKey(Key.DirectionRight) }; pass(500); r.asked(197.2f, 202.2f)
        dot.performMouseInput { click(Offset(width * .3f, centerY), MouseButton.Secondary) }; pass(500); r.asked(197.2f, 202.2f); assertEquals("3:22 of 4:23", told())
    }

    private val items = mutableStateListOf("A", "B", "C", "D")
    private fun showList() = show {
        ReorderableColumn(items, { it }, { a, b -> items.add(b, items.removeAt(a)) }, Modifier.height(400.dp)) { _, it -> TrackRow(CoverKey(StyleCategory.CAFE, it), it, "") }
    }

    @Test fun rowsMoveByScreenReaderAction() {
        showList()
        val grip = rule.onNodeWithContentDescription("Reorder B")
        val actions = grip.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Move up", "Move down"), actions.map { it.label })
        rule.runOnIdle { actions[1].action() }
        rule.waitForIdle(); assertEquals(listOf("A", "C", "B", "D"), items.toList())
        assertEquals(1, rule.onNodeWithContentDescription("Reorder A").fetchSemanticsNode().config[SemanticsActions.CustomActions].size)
    }

    @Test fun rowsMoveByDrag() {
        showList()
        rule.onNodeWithContentDescription("Reorder A").performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, 8.dp.toPx())) }
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Reorder A").performTouchInput {
            moveBy(Offset(0f, 1f)); moveBy(Offset(0f, 1f))
            up()
        }
        rule.waitForIdle(); assertEquals(listOf("B", "C", "A", "D"), items.toList())
    }

    @Config(qualifiers = "w412dp-h1300dp")
    @Test fun everythingTappableIsLargeEnough() {
        show { MixerPage() }
        val nodes = rule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertTrue(nodes.size > 10)
        for (n in nodes) with(n.layoutInfo.density) {
            assertTrue("${n.config} ${n.touchBoundsInRoot}", n.touchBoundsInRoot.height >= 47.5.dp.toPx() && n.touchBoundsInRoot.width >= 47.5.dp.toPx())
        }
    }

    /** In a low window the melody is drawn flatter, but a finger is as thick as ever. */
    @Test fun aLowMelodyIsStillEasyToHit() {
        val r = Ride(); show { r.Line(height = 40.dp) }
        dot.performTouchInput { click(Offset(width * .6f, 44.dp.toPx())) }; r.asked(157.8f)
    }
}
