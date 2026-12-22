package com.storescore.engine.compose

import com.storescore.engine.model.*
import com.storescore.engine.model.DrumSound.*
import kotlin.math.abs

internal class BassWriter(private val c: SectionContext) {
    private val g = c.groove
    private val v = c.voice(Role.BASS)
    private val rng = c.rng("bass")
    private val theme = c.themeRng("bass")
    private val out = ArrayList<Note>()
    private val vel = 0.6 * c.dynamic
    private var last = Double.NaN
    private val chromatic = c.world == HarmonicWorld.TRIADIC && c.style.harmony in setOf(HarmonyId.JAZZ_FUNCTIONAL, HarmonyId.JAZZ_MODAL, HarmonyId.BLUES_12, HarmonyId.BOSSA, HarmonyId.SOUL_7THS, HarmonyId.FUNK_VAMP, HarmonyId.GOSPEL, HarmonyId.LATIN_MONTUNO, HarmonyId.HOLIDAY, HarmonyId.LOFI_LOOP)

    /** Puts a pitch class near the previous bass note, leaning to the low side of the range. */
    private fun place(cents: Int, near: Double = last): Double {
        val b = c.plan.tonic + cents / 100.0
        var best = fold(b, v.lo, v.hi); var cost = 1e9
        for (o in -5..5) { val x = b + 12 * o; if (x < v.lo - 0.01 || x > v.hi + 0.01) continue; val k = (if (near.isNaN()) 0.0 else abs(x - near)) + (x - v.lo) * 0.22; if (k < cost) { cost = k; best = x } }
        return best
    }
    private fun root(q: Double) = c.harmony.at(q).let { place(it.bass) }
    private fun fifth(q: Double) = c.harmony.at(q).let { ch -> place(ch.root + when { ch.has(ch.root + 700) -> 700; ch.has(ch.root + 600) -> 600; ch.has(ch.root + 500) -> 500; ch.has(ch.root + 800) -> 800; else -> 0 }) }
    private fun third(q: Double) = c.harmony.at(q).let { ch -> place(ch.root + (ch.third ?: ch.tones.getOrElse(1) { 0 })) }
    private fun nextRoot(q: Double): Double = root(minOf(q, c.bodyQ - 0.01))

    private fun put(q: Double, d: Double, p: Double, k: Double = 1.0, art: Articulation = Articulation.NORMAL) {
        if (q >= c.bodyQ - 1e-6 || q < 0) return
        out.add(Note(Role.BASS, q, d, p, vel * k, art)); last = p
    }

    /** The note before a new root: a semitone in jazz and Latin, a scale step elsewhere. */
    private fun lead(target: Double, q: Double): Double {
        if (chromatic && rng.chance(0.6f)) return if (target - 1 >= v.lo && rng.chance(0.65f)) target - 1 else target + 1
        val s = c.mode.nearestStep(target)
        val ch = c.harmony.at(q)
        val lo = c.mode.pitch(s - 1, ch); val hi = c.mode.pitch(s + 1, ch, true)
        return if (lo >= v.lo && (rng.chance(0.55f) || hi > v.hi)) lo else hi
    }

