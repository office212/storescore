package com.storescore.app.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.core.*
import com.storescore.app.testing.*
import com.storescore.app.ui.nav.*
import com.storescore.app.ui.screens.Catalog
import com.storescore.engine.catalog.BusinessType
import com.storescore.engine.catalog.Presets
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.Role
import com.storescore.engine.session.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** What a shop owner does, from the outside: taps on words, and what reaches the player. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class FlowTest {
    @get:Rule val rule = createComposeRule()
    @Before fun catalog() = Catalog.warmUp()

    private val restoration by lazy { StateRestorationTester(rule) }

    private var link by androidx.compose.runtime.mutableStateOf<String?>(null)
    private fun open(g: FakeGraph, route: Route? = Route.Home, onLanguage: (LanguageChoice) -> Unit = {}) = restoration.setContent {
        CompositionLocalProvider(LocalClock provides SHOP_CLOCK, LocalInstruments provides FakeBank) { AppRoot(g.graph, onLanguage, route, link = link, onLink = { link = null }) }
    }

    @Test fun `a link shows its music to somebody new, and plays nothing`() {
        val g = FakeGraph(); link = "style=dinner-jazz&minutes=3&seed=7&bpm=xyz"; open(g, null)
        rule.waitUntil(5000) { link == null }; rule.waitForIdle()
        rule.onNodeWithText("What kind of business?").assertDoesNotExist()
        assertEquals("dinner-jazz", g.graph.studio.state.value.feed!!.recipe.styleId); assertEquals(180, g.graph.studio.state.value.lengthSec)
        rule.onNodeWithText("Not everything in the link was understood: xyz").assertIsDisplayed()
        assertTrue(g.player.calls.isEmpty())
    }

    @Test fun `a day program from a link waits for a yes and can be undone`() {
        val g = Shop.graph(player = PlayerState()); val mine = g.library.data.value.week; link = "day=08:00-dinner-jazz,20:00&sat=closed"; open(g)
        rule.waitUntil(5000) { rule.onAllNodesWithText("Use this program").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(mine, g.library.data.value.week); tap("Use this program")
        val now = g.library.data.value.week!!; assertEquals(6, now.days.size); assertEquals(mine!!.exceptions, now.exceptions)
        tap("Undo"); assertEquals(mine, g.library.data.value.week); assertTrue(g.player.calls.isEmpty())
    }

    /** Pages are long and only composed where they are seen. */
    private fun find(text: String) { rule.onAllNodes(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange)).onFirst().performScrollToNode(hasText(text)) }
    private fun tap(text: String) = rule.onAllNodes(hasText(text) and hasClickAction()).onFirst().performClick()
    private fun touch(description: String) = rule.onAllNodes(hasContentDescription(description, substring = true) and hasClickAction()).onFirst().performClick()
    private val FakePlayer.preset get() = ((played as SessionSource.Endless).item as PlayItem.Preset).presetId

    @Test fun `one tap on the kind of business plays its music and opens the player`() {
        val g = FakeGraph(); open(g, null)
        rule.onNodeWithText("What kind of business?").assertIsDisplayed()
        tap("Bakery")
        assertEquals(listOf("play"), g.player.calls)
        assertEquals(Presets.firstFor(BusinessType.BAKERY).id, g.player.preset)
        assertEquals("BAKERY", g.library.data.value.settings.businessType)
        rule.onNodeWithContentDescription("Close the player").assertIsDisplayed().performClick()
        find("Ready mixes")
        rule.onNodeWithText("What kind of business?").assertDoesNotExist()
    }

    @Test fun `an owner who comes back does not see the question again`() {
        open(Shop.graph(player = PlayerState()), null)
        rule.onNodeWithText("What kind of business?").assertDoesNotExist()
        rule.onNodeWithText("Tamar Coffee").assertIsDisplayed()
    }

    @Test fun `a style that is looked at is made ready`() {
        val g = FakeGraph(); open(g, Route.Style("dinner-jazz"))
        rule.waitUntil(5000) { g.player.expected != null }
        assertEquals("dinner-jazz", ((g.player.expected as SessionSource.Endless).item as PlayItem.Style).styleId)
        assertTrue(g.player.calls.isEmpty())
    }

    @Test fun `the day starts with one tap`() {
        val g = Shop.graph(player = PlayerState()); open(g)
        tap("Start the day")
        assertEquals(g.library.data.value.week, (g.player.played as SessionSource.Week).program)
    }

    @Test fun `without a program home offers a ready day and stores it for the week`() {
        val g = Shop.graph(player = PlayerState(), program = false); open(g)
        find("Use this day"); tap("Use this day")
        val week = g.library.data.value.week!!
        assertTrue(Validation.check(week).isEmpty())
        assertNull(week.programOn(SHOP_TIME.toLocalDate().plusDays(4)))
        rule.onNodeWithText("Today, Tuesday").assertIsDisplayed()
    }

    @Test fun `a playlist is made, filled and played`() {
        val g = Shop.graph(player = PlayerState()); open(g, Route.Library)
        tap("New playlist")
        val id = g.library.data.value.playlists.first { it.name.startsWith("Playlist") }.id
        tap("Add music")
        tap("Soft Jazz")
        tap("Oud and Qanun")
        tap("Done")
        val list = g.library.data.value.playlists.first { it.id == id }
        assertEquals(listOf("soft-jazz", "oud-and-qanun"), list.items.map { (it as PlayItem.Preset).presetId })
        assertTrue(list.items.all { (it as PlayItem.Preset).limit == ItemLimit.Minutes(30) })
        tap("Play")
        assertEquals(id, (g.player.played as SessionSource.OfPlaylist).playlist.id)
    }

    @Test fun `a removed part of a playlist comes back with undo`() {
        val g = Shop.graph(player = PlayerState()); open(g, Route.Playlist("p1"))
        touch("More options for Dinner Jazz")
        tap("Remove")
        assertEquals(listOf("1", "3", "4"), g.library.data.value.playlists[0].items.map { it.id })
        tap("Undo")
        rule.waitForIdle()
        assertEquals(listOf("1", "2", "3", "4"), g.library.data.value.playlists[0].items.map { it.id })
    }

    @Test fun `a piece gets exactly the length that was typed, and never one out of range`() {
        val g = Shop.graph(player = PlayerState()); open(g, Route.NewPiece("grand-lobby"))
        val field = rule.onNode(hasSetTextAction() and hasText("60"))
        field.performTextReplacement("241")
        rule.onNodeWithText("Enter a number from 1 to 240", substring = true).assertExists()
        rule.onNode(hasSetTextAction() and hasText("241")).performTextReplacement("37")
        restoration.emulateSavedInstanceStateRestore()
        tap("Create and play")
        val saved = g.library.data.value.pieces.first()
        assertEquals(37 * 60, saved.request.durationSec)
        assertEquals("grand-lobby", saved.request.styleId)
        assertTrue(saved.longForm)
        assertEquals(saved.request, ((g.player.played as SessionSource.OfPlaylist).playlist.items.single() as PlayItem.LongForm).request)
    }

    @Test fun `a music code out of shape cannot be used`() {
        open(Shop.graph(player = PlayerState()), Route.NewPiece("grand-lobby"))
        tap("I have a music code")
        rule.onNode(hasSetTextAction() and hasContentDescription("Music code")).performTextInput("ABC")
        rule.onNodeWithText("A code has 13 letters and digits").assertExists()
        rule.onNode(hasText("Create and play") and hasClickAction()).assertIsNotEnabled()
    }

    @Test fun `the language choice reaches the activity`() {
        var chosen: LanguageChoice? = null
        open(Shop.graph(), Route.Settings) { chosen = it }
        tap("Language")
        tap("עברית")
        rule.runOnIdle { assertEquals(LanguageChoice.HEBREW, chosen) }
    }

    @Test fun `the first screen offers the other language`() {
        var chosen: LanguageChoice? = null
        open(FakeGraph(), null) { chosen = it }
        tap("עברית")
        rule.runOnIdle { assertEquals(LanguageChoice.HEBREW, chosen) }
    }

    @Test fun `a style count is only shown once a test has proved it`() {
        open(Shop.graph(), Route.Styles)
        if (com.storescore.engine.catalog.ProofFile.provenCount == null) rule.onAllNodesWithText(Styles.all.size.let { "%,d".format(it) }, substring = true).assertCountEquals(0)
    }

    @Test fun `an instrument is swapped while the music plays`() {
        val g = Shop.graph(); open(g, Route.Mixer)
        touch("Swap Double bass")
        rule.onNode(hasSetTextAction()).performTextInput("cello")
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitUntil(5_000) { rule.onAllNodes(hasText("Cello") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        tap("Cello")
        assertEquals("cello", g.player.state.value.mixer.of(Role.BASS).instrumentId)
        assertFalse("play" in g.player.calls)
    }

    // ---- another place in the music ----

    private val lines get() = rule.onAllNodes(hasContentDescription("Position in track"))
    private fun androidx.compose.ui.test.TouchInjectionScope.on(share: Float) = androidx.compose.ui.geometry.Offset(width * share, height * .3f)

    @Test fun `a finger on the melody takes the music along, and a pause stays a pause`() {
        val g = Shop.graph(); open(g, Route.NowPlaying); val line = lines.onFirst()
        line.performTouchInput { down(on(.36f)); moveTo(on(.5f)); moveTo(on(.6f)); up() }; rule.waitForIdle()
        assertEquals(listOf("seek 157"), g.player.calls); assertEquals(PlayerStatus.PLAYING, g.player.state.value.status)
        touch("Pause"); line.performTouchInput { click(on(.2f)) }; rule.waitForIdle()
        assertEquals(listOf("seek 157", "pause", "seek 52"), g.player.calls); assertEquals(PlayerStatus.PAUSED, g.player.state.value.status)
    }

    @Test fun `in the stream of proposals only the melody that is heard can be moved, and a swipe still turns the page`() {
        val g = Shop.graph(); g.graph.studio.open(com.storescore.engine.model.MusicRecipe("cairo-cafe", listOf("oud", "qanun", "kit_darbuka")))
        val p = g.graph.studio.state.value.feed!!.at(0)
        g.player.state.value = PlayerState(PlayerStatus.PLAYING, sourceTitle = p.title, now = NowPlaying(p.request, p.title, p.request.styleId, null, 210_000, 74_000, p.instruments.toList(), 1f))
        open(g, Route.Create); val movable = SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetProgress) and hasContentDescription("Position in track")
        rule.onAllNodes(movable).assertCountEquals(1)
        rule.onNode(movable).performTouchInput { click(on(.5f)) }; rule.waitForIdle(); assertEquals(listOf("seek 105"), g.player.calls)
        rule.onNode(movable).performTouchInput { swipe(on(.5f), on(.55f) - androidx.compose.ui.geometry.Offset(0f, 500f), 150) }; rule.waitUntil(5000) { "play" in g.player.calls }
        assertEquals(listOf("seek 105", "play"), g.player.calls); assertEquals("the next card plays", 1, ((g.player.played as SessionSource.Endless).item as PlayItem.Recipe).from)
    }

    // ---- music that could not be made ----

    private fun stuck(route: Route) {
        val g = Shop.graph(player = Shop.playingPreset().copy(status = PlayerStatus.ERROR, now = null, next = null)); open(g, route)
        rule.onAllNodesWithText("StoreScore keeps trying by itself", substring = true).onFirst().assertExists(); lines.assertCountEquals(0)
        rule.onAllNodes(hasContentDescription("Play") and hasClickAction()).onFirst().performClick(); assertEquals("the same music, at once", listOf("continueLast"), g.player.calls)
        tap("Stop trying"); assertEquals(listOf("continueLast", "stop"), g.player.calls)
    }
    @Test fun `music that got stuck can be tried at once or given up, in the player`() = stuck(Route.NowPlaying)
    @Test fun `music that got stuck can be tried at once or given up, on the first page`() = stuck(Route.Home)

    @Test fun `every tab opens`() {
        open(Shop.graph())
        for ((tab, there) in listOf("Styles" to "Middle Eastern", "Day" to "Today, Tuesday", "Mine" to "Friday evening", "Home" to "Tamar Coffee")) {
            rule.onNode(hasText(tab) and isSelectable()).performClick()
            rule.onNodeWithText(there).assertIsDisplayed()
        }
    }
}
