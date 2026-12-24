package com.storescore.engine.synth

import com.storescore.engine.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class SynthRendererTest {
    private val band = Lab.band(24)

    /** Legato chains, slides, drones across sections, tremolos: everything that carries state. */
    private fun tangled(): TestPiece {
        val n = ArrayList<NoteEvent>()
        n += NoteEvent(Role.PAD, Lab.sec(0.1), Lab.sec(18.0).toInt(), 45f, 0.6f)
        n += NoteEvent(Role.CHORDS, Lab.sec(3.0), Lab.sec(6.0).toInt(), 57f, 0.7f, Articulation.TREMOLO)
        for (i in 0 until 60) {
            val a = when { i % 7 == 6 -> Articulation.TRILL; i % 4 == 0 -> Articulation.NORMAL; i % 5 == 2 -> Articulation.STACCATO; else -> Articulation.LEGATO }
            n += NoteEvent(Role.LEAD, Lab.sec(0.3 * i), Lab.sec(0.3).toInt(), 62f + (i * 5) % 9 + 0.5f * (i % 2), 0.7f, a, if (i % 3 == 1) 62f else Float.NaN)
            n += NoteEvent(Role.PERC, Lab.sec(0.3 * i + 0.15), 3000, (DrumSound.DUM.ordinal + i % 5).toFloat(), 0.7f)
        }
        val parts = listOf(PartSpec(Role.LEAD, "eastern_violin", 0f, 0.1f, 0.4f), PartSpec(Role.PAD, "drone", -6f, 0f, 0.5f), PartSpec(Role.CHORDS, "qanun", -3f, -0.3f, 0.4f), PartSpec(Role.PERC, "kit_darbuka", -3f, 0f, 0.2f))
        return TestPiece(parts, n, Lab.sec(20.0), 0.6f, Lab.sec(5.0))
    }

    private fun assertClose(what: String, a: FloatArray, from: Int, b: FloatArray, db: Double) {
        var e = 0.0; var s = 0.0
        for (i in b.indices) { val d = (a[from + i] - b[i]).toDouble(); e += d * d; s += a[from + i].toDouble() * a[from + i] }
        val err = 10 * StrictMath.log10((e + 1e-20) / (s + 1e-20))
        assertTrue("$what: error $err dB", err < db)
    }

    @Test fun sameRequestSameSamples() {
        val a = Lab.render(band, true)
        SoundCache.clear()
        assertArrayEquals(a, Lab.render(band, true), 0f)
    }

    @Test fun blockSizeDoesNotMatter() {
        val a = Lab.render(tangled(), true, block = 4096)
        for (b in intArrayOf(1, 63, 64, 1000)) assertArrayEquals("block $b", a, Lab.render(tangled(), true, block = b), 0f)
    }

    @Test fun startingInTheMiddleEqualsPlayingThrough() {
        for (p in listOf(band, tangled())) {
            val full = Lab.render(p)
            for (t in doubleArrayOf(0.7, 4.99, 5.0, 7.31, 11.0, 13.777, 17.9)) {
                val s = Lab.sec(t) + 13
                assertClose("start $t", full, (s * 2).toInt(), Lab.render(p, start = s), -60.0)
            }
        }
    }

    @Test fun pausesOnTheWayToTheMiddleChangeNothing() {
        fun render(between: (() -> Unit)?): FloatArray {
            val r = if (between == null) SynthRendererFactory.create(band, MixerState(), Lab.sec(13.0)) else SynthRendererFactory.create(band, MixerState(), Lab.sec(13.0), between)
            return FloatArray(2 * 44100).also { r.render(it, 0, 44100) }
        }
        var calls = 0; val a = render(null)
        assertArrayEquals(a, render { calls++ }, 0f)
        // One for every part, and one for every three quarters of a second on the way.
        assertTrue("$calls", calls > band.parts.size + 3)
    }

    @Test fun reportsLengthAndEnd() {
        val r = SynthRendererFactory.create(band, MixerState(), band.totalFrames - 100)
        val x = FloatArray(1000) { 9f }
        assertEquals(100, r.render(x, 10, 300))
        assertEquals(9f, x[19], 0f); assertEquals(9f, x[220], 0f)
        assertTrue(abs(x[218]) < 1e-3)
        assertEquals(0, r.render(x, 0, 300))
    }

    @Test fun muteSoloAndVolume() {
        val lead = PartMix(solo = true)
        val solo = Lab.render(band, mixer = MixerState(mapOf(Role.LEAD to lead)))
        val alone = Lab.render(TestPiece(band.parts.filter { it.role == Role.LEAD }, (0 until band.sections.size).flatMap { band.events(it) }, band.totalFrames, band.space, Lab.sec(9.6)))
        assertArrayEquals(alone, solo, 0f)
        val muted = Lab.render(band, mixer = MixerState(Role.entries.associateWith { PartMix(mute = true) }))
        assertTrue(muted.all { it == 0f })
        val half = Lab.render(band, mixer = MixerState(mapOf(Role.LEAD to lead.copy(volume = 0.5f))))
        assertClose("half volume", FloatArray(solo.size) { solo[it] * 0.5f }, 0, half, -80.0)
    }

    @Test fun anyInstrumentOnAnyRoleSurvives() {
        for (id in listOf("kit_darbuka", "tuba", "piccolo", "grand_piano", "warm_pad", "kit_acoustic", "no_such_instrument")) for (role in listOf(Role.LEAD, Role.BASS, Role.DRUMS, Role.PAD)) {
            val x = Lab.render(Lab.band(5), true, mixer = MixerState(mapOf(role to PartMix(id, solo = true))))
            assertTrue("$id on $role", x.all { it.isFinite() } && Lab.peakDb(x) > -50)
        }
    }

    @Test fun transposedInstrumentKeepsThePitchClass() {
        val p = Lab.piece("violin", listOf(NoteEvent(Role.LEAD, 0, Lab.sec(1.0).toInt(), 69f, 0.8f)), 1.5)
        val x = Lab.render(p, mixer = MixerState(mapOf(Role.LEAD to PartMix("tuba"))))
        // A4 becomes A in the tuba's range, so its period fits a whole number of times in 1/55 s.
        val lag = (SR / 55).toInt(); var c = 0.0; var e = 0.0
        for (i in 20000 until 40000) { c += (x[i * 2] * x[(i + lag) * 2]).toDouble(); e += (x[i * 2] * x[i * 2]).toDouble() }
        assertTrue("${c / e}", c / e > 0.9)
    }

    @Test fun denseScoreStaysCleanAndBounded() {
        val n = ArrayList<NoteEvent>()
        for (i in 0 until 400) n += NoteEvent(Role.ARP, Lab.sec(0.01 * i), Lab.sec(3.0).toInt(), 40f + i % 47, 0.7f)
        for (i in 0 until 60) n += NoteEvent(Role.PAD, Lab.sec(0.05 * i), Lab.sec(3.0).toInt(), 45f + i % 29, 0.7f)
        val x = Lab.render(TestPiece(listOf(PartSpec(Role.ARP, "harp", 0f, 0f, 0.5f), PartSpec(Role.PAD, "choir_ah", 0f, 0f, 0.5f)), n, Lab.sec(8.0)), true)
        assertTrue(x.all { it.isFinite() })
    }

    @Test fun reverbDecaysSmoothlyWithoutRinging() {
        for (space in floatArrayOf(0f, 0.5f, 1f)) {
            val v = Reverb(space); val n = 3 * SAMPLE_RATE / BLOCK; val out = FloatArray(n * BLOCK)
            val sl = FloatArray(BLOCK); val sr = FloatArray(BLOCK)
            for (b in 0 until n) {
                val l = FloatArray(BLOCK); val r = FloatArray(BLOCK)
                if (b == 0) { sl[0] = 1f; sr[0] = 1f }
                v.process(b * BLOCK.toLong(), sl, sr, l, r)
                l.copyInto(out, b * BLOCK)
            }
            fun rms(t: Double) = sqrt((Lab.sec(t).toInt() until Lab.sec(t + 0.1).toInt()).sumOf { (out[it] * out[it]).toDouble() } / 4410)
            assertTrue("space $space decays", rms(2.5) < rms(0.1) * 0.12)
            // Ringing would show as one bin far above its neighbourhood in the late tail.
            val m = 16384; val re = FloatArray(m) { out[Lab.sec(0.5).toInt() + it] * (0.5 - 0.5 * cs(2 * Math.PI * it / m)).toFloat() }; val im = FloatArray(m)
            Fft.of(m).run(re, im)
            val p = DoubleArray(m / 2) { (re[it] * re[it] + im[it] * im[it]).toDouble() }
            for (k in 200 until 2500) { val local = (k - 60..k + 60).sumOf { p[it] } / 121; assertTrue("space $space bin $k", p[k] < 22 * local) }
        }
    }

    /** Logged for the record; machines differ, so only a disaster fails. */
    @Test fun speed() {
        val p = Lab.band(30)
        repeat(3) { Lab.render(p, true) }
        var best = Long.MAX_VALUE
        repeat(3) { val t = System.nanoTime(); Lab.render(p, true); best = minOf(best, System.nanoTime() - t) }
        SoundCache.clear()
        val t = System.nanoTime(); SynthRendererFactory.create(p, MixerState()).render(FloatArray(4 * SAMPLE_RATE), 0, 2 * SAMPLE_RATE); val first = System.nanoTime() - t
        val u = System.nanoTime(); SynthRendererFactory.create(p, MixerState(), Lab.sec(21.0)); val seek = System.nanoTime() - u
        println("synth speed: %.0fx real time, first 2 s in %.0f ms, seek %.0f ms, cache %.1f MB".format(30e9 / best, first / 1e6, seek / 1e6, SoundCache.bytes() / 1048576.0))
        assertTrue(30e9 / best > 8)
        assertTrue(SoundCache.bytes() <= SoundCache.CAP_BYTES + 4_000_000)
    }
}