    fun write(): List<Note> {
        val bars = c.plan.bars
        fun st(b: Int) = b * c.barQ
        val thin = c.plan.level < 0.28
        val id = c.style.bass
        when (id) {
            BassId.NONE -> for (p in 0 until c.plan.phrases) { val q = c.phraseStart(p); put(q, minOf(c.phraseQ, 3.5 / c.qSec), root(q), 0.8) }
            BassId.ROOTS_LONG -> for (s in c.harmony.spans) { var q = s.start; while (q < s.end - 0.3) { val e = minOf(s.end, (Math.floor(q / c.barQ + 1e-6) + 1) * c.barQ); put(q, (e - q) * 0.96, if (q > s.start && !thin && rng.chance(0.4f)) fifth(q) else root(q), if (q == s.start) 1.0 else 0.88); q = e } }
            BassId.ROOT_FIFTH -> for (b in 0 until bars) {
                val q = st(b); val m = q + g.split
                put(q, (g.split) * 0.92, root(q))
                if (!thin) { if (c.harmony.index(m) != c.harmony.index(q)) put(m, (c.barQ - g.split) * 0.9, root(m), 0.95) else put(m, (c.barQ - g.split) * 0.85, fifth(m), 0.88) }
                if (b % 4 == 3 && b + 1 < bars && c.barQ - g.split >= 1.5) { out.last().dur -= 0.5; put(q + c.barQ - 0.5, 0.45, lead(nextRoot(st(b + 1)), q + c.barQ - 0.5), 0.8) }
            }
            BassId.WALKING -> walk(1.0, false)
            BassId.BAROQUE_WALK -> walk(if (c.qSec > 0.62) 0.5 else 1.0, true)
            BassId.BOSSA -> for (b in 0 until bars) {
                val q = st(b); val m = q + g.split
                put(q, g.split * 0.72, root(q)); put(m - 0.5, 0.42, if (c.harmony.index(m) != c.harmony.index(q)) lead(root(m), m - 0.5) else fifth(q), 0.82)
                put(m, (c.barQ - g.split) * 0.72, if (c.harmony.index(m) != c.harmony.index(q)) root(m) else fifth(m), 0.92)
                if (b + 1 < bars) put(q + c.barQ - 0.5, 0.42, if (rng.chance(0.6f)) lead(nextRoot(st(b + 1)), q + c.barQ - 0.5) else fifth(m), 0.8)
            }
            BassId.TUMBAO -> for (b in 0 until bars) {
                val q = st(b)
                if (b == 0) put(q, 1.2, root(q))
                put(q + g.split - 0.5, 0.9, if (rng.chance(0.7f)) fifth(q) else third(q), 0.92)
                // The root of the next bar arrives a beat early and is held over the bar line.
                val nx = minOf(q + c.barQ, c.bodyQ - 0.1)
                put(q + c.barQ - 1.0, if (b == bars - 1) 0.9 else 1.0 + g.split - 0.6, root(nx), 1.0)
            }
            BassId.POP_EIGHTHS -> for (b in 0 until bars) {
                var k = 0; var q = st(b)
                while (q < st(b) + c.barQ - 1e-6) {
                    val lastTwo = b % 2 == 1 && b + 1 < bars && st(b) + c.barQ - q <= 0.5 + 1e-6
                    val tail = b % 4 == 3 && !lastTwo && !thin && st(b) + c.barQ - q <= 1.5 + 1e-6
                    put(q, 0.42, if (lastTwo) lead(nextRoot(st(b + 1)), q) else if (tail) fifth(q) else root(q), if (g.strength(q - st(b)) > 0.7) 1.0 else if (k % 2 == 0) 0.86 else 0.76)
                    q += if (thin) 1.0 else 0.5; k++
                }
            }
            BassId.SYNCOPATED -> {
                val pats = listOf(doubleArrayOf(0.0, 1.5, 2.5, 3.5), doubleArrayOf(0.0, 0.75, 2.5), doubleArrayOf(0.0, 1.75, 2.0, 3.5), doubleArrayOf(0.0, 1.5, 3.0))
                val own = g.barQ == 4.0 && Profiles.segments(g, 0.0, 4.0).map { it.second - it.first } == listOf(1.5, 1.5, 1.0)
                // A 3+3+2 dance owns the bass: its groups are the pattern.
                val use = if (own) listOf(doubleArrayOf(0.0, 1.5, 3.0), doubleArrayOf(0.0, 1.0, 1.5, 3.0), doubleArrayOf(0.0, 1.5, 3.0, 3.5), doubleArrayOf(0.0, 1.5, 2.5, 3.0)) else pats
                val pa = theme.pick(use); val pb = theme.pick(use)
                for (b in 0 until bars) {
                    val pat = (if (b % 4 == 3) pb else pa).map { if (c.barQ == 4.0) it else Math.round(it * c.barQ / 4 * 2) / 2.0 }.distinct().filter { it < c.barQ - 1e-6 }
                    for ((i, x) in pat.withIndex()) {
                        val q = st(b) + x; val e = pat.getOrNull(i + 1) ?: c.barQ
                        val p = if (i == 0) root(q) else if (i == pat.size - 1 && b + 1 < bars && c.harmony.index(q) != c.harmony.index(st(b + 1)) && x >= c.barQ - 1) nextRoot(st(b + 1)) else if (i % 2 == 1) root(q) else if (rng.chance(0.5f)) fifth(q) else root(q)
                        put(q, minOf((e - x) * 0.85, 1.5), p, if (i == 0) 1.0 else 0.86)
                    }
                }
            }
            BassId.OCTAVES -> for (b in 0 until bars) {
                var k = 0; var q = st(b)
                while (q < st(b) + c.barQ - 1e-6) {
                    val r = place(c.harmony.at(q).bass, v.lo + 5)
                    val turn = b % 4 == 3 && b + 1 < bars && st(b) + c.barQ - q <= 1.0 + 1e-6
                    put(q, 0.38, if (turn) (if (k % 2 == 0) fifth(q) else lead(place(c.harmony.at(st(b + 1)).bass, v.lo + 5), q)) else if (k % 2 == 0) r else r + 12, if (k % 2 == 0) 1.0 else 0.78, Articulation.STACCATO)
                    q += 0.5; k++
                }
            }
            BassId.HOUSE_OFFBEAT -> for (b in 0 until bars) {
                var q = st(b) + 0.5; var k = 0
                while (q < st(b) + c.barQ - 1e-6) { put(q, 0.4, if (k == 3 && b % 2 == 1) fifth(q) else root(q), if (k % 2 == 0) 0.96 else 0.9); if (b % 2 == 1 && k == 2) put(q + 0.25, 0.2, place(c.harmony.at(q).bass) + (if (last + 12 <= v.hi + 3) 12 else 0), 0.7); q += 1.0; k++ }
                if (b == 0) put(0.0, 0.4, root(0.0), 0.9)
            }
            BassId.REGGAE -> {
                val pats = listOf(
                    listOf(1.0 to 0, 1.5 to 0, 2.0 to 1, 3.0 to 2, 3.5 to 1), listOf(0.0 to 0, 1.5 to 0, 2.0 to 1, 2.5 to 2), listOf(0.5 to 0, 1.0 to 0, 2.0 to 2, 3.0 to 1), listOf(1.0 to 0, 2.0 to 0, 2.5 to 1, 3.0 to 2),
                )
                val pa = theme.pick(pats); val pb = theme.pick(pats)
                for (b in 0 until bars) for ((x, d) in if (b % 2 == 0) pa else pb) { if (x >= c.barQ) continue; val q = st(b) + x; put(q, if (x == 2.0) 0.9 else 0.45, when (d) { 0 -> root(q); 1 -> third(q); else -> fifth(q) }, if (x == 2.0) 1.05 else 0.9) }
            }
            BassId.FUNK -> {
                val pats = listOf(intArrayOf(0, 3, 6, 10, 14), intArrayOf(0, 2, 7, 10, 13), intArrayOf(0, 6, 7, 11, 14), intArrayOf(0, 3, 8, 11, 15))
                val pa = theme.pick(pats); val pb = theme.pick(pats)
                for (b in 0 until bars) for ((i, k) in (if (b % 2 == 0) pa else pb).withIndex()) {
                    if (k >= g.steps || (thin && i % 2 == 1)) continue
                    val q = st(b) + k * 0.25
                    val r = place(c.harmony.at(q).bass, v.lo + 5)
                    val p = when (i) { 0 -> r; 1 -> r; 2 -> if (r + 12 <= v.hi + 2) r + 12 else r; 3 -> c.harmony.at(q).let { ch -> place(ch.root + (ch.seventh ?: 700), r) }; else -> if (b + 1 < bars) lead(nextRoot(st(b + 1)), q) else r }
                    put(q, if (i == 0) 0.6 else 0.22, p, if (i == 0) 1.08 else if (i == 2) 0.9 else 0.78, if (i == 0) Articulation.NORMAL else Articulation.STACCATO)
                }
            }
            BassId.PEDAL -> {
                val pedal = if (c.plan.theme == 'B' && c.world != HarmonicWorld.STACKED && c.mode.inScale(700)) 700 else 0
                val still = g.id == RhythmId.NONE || g.id == RhythmId.NONE_3 || g.id == RhythmId.RUBATO || thin || c.style.melody == MelodyId.AMBIENT_TONES
                val shape = theme.nextInt(3)
                for (b in 0 until bars) {
                    val q = st(b); val r = place(pedal, v.lo + 5)
                    val e = q + c.barQ; val m = q + g.split
                    val high = if (r + 12 <= v.hi + 1) r + 12 else place(c.harmony.at(q).pcs.last(), r + 5)
                    if (still) { put(q, c.barQ * 0.95, r, if (b % 2 == 0) 0.95 else 0.85); if (!thin && b % 4 == 3) { out.last().dur = g.split * 0.95; put(m, (c.barQ - g.split) * 0.9, high, 0.75) }; continue }
                    when ((b + shape) % 4) {
                        0 -> put(q, c.barQ * 0.95, r)
                        1 -> { put(q, g.split * 0.95, r, 0.95); put(m, (c.barQ - g.split) * 0.9, high, 0.76) }
                        2 -> { put(q, g.split * 0.75, r, 0.95); put(m - 0.5, 0.45, r, 0.7); put(m, (c.barQ - g.split) * 0.9, r, 0.85) }
                        else -> { put(q, g.split * 0.95, r, 0.95); if (b + 1 < bars) home(e, r, m) else put(m, (c.barQ - g.split) * 0.9, high, 0.75) }
                    }
                }
            }
            BassId.OOM -> for (b in 0 until bars) {
                val seg = Profiles.segments(g, st(b), st(b) + c.barQ)
                for ((i, s) in seg.withIndex()) {
                    val alt = (if (seg.size == 1) b else i) % 2 == 1 && c.harmony.index(s.first) == c.harmony.index(maxOf(0.0, s.first - 0.5))
                    if (s.second - s.first == 2.0 && g.id.beats == 2) { put(s.first, 0.7, root(s.first)); put(s.first + 1, 0.7, fifth(s.first + 1), 0.88) }
                    else put(s.first, minOf(0.8, s.second - s.first), if (alt) fifth(s.first) else root(s.first), if (i == 0) 1.0 else 0.9)
                }
                if (b % 4 == 3 && b + 1 < bars && rng.chance(0.6f)) put(st(b) + c.barQ - 0.5, 0.4, lead(nextRoot(st(b + 1)), st(b) + c.barQ - 0.5), 0.75)
            }
            BassId.SUB_SPARSE -> for (b in 0 until bars) {
                val q = st(b)
                if (b % 2 == 0 || c.harmony.index(q) != c.harmony.index(maxOf(0.0, q - 0.1))) put(q, minOf(c.barQ * 0.8, 2.6 / c.qSec), root(q))
                if (b % 2 == 1 && !thin && rng.chance(0.6f)) put(q + c.barQ - g.split * 0.75, 0.7, if (rng.chance(0.5f)) fifth(q) else root(q), 0.8)
            }
            BassId.EASTERN_OSTINATO -> eastern()
            BassId.ARCO_LINE -> arco()
        }
        for (i in 0 until out.size - 1) if (out[i].at + out[i].dur > out[i + 1].at) out[i].dur = maxOf(0.1, out[i + 1].at - out[i].at - 0.02)
        return out
    }

