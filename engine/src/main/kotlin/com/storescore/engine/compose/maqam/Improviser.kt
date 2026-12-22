package com.storescore.engine.compose.maqam

import com.storescore.engine.model.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Taqsim: one player, no beat, and the maqam laid open jins by jins. Phrases last a breath: a long note, a quick passage out of it, a rest on
 * the ghammaz or a slow qafla. Pauses are part of it. Over a rhythm the same phrases fall on the sixteenths and close with the bar.
 */
internal class Improviser(private val s: Sec, private val band: Band, private val p: Player, private val base: Double, private val r: Rng, private val metered: Boolean, private val orn: Double, private val dyn: Double, private val alone: Boolean, private val echo: Player? = null) {
    private class Step(val degree: Int, var sec: Double, val st: Station)

    fun play(out: MutableList<N>) {
        val sec = 1 / s.qSec
        val total = s.quarters * s.qSec - (if (s.last) 0.4 else 0.15)
        val short = s.part == Part.FLOURISH
        val n = if (short) 1 else if (metered) max(1, Math.round(s.quarters / (s.iqa.unitEighths * 0.5) / 2).toInt()) else max(1, Math.round(total / 7.0).toInt())
        val w = DoubleArray(n) { if (metered) 1.0 else 0.75 + 0.5 * r.nextDouble() }; val sum = w.sum()
        var at = if (metered || short) 0.0 else 0.25; var prev: Int? = null
        val room = total - at
        for (k in 0 until n) {
            val len = room * w[k] / sum
            val st = s.stations[(k * s.stations.size / n).coerceAtMost(s.stations.size - 1)]
            val closing = k == n - 1
            val home = if (closing) s.stations.last().let { if (Math.floorMod(it.root, it.maqam.steps) == 0) it else s.stations[0] } else st
            val rest = if (short) 0.12 else if (metered) 0.0 else if (closing) 0.5 else min(1.0, len * 0.14) * (0.6 + 0.8 * r.nextDouble())
            val phrase = phrase(st, home, closing || k % 2 == 1 && r.chance(0.7f), len - rest, prev, k == 0)
            perform(phrase, at, len - rest, out, sec, k)
            if (echo != null && phrase.size > 4 && (k == 0 || r.chance(if (metered) 0.35f else 0.6f))) translate(phrase, at, len - rest, out, sec)
            prev = phrase.last().degree
            at += len
        }
    }

    /** Tarjama: another player quietly repeats the end of the phrase while its last note rings. */
    private fun translate(f: List<Step>, at: Double, len: Double, out: MutableList<N>, sec: Double) {
        val o = echo!!; val end = f.last().sec / f.sumOf { it.sec } * len
        if (end < 0.8) return
        val n = min(f.size, r.range(3, 5)); val from = at + len - end * 0.72
        val g = min(end * 0.5 / (n - 1), 0.3)
        val eb = base - p.octave(s.tonic - 4, s.tonic + 13) + o.octave(s.tonic - 4, s.tonic + 13)
        for (k in 0 until n) {
            val x = f[f.size - n + k]; val next = f.getOrNull(f.size - n + k + 1)?.degree ?: x.degree
            var y = eb + x.st.cents(x.degree, next > x.degree) / 100.0; while (y > o.high + 1) y -= 12; while (y < o.low - 1) y += 12
            val d = if (k == n - 1) max(0.5, at + len + 0.25 - from - g * k) else g
            out.add(N(o.role, (from + g * k) * sec, d * sec * (if (o.sustained) 1.02 else 1.0), y, 0.4 * dyn * (0.86 + 0.05 * k), if (o.sustained && k > 0) Articulation.LEGATO else Articulation.NORMAL))
        }
    }

