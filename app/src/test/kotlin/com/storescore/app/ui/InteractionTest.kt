package com.storescore.app.ui

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.ui.components.*
import com.storescore.app.ui.theme.StoreScoreTheme
import com.storescore.app.ui.theme.ThemeMode
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.model.StyleCategory
import org.junit.Assert.assertEquals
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
}
