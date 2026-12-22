package com.storescore.engine.synth

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

/** Resonances as (Hz, bandwidth Hz, dB). */
internal class Peaks(private vararg val p: Double, private val floor: Double = 1.0) {
    fun gain(f: Double): Double {
        var g = floor
        var i = 0
        while (i < p.size) { val d = (f - p[i]) / p[i + 1]; g += (db(p[i + 2]) - floor) / (1 + d * d); i += 3 }
        return maxOf(g, 0.02)
    }
    fun each(f: (hz: Double, bw: Double, db: Double) -> Unit) { var i = 0; while (i < p.size) { f(p[i], p[i + 1], p[i + 2]); i += 3 } }
}

/** Bodies of real instruments, simplified: air resonance first, then the plate modes. */
internal object Body {
    val none = Peaks()
    val guitar = Peaks(105.0, 22.0, 7.0, 205.0, 35.0, 6.0, 420.0, 90.0, 3.0, 2500.0, 900.0, 2.0)
    val dreadnought = Peaks(98.0, 20.0, 6.0, 190.0, 30.0, 6.0, 380.0, 80.0, 3.0, 3200.0, 1500.0, 5.0)
    val uke = Peaks(190.0, 40.0, 7.0, 380.0, 60.0, 6.0, 900.0, 200.0, 3.0)
    val mando = Peaks(200.0, 45.0, 5.0, 460.0, 90.0, 5.0, 1100.0, 300.0, 4.0, 3300.0, 1200.0, 4.0)
    val oud = Peaks(92.0, 24.0, 9.0, 170.0, 40.0, 8.0, 340.0, 80.0, 6.0, 640.0, 160.0, 4.0, 1500.0, 500.0, 2.0)
    val saz = Peaks(140.0, 35.0, 5.0, 330.0, 80.0, 6.0, 900.0, 250.0, 5.0, 2600.0, 900.0, 5.0)
    val skin = Peaks(260.0, 70.0, 6.0, 620.0, 160.0, 8.0, 1300.0, 400.0, 6.0, 2800.0, 900.0, 5.0)
    val zither = Peaks(180.0, 50.0, 4.0, 520.0, 140.0, 4.0, 1800.0, 700.0, 4.0, 4200.0, 1500.0, 4.0)
    val harp = Peaks(150.0, 50.0, 5.0, 320.0, 90.0, 4.0, 800.0, 300.0, 2.0)
    val bass = Peaks(62.0, 18.0, 5.0, 105.0, 24.0, 6.0, 210.0, 60.0, 4.0, 700.0, 250.0, 2.0)
    val gourd = Peaks(130.0, 30.0, 6.0, 290.0, 70.0, 6.0, 700.0, 200.0, 4.0, 1900.0, 600.0, 3.0)
    val piano = Peaks(95.0, 60.0, 2.0, 220.0, 120.0, 2.0, 1200.0, 900.0, 1.5)
    val upright = Peaks(180.0, 70.0, 5.0, 420.0, 150.0, 4.0, 950.0, 300.0, 4.0)
}