    private fun phrase(st: Station, home: Station, close: Boolean, len: Double, prev: Int?, opening: Boolean): List<Step> {
        val quick = 0.15 + 0.07 * (1 - band.style.density) + (if (metered) 0.0 else 0.03 * r.nextDouble())
        val want = (len / quick * (if (metered) 0.62 else 0.42)).toInt().coerceIn(3, 34)
        val o = ArrayList<Step>()
        fun add(f: IntArray, root: Int, station: Station) { for (x in f) { val d = root + x; if (o.isEmpty() || o.last().degree != d || r.chance(0.35f)) o.add(Step(d, quick, station)) } }
        val idiom = Phrases.of(st.jins)
        add(if (opening || r.chance(0.5f)) r.pick(idiom.open) else r.pick(idiom.turn), st.root, st)
        val endStation = if (close) home else st
        val end = if (close) r.pick(Phrases.of(home.jins).close) else r.pick(idiom.ask)
        val endRoot = if (close) home.root else st.root + (if (st.root == 0) st.rest - st.jins.rest.let { if (st.jins == Jins.PLAIN) 3 else it } else 0)
        // Sequences: a small figure let down (or lifted) step by step, the commonest way a taqsim travels.
        var guard = 0
        while (o.size + end.size < want && guard++ < 8) {
            val f = r.pick(idiom.turn); val from = o.last().degree
            val target = endRoot + end[0]
            val times = r.range(2, 4)
            val dir = if (from > target + 1) -1 else if (from < target - 1) 1 else if (from > st.rest) -1 else 1
            for (t in 0 until times) { if (o.size + end.size >= want + 3) break; val base = from - f[0] + dir * (t + (if (guard == 1) 0 else 1)); if (base + f.min() < -5 || base + f.max() > 12) break; add(f, base, st) }
            if (r.chance(0.35f)) o.last().sec = quick * r.range(2.5f, 4.5f)
        }
        // Walk to the door of the cadence.
        while (abs(o.last().degree - (endRoot + end[0])) > 1) o.add(Step(o.last().degree + Integer.signum(endRoot + end[0] - o.last().degree), quick, st))
        add(end, endRoot, endStation)
        // Time: a long first note or a long second one, breath in the middle, gathering towards the cadence and letting go.
        val lead = if (r.chance(0.6f)) 0 else min(1, o.size - 2)
        o[lead].sec = quick * r.range(3.5f, 7f)
        for (k in 1 until o.size - 1) { val x = k / (o.size - 1.0); val rel = o[k].degree - o[k].st.root
            o[k].sec *= 1.22 - 0.5 * x + (if (x > 0.85) 0.7 * (x - 0.85) / 0.15 else 0.0)
            if ((o[k].degree == o[k].st.rest || rel == 0) && o[k].sec < quick * 2 && r.chance(0.16f)) o[k].sec *= 2.6 }
        o.last().sec = quick * r.range(6f, 10f)
        if (prev != null && !opening && abs(prev - o[0].degree) > 4) o.add(0, Step((prev + o[0].degree) / 2, quick * 2, st))
        return o
    }

