package com.storescore.engine.play

import com.storescore.engine.export.AudioEncoder
import com.storescore.engine.model.*
import com.storescore.engine.session.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** A browser has to fetch the recordings of a piece before the piece is made, so what the engine foretells has to be exactly what it then composes. */
class ForetellingTest {
    private object Nowhere : AudioEncoder { override fun write(buf: FloatArray, offset: Int, frames: Int) = Unit; override fun finish() = Unit }
    private val day = DayProgram("d", "Day", listOf(
        Block("a", t("09:00"), BlockContent.OfItem(PlayItem.Preset("p", "x", 1))), Block("b", t("09:12"), BlockContent.OfItem(PlayItem.Preset("q", "x", 2))),
        Block("c", t("09:20"), BlockContent.OfItem(PlayItem.SavedTrack("s", PieceRequest(STYLES[0], 5, 90), "Saved"))),
    ), t("09:25"))
    private val endless = SessionSource.Endless(PlayItem.Style("e", STYLES[1], 7))
    private val list = Playlist("p", "P", List(4) { PlayItem.SavedTrack("i$it", PieceRequest(STYLES[it], it.toLong(), 60 + 13 * it), "$it") })

    @Test fun `files tell each piece one step before it is made`() {
        for (make in listOf<(OfflineRender) -> OfflineSession>({ it.playlist(list, -1.0, 3600) }, { it.day(day, LocalDate.of(2026, 5, 4), JLM, -1.0)!! })) {
            val fake = FakeEngine(); val s = make(OfflineRender(fake.parts)); val told = ArrayList<PieceRequest>()
            do {
                s.coming()?.let { if (it.inFrames == 0L && it.request != told.lastOrNull()) told += it.request }
                val n = s.writeTo(Nowhere, 2048) { true }
                assertTrue("a piece came unannounced", fake.composed.size <= told.size)
            } while (n == 2048L)
            assertTrue(told.size >= 4); assertEquals(told, fake.composed)
        }
    }

    @Test fun `live music tells the next piece, through changes of block as well`() {
        val s = Sim(at("2026-05-04T09:00")); val made = s.fake.composed
        s.engine.play(SessionSource.Day(day), null)
        var told: PieceRequest? = null; var checked = 0
        repeat(24 * 60 * 10) {
            while (true) {
                val before = made.size; told = s.engine.coming()?.takeIf { c -> c.inFrames == 0L }?.request ?: told
                if (!s.engine.buffer!!.pump()) break
                if (made.size > before && before > 0) { assertEquals(told, made[before]); checked++ }
            }
            // The screen asks for the title of the next piece and so composes it too; this is about the producer.
            s.engine.read(s.pcm, 0, Sim.STEP); s.now = s.now.plusMillis(100); s.steady += 100
        }
        assertTrue("$checked pieces", checked >= 5)
    }

    @Test fun `a command plays what was foretold, even seconds later`() {
        // In the middle of a block, close to a change, close to the end.
        for (time in listOf("09:00", "09:03:07.123", "09:11:20", "09:11:52.5", "09:21:00", "09:24:10")) for (running in listOf(false, true)) {
            val start = at("2026-05-04T$time")
            fun check(what: String, before: (Sim) -> Unit, tell: (SessionEngine, Instant) -> SessionEngine.Start?, act: (SessionEngine, Instant) -> Unit) {
                val s = Sim(start); before(s); val now = s.now
                val told = tell(s.engine, now)!!
                s.sec(3); s.fake.rendered.clear()
                act(s.engine, now); s.sec(1)
                val (request, mixer, at) = s.fake.rendered.first()
                val name = "$what at $time, ${if (running) "over music" else "from silence"}"
                assertEquals(name, told.request, request); assertEquals(name, told.mixer, mixer); assertEquals(name, told.position, at)
                s.sec(6); assertTrue(s.problems.isEmpty())
                if (s.engine.state().source!!.scheduled) assertEquals("$name: on the clock again", EngineStatus.PLAYING, s.engine.state().status)
            }
            val music: (Sim) -> Unit = { if (running) { it.engine.play(endless, null); it.sec(5) } }
            for (source in listOf(SessionSource.Day(day), endless, SessionSource.OfPlaylist(list)))
                check("play", music, { e, now -> e.ifPlayed(source, now) }) { e, now -> e.play(source, null, now) }
            if (running) for (source in listOf(SessionSource.Day(day), endless, SessionSource.OfPlaylist(list)))
                check("next", { it.engine.play(source, null); it.sec(5) }, { e, now -> e.ifSkipped(now) }) { e, now -> e.next(now) }
            else for (source in listOf(SessionSource.Day(day), endless, SessionSource.OfPlaylist(list)))
                check("continue", { it.engine.play(source, null); it.sec(8); it.engine.stop() }, { e, now -> e.ifResumed(now) }) { e, now -> e.resume(now) }
        }
    }

