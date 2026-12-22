package com.storescore.engine.synth

import com.storescore.engine.model.Rng
import kotlin.math.sqrt

/** Spectrum of a sustained tone as a function of pitch and playing dynamics. Slopes are dB per octave. */
internal class Spec(
    /** Levels of the first harmonics, relative; the rest continues from the last one. Null is a plain sawtooth-like series. */
    val h: DoubleArray? = null,
    val soft: Double = 9.0, val loud: Double = 5.0,
    val cutSoft: Double = 20000.0, val cutLoud: Double = 20000.0, val poles: Double = 2.0,
    /** Resonant bump at the cutoff, dB. */
    val res: Double = 0.0,
    /** Level of even harmonics (closed cylindrical bore, square wave) which recovers above [oddUntil]. */
    val even: Double = 1.0, val oddUntil: Double = 9.0,
    val pulse: Double = 0.0,
    val formants: Peaks = Body.none,
    val maxHz: Double = 15500.0,
    /** Slope beyond the harmonics given in [h]. A full list describes the whole tone, so little should follow it. */
    val tail: Double = if (h != null) 12.0 else 0.0,
) {
    fun amp(n: Int, f: Double, b: Double): Double {
        val fn = f * n
        if (fn > maxHz) return 0.0
        val tilt = soft + (loud - soft) * b
        val octs = StrictMath.log(n.toDouble()) / LN2
        var a = if (h != null && n <= h.size) h[n - 1] * db(-(tilt - (soft + loud) / 2) * octs)
        else if (h != null) h[h.size - 1] * db(-maxOf(tilt, tail) * (octs - StrictMath.log(h.size.toDouble()) / LN2)) * db(-(tilt - (soft + loud) / 2) * StrictMath.log(h.size.toDouble()) / LN2)
        else db(-tilt * octs)
        if (n % 2 == 0 && even < 1.0) { val r = minOf(1.0, (n / oddUntil) * (n / oddUntil)); a *= even + (1 - even) * r }
        if (pulse > 0) a *= maxOf(0.02, kotlin.math.abs(sn(Math.PI * n * pulse)))
        val cut = cutSoft * pw(cutLoud / cutSoft, b)
        if (cut < 19000) {
            val x = fn / cut
            a /= pw(1 + pw(x, 2 * poles), 0.5)
            if (res > 0) { val d = (x - 1) / 0.18; a *= 1 + (db(res) - 1) / (1 + d * d) }
        }
        return a * formants.gain(fn)
    }
    private companion object { val LN2 = StrictMath.log(2.0) }
}

/**
 * Band-limited loops of one pitch zone at several brightness steps, all in phase so they can be crossfaded.
 * Neighbouring steps are interleaved in one array, because playback always reads both.
 */
internal class TableSet(@JvmField val pairs: Array<FloatArray>, @JvmField val shift: Int) {
    val bytes: Int get() = pairs.size * pairs[0].size * 4
}

internal object TableBuilder {
    private const val STEPS = 4
    const val PAD_BITS = 16
    private const val BIN = SR / (1 shl PAD_BITS)
    /** Phase step per Hz; known without building the table, so time can be skipped cheaply. */
    fun padIncPerHz(hzWanted: Double): Double = (1L shl (32 - PAD_BITS)) / (Math.rint(hzWanted / BIN) * BIN)

    fun cycle(spec: Spec, hz: Double, seed: Long): TableSet {
        val n = 2048
        val top = minOf(n / 2 - 1, (19000 / (hz * 1.1)).toInt())
        val rng = Rng(seed)
        val ph = DoubleArray(top + 1) { rng.nextDouble() * 2 * Math.PI }
        val out = ArrayList<FloatArray>()
        for (pair in 0 until STEPS / 2) {
            val re = FloatArray(n); val im = FloatArray(n)
            val g0 = gain(spec, hz, pair * 2.0 / (STEPS - 1), top); val g1 = gain(spec, hz, (pair * 2.0 + 1) / (STEPS - 1), top)
            for (k in 1..top) put(re, im, k, n, spec.amp(k, hz, pair * 2.0 / (STEPS - 1)) * g0, spec.amp(k, hz, (pair * 2.0 + 1) / (STEPS - 1)) * g1, cs(ph[k]), sn(ph[k]))
            Fft.of(n).run(re, im)
            out += re; out += im
        }
        return TableSet(Array(STEPS - 1) { weave(out[it], out[it + 1]) }, 21)
    }

