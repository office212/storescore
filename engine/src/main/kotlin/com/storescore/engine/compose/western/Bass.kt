package com.storescore.engine.compose.western

import com.storescore.engine.compose.Chord
import com.storescore.engine.compose.DrumPattern
import com.storescore.engine.compose.HarmonicWorld
import com.storescore.engine.compose.Kind
import com.storescore.engine.compose.Note
import com.storescore.engine.compose.Voice
import com.storescore.engine.compose.fold
import com.storescore.engine.compose.mod
import com.storescore.engine.model.*
import com.storescore.engine.model.BassId.*
import kotlin.math.abs

/** The bass knows where the harmony is going and gets there on time. */
internal class Bass(private val c: Stage, private val role: Role = Role.BASS) {
    private val v = if (role == Role.BASS) c.band.register(role) else c.band.of(role).voice.let { Voice(it.lo, minOf(it.hi, it.lo + 19), it.breathes, it.decays, it.tremolo) }
    private val rng = c.rng("bass"); private val habit = c.themeRng("bass")
    private val out = ArrayList<Note>()
    private val start = c.from(role)
    private var last = v.lo + 7

    private fun put(q: Double, d: Double, p: Double, vel: Double, art: Articulation = Articulation.NORMAL) {
        if (q < start - 1e-6 || q >= c.bodyQ - 0.05) return
        out.add(Note(role, q, minOf(d, c.bodyQ - q), p, (vel * c.dynamic).coerceIn(0.05, 0.98), art)); last = p
    }
    private fun at(pc: Int, near: Double = last): Double { val x = c.s.tonic + pc / 100.0; return (-4..3).map { x + it * 12 }.filter { it >= v.lo - 0.01 && it <= v.hi + 0.01 }.minByOrNull { abs(it - near) + (if (it < v.lo + 2) 1.0 else 0.0) } ?: fold(x, v.lo, v.hi) }
    private fun root(ch: Chord, near: Double = last * 0.6 + (v.lo + 6) * 0.4) = at(ch.bass, near)
    private fun fifth(ch: Chord, r: Double): Double { val t = if (700 in ch.tones) 700 else ch.tones.firstOrNull { it in 600..800 } ?: ch.tones.firstOrNull { it == 500 } ?: 1200; val x = c.s.tonic + (ch.root + t) / 100.0; val below = fold(x, r - 11.5, r - 0.5); val above = fold(x, r + 0.5, r + 12.5); return if (below >= v.lo + 0.0 && (r - v.lo > 6 || above > v.hi)) below else if (above <= v.hi + 1) above else r }
    private fun next(q: Double): Chord = c.chart.next(q) ?: (c.s.next?.let { null } ?: c.home)
    private fun end(q: Double) = c.chart.spans[c.chart.index(q)].end

    /** One note that leads into [goal]: from a step above or below, or its dominant. */
    private fun approach(from: Double, goal: Double, ch: Chord, colour: Boolean): Double {
        val cand = ArrayList<Pair<Double, Double>>()
        for (d in listOf(-1.0, 1.0, -2.0, 2.0)) {
            val x = goal + d; if (x < v.lo - 0.01 || x > v.hi + 0.01) continue
            val pc = mod(Math.round((x - c.s.tonic) * 100).toInt(), 1200)
            val inside = c.mode.inScale(pc) || ch.has(pc)
            if (!inside && (!colour || abs(d) > 1.5)) continue
            cand.add(x to abs(x - from) * 0.25 + (if (inside) 0.0 else 0.35) + (if (x == from) 2.0 else 0.0) + rng.nextDouble() * 0.7)
        }
        for (x in listOf(goal + 7, goal - 5)) if (x in v.lo..v.hi) { val pc = mod(Math.round((x - c.s.tonic) * 100).toInt(), 1200); if (c.mode.inScale(pc)) cand.add(x to abs(x - from) * 0.25 + 0.8 + rng.nextDouble() * 0.7) }
        return cand.minByOrNull { it.second }?.first ?: from
    }

