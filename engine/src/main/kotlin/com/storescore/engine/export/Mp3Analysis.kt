package com.storescore.engine.export

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Window shapes with the numbers the bitstream uses. */
internal const val LONG_BLOCK = 0
internal const val START_BLOCK = 1
internal const val SHORT_BLOCK = 2
internal const val STOP_BLOCK = 3

/** The hybrid filter bank of one channel: 32-band polyphase, then MDCT with alias reduction. */
internal class Mp3Analysis {
    private val history = FloatArray(480 + 576)
    private val y = FloatArray(64)
    private val t = FloatArray(32)

    /** Subband samples of the last three granules: [slot * 32 + band]. The middle one is being encoded, the newest is look-ahead. */
    private var before = FloatArray(576)
    private var current = FloatArray(576)
    private var ahead = FloatArray(576)

    /** Energy of six stretches of 96 samples in the newest granule, above 1.4 kHz. */
    val energies = DoubleArray(6)

    /** Takes 576 new samples of one channel out of interleaved stereo. */
    fun push(pcm: FloatArray, channel: Int, startFrame: Int) {
        System.arraycopy(history, 576, history, 0, 480)
        var i = 2 * startFrame + channel
        for (k in 480 until 1056) { history[k] = pcm[i]; i += 2 }
        val out = before
        before = current; current = ahead; ahead = out
        for (slot in 0 until 18) polyphase(480 + 32 * slot + 31, out, slot)
        for (g in 0 until 6) {
            var e = 0.0
            for (s in 3 * g until 3 * g + 3) for (b in 2 until 32) { val v = out[s * 32 + b]; e += v * v }
            energies[g] = e
        }
    }

    private fun polyphase(newest: Int, out: FloatArray, slot: Int) {
        val c = Mp3Tables.WINDOW; val x = history; val y = y; val t = t
        for (i in 0 until 64) {
            val p = newest - i
            y[i] = c[i] * x[p] + c[i + 64] * x[p - 64] + c[i + 128] * x[p - 128] + c[i + 192] * x[p - 192] +
                c[i + 256] * x[p - 256] + c[i + 320] * x[p - 320] + c[i + 384] * x[p - 384] + c[i + 448] * x[p - 448]
        }
        t[0] = y[16]
        for (m in 1..16) t[m] = y[16 + m] + y[16 - m]
        for (m in 17..31) t[m] = y[16 + m] - y[80 - m]
        // cos((2k+1) m pi/64) of band 31-k only differs in the sign of the odd terms. Odd slots of odd bands are inverted.
        val flip = slot and 1 == 1
        val base = slot * 32
        for (k in 0 until 16) {
            var even = 0f; var odd = 0f
            var m = 0
            val r = k * 32
            while (m < 32) { even += MATRIX[r + m] * t[m]; odd += MATRIX[r + m + 1] * t[m + 1]; m += 2 }
            val a = even + odd; val b = even - odd
            out[base + k] = if (flip && k and 1 == 1) -a else a
            out[base + 31 - k] = if (flip && k and 1 == 0) -b else b
        }
    }

    /** Long blocks: 576 lines by frequency. Short blocks: [window * 192 + line]. */
    fun transform(type: Int, bands: Int, out: FloatArray) {
        out.fill(0f)
        if (type == SHORT_BLOCK) { short(bands, out); return }
        val win = WINDOWS[type]
        for (b in 0 until bands) {
            for (k in 0 until 9) {
                fold[k] = win[k] * before[k * 32 + b] - win[17 - k] * before[(17 - k) * 32 + b]
                fold[9 + k] = win[18 + k] * current[k * 32 + b] + win[35 - k] * current[(17 - k) * 32 + b]
            }
            for (i in 0 until 18) {
                var s = 0f
                val r = i * 18
                for (k in 0 until 18) s += MDCT_LONG[r + k] * fold[k]
                out[b * 18 + i] = s
            }
        }
        for (b in 1 until minOf(bands + 1, 32)) for (i in 0 until 8) {
            val u = out[b * 18 + i]; val d = out[b * 18 - 1 - i]
            out[b * 18 + i] = u * CS[i] + d * CA[i]
            out[b * 18 - 1 - i] = d * CS[i] - u * CA[i]
        }
    }

    private val fold = FloatArray(18)

    private fun short(bands: Int, out: FloatArray) {
        for (b in 0 until bands) for (w in 0 until 3) for (i in 0 until 6) {
            var s = 0f
            for (k in 0 until 12) {
                val slot = 6 + 6 * w + k
                val v = if (slot < 18) before[slot * 32 + b] else current[(slot - 18) * 32 + b]
                s += MDCT_SHORT[i * 12 + k] * v
            }
            out[w * 192 + b * 6 + i] = s
        }
    }

    companion object {
        private val MATRIX = FloatArray(16 * 32) { cos((2 * (it / 32) + 1) * (it % 32) * PI / 64).toFloat() }
        private val MDCT_LONG = FloatArray(18 * 18) {
            val i = it / 18; val c = it % 18; val k = if (c < 9) c else c + 9
            (cos(PI / 72 * (2 * k + 19) * (2 * i + 1)) / 9).toFloat()
        }
        private val MDCT_SHORT = FloatArray(6 * 12) {
            val i = it / 12; val k = it % 12
            (sin(PI / 12 * (k + 0.5)) * cos(PI / 24 * (2 * k + 7) * (2 * i + 1)) / 3).toFloat()
        }
        internal val WINDOWS = Array(4) { type ->
            FloatArray(36) { i ->
                val long = sin(PI / 36 * (i + 0.5)); val short = sin(PI / 12 * (i % 6 + 0.5))
                when {
                    type == START_BLOCK && i >= 18 -> if (i < 24) 1.0 else if (i < 30) sin(PI / 12 * (i - 18 + 0.5)) else 0.0
                    type == STOP_BLOCK && i < 18 -> if (i < 6) 0.0 else if (i < 12) short else 1.0
                    else -> long
                }.toFloat()
            }
        }
        private val C = doubleArrayOf(0.6, 0.535, 0.33, 0.185, 0.095, 0.041, 0.0142, 0.0037)
        internal val CS = FloatArray(8) { (1 / sqrt(1 + C[it] * C[it])).toFloat() }
        internal val CA = FloatArray(8) { (C[it] / sqrt(1 + C[it] * C[it])).toFloat() }
    }
}
