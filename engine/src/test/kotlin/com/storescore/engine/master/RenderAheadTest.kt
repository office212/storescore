package com.storescore.engine.master

import com.storescore.engine.model.AudioSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class RenderAheadTest {
    private fun wave(freq: Double, amp: Double, start: Long, total: Long = Long.MAX_VALUE, onRender: () -> Unit = {}) =
        TestSource(total, start) { o, off, n, p ->
            onRender()
            for (i in 0 until n) { val v = (amp * sin(2 * PI * freq * (p + i) / 44100)).toFloat(); o[2 * (off + i)] = v; o[2 * (off + i) + 1] = v }
        }

    private fun manual(source: AudioSource, sec: Double = 10.0) = RenderAhead(source, capacitySec = sec, threaded = false)
    private fun RenderAhead.fill() { while (pump()) Unit }

    /** Largest step between neighbouring samples; a click shows up as a step no smooth wave of this frequency can make. */
    private fun maxStep(a: ShortArray, frames: Int): Int { var m = 0; for (i in 1 until frames) m = maxOf(m, abs(a[2 * i] - a[2 * i - 2])); return m }

    @Test fun `plays the source and sleeps when full`() {
        var renders = 0
        val r = manual(wave(300.0, 0.5, 0) { renders++ })
        assertFalse(r.isReady)
        while (!r.isReady) r.pump()
        assertTrue(r.bufferedFrames in 17640..22050)
        r.fill()
        assertTrue(r.bufferedFrames > 9.5 * 44100)
        val full = renders
        val out = ShortArray(2 * 44100)
        assertEquals(44100, r.read(out, 0, 44100))
        assertFalse("no refill for a small dent", r.pump()); assertEquals(full, renders)
        for (i in 0 until 44100) assertEquals(0.5 * 32767 * sin(2 * PI * 300 * i / 44100), out[2 * i].toDouble(), 2.0)
        repeat(3) { r.read(out, 0, 44100) }
        assertTrue("refills below 70 percent", r.pump())
        r.fill()
        assertEquals(4L * 44100, r.playheadFrame)
        assertEquals(0L, r.underruns)
    }

    @Test fun `underrun and end`() {
        val r = manual(wave(300.0, 0.5, 0, 50000))
        val out = ShortArray(2 * 60000)
        assertEquals(0, r.read(out, 0, 100)); assertEquals("not ready is not an underrun", 0L, r.underruns)
        while (!r.isReady) r.pump()
        val got = r.read(out, 0, 60000)
        assertTrue(got < 60000); assertEquals(1L, r.underruns); assertFalse(r.isEnded)
        r.fill()
        assertEquals(50000 - got, r.read(out, 0, 60000)); assertTrue(r.isEnded); assertEquals(1L, r.underruns)
        assertFalse(r.pump())
    }

    @Test fun `hot swap is prompt, continuous and clickless`() {
        val r = manual(wave(300.0, 0.5, 0)); r.fill()
        val out = ShortArray(2 * 4 * 44100)
        r.read(out, 0, 44100)
        var asked = -1L
        r.replaceFrom { f -> asked = f; wave(300.0, 0.2, f) }
        r.pump()
        assertEquals(1, r.swaps); assertEquals(44100L + 11025, asked)
        r.fill()
        r.read(out, 44100, 3 * 44100)
        for (i in 0 until asked.toInt()) assertEquals(16383.0 * sin(2 * PI * 300 * i / 44100), out[2 * i].toDouble(), 2.0)
        for (i in asked.toInt() + 5292 until 4 * 44100) assertEquals(6553.0 * sin(2 * PI * 300 * i / 44100), out[2 * i].toDouble(), 2.0)
        // In phase, equal power adds up to at most 1.08 of the louder one.
        assertTrue(maxStep(out, 4 * 44100) <= 16383 * 2 * PI * 300 / 44100 * 1.1 + 3)
    }

    @Test fun `slow new source postpones the splice`() {
        val r = manual(wave(300.0, 0.5, 0)); r.fill()
        val out = ShortArray(2 * 10 * 44100)
        var pos = r.read(out, 0, 44100)
        // While the new source renders one chunk the playhead moves on by 1500 frames: slower than the splice point approaches at first.
        r.replaceFrom { f -> wave(300.0, 0.2, f) { pos += r.read(out, pos, 1500) } }
        r.pump()
        assertEquals(1, r.swaps)
        r.fill(); while (pos < 5 * 44100) pos += r.read(out, pos, 5 * 44100 - pos)
        assertEquals(0L, r.underruns)
        assertTrue(maxStep(out, pos) <= 16383 * 2 * PI * 300 / 44100 * 1.1 + 3)
        assertEquals(6553.0, (pos - 441 until pos).maxOf { out[2 * it].toInt() }.toDouble(), 5.0)
    }

    @Test fun `waits for a cushion, and for less of it the longer it takes`() {
        /** What is in stock right after the change, when [played] frames are heard while the new source renders 2048. */
        fun stock(played: Int, cushionMs: Int): Double {
            val r = RenderAhead(wave(300.0, 0.5, 0), capacitySec = 10.0, threaded = false, cushionMs = cushionMs); r.fill()
            val out = ShortArray(2 * 10 * 44100); var pos = r.read(out, 0, 44100)
            r.replaceFrom { f -> wave(300.0, 0.2, f) { if (played > 0) pos += r.read(out, pos, played) } }
            r.pump()
            assertEquals(1, r.swaps); assertEquals(0L, r.underruns)
            return r.bufferedFrames / 44100.0
        }
        assertTrue(stock(0, 1500) in 1.8..2.0)
        assertTrue(stock(1000, 1500) in 0.9..1.4)
        assertEquals(stock(1900, 200), stock(1900, 1500), 0.0)
    }

    @Test fun `rapid requests coalesce`() {
        val r = manual(wave(300.0, 0.5, 0)); r.fill()
        val made = ArrayList<Int>()
        for (k in 1..20) r.replaceFrom { f -> made += k; wave(300.0, 0.01 * k, f) }
        r.pump()
        assertEquals(listOf(20), made)
        // A request that arrives while another is being prepared wins, and the half-prepared one is never heard.
        r.replaceFrom { f -> wave(300.0, 0.9, f) { r.replaceFrom { g -> wave(300.0, 0.3, g) } } }
        r.pump(); assertEquals(1, r.swaps); r.pump(); assertEquals(2, r.swaps)
        r.fill()
        val out = ShortArray(2 * 88200); r.read(out, 0, 88200)
        assertEquals(0.3 * 32767, (80000 until 88200).maxOf { out[2 * it].toInt() }.toDouble(), 5.0)
        assertTrue(out.max() < 0.62 * 32767)
    }

    @Test fun `failures`() {
        var error: Throwable? = null
        val r = RenderAhead(wave(300.0, 0.5, 0), capacitySec = 5.0, threaded = false, onError = { error = it })
        r.fill()
        r.replaceFrom { throw IllegalStateException("bad mixer") }
        r.pump()
        assertNotNull(error); assertEquals(null, r.failure)
        val out = ShortArray(2 * 44100); repeat(8) { assertEquals(44100, r.read(out, 0, 44100)); r.fill() }

        var n = 0
        val b = RenderAhead(wave(300.0, 0.5, 0) { if (++n > 20) error("broken") }, capacitySec = 5.0, threaded = false)
        b.fill()
        assertNotNull(b.failure); assertEquals(20 * 2048, b.read(out, 0, 44100)); assertTrue(b.isEnded)
    }

    @Test fun `a failure that something newer has overtaken is told to nobody`() {
        var told = 0; lateinit var r: RenderAhead; lateinit var b: RenderAhead
        r = RenderAhead(wave(300.0, 0.5, 0), capacitySec = 5.0, threaded = false, onError = { told++ }); r.fill()
        // The change fails while a newer one waits.
        r.replaceFrom { r.replaceFrom { f -> wave(300.0, 0.3, f) }; error("too late") }
        r.pump(); assertEquals(0, told); r.pump(); assertEquals(0, told); assertEquals(1, r.swaps)
        // The running music breaks while a change waits.
        var n = 0
        b = RenderAhead(wave(300.0, 0.5, 0) { if (++n == 20) { b.replaceFrom { f -> wave(300.0, 0.3, f) }; error("broken") } }, capacitySec = 5.0, threaded = false, onError = { told++ }); b.fill()
        assertEquals(0, told); assertEquals(1, b.swaps); assertEquals(null, b.failure); assertFalse(b.isComplete)
        // And when the newer one fails too, that is told.
        r.replaceFrom { r.replaceFrom { error("this one as well") }; error("too late") }
        r.pump(); assertEquals(0, told); r.pump(); assertEquals(1, told); assertEquals(1, r.swaps)
    }

    @Test fun `seek and pause`() {
        val r = manual(wave(300.0, 0.5, 0)); r.fill()
        val out = ShortArray(2 * 4410); r.read(out, 0, 4410)
        r.pause(); assertEquals(0, r.read(out, 0, 100)); assertEquals(4410L, r.playheadFrame); assertEquals(0L, r.underruns); r.resume()
        r.seek(1_000_000) { wave(300.0, 0.5, it) }
        r.pump(); assertFalse(r.isReady); assertEquals(0, r.read(out, 0, 10))
        while (!r.isReady) r.pump()
        assertEquals(1_000_000L, r.playheadFrame)
        r.read(out, 0, 4410)
        assertEquals(16383 * sin(2 * PI * 300 * (1_000_100 % 44100) / 44100), out[200].toDouble(), 3.0)
    }

    @Test fun `threads together under pressure`() {
        val r = RenderAhead(wave(220.0, 0.4, 0), capacitySec = 6.0)
        assertTrue(r.awaitReady(5000))
        val frames = 60 * 44100; val out = ShortArray(2 * frames)
        var pos = 0; var k = 0
        while (pos < frames) {
            if (k++ % 40 == 7) { val a = 0.1 + 0.05 * (k % 9); r.replaceFrom { f -> wave(220.0, a, f) } }
            // About 100 times real time.
            Thread.sleep(0, 100_000)
            pos += r.read(out, pos, minOf(441, frames - pos))
        }
        r.close()
        println("threaded: ${r.swaps} swaps, ${r.underruns} underruns, max step ${maxStep(out, frames)}")
        assertTrue(r.swaps > 10)
        assertTrue(maxStep(out, frames) <= 0.5 * 32767 * 2 * PI * 220 / 44100 * 1.45 + 3)
    }

    @Test fun `hurries only while little is buffered or a change waits`() {
        val calls = java.util.concurrent.LinkedBlockingQueue<Pair<Boolean, String>>()
        fun next() = calls.poll(20, java.util.concurrent.TimeUnit.SECONDS)
        val r = RenderAhead(wave(300.0, 0.5, 0), capacitySec = 60.0, onPace = { calls.add(it to Thread.currentThread().name) })
        assertEquals(true to "render-ahead", next())
        assertEquals("plenty in hand", false to "render-ahead", next())
        while (r.bufferedFrames < 50L * 44100) Thread.sleep(5)
        r.replaceFrom { wave(400.0, 0.5, it) }
        assertEquals("a change is wanted at once", true, next()?.first)
        assertEquals(false, next()?.first)
        r.close()
    }

    @Test fun `consumer does not allocate`() {
        val r = manual(wave(300.0, 0.5, 0)); r.fill()
        val bean = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val out = ShortArray(2 * 441); val id = Thread.currentThread().id
        repeat(100) { r.read(out, 0, 441) }
        bean.getThreadAllocatedBytes(id)
        val a = bean.getThreadAllocatedBytes(id); val b = bean.getThreadAllocatedBytes(id)
        repeat(500) { r.read(out, 0, 441) }
        assertTrue(bean.getThreadAllocatedBytes(id) - b <= (b - a) + 4096)
    }

    @Test fun `spectrum is calm`() {
        val r = manual(wave(100.0, 0.5, 0)); r.fill()
        val tap = SpectrumTap()
        val out = ShortArray(2 * 2205)
        var last = tap.levels.copyOf(); var biggest = 0f
        repeat(80) { r.read(out, 0, 2205); tap.update(r, 50.0); for (b in last.indices) biggest = maxOf(biggest, abs(tap.levels[b] - last[b])); last = tap.levels.copyOf() }
        println("bands for 100 Hz: ${tap.levels.joinToString { "%.2f".format(it) }}")
        assertTrue(tap.levels[0] > 0.6f); assertTrue(tap.levels[6] < 0.05f)
        assertTrue("largest step $biggest", biggest < 0.12f)
        r.pause(); repeat(100) { tap.update(r, 50.0) }
        assertTrue(tap.levels.all { it < 0.02f })
    }

    @Test fun `dither keeps silence silent and is unbiased`() {
        val d = Dither()
        assertEquals(0, d.quantize(0f).toInt())
        var s = 0.0; repeat(100000) { s += d.quantize(0.3f / 32767f) }
        assertEquals(0.3, s / 100000, 0.02)
        assertEquals(32767, d.quantize(2f).toInt()); assertEquals(-32768, d.quantize(-2f).toInt())
    }
}
