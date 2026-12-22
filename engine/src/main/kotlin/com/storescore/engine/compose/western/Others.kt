package com.storescore.engine.compose.western

import com.storescore.engine.compose.DrumPattern
import com.storescore.engine.compose.Feel
import com.storescore.engine.compose.HarmonicWorld
import com.storescore.engine.compose.Kind
import com.storescore.engine.compose.Note
import com.storescore.engine.compose.mod
import com.storescore.engine.model.*
import com.storescore.engine.model.DrumSound.*
import kotlin.math.abs

/** The second voice: answers when the tune breathes, long notes under it, or the same words a third lower. */
internal object Answer {
    fun write(c: Stage, role: Role): List<Note> {
        val r = c.rng("answer-$role")
        val tr = c.themeRng("answer-$role")
        val calm = c.style.density < 0.3f || c.plan.speech == Speech.AMBIENT || c.s.still
        val how = when {
            c.tune.isEmpty() -> 2
            c.s.occurrence % 3 == 2 && c.s.manner != Manner.SOLO && c.plan.speech != Speech.AMBIENT && c.s.tune != null -> 1
            calm -> 2
            c.s.manner == Manner.SOLO -> if (r.chance(0.5f)) 2 else 0
            else -> if (tr.chance(0.62f)) 0 else 2
        }
        val from = c.from(role)
        val out = when (how) { 0 -> fills(c, role, r); 1 -> thirds(c, role); else -> guide(c, role) }
        return out.filter { it.at >= from - 1e-6 }
    }

    private fun centre(c: Stage, role: Role): Double {
        val v = c.band.of(role).voice
        val t = if (c.tune.isEmpty()) return c.band.sweet(role) else c.tune.sumOf { it.pitch } / c.tune.size
        return (t - 6).coerceIn(v.lo + 4, v.hi - 4)
    }

    /** Short replies in the gaps, in the rhythm of the theme and on the chord of the moment. */
    private fun fills(c: Stage, role: Role, r: Rng): List<Note> {
        val g = c.clock.step
        val v = c.band.of(role).voice; val mid = centre(c, role)
        val motif = c.theme.motif.takeIf { it.size >= 3 } ?: listOf(0, 1, 2)
        val out = ArrayList<Note>()
        val ends = ArrayList<Pair<Double, Double>>()
        for ((i, n) in c.tune.withIndex()) { val next = c.tune.getOrNull(i + 1)?.at ?: c.bodyQ; val held = n.dur * c.qSec > 1.3; val a = if (held) n.at + maxOf(g * 2, Math.floor(n.dur / g / 2) * g) else n.at + n.dur; ends.add(a to next) }
        if (c.tune.isNotEmpty() && c.tune[0].at > 2) ends.add(0, c.introQ to c.tune[0].at)
        var k = 0
        for ((a0, b) in ends) {
            val a = Math.ceil((a0 - c.introQ) / g - 1e-6) * g + c.introQ
            val room = ((b - a) / g + 1e-6).toInt()
            if (room < 4 || (b - a) * c.qSec < 0.95) continue
            k++
            if (k % 2 == 0 && r.chance(0.45f)) continue
            // A quick word and a longer last note.
            val quick = if (g * c.qSec < 0.17) 2 else 1
            val n = minOf(room / quick - 1, 2 + r.nextInt(3)).coerceAtLeast(2)
            val lead = if (room >= n * quick + 3 && r.chance(0.4f)) 1 else 0
            val end = c.chart.at(a + (lead + (n - 1) * quick) * g)
            val goal = nearest(c, end, mid + r.nextInt(5) - 2)
            val rise = motif.last() >= motif.first()
            val st = c.step(Math.round((goal - c.s.tonic) * 100).toInt(), end)
            for (i in 0 until n) {
                val q = a + (lead + i * quick) * g; val left = n - 1 - i
                val ch = c.chart.at(q)
                val x = c.s.tonic + c.mode.cents(st - (if (rise) left else -left), ch) / 100.0
                val d = if (left == 0) minOf(b - q, 2.2 / c.qSec) * 0.9 else quick * g
                if (x in v.lo - 1..v.hi + 1) out.add(Note(role, q, d, x, (0.46 + 0.03 * i) * c.dynamic, if (i > 0 && !v.decays) Articulation.LEGATO else Articulation.NORMAL))
            }
        }
        // Between replies the voice is not idle for a whole theme: one warm note over the cadence.
        if (out.size < 4) return guide(c, role)
        return out
    }

