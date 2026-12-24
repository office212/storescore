package com.storescore.engine.play

import com.storescore.engine.model.*
import com.storescore.engine.session.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Duration

/** A shop's own list inside its program of the day. Whatever happens in between, the list goes on, and does not begin with its first song again. */
class ListInProgramTest {
    private val nine = at("2026-05-04T09:00")
    private fun list(n: Int, shuffle: Boolean = false, repeat: RepeatRule = RepeatRule.OFF, sec: Int = 90) =
        Playlist("l", "l", List(n) { PlayItem.SavedTrack("s$it", PieceRequest(STYLES[it % 5], 1000L + it, sec + 2 * (it % 8)), "Song ${'A' + it}") }, shuffle = shuffle, repeat = repeat)
    private fun day(list: Playlist) = SessionSource.Day(DayProgram("d", "Day", listOf(Block("a", t("09:00"), BlockContent.OfPlaylist(list), name = "Morning")), t("20:00")))
    private val PieceRequest.song get() = 'A' + (seed - 1000).toInt()
    private val Sim.song get() = engine.state().now!!.request.song
    private val Sim.told get() = engine.state().next!!.request.song
    /** Until the next song is heard, which may be the same one from its beginning. */
    private fun Sim.nextSong(): Char { var last = engine.state().now!!.positionMs; until { val p = engine.state().now!!.positionMs; (p < last - 5000).also { last = p } }; return song }
    private fun Sim.place(sec: Int) = engine.seek(engine.state().now!!.request, sec * 1000L)

    @Test fun `a list goes on where it was, whatever happened to a song`() {
        val interruptions = linkedMapOf<String, (Sim) -> Unit>(
            "a place" to { it.place(50) }, "two places" to { s -> s.place(30); s.sec(3); s.place(45) }, "a place in a pause" to { it.engine.pause(); it.sec(5); it.place(50); it.sec(30); it.engine.resume() },
            "a pause" to { it.engine.pause(); it.sec(120); it.engine.resume() }, "a corrected clock" to { it.now = it.now.minusSeconds(100) },
        )
        for ((what, act) in interruptions) {
            val s = Sim(nine.plusSeconds(1800)); s.engine.play(day(list(3)), null); s.sec(2)
            for (song in "ABCA") { assertEquals(what, song, s.song); s.sec(10); act(s); s.sec(5); assertEquals("$what in $song", if (song == 'C') 'A' else song + 1, s.told); s.nextSong() }
        }
    }

    /** The piece itself is over by then, and the next one is due. */
    @Test fun `after a long pause or a restart the list goes on with the next song, and a new day begins it anew`() {
        val ways = linkedMapOf<String, (Sim, Int) -> Sim>(
            "a long pause" to { s, sec -> s.engine.pause(); s.skip(sec); s.engine.resume(); s },
            "stop and play" to { s, sec -> s.engine.stop(); s.skip(sec); s.engine.resume(); s },
            "a restart" to { s, sec -> val saved = s.engine.snapshot()!!; Sim(s.now.plusSeconds(sec.toLong())).also { it.engine.restore(saved, RestartReason.BOOT, null) } },
            // So little of the song is left that it is not worth coming back to.
            "a kill near the end" to { s, _ -> s.until { s.engine.state().now!!.let { it.durationMs - it.positionMs < 24_000 } }; val saved = s.engine.snapshot()!!; Sim(s.now.plusSeconds(3)).also { it.engine.restore(saved, RestartReason.SYSTEM_KILL, null) } },
        )
        for ((what, act) in ways) {
            var s = Sim(nine); s.engine.play(day(list(4)), null); s.sec(2); s.nextSong(); s.sec(10); assertEquals('B', s.song)
            for (song in "CDA") {
                if (what == "a long pause" || what == "stop and play") { s.engine.let { e -> val at = s.now.plusSeconds(1500); if (what == "a long pause") e.pause() else e.stop(); s.skip(1499); assertEquals(what, song, e.ifResumed(at)!!.request.song); e.resume() } } else s = act(s, 1500)
                s.sec(8); assertEquals(what, song, s.song); s.sec(10)
            }
        }
        val s = Sim(nine); s.engine.play(day(list(4)), null); s.sec(2); s.nextSong(); s.sec(10); val saved = s.engine.snapshot()!!
        val next = Sim(at("2026-05-05T09:00:01")); next.engine.restore(saved, RestartReason.SCHEDULED_OPENING, null); next.sec(5); assertEquals('A', next.song)
    }

