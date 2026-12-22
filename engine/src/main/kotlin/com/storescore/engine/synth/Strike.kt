package com.storescore.engine.synth

import com.storescore.engine.model.Rng
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Recipe of one decaying note (plucked, struck, drum), as the exact modal solution of the vibrating body:
 * a set of decaying sinusoids, plus shaped noise for hammer, pick, skin and jingle, plus optional swept and FM
 * oscillators. Amplitudes of the noise layers are RMS relative to the summed partials.
 */
internal class Strike(seed: Long) {
    val rng = Rng(seed)
    var count = 0; private set
    var hz = DoubleArray(96); private set
    var amp = DoubleArray(96); private set
    var t60 = DoubleArray(96); private set
    var phase = DoubleArray(96); private set
    val noises = ArrayList<NoiseLayer>()
    val sweeps = ArrayList<Sweep>()
    val fms = ArrayList<Fm>()
    val filters = ArrayList<Biquad>()

    var attackMs = 0.6
    var maxSec = 7.0
    /** 0 none, 1 soft saturation, 2 electromagnetic pickup (asymmetric, makes the "bark" of electric pianos). */
    var shaper = 0; var drive = 1.0; var bias = 0.0
    /** Rounds off the tallest transients of the finished sound, 0 for none. */
    var squash = 0.0
    /** Relative level of this note against the automatic levelling, linear. */
    var level = 1.0

    fun partial(f: Double, a: Double, t: Double, ph: Double = 0.0) {
        if (f > 17000 || f < 15 || abs(a) < 1e-6) return
        if (count == hz.size) { val n = count * 2; hz = hz.copyOf(n); amp = amp.copyOf(n); t60 = t60.copyOf(n); phase = phase.copyOf(n) }
        hz[count] = f; amp[count] = a; t60[count] = maxOf(0.004, t); phase[count] = ph; count++
    }

    /** A partial that swells to its peak and then decays, as in gongs and the buzzing jawari bridge. */
    fun rising(f: Double, a: Double, rise: Double, t: Double, ph: Double = 0.0) {
        val fast = 1 / (1 / t + 1 / rise)
        partial(f, a, t, ph); partial(f, -a, fast, ph)
    }

    /** [density] > 0 replaces white noise with that many random collisions per second: beads, jingles, wires. */
    fun noise(f: Double, q: Double, a: Double, t: Double, attack: Double = 0.0004, at: Double = 0.0, density: Double = 0.0, hold: Double = 0.0) {
        if (a > 1e-6) noises += NoiseLayer(minOf(f, 16000.0), q, a, t, attack, at, density, hold, rng.nextLong())
    }

    fun sweep(from: Double, to: Double, sweepSec: Double, a: Double, t: Double, at: Double = 0.0) { sweeps += Sweep(from, to, sweepSec, a, t, at) }
    fun fm(carrier: Double, ratio: Double, index: Double, indexT60: Double, a: Double, t: Double) { fms += Fm(carrier, carrier * ratio, index, indexT60, a, t) }

    class NoiseLayer(val f: Double, val q: Double, val a: Double, val t: Double, val attack: Double, val at: Double, val density: Double, val hold: Double, val seed: Long)
    class Sweep(val from: Double, val to: Double, val sweepSec: Double, val a: Double, val t: Double, val at: Double)
    class Fm(val fc: Double, val fm: Double, val index: Double, val indexT: Double, val a: Double, val t: Double)

    fun lengthSec(): Double {
        var top = 1e-9
        for (i in 0 until count) top = maxOf(top, abs(amp[i]))
        var len = 0.03
        for (i in 0 until count) len = maxOf(len, t60[i] * (66 + toDb(abs(amp[i]) / top)) / 60)
        for (n in noises) len = maxOf(len, n.at + n.attack + n.hold + n.t * maxOf(0.3, (62 + toDb(n.a)) / 60))
        for (s in sweeps) len = maxOf(len, s.at + s.t * 1.1)
        for (f in fms) len = maxOf(len, f.t * 1.1)
        return minOf(maxSec, len + 0.01)
    }
}