    private fun nearest(c: Stage, ch: com.storescore.engine.compose.Chord, near: Double): Double = ch.pcs.flatMap { pc -> (0..7).map { c.s.tonic - 24 + pc / 100.0 + it * 12 } }.minBy { abs(it - near) }

    /** Diatonic thirds or sixths below, where the harmony agrees. */
    private fun thirds(c: Stage, role: Role): List<Note> {
        val v = c.band.of(role).voice
        val size = c.mode.size
        val third = if (size >= 7) 2 else if (size == 6) 2 else 1
        val low = c.tune.map { it.pitch }.minOrNull() ?: return emptyList()
        // A companion above the tune would be taken for the tune.
        if (low - 3 < v.lo) return guide(c, role)
        val out = ArrayList<Note>()
        for (n in c.tune) {
            if (n.dur * c.qSec < 0.1 || n.shift < -0.02) continue
            val ch = c.chart.at(n.at); val cents = Math.round((n.pitch - c.s.tonic) * 100).toInt()
            val st = c.step(cents, ch)
            // On long notes the companion looks for a chord tone; in running notes it simply runs along.
            val options = (listOf(third) + (if (n.dur * c.qSec > 0.4) listOf(third + 1, third + 2) else emptyList())).map { st - it }
            val pick = options.minBy { s -> (if (ch.has(mod(c.mode.cents(s, ch), 1200))) 0.0 else 1.0) + abs(st - s - third) * 0.3 }
            var x = c.s.tonic + c.mode.cents(pick, ch) / 100.0
            if (x < v.lo - 0.5 || abs(x - n.pitch) < 2.5) continue
            while (x > v.hi + 0.5) x -= 12
            out.add(Note(role, n.at, n.dur, x, n.vel * 0.72, n.art))
        }
        return out
    }

    /** One long note a chord, led by step: thirds and sevenths that explain the harmony. */
    fun guide(c: Stage, role: Role, soft: Double = 1.0): List<Note> {
        val v = c.band.of(role).voice
        var last = centre(c, role); val out = ArrayList<Note>()
        for (s in c.chart.spans) {
            val good = s.chord.tones.filter { it in 270..430 || it in 880..1130 }.ifEmpty { s.chord.tones.toList() } + s.chord.tones.filter { it == 700 }
            val x = good.map { c.s.tonic + (s.chord.root + it) / 100.0 }.flatMap { p -> (-2..4).map { p + 12 * it } }.filter { it in v.lo - 0.5..v.hi + 0.5 && abs(it - last) < 13 }
                .minByOrNull { abs(it - last) + (if (out.isNotEmpty() && it == last) 0.8 else 0.0) + clash(c, s, it) * 2 } ?: last
            val p = out.lastOrNull()
            if (p != null && p.pitch == x && (s.end - p.at) * c.qSec < 7) { p.dur = s.end - p.at; continue }
            var q = s.at
            while (q < s.end - 0.05) { val d = minOf(s.end - q, maxOf(c.barQ, Math.floor(6 / c.qSec / c.barQ) * c.barQ)); out.add(Note(role, q, d * 0.98, x, 0.42 * soft * c.dynamic, if (out.isEmpty()) Articulation.NORMAL else Articulation.LEGATO)); q += d }
            last = x
        }
        // Breath before every phrase.
        val ph = c.unitQ * 2
        for (n in out) { val e = n.at + n.dur; val k = Math.round((e - c.introQ) / ph) * ph + c.introQ; if (abs(e - k) < 0.2 && !v.decays) n.dur -= minOf(0.3 / c.qSec, n.dur * 0.2) }
        return out
    }