    /** The buffer is the largest thing of all, and the first that finds no room. */
    @Test fun `where memory is short just at next, the next try has the right song`() {
        var now = nine; var steady = 0L; var bad = false; lateinit var e: SessionEngine
        e = SessionEngine(FakeEngine().parts, { now }, { steady }, { JLM }, latencyFrames = { if (bad && e.buffer == null) { bad = false; error("no room") }; 0 }, threaded = false, bufferSec = 20.0)
        fun pass(sec: Int) = repeat(sec * 5) { now = now.plusMillis(200); steady += 200; e.tick(); while (e.buffer?.pump() == true) Unit }
        e.play(day(list(4)), null); pass(2); e.next(); pass(1); e.pause(); pass(1); val song = e.state().now!!.request.song
        // After a place chosen in a pause nothing of the old one is heard, so what follows begins a buffer of its own.
        e.seek(e.state().now!!.request, 50_000); pass(1); bad = true; e.next(); assertEquals(EngineStatus.ERROR, e.state().status); val told = e.ifResumed(now)!!.request.song; pass(8); assertEquals(EngineStatus.PLAYING, e.state().status)
        assertEquals(song + 1, told); assertEquals(told, e.state().now!!.request.song)
    }

    @Test fun `next is the song that was announced, also after others were heard, and pressed again and again`() {
        val s = Sim(nine); s.engine.play(day(list(4)), null); s.sec(2); assertEquals('B', s.nextSong()); assertEquals('C', s.nextSong()); s.sec(5)
        for (song in "DABCD") { val told = s.told; val made = s.engine.ifSkipped(s.now)!!.request; s.engine.next(); s.sec(8); assertEquals(song, s.song); assertEquals(told, s.song); assertEquals(made.song, s.song) }
        // Faster than the songs can be heard, or even made.
        repeat(3) { s.engine.next(); s.run(Duration.ofMillis(300)) }; s.sec(8); assertEquals('C', s.song); repeat(2) { s.engine.next() }; s.sec(8); assertEquals('A', s.song)
        // A fader moved at that moment changes nothing.
        s.engine.setMixer(MixerState().with(Role.LEAD, PartMix(volume = .5f))); s.engine.next(); s.sec(8); assertEquals('B', s.song); assertEquals(0, s.silent)
        // After a place that was chosen in a pause as well.
        s.engine.pause(); s.sec(5); s.place(50); s.sec(1); s.engine.next(); s.sec(8); assertEquals('C', s.song)
        // And right after a pause or a corrected clock, while the music is still being made anew.
        s.engine.pause(); s.sec(70); s.engine.resume(); s.engine.next(); s.sec(8); assertEquals('D', s.song)
        s.now = s.now.plusSeconds(100); s.engine.tick(); assertTrue(s.engine.isChanging); s.engine.next(); s.sec(8); assertEquals('A', s.song)
    }

