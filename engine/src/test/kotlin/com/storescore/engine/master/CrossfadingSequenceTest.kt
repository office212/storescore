package com.storescore.engine.master

import com.storescore.engine.model.AudioSource
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CrossfadingSequenceTest {
    /** A mastered piece that ends with a ring-out of [ring] seconds. */
    private fun piece(seed: Long, seconds: Double, ring: Double, plucky: Boolean = false): AudioSource {
        val db = { t: Double -> -20.0 - 30 * ((t - (seconds - ring)) / ring).coerceAtLeast(0.0) }
        val src = if (plucky) Signals.band(seed, seconds, db) else Signals.noise(seed, seconds, db = db)
        return Mastering(src, MasterConfig(totalFrames = sec(seconds)))
    }

    private fun items(n: Int, seconds: Double, ring: Double, plucky: Boolean = false, cut: Long = Long.MAX_VALUE): () -> SequenceItem? {
        var i = 0
        return { if (i == n) null else { i++; SequenceItem("p$i", piece(100L + i, seconds, ring, plucky), sec(seconds), cutAtFrame = cut) } }
    }

    @Test fun `no gap and no jump`() {
        for (ring in listOf(0.5, 3.0, 6.0)) for (fade in listOf(4.0, 6.0, 8.0)) {
            val m = measure(CrossfadingSequence(items(4, 40.0, ring), fade))
            val body = m.shortTerm.drop(2).dropLast(8)
            println("ring $ring fade $fade: ST %.2f .. %.2f TP %.2f, ${m.frames / 44100.0} s".format(body.min(), body.max(), m.dbtp))
            assertTrue("ring $ring fade $fade ${body.min()}..${body.max()}", body.min() > -15.6 && body.max() < -12.5)
            assertTrue(m.dbtp <= -1.0)
        }
    }

    @Test fun `musical material stays within its own spread`() {
        val alone = measure(piece(101, 60.0, 4.0, true)).shortTerm.drop(2).dropLast(8)
        val m = measure(CrossfadingSequence(items(5, 60.0, 4.0, true)))
        val body = m.shortTerm.drop(2).dropLast(8)
        println("one piece %.1f..%.1f, sequence %.1f..%.1f".format(alone.min(), alone.max(), body.min(), body.max()))
        assertTrue(body.min() > alone.min() - 1.5 && body.max() < alone.max() + 1.5)
        assertTrue(m.dbtp <= -1.0)
    }

    @Test fun `what is long past is let go, and what is still to be heard is not`() {
        val s = CrossfadingSequence(items(14, 40.0, 3.0), 6.0); val buf = FloatArray(2 * 44100)
        while (true) {
            val n = s.render(buf, 0, 44100); if (n == 0) break
            // The speaker is up to a minute and a half behind.
            for (behind in listOf(0.0, 30.0, 90.0, 120.0)) if (s.outputFrame > sec(behind)) assertTrue(s.positionAt(s.outputFrame - sec(behind)) != null)
        }
        assertTrue(s.outputFrame > sec(400.0)); assertNull(s.positionAt(sec(100.0)))
    }

    @Test fun `timeline maps frames to items`() {
        val changes = ArrayList<Pair<String, Long>>()
        val s = CrossfadingSequence(items(3, 40.0, 3.0), 6.0, startFrame = 1000, onItem = { i, f -> changes += i.id to f })
        val out = s.toArray()
        assertEquals(listOf("p1", "p2", "p3"), changes.map { it.first })
        assertNull(s.positionAt(999))
        assertEquals(500, s.positionAt(1500)!!.itemFrame)
        val p2 = s.positionAt(changes[1].second)!!
        assertEquals("p2", p2.item.id)
        assertEquals("p1", s.positionAt(changes[1].second - 1)!!.item.id)
        assertTrue(p2.itemFrame in sec(2.0)..sec(4.0))
        // In the middle of the second item the output is that item, sample for sample.
        val at = changes[1].second + sec(10.0)
        val pos = s.positionAt(at)!!
        val own = piece(102, 40.0, 3.0).toArray()
        for (i in 0 until 2000) assertEquals(own[2 * pos.itemFrame.toInt() + i], out[2 * (at - 1000).toInt() + i], 0f)
    }

    @Test fun `cut items, start in the middle, exact end`() {
        val s = CrossfadingSequence(items(3, 60.0, 3.0, cut = sec(20.0)), 5.0)
        val m = measure(s)
        assertEquals(sec(60.0) - 2 * sec(5.0), m.frames)
        assertTrue("${m.shortTerm}", m.shortTerm.drop(1).dropLast(1).all { abs(it + 14) < 1.5 })
        val raw = piece(1, 30.0, 2.0).toArray()
        var given = false
        val half = CrossfadingSequence({ if (given) null else { given = true; SequenceItem("a", raw.copyOfRange(20 * 88200, raw.size).asSource(), sec(30.0), startFrame = sec(20.0)) } })
        assertArrayEquals(raw.copyOfRange(20 * 88200, raw.size), half.toArray(777), 0f)
        assertEquals(sec(21.0), half.positionAt(sec(1.0))!!.itemFrame)
    }

    @Test fun `skip and closing time`() {
        val s = CrossfadingSequence(items(100, 40.0, 3.0), 4.0)
        val buf = FloatArray(2 * 44100)
        repeat(10) { s.render(buf, 0, 44100) }
        s.skipToNext()
        repeat(5) { s.render(buf, 0, 44100) }
        assertEquals("p2", s.positionAt(s.outputFrame)!!.item.id)
        s.fadeOutAt(sec(100.0) + 77, sec(10.0))
        val rest = s.toArray(1000)
        assertEquals(sec(110.0) + 77 - sec(15.0), rest.size / 2L)
        val level = { t: Int -> rmsDb(rest.copyOfRange((t - 15) * 88200, (t - 15) * 88200 + 88200)) }
        assertTrue(level(102) < level(98)); assertTrue(level(105) < level(98) - 4); assertTrue(level(109) < level(98) - 25)
        assertTrue(abs(rest.last()) < 1e-3)
    }

    @Test fun `block size does not matter`() {
        val a = CrossfadingSequence(items(3, 20.0, 2.0)).toArray(4096)
        val b = CrossfadingSequence(items(3, 20.0, 2.0)).toArray(1, 9000, 333)
        assertArrayEquals(a, b, 0f)
    }

    @Test fun `empty programme`() = assertEquals(0, CrossfadingSequence({ null }).toArray().size)
}
