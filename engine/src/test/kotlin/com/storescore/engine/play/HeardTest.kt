package com.storescore.engine.play

import com.storescore.engine.catalog.Styles
import com.storescore.engine.master.TestSource
import com.storescore.engine.model.*
import com.storescore.engine.session.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Duration
import java.time.Instant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin

/** What an ear in the shop hears when somebody chooses another place in the piece. */
class HeardTest {
    /** The first minute of every piece is a low tone, everything after it a high one. [quiet]: how loud the first minute is. */
    private class Ears(start: Instant, quiet: Float = .2f) {
        var now = start; private var steady = 1_000_000L; private val pcm = ShortArray(2 * TENTH)
        private val parts = EngineParts(Styles, object : Composer { override fun compose(style: StyleSpec, request: PieceRequest): Piece = FakePiece(request) }, object : ScoreRendererFactory {
            override fun create(piece: Piece, mixer: MixerState, startFrame: Long): AudioSource = TestSource(piece.totalFrames, startFrame) { o, off, n, p ->
                for (i in 0 until n) {
                    val t = p + i; val low = t < 60L * SAMPLE_RATE; val v = ((if (low) quiet else .2f) * sin(2 * PI * (if (low) LOW else HIGH) * t / SAMPLE_RATE)).toFloat()
                    o[2 * (off + i)] = v; o[2 * (off + i) + 1] = v
                }
            }
        }, FakePresets)
        val engine = SessionEngine(parts, { now }, { steady }, { JLM }, threaded = false, bufferSec = 20.0, onProblem = { throw it })

        /** Of the last tenth of a second. */
        fun tone(f: Double): Double {
            var a = 0.0; var b = 0.0
            for (i in 0 until TENTH) { val x = pcm[2 * i] / 32768.0; a += x * cos(2 * PI * f * i / SAMPLE_RATE); b += x * sin(2 * PI * f * i / SAMPLE_RATE) }
            return 2 * hypot(a, b) / TENTH
        }
        fun loudness(): Double { var e = 0.0; for (i in 0 until TENTH) { val x = pcm[2 * i] / 32768.0; e += x * x }; return 10 * log10(e / TENTH + 1e-12) }

        fun tenth() {
            while (engine.buffer?.pump() == true) Unit
            pcm.fill(0); if (engine.isSounding) engine.read(pcm, 0, TENTH)
            now = now.plusMillis(100); steady += 100; engine.tick()
        }
        fun sec(s: Double, each: () -> Unit = {}) = repeat((s * 10).roundToInt()) { tenth(); each() }
        fun seek(ms: Long) = engine.seek(engine.state().now!!.request, ms)
    }

    private val nine = at("2026-05-04T09:00")
    private val song = SessionSource.OfPlaylist(Playlist("p", "P", listOf(PlayItem.SavedTrack("a", PieceRequest(STYLES[0], 1, 300), "a"))))

    @Test fun `the old place passes into the new one within a little more than a second`() {
        val e = Ears(nine); e.engine.play(song, null); e.sec(20.0); e.seek(150_000)
        val old = ArrayList<Double>(); val new = ArrayList<Double>(); e.sec(8.0) { old += e.tone(LOW); new += e.tone(HIGH) }
        val full = new.last(); val both = old.indices.count { old[it] > full * .1 && new[it] > full * .1 }
        assertTrue("heard together for ${both / 10.0} s", both in 7..13)
        assertTrue("a gap", old.indices.all { hypot(old[it], new[it]) > full * .5 })
    }

    /** Where the music is quiet, it is lifted slowly. That must not be taken along to a loud place. */
    @Test fun `a jump out of a quiet beginning is no blast`() {
        for (quiet in listOf(.02f, .05f)) {
            val e = Ears(nine, quiet); e.engine.play(song, null); e.sec(40.0); e.seek(150_000); e.sec(1.5)
            val after = ArrayList<Double>(); e.sec(3.0) { after += e.loudness() }; e.sec(30.0)
            assertEquals("quiet $quiet", e.loudness(), after.max(), 3.0)
        }
    }

    @Test fun `after a jump the shop still closes with a fade, and on time`() {
        val day = SessionSource.Day(DayProgram("d", "Day", listOf(Block("b", t("09:00"), BlockContent.OfItem(PlayItem.Preset("p", "x", 100L)))), t("10:00")))
        for (jump in listOf(false, true)) {
            val e = Ears(at("2026-05-04T09:57")); e.engine.play(day, null); e.sec(40.0); if (jump) { e.seek(90_000); e.sec(5.0) }
            val heard = ArrayList<Double>(); while (e.engine.state().status == EngineStatus.PLAYING) { e.tenth(); heard += e.loudness() }
            assertEquals("jump $jump: end", 0.0, Duration.between(at("2026-05-04T10:00"), e.now).toMillis() / 1000.0, 0.5)
            val full = heard.take(200).average(); val fading = heard.count { it < full - 3 && it > full - 40 } / 10.0
            assertTrue("jump $jump: fades for $fading s", fading >= 6)
        }
    }

    private companion object { const val TENTH = SAMPLE_RATE / 10; const val LOW = 300.0; const val HIGH = 900.0 }
}