/** A note recording made by [Strike], computed lazily as playback reaches it, so a new sound costs almost nothing up front. */
internal class LazySample(private var strike: Strike?, private val autoLevel: Boolean) {
    val length: Int = (strike!!.lengthSec() * SR).toInt()
    /** Frames that are ready. Readers check it before touching [data]. */
    @Volatile var ready = 0; private set
    @Volatile var data = ShortArray(0); private set
    /** Multiply raw shorts with this. */
    @Volatile var scale = 0f; private set
    val bytes: Int get() = data.size * 2 + 400
    private var gen: StrikeGen? = null

    fun ensure(until: Int) { if (ready < minOf(until, length)) grow(until) }

    @Synchronized private fun grow(until: Int) {
        val goal = minOf(length, maxOf(until, 0))
        if (ready >= goal) return
        var g = gen
        if (g == null) {
            val s = strike!!
            g = StrikeGen(s, length); gen = g
            val n = minOf(length, 13312)
            val x = FloatArray(n)
            g.next(x, n)
            var peak = 1e-9f
            for (v in x) if (abs(v) > peak) peak = abs(v)
            // Twice the opening peak leaves room for sounds that swell later; 15 bits still leave the tail clean.
            scale = peak * 2f / 32767f
            val norm = if (autoLevel) level(x, n) else 1.0
            store(x, n)
            scale = (scale * norm * s.level).toFloat()
            strike = null
        }
        val x = FloatArray(4096)
        val gain = quant
        while (ready < goal) {
            val n = minOf(4096, length - ready)
            g.next(x, n)
            val d = room(ready + n)
            for (i in 0 until n) d[ready + i] = q(x[i] * gain)
            data = d; ready += n
        }
        if (ready == length) { gen = null; if (data.size > length + 4) data = data.copyOf(length + 4) }
    }

    private var quant = 1f
    private fun store(x: FloatArray, n: Int) {
        quant = 1f / scale
        val d = room(n)
        for (i in 0 until n) d[i] = q(x[i] * quant)
        data = d; ready = n
    }
    private fun q(v: Float): Short = StrictMath.rint(minOf(32767f, maxOf(-32767f, v)).toDouble()).toInt().toShort()
    private fun room(n: Int): ShortArray = if (data.size >= n + 4) data else data.copyOf(minOf(length, maxOf(n, data.size * 3 / 2)) + 4)

    /** Evens out loudness over pitch and velocity layers: half loudest 50 ms, half first 300 ms, K-weighted. */
    private fun level(src: FloatArray, n: Int): Double {
        val x = src.copyOf()
        KFilter().run(x, n)
        val w = 2205
        var total = 0.0; var best = 1e-12; var i = 0
        while (i < n) {
            var e = 0.0
            for (j in i until minOf(i + w, n)) e += (x[j] * x[j]).toDouble()
            total += e; if (e / w > best) best = e / w
            i += w
        }
        return 1.0 / sqrt(sqrt(best) * sqrt(maxOf(total / 13312, best * 0.02)))
    }
}

/** Runs a [Strike] forward in time. Partials are two-pole recursions, four at a time, and leave once inaudible. */
internal class StrikeGen(private val s: Strike, private val length: Int) {
    private var n = s.count
    private val c = DoubleArray(n + 4); private val r = DoubleArray(n + 4)
    private val y1 = DoubleArray(n + 4); private val y2 = DoubleArray(n + 4)
    private val until = IntArray(n + 4)
    private var pos = 0
    private val z = FloatArray(s.filters.size * 2 + 2)
    private val dc = Biquad.highpass(18.0)
    private var lastShape = 0.0
    private val noise = s.noises.map { NoiseRun(it) }
    private val sweeps = s.sweeps.map { SweepRun(it) }
    private val fms = s.fms.map { FmRun(it) }
    private val attack = maxOf(1, (s.attackMs * SR / 1000).toInt())
    private val fade = minOf(length / 3, 6615)