/** A plucked string: pick position, string stiffness, frequency-dependent loss, body, courses of several strings. */
internal class Pluck(
    /** Fundamental's decay to -60 dB at middle C, and how much faster it gets per octave up. */
    val t60: Double, val slope: Double = 0.6,
    /** Extra loss towards high partials. */
    val damp: Double = 1.0,
    val pick: Double = 0.17,
    /** Where the pluck itself rolls off, at medium velocity. */
    val cut: Double = 2600.0, val roll: Double = 1.0,
    val stiff: Double = 0.00006,
    val body: Peaks = Body.none,
    val strings: Int = 1, val detune: Double = 0.0,
    /** Second string set an octave up, level. */
    val octave: Double = 0.0,
    val knock: Double = 0.12, val click: Double = 0.05, val clickHz: Double = 3000.0,
    /** Buzzing bridge: partials bloom late, 0..1. */
    val buzz: Double = 0.0,
    /** Magnetic pickup position as a fraction of the string, 0 for none, with its tone cutoff. */
    val coil: Double = 0.0, val coil2: Double = 0.0, val tone: Double = 20000.0,
    val drive: Double = 0.0,
    val dynamics: Double = 1.0,
    val attackMs: Double = 0.7, val maxSec: Double = 7.0,
    /** Sympathetic ring of other strings. */
    val halo: Double = 0.0,
) {
    fun build(s: Strike, f: Double, v: Double) {
        s.attackMs = attackMs; s.maxSec = maxSec
        val base = t60 * pw(f / 261.6, -slope)
        val c = cut * (1 + dynamics * (1.5 * v - 0.9)) * pw(f / 261.6, 0.25)
        val sets = if (octave > 0) 2 else 1
        for (set in 0 until sets) {
            val f0 = if (set == 1) f * 2 * cents(1.5) else f
            val lvl = if (set == 1) octave else 1.0
            val off = DoubleArray(strings) { if (strings == 1) 0.0 else detune * (2.0 * it / (strings - 1) - 1) }
            val lv = DoubleArray(strings) { if (it == 0) 1.0 else 0.62 - 0.12 * it + 0.1 * s.rng.nextDouble() }
            // The energy of the set is centred on the wanted pitch, so courses shimmer without going sharp or flat.
            val mean = off.indices.sumOf { off[it] * lv[it] * lv[it] } / lv.sumOf { it * it }
            for (k in 0 until strings) string(s, f0 * cents(off[k] - mean), lvl * lv[k], base * (1 - 0.12 * k), c, k)
        }
        if (halo > 0) for (r in doubleArrayOf(0.5, 1.5, 2.0, 3.0, 4.0)) s.rising(f * r * cents(s.rng.range(-3f, 3f).toDouble()), halo * 0.5 / r, 0.25, base * 1.3)
        if (knock > 0) body.each { hz, bw, d -> if (hz < 700) s.noise(hz, maxOf(1.0, hz / bw * 0.5), knock * db(d - 6), 0.09 + 6.0 / hz) }
        if (click > 0) s.noise(clickHz, 0.8, click * (0.5 + v), 0.012)
        if (drive > 0) { s.shaper = 1; s.drive = drive * (0.5 + 0.7 * v); s.bias = 0.12 }
        if (tone < 15000) s.filters += Biquad.lowpass(tone, 0.9)
    }

    private fun string(s: Strike, f: Double, lvl: Double, base: Double, c: Double, k: Int) {
        val b = stiff * pw(f / 196.0, 1.3)
        val top = minOf(15500.0, c * 9)
        var n = 1
        while (n < 140) {
            val fn = f * n * sqrt((1 + b * n * n) / (1 + b))
            if (fn > top) break
            var a = sn(PI * n * pick) / pw(n.toDouble(), roll)
            a /= pw(1 + (fn / c) * (fn / c), 1.1)
            if (coil > 0) a *= 0.12 + abs(sn(PI * n * coil))
            if (coil2 > 0) a *= 0.12 + abs(sn(PI * n * coil2))
            a *= body.gain(fn) * lvl
            // The body smears the phases of the upper partials; without that the attack is one tall spike.
            val ph = if (n == 1) 0.0 else s.rng.range(-1.3f, 1.3f).toDouble()
            val t = base / (1 + damp * pw((fn - f) / 1000.0, 1.25).let { if (it.isNaN()) 0.0 else it } * 1.6)
            if (buzz > 0 && n > 2) {
                val late = buzz * minOf(1.0, n / 9.0)
                s.partial(fn, a * (1 - late), t, ph)
                val bloom = (a + (if (a < 0) -1 else 1) * 0.35 / pw(n.toDouble(), 0.75) * Lut.exp2(-fn / 5200.0)) * late
                s.rising(fn, bloom, 0.05 + 0.9 / n, t * 1.6, ph)
            } else if (n <= 8 && k == 0 && strings == 1) {
                // The two planes of string motion decay at different speeds: a quick start and a long tail.
                s.partial(fn, a * 0.72, t * 0.7, ph)
                s.partial(fn * cents(0.5), a * 0.30, t * 1.7, ph)
            } else s.partial(fn, a, t, ph)
            n++
        }
    }
}

