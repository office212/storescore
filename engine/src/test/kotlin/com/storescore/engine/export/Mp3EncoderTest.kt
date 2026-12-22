package com.storescore.engine.export

import com.storescore.engine.master.Mastering
import com.storescore.engine.master.Signals
import com.storescore.engine.master.toArray
import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.Rng
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.sin

class Mp3EncoderTest {
    private fun encode(a: FloatArray, rate: Int = 192, tag: Id3Tag? = null, vararg blocks: Int = intArrayOf(4096)): ByteArray {
        val out = ByteArrayOutputStream()
        val e = Mp3Encoder(StreamSink(out), rate, a.size / 2L, tag)
        var p = 0; var k = 0
        while (p < a.size / 2) { val n = minOf(blocks[k++ % blocks.size], a.size / 2 - p); e.write(a, p, n); p += n }
        e.finish()
        return out.toByteArray()
    }

    private fun snr(a: FloatArray, b: FloatArray, from: Int = 0, to: Int = a.size): Double {
        var s = 0.0; var n = 0.0
        for (i in from until to) { val d = b[i] - a[i]; s += a[i] * a[i]; n += d * d }
        return 10 * log10(s / (n + 1e-20))
    }

    private fun chord(seconds: Double): AudioSource =
        Signals.mix(Signals.tone(220.0, -12.0, seconds), Signals.mix(Signals.tone(554.0, -16.0, seconds), Signals.tone(3520.0, -28.0, seconds)))

    @Test fun `round trip is aligned, exact in length and clean`() {
        val music = Mastering(Signals.plucks(4, 12.0, 2.5, 0.4, 0.5)).toArray()
        for ((rate, tones, plucks) in listOf(Triple(128, 60.0, 18.0), Triple(192, 65.0, 24.0), Triple(320, 65.0, 28.0))) {
            for ((name, a, least) in listOf(Triple("chord", chord(4.0).toArray(), tones), Triple("music", music, plucks))) {
                val mp3 = encode(a, rate)
                val d = TestMp3Decoder(mp3)
                val b = d.decodeTrimmed()
                assertEquals(a.size, b.size)
                val q = snr(a, b, 20000, a.size - 20000)
                println("$name at $rate: SNR %.1f dB, mid/side ${d.midSideFrames}/${d.frames}, block types ${d.blockTypes.toList()}, reservoir ${d.reservoirUse}, longest part ${d.maxPart}".format(q))
                assertTrue("$name $rate: $q dB", q > least)
            }
        }
    }

    @Test fun `spectrum reaches 16 kHz at 192`() {
        val freqs = (1..16).map { it * 1000.0 + 37 }
        val a = freqs.map { Signals.tone(it, -26.0, 3.0) }.reduce { x, y -> Signals.mix(x, y) }.toArray()
        val b = TestMp3Decoder(encode(a)).decodeTrimmed()
        fun level(x: FloatArray, f: Double): Double {
            var c = 0.0; var s = 0.0
            for (i in 0 until 44100) { val w = 0.5 - 0.5 * cos(2 * PI * i / 44100); val v = x[2 * (30000 + i)] * w; c += v * cos(2 * PI * f * i / 44100); s += v * sin(2 * PI * f * i / 44100) }
            return 20 * log10(hypot(c, s))
        }
        for (f in freqs) assertEquals("$f Hz", level(a, f), level(b, f), 0.3)
    }

    @Test fun `attacks do not smear backwards`() {
        val r = Rng(1); val at = 60000
        for (shift in 0 until 1152 step 131) {
            val a = FloatArray(2 * 88200) { val f = it / 2 - at - shift; if (f < 0) 0f else ((r.nextFloat() - 0.5f) * Math.exp(-f / 3000.0)).toFloat() }
            val d = TestMp3Decoder(encode(a, 128)); val b = d.decodeTrimmed()
            assertTrue(d.blockTypes[2] > 0)
            fun rms(from: Int, to: Int): Double { var s = 0.0; for (i in 2 * from until 2 * to) s += b[i] * b[i]; return 10 * log10(s / (2 * (to - from)) + 1e-20) }
            val start = at + shift
            val burst = rms(start, start + 400)
            // More than 6 ms before the attack nothing may be heard; ears cover the rest.
            val before = rms(start - 1500, start - 265)
            assertTrue("shift $shift: pre-echo ${before - burst} dB", before < burst - 45)
        }
    }

