package com.storescore.engine.master

import com.storescore.engine.model.AudioSource
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class MasteringTest {
    private val material = linkedMapOf<String, () -> AudioSource>(
        "steady noise" to { Signals.noise(1, 60.0) { -20.0 } },
        "band" to { Signals.band(2, 60.0) { -14.0 } },
        "slow plucks" to { Signals.plucks(3, 60.0, 1.2, 0.35) },
        "sparse plucks" to { Signals.plucks(4, 60.0, 0.6, 0.25) },
        "crest over 20 dB" to { Signals.plucks(4, 60.0, 1.5, 0.25, 3.0) },
        "quiet then loud" to { Signals.noise(5, 120.0) { t -> if (t < 40) -36.0 else -20.0 } },
        "loud then quiet" to { Signals.noise(5, 180.0) { t -> if (t < 60) -16.0 else -25.0 } },
        "alternating sections" to { Signals.band(6, 240.0) { t -> if ((t / 40).toInt() % 2 == 0) -24.0 else -14.0 } },
        "soft intro" to { Signals.band(6, 60.0) { t -> if (t < 8) -30.0 else if (t < 16) -22.0 else -14.0 } },
        // A soft piano with a loud note now and then: the loud notes are held down again and again, and the leveler has to make up for that.
        "loud notes over quiet ones" to { Signals.noise(9, 120.0) { t -> val x = t % 6; if (t > 110) -31.0 - (t - 110) * 2 else if (x < 1.5) -20.0 - 4 * x else -31.0 } },
        "fade out" to { Signals.noise(7, 60.0) { t -> if (t < 50) -20.0 else -20.0 - (t - 50) * 5 } },
        "far too hot" to { Signals.noise(7, 60.0) { 10.0 } },
        "far too quiet" to { Signals.band(8, 60.0) { -45.0 } },
    )

    @Test fun `every kind of material lands on target`() {
        for ((name, make) in material) {
            val raw = make().toArray()
            for (total in listOf<Long?>(raw.size / 2L, null)) {
                val m = measure(Mastering(raw.asSource(), MasterConfig(totalFrames = total)))
                println("$name (length ${if (total == null) "unknown" else "known"}): $m")
                assertEquals("$name loudness", -14.0, m.integrated, 0.5)
                assertTrue("$name peak ${m.dbtp}", m.dbtp <= -1.2)
                assertEquals("$name length", raw.size / 2L, m.frames)
            }
        }
    }

    @Test fun `first seconds are already right`() {
        for (db in listOf(-35.0, -20.0, -5.0)) {
            val m = measure(Mastering(Signals.band(11, 20.0) { db }))
            assertEquals("start at $db", -14.0, m.shortTerm.first(), 1.5)
        }
    }

    @Test fun `gain moves slowly and leaves fades alone`() {
        val raw = Signals.noise(7, 60.0) { t -> if (t < 50) -20.0 else -20.0 - (t - 50) * 5 }.toArray()
        val out = Mastering(raw.asSource()).toArray()
        fun gain(sec: Double): Double {
            val a = (sec * 88200).toInt() / 2 * 2
            return rmsDb(out.copyOfRange(a, a + 44100)) - rmsDb(raw.copyOfRange(a, a + 44100))
        }
        var last = gain(1.0)
        var t = 2.0
        while (t < 58) { val g = gain(t); assertTrue("slew at $t: ${g - last}", abs(g - last) < 0.7); last = g; t += 1 }
        assertTrue("tail pumped by ${gain(58.0) - gain(48.0)}", gain(58.0) - gain(48.0) < 1.0) // mostly the peak compressor letting go
    }

    @Test fun `a held last chord sinks instead of stopping at full level`() {
        val raw = Signals.noise(7, 60.0) { -20.0 }.toArray()
        val out = Mastering(raw.asSource(), MasterConfig(totalFrames = raw.size / 2L)).toArray()
        fun level(sec: Double) = (sec * 44100).toInt().let { rmsDb(out.copyOfRange(2 * it, 2 * it + 22050)) }
        val steps = listOf(55.0, 56.5, 57.5, 58.5, 59.5).map(::level)
        assertTrue("$steps", steps.zipWithNext().all { (a, b) -> b < a - 0.5 })
        assertTrue("$steps", steps.last() < steps.first() - 12)
    }

    @Test fun `sections keep up to 3 dB of contrast`() {
        val out = Mastering(Signals.noise(12, 240.0) { t -> if ((t / 60).toInt() % 2 == 0) -28.0 else -18.0 }).toArray()
        fun lufs(from: Int, to: Int) = LoudnessMeter().also { it.process(out, from * 44100, (to - from) * 44100) }.integrated
        val quiet = lufs(145, 175); val loud = lufs(205, 235)
        println("contrast in 10 dB, out %.1f".format(loud - quiet))
        assertTrue(loud - quiet > 1.5)
        assertTrue(abs(loud + 14) < 3.2 && abs(quiet + 14) < 3.2)
    }

    @Test fun `block size does not matter`() {
        val raw = Signals.band(9, 15.0) { -18.0 }.toArray()
        val a = Mastering(raw.asSource()).toArray(4096)
        val b = Mastering(raw.asSource()).toArray(1, 511, 7000, 64, 4410)
        assertArrayEquals(a, b, 0f)
    }

    @Test fun `empty, tiny and silent input`() {
        assertEquals(0, Mastering(FloatArray(0).asSource()).toArray().size)
        assertEquals(200, Mastering(FloatArray(200) { 0.1f }.asSource()).toArray().size)
        assertTrue(Mastering(FloatArray(88200 * 4).asSource()).toArray().all { it == 0f })
        // Silence, then music: the first note must not be blasted or lost.
        val m = measure(Mastering(Signals.noise(3, 30.0) { t -> if (t < 6) -200.0 else -30.0 }))
        assertEquals(-14.0, m.integrated, 0.5)
        assertTrue(m.dbtp < -3)
    }

    @Test fun `resumes at the same level`() {
        val raw = Signals.band(13, 60.0) { -22.0 }.toArray()
        val whole = Mastering(raw.asSource())
        val reference = whole.toArray()
        for (sec in listOf(5, 20, 40)) {
            val at = sec * 44100L
            val state = Json.decodeFromString<MasterState>(Json.encodeToString(MasterState.serializer(), whole.stateAt(at)!!))
            assertTrue(Json.encodeToString(MasterState.serializer(), state).length < 12000)
            assertTrue(at - state.frame in 0..44100L)
            val rest = raw.copyOfRange((2 * at).toInt(), raw.size)
            val out = Mastering(rest.asSource(), MasterConfig(startFrame = at, initialLookaheadSec = 0.6), state).toArray()
            assertEquals(rest.size, out.size)
            for (w in 0 until 15) {
                val a = w * 88200
                val d = rmsDb(out.copyOfRange(a, a + 88200)) - rmsDb(reference.copyOfRange((2 * at).toInt() + a, (2 * at).toInt() + a + 88200))
                assertTrue("resume at $sec s, second $w: $d dB", abs(d) < 0.7)
            }
        }
    }

    /** Harmonic and other distortion of a tone driven 4 dB into the limiter and through the compressor knee. */
    @Test fun `low distortion under limiting`() {
        for (f in listOf(45.0, 110.0, 1000.0)) for (compress in listOf(false, true)) {
            val x = Signals.tone(f, 4.0, 4.0).toArray()
            val control = PeakControl(-1.3, compress); val scan = BlockPeaks(); val p = FloatArray(BLOCKS)
            val gains = ArrayList<Double>()
            for (h in 0 until 40) { scan.scan(x, h * HOP, p, 0); for (b in 0 until BLOCKS) gains += control.push(p[b], 0.0) }
            val y = FloatArray(39 * 2 * HOP)
            val shift = PeakControl.LOOK + 1
            for (b in 0 until 39 * BLOCKS) ramp(x, b * BLOCK, y, b * BLOCK, BLOCK, dbToGainF(gains[b + shift]), dbToGainF(gains[b + shift + 1]))
            // Fit the fundamental over whole seconds and see what is left.
            val n0 = 88200; val n = 44100
            var c = 0.0; var s = 0.0; var e = 0.0
            for (i in 0 until n) { val v = y[2 * (n0 + i)].toDouble(); val w = 2 * PI * f * i / 44100; c += v * cos(w); s += v * sin(w); e += v * v }
            val fund = 2 * (c * c + s * s) / n
            val thd = sqrt(maxOf(e - fund, 0.0) / fund)
            println("THD+N at $f Hz, compressor $compress: %.4f%%".format(thd * 100))
            assertTrue("THD $thd", thd < 0.002)
            assertTrue(TruePeakMeter().also { it.process(y, 0, y.size / 2) }.dbtp <= -1.29)
        }
    }

    @Test fun `limiter holds the ceiling on hostile input`() {
        val r = com.storescore.engine.model.Rng(5)
        val a = FloatArray(88200 * 6) { i -> val g = if ((i / 9000) % 3 == 0) 3f else 0.2f; (r.nextFloat() * 2 - 1) * g }
        val l = HopLimiter(-1.1)
        val hop = FloatArray(2 * HOP); val m = TruePeakMeter()
        for (h in 0 until a.size / 2 / HOP) { System.arraycopy(a, h * 2 * HOP, hop, 0, 2 * HOP); l.process(hop); m.process(hop, 0, HOP) }
        println("hostile noise after limiter %.2f dBTP".format(m.dbtp))
        assertTrue(m.dbtp <= -1.0)
    }

    @Test fun `limiter is transparent below the ceiling`() {
        val a = Signals.band(3, 5.0) { -14.0 }.toArray()
        val l = HopLimiter(-1.1); val hop = FloatArray(2 * HOP)
        for (h in 0 until 50) {
            System.arraycopy(a, h * 2 * HOP, hop, 0, 2 * HOP); l.process(hop)
            if (h > 0) for (i in hop.indices) assertEquals(a[(h - 1) * 2 * HOP + i], hop[i], 0f)
        }
    }

    @Test fun `faster than 100 times real time`() {
        val raw = Signals.band(2, 120.0) { -14.0 }.toArray()
        var best = 0.0
        repeat(6) { val t = System.nanoTime(); Mastering(raw.asSource()).readAll(1024) { _, _ -> }; best = maxOf(best, 120 / ((System.nanoTime() - t) / 1e9)) }
        println("mastering speed x%.0f".format(best))
        assertTrue("x$best", best > 100)
    }
}
