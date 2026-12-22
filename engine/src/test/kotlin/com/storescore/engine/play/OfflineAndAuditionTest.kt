package com.storescore.engine.play

import com.storescore.engine.export.*
import com.storescore.engine.master.toArray
import com.storescore.engine.model.*
import com.storescore.engine.session.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import kotlin.math.abs

class OfflineAndAuditionTest {
    private val fake = FakeEngine()
    private val offline = OfflineRender(fake.parts)
    private class Count : AudioEncoder { var n = 0L; var last = 1f; override fun write(buf: FloatArray, offset: Int, frames: Int) { n += frames; if (frames > 0) last = abs(buf[2 * (offset + frames) - 1]) }; override fun finish() {} }

    @Test fun `a playlist becomes one file with true start times`() {
        val p = Playlist("p", "P", listOf(PlayItem.SavedTrack("a", PieceRequest(STYLES[0], 1, 60), "First"), PlayItem.Style("s", STYLES[1], 9, ItemLimit.Tracks(1)), PlayItem.SavedTrack("b", PieceRequest(STYLES[0], 2, 60), "Last")), repeat = RepeatRule.ALL)
        val s = offline.playlist(p, -2.0, 3600)
        val c = Count(); s.writeTo(c) { true }
        val t = s.tracks()
        assertEquals(3, t.tracks.size); assertEquals(listOf("First", null, "Last"), t.tracks.map { it.title }); assertEquals(c.n, t.totalFrames)
        assertEquals(0L, t.tracks[0].track.startFrame); assertEquals(t.totalFrames, t.tracks[2].track.endFrame)
        assertTrue(abs(c.n - s.expectedFrames) < 20 * SAMPLE_RATE)
        val cue = CueSheet.cue(t, "P.mp3", CueSheet.AudioFile.MP3, t.tracks.map { it.title ?: "x" }); assertTrue(cue.contains("TITLE \"Last\""))
    }

    @Test fun `an endless playlist is cut with a fade`() {
        val s = offline.playlist(Playlist("p", "P", listOf(PlayItem.Style("s", STYLES[1], 9))), -2.0, 300)
        val c = Count(); s.writeTo(c) { true }
        assertEquals(300L * SAMPLE_RATE, c.n); assertTrue(c.last < 1e-3)
    }

    @Test fun `a day has its exact length and equals live playback`() {
        val day = DayProgram("d", "Day", listOf(Block("a", t("09:00"), BlockContent.OfItem(PlayItem.Preset("p", "x", 1))), Block("b", t("09:12"), BlockContent.OfItem(PlayItem.Preset("q", "x", 2)))), t("09:25"))
        val s = offline.day(day, LocalDate.of(2026, 5, 4), JLM, -2.0)!!
        val c = Count(); s.writeTo(c) { true }
        assertEquals(25 * 60L * SAMPLE_RATE, c.n); assertTrue("${c.last}", c.last < 1e-3)
        val change = s.tracks().tracks.first { it.track.blockId == "b" }.track.startFrame
        assertEquals("the change is on time to 0.1 s", 12 * 60.0, change / 44100.0, 0.1)
        // The same pieces play live when the program is started at opening time.
        val live = Sim(at("2026-05-04T09:00")); live.fake.composed.clear()
        live.engine.play(SessionSource.Day(day), null); live.sec(20 * 60)
        val offlineRequests = s.tracks().tracks.map { it.track.request }
        val heard = live.fake.rendered.map { it.first }.distinct()
        assertEquals(offlineRequests.take(4), heard.filter { it in offlineRequests }.take(4))
        assertNull(offline.day(day.copy(blocks = emptyList()), LocalDate.of(2026, 5, 4), JLM, -2.0))
    }

    @Test fun `cancelling stops soon and parts add up`() {
        val s = offline.playlist(Playlist("p", "P", listOf(PlayItem.SavedTrack("a", PieceRequest(STYLES[0], 1, 60), "First"))), -2.0, 3600)
        val c = Count(); assertEquals(30L * SAMPLE_RATE, s.writeTo(c, 30L * SAMPLE_RATE) { true })
        assertEquals(30L * SAMPLE_RATE, s.writeTo(c) { true }); assertEquals(0L, s.writeTo(c) { true })
        val x = offline.piece(PieceRequest(STYLES[0], 1, 60), "x", -2.0); val d = Count(); x.writeTo(d) { it < SAMPLE_RATE }
        assertEquals(SAMPLE_RATE.toLong(), d.n)
        val out = ByteArrayOutputStream(); val whole = offline.piece(PieceRequest(STYLES[0], 1, 60), "x", -2.0)
        val mp3 = Mp3Encoder(StreamSink(out), totalFrames = whole.expectedFrames); whole.writeTo(mp3) { true }; mp3.finish()
        assertEquals(60 * 192_000 / 8.0, out.size().toDouble(), 5000.0)
    }

    private val bank = object : InstrumentBank {
        override val all = InstrumentCategory.entries.flatMap { c -> listOf(40 to 72, 60 to 76, 28 to 55).mapIndexed { i, (lo, hi) ->
            InstrumentInfo("${c.name}$i", c, L10n("n", "n"), lo, hi, i == 0, c == InstrumentCategory.DRUMS || c == InstrumentCategory.EASTERN_PERCUSSION, "") } }
        override fun info(id: String) = all.first { it.id == id }
        override fun has(id: String) = all.any { it.id == id }
    }

    @Test fun `style samples last 15 seconds, start in a full section and repeat exactly`() {
        val a = Auditions(fake.parts, bank); val s = a.style(STYLES[2])
        assertEquals(15L * SAMPLE_RATE, s.frames)
        assertEquals("the first section with full energy", 30L * SAMPLE_RATE, fake.rendered.last().third)
        val x = s.source.toArray(); assertEquals(s.frames * 2, x.size.toLong()); assertEquals(0f, x[0], 0f); assertTrue(abs(x.last()) < 1e-3)
        assertArrayEquals(x, a.style(STYLES[2]).source.toArray(), 0f)
    }

    @Test fun `every instrument phrase stays inside the instrument and shows quarter tones in the east`() {
        for (i in bank.all) {
            val p = Phrase(i); val notes = p.events(0)
            assertTrue(i.id, notes.size in 6..60)
            for (n in notes) {
                if (i.kit) assertTrue(n.pitch.toInt() in DrumSound.entries.indices) else assertTrue("${i.id} ${n.pitch}", n.pitch >= i.low && n.pitch <= i.high)
                assertTrue(n.start >= 0 && n.end <= p.totalFrames && n.frames > 0)
            }
            if (i.category == InstrumentCategory.EASTERN_STRINGS) assertTrue(notes.any { it.pitch % 1f == 0.5f })
        }
    }

    @Test fun `gains ramp without jumps`() {
        val g = Gains(); g.setVolume(0f, 1000); var last = 1f
        for (ms in 1000L..1100L) { val v = g.at(ms); assertTrue(abs(v - last) < 0.02f); last = v }
        assertEquals(0f, last, 0f); assertTrue(g.steady(5000)); g.setSleep(100_000, 30_000); assertFalse(g.steady(60_000, 20_000)); assertTrue(g.steady(60_000, 1000))
    }
}