    /** One note per beat, aiming at the next root. Chord tones on strong beats, a leading note at the end. */
    private fun walk(unit: Double, diatonic: Boolean) {
        val u = if (g.id.unit == 8) (if (g.compound && !diatonic) 1.5 else 0.5) else unit
        val spans = c.harmony.spans
        for ((si, s) in spans.withIndex()) {
            var q = s.start
            while (q < s.end - 1e-6) {
                val e = minOf(s.end, (Math.floor(q / c.barQ + 1e-6) + 1) * c.barQ).let { if (s.end - it < 1e-6) s.end else it }
                val n = maxOf(1, Math.round((e - q) / u).toInt())
                val start = if (q == s.start || rng.chance(0.4f)) root(q) else if (rng.chance(0.5f)) third(q) else fifth(q)
                put(q, u * 0.9, start)
                val target = if (e >= c.bodyQ - 0.01) place(0, start) else place(c.harmony.at(e).bass, start + (if (rng.chance(0.5f)) 4 else -4))
                var cur = start; var before = Double.NaN
                // A line of four or more notes first heads for a turning point, so it travels instead of hovering.
                val turnAt = if (n >= 4) n / 2 else 0
                val turn = if (start - v.lo < 5 || (start + 7 <= v.hi && rng.chance(0.55f))) start + rng.range(4, 8) else start - rng.range(3, 7)
                for (i in 1 until n) {
                    val at = q + i * u
                    val left = n - i
                    val p = if (left == 1) (if (diatonic) scaleBefore(target, cur, at) else lead(target, at).let { if (abs(it - cur) < 0.1) (if (it < target) target + 1 else maxOf(v.lo, target - 1)) else it }) else {
                        val ideal = if (i < turnAt) cur + (turn - cur) / (turnAt - i + 1) * 1.2 else cur + (target - cur) / left
                        val ch = s.chord
                        val lo = c.mode.nearestStep(cur) - 4
                        (lo..lo + 8).map { c.mode.pitch(it, ch) }.filter { it in v.lo - 0.01..v.hi + 0.01 && abs(it - cur) > 0.4 && !(abs(it - before) < 0.1 && n > 3) }.let { l -> l.ifEmpty { listOf(cur) } }
                            .minByOrNull { x -> abs(x - ideal) * 0.5 + abs(x - cur) * (if (diatonic) 0.5 else 0.2) + (if (ch.has(c.mode.centsOf(x))) 0.0 else if (i % 2 == 0) 2.0 else 0.6) + rng.nextDouble() * 1.8 } ?: cur
                    }
                    put(at, u * 0.9, p, if (i % 2 == 0) 0.95 else 0.88)
                    // The occasional skipped eighth keeps a walking line from marching.
                    if (!diatonic && !g.compound && g.id.unit == 4 && left > 1 && rng.chance(0.07f + 0.08f * c.style.energy)) { out.last().dur = 0.4; put(at + 0.5, 0.35, p, 0.62) }
                    before = cur; cur = p
                }
                q = e
            }
            if (si > 2000) return
        }
    }

