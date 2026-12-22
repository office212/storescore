package com.storescore.engine.compose.western

import com.storescore.engine.compose.mod
import com.storescore.engine.model.Rng
import kotlin.math.abs
import kotlin.math.sign

/**
 * Solos in the languages that improvise. Lines aim: beats land on thirds, sevenths and fifths of the chord of the moment, the notes between run by step,
 * and a note from outside is only ever a semitone away from where it is going. Phrases are short remarks with silence behind them, and a remark that worked is said again.
 */
internal object Improviser {
    val speaks = setOf(Speech.SWING, Speech.BLUES, Speech.FUNK, Speech.LAID, Speech.BOSSA)

    fun solo(c: Stage): List<Tone> {
        val clock = c.clock; val r = c.rng("solo"); val speech = c.plan.speech
        val pool = Cells.pool(clock, speech)
        val units = c.theme.units
        val cap = clock.unitSec * 3.6
        val base = when (speech) { Speech.SWING -> 7.5; Speech.LAID -> 4.0; Speech.BOSSA -> 5.5; else -> 6.0 }
        class N(val q: Double, val d: Double, val unit: Int, val end: Boolean)
        val notes = ArrayList<N>()
        var before: Cell? = null
        for (u in 0 until units) {
            val close = (u + 1) % clock.phraseUnits == 0
            // Remarks grow through the chorus, with a breath after every second one.
            val want = minOf(cap, base * (0.75 + 0.55 * u / units) + r.nextDouble() * 2 - 1)
            val cell = when {
                close -> Cells.pick(if (u == units - 1) pool.full else pool.half, want * 0.8, r)
                before != null && u % 4 == 1 && r.chance(0.5f) -> before
                else -> Cells.pick(if (u % 2 == 1 && r.chance(0.65f)) pool.run else pool.head + pool.run.take(2), want, r, before)
            }
            for (i in 0 until cell.size) notes.add(N(u * clock.unitQ + cell.on[i] * clock.step, cell.len[i] * clock.step, u, close && i == cell.size - 1))
            before = cell
        }
        val chart = c.theme.chart
        val lo = c.theme.low - 300; val hi = c.theme.high + 300
        val m = (hi - lo) / 100 + 1
        val top = lo + (hi - lo) * 0.78
        val k = notes.size
        // Two states of motion: rising and falling.
        var prev = DoubleArray(m * 2) { 0.0 }; val back = Array(k) { IntArray(m * 2) }
        val blue = speech == Speech.BLUES || c.style.scale == com.storescore.engine.model.ScaleId.BLUES
        val fit = Array(k) { DoubleArray(m) }; val outside = Array(k) { BooleanArray(m) }
        for (i in 0 until k) {
            val n = notes[i]; val ch = chart.at(n.q + 0.01); val beat = clock.strength(n.q % clock.unitQ)
            val w = if (beat >= 0.5) 1.0 else 0.35 + 0.15 * minOf(4.0, n.d / clock.step)
            val x = n.q / (units * clock.unitQ)
            // A solo climbs to its height about two thirds through and comes down.
            val aim = lo + (hi - lo) * (0.38 + 0.34 * Math.sin(Math.PI * minOf(1.0, x * 0.8))) + 220 * Math.sin(n.q / clock.unitQ * 2.1 + c.theme.score)
            for (j in 0 until m) {
                val p = lo + j * 100; val pc = mod(p, 1200); val rel = mod(p - ch.root, 1200)
                val chord = ch.has(pc); val scale = c.mode.inScale(pc)
                val rub = !chord && ch.pcs.any { val d = mod(pc - it, 1200); d in 60..140 }
                var e = if (chord) (if (rel in 270..430 || rel in 880..1130) 0.0 else if (rel == 0) 0.28 else 0.12) else if (blue && (pc == 300 || pc == 1000 || pc == 600)) 0.4 else if (scale && !rub) 0.42 else if (scale) 1.1 else { outside[i][j] = true; 1.3 }
                if (n.end) e = if (n.unit == units - 1) (if (pc == 0) 0.0 else if (chord) 0.8 else 3.0) else if (chord) 0.0 else 2.0
                fit[i][j] = e * w * 1.7 + abs(p - aim) / 100.0 * 0.055 + (if (p > top) (p - top) / 100.0 * 0.08 else 0.0) + r.nextDouble() * 0.42
            }
        }
        for (i in 0 until k) {
            val cur = DoubleArray(m * 2) { 1e9 }; val n = notes[i]
            val gap = if (i > 0) n.q - notes[i - 1].q - notes[i - 1].d else 0.0
            val rest = gap > clock.step * 0.9
            for (j in 0 until m) {
                if (i == 0) { cur[j] = fit[0][j]; cur[j + m] = fit[0][j]; continue }
                for (o in 0 until m) {
                    val d = j - o; val ad = abs(d); if (ad > 12) continue
                    var x = when { ad == 0 -> 1.0; ad <= 2 -> 0.0; ad <= 4 -> 0.2; ad <= 5 -> 0.45; ad <= 7 -> 0.6; ad == 12 -> 1.0; else -> 1.5 }
                    if (rest) x *= 0.4
                    // An outside note must lead by a semitone, and has to be approached closely too.
                    if (outside[i - 1][o] && ad != 1) x += 3.0
                    if (outside[i][j] && ad > 2) x += 1.0
                    if (outside[i][j] && (rest || n.d > clock.step * 1.5)) x += 3.0
                    for (s in 0..1) {
                        val v = prev[o + s * m]; val dir = if (s == 0) 1 else -1
                        val turn = d != 0 && d.sign != dir
                        // Lines keep their direction for a while; after a leap they turn back.
                        val y = v + x + (if (ad > 4) (if (turn) 0.0 else 0.35) else if (turn) 0.24 else 0.0) + fit[i][j]
                        val ns = if (d > 0) (if (ad > 4) 1 else 0) else if (d < 0) (if (ad > 4) 0 else 1) else s
                        if (y < cur[j + ns * m]) { cur[j + ns * m] = y; back[i][j + ns * m] = o + s * m }
                    }
                }
            }
            prev = cur
        }
        var st = prev.indices.minBy { prev[it] }
        val out = arrayOfNulls<Tone>(k)
        for (i in k - 1 downTo 0) { val n = notes[i]; out[i] = Tone(n.q, n.d, lo + (st % m) * 100, clock.strength(n.q % clock.unitQ), n.unit, n.end); st = back[i][st] }
        val line = out.map { it!! }
        // Often a player starts from the tune everybody has just heard.
        if (r.chance(0.35f)) { val q = clock.unitQ; val own = c.theme.tones.filter { it.at < q - 1e-6 }; if (own.isNotEmpty() && line.any { it.at >= q }) { val nx = line.first { it.at >= q }.cents; if (abs(own.last().cents - nx) <= 900) return own + line.filter { it.at >= q - 1e-6 } } }
        return line
    }
}
