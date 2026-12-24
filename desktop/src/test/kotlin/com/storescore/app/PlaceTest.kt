package com.storescore.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerButton
import com.storescore.app.core.LanguageChoice
import com.storescore.app.core.PlayerStatus
import com.storescore.app.di.DesktopGraph
import com.storescore.app.export.locale
import com.storescore.app.ui.nav.Route
import com.storescore.engine.catalog.Presets
import com.storescore.engine.model.L10n
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.SessionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The dot on the melody, moved the way people move it: screens, player and engine, and a speaker that keeps the time. */
class PlaceTest {
    private fun DesktopGraph.now() = graph.player.state.value.now!!
    private fun DesktopGraph.share() = now().let { it.positionMs.toFloat() / it.durationMs }
    /** A point on the melody, by its share from the left. */
    private fun Rect.at(share: Float) = Offset(left + width * share, top + 30f)

    private fun playing(language: LanguageChoice, act: Stage.(DesktopGraph, Rect) -> Unit) {
        val d = desk(look(language)); d.start(false)
        d.graph.player.play(SessionSource.Endless(PlayItem.Style("1", Presets.beginner.first().styles.first().styleId, 7)), L10n("Test", "בדיקה"))
        try {
            stage(d, start = Route.NowPlaying) {
                until("music") { (d.graph.player.state.value.now?.positionMs ?: 0) > 1000 }; settle()
                act(d, find(if (language == LanguageChoice.HEBREW) "מיקום בקטע" else "Position in track"))
            }
        } finally { d.close() }
    }

    @Test fun `the mouse takes the dot along, from left to right in both languages`() {
        for (l in listOf(LanguageChoice.ENGLISH, LanguageChoice.HEBREW)) playing(l) { d, line ->
            drag(line.at(0.1f), line.at(0.6f)) { assertTrue("asked before the button was let go", d.share() < 0.3f); shoot("playing_held_${if (l == LanguageChoice.HEBREW) "iw" else "en"}") }
            until("the new place", 5) { d.share() > 0.59f }
            repeat(50) { settle(40); assertTrue("${d.share()}", d.share() in 0.59f..0.70f) }
        }
    }

    @Test fun `a click is enough, the other button and the wheel do nothing`() = playing(LanguageChoice.ENGLISH) { d, line ->
        val p = line.at(0.8f)
        click(p.x, p.y, PointerButton.Secondary); wheel(p, Offset(0f, 2f)); wheel(p, Offset(2f, 0f)); settle(2000); assertTrue("${d.share()}", d.share() < 0.3f)
        click(p.x, p.y); until("the new place", 5) { d.share() > 0.79f }
    }

    @Test fun `after a click the arrows go on, and the space bar still pauses`() = playing(LanguageChoice.HEBREW) { d, line ->
        val p = line.at(0.3f); click(p.x, p.y); until("the click", 5) { d.share() > 0.29f }
        val before = d.now().positionMs
        repeat(4) { press(Key.DirectionRight) }; until("twenty seconds later", 5) { d.now().positionMs >= before + 19_000 }
        press(Key.Spacebar); until("paused", 5) { d.graph.player.state.value.status == PlayerStatus.PAUSED }
        press(Key.MoveHome); until("the beginning", 5) { d.now().positionMs == 0L }
        assertEquals(PlayerStatus.PAUSED, d.graph.player.state.value.status)
    }
}
