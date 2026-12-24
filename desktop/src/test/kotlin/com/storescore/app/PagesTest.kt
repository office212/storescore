package com.storescore.app

import com.storescore.app.core.PlayerStatus
import com.storescore.app.di.DesktopGraph
import com.storescore.app.ui.nav.Route
import com.storescore.engine.catalog.Styles
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.Playlist
import com.storescore.engine.session.SessionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the real pages say, and what a click on them does, while the music under them changes. */
class PagesTest {
    private val line = "Position in track"
    private fun DesktopGraph.now() = graph.player.state.value.now
    private fun DesktopGraph.play(style: String, seed: Long) = graph.player.play(SessionSource.Endless(PlayItem.Style(style, style, seed)), Styles.find(style)!!.name)
    /** "1:45 of 3:30" */
    private fun Stage.heard() = state(line)!!.substringBefore(' ').split(':').let { it[0].toInt() * 60 + it[1].toInt() }
    private fun on(route: Route, d: DesktopGraph = desk(look()), act: Stage.(DesktopGraph) -> Unit) = try { d.start(false); stage(d, 400, 860, start = route) { act(d) } } finally { d.close() }

    @Test fun `what somebody marks on Create is shown as marked, and a second click takes it back`() = on(Route.Create) { d ->
        fun piece() = d.library.data.value.pieces.single()
        click("Favorite"); assertTrue(piece().favorite); assertTrue(isOn("Favorite"))
        click("Save"); assertTrue(piece().kept); assertTrue(isOn("Saved"))
        click("Favorite"); assertFalse(piece().favorite); assertFalse(isOn("Favorite"))
        click("Saved"); assertEquals(0, d.library.data.value.pieces.size); assertFalse(isOn("Save"))
    }

    @Test fun `the time on Create is that of the music, also after somebody chose another place`() = on(Route.Create) { d ->
        click(names().first { it.startsWith("Play ") }); until("music") { (d.now()?.positionMs ?: 0) > 1000 }
        val at = find(line); click(at.left + at.width / 2, at.top + 26); until("the new place", 5) { d.now()!!.positionMs > d.now()!!.durationMs * .49 }; settle(3000)
        assertEquals(d.now()!!.positionMs / 1000f, heard().toFloat(), 12f)
    }

    @Test fun `a mark belongs to the piece that is heard`() = on(Route.NowPlaying) { d ->
        val keep = "Keep this track"
        d.play("bossa-cafe", 5); until("music") { d.now() != null }; settle(); click(keep); assertTrue(isOn(keep))
        val first = d.now()!!.request; d.graph.player.next(); until("the next piece") { d.now()?.request.let { it != null && it != first } }; settle(1500)
        assertFalse("nobody has kept this one", isOn(keep)); click(keep); assertTrue(isOn(keep)); assertEquals(2, d.library.data.value.pieces.size)
        // The same for the heart of a style, when a day program goes from one to the next.
        d.library.update { it.copy(favoriteStyles = listOf("bossa-cafe")) }; go(Route.Home); find("Remove ${Styles.find("bossa-cafe")!!.name.en} from favorites")
        d.play("wedding-joy_two-step", 6); until("other music") { d.now()?.styleId == "wedding-joy_two-step" }; settle(1500); find("Add ${Styles.find("wedding-joy_two-step")!!.name.en} to favorites")
    }

    @Test fun `every page says that the music got stuck and offers silence, and none breaks`() {
        val broken = Broken()
        on(Route.Home, desk(look(), parts = broken.parts)) { d ->
            d.play("bossa-cafe", 7); until("stuck") { d.graph.player.state.value.status == PlayerStatus.ERROR }
            for (r in listOf(
                Route.Home, Route.NowPlaying, Route.Counter, Route.Create, Route.Band, Route.BandStyle, Route.Styles, Route.Style("bossa-cafe"), Route.Day, Route.Library, Route.Mixer, Route.Instruments(),
                Route.NewPiece("bossa-cafe"), Route.Settings, Route.Reliability, Route.Certificates, Route.About,
            )) {
                go(r, 800); assertTrue("$r, ${d.graph.player.state.value.status}: ${names()}", "The music got stuck" in names() && "Stop trying" in names())
            }
            go(Route.Create); click("Stop trying"); until("silence", 5) { d.graph.player.state.value.status == PlayerStatus.IDLE }; settle(); assertFalse("The music got stuck" in names())
        }
    }

    @Test fun `a long piece is never ready up to a time that is over`() = on(Route.NowPlaying) { d ->
        val piece = PieceRequest("bossa-cafe", 7, 240 * 60)
        d.graph.player.play(SessionSource.OfPlaylist(Playlist("p", "long", listOf(PlayItem.LongForm("a", piece, "long")))), Styles.find("bossa-cafe")!!.name)
        until("music") { (d.now()?.positionMs ?: 0) > 1000 }
        fun ready() = names().first { it.startsWith("Ready up to ") }.removePrefix("Ready up to ").split(':').fold(0) { all, n -> all * 60 + n.toInt() }
        for (minute in listOf(0, 20, 100)) {
            if (minute > 0) d.graph.player.seek(piece, minute * 60_000L)
            settle(2000); val now = d.now()!!.positionMs / 1000; assertTrue("$minute: ready up to ${ready()} s, heard $now s", ready() >= now)
        }
    }
}