    /** Long loop where every harmonic is a narrow random band: the shimmer of many players or voices at once. */
    fun pad(spec: Spec, hzWanted: Double, bandCents: Double, seed: Long): TableSet {
        val n = 1 shl PAD_BITS
        val bin = BIN
        // Whole cycles per loop put every harmonic exactly on a bin.
        val hz = Math.rint(hzWanted / bin) * bin
        val re = FloatArray(n); val im = FloatArray(n)
        val rng = Rng(seed)
        val top = (17000 / hz).toInt().coerceIn(1, 160)
        val g0 = gain(spec, hz, 0.0, top); val g1 = gain(spec, hz, 1.0, top)
        for (k in 1..top) {
            val a0 = spec.amp(k, hz, 0.0) * g0; val a1 = spec.amp(k, hz, 1.0) * g1
            val centre = Math.rint(hz * k / bin)
            val bw = maxOf(1.1, (cents(bandCents) - 1) * hz * pw(k.toDouble(), 0.85) / bin)
            val span = (bw * 2.4).toInt() + 1
            var e = 0.0
            val from = maxOf(1, centre.toInt() - span); val to = minOf(n / 2 - 1, centre.toInt() + span)
            for (i in from..to) { val d = (i - centre) / bw; e += ex(-2 * d * d) }
            if (e <= 0) continue
            // Half steady line, half random band: movement without drop-outs.
            val norm = 0.72 / sqrt(e)
            val c = centre.toInt(); val cp = rng.nextDouble() * 2 * Math.PI
            put(re, im, c, n, a0 * 0.7, a1 * 0.7, cs(cp), sn(cp))
            for (i in from..to) {
                val d = (i - centre) / bw; val g = ex(-d * d) * norm
                val p = rng.nextDouble() * 2 * Math.PI
                put(re, im, i, n, a0 * g, a1 * g, cs(p), sn(p))
            }
        }
        Fft.of(n).run(re, im)
        return TableSet(arrayOf(weave(re, im)), 32 - PAD_BITS)
    }
    // Two real signals with one FFT: A in the real part, B in the imaginary part.
    private fun put(re: FloatArray, im: FloatArray, k: Int, n: Int, a: Double, b: Double, c: Double, s: Double) {
        val m = n - k
        re[k] += ((a * c - b * s) * 0.5).toFloat(); im[k] += ((a * s + b * c) * 0.5).toFloat()
        re[m] += ((a * c + b * s) * 0.5).toFloat(); im[m] += ((-a * s + b * c) * 0.5).toFloat()
    }
    /** Interleaves two loops and repeats their first frame at the end, for interpolation. */
    private fun weave(a: FloatArray, b: FloatArray): FloatArray {
        val y = FloatArray(a.size * 2 + 2)
        for (i in a.indices) { y[i * 2] = a[i]; y[i * 2 + 1] = b[i] }
        y[a.size * 2] = a[0]; y[a.size * 2 + 1] = b[0]
        return y
    }
    /** Every table gets the same K-weighted loudness; loudness itself is the voice's business. */
    private fun gain(spec: Spec, hz: Double, b: Double, top: Int): Double {
        var e = 0.0
        for (k in 1..top) { val a = spec.amp(k, hz, b) * kWeight(hz * k); e += a * a / 2 }
        return if (e > 0) 1 / sqrt(e) else 0.0
    }
}