    fun write(): List<Note> {
        val id = when {
            c.plan.world == HarmonicWorld.MONODIC -> if (c.style.bass == EASTERN_OSTINATO || c.style.bass == ROOT_FIFTH) EASTERN_OSTINATO else PEDAL
            c.s.still || c.s.texture == com.storescore.engine.compose.Texture.CHORALE -> ROOTS_LONG
            c.clock.metre == Metre.ODD -> if (c.style.bass == PEDAL || c.style.bass == ROOTS_LONG || c.style.bass == SUB_SPARSE || c.style.bass == ARCO_LINE) c.style.bass else EASTERN_OSTINATO
            c.style.bass == WALKING && (c.s.kind == Kind.INTRO || c.level < 0.5 && c.s.kind != Kind.SOLO) && c.clock.metre == Metre.QUAD && c.barQ == 4.0 -> ROOT_FIFTH
            else -> c.style.bass
        }
        // A bass player who has the stage keeps time while he is not singing.
        when (if (role == Role.BASS) id else if (c.clock.swung && c.clock.metre == Metre.QUAD) WALKING else if (id == NONE || id == ROOTS_LONG || id == PEDAL || id == SUB_SPARSE) ROOT_FIFTH else id) {
            NONE, ROOTS_LONG -> long(0.56)
            SUB_SPARSE -> sparse(0.6)
            PEDAL -> pedal()
            ROOT_FIFTH, OOM -> two(id)
            WALKING -> walk(1.0)
            BAROQUE_WALK -> walk(if (c.qSec > 0.62) 0.5 else 1.0, baroque = true)
            ARCO_LINE -> arco()
            BOSSA -> bossa()
            TUMBAO -> tumbao()
            POP_EIGHTHS, OCTAVES -> eighths(id)
            SYNCOPATED, FUNK -> locked(id)
            HOUSE_OFFBEAT -> offbeat()
            REGGAE -> reggae()
            EASTERN_OSTINATO -> ostinato()
        }
        return out
    }

    private inline fun bars(block: (Double, Double, Int) -> Unit) {
        var q = 0.0; var i = 0
        while (q < c.bodyQ - 0.05) { val e = minOf(q + c.barQ, c.bodyQ); block(q, e, i++); q = e }
    }

    private fun long(vel: Double) {
        for (s in c.chart.spans) {
            var q = s.at
            while (q < s.end - 0.05) {
                val d = minOf(s.end - q, maxOf(c.barQ, Math.floor(5.0 / c.qSec / c.barQ) * c.barQ))
                val r = root(s.chord)
                val lead = c.level > 0.45 && d >= c.barQ - 0.01 && q + d >= s.end - 0.01 && !c.s.still && d * c.qSec > 1.8 && rng.chance(0.4f)
                val tail = if (c.clock.metre == Metre.COMPOUND) 0.5 else 1.0
                put(q, (if (lead) d - tail else d) * 0.97, r, vel)
                if (lead) { val g = root(next(q)); put(s.end - tail, tail * 0.95, approach(r, g, s.chord, false), vel * 0.82) }
                q += d
            }
        }
    }

    private fun sparse(vel: Double) = bars { b, e, i ->
        val ch = c.chart.at(b); val r = root(ch)
        val kick = c.groove.a.lines.filter { it.sound == DrumSound.KICK || it.sound == DrumSound.KICK_SOFT }.flatMap { l -> l.hits.indices.filter { l.hits[it] >= 6 } }.map { it * 0.25 }.filter { it > 0 }.maxOrNull()
        val change = c.chart.spans.firstOrNull { it.at > b + 0.1 && it.at < e - 0.1 }
        if (change != null) { put(b, change.at - b - 0.1, r, vel); put(change.at, e - change.at - 0.05, root(change.chord), vel * 0.95) }
        else if (kick != null && c.level > 0.35) { put(b, kick - 0.15, r, vel); put(b + kick, e - b - kick - 0.05, if (i % 2 == 1) fifth(ch, r) else r, vel * 0.86) } else put(b, (e - b) * 0.95, r, vel)
    }

    private fun pedal() {
        // Whatever moves above, the ground stays; only a contrasting section may lift it.
        val hold = maxOf(c.barQ, Math.floor(8.0 / c.qSec / c.barQ) * c.barQ)
        var q = 0.0
        while (q < c.bodyQ - 0.05) {
            val ch = c.chart.at(q); val e = minOf(q + hold, c.bodyQ, if (c.plan.world == HarmonicWorld.MONODIC) end(q) else 1e9)
            val free = c.plan.world == HarmonicWorld.MONODIC || c.s.theme != 'A' || c.s.final && q > c.bodyQ - c.unitQ - 0.1
            val x = if (free) root(ch) else c.home.let { h -> val clash = ch.pcs.any { p -> mod(h.root - p, 1200) in 60..140 }; if (clash) root(ch) else root(h) }
            put(q, (e - q) * 0.98, x, 0.5, Articulation.LEGATO); q = e
        }
    }