    /** An entry can stand for an hour of one kind of music. Whoever leaves one piece of it does not leave the hour, and neither does one piece that cannot be made. */
    @Test fun `an entry of many pieces goes on until another one is announced`() {
        fun play(s: Sim, limit: ItemLimit, shuffle: Boolean = false) { s.engine.play(day(Playlist("l", "l", List(3) { PlayItem.Style("i$it", STYLES[it], 11L + it, limit) }, shuffle = shuffle)), null); s.sec(20) }
        val acts = linkedMapOf<String, (Sim) -> Unit>("next" to { it.engine.next() }, "a place" to { it.place(40) }, "a pause" to { it.engine.pause(); it.sec(120); it.engine.resume() },
            "a long pause" to { it.engine.pause(); it.sec(720); it.engine.resume() }, "a corrected clock" to { it.now = it.now.plusSeconds(100) })
        for (shuffle in listOf(false, true)) for ((what, act) in acts) {
            val s = Sim(nine.plusSeconds(5)); play(s, ItemLimit.Minutes(60), shuffle); val kind = s.engine.state().now!!.request.styleId
            repeat(3) { assertEquals(what, kind, s.engine.state().next!!.request.styleId); act(s); s.sec(10); assertEquals(what, kind, s.engine.state().now!!.request.styleId) }
        }
        val s = Sim(nine); play(s, ItemLimit.Tracks(2)); s.until { s.engine.state().next!!.request.styleId == STYLES[1] }; s.engine.next(); s.sec(10); assertEquals(STYLES[1], s.engine.state().now!!.request.styleId)
        // One bad piece, and a kind of music of which none can be made.
        for (all in listOf(false, true)) {
            val f = FakeEngine(); var bad: PieceRequest? = null; f.renderFails = { p, _ -> p.request.styleId == STYLES[0] && (all || (bad ?: p.request.also { bad = it }) == p.request) }
            val x = Sim(nine.plusSeconds(5), f); play(x, ItemLimit.Endless); assertEquals(STYLES[if (all) 1 else 0], x.engine.state().now!!.request.styleId); assertEquals(if (all) 2 else 1, x.problems.size)
        }
    }

    @Test fun `in a shuffled list no song comes again right after itself`() {
        for (n in listOf(2, 3, 10)) for (next in listOf(false, true)) repeat(12) { k ->
            val s = Sim(nine.plusSeconds(61L * k)); s.engine.play(day(list(n, shuffle = true)), null); s.sec(5); val a = s.song
            if (next) { val told = s.told; s.engine.next(); s.sec(8); assertEquals("$n $k", told, s.song); assertNotEquals("$n $k", a, s.song) } else { s.place(50); s.sec(5); assertNotEquals("$n $k", a, s.told) }
        }
        // One song for ever is what somebody has chosen.
        val s = Sim(nine); s.engine.play(day(list(3, repeat = RepeatRule.ONE)), null); s.sec(20); s.place(50); s.sec(5); assertEquals('A', s.told)
    }

    /** The first song of a list may be the only one that cannot be made. Then the shop hears the others, and not nothing for the whole day. */
    @Test fun `songs that cannot be made are passed over`() {
        for (broken in listOf("A", "AB", "C")) {
            val f = FakeEngine(); f.renderFails = { p, _ -> p.request.song in broken }; val s = Sim(nine, f); s.engine.play(day(list(4, sec = 200)), null); s.sec(2)
            repeat(500) { s.sec(1); assertEquals(EngineStatus.PLAYING, s.engine.state().status); assertTrue(s.song !in broken) }
        }
        // All of them for a while: the tries go through the list as well, and what is foretold for a try is what it makes.
        val f = FakeEngine(); var on = true; val tried = ArrayList<Char>(); f.renderFails = { p, _ -> on.also { if (it && tried.lastOrNull() != p.request.song) tried += p.request.song } }
        val s = Sim(nine, f); s.engine.play(day(list(4)), null); s.sec(120)
        assertEquals(EngineStatus.ERROR, s.engine.state().status); val songs = tried.joinToString(""); assertTrue(songs, songs.length > 8 && "ABCD".repeat(20).startsWith(songs))
        on = false; val told = s.engine.ifResumed(s.now)!!.request.song; s.until { s.engine.state().status == EngineStatus.PLAYING }; assertEquals("ABCD".repeat(20)[songs.length], s.song); assertEquals(told, s.song)
    }
}
