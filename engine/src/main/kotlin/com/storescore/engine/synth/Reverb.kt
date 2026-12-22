package com.storescore.engine.synth

import com.storescore.engine.model.SAMPLE_RATE

/**
 * Eight-line feedback delay network with a lossless Hadamard matrix, two-band decay, slow modulation that breaks up
 * ringing modes, input diffusion, early reflections and pre-delay. [space] 0..1 goes from a small room to a hall.
 */
internal class Reverb(space: Float) {
    private val sp = space.coerceIn(0f, 1f).toDouble()
    private val t60 = 0.55 + 2.75 * sp * sp + 0.5 * sp
    private val size = 0.72 + 0.55 * sp
    private val len = IntArray(8) { (BASE[it] * size).toInt() }
    private val line = Array(8) { FloatArray(4096) }
    private val gain = FloatArray(8) { pw(10.0, -3.0 * len[it] / (t60 * SR)).toFloat() }
    // Air and curtains: the top decays about twice as fast as the middle, and lows are kept from building up.
    private val damp = FloatArray(8) {
        val hf = pw(10.0, -3.0 * len[it] / (t60 * 0.45 * SR)) / gain[it]
        // One-pole lowpass whose gain at 5 kHz equals hf.
        val c = cs(2 * Math.PI * 5000 / SR); val h2 = hf * hf
        val b = (1 - h2 * c) / (1 - h2)
        (b - StrictMath.sqrt(b * b - 1)).toFloat()
    }
    private val lp = FloatArray(8); private val low = FloatArray(8)
    private val pre = Array(2) { FloatArray(4096) }
    private val preLen = (SAMPLE_RATE * (0.006 + 0.020 * sp)).toInt()
    private val ap = Array(6) { FloatArray(1024) }
    private val hp = Biquad.highpass(170.0, 0.6); private val top = Biquad.lowpass(8500.0, 0.6)
    private val z = FloatArray(8)
    private val out = (0.30 + 0.16 * sp).toFloat() * 1.3f
    private val early = (0.42 - 0.14 * sp).toFloat()
    private val mod = FloatArray(4); private val modStep = FloatArray(4)

    fun process(frame: Long, inL: FloatArray, inR: FloatArray, outL: FloatArray, outR: FloatArray) {
        hp.run(inL, 0, BLOCK, z, 0); hp.run(inR, 0, BLOCK, z, 2); top.run(inL, 0, BLOCK, z, 4); top.run(inR, 0, BLOCK, z, 6)
        for (m in 0..3) {
            val a = 9f + 8f * Lut.sin(frame * MOD[m] / SR + m * 0.27)
            val b = 9f + 8f * Lut.sin((frame + BLOCK) * MOD[m] / SR + m * 0.27)
            mod[m] = a; modStep[m] = (b - a) / BLOCK
        }
        val base = frame.toInt()
        val preL = pre[0]; val preR = pre[1]
        val l0 = line[0]; val l1 = line[1]; val l2 = line[2]; val l3 = line[3]; val l4 = line[4]; val l5 = line[5]; val l6 = line[6]; val l7 = line[7]
        val k = 0.35355339f
        val wet = out; val er = early; val pl = preLen
        for (i in 0 until BLOCK) {
            val t = base + i
            preL[t and 4095] = inL[i] + 1e-12f; preR[t and 4095] = inR[i] + 1e-12f
            var a = preL[(t - pl) and 4095]; var b = preR[(t - pl) and 4095]
            val eL = a + 0.72f * preR[(t - pl - 521) and 4095] - 0.55f * preL[(t - pl - 967) and 4095] + 0.42f * preR[(t - pl - 1523) and 4095]
            val eR = b + 0.70f * preL[(t - pl - 613) and 4095] - 0.52f * preR[(t - pl - 1091) and 4095] + 0.40f * preL[(t - pl - 1427) and 4095]
            a = allpass(ap[0], t, 211, a); a = allpass(ap[1], t, 347, a); a = allpass(ap[2], t, 563, a)
            b = allpass(ap[3], t, 229, b); b = allpass(ap[4], t, 379, b); b = allpass(ap[5], t, 521, b)

            val x0 = damped(0, modulated(l0, t - len[0], mod[0])); val x1 = damped(1, l1[(t - len[1]) and 4095])
            val x2 = damped(2, modulated(l2, t - len[2], mod[1])); val x3 = damped(3, l3[(t - len[3]) and 4095])
            val x4 = damped(4, modulated(l4, t - len[4], mod[2])); val x5 = damped(5, l5[(t - len[5]) and 4095])
            val x6 = damped(6, modulated(l6, t - len[6], mod[3])); val x7 = damped(7, l7[(t - len[7]) and 4095])
            mod[0] += modStep[0]; mod[1] += modStep[1]; mod[2] += modStep[2]; mod[3] += modStep[3]
            // Fast Hadamard transform
            val a0 = x0 + x1; val a1 = x0 - x1; val a2 = x2 + x3; val a3 = x2 - x3; val a4 = x4 + x5; val a5 = x4 - x5; val a6 = x6 + x7; val a7 = x6 - x7
            val b0 = a0 + a2; val b1 = a1 + a3; val b2 = a0 - a2; val b3 = a1 - a3; val b4 = a4 + a6; val b5 = a5 + a7; val b6 = a4 - a6; val b7 = a5 - a7
            val p = t and 4095
            l0[p] = a + (b0 + b4) * k; l1[p] = b + (b1 + b5) * k; l2[p] = a + (b2 + b6) * k; l3[p] = b + (b3 + b7) * k
            l4[p] = -a + (b0 - b4) * k; l5[p] = b + (b1 - b5) * k; l6[p] = a + (b2 - b6) * k; l7[p] = -b + (b3 - b7) * k
            outL[i] += (x0 - x3 + x4 + x7 - 0.5f * x1 + 0.5f * x6 + er * eL) * wet
            outR[i] += (x1 + x2 - x5 + x6 + 0.5f * x0 - 0.5f * x7 + er * eR) * wet
            inL[i] = 0f; inR[i] = 0f
        }
    }

    private fun allpass(d: FloatArray, t: Int, n: Int, x: Float): Float {
        val o = d[(t - n) and 1023]
        val v = x - 0.58f * o
        d[t and 1023] = v
        return o + 0.58f * v
    }

    private fun modulated(d: FloatArray, at: Int, m: Float): Float {
        val i = m.toInt(); val f = m - i
        val a = d[(at - i) and 4095]; val b = d[(at - i - 1) and 4095]
        return a + (b - a) * f
    }

    private fun damped(i: Int, x: Float): Float {
        val g = damp[i]
        val y = x * (1 - g) + lp[i] * g; lp[i] = y
        val l = low[i] + (y - low[i]) * 0.012f; low[i] = l
        return (y - l * 0.18f) * gain[i]
    }

    private companion object {
        val BASE = intArrayOf(1433, 1601, 1867, 2053, 2251, 2399, 2617, 2797)
        val MOD = doubleArrayOf(0.31, 0.47, 0.73, 0.89)
    }
}