    private fun two(id: BassId) = bars { b, e, i ->
        val ch = c.chart.at(b); val r = root(ch)
        val oom = id == OOM
        val vel = 0.6
        when {
            c.clock.metre == Metre.TRIPLE -> {
                val turn = end(b) - e < 0.1
                put(b, if (oom) 0.9 else 1.9, if (i % 2 == 1 && c.chart.index(b) == c.chart.index(maxOf(0.0, b - 1))) fifth(ch, r) else r, vel)
                if (!oom && turn && c.level > 0.4 && rng.chance(0.5f)) put(b + 2, 0.95, approach(last, root(next(b)), ch, c.clock.swung), vel * 0.82)
            }
            c.clock.metre == Metre.COMPOUND -> for ((k, s) in c.groove.starts.withIndex()) { val q = b + s; if (q >= e - 0.05) continue; val h = c.chart.at(q); val rr = root(h); put(q, 1.4, if (k % 2 == 0 || q - 0.01 < c.chart.spans[c.chart.index(q)].at) rr else fifth(h, rr), vel * (if (k == 0) 1.0 else 0.88)) }
            else -> {
                val half = (e - b) / 2
                val m = c.chart.at(b + half); val same = m === ch
                val leads = c.level > 0.25 && !oom && end(b + half) - e < 0.1 && rng.chance(if (c.clock.swung) 0.55f else 0.35f)
                put(b, if (oom) minOf(0.8, half * 0.8) else half * 0.94, r, vel)
                val f = if (same) fifth(m, r) else root(m)
                val d = if (c.clock.swung || half < 1.5) 1.0 else 0.5
                put(b + half, if (oom) minOf(0.8, half * 0.8) else (if (leads && half > 1.4) half - d else half) * 0.94, f, vel * 0.9)
                if (leads && half > 1.4) put(e - d, d * 0.9, approach(f, root(next(b + half), f), m, c.clock.swung), vel * 0.8)
            }
        }
    }

    /** Step by step towards the next root, touching the chord on the way. */
    private fun walk(step: Double, baroque: Boolean = false) {
        val g = c.clock.metre.let { if (it == Metre.COMPOUND) 0.5 else step }
        val spans = c.chart.spans
        var x = root(spans[0].chord, v.lo + 7)
        var up = rng.chance(0.5f)
        for ((si, s) in spans.withIndex()) {
            // Long chords are walked bar by bar, so the root keeps coming back.
            var a = s.at
            while (a < s.end - 0.05) {
                val e = minOf(s.end, a + maxOf(c.barQ, 2.0))
                val inner = e < s.end - 0.05
                val goalChord = if (inner) s.chord else spans.getOrNull(si + 1)?.chord ?: c.s.next?.let { s.chord } ?: c.home
                val n = maxOf(1, Math.round((e - a) / g).toInt())
                if (x < v.lo + 3) up = true else if (x > v.hi - 4) up = false
                val goal = if (inner) (if (up) at(s.chord.tones.getOrElse(1) { 0 } + s.chord.root, x + 5) else at(s.chord.root + (s.chord.tones.getOrElse(2) { 700 }), x - 5)).let { if (it == x) at(s.chord.root, x + (if (up) 7 else -7)) else it } else at(goalChord.bass, x + (if (up) 5 else -5))
                val path = path(x, goal, n, s.chord, !baroque && c.style.color > 0.2f)
                for (k in 0 until n) {
                    val q = a + k * g
                    put(q, g * (if (baroque) 0.9 else 0.96), path[k], 0.56 + (if (k % 2 == 0) 0.05 else 0.0) + (if (c.s.kind == Kind.SOLO) 0.03 else 0.0))
                    // A skipped note now and then lifts the beat.
                    if (!baroque && c.clock.swung && c.level > 0.6 && k == n - 2 && rng.chance(0.14f)) put(q + 0.5, 0.4, path[k], 0.4)
                }
                if (goal != x) up = goal > x
                if (rng.chance(0.35f)) up = !up
                x = goal; a = e
            }
        }
    }