    private fun scaleBefore(target: Double, cur: Double, q: Double): Double {
        val s = c.mode.nearestStep(target); val ch = c.harmony.at(q)
        val a = c.mode.pitch(s - 1, ch); val b = c.mode.pitch(s + 1, ch)
        val best = if (abs(a - cur) < abs(b - cur) && abs(a - cur) > 0.3) a else if (abs(b - cur) > 0.3) b else a
        return if (best < v.lo) b else if (best > v.hi) a else best
    }

    /** Walks into [r] at [e] by step, from below or from above, starting no earlier than [from]. */
    private fun home(e: Double, r: Double, from: Double) {
        val n = minOf(3, ((e - from) / 0.5 + 1e-6).toInt())
        val st = c.mode.nearestStep(r)
        val up = c.mode.pitch(st - n) >= v.lo - 0.01 && rng.chance(0.65f)
        for (i in n downTo 1) put(e - i * 0.5, 0.45, c.mode.pitch(if (up) st - i else st + i, null, !up).let { if (it > v.hi) it - 12 else it }, 0.72 + 0.05 * (n - i))
    }

    /**
     * The bass speaks with the dums and answers on the teks: octave, ghammaz, or the note under the tonic.
     * Which teks it takes changes from half phrase to half phrase, and every fourth bar walks into the next ground.
     */
    private fun eastern() {
        val dums = g.a.lines.firstOrNull { it.sound == DUM } ?: g.a.lines.firstOrNull { it.sound == BENDIR_DUM || it.sound == DAVUL_DUM || it.sound == KICK || it.sound == KICK_SOFT || it.sound == CAJON_BASS } ?: g.a.lines.first()
        val teks = g.a.lines.firstOrNull { it.sound == TEK || it.sound == BENDIR_TAK || it.sound == DAVUL_TEK || it.sound == SNARE || it.sound == RIM }
        val hits = (dums.hits.indices.filter { dums.hits[it] >= 5 }.map { it to 0 } + (teks?.hits?.indices?.filter { teks.hits[it] >= 6 }?.map { it to 1 } ?: emptyList())).sortedBy { it.first }.distinctBy { it.first }
        // Two patterns belong to the theme, a third one to this section alone.
        val use = List(3) { i -> BooleanArray(g.steps) { (if (i < 2) theme else rng).chance(if (i == 0) 0.45f else 0.7f) } }
        val answers = List(3) { i -> IntArray(4) { (if (i < 2) theme else rng).nextInt(4) } }
        val busy = c.plan.level > 0.3
        val period = if (c.barQ * c.qSec < 1.3) 8 else 4
        for (b in 0 until c.plan.bars) {
            val sel = when { b % 4 < 2 -> 0; b % 8 < 4 -> 1; else -> 2 }
            val walk = busy && b % period == period - 1 && b + 1 < c.plan.bars
            val end = (b + 1) * c.barQ
            val walkFrom = if (walk) end - minOf(1.5, c.barQ / 2) else end
            for ((i, h) in hits.withIndex()) {
                if (h.second == 1 && !(use[sel][h.first] && busy)) continue
                val q = b * c.barQ + h.first * 0.25
                if (q >= walkFrom - 1e-6) continue
                val e = minOf(walkFrom, b * c.barQ + (hits.getOrNull(i + 1)?.first ?: g.steps) * 0.25)
                val r = place(c.harmony.at(q).root, v.lo + 6)
                val below = c.mode.pitch(c.mode.nearestStep(r) - 1, null, true)
                val octave = if (r + 12 <= v.hi + 1) r + 12 else if (r - 12 >= v.lo) r - 12 else fifth(q)
                val p = if (h.second == 0) (if (h.first > 0 && b % 4 == 1 && busy && answers[sel][0] == 2) octave else r) else when (answers[sel][i % 4]) { 0 -> fifth(q); 1 -> if (below >= v.lo) below else fifth(q); 2 -> octave; else -> r }
                put(q, minOf(e - q, 1.6) * 0.88, p, if (h.first == 0) 1.0 else if (h.second == 0) 0.93 else 0.78)
            }
            if (walk) home(end, place(c.harmony.at(minOf(end, c.bodyQ - 0.01)).root, v.lo + 6), walkFrom)
        }
    }

