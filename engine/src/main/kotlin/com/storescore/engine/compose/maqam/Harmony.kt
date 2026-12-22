package com.storescore.engine.compose.maqam

import com.storescore.engine.model.*
import kotlin.math.abs
import kotlin.math.max

internal class Triad(val at: Double, val dur: Double, val degree: Int, val cents: IntArray)

/**
 * Chords for modern songs in Nahawand, Ajam, Kurd and Hijaz Kar, the maqamat that bear them. They are chosen under the finished tune:
 * a chord has to contain what is sung on the strong beats, verses end at home, questions stop on the chord of the resting note.
 */
internal object Harmony {
    fun of(th: Theme, s: Sec): List<Triad> {
        val span = s.iqa.quarters.let { if (it >= 8) it / 2 else if (it < 3) it * 2 else it }
        val n = (s.quarters / span + 1e-6).toInt().coerceAtLeast(1)
        val home = s.stations[0].maqam.home.let { if (it.root == 0) it else Station(it.maqam, it.jins, 0) }
        val out = ArrayList<Triad>()
        for (k in 0 until n) {
            val a = k * span
            val st = th.stations[(a / th.unitQ + 1e-6).toInt().coerceAtMost(th.stations.size - 1)]
            val notes = th.notes.filter { it.at + it.dur > a + 0.01 && it.at < a + span }
            val ask = th.slots.any { !it.final && it.from >= a - 0.01 && it.from < a + span && it.degree != 0 }
            val close = k == n - 1 || th.slots.any { it.from >= a - 0.01 && it.from < a + span && Math.floorMod(it.degree, st.maqam.steps) == 0 }
            val options = triads(st) + triads(home)
            val best = options.maxByOrNull { (d, c) ->
                var x = 0.0
                for (m in notes) {
                    val inside = c.any { abs(Math.floorMod(m.cents - it + 600, 1200) - 600) < 20 }
                    val w = minOf(m.dur, a + span - m.at, m.at + m.dur - a) * (0.5 + 0.12 * m.weight)
                    x += if (inside) w else -w * (if (c.any { val y = abs(Math.floorMod(m.cents - it + 600, 1200) - 600); y in 60..130 }) 1.0 else 0.4)
                }
                if (d == 0) x += 0.35
                if (close) x += if (d == 0) 6.0 else -1.0
                if (ask && d == st.maqam.rest) x += 0.8
                if (k > 0 && out[k - 1].degree == d && !close) x -= 0.7
                if (k > 1 && out[k - 1].degree == d && out[k - 2].degree == d) x -= 1.2
                // Roots that move by fourth, fifth or step lead somewhere.
                if (k > 0 && Math.floorMod(d - out[k - 1].degree, 7) in setOf(3, 4, 1, 6)) x += 0.3
                x
            } ?: (0 to intArrayOf(0, 702, 1200))
            out.add(Triad(a, span, best.first, best.second))
        }
        return out
    }

    private fun triads(st: Station): List<Pair<Int, IntArray>> = (0 until 7).flatMap { d ->
        listOf(false, true).mapNotNull { up ->
            val a = st.cents(d, false); val b = st.cents(d + 2, up) - a; val c = st.cents(d + 4, up) - a
            if (b in 280..410 && c in 685..715) d to intArrayOf(a, a + b, a + c) else null
        }
    }.distinctBy { it.first to it.second.toList() }

    fun play(p: Player, chords: List<Triad>, s: Sec, style: StyleSpec, r: Rng, out: MutableList<N>) {
        val dyn = 0.74 + 0.34 * s.level
        val lo = if (p.low >= 60) p.low - 6 else max(p.low, 50.0); val hi = lo + 19
        var prev: List<Double>? = null
        val moving = style.accomp in setOf(AccompId.ARP_WAVE, AccompId.ARP_UP, AccompId.BROKEN_TENTHS, AccompId.FINGERPICK, AccompId.ALBERTI, AccompId.MUSIC_BOX_FIGURE)
        val figure = Rng(Rng.derive(s.themeSeed, "figure-${p.role}")).let { it.pick(listOf(intArrayOf(0, 1, 2, 3, 2, 1, 2, 1), intArrayOf(0, 2, 1, 2, 3, 2, 1, 2), intArrayOf(0, 1, 2, 1, 3, 1, 2, 1), intArrayOf(0, 2, 3, 2, 1, 2, 3, 2))) }
        for (c in chords) {
            val pcs = c.cents.map { s.tonic + it / 100.0 }
            // The nearest of all close positions keeps the inner voices still.
            val all = ArrayList<List<Double>>()
            for (o in -3..4) for (inv in 0..2) { val v = (0..2).map { i -> pcs[(i + inv) % 3] + 12 * (o + (i + inv) / 3) }.let { x -> var y = x; y = listOf(y[0], y[1].let { t -> var z = t; while (z < y[0]) z += 12; z }, y[2]); listOf(y[0], y[1], y[2].let { t -> var z = t; while (z < y[1]) z += 12; z }) }; if (v[0] >= lo && v[2] <= hi) all.add(v) }
            val v = all.minByOrNull { x -> prev?.let { q -> x.indices.sumOf { abs(x[it] - q[it]) } } ?: abs(x[1] - (lo + hi) / 2) } ?: pcs
            prev = v
            fun put(q: Double, d: Double, y: Double, vel: Double, late: Double = 0.0) { out.add(N(p.role, c.at + q, d, y, vel * dyn, late = late)) }
            when {
                p.sustained || p.role == Role.PAD -> v.forEachIndexed { i, y -> put(0.0, c.dur, y, 0.42, i * 0.008) }
                moving && p.role != Role.PAD -> {
                    val g = if (0.5 * s.qSec < 0.19) 1.0 else 0.5
                    val m = (c.dur / g + 1e-6).toInt()
                    for (i in 0 until m) { val f = figure[i % 8]; val y = if (f < 3) v[f] else v[0] + 12; put(i * g, g * 2.2, y, if (i == 0) 0.52 else if (i % 2 == 0) 0.42 else 0.36) }
                }
                style.accomp == AccompId.SUSTAINED || style.accomp == AccompId.BLOCK_SOFT -> { v.forEachIndexed { i, y -> put(0.0, c.dur, y, 0.46, i * 0.012) }; if (c.dur >= 4 && r.chance(0.5f)) v.drop(1).forEachIndexed { i, y -> put(c.dur / 2, c.dur / 2, y, 0.36, i * 0.012) } }
                else -> {
                    // Struck with the taks, the way a guitar or piano sits inside an iqa'.
                    val cyc = s.iqa.quarters
                    var b = 0.0
                    while (b < c.dur - 0.01) {
                        val offs = s.iqa.taks + (if (style.accomp == AccompId.STRUM_POP && s.level > 0.45) s.iqa.dums.take(1) else emptyList())
                        for (t in offs.sorted()) if (b + t < c.dur) { val down = t % 1.0 == 0.0; (if (down) v else v.reversed()).forEachIndexed { i, y -> put(b + t, 0.42, y, (if (t == s.iqa.taks.last()) 0.5 else 0.42) - 0.02 * i, i * 0.011) } }
                        b += cyc
                    }
                }
            }
        }
    }
}