    /** Best line of [n] notes from [a] that arrives at [b] on the following beat. */
    private fun path(a: Double, b: Double, n: Int, ch: Chord, colour: Boolean): DoubleArray {
        val out = DoubleArray(n); out[0] = a
        if (n == 1) return out
        val lo = v.lo.toInt(); val m = (v.hi - v.lo).toInt() + 1
        val frac = c.s.tonic - Math.floor(c.s.tonic)
        fun p(i: Int) = lo + i + frac
        val cost = Array(n) { DoubleArray(m) { 1e9 } }; val back = Array(n) { IntArray(m) }
        val noise = Array(n) { DoubleArray(m) { rng.nextDouble() * 0.6 } }
        val s0 = (0 until m).minBy { abs(p(it) - a) }; cost[0][s0] = 0.0
        for (k in 1 until n) for (i in 0 until m) {
            val pc = mod(Math.round((p(i) - c.s.tonic) * 100).toInt(), 1200)
            val chord = ch.has(pc); val scale = chord || c.mode.inScale(pc)
            val strong = k % 2 == 0
            val lastOne = k == n - 1
            var x = noise[k][i]
            if (!scale) { if (!colour || !lastOne || abs(p(i) - b) > 1.1) continue; x += 0.5 }
            if (strong && !chord) x += 1.0 else if (chord && !lastOne) x -= 0.15
            // The root alone is standing still; the line wants to be elsewhere before it comes back.
            if (abs(p(i) - a) < 0.1 && n > 2) x += 0.7
            if (lastOne) { val d = abs(p(i) - b); x += if (d < 0.1) 3.0 else if (d <= 2.1) 0.0 else if (abs(d - 5) < 0.1 || abs(d - 7) < 0.1) 0.7 else 2.0 }
            for (j in 0 until m) {
                if (cost[k - 1][j] > 1e8) continue
                val d = abs(p(i) - p(j))
                val y = cost[k - 1][j] + x + (if (d < 0.1) 2.6 else if (d <= 2.1) 0.0 else if (d <= 4.1) 0.1 else if (d <= 7.1) 0.55 else if (abs(d - 12) < 0.1) 1.6 else 3.0) + abs((p(i) - p(j)) - (b - p(j)) / (n - k + 1)) * 0.12
                if (y < cost[k][i]) { cost[k][i] = y; back[k][i] = j }
            }
        }
        var i = cost[n - 1].indices.minBy { cost[n - 1][it] }
        for (k in n - 1 downTo 0) { out[k] = p(i); i = back[k][i] }
        out[0] = a
        return out
    }

    /** A cello's bass line: half notes that sing, moving in steps when they can. */
    private fun arco() {
        val spans = c.chart.spans
        for ((i, s) in spans.withIndex()) {
            val r = root(s.chord, last)
            val nx = spans.getOrNull(i + 1)?.chord
            val beat = if (c.clock.metre == Metre.COMPOUND) 1.5 else if (c.clock.metre == Metre.TRIPLE) 3.0 else 2.0
            val n = maxOf(1, Math.round(s.dur / beat).toInt())
            val d = s.dur / n
            if (n == 1 || nx == null) { for (k in 0 until n) put(s.at + k * d, d * 0.97, if (k % 2 == 0) r else fifth(s.chord, r), 0.52, if (k > 0) Articulation.LEGATO else Articulation.NORMAL); continue }
            val g = at(nx.bass, r)
            val p = path(r, g, n, s.chord, false)
            for (k in 0 until n) put(s.at + k * d, d * 0.97, p[k], 0.52, if (k > 0) Articulation.LEGATO else Articulation.NORMAL)
        }
    }

