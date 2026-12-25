package com.storescore.app.core

import com.storescore.app.testing.FakeLibrary
import com.storescore.app.testing.FakePlayer
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.*
import com.storescore.engine.recipe.ProposalFeed
import com.storescore.engine.recipe.Recipes
import com.storescore.engine.session.*
import com.storescore.engine.share.Shared
import com.storescore.engine.synth.SynthBank
import org.junit.Assert.*
import org.junit.Test

class StudioTest {
    private val recipes = Recipes(Styles, SynthBank, ProceduralComposer)
    private val library = FakeLibrary(); private val player = FakePlayer()
    private var now = 10_000L; private var seed = 0L
    private fun studio() = RealStudio(library, player, recipes, { now }, { ++seed })
    private val takht = MusicRecipe("cairo-cafe", listOf(Core.OUD, Core.QANUN, Core.KIT_DARBUKA))
    private val RealStudio.feed get() = state.value.feed!!

    @Test fun `a change gives new proposals at once, leaves the music alone, and can be taken back`() {
        val s = studio(); assertNull(s.state.value.feed)
        s.open(takht); val first = s.feed.at(0)
        s.play(first); player.calls.clear()
        assertEquals("the ones after it are next", (1..3).map(s.feed::request), player.proposals)
        now += 6000
        s.change { it.copy(instruments = it.instruments + Core.NEY) }
        assertEquals(4, s.feed.at(0).instruments.values.toSet().size); assertNotEquals(first.request, s.feed.at(0).request)
        assertEquals("not a word to the player", emptyList<String>(), player.calls)
        assertEquals("but it makes the new ones ready", (0..2).map(s.feed::request), player.proposals)
        s.change { it.copy(instruments = it.instruments - Core.NEY) }; assertEquals(first, s.feed.at(0))
    }

    @Test fun `dragging a slider is one step back`() {
        val s = studio(); s.open(takht)
        now += 5000; for (b in 80..100) { now += 50; s.change { it.copy(bpm = b) } }
        assertEquals(100, s.feed.at(3).bpm); assertTrue(s.state.value.canGoBack)
        s.back(); assertEquals(takht, s.feed.recipe); assertFalse(s.state.value.canGoBack)
    }

    @Test fun `keep going plays the stream from the tapped card on, otherwise the piece alone`() {
        val s = studio(); s.open(takht); s.setLength(300); val p = s.feed.at(4); s.play(p)
        val item = (player.played as SessionSource.Endless).item as PlayItem.Recipe
        assertEquals(p.request, ProposalFeed.request(item.recipe, item.seed, item.from.toLong(), item.trackSec!!, item.like))
        s.setKeepGoing(false); s.play(p)
        assertEquals(p.request, ((player.played as SessionSource.OfPlaylist).playlist.items.single() as PlayItem.Fixed).request)
        assertEquals(listOf(takht), library.data.value.recentRecipes)
    }

    @Test fun `relatives play on as relatives, and a card of the stream before still plays`() {
        val s = studio(); s.open(takht); val p = s.feed.at(2)
        s.moreLikeThis(p); val q = s.feed.at(1); s.play(q)
        val item = (player.played as SessionSource.Endless).item as PlayItem.Recipe
        assertEquals(q.request, ProposalFeed.request(item.recipe, item.seed, item.from.toLong(), item.trackSec!!, item.like))
        s.play(p); assertEquals(2, ((player.played as SessionSource.Endless).item as PlayItem.Recipe).from)
        s.back(); assertEquals(p, s.feed.at(2))
    }

    @Test fun `the stream is there again after a restart, relatives too`() {
        val s = studio(); s.open(takht); s.setLength(3600); s.setKeepGoing(false); s.moreLikeThis(s.feed.at(1))
        val text = SessionCodec.encode(LibraryData.serializer(), library.data.value)
        assertEquals(library.data.value, SessionCodec.decode(LibraryData.serializer(), text))
        val again = studio()
        assertEquals(3600, again.state.value.lengthSec); assertFalse(again.state.value.keepGoing)
        assertEquals((0..3).map(s.feed::at), (0..3).map(again.feed::at)); assertEquals(s.feed.likeness!!.request, again.feed.likeness!!.request)
    }

    @Test fun `a link brings its own stream and length, and the way back leads to the one before`() {
        val s = studio(); s.open(takht); val before = s.feed.at(0); val m = Shared.Music(takht.copy(bpm = 90), 77, 120, 3); player.calls.clear()
        s.open(m)
        assertEquals(recipes.feed(takht.copy(bpm = 90), 77, 120).at(3), s.feed.at(3)); assertEquals(3, s.state.value.first); assertEquals(120, s.state.value.lengthSec)
        assertEquals("a link never plays", emptyList<String>(), player.calls)
        s.open(m); s.back(); assertFalse("loaded again, it is still one step", s.state.value.canGoBack); assertEquals(before.request.seed, s.feed.at(0).request.seed); assertEquals(0, s.state.value.first)
    }

    @Test fun `heart, save and named recipes`() {
        val s = studio(); s.open(takht); val p = s.feed.at(0)
        library.toggleFavorite(p, false); assertTrue(library.data.value.isFavorite(p.request)); assertEquals(1, library.data.value.pieces.size)
        assertTrue("whatever the mixer", library.data.value.isFavorite(p.request.copy(mixer = MixerState().with(Role.LEAD, PartMix(mute = true)))))
        library.toggleFavorite(p, false); assertEquals(0, library.data.value.pieces.size)
        library.save(p, "Mine"); library.toggleFavorite(p, true); library.toggleFavorite(p, true)
        assertEquals("Mine", library.data.value.pieces.single().title); assertFalse(library.data.value.pieces.single().favorite)
        library.saveRecipe(takht, "A"); library.saveRecipe(takht, "B"); assertEquals(listOf("B"), library.data.value.recipes.map { it.name })
        library.removeRecipe(library.data.value.recipes[0].id); assertEquals(0, library.data.value.recipes.size)
    }

    @Test fun `what version 0,9,0 wrote still loads`() {
        val old = """{"schema":1,"data":{"version":1,"settings":{"theme":"DARK","businessType":"CAFE","crossfadeSec":8},"favoriteStyles":["bossa-cafe"],"recentStyles":["cairo-cafe"],
            "pieces":[{"id":"s1","title":"Slow Light","request":{"styleId":"bossa-cafe","seed":77,"durationSec":263,"mixer":{"parts":{"BASS":{"volume":0.5}}}},"savedAtEpochMs":5,"longForm":false}],
            "playlists":[{"id":"p","name":"Evening","items":[{"type":"preset","id":"1","presetId":"soft-jazz","seed":3},{"type":"saved","id":"2","request":{"styleId":"bossa-cafe","seed":77,"durationSec":263},"title":"Slow Light"}]}]}}"""
        val d = com.storescore.app.data.FileLibrary.parse(old)!!
        assertEquals("CAFE", d.settings.businessType); assertEquals(8, d.settings.crossfadeSec)
        assertEquals(PieceRequest("bossa-cafe", 77, 263, MixerState().with(Role.BASS, PartMix(volume = 0.5f))), d.pieces.single().request)
        assertTrue(d.pieces.single().kept); assertEquals(2, d.playlists.single().items.size); assertNull(d.studio.recipe)
    }
}