    private fun clash(c: Stage, s: Span, x: Double): Double { val t = c.tune.filter { it.at < s.end && it.at + it.dur > s.at }; if (t.isEmpty()) return 0.0; return t.sumOf { n -> val d = abs(n.pitch - x); (if (d < 2.5) 1.0 else 0.0) * n.dur } / t.sumOf { it.dur } }
}

/** Drums: a groove that knows where the phrase ends. */
internal object Drummer {
    private val backbeat = setOf(SNARE, RIM, CLAP, BRUSH_TAP)
    private val lacework = setOf(HAT_CLOSED, SHAKER, BRUSH_TAP, BRUSH_SWEEP, TAMBOURINE, RIDE)
    private val noFills = setOf(RhythmId.NONE, RhythmId.NONE_3, RhythmId.RUBATO, RhythmId.FRAME_DRUM_SLOW)

    fun write(c: Stage, role: Role): List<Note> {
        val g = c.groove; val k = c.clock.stretch
        val main = role == Role.DRUMS || !c.band.has(Role.DRUMS)
        val r = c.rng("drums-$role"); val th = Rng(Rng.derive(c.plan.seed, "drums-$role"))
        val out = ArrayList<Note>()
        val from = c.from(role)
        val barQ = c.barQ * k; val still = g.id == RhythmId.NONE || g.id == RhythmId.NONE_3 || g.id == RhythmId.RUBATO
        val phrase = c.unitQ * c.clock.phraseUnits
        val level = c.level
        val sparse = level < 0.36 || c.s.kind == Kind.INTRO || c.s.kind == Kind.INTERLUDE
        val full = level > 0.62
        val turn = th.chance(0.5f); val lace = th.nextInt(4)
        var b = 0.0; var i = 0
        // Eight bars make one breath for a loop: what comes when is the track's own.
        val order = if ((c.dance || g.feel == Feel.LAID_BACK) && c.clock.metre == Metre.QUAD) th.pick(listOf("aabbaacb", "abababac", "aaaabbcb", "abacabaa")) else null
        val brushes = c.style.instruments[role]?.contains("brush") == true
        val lastBar = c.bodyQ - minOf(barQ, c.barQ * k)
        while (b < c.bodyQ - 0.05) {
            val x = b - c.introQ
            val into = ((x % phrase) + phrase) % phrase
            val closing = x >= 0 && into + barQ >= phrase - 0.01
            val ends = b >= lastBar - 0.01
            if (still && c.barQ * c.qSec < 3 && i % 2 == 1) { b += barQ; i++; continue }
            val pattern: DrumPattern = if (!main) g.perc else if (sparse) (if (i % 4 == 2) g.b else g.a) else if (order != null) (when (order[i % 8]) { 'b' -> g.b; 'c' -> if (full) g.c else g.b; else -> g.a }) else when (i % 4) { 1 -> if (turn) g.b else g.a; 3 -> if (turn) g.c else g.b; 2 -> if (full && turn) g.c else g.a; else -> g.a }
            val fill = if (!main || g.id in noFills || c.s.final && ends) 2.0 else if (ends && c.s.next != null) (if (full) 0.5 else 0.75) else if (closing && !sparse && r.chance(if (full) 0.7f else 0.35f)) 0.75 else 2.0
            // A steady hat or shaker is a breath, not a machine: the finest strokes come and go over the phrase, and its end is lighter.
            val airy = if (!main && c.dance) (if (closing) 3 else if (i % 8 < 4) 2 else 0) else if (c.dance && c.style.energy > 0.5f) 0 else if (closing) 3 else if (i % 4 == lace) 0 else if (level > 0.8 && i % 2 == 1) 1 else 2
            fun add(p: DrumPattern, lo: Double, hi: Double) {
                for (l in p.lines) for ((j, h) in l.hits.withIndex()) {
                    val busy = l.sound in lacework && l.hits.count { it > 0 } * 2 > l.hits.size
                    if (busy && airy > 0 && j % 2 == 1 && (airy != 1 || j % 4 == 3)) continue
                    if (busy && airy == 3 && j >= l.hits.size * 3 / 4) continue
                    if (airy > 1 && !c.dance && (l.sound == KICK || l.sound == KICK_SOFT) && h < 6 && r.chance(if (airy == 3) 0.8f else 0.4f)) continue
                    val f = j / g.steps.toDouble(); if (h == 0 || f < lo - 1e-9 || f >= hi - 1e-9) continue
                    val q = b + j * 0.25 * k; if (q >= c.bodyQ - 0.02 || q < from - 1e-6) continue
                    var s = l.sound
                    if (sparse && main) { if (s == HAT_OPEN || s == CRASH || s == TAMBOURINE || s == SNARE_GHOST) continue; if (s == SNARE || s == CLAP) s = if (c.dance) s else RIM; if (s == KICK && !c.dance) s = KICK_SOFT; if (c.s.kind == Kind.INTRO && c.s.index == 0 && (s == KICK || s == SNARE || s == CLAP) && b + barQ < c.bodyQ - 0.05) continue }
                    // Brushes draw the time on the head; the ride cymbal stays for the full band.
                    if (brushes && main && !full) s = when (s) { RIDE -> if (j % 8 == 0) BRUSH_SWEEP else BRUSH_TAP; RIM, SNARE, SNARE_GHOST -> BRUSH_TAP; else -> s }
                    val ghost = h < 4
                    if (ghost && !full && r.chance(0.25f)) continue
                    // The pillars hardly move; what lies between them breathes.
                    var vel = (0.09 + h * 0.092) * (if (main) 0.86 else 0.66) * (0.78 + 0.32 * level)
                    vel *= if (h >= 6) 0.97 + 0.06 * r.nextDouble() else 0.86 + 0.28 * r.nextDouble()
                    if (!main && c.band.has(Role.DRUMS)) vel *= 0.92
                    // A sweep hisses for most of a second. It is the floor the taps stand on; as loud as they are it covers the whole band.
                    if (brushes && s == BRUSH_SWEEP) vel *= 0.4
                    out.add(Note(role, q, length(s), s.ordinal.toDouble(), vel.coerceIn(0.04, 1.0), shift = if (s in backbeat) g.drag else 0.0))
                }
            }
            add(pattern, 0.0, minOf(1.0, fill)); if (fill < 1) add(g.fill, fill, 1.0)
            b += barQ; i++
        }
        // A cymbal greets a new section when the band is up.
        if (main && !still && c.s.index > 0 && level > 0.5 && c.s.kind != Kind.INTRO && c.s.kind != Kind.INTERLUDE && from < 0.1) {
            val calm = c.style.energy < 0.5f || c.clock.swung
            out.add(Note(role, 0.0, 2.0, (if (calm) (if (c.clock.swung) RIDE_BELL else TRIANGLE) else CRASH).ordinal.toDouble(), if (calm) 0.26 else 0.4 * c.dynamic))
        }
        return out
    }

    fun length(s: DrumSound): Double = when (s) { CRASH, RIDE, RIDE_BELL, TRIANGLE, HAT_OPEN, DAF_RING -> 1.5; BRUSH_SWEEP, ROLL -> 0.9; DUM, DAF_DUM, BENDIR_DUM, DAVUL_DUM, KICK, KICK_SOFT, TOM_LOW -> 0.6; else -> 0.25 }
}
