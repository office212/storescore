package com.storescore.engine.synth

import com.storescore.engine.model.Rng
import com.storescore.engine.model.SAMPLE_RATE
import kotlin.math.abs
import kotlin.math.sqrt

internal const val SR = SAMPLE_RATE.toDouble()

// StrictMath is bit-identical on every JVM and on ART; Math.sin and friends are not. These run when a sound is
// prepared, never per sample.
internal fun sn(x: Double) = StrictMath.sin(x)
internal fun cs(x: Double) = StrictMath.cos(x)
internal fun ex(x: Double) = StrictMath.exp(x)
internal fun pw(x: Double, y: Double) = StrictMath.pow(x, y)
internal fun db(d: Double) = StrictMath.pow(10.0, d / 20.0)
internal fun toDb(x: Double) = 20.0 * StrictMath.log10(if (x < 1e-12) 1e-12 else x)
internal fun midiHz(p: Double) = 440.0 * StrictMath.pow(2.0, (p - 69.0) / 12.0)
internal fun cents(c: Double) = StrictMath.pow(2.0, c / 1200.0)

/** Lookup tables for the control-rate code (once per 64 frames and voice). */
internal object Lut {
    private const val E = 4096
    private val exp = DoubleArray(E + 1) { StrictMath.pow(2.0, it.toDouble() / E) }
    private val oct = DoubleArray(129) { StrictMath.pow(2.0, (it - 64).toDouble()) }
    private val sine = FloatArray(4097) { StrictMath.sin(2 * Math.PI * it / 4096).toFloat() }

    const val NOISE = 65536
    /** White noise, uniform -1..1. Indexed by a hash, it is a random source with random access. */
    val noise = Rng(0x5E5E).let { r -> FloatArray(NOISE + 1) { r.nextFloat() * 2f - 1f } }

    fun exp2(x: Double): Double {
        val whole = StrictMath.floor(x)
        val t = (x - whole) * E
        val i = t.toInt()
        val o = whole.toInt() + 64
        return (exp[i] + (exp[i + 1] - exp[i]) * (t - i)) * oct[if (o < 0) 0 else if (o > 128) 128 else o]
    }

    /** Sine of a phase given in turns, x >= 0. */
    fun sin(turns: Double): Float {
        val t = (turns - turns.toLong()) * 4096
        val i = t.toInt()
        return sine[i] + (sine[i + 1] - sine[i]) * (t - i).toFloat()
    }

    /** Smooth random curve in -1..1 that moves to a new value every 2^[shift] frames. A pure function of time. */
    fun drift(seed: Int, age: Long, shift: Int): Float {
        val i = (age ushr shift).toInt()
        val f = (age and ((1L shl shift) - 1)).toFloat() / (1L shl shift)
        val s = f * f * (3f - 2f * f)
        val a = noise[(seed + i * 7919) and 65535]
        val b = noise[(seed + (i + 1) * 7919) and 65535]
        return a + (b - a) * s
    }
}

/** In-place radix-2 complex FFT, sign +1 (inverse without scaling), which is all the table builders need. */
internal class Fft private constructor(private val n: Int) {
    private val c = FloatArray(n / 2) { cs(2 * Math.PI * it / n).toFloat() }
    private val s = FloatArray(n / 2) { sn(2 * Math.PI * it / n).toFloat() }

    fun run(re: FloatArray, im: FloatArray) {
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j or bit
            if (i < j) {
                val a = re[i]; re[i] = re[j]; re[j] = a
                val b = im[i]; im[i] = im[j]; im[j] = b
            }
        }
        var len = 2
        while (len <= n) {
            val half = len / 2; val step = n / len
            var i = 0
            while (i < n) {
                var k = 0
                for (a in i until i + half) {
                    val b = a + half
                    val wr = c[k]; val wi = s[k]
                    val xr = re[b] * wr - im[b] * wi
                    val xi = re[b] * wi + im[b] * wr
                    re[b] = re[a] - xr; im[b] = im[a] - xi
                    re[a] += xr; im[a] += xi
                    k += step
                }
                i += len
            }
            len = len shl 1
        }
    }

    companion object {
        private val plans = java.util.concurrent.ConcurrentHashMap<Int, Fft>()
        fun of(n: Int): Fft = plans.getOrPut(n) { Fft(n) }
    }
}

