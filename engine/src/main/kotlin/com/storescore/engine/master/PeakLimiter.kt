package com.storescore.engine.master

import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Gains are computed once per block of 15 frames (0.34 ms) and interpolated linearly in between. */
internal const val BLOCK = 15
internal const val BLOCKS = HOP / BLOCK

/** Splits a stream of whole hops into the true peak of every 15-frame block. Results lag the input by one block. */
internal class BlockPeaks {
    private val history = 2 * BLOCK
    private val buf = FloatArray(2 * (history + HOP))

    /** Feeds one hop and writes [BLOCKS] peaks: the last block of the previous hop first, then all but the last of this one. */
    fun scan(src: FloatArray, offsetFrames: Int, out: FloatArray, outOffset: Int) {
        System.arraycopy(buf, 2 * HOP, buf, 0, 2 * history)
        System.arraycopy(src, 2 * offsetFrames, buf, 2 * history, 2 * HOP)
        for (b in 0 until BLOCKS) {
            val s = history - BLOCK + b * BLOCK
            out[outOffset + b] = max(Oversampler.peak(buf, s, BLOCK, 0), Oversampler.peak(buf, s, BLOCK, 1))
        }
    }
}

/** Soft-knee curve that rounds off the peaks of sparse, high-crest material before the limiter has to. */
internal object PeakCurve {
    private const val THRESHOLD = -6.0
    private const val KNEE = 8.0
    private const val SLOPE = 0.6 // 2.5:1

    /** Gain change in dB (zero or negative) for a peak level in dBFS. */
    fun reduction(level: Double): Double {
        val over = level - THRESHOLD
        if (over <= -KNEE / 2) return 0.0
        if (over >= KNEE / 2) return -SLOPE * over
        val t = over + KNEE / 2
        return -SLOPE * t * t / (2 * KNEE)
    }
}

/**
 * Turns block peaks into a smooth gain that never lets a peak pass the ceiling.
 * The reduction is held for 15 ms, longer than half a cycle of the lowest bass note, so a steady tone gets a constant
 * gain instead of being bent every cycle. Attack is a raised cosine over the look-ahead.
 */
internal class PeakControl(private val ceilingDb: Double, private val compress: Boolean) {
    private val hold = 44
    private val span = LOOK + 2 + hold
    private val env = DoubleArray(128)
    private val held = DoubleArray(128)
    private val weight = DoubleArray(LOOK)
    private var n = 0L

    private var comp = 0.0
    private var fast = 0.0
    private var slow = 0.0
    private val compRelease = decay(0.150)
    private val fastRelease = decay(0.050)
    private val slowRelease = decay(0.700)
    private val slowAttack = decay(0.150)

    init {
        var s = 0.0
        for (i in 0 until LOOK) { weight[i] = 1 - cos(2 * PI * (i + 1) / (LOOK + 1)); s += weight[i] }
        for (i in 0 until LOOK) weight[i] /= s
    }

    private fun decay(sec: Double) = exp(-BLOCK / (sec * com.storescore.engine.model.SAMPLE_RATE))

    /**
     * Pushes the peak of block n, measured before the [gainDb] that will be applied to it.
     * Returns the extra gain in dB at the start of block n - [LOOK]. Meaningful from the LOOK-th call on.
     */
    fun push(peak: Float, gainDb: Double): Double {
        val level = if (peak < 1e-6f) -120.0 else 20 * log10(peak.toDouble()) + gainDb
        if (compress) comp = min(PeakCurve.reduction(level), comp * compRelease)
        val need = min(0.0, ceilingDb - (level + comp))
        fast = min(need, fast * fastRelease)
        // The slow stage catches programme that sits on the limiter, so that the gain does not flutter between beats.
        slow = if (fast < slow) fast + (slow - fast) * slowAttack else slow * slowRelease
        var e = comp + min(fast, slow)
        if (e > -1e-4) e = 0.0
        env[(n and 127).toInt()] = e

        // held[j]: minimum of env over j-1-hold .. j+LOOK, available once env[j+LOOK] is known.
        var m = 0.0
        for (k in 0 until min(span.toLong(), n + 1).toInt()) m = min(m, env[((n - k) and 127).toInt()])
        val j = n - LOOK
        held[(j and 127).toInt()] = m
        n++
        if (j < 0) return 0.0
        var g = 0.0
        for (k in 0 until LOOK) g += weight[k] * held[((j - k) and 127).toInt()]
        return g
    }

    fun export() = doubleArrayOf(comp, fast, slow)
    fun import(s: List<Double>) { comp = s[0]; fast = s[1]; slow = s[2] }

    companion object {
        /** Look-ahead in blocks, 4.8 ms. */
        const val LOOK = 14
    }
}

/** Multiplies one block by a linear gain ramp. */
internal fun ramp(src: FloatArray, srcFrame: Int, dst: FloatArray, dstFrame: Int, frames: Int, from: Float, to: Float) {
    var g = from
    val step = (to - from) / frames
    var i = 2 * srcFrame
    var o = 2 * dstFrame
    for (k in 0 until frames) {
        dst[o] = src[i] * g
        dst[o + 1] = src[i + 1] * g
        i += 2; o += 2
        g += step
    }
}

internal fun dbToGainF(db: Double): Float = if (db == 0.0) 1f else 10.0.pow(db / 20.0).toFloat()

/**
 * Safety limiter for a stream delivered in hops, one hop late. Bit-transparent while the true peak stays under the ceiling.
 */
internal class HopLimiter(ceilingDb: Double) {
    private val control = PeakControl(ceilingDb, false)
    private val peaks = BlockPeaks()
    private val p = FloatArray(BLOCKS)
    private val gains = DoubleArray(2 * BLOCKS + 1)
    private val previous = FloatArray(2 * HOP)

    /** Takes the next hop from [buf] and replaces it by the limited previous one. */
    fun process(buf: FloatArray) {
        peaks.scan(buf, 0, p, 0)
        // Block peaks lag by one block and the control by LOOK blocks: the gains known now end LOOK+1 blocks before the input does.
        System.arraycopy(gains, BLOCKS, gains, 0, LOOK_ALL_KEEP)
        for (b in 0 until BLOCKS) gains[LOOK_ALL_KEEP + b] = control.push(p[b], 0.0)
        for (b in 0 until BLOCKS) {
            val from = gains[b]; val to = gains[b + 1]
            val s = b * BLOCK
            if (from == 0.0 && to == 0.0) swap(buf, s) else {
                val a = dbToGainF(from); val step = (dbToGainF(to) - a) / BLOCK
                var g = a
                for (i in 2 * s until 2 * (s + BLOCK) step 2) {
                    val l = buf[i]; val r = buf[i + 1]
                    buf[i] = previous[i] * g; buf[i + 1] = previous[i + 1] * g
                    previous[i] = l; previous[i + 1] = r
                    g += step
                }
            }
        }
    }

    private fun swap(buf: FloatArray, s: Int) {
        for (i in 2 * s until 2 * (s + BLOCK)) { val v = buf[i]; buf[i] = previous[i]; previous[i] = v }
    }

    private companion object { const val LOOK_ALL_KEEP = BLOCKS - PeakControl.LOOK - 1 }
}