internal class Piano(
    /** Hammer hardness: spectrum cutoff at medium velocity. */
    val cut: Double = 1500.0, val dynamics: Double = 1.0,
    val sustain: Double = 1.0,
    val detune: Double = 0.7,
    val body: Peaks = Body.piano,
    val stiff: Double = 1.0,
    val thump: Double = 0.10, val hammer: Double = 0.05, val hammerHz: Double = 1800.0,
    val attackMs: Double = 1.2,
    val low: Double = 0.0, val high: Double = 0.0,
    val coil: Double = 0.0, val drive: Double = 0.0, val rattle: Double = 0.0,
    val lowpass: Double = 0.0,
    val strike: Double = 0.122,
) {
    fun build(s: Strike, f: Double, v: Double) {
        s.attackMs = attackMs; s.maxSec = 8.0
        val key = 12 * Math.log(f / 261.6256) / Math.log(2.0)
        // Inharmonicity of a medium grand: lowest around C3, rising steeply to the top.
        val b = stiff * 0.00035 * (pw(2.0, key / 9.0) + 0.35 * pw(2.0, -(key + 12) / 14.0))
        val c = cut * pw(2.0, (v - 0.6) * 2.4 * dynamics) * pw(f / 261.6, 0.42)
        val prompt = 8.0 * sustain * pw(2.0, -key / 15.0)
        var n = 1
        val top = minOf(14000.0, c * 10)
        while (n < 90) {
            val fn = f * n * sqrt((1 + b * n * n) / (1 + b))
            if (fn > top) break
            val x = fn / c
            var a = (0.10 + abs(sn(PI * n * strike))) * pw(n.toDouble(), -0.45) / pw(1 + x * x, 1.25)
            if (n == 1 && f < 110) a *= 0.35 + 0.65 * f / 110
            if (coil > 0) a *= 0.15 + abs(sn(PI * n * coil))
            a *= body.gain(fn)
            val t = prompt / (1 + 0.55 * pw(fn / 1000.0, 1.15) * pw(f / 261.6, -0.35))
            val d = detune * (0.8 + 0.4 * s.rng.nextDouble()); val mid = -0.3 * d
            val ph = s.rng.nextDouble() * 0.6
            // Three strings: the pair moves together and dies fast, the odd one lives on. That gives the
            // two-stage decay and the slow beating of a real unison.
            s.partial(fn * cents(mid - d * 0.45), a * 0.78, t * 0.62, ph)
            if (n <= 20) s.partial(fn * cents(mid + d), a * 0.36, t * 1.9, ph + 0.3)
            if (n <= 6 && f > 90) s.partial(fn * cents(mid - d * 1.1), a * 0.20, t * 1.3, ph)
            n++
        }
        s.noise(95.0, 1.4, thump * (0.4 + v), 0.16, 0.002)
        s.noise(240.0, 1.2, thump * 0.7 * (0.4 + v), 0.10, 0.001)
        s.noise(hammerHz, 0.8, hammer * (0.2 + v * v * 1.6) * pw(f / 261.6, 0.3), 0.045, 0.0008)
        if (rattle > 0) s.noise(3200.0, 1.2, rattle * v, 0.25, 0.004, density = 700.0)
        if (drive > 0) { s.shaper = 1; s.drive = drive; s.bias = 0.1 }
        if (low != 0.0) s.filters += Biquad.peak(220.0, 0.6, low)
        if (high != 0.0) s.filters += Biquad.shelf(3000.0, high)
        if (lowpass > 0) s.filters += Biquad.lowpass(lowpass, 0.8)
    }
}

