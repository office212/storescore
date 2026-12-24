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

    @Test fun `another mixer makes anew what was foretold, also while the music before is still heard`() {
        val m = MixerState().with(Role.LEAD, PartMix(volume = .5f))
        for (other in listOf(null, SessionSource.OfPlaylist(list))) for (seconds in listOf(1, 2, 4, 20)) {
            val s = Sim(at("2026-05-04T09:00")); s.engine.play(endless, null); s.sec(5)
            if (other != null) { s.engine.play(other, null); assertTrue(s.engine.isChanging) }
            s.sec(seconds); assertFalse(s.engine.isChanging)
            val told = s.engine.ifMixed()!!; val name = "after $seconds s, ${if (other != null) "other music" else "the same"}"
            assertEquals(name, other != null, told.request in list.items.map { (it as PlayItem.SavedTrack).request })
            s.fake.rendered.clear(); s.engine.setMixer(m); s.sec(1)
            val (request, mixer, at) = s.fake.rendered.first()
            assertEquals(name, told.request, request); assertEquals(name, m, mixer); assertTrue("$name: $at after ${told.position}", at - told.position in 0..SAMPLE_RATE.toLong())
        }
    }
}