    /** Root and fifth in dotted pairs, never the same bar for long: it holds back at phrase ends and steps into every new root. */
    private fun bossa() {
        val s = c.clock.stretch.toDouble()
        val cell = if (s == 2.0) 4.0 else 2.0
        val k = cell / 4; val shape = habit.nextInt(3)
        var b = 0.0; var i = 0
        while (b < c.bodyQ - 0.05) {
            val ch = c.chart.at(b); val r = root(ch); val e = minOf(b + cell, c.bodyQ); val half = b + 2 * k
            val m = c.chart.at(minOf(half, e - 0.01)); val split = m !== ch
            val into = c.chart.spans.any { abs(it.at - e) < 0.01 } || e >= c.bodyQ - 0.01
            val rest = ((e - c.introQ) / (c.unitQ * c.clock.phraseUnits)).let { abs(it - Math.round(it)) < 1e-6 }
            val kind = if (rest && c.level < 0.75) 3 else if (split) 0 else (i + shape) % 4
            when (kind) {
                3 -> put(b, 1.9 * k, r, 0.58) // one long root lets the phrase breathe
                2 -> put(b, 1.45 * k, r, 0.6)
                else -> { put(b, 1.4 * k, r, 0.6); if (b + 1.5 * k < e) put(b + 1.5 * k, 0.45 * k, if (split) approach(r, root(m, r), ch, true) else if (kind == 1) r else fifth(ch, r), 0.44) }
            }
            val r2 = if (split) root(m, r) else if (kind == 1 && ch.third != null && i % 8 == 5) at(ch.root + ch.third!!, r + 4) else fifth(ch, r)
            if (half < e) {
                val lead = into && kind != 3 || into && c.level > 0.5
                put(half, (if (lead) 1.4 else 1.9) * k, r2, 0.56)
                if (half + 1.5 * k < e) {
                    if (lead) { val g = root(if (e >= c.bodyQ - 0.01) next(c.bodyQ - 0.01) else c.chart.at(e + 0.01), r2); put(half + 1.5 * k, 0.45 * k, if (rng.chance(0.62f)) approach(r2, g, m, true) else g, 0.46) }
                    else if (kind == 0) put(half + 1.5 * k, 0.45 * k, r, 0.42)
                }
            }
            b = e; i++
        }
    }

    /** The Cuban bass: it lands on the last beat with the next chord and lets the one go by. */
    private fun tumbao() = bars { b, e, _ ->
        val ch = c.chart.at(b); val r = root(ch); val half = (e - b) / 2; val m = c.chart.at(b + half)
        if (b == 0.0 || end(b - 0.6) > b + 0.1 && c.chart.spans.none { abs(it.at - b) < 0.1 }) put(b, 0.9, r, 0.55)
        put(b + half - 0.5, 1.3, fifth(m, root(m)), 0.6)
        val n = if (end(b + half) - e < 0.1) next(b + half) else m
        put(e - 1, 1.9.coerceAtMost(c.bodyQ - e + 1), root(n), 0.62)
    }

    private fun eighths(id: BassId) = bars { b, e, i ->
        var q = b
        while (q < e - 0.05) {
            val ch = c.chart.at(q); val r = root(ch, v.lo + 5)
            val k = Math.round((q - b) * 2).toInt()
            val lead = e - q < 0.6 && end(q) - e < 0.1 && i % 2 == 1
            val x = if (id == OCTAVES) (if (k % 2 == 1 && r + 12 <= v.hi + 5) r + 12 else r) else if (lead) approach(r, root(next(q), v.lo + 5), ch, false) else r
            if (id == OCTAVES || c.level > 0.4 || k % 2 == 0) put(q, if (id == OCTAVES) 0.42 else if (c.level > 0.4) 0.46 else 0.92, x, if (k % 2 == 0) 0.6 else 0.5)
            q += 0.5
        }
    }

    private fun kicks(p: DrumPattern): List<Pair<Double, Int>> = p.lines.filter { it.sound == DrumSound.KICK || it.sound == DrumSound.KICK_SOFT }.flatMap { l -> l.hits.withIndex().filter { it.value >= 4 }.map { it.index * 0.25 * c.clock.stretch to it.value } }.sortedBy { it.first }

