package com.storescore.engine.master

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 4x oversampled peak detection. The half-sample phase is symmetric and the two quarter phases mirror each other,
 * so all three interpolated points cost 3 x TAPS multiplications.
 */
internal object Oversampler {
    const val TAPS = 12
    /** Frames needed before and after a sample to interpolate the interval that follows it. */
    const val BEFORE = TAPS - 1
    const val AFTER = TAPS

    private const val BETA = 5.0
    private val half = FloatArray(TAPS)
    private val quarterSum = FloatArray(TAPS)
    private val quarterDiff = FloatArray(TAPS)

    init {
        // Kaiser windowed sinc, [TAPS] taps to each side.
        val q = DoubleArray(2 * TAPS)
        var qs = 0.0
        for (k in 0 until 2 * TAPS) { q[k] = tap(k - BEFORE - 0.25); qs += q[k] }
        var hs = 0.0
        for (k in 0 until TAPS) hs += 2 * tap(k + 0.5)
        for (k in 0 until TAPS) {
            half[k] = (tap(k + 0.5) / hs).toFloat()
            // Mirror pair: frame n-k and frame n+1+k.
            val near = q[BEFORE - k] / qs; val far = q[TAPS + k] / qs
            quarterSum[k] = ((near + far) / 2).toFloat()
            quarterDiff[k] = ((near - far) / 2).toFloat()
        }
    }

    private fun tap(t: Double): Double {
        val r = t / TAPS
        if (abs(r) >= 1.0) return 0.0
        return sin(PI * t) / (PI * t) * bessel(BETA * sqrt(1 - r * r)) / bessel(BETA)
    }

    private fun bessel(x: Double): Double {
        var sum = 1.0; var term = 1.0
        for (k in 1..25) { term *= (x / (2 * k)) * (x / (2 * k)); sum += term }
        return sum
    }

    /** Largest absolute value of one channel at, or in the interval right after, each of [frames] frames starting at [start]. */
    fun peak(buf: FloatArray, start: Int, frames: Int, channel: Int): Float {
        val h = half; val s = quarterSum; val d = quarterDiff
        var m = 0f
        var i = 2 * start + channel
        val end = i + 2 * frames
        while (i < end) {
            val v = abs(buf[i])
            if (v > m) m = v
            var ah = 0f; var asum = 0f; var ad = 0f
            var lo = i; var hi = i + 2
            var k = 0
            while (k < TAPS) {
                val x = buf[lo]; val y = buf[hi]
                val p = x + y
                ah += h[k] * p
                asum += s[k] * p
                ad += d[k] * (x - y)
                lo -= 2; hi += 2; k++
            }
            val a = abs(ah); val b = abs(asum) + abs(ad)
            if (a > m) m = a
            if (b > m) m = b
            i += 2
        }
        return m
    }

    /** Upper bound of the interpolation gain, used to skip work that cannot matter. */
    const val MAX_GAIN = 2.8f
}

/** True peak of an interleaved stereo stream under 4x oversampling. */
class TruePeakMeter {
    private val block = 512
    private val pad = Oversampler.BEFORE + Oversampler.AFTER
    private val buf = FloatArray(2 * (pad + block))
    private var filled = pad
    private var peak = 0f

    fun process(src: FloatArray, offset: Int, frames: Int) {
        var o = offset; var left = frames
        while (left > 0) {
            val n = minOf(left, pad + block - filled)
            System.arraycopy(src, 2 * o, buf, 2 * filled, 2 * n)
            o += n; left -= n; filled += n
            if (filled == pad + block) scan(block)
        }
    }

    private fun scan(frames: Int) {
        var m = 0f
        for (i in 0 until 2 * (pad + frames)) { val v = abs(buf[i]); if (v > m) m = v }
        if (m > peak) peak = m
        if (m * Oversampler.MAX_GAIN > peak) {
            peak = maxOf(peak, Oversampler.peak(buf, Oversampler.BEFORE, frames, 0), Oversampler.peak(buf, Oversampler.BEFORE, frames, 1))
        }
        System.arraycopy(buf, 2 * frames, buf, 0, 2 * pad)
        filled = pad
    }

    /** Linear true peak so far, including the samples still waiting for their right-hand neighbours. */
    val truePeak: Float get() {
        if (filled == pad) return peak
        val keep = buf.copyOf(); val f = filled; val p = peak
        // Zero padding: what a converter plays if the stream stops here.
        buf.fill(0f, 2 * f, buf.size)
        scan(f - pad + Oversampler.BEFORE.coerceAtMost(block - (f - pad)))
        val result = peak
        keep.copyInto(buf); filled = f; peak = p
        return result
    }
    val dbtp: Double get() = truePeak.let { if (it <= 0f) Double.NEGATIVE_INFINITY else 20.0 * log10(it.toDouble()) }

    fun reset() { buf.fill(0f); filled = pad; peak = 0f }
}
