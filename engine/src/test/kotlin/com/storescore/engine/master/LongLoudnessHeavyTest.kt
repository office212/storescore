package com.storescore.engine.master

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LongLoudnessHeavyTest {
    private val movements = doubleArrayOf(-14.0, -20.0, -11.0, -24.0, -16.0, -28.0, -13.0)

    @Test fun `four hours in one piece`() {
        val seconds = 4 * 3600.0
        val src = Signals.band(77, seconds) { t -> movements[(t / 170).toInt() % movements.size] + (if ((t / 23).toInt() % 2 == 0) 0.0 else -4.0) }
        val m = measure(Mastering(src, MasterConfig(totalFrames = sec(seconds))))
        val body = m.shortTerm.drop(5).dropLast(8).sorted()
        println("4 h: $m, 1st and 99th percentile of short-term ${body[body.size / 100]} .. ${body[body.size * 99 / 100]}")
        assertEquals(-14.0, m.integrated, 0.5)
        assertTrue(m.dbtp <= -1.0)
        assertEquals(sec(seconds), m.frames)
    }

    @Test fun `two hours of short pieces in sequence`() {
        var i = 0
        val seq = CrossfadingSequence({
            if (++i > 42) null else {
                val len = 120.0 + 17 * (i % 9)
                val db = movements[i % movements.size]
                val src = if (i % 3 == 0) Signals.plucks(i.toLong(), len, 1.6, 0.5) { db } else Signals.band(i.toLong(), len) { t -> db + (if (t > len / 2) 3.0 else 0.0) }
                SequenceItem("$i", Mastering(src, MasterConfig(totalFrames = sec(len))), sec(len))
            }
        })
        val m = measure(seq)
        println("sequence: $m, ${m.frames / 44100} s")
        assertEquals(-14.0, m.integrated, 0.5)
        assertTrue(m.dbtp <= -1.0)
        assertTrue("hole or swell: $m", m.shortTerm.drop(2).dropLast(8).let { it.min() > -20 && it.max() < -9 })
    }
}
