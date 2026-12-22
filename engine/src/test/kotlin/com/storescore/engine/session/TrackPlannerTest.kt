package com.storescore.engine.session

import com.storescore.engine.model.Rng
import org.junit.Assert.*
import org.junit.Test
import java.time.Duration
import java.time.LocalDate

class TrackPlannerTest {
    /** Walks a plan and checks everything that must hold between neighbours. Stops at silence or [until]. */
    private fun walk(plan: TrackPlan, until: Long, what: String = ""): List<PlannedTrack> {
        val out = ArrayList<PlannedTrack>()
        var t = plan.trackAt(0) ?: return out
        while (true) {
            assertTrue("$what $t", t.playFrames > 0 && t.playFrames <= t.request.durationSec * SR)
            assertTrue("$what $t", t.request.durationSec * SR - t.playFrames < SR || t.request.durationSec >= 60)
            assertTrue("$what $t", t.crossfadeOutFrames <= t.playFrames && t.crossfadeOutFrames <= 8 * SR)
            out += t
            if (t.handoverFrame >= until) return out
            val n = plan.next(t) ?: return out
            assertEquals(what, t.handoverFrame, n.startFrame)
            assertEquals("$what\n$t\n$n", t.crossfadeOutFrames, n.crossfadeInFrames)
            t = n
        }
    }

    @Test fun `joining at 10h37 starts a fresh track and changes block at noon sharp`() {
        val now = at("2026-01-05T10:37")
        val tracks = walk(planner.plan(SessionSource.Week(shopWeek), now, JLM), Long.MAX_VALUE)
        assertEquals("morning", tracks[0].blockId)
        assertEquals(0, tracks[0].startFrame); assertEquals(0, tracks[0].index); assertEquals(0, tracks[0].crossfadeInFrames)
        val noon = tracks.first { it.blockId == "noon" }
        assertEquals(83 * 60 * SR, noon.startFrame)
        assertEquals(6 * SR, noon.crossfadeInFrames)
        val before = tracks[tracks.indexOf(noon) - 1]
        assertEquals("ends musically under the crossfade", before.request.durationSec * SR, before.playFrames)
        assertEquals(noon.startFrame + 6 * SR, before.endFrame)
        // Closing: silence at 20:00 to the frame, on a composed ending.
        val last = tracks.last()
        assertEquals(Duration.between(now, at("2026-01-05T20:00")).seconds * SR, last.endFrame)
        assertEquals(last.request.durationSec * SR, last.playFrames)
        assertEquals(0, last.crossfadeOutFrames)
    }

    @Test fun `mornings differ from day to day and restarts do not replay`() {
        val s = SessionSource.Week(shopWeek)
        fun seeds(now: String) = planner.plan(s, at(now), JLM).from().map { it.request.seed }.toSet()
        val monday = seeds("2026-01-05T09:00")
        assertTrue(monday.intersect(seeds("2026-01-06T09:00")).isEmpty())
        val restarted = planner.plan(s, at("2026-01-05T09:20"), JLM).from().toList()
        assertTrue(restarted.filter { it.blockId == "morning" }.none { it.request.seed in monday })
        assertTrue("later blocks are as planned", restarted.filter { it.blockId == "noon" }.all { it.request.seed in monday })
        assertEquals(monday, seeds("2026-01-05T09:00"))
        assertEquals("waiting for the doors to open changes nothing", monday.first(),
            planner.plan(s, at("2026-01-05T08:00"), JLM).trackAt(3600 * SR)!!.request.seed)
    }

    @Test fun `closing fade reaches zero at closing time`() {
        val plan = planner.plan(SessionSource.Day(normalDay.copy(closing = Closing(120))), at("2026-01-05T19:00"), JLM)
        assertEquals(1f, plan.gainAt(57 * 60 * SR), 0f)
        assertEquals(.5f, plan.gainAt(59 * 60 * SR), 1e-4f)
        assertEquals(0f, plan.gainAt(60 * 60 * SR - 1), 1e-4f)
        assertEquals(0f, plan.gainAt(61 * 60 * SR), 0f)
        assertNull(plan.trackAt(60 * 60 * SR))
    }

    @Test fun `fixed pieces are cut under the crossfade and never followed by a blip`() {
        // 300 s pieces advance 294 s. The second block starts [gap] seconds after the second piece has started.
        for (gap in listOf(10, 100, 293, 294, 297, 300, 303, 330)) {
            val d = day(block("a", "09:00", saved("x", 300)), block("b", "09:00", saved("y", 300)), close = "20:00")
            val second = d.blocks[1].copy(start = t("09:00").plusSeconds(294L + gap))
            val plan = planner.plan(SessionSource.Day(d.copy(blocks = listOf(d.blocks[0], second))), at("2026-01-05T09:00"), JLM)
            val tracks = walk(plan, 1000 * SR, "gap $gap")
            val b = tracks.first { it.blockId == "b" }
            assertEquals((294L + gap) * SR, b.startFrame)
            val spans = tracks.takeWhile { it.blockId == "a" }.map { it.playFrames / SR }
            assertTrue("gap $gap $spans", spans.all { it > 12 })
        }
    }

