package com.storescore.engine.session

import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Rng
import org.junit.Assert.*
import org.junit.Test

class PlaylistTest {
    private fun minutes(n: Int) = ItemLimit.Minutes(n)

    @Test fun `runtime counts overlaps once`() {
        assertEquals(Runtime.Exact(300), playlist(saved("a", 300)).runtime())
        assertEquals(Runtime.Exact(300 + 200 + 600 - 2 * 6), playlist(saved("a", 300), saved("b", 200), style("c", minutes(10))).runtime())
        assertEquals(Runtime.Exact(3600), playlist(style("c", minutes(60))).runtime())
        assertEquals(Runtime.Exact(0), playlist().runtime())
        assertEquals(Runtime.Endless, playlist(saved("a", 300)).copy(repeat = RepeatRule.ALL).runtime())
        assertEquals(Runtime.Endless, playlist(style("a")).runtime())
        assertEquals(Runtime.Exact(300), playlist(saved("a", 300)).copy(repeat = RepeatRule.ONE).singlePass())
    }

    @Test fun `every length in minutes is met to the second by natural tracks`() {
        for (fade in 4..8) for (m in (1..90) + listOf(240, 720, 1440)) {
            val lengths = Lengths.forSpan(m * 60, fade, Rng(m * 31L + fade))
            assertEquals(m * 60, lengths.sum() - (lengths.size - 1) * fade)
            if (m >= 3) assertTrue("$m min: ${lengths.toList()}", lengths.all { it in MIN_TRACK_SEC..MAX_TRACK_SEC })
        }
    }

    @Test fun `planned playlists last exactly the displayed runtime`() {
        val r = Rng(1)
        repeat(300) {
            val p = Random.playlist(r).copy(repeat = RepeatRule.OFF)
            val shown = p.runtime() as? Runtime.Exact ?: return@repeat
            val s = sessions.playlist(p)!!
            assertEquals(shown.seconds * SR, s.totalFrames)
            if (p.items.isEmpty()) assertTrue(s.tracks.isEmpty())
            else {
                assertEquals(0, s.tracks.last().track.crossfadeOutFrames)
                assertEquals(p.items.map { it.id }.toSet(), s.tracks.map { it.track.itemId }.toSet())
            }
        }
    }

    @Test fun `endless preset uses every style before repeating and varies lengths`() {
        for ((name, n) in listOf("cafe" to 5, "duo" to 2)) {
            val tracks = planner.plan(SessionSource.Endless(preset("x", name)), at("2026-01-01T09:00"), JLM).from().take(400).toList()
            assertTrue(tracks.zipWithNext().none { (a, b) -> a.request.styleId == b.request.styleId })
            for (round in tracks.chunked(n)) assertEquals(n, round.map { it.request.styleId }.toSet().size)
            assertTrue(tracks.all { it.request.durationSec in MIN_TRACK_SEC..MAX_TRACK_SEC })
            assertTrue(tracks.map { it.request.durationSec }.toSet().size > 60)
            assertEquals(400, tracks.map { it.request.seed }.toSet().size)
        }
    }

    @Test fun `far away moments are found without walking there`() {
        val plan = planner.plan(SessionSource.Endless(preset("x")), at("2026-01-01T09:00"), JLM)
        val started = System.nanoTime()
        val far = 10L * 365 * 86_400 * SR
        val track = plan.trackAt(far)!!
        assertTrue(far in track.startFrame until track.handoverFrame)
        assertEquals(track, plan.trackAt(track.startFrame))
        assertTrue((System.nanoTime() - started) / 1_000_000 < 500)
    }

    @Test fun `repeat all brings new music but the same saved tracks`() {
        val p = playlist(saved("a", 100), style("b", ItemLimit.Tracks(2))).copy(repeat = RepeatRule.ALL)
        val tracks = planner.plan(SessionSource.OfPlaylist(p), at("2026-01-01T09:00"), JLM).from().take(30).toList()
        assertEquals(1, tracks.filter { it.itemId == "a" }.map { it.request }.toSet().size)
        assertEquals(20, tracks.filter { it.itemId == "b" }.map { it.request.seed }.toSet().size)
        assertEquals((0L until 30L).toList(), tracks.map { it.index })
    }

    @Test fun `shuffle plays everything once per round and never twice in a row`() {
        val items = Array(4) { saved("$it", 100 + it) }
        for (start in listOf(null, "0", "1", "2", "3")) {
            val p = playlist(*items).copy(repeat = RepeatRule.ALL, shuffle = true)
            val ids = planner.plan(SessionSource.OfPlaylist(p, start), at("2026-01-01T09:00"), JLM).from().take(200).map { it.itemId }.toList()
            for (round in ids.chunked(4)) assertEquals(4, round.toSet().size)
            assertTrue(ids.zipWithNext().none { (a, b) -> a == b })
            if (start != null) assertEquals(start, ids[0])
            assertTrue(ids.chunked(4).toSet().size > 5)
        }
    }