    /** Bass and bass drum are one instrument; between their hits the bass adds a word of its own, the same one every other bar. */
    private fun locked(id: BassId) {
        val hits = kicks(c.groove.a).ifEmpty { listOf(0.0 to 9, c.barQ / 2 to 7) }
        val riff = habit.nextInt(4); val spice = habit.nextInt(3)
        bars { b, e, i ->
            val on = hits.map { it.first }.filter { b + it < e - 0.05 }.toMutableList()
            if (on.firstOrNull() != 0.0) on.add(0, 0.0)
            for ((k, h) in on.withIndex()) {
                val q = b + h; val ch = c.chart.at(q); val r = root(ch, v.lo + 6)
                val nx = on.getOrNull(k + 1)?.let { b + it } ?: e
                val x = when { k == 0 -> r; k == on.size - 1 && riff % 2 == 0 && ch.seventh != null && r - 2 >= v.lo -> r + (if (ch.seventh == 1000) -2 else 0); k == 1 && riff > 1 -> fifth(ch, r); else -> r }
                put(q, minOf(nx - q, if (id == FUNK) 0.6 else 1.6) * 0.9, x, if (k == 0) 0.64 else 0.55)
                if (id == FUNK && nx - q >= 0.74 && c.level > 0.4 && rng.chance(0.5f)) { val o = if (r + 12 <= v.hi + 4) r + 12 else fifth(ch, r); put(nx - 0.25, 0.18, o, 0.46, Articulation.STACCATO) }
            }
            if (i % 2 == 1 && end(e - 0.3) - e < 0.1 && b + on.last() < e - 1.2) { // walk into the next chord
                val g = root(next(e - 0.3), v.lo + 6); val ch = c.chart.at(e - 0.3); val y = approach(last, g, ch, true)
                if (spice > 0) put(e - 1, 0.45, fifth(ch, root(ch, v.lo + 6)), 0.48)
                put(e - 0.5, 0.45, y, 0.52)
            }
        }
    }

    private fun offbeat() {
        val style = habit.nextInt(3)
        bars { b, e, i ->
            var q = b
            while (q < e - 0.05) {
                val ch = c.chart.at(q); val r = root(ch, v.lo + 6)
                val beat = Math.round(q - b).toInt()
                if (style == 2 && beat == 0) put(q, 0.4, r, 0.55)
                put(q + 0.5, 0.42, if (style == 1 && beat % 4 == 3 && r + 12 <= v.hi + 4) r + 12 else r, 0.6)
                if (style > 0 && beat % 4 == 1 && c.level > 0.45) put(q + 0.75, 0.2, if (ch.seventh == 1000 && r - 2 >= v.lo) r - 2 else r, 0.45)
                if (i % 4 == 3 && beat % 4 == 3) put(q + 0.75, 0.2, fifth(ch, r), 0.48)
                q += 1
            }
        }
    }

    private fun reggae() {
        val riff = habit.pick(listOf("0:0 0.75:0 1.5:2 2:4", "1:0 1.5:0 2:2 3:4", "0:0 1.5:4 2:2 2.5:0", "0:0 0.5:0 1:2 2:4 3:2", "0.5:0 1:2 1.5:4 2.5:0"))
        val r1 = riff.split(" ").map { it.substringBefore(':').toDouble() to it.substringAfter(':').toInt() }
        bars { b, e, i ->
            for ((k, h) in r1.withIndex()) {
                val q = b + h.first; if (q >= e - 0.05 || i % 4 == 3 && k == r1.size - 1) continue
                val ch = c.chart.at(q); val r = root(ch, v.lo + 5)
                val x = when (h.second) { 0 -> r; 2 -> ch.third?.let { at(ch.root + it, r + 3) } ?: r; else -> fifth(ch, r) }
                put(q, (r1.getOrNull(k + 1)?.first ?: 4.0).minus(h.first).coerceAtMost(1.2) * 0.85, x, 0.62)
            }
        }
    }

    private fun ostinato() {
        val move = habit.nextInt(3)
        bars { b, e, i ->
            for ((k, s) in c.groove.starts.withIndex()) {
                val q = b + s; if (q >= e - 0.05) continue
                val ch = c.chart.at(q); val r = root(ch, v.lo + 6); val w = c.groove.groups[k]
                val x = if (k == 0) r else if (k == c.groove.starts.size - 1 && move > 0 || k % 2 == 1) fifth(ch, r) else r
                put(q, w * 0.9, x, if (k == 0) 0.6 else 0.5)
                if (c.level > 0.5 && w >= 1.5 && k == c.groove.starts.size - 1 && i % 2 == 1) put(q + w - 0.5, 0.45, r, 0.44)
            }
        }
    }
}
