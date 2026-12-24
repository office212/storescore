package com.storescore.engine.master

import com.storescore.engine.model.SAMPLE_RATE
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin

/**
 * A few slow frequency band levels (0..1) for a calm picture of the sound. Time constants are at least 400 ms by design:
 * the picture breathes with the music and never flashes to the beat.
 */
class SpectrumTap(private val bands: Int = 7, attackMs: Double = 450.0, releaseMs: Double = 900.0) {
    private val attack = attackMs.coerceAtLeast(400.0)
    private val release = releaseMs.coerceAtLeast(400.0)
    private val pcm = ShortArray(2 * N)
    private val re = FloatArray(N)
    private val im = FloatArray(N)
    private val window = FloatArray(N) { (0.5 - 0.5 * cos(2 * PI * (it + 0.5) / N)).toFloat() }
    private val twRe = FloatArray(N / 2) { cos(2 * PI * it / N).toFloat() }
    private val twIm = FloatArray(N / 2) { -sin(2 * PI * it / N).toFloat() }
    private val edges = IntArray(bands + 1) { (60.0 * (14000.0 / 60.0).pow(it.toDouble() / bands) * N / SAMPLE_RATE).toInt().coerceAtLeast(it + 1) }

    /** Current levels, low band first. Written by [update]; read them on the same thread. */
    val levels = FloatArray(bands)

    /** Call about 20 times a second with the time since the last call. While paused or not buffered the levels sink to zero. */
    fun update(buffer: RenderAhead, elapsedMs: Double, latencyFrames: Long = 0) {
        val ok = !buffer.isPaused && buffer.peek(buffer.playheadFrame - latencyFrames - N, pcm, N)
        if (ok) update(pcm, elapsedMs) else follow(null, elapsedMs)
    }

    fun update(pcm: ShortArray, elapsedMs: Double) {
        for (i in 0 until N) { re[i] = (pcm[2 * i] + pcm[2 * i + 1]) * (1f / 65536f) * window[i]; im[i] = 0f }
        fft()
        follow(re, elapsedMs)
    }

    private fun follow(spectrum: FloatArray?, ms: Double) {
        val up = (1 - exp(-ms / attack)).toFloat()
        val down = (1 - exp(-ms / release)).toFloat()
        for (b in 0 until bands) {
            var target = 0f
            if (spectrum != null) {
                var p = 0.0
                for (k in edges[b] until maxOf(edges[b + 1], edges[b] + 1)) p += re[k] * re[k] + im[k] * im[k]
                // 45 dB of range; 4.5 dB per band of tilt because music falls off towards the treble.
                val db = 10 * log10(p * 16 / (N.toDouble() * N) + 1e-12) + 3.0 * b * 7 / bands
                target = ((db + 57) / 45).toFloat().coerceIn(0f, 1f)
            }
            levels[b] += (target - levels[b]) * (if (target > levels[b]) up else down)
        }
    }

    private fun fft() {
        var j = 0
        for (i in 1 until N) {
            var bit = N shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j or bit
            if (i < j) { val t = re[i]; re[i] = re[j]; re[j] = t }
        }
        var len = 2
        while (len <= N) {
            val half = len / 2; val step = N / len
            for (s in 0 until N step len) for (k in 0 until half) {
                val wr = twRe[k * step]; val wi = twIm[k * step]
                val a = s + k; val b = a + half
                val x = re[b] * wr - im[b] * wi; val y = re[b] * wi + im[b] * wr
                re[b] = re[a] - x; im[b] = im[a] - y
                re[a] += x; im[a] += y
            }
            len *= 2
        }
    }

    companion object {
        /** How many frames one look at the sound takes. */
        const val FRAMES = 1024
        private const val N = FRAMES
    }
}
