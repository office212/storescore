package com.storescore.engine.proof

import com.storescore.engine.model.SAMPLE_RATE
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A rough model of what a listener notices between two excerpts: how the sound is coloured, how it moves, which pitch
 * classes (in quarter tones) it uses and how the rhythm pulses. Works on audio only and knows nothing about the recipe.
 */
class EarPrint(private val f: FloatArray, val level: Double) {
    /** Euclidean; gives up early once above [limit]. */
    fun distance(o: EarPrint, limit: Float = Float.MAX_VALUE): Float {
        var s = 0f; val max = if (limit == Float.MAX_VALUE) limit else limit * limit
        for (i in f.indices) { val d = f[i] - o.f[i]; s += d * d; if (i and 15 == 15 && s > max) return Float.MAX_VALUE }
        return sqrt(s)
    }

    companion object {
        /** Calibrated by [EarPrintHeavyTest]: trivial changes (level, slight tone control, time shift) score up to 1.2. */
        const val AUDIBLE = 1.5f
        private const val N = 2048
        private const val HOP = 512
        private const val BANDS = 24

        fun of(pcm: FloatArray): EarPrint {
            val mono = FloatArray(pcm.size / 2) { (pcm[2 * it] + pcm[2 * it + 1]) * 0.5f }
            val frames = (mono.size - N) / HOP
            val window = FloatArray(N) { (0.5 - 0.5 * cos(2 * PI * it / N)).toFloat() }
            val bandOf = IntArray(N / 2) { val hz = it * SAMPLE_RATE.toDouble() / N; if (hz < 40) -1 else ((ln(hz / 40) / ln(16000.0 / 40)) * BANDS).toInt().let { b -> if (b >= BANDS) -1 else b } }
            val pcOf = IntArray(N / 2) { val hz = it * SAMPLE_RATE.toDouble() / N; if (hz < 180 || hz > 2500) -1 else (((ln(hz / 440) / ln(2.0)) * 24 + 2400).toInt() % 24) }
            val mean = DoubleArray(BANDS); val sq = DoubleArray(BANDS); val chroma = DoubleArray(24)
            val flux = FloatArray(frames); val db = FloatArray(BANDS); val prev = FloatArray(BANDS); val e = DoubleArray(BANDS)
            val re = FloatArray(N); val im = FloatArray(N); var total = 0.0
            for (t in 0 until frames) {
                for (i in 0 until N) { re[i] = mono[t * HOP + i] * window[i]; im[i] = 0f }
                fft(re, im)
                e.fill(0.0)
                for (k in 1 until N / 2) {
                    val p = (re[k] * re[k] + im[k] * im[k]).toDouble()
                    if (bandOf[k] >= 0) e[bandOf[k]] += p
                    if (pcOf[k] >= 0) chroma[pcOf[k]] += p
                }
                var rise = 0f
                for (b in 0 until BANDS) {
                    total += e[b]
                    db[b] = (10 * log10(e[b] + 1e-3)).toFloat()
                    mean[b] += db[b].toDouble(); sq[b] += (db[b] * db[b]).toDouble()
                    if (t > 0) rise += max(0f, db[b] - prev[b])
                    prev[b] = db[b]
                }
                flux[t] = if (t == 0) 0f else rise / BANDS
            }
            val out = ArrayList<Float>()
            val all = mean.sum() / frames / BANDS
            // Colour: 6 dB in one band counts as 1. Movement likewise.
            for (b in 0 until BANDS) out += ((mean[b] / frames - all) / 6).toFloat()
            for (b in 0 until BANDS) out += (sqrt(max(0.0, sq[b] / frames - (mean[b] / frames).let { it * it })) / 4).toFloat()
            val cmax = chroma.max().coerceAtLeast(1e-9)
            for (c in chroma) out += (max(-20.0, 10 * log10(c / cmax + 1e-9)) / 8).toFloat()
            // Pulse: autocorrelation of onsets for lags of 0.12 to 2 s, in 40 log steps.
            val fm = flux.average().toFloat(); var v0 = 1e-6f
            for (x in flux) v0 += (x - fm) * (x - fm)
            val rate = SAMPLE_RATE.toDouble() / HOP
            for (i in 0 until 40) {
                val lag = (0.12 * Math.pow(2.0 / 0.12, i / 39.0) * rate).toInt()
                var s = 0f; for (t in lag until frames) s += (flux[t] - fm) * (flux[t - lag] - fm)
                out += s / v0 * 2.5f
            }
            out += fm * 1.5f
            return EarPrint(out.toFloatArray(), 10 * log10(total / frames / N / N * 4 + 1e-12))
        }

        private val COS = FloatArray(N / 2) { cos(2 * PI * it / N).toFloat() }
        private val SIN = FloatArray(N / 2) { -sin(2 * PI * it / N).toFloat() }
        private fun fft(re: FloatArray, im: FloatArray) {
            var j = 0
            for (i in 1 until N) { var bit = N shr 1; while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }; j = j xor bit
                if (i < j) { val a = re[i]; re[i] = re[j]; re[j] = a; val b = im[i]; im[i] = im[j]; im[j] = b } }
            var len = 2
            while (len <= N) {
                val h = len / 2; val step = N / len
                var i = 0
                while (i < N) {
                    for (k in 0 until h) {
                        val c = COS[k * step]; val s = SIN[k * step]
                        val a = i + k; val b = a + h
                        val x = re[b] * c - im[b] * s; val y = re[b] * s + im[b] * c
                        re[b] = re[a] - x; im[b] = im[a] - y; re[a] += x; im[a] += y
                    }
                    i += len
                }
                len = len shl 1
            }
        }
    }
}