    /** A bowed line: long notes, mostly by step, free to take the third or fifth of the chord when that is nearer. */
    private fun arco() {
        for ((i, s) in c.harmony.spans.withIndex()) {
            val r = place(s.chord.bass)
            val cands = listOf(r, place(s.chord.root + (s.chord.third ?: 0)), r)
            val first = if (i == 0 || last.isNaN() || abs(r - last) <= 5.1 || i == c.harmony.spans.size - 1) r else cands.minByOrNull { abs(it - last) + (if (it == r) 0.0 else 2.5) }!!
            val long = s.dur * c.qSec > 2.4 && i + 1 < c.harmony.spans.size
            if (!long) { put(s.start, s.dur * 0.98, first, 0.92, Articulation.LEGATO); continue }
            val bars = maxOf(1, Math.round(s.dur / c.barQ).toInt())
            val turn = if (bars > 1) s.end - c.barQ + g.split else s.start + (if (s.dur > g.split + 0.4) g.split else s.dur / 2)
            var q = s.start
            while (turn - q > 6.0 / c.qSec) { val e = q + c.barQ * 2; if (e >= turn) break; put(q, (e - q) * 0.98, first, 0.9, Articulation.LEGATO); q = e }
            put(q, (turn - q) * 0.98, first, 0.92, Articulation.LEGATO)
            val target = place(c.harmony.spans[i + 1].chord.bass)
            put(turn, (s.end - turn) * 0.98, scaleBefore(target, first, turn), 0.82, Articulation.LEGATO)
        }
    }
}