    init {
        var e = 0.0
        for (i in 0 until n) e += s.amp[i] * s.amp[i]
        val norm = if (e > 0) 1 / sqrt(e) else 1.0
        // Longest-lived first, so the active set is a shrinking prefix.
        val order = (0 until n).sortedByDescending { s.t60[it] * (80 + toDb(abs(s.amp[it]) * norm)) }
        for ((k, i) in order.withIndex()) {
            val a = s.amp[i] * norm; val w = 2 * Math.PI * s.hz[i] / SR
            val d = pw(10.0, -3.0 / (s.t60[i] * SR))
            c[k] = 2 * d * cs(w); r[k] = d * d
            y1[k] = a / d * sn(s.phase[i] - w); y2[k] = a / (d * d) * sn(s.phase[i] - 2 * w)
            until[k] = (s.t60[i] * SR * maxOf(0.05, (78 + toDb(abs(a))) / 60)).toInt()
        }
    }

    fun next(out: FloatArray, len: Int) {
        java.util.Arrays.fill(out, 0, len, 0f)
        while (n > 0 && until[n - 1] < pos) n--
        var k = 0
        while (k < n) { quad(out, len, k); k += 4 }
        if (s.shaper == 1) saturate(out, len) else if (s.shaper == 2) pickup(out, len)
        for (x in sweeps) x.add(out, len, pos)
        for (x in fms) x.add(out, len, pos)
        for (x in noise) x.add(out, len, pos)
        for ((i, f) in s.filters.withIndex()) f.run(out, 0, len, z, i * 2)
        if (s.squash > 0) {
            val k = s.squash.toFloat()
            for (i in 0 until len) { val v = out[i] * k; out[i] = out[i] / sqrt(1f + v * v) }
        }
        dc.run(out, 0, len, z, z.size - 2)
        if (pos < attack) for (i in 0 until minOf(len, attack - pos)) {
            val t = (pos + i).toFloat() / attack
            out[i] *= t * t * (3 - 2 * t)
        }
        if (pos + len > length - fade) for (i in maxOf(0, length - fade - pos) until len) {
            val t = maxOf(0f, (length - pos - i).toFloat() / fade)
            out[i] *= t * t
        }
        pos += len
    }

    private fun quad(out: FloatArray, len: Int, k: Int) {
        val c0 = c[k]; val c1 = c[k + 1]; val c2 = c[k + 2]; val c3 = c[k + 3]
        val r0 = r[k]; val r1 = r[k + 1]; val r2 = r[k + 2]; val r3 = r[k + 3]
        var a0 = y1[k]; var a1 = y1[k + 1]; var a2 = y1[k + 2]; var a3 = y1[k + 3]
        var b0 = y2[k]; var b1 = y2[k + 1]; var b2 = y2[k + 2]; var b3 = y2[k + 3]
        for (i in 0 until len) {
            val v0 = c0 * a0 - r0 * b0; b0 = a0; a0 = v0
            val v1 = c1 * a1 - r1 * b1; b1 = a1; a1 = v1
            val v2 = c2 * a2 - r2 * b2; b2 = a2; a2 = v2
            val v3 = c3 * a3 - r3 * b3; b3 = a3; a3 = v3
            out[i] += (v0 + v1 + v2 + v3).toFloat()
        }
        y1[k] = a0; y1[k + 1] = a1; y1[k + 2] = a2; y1[k + 3] = a3
        y2[k] = b0; y2[k + 1] = b1; y2[k + 2] = b2; y2[k + 3] = b3
    }