    private fun perform(f: List<Step>, at: Double, len: Double, out: MutableList<N>, sec: Double, index: Int) {
        val sum = f.sumOf { it.sec }; val scale = len / sum
        val hand = p.hand
        var t = at
        val vel = 0.6 * dyn
        val times = DoubleArray(f.size + 1)
        for ((k, x) in f.withIndex()) { times[k] = t * sec; t += x.sec * scale }
        times[f.size] = t * sec
        if (metered) { for (k in 1..f.size) times[k] = max(times[k - 1] + 0.25, Math.round(times[k] * 4) / 4.0); val over = times[f.size] - (at + len) * sec; if (over > 0) for (k in 1..f.size) times[k] = max(times[k - 1] + 0.12, times[k] - over * k / f.size) }
        fun pitch(k: Int, by: Int = 0): Double { val d = f[k].degree + by; val next = f.getOrNull(k + 1)?.degree ?: d; val prevD = f.getOrNull(k - 1)?.degree ?: d
            var c = f[k].st.cents(d, if (by != 0) by > 0 else next > d)
            if (by == 0 && f[k].st.jins.lead > 0 && d == f[k].st.root - 1 && next == d + 1 && prevD == d + 1) c = f[k].st.rootCents - f[k].st.jins.lead
            var y = base + c / 100.0; while (y > p.high + 3) y -= 12; while (y < p.low - 1.5) y += 12; return y }
        for (k in f.indices) {
            val q = times[k]; val d = times[k + 1] - q; val long = d * s.qSec; val y = pitch(k)
            if (q >= s.quarters) break
            val arch = kotlin.math.sin(Math.PI * k / f.size.toDouble())
            val v = vel * (0.86 + 0.2 * arch + (if (long > 0.4) 0.06 else 0.0))
            when (hand) {
                Hand.BOW, Hand.WIND, Hand.REED, Hand.SECTION -> {
                    val art = if (k == 0) Articulation.NORMAL else Articulation.LEGATO
                    val gl = if (!p.slides) Double.NaN else if (k == 0) y - 1.2 else if (long > 0.35 && r.chance((0.25 + 0.4 * orn).toFloat())) pitch(k - 1).let { if (abs(it - y) < 4 && it != y) it else Double.NaN } else Double.NaN
                    val hold = if (k == f.size - 1) d - 0.04 * sec else d + 0.03 * sec
                    if (long > 0.75 && r.chance((0.3 + 0.5 * orn).toFloat())) {
                        // A long note is alive: straight, then a trill or two slow bends, then straight again.
                        val a = d * 0.35; val b = min(d * 0.35, 0.55 * sec)
                        out.add(N(p.role, q, a, y, v, art, gl)); out.add(N(p.role, q + a, b, y, v * 0.95, Articulation.TRILL, pitch(k, 1).coerceIn(y + 0.45, y + 3))); out.add(N(p.role, q + a + b, hold - a - b, y, v * 0.92, Articulation.LEGATO))
                    } else out.add(N(p.role, q, hold, y, v, art, gl))
                }
                else -> when {
                    long > 0.7 && k < f.size - 1 || long > 0.7 && p.tremolo && r.chance(0.6f) -> {
                        if (p.tremolo && r.chance(0.65f)) { out.add(N(p.role, q, min(0.22 * sec, d * 0.4), y, v)); out.add(N(p.role, q + min(0.22 * sec, d * 0.4), d * 0.9 - min(0.22 * sec, d * 0.4), y, v * 0.72, Articulation.TREMOLO)) }
                        else { // repeated plucks that gather speed
                            var x = q; var g = 0.34 * sec; var i = 0
                            while (x < q + d - 0.08 * sec) { out.add(N(p.role, x, g, y, v * (if (i == 0) 1.0 else 0.6 + 0.03 * (i % 4)))); x += g; g = max(0.12 * sec, g * 0.82); i++ }
                        }
                    }
                    else -> { out.add(N(p.role, q, max(d, 0.3 * sec), y, v)); if (hand == Hand.QANUN && (long > 0.3 || k % 4 == 0) && y - 12 >= p.low - 2) out.add(N(p.role, q, max(d, 0.3 * sec), y - 12, v * 0.6, late = 0.006)) }
                }
            }
        }
        // The open string under the first note and after the last answers the player himself.
        if (!p.sustained && (alone || p.hand == Hand.PLUCK)) {
            var y = base - 12 + f[0].st.cents(0, false) / 100.0; while (y < p.low - 6) y += 12
            // Within an octave of the note it answers, so that the hand need not leave the line.
            fun under(k: Int) = if (pitch(k) - y > 12.05) y + 12 else y
            if (index > 0 || alone) if (pitch(0) - under(0) > 2.5) out.add(N(p.role, times[0], 1.6 * sec, under(0), vel * 0.7))
            val end = under(f.size - 1)
            val last = times[f.size - 1]; val d = times[f.size] - last
            if (d * s.qSec > 1.2 && !metered) { out.add(N(p.role, last + 0.55 * d, 1.4 * sec, end, vel * 0.55)); if (alone) out.add(N(p.role, last + 0.8 * d, 1.4 * sec, if (end + 12 < base + 3) end + 12 else end, vel * 0.45)) }
        }
    }
}