    @Test fun `round the clock without a gap`() {
        val always = day(block("night", "00:00"), block("day", "08:00", style("s")), block("eve", "18:00", preset("q", "duo")), close = "00:00", nextDay = true)
        for (start in listOf("2026-01-05T10:37:11.250", "2026-03-26T10:00", "2026-10-24T10:00")) {
            val from = at(start)
            val plan = planner.plan(SessionSource.Day(always), from, JLM)
            val tracks = walk(plan, 72 * 3600 * SR, start)
            assertTrue(tracks.last().handoverFrame >= 72 * 3600 * SR)
            assertTrue(tracks.all { it.playFrames >= 60 * SR })
            assertEquals(tracks.size, tracks.map { it.request.seed }.toSet().size)
            assertEquals("nothing closes", 1f, plan.gainAt(Duration.between(from, at(start.take(8) + "%02d".format(start.substring(8, 10).toInt() + 1) + "T00:00")).seconds * SR - 1), 0f)
        }
        val r = Resolver.resolve(SessionSource.Day(always), at("2026-01-05T10:00"), at("2026-01-05T10:00"), JLM)
        assertNull(r.endsAt); assertNull(r.nextOpening)
    }

    @Test fun `random programs, block changes on time, random access agrees with walking`() {
        val r = Rng(11)
        var walked = 0
        repeat(400) { n ->
            val source = Random.source(r)
            val anchor = Random.instant(r)
            val plan = planner.plan(source, anchor, JLM)
            val horizon = 26 * 3600 * SR
            val tracks = walk(plan, horizon, "case $n")
            if (tracks.isEmpty()) {
                val s = Resolver.resolve(source, anchor, anchor, JLM).state
                assertTrue("$s", s == PlayState.CLOSED || s == PlayState.EMPTY)
                return@repeat
            }
            walked++
            assertEquals(0, tracks[0].startFrame)
            val end = tracks.last().handoverFrame
            repeat(20) {
                val f = (r.nextDouble() * end).toLong()
                val hit = tracks.last { it.startFrame <= f }
                assertEquals("case $n at $f", hit, planner.plan(source, anchor, JLM).trackAt(f))
            }
            if (source.scheduled) {
                // The planner and the resolver agree about which block is on air.
                repeat(20) {
                    val sec = (r.nextDouble() * (end / SR - 1)).toLong()
                    val now = Resolver.resolve(source, anchor, anchor.plusSeconds(sec), JLM)
                    assertEquals("case $n", now.current!!.blockId, plan.trackAt(sec * SR)!!.blockId)
                }
                if (end < horizon) {
                    val ends = Resolver.resolve(source, anchor, anchor, JLM).endsAt!!
                    assertEquals(Duration.between(anchor, ends).toMillis() / 1000.0, end.toDouble() / SR, .002)
                }
            }
        }
        assertTrue("$walked", walked > 200)
    }

    @Test fun `empty and unknown content falls back instead of going quiet`() {
        val d = normalDay.copy(blocks = listOf(Block("a", t("09:00"), BlockContent.OfPlaylist(playlist())), block("b", "12:00", preset("q", "unknown"))))
        val tracks = walk(planner.plan(SessionSource.Day(d), at("2026-01-05T09:00"), JLM), Long.MAX_VALUE)
        assertTrue(tracks.all { it.request.styleId == "fallback" })
    }

    @Test fun `exported day is the day that plays`() {
        val date = LocalDate.of(2026, 1, 5)
        val s = sessions.day(normalDay, date, JLM)!!
        assertEquals(11 * 3600 * SR, s.totalFrames)
        assertEquals(planner.plan(SessionSource.Day(normalDay), at("2026-01-05T09:00"), JLM).from().toList(), s.tracks.map { it.track })
        assertNull(sessions.day(normalDay.copy(blocks = emptyList()), date, JLM))
        val always = day(block("a", "00:00"), close = "00:00", nextDay = true)
        assertEquals("the day of the spring change has 23 hours", 23 * 3600 * SR, sessions.day(always, LocalDate.of(2026, 3, 27), JLM)!!.totalFrames)
    }

    @Test fun `heard lists the tracks of a time span`() {
        val plan = planner.plan(SessionSource.Endless(preset("x")), at("2026-01-05T09:00"), JLM)
        val h = TimedSessions.heard("Morning", plan, 3600 * SR, 7200 * SR)
        assertEquals(14, h.tracks.size)
        assertEquals(0, h.tracks[0].track.startFrame)
        assertEquals(h.tracks.last().track.endFrame, h.totalFrames)
    }

    @Test fun `cue sheet`() {
        val s = sessions.playlist(playlist(saved("a", 3700), saved("b", 100)).copy(name = "My \"best\"\nlist"))!!
        val cue = CueSheet.cue(s, "out.mp3", CueSheet.AudioFile.MP3, listOf("One", "Two")).split("\r\n")
        assertTrue("TITLE \"My 'best' list\"" in cue)
        assertTrue("FILE \"out.mp3\" MP3" in cue)
        assertTrue("  TRACK 02 AUDIO" in cue)
        assertTrue("    INDEX 01 61:34:00" in cue)
        assertEquals("0:00:00  One\n1:01:34  Two\n", CueSheet.trackList(s, listOf("One", "Two")))
    }
}