    @Test fun `start item and repeat one`() {
        val p = playlist(saved("a", 100), saved("b", 100), saved("c", 100))
        fun ids(p: Playlist, start: String?) =
            planner.plan(SessionSource.OfPlaylist(p, start), at("2026-01-01T09:00"), JLM).from().take(5).map { it.itemId }.joinToString("")
        assertEquals("bc", ids(p, "b"))
        assertEquals("bcabc", ids(p.copy(repeat = RepeatRule.ALL), "b"))
        assertEquals("ccccc", ids(p.copy(repeat = RepeatRule.ONE), "c"))
        assertEquals("abc", ids(p, "gone"))
    }

    @Test fun `exact stretches end exactly, with a composed ending when the music is generated`() {
        for (sec in listOf(20L, 60L, 61L, 1234L, 3600L, 8 * 3600L)) {
            val s = sessions.exactly("x", SessionSource.Endless(preset("x")), sec)
            assertEquals(sec * SR, s.totalFrames)
            val last = s.tracks.last().track
            if (sec >= 60) assertEquals(last.request.durationSec * SR, last.playFrames)
            assertEquals(0, last.crossfadeOutFrames)
        }
    }

    @Test fun `edits`() {
        val ids = Ids(9)
        val p = playlist(style("a", minutes(5)), saved("b", 100), PlayItem.LongForm("c", PieceRequest("l", 3, 3600)))
        fun Playlist.order() = items.joinToString("") { it.id }
        assertEquals("bca", Edit.move(p, 0, 2).order())
        assertEquals("cab", Edit.move(p, 2, 0).order())
        assertEquals("abc", Edit.move(p, 7, 0).order())
        assertEquals("bca", Edit.move(p, 0, 99).order())
        assertEquals("ac", Edit.remove(p, "b").order())
        assertEquals("abcz", Edit.add(p, style("z")).order())
        val doubled = Edit.duplicate(p, "a", ids)
        assertEquals(4, doubled.items.map { it.id }.toSet().size)
        assertNotEquals(doubled.items[0].seed, doubled.items[1].seed)
        assertEquals((p.items[0] as PlayItem.Style).styleId, (doubled.items[1] as PlayItem.Style).styleId)
        assertEquals(p, Edit.duplicate(p, "gone", ids))
        assertEquals(1800, (Edit.setLimit(p, "c", minutes(30)).items[2] as PlayItem.LongForm).request.durationSec)
        assertEquals(p, Edit.setLimit(p, "b", minutes(30)))

        val template = Edit.saveAsTemplate(p, "T", ids)
        assertTrue(template.template)
        val copy = Edit.instantiate(template, "Mine", ids)
        assertFalse(copy.template)
        assertEquals("Mine", copy.name)
        assertTrue((copy.items.map { it.id } + copy.id).intersect((p.items.map { it.id } + template.id).toSet()).isEmpty())
        assertNotEquals(p.items[0].seed, copy.items[0].seed)
        assertNotEquals(p.items[2].seed, copy.items[2].seed)
        assertEquals((p.items[1] as PlayItem.SavedTrack).request, (copy.items[1] as PlayItem.SavedTrack).request)
    }

    @Test fun `reordering keeps each item's music`() {
        val p = playlist(style("a", minutes(9)), style("b", minutes(9)))
        fun of(p: Playlist, id: String) = sessions.playlist(p)!!.tracks.filter { it.track.itemId == id }.map { it.track.request }
        assertEquals(of(p, "a"), of(Edit.move(p, 0, 1), "a"))
    }

    @Test fun `problems are found`() {
        assertEquals(listOf(Problem.EmptyPlaylist("p")), Validation.check(playlist()))
        assertEquals(listOf(Problem.CrossfadeOutOfRange("p")), Validation.check(playlist(saved("a", 60)).copy(crossfadeSec = 3)))
        assertEquals(listOf(Problem.LengthOutOfRange("a")), Validation.check(playlist(saved("a", 59))))
        assertEquals(listOf(Problem.LengthOutOfRange("a")), Validation.check(playlist(style("a", minutes(0)))))
        assertEquals(listOf(Problem.NeverReached("b")), Validation.check(playlist(style("a"), saved("b", 100))))
        assertEquals(emptyList<Problem>(), Validation.check(playlist(saved("b", 100), style("a"))))
    }
}