    private fun saturate(x: FloatArray, len: Int) {
        val d = s.drive.toFloat(); val b = s.bias.toFloat()
        for (i in 0 until len) {
            val v = x[i] * d + b
            x[i] = v / sqrt(1f + v * v) / d
        }
    }

    private fun pickup(x: FloatArray, len: Int) {
        val d = s.drive; val b = s.bias
        val rest = 1 / (1 + b * b)
        for (i in 0 until len) {
            val v = x[i] * d + b
            x[i] = ((1 / (1 + v * v) - rest) / d).toFloat()
        }
    }

    private class NoiseRun(val l: Strike.NoiseLayer) {
        val start = (l.at * SR).toInt(); val att = maxOf(1.0, l.attack * SR); val hold = (l.hold * SR)
        val dec = pw(10.0, -3.0 / (maxOf(0.001, l.t) * SR)); var env = 1.0
        val g = StrictMath.tan(Math.PI * l.f / SR); val k = 1 / l.q
        val a1 = 1 / (1 + g * (g + k)); val a2 = g * a1; val a3 = g * a2
        var s1 = 0.0; var s2 = 0.0
        var st = l.seed.toInt() or 1
        val p = l.density / SR
        // RMS of band-passed white (or impulsive) noise is known, so layers are specified by their level.
        val gain = l.a * k / sqrt((if (p > 0) p / 3 else 1.0 / 3) * Math.PI * minOf(l.f / l.q, 14000.0) / SR)
        val end = start + ((l.attack + l.hold + l.t * 1.3) * SR).toInt()
        fun add(out: FloatArray, len: Int, pos: Int) {
            if (pos >= end) return
            for (i in maxOf(0, start - pos) until len) {
                st = st xor (st shl 13); st = st xor (st ushr 17); st = st xor (st shl 5)
                var x = st * (1.0 / 2147483648.0)
                if (p > 0) {
                    val u = (x + 1) * 0.5
                    x = if (u < p) (u / p) * 2 - 1 else 0.0
                }
                val v3 = x - s2
                val v1 = a1 * s1 + a2 * v3; val v2 = s2 + a2 * s1 + a3 * v3
                s1 = 2 * v1 - s1; s2 = 2 * v2 - s2
                val t = (pos + i - start).toDouble()
                val e = if (t < att) t / att else { if (t > att + hold) env *= dec; env }
                out[i] += (v1 * e * gain).toFloat()
            }
        }
    }

    private class SweepRun(val l: Strike.Sweep) {
        val start = (l.at * SR).toInt(); var ph = 0.0; var f = 0.0
        val fd = pw(10.0, -1.0 / (maxOf(0.0005, l.sweepSec) * SR)); val dec = pw(10.0, -3.0 / (l.t * SR))
        var bend = l.from - l.to; var env = l.a
        fun add(out: FloatArray, len: Int, pos: Int) {
            if (pos > start + l.t * 1.4 * SR) return
            for (i in maxOf(0, start - pos) until len) {
                f = l.to + bend; bend *= fd
                out[i] += (Lut.sin(ph) * env).toFloat(); env *= dec
                ph += f / SR; if (ph >= 1) ph -= 1.0
            }
        }
    }

    private class FmRun(val l: Strike.Fm) {
        var pc = 0.0; var pm = 0.0; var env = l.a; var ix = l.index / (2 * Math.PI)
        val dec = pw(10.0, -3.0 / (l.t * SR)); val ixd = pw(10.0, -3.0 / (l.indexT * SR))
        val ic = l.fc / SR; val im = l.fm / SR
        fun add(out: FloatArray, len: Int, pos: Int) {
            if (pos > l.t * 1.4 * SR) return
            for (i in 0 until len) {
                out[i] += (Lut.sin(pc + 8 + ix * Lut.sin(pm)) * env).toFloat()
                env *= dec; ix *= ixd
                pc += ic; if (pc >= 1) pc -= 1.0
                pm += im; if (pm >= 1) pm -= 1.0
            }
        }
    }
}