    @Test fun `survives extremes at every bit rate`() {
        val r = Rng(3)
        val noise = FloatArray(88200 * 2) { r.nextFloat() * 2 - 1 }
        val square = FloatArray(88200 * 2) { if (it / 2 / 50 % 2 == 0) 1f else -1f }
        val mixed = FloatArray(88200 * 2) { if (it / 30000 % 2 == 0) 0f else (r.nextFloat() * 2 - 1) }
        val left = FloatArray(88200 * 2) { if (it % 2 == 0) (0.8 * sin(it * 0.05)).toFloat() else 0f }
        for (rate in listOf(128, 160, 192, 224, 256, 320)) for (a in listOf(noise, square, mixed, left, FloatArray(88200))) {
            assertEquals(a.size, TestMp3Decoder(encode(a, rate)).decodeTrimmed().size)
        }
        val b = TestMp3Decoder(encode(left, 192)).decodeTrimmed()
        var leak = 0f; for (i in 20001 until b.size - 20000 step 2) leak = maxOf(leak, Math.abs(b[i]))
        assertTrue("left leaks into right: $leak", leak < 0.002f)
    }

    @Test fun `every length comes back exactly`() {
        for (n in listOf(0, 1, 94, 95, 96, 575, 1152, 1247, 1248, 5000)) {
            val a = chord(1.0).toArray().copyOf(2 * n)
            assertEquals(n, TestMp3Decoder(encode(a)).decodeTrimmed().size / 2)
        }
    }

    @Test fun `deterministic and independent of block size`() {
        val a = Mastering(Signals.band(5, 5.0) { -14.0 }).toArray()
        assertArrayEquals(encode(a), encode(a, 192, null, 1, 7000, 333))
    }

    @Test fun `patched header equals announced header`() {
        val a = chord(2.0).toArray()
        val f = File.createTempFile("storescore", ".mp3")
        try {
            java.io.RandomAccessFile(f, "rw").use { val e = Mp3Encoder(FileSink(it), 192); e.write(a, 0, a.size / 2); e.finish() }
            val x = f.readBytes(); val y = encode(a)
            // Only the checksums of the music and of the header itself may differ.
            for (i in x.indices) if (i !in 188..191) assertEquals("byte $i", x[i], y[i])
            assertEquals(a.size, TestMp3Decoder(x).decodeTrimmed().size)
        } finally { f.delete() }
    }

    @Test fun `tag carries Hebrew`() {
        val tag = Id3Tag("בית קפה בבוקר", comment = "Seed 42. Free for commercial use in your business.")
        val b = encode(chord(0.5).toArray(), 192, tag)
        assertEquals("ID3", String(b, 0, 3)); assertEquals(3, b[3].toInt())
        val text = String(b, 0, 600, Charsets.ISO_8859_1)
        val at = text.indexOf("TIT2")
        val size = b[at + 7].toInt()
        assertEquals(1, b[at + 10].toInt())
        assertEquals("בית קפה בבוקר", String(b, at + 11, size - 1, Charsets.UTF_16))
        assertTrue(text.indexOf("TPE1") > 0 && text.indexOf("COMM") > 0)
        assertEquals(22050, TestMp3Decoder(b).decodeTrimmed().size / 2)
    }

    /** Second opinion from a decoder we did not write. Skipped where ffmpeg is not installed. */
    @Test fun `ffmpeg agrees`() {
        assumeTrue(runCatching { ProcessBuilder("ffmpeg", "-version").redirectErrorStream(true).start().let { it.inputStream.readBytes(); it.waitFor() } == 0 }.getOrDefault(false))
        val a = Mastering(Signals.band(5, 8.0) { -14.0 }).toArray()
        val mp3 = File.createTempFile("storescore", ".mp3"); val pcm = File.createTempFile("storescore", ".f32"); val log = File.createTempFile("storescore", ".log")
        try {
            for (rate in listOf(128, 192, 320)) {
                mp3.writeBytes(encode(a, rate, Id3Tag("שלום")))
                val code = ProcessBuilder("ffmpeg", "-v", "warning", "-y", "-i", mp3.path, "-f", "f32le", pcm.path).redirectErrorStream(true).redirectOutput(log).start().waitFor()
                assertEquals(0, code)
                assertEquals("decoder complaints", "", log.readText().lines().filterNot { it.startsWith("Picked up") }.joinToString("").trim())
                val fb = java.nio.ByteBuffer.wrap(pcm.readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                val b = FloatArray(fb.remaining()); fb.get(b)
                assertEquals(a.size, b.size)
                val own = TestMp3Decoder(mp3.readBytes()).decodeTrimmed()
                assertTrue("test decoder and ffmpeg differ", snr(own, b) > 85)
            }
        } finally { mp3.delete(); pcm.delete(); log.delete() }
    }

    @Test fun `faster than 40 times real time`() {
        val a = Mastering(Signals.band(2, 60.0) { -14.0 }).toArray()
        var best = 0.0
        repeat(5) {
            val t = System.nanoTime()
            val e = Mp3Encoder(StreamSink(OutputStream.nullOutputStream()), 192, a.size / 2L); e.write(a, 0, a.size / 2); e.finish()
            best = maxOf(best, 60 / ((System.nanoTime() - t) / 1e9))
        }
        println("mp3 speed x%.0f".format(best))
        assertTrue("x$best", best > 40)
    }
}
