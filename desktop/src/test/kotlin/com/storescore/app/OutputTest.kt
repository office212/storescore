package com.storescore.app

import com.storescore.app.playback.AudioOutput
import com.storescore.app.playback.PcmFeed
import com.storescore.app.playback.SilentSpeakers
import com.storescore.app.playback.Speaker
import com.storescore.app.playback.Speakers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class OutputTest {
    /** A 220 Hz tone, whose neighbouring samples are never far apart: any click stands out. */
    private class Tone : PcmFeed {
        @Volatile var on = true
        @Volatile override var generation = 1
        private var at = 0
        override fun read(out: ShortArray, offset: Int, frames: Int): Int {
            if (!on) return 0
            for (i in 0 until frames) { val v = (12000 * sin(2 * PI * 220 * at++ / 44100)).toInt().toShort(); out[2 * (offset + i)] = v; out[2 * (offset + i) + 1] = v }
            return frames
        }
    }
    private class Tape { val left = ArrayList<Short>(); @Synchronized fun add(a: ShortArray, o: Int, n: Int) { for (i in 0 until n) left += a[2 * (o + i)] }; @Synchronized fun copy() = left.toList() }
    private fun steps(t: List<Short>) = t.zipWithNext { a, b -> abs(a - b) }.max()
    private fun until(what: String, ms: Int = 5000, ok: () -> Boolean) { val end = System.nanoTime() + ms * 1_000_000L; while (!ok()) { assertTrue(what, System.nanoTime() < end); Thread.sleep(5) } }

    @Test fun `start, end and fader never click`() {
        val tape = Tape(); val tone = Tone(); var gain = 1f
        val out = AudioOutput(SilentSpeakers(listen = tape::add), tone) { gain }
        out.start(); until("sound") { tape.copy().size > 44100 / 2 }
        gain = 0.3f; Thread.sleep(300); gain = 1f; Thread.sleep(300)
        // The engine goes silent at once when somebody presses pause; the output makes an ending out of what it held back.
        tone.on = false; out.stop(); until("silence") { out.latencyFrames() == 0L }; Thread.sleep(100)
        val t = tape.copy()
        assertTrue("begins at ${t.take(20)}", t.take(20).all { abs(it.toInt()) < 50 })
        assertTrue("ends at ${t.takeLast(20)}", t.takeLast(20).all { abs(it.toInt()) < 50 })
        assertTrue("a step of ${steps(t)}", steps(t) < 420)
        out.release()
    }

    @Test fun `new music does not begin with the rest of the old`() {
        val tape = Tape(); val tone = Tone()
        val out = AudioOutput(SilentSpeakers(listen = tape::add), tone) { 1f }
        out.start(); until("sound") { tape.copy().size > 20000 }
        tone.generation++; Thread.sleep(400)
        assertTrue("a step of ${steps(tape.copy())}", steps(tape.copy()) < 420)
        // Between the two the loudness passes through zero.
        val quiet = tape.copy().drop(9000).windowed(40, 20).any { w -> w.all { abs(it.toInt()) < 600 } }
        assertTrue("no gap", quiet)
        out.release()
    }

    @Test fun `a speaker that is pulled out is waited for`() {
        val tape = Tape(); val opened = AtomicInteger(); var there = true
        val real = SilentSpeakers(listen = tape::add); var last: Speaker? = null
        val out = AudioOutput(Speakers { ms -> opened.incrementAndGet(); if (!there) throw IllegalArgumentException("no line") else real.open(ms).also { last = it } }, Tone()) { 1f }
        out.start(); until("sound") { tape.copy().size > 10000 }
        there = false; last!!.close()
        until("noticed") { out.silent.value }
        there = true; val before = tape.copy().size
        until("back") { !out.silent.value && tape.copy().size > before + 10000 }
        out.release()
    }

    @Test fun `a computer without any speaker does not stop the program`() {
        val out = AudioOutput({ throw IllegalArgumentException("no line") }, Tone()) { 1f }
        out.start(); until("noticed") { out.silent.value }
        out.stop(); until("quiet") { !out.silent.value }
        assertEquals(0, out.latencyFrames()); out.release()
    }

    @Test fun `a speaker that takes nothing is opened again`() {
        val opened = AtomicInteger()
        val out = AudioOutput({ opened.incrementAndGet(); object : Speaker {
            @Volatile var closed = false
            override fun write(pcm: ShortArray, offset: Int, frames: Int): Int { while (!closed) Thread.sleep(5); return 0 }
            override val pending get() = 5000
            override fun close() { closed = true }
        } }, Tone()) { 1f }
        out.start(); until("opened") { opened.get() == 1 }
        out.check(AudioOutput.now() + 1000); Thread.sleep(300); assertEquals(1, opened.get())
        out.check(AudioOutput.now() + 4000); until("opened again") { opened.get() == 2 }
        out.release()
    }
}
