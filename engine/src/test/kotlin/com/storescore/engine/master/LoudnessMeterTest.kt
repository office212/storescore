package com.storescore.engine.master

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class LoudnessMeterTest {
    private fun meter(a: FloatArray) = LoudnessMeter().also { it.process(a, 0, a.size / 2) }

    /** EBU Tech 3341: a stereo 1 kHz sine at x dBFS peak reads x LUFS. */
    @Test fun `reference tones`() {
        for (db in listOf(-23.0, -33.0, -14.0)) {
            val m = meter(Signals.tone(1000.0, db, 20.0).toArray())
            assertEquals(db, m.integrated, 0.05); assertEquals(db, m.shortTerm, 0.05); assertEquals(db, m.momentary, 0.05)
        }
    }

    /** Tech 3341 cases 3 and 4: quieter parts fall under the relative and absolute gates. */
    @Test fun `gating`() {
        fun seq(vararg p: Pair<Double, Double>) = p.map { Signals.tone(1000.0, it.first, it.second).toArray() }.reduce { a, b -> a + b }
        assertEquals(-23.0, meter(seq(-36.0 to 10.0, -23.0 to 60.0, -36.0 to 10.0)).integrated, 0.1)
        assertEquals(-23.0, meter(seq(-72.0 to 10.0, -36.0 to 10.0, -23.0 to 60.0, -36.0 to 10.0, -72.0 to 10.0)).integrated, 0.1)
        assertEquals(-23.0, meter(seq(-26.0 to 20.0, -20.0 to 20.1, -26.0 to 20.0)).integrated, 0.1)
    }

    @Test fun `silence and block size`() {
        assertEquals(Double.NEGATIVE_INFINITY, meter(FloatArray(88200 * 5)).integrated, 0.0)
        val a = Signals.band(1, 12.0) { -14.0 }.toArray()
        val whole = meter(a).integrated
        val m = LoudnessMeter()
        var p = 0; var k = 1
        while (p < a.size / 2) { val n = minOf(k * 37 % 5000 + 1, a.size / 2 - p); m.process(a, p, n); p += n; k++ }
        assertEquals(whole, m.integrated, 1e-9)
    }

    @Test fun `true peak sees between samples`() {
        // fs/4 sine sampled at 45 degrees: samples reach 0.707 of the true peak.
        val a = FloatArray(2 * 44100) { val n = it / 2; (0.5 * sin(PI / 2 * n + PI / 4)).toFloat() }
        val fade = 2000
        for (i in 0 until 2 * fade) { a[i] = a[i] * (i / 2) / fade; a[a.size - 1 - i] = a[a.size - 1 - i] * (i / 2) / fade }
        assertEquals(-6.02, TruePeakMeter().also { it.process(a, 0, 44100) }.dbtp, 0.1)
        for (f in listOf(997.0, 7000.0, 13000.0, 18000.0)) {
            val t = Signals.tone(f, -3.0, 1.0).toArray()
            // The hard start of a tone overshoots by itself; look at the steady part through a fade.
            for (i in 0 until 4000) { val g = i / 4000f; t[2 * i] *= g; t[2 * i + 1] *= g; t[t.size - 1 - 2 * i] *= g; t[t.size - 2 - 2 * i] *= g }
            assertEquals("$f Hz", -3.0, TruePeakMeter().also { it.process(t, 0, 44100) }.dbtp, 0.25)
        }
        val m = TruePeakMeter(); m.process(a, 0, 20000)
        val first = m.dbtp
        assertEquals("reading does not change the state", first, m.dbtp, 0.0)
        assertTrue(first <= -5.9)
    }
}