/** Struck bars, tubes, plates and bowls: a few inharmonic modes. [modes] is ratio, level, decay factor. */
internal class Bar(
    vararg val modes: Double,
    val t60: Double, val slope: Double = 0.8,
    val cut: Double = 4000.0, val dynamics: Double = 1.0,
    val beat: Double = 0.0, val knock: Double = 0.1, val knockHz: Double = 900.0, val knockMs: Double = 14.0,
    val attackMs: Double = 0.8, val swell: Double = 0.0, val maxSec: Double = 8.0,
    val rattle: Double = 0.0, val body: Peaks = Body.none, val drive: Double = 0.0,
) {
    fun build(s: Strike, f: Double, v: Double) {
        s.attackMs = attackMs; s.maxSec = maxSec
        val c = cut * pw(2.0, (v - 0.6) * 2.0 * dynamics)
        val base = t60 * pw(f / 523.25, -slope)
        var i = 0
        while (i < modes.size) {
            val fn = f * modes[i]
            var a = modes[i + 1] * body.gain(fn)
            if (i > 0) a /= 1 + (fn / c) * (fn / c)
            val t = base * modes[i + 2]
            if (beat > 0) {
                // Beating is in Hz, not cents: it comes from tiny asymmetries of the casting.
                val d = beat * (0.7 + 0.6 * s.rng.nextDouble()) * 0.5
                if (swell > 0) { s.rising(fn - d * 0.4, a * 0.6, swell, t); s.rising(fn + d * 1.6, a * 0.3, swell, t * 1.05) }
                else { s.partial(fn - d * 0.4, a * 0.6, t); s.partial(fn + d * 1.6, a * 0.28, t * 1.05) }
            } else if (swell > 0) s.rising(fn, a, swell, t) else s.partial(fn, a, t)
            i += 3
        }
        if (knock > 0) s.noise(knockHz, 1.0, knock * (0.4 + v), knockMs / 1000 * 2, 0.0004)
        if (rattle > 0) s.noise(4200.0, 2.0, rattle * (0.3 + v), 0.5, 0.004, density = 900.0)
        if (drive > 0) { s.shaper = 1; s.drive = drive; s.bias = 0.15 }
    }
}

/** Electric pianos: a nearly pure vibrating tine or reed, seen through a nonlinear pickup. */
internal class Electro(
    val t60: Double, val bark: Double, val offset: Double, val reed: Boolean = false,
    val bell: Double = 0.2, val bellRatio: Double = 7.1, val bellT: Double = 0.5,
    val tone: Double = 6000.0, val thump: Double = 0.06, val second: Double = 0.0,
) {
    fun build(s: Strike, f: Double, v: Double) {
        s.attackMs = 1.5; s.maxSec = 8.0
        val t = t60 * pw(f / 261.6, -0.55)
        s.partial(f, 1.0, t)
        if (second > 0) s.partial(f * cents(1.2), second, t * 0.8)
        if (reed) { s.partial(f * 2.0, 0.10, t * 0.5); s.partial(f * 3.0, 0.05, t * 0.4) }
        s.partial(f * bellRatio, bell * v * v, bellT, 0.4)
        s.partial(f * bellRatio * 2.61, bell * 0.35 * v * v, bellT * 0.5)
        s.shaper = if (reed) 1 else 2
        s.drive = bark * (0.25 + 0.95 * v) * pw(f / 261.6, -0.22); s.bias = offset
        s.noise(180.0, 1.0, thump * (0.3 + v) * (if (reed) 1.0 else 0.4), 0.05, 0.001)
        s.noise(2200.0, 1.0, thump * 0.35 * v * (if (reed) 1.0 else 0.4), 0.02)
        s.filters += Biquad.lowpass(tone, 0.75)
    }
}