    @Test fun `a program that rested for long plays what was foretold`() {
        // Still the same piece, too long for it, and in another block. Also when a place was chosen meanwhile.
        for ((time, minutes) in listOf("09:01" to 2, "09:00" to 11, "09:10" to 4, "09:20" to 30)) for (seek in listOf(false, true)) {
            val s = Sim(at("2026-05-04T$time")); s.engine.play(SessionSource.Day(day), null); s.sec(20); s.engine.pause()
            if (seek) s.engine.seek(s.engine.state().now!!.request, 40_000)
            s.now = s.now.plusSeconds(60L * minutes); s.steady += 60_000L * minutes
            val now = s.now; val told = s.engine.ifResumed(now); val name = "$time, $minutes minutes, ${if (seek) "another place" else "as it was"}"
            s.sec(3); s.fake.rendered.clear(); s.engine.resume(now); s.sec(1)
            if (time == "09:20") { assertNull(name, told); assertEquals(name, EngineStatus.WAITING, s.engine.state().status); continue }
            val (request, _, at) = s.fake.rendered.first(); assertEquals(name, told!!.request, request); assertTrue("$name: ${told.position} $at", at - told.position in 0..SAMPLE_RATE.toLong())
            assertEquals(name, EngineStatus.PLAYING, s.engine.state().status)
        }
    }

    @Test fun `another mixer makes anew what was foretold, also while the music before is still heard`() {
        val m = MixerState().with(Role.LEAD, PartMix(volume = .5f))
        // The last piece before a change of block has the length that is left, and must not get another one when it starts over.
        for ((other, time) in listOf(null to "09:00", SessionSource.OfPlaylist(list) to "09:00", SessionSource.Day(day) to "09:11")) for (seconds in listOf(0, 1, 2, 4, 20)) {
            val s = Sim(at("2026-05-04T$time")); s.engine.play(endless, null); s.sec(5)
            val promised = s.engine.ifPlayed(other ?: endless, s.now)!!.request
            if (other != null) { s.engine.play(other, null, s.now); assertTrue(s.engine.isChanging) }
            // The speaker may not even have got to the new music, and stands still while a phone rings.
            while (s.engine.isChanging) s.engine.buffer!!.pump()
            s.sec(seconds)
            val told = s.engine.ifMixed()!!; val name = "after $seconds s, ${other?.javaClass?.simpleName ?: "the same"}"
            assertEquals(name, promised, told.request)
            s.fake.rendered.clear(); s.engine.setMixer(m); s.engine.buffer!!.pump()
            val (request, mixer, at) = s.fake.rendered.first()
            assertEquals(name, told.request, request); assertEquals(name, m, mixer); assertEquals(name, told.position, at)
        }
    }

    @Test fun `music is made anew only when its owner is ready, and goes on meanwhile`() {
        val s = Sim(at("2026-05-04T09:00")); s.engine.play(endless, null); s.sec(5); s.fake.rendered.clear()
        val asked = ArrayList<SessionEngine.Start>(); s.may = { asked += it; asked.size > 3 }
        val m = MixerState().with(Role.LEAD, PartMix(volume = .5f)); s.engine.setMixer(m); s.sec(3)
        assertEquals(4, asked.size); assertTrue(asked.all { it.mixer == m }); assertTrue(asked.zipWithNext().all { (a, b) -> a.position < b.position })
        val (_, mixer, at) = s.fake.rendered.single(); assertEquals(m, mixer); assertTrue(at - asked.last().position in 0..SAMPLE_RATE.toLong())
        assertEquals(0, s.silent)
    }

    @Test fun `close to the end of a piece another mixer needs the next one as well`() {
        val m = MixerState().with(Role.LEAD, PartMix(volume = .5f))
        for (left in listOf(40, 19, 15, 9)) {
            val s = Sim(at("2026-05-04T09:00")); s.engine.play(SessionSource.OfPlaylist(list), null); s.sec(60 - left); s.fake.rendered.clear()
            var told: SessionEngine.Start? = null; s.may = { told = it; true }; s.engine.setMixer(m)
            // The step itself, and nothing that is made after it.
            s.engine.buffer!!.pump(); val made = s.fake.rendered.map { it.first }.distinct()
            assertEquals("$left s", listOfNotNull(told!!.request, told!!.next?.request.takeIf { left < 18 }), made)
            assertEquals("$left s", if (left < 20) (list.items[1] as PlayItem.SavedTrack).request else null, told!!.next?.request)
            if (left < 20) assertEquals(m, told!!.next!!.mixer)
        }
    }

    @Test fun `a program that comes late fades in whole, and only then goes by the clock`() {
        val s = Sim(at("2026-05-04T09:10")); s.engine.play(endless, null); s.sec(5)
        val asked = s.now; val told = s.engine.ifPlayed(SessionSource.Day(day), asked)!!.request
        // Its recordings take three seconds to come.
        s.sec(3); s.fake.rendered.clear(); s.engine.play(SessionSource.Day(day), null, asked); s.sec(6)
        assertEquals("made once", listOf(0L), s.fake.rendered.filter { it.first == told }.map { it.third })
        s.sec(4); val at = s.engine.state().now!!.positionMs / 1000.0
        assertEquals(told, s.engine.state().now!!.request); assertEquals(9.7, at, 0.3); assertEquals("and then once more, from its place on", 2, s.fake.rendered.count { it.first == told })
        assertEquals(0, s.silent)
        while (s.engine.state().now!!.request == told) s.sec(1)
        assertTrue("${s.now}", java.time.Duration.between(at("2026-05-04T09:12"), s.now).abs().seconds <= 5)
    }
}