/** Normalized biquad coefficients (RBJ cookbook). */
internal class Biquad(b0: Double, b1: Double, b2: Double, a0: Double, a1: Double, a2: Double) {
    @JvmField val b0 = (b0 / a0).toFloat(); @JvmField val b1 = (b1 / a0).toFloat(); @JvmField val b2 = (b2 / a0).toFloat()
    @JvmField val a1 = (a1 / a0).toFloat(); @JvmField val a2 = (a2 / a0).toFloat()

    /** Transposed direct form II over [n] samples; [z] holds two state values at [zi]. */
    fun run(x: FloatArray, off: Int, n: Int, z: FloatArray, zi: Int) {
        var z1 = z[zi]; var z2 = z[zi + 1]
        val b0 = b0; val b1 = b1; val b2 = b2; val a1 = a1; val a2 = a2
        for (i in off until off + n) {
            val v = x[i]
            val y = b0 * v + z1
            z1 = b1 * v - a1 * y + z2
            z2 = b2 * v - a2 * y
            x[i] = y
        }
        // Denormals are very slow on some CPUs.
        z[zi] = if (abs(z1) < 1e-15f) 0f else z1
        z[zi + 1] = if (abs(z2) < 1e-15f) 0f else z2
    }

    companion object {
        private inline fun design(hz: Double, q: Double, f: (c: Double, al: Double) -> Biquad): Biquad {
            val w = 2 * Math.PI * minOf(hz, 20000.0) / SR
            return f(cs(w), sn(w) / (2 * q))
        }
        fun lowpass(hz: Double, q: Double = 0.7071) = design(hz, q) { c, al -> Biquad((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + al, -2 * c, 1 - al) }
        fun highpass(hz: Double, q: Double = 0.7071) = design(hz, q) { c, al -> Biquad((1 + c) / 2, -1 - c, (1 + c) / 2, 1 + al, -2 * c, 1 - al) }
        fun peak(hz: Double, q: Double, gainDb: Double) = design(hz, q) { c, al ->
            val a = pw(10.0, gainDb / 40)
            Biquad(1 + al * a, -2 * c, 1 - al * a, 1 + al / a, -2 * c, 1 - al / a)
        }
        fun shelf(hz: Double, gainDb: Double) = design(hz, 0.7071) { c, al ->
            val a = pw(10.0, gainDb / 40); val r = 2 * sqrt(a) * al
            Biquad(a * ((a + 1) + (a - 1) * c + r), -2 * a * ((a - 1) + (a + 1) * c), a * ((a + 1) + (a - 1) * c - r),
                (a + 1) - (a - 1) * c + r, 2 * ((a - 1) - (a + 1) * c), (a + 1) - (a - 1) * c - r)
        }
    }
}

/** Loudness weighting of a frequency (amplitude), a close analytic fit of the BS.1770 K curve. */
internal fun kWeight(hz: Double): Double {
    val hp = hz * hz / (hz * hz + 38.0 * 38.0)
    val r = (hz / 1500.0) * (hz / 1500.0)
    return hp * sqrt((1 + 2.51 * r) / (1 + r))
}

/** Two-biquad K-weighting filter for signals. */
internal class KFilter {
    private val pre = Biquad.shelf(1500.0, 4.0)
    private val hp = Biquad.highpass(38.1, 0.5003)
    private val z = FloatArray(4)
    fun run(x: FloatArray, n: Int) { pre.run(x, 0, n, z, 0); hp.run(x, 0, n, z, 2) }
}
