package com.storescore.engine.master

import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.Rng
import com.storescore.engine.model.SAMPLE_RATE
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin

/** A source of fixed length that fills whole blocks; [fill] receives the absolute frame. */
open class TestSource(val total: Long, private var pos: Long = 0, private val fill: (FloatArray, Int, Int, Long) -> Unit) : AudioSource {
    override fun render(out: FloatArray, offset: Int, frames: Int): Int {
        val n = minOf(frames.toLong(), total - pos).toInt()
        if (n > 0) fill(out, offset, n, pos)
        pos += n
        return n
    }
}

fun sec(s: Double): Long = (s * SAMPLE_RATE).toLong()

object Signals {
    fun tone(freq: Double, db: Double, seconds: Double): AudioSource {
        val a = 10.0.pow(db / 20)
        return TestSource(sec(seconds)) { o, off, n, p ->
            for (i in 0 until n) { val v = (a * sin(2 * PI * freq * (p + i) / SAMPLE_RATE)).toFloat(); o[2 * (off + i)] = v; o[2 * (off + i) + 1] = v }
        }
    }

    /** Pink-ish stereo noise with a gain envelope in dB. */
    fun noise(seed: Long, seconds: Double, start: Long = 0, db: (Double) -> Double): AudioSource {
        val r = Rng(seed)
        var a = 0f; var b = 0f; var c = 0f; var d = 0f
        return TestSource(sec(seconds), start) { o, off, n, p ->
            var i = 0
            while (i < n) {
                val g = 10.0.pow(db((p + i).toDouble() / SAMPLE_RATE) / 20).toFloat()
                val e = minOf(n, i + 64)
                while (i < e) {
                    val x = r.nextFloat() - 0.5f; val y = r.nextFloat() - 0.5f
                    a += 0.05f * (x - a); b += 0.05f * (y - b); c += 0.4f * (x - c); d += 0.4f * (y - d)
                    o[2 * (off + i)] = g * (a * 2 + c * 0.5f); o[2 * (off + i) + 1] = g * (b * 2 + d * 0.5f)
                    i++
                }
            }
        }
    }

    /** Decaying plucks with a hard attack. Rate in notes per second; the slower, the higher the crest factor. */
    fun plucks(seed: Long, seconds: Double, rate: Double, decay: Double, click: Double = 0.0, db: (Double) -> Double = { -10.0 }): AudioSource {
        val voices = 12
        val re = DoubleArray(voices); val im = DoubleArray(voices); val cr = DoubleArray(voices); val ci = DoubleArray(voices); val pan = FloatArray(voices)
        val rng = Rng(seed)
        var next = 0L; var v = 0; var hit = 0.0
        val notes = intArrayOf(45, 52, 57, 60, 64, 67, 69, 72, 76, 79)
        val total = sec(seconds)
        return TestSource(total) { o, off, n, p ->
            for (i in 0 until n) {
                val f = p + i
                if (f >= next && f < total - sec(3.0)) {
                    val hz = 440 * 2.0.pow((rng.pick(notes.toList()) - 69) / 12.0)
                    val k = exp(-1.0 / (decay * SAMPLE_RATE))
                    cr[v] = k * kotlin.math.cos(2 * PI * hz / SAMPLE_RATE); ci[v] = k * sin(2 * PI * hz / SAMPLE_RATE)
                    re[v] = 0.0; im[v] = 10.0.pow(db(f.toDouble() / SAMPLE_RATE) / 20) * rng.range(0.5f, 1f)
                    hit = click * im[v]
                    pan[v] = rng.range(0.3f, 0.7f)
                    v = (v + 1) % voices
                    next = f + (SAMPLE_RATE / rate * rng.range(0.6f, 1.4f)).toLong()
                }
                val h = hit * (rng.nextFloat() - 0.5f) * 2; hit *= 0.995
                var l = h; var r = h
                for (k in 0 until voices) {
                    val a = re[k] * cr[k] - im[k] * ci[k]; val b = re[k] * ci[k] + im[k] * cr[k]
                    re[k] = a; im[k] = b
                    val s = a + 0.4 * (2 * a * b) // a second partial
                    l += s * (1 - pan[k]); r += s * pan[k]
                }
                o[2 * (off + i)] = l.toFloat(); o[2 * (off + i) + 1] = r.toFloat()
            }
        }
    }

    fun mix(a: AudioSource, b: AudioSource, gainB: Float = 1f): AudioSource {
        val t = FloatArray(16384)
        return object : AudioSource {
            override fun render(out: FloatArray, offset: Int, frames: Int): Int {
                val want = minOf(frames, t.size / 2)
                val n = a.render(out, offset, want)
                val m = b.render(t, 0, n)
                for (i in 0 until 2 * m) out[2 * offset + i] += gainB * t[i]
                return n
            }
        }
    }

    /** Steady bed plus drum-like bursts, crest about 15 dB. */
    fun band(seed: Long, seconds: Double, db: (Double) -> Double): AudioSource =
        mix(noise(seed, seconds) { t -> db(t) - 6 - 40 * ((t * 2) % 1.0) * 0.3 }, plucks(seed + 1, seconds, 5.0, 0.35, db = { t -> db(t) }), 1f)
}

/** Drains a source with the given block sizes. */
fun AudioSource.readAll(vararg blocks: Int = intArrayOf(4096), sink: (FloatArray, Int) -> Unit) {
    val buf = FloatArray(2 * blocks.max())
    var i = 0
    while (true) {
        val want = blocks[i++ % blocks.size]
        val n = render(buf, 0, want)
        if (n > 0) sink(buf, n)
        if (n < want) return
    }
}

fun AudioSource.toArray(vararg blocks: Int = intArrayOf(4096)): FloatArray {
    var a = FloatArray(1 shl 20); var n = 0
    readAll(*blocks) { b, f ->
        while (n + 2 * f > a.size) a = a.copyOf(a.size * 2)
        System.arraycopy(b, 0, a, n, 2 * f); n += 2 * f
    }
    return a.copyOf(n)
}

fun FloatArray.asSource(): AudioSource = TestSource(size / 2L) { o, off, n, p -> System.arraycopy(this, (2 * p).toInt(), o, 2 * off, 2 * n) }

class Measured(val integrated: Double, val dbtp: Double, val shortTerm: List<Double>, val frames: Long) {
    override fun toString() = "I=%.2f TP=%.2f ST min %.1f max %.1f".format(integrated, dbtp, shortTerm.minOrNull() ?: 0.0, shortTerm.maxOrNull() ?: 0.0)
}

/** Short-term loudness is sampled once per second from second 3 on. */
fun measure(src: AudioSource, block: Int = 4410): Measured {
    val l = LoudnessMeter(); val t = TruePeakMeter(); val st = ArrayList<Double>(); var f = 0L; var hops = 0
    src.readAll(block) { b, n ->
        l.process(b, 0, n); t.process(b, 0, n); f += n; hops++
        if (hops >= 30 && hops % 10 == 0) st += l.shortTerm
    }
    return Measured(l.integrated, t.dbtp, st, f)
}

fun rmsDb(a: FloatArray): Double { var s = 0.0; for (v in a) s += v * v; return 10 * log10(s / a.size + 1e-30) }
