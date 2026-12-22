package com.storescore.engine.compose

import com.storescore.engine.model.Articulation
import com.storescore.engine.model.Role
import kotlin.math.abs

/** The second voice: it answers, sustains, doubles in thirds and sixths, or shadows the tune, but never competes with it. */
internal object CounterWriter {
    fun write(c: SectionContext): List<Note> {
        val v = c.voice(Role.COUNTER)
        return when (c.plan.counter) {
            CounterMode.NONE -> emptyList()
            CounterMode.ANSWERS -> answers(c, v).ifEmpty { longTones(c, v) }
            CounterMode.LONG_TONES -> longTones(c, v)
            CounterMode.PARALLEL -> parallel(c, v)
            CounterMode.HETEROPHONY -> shadow(c, v)
            CounterMode.ECHO -> echo(c, v).ifEmpty { answers(c, v) }
        }
    }

    private fun gaps(c: SectionContext): List<Pair<Double, Double>> {
        val out = ArrayList<Pair<Double, Double>>()
        var end = 0.0
        for (n in c.tune) { if (n.at - end >= 1.4) out.add(end to n.at); end = maxOf(end, n.at + n.dur) }
        if (c.bodyQ - end >= 1.4 && !c.plan.lastOfMovement) out.add(end to c.bodyQ)
        // Long held tune notes leave room too.
        for (n in c.tune) if (n.dur * c.qSec > 1.7 && n.dur >= 2.5) out.add(n.at + n.dur * 0.4 to n.at + n.dur)
        return out.sortedBy { it.first }
    }

    private fun answers(c: SectionContext, v: Voice): List<Note> {
        val rng = c.rng("answers"); val th = c.themeRng("answers")
        val t = Tessitura(c, v)
        val p = Profiles.of(c.style.melody)
        val shape = "aftl"[th.nextInt(4)]
        val out = ArrayList<Note>()
        val unit = if (c.qSec * 0.5 < 0.2) 1.0 else 0.5
        var last = Int.MIN_VALUE
        for ((a0, b) in gaps(c)) {
            if (out.isNotEmpty() && a0 < out.last().at + out.last().dur + 0.5) continue
            if (rng.chance(0.18f)) continue
            val a = Math.ceil(a0 * 2 + 0.5) / 2
            val room = b - a - 0.25
            val n = minOf(2 + rng.nextInt(3), (room / unit).toInt())
            if (n < 2) continue
            val s = Profiles.shape(shape, n, rng)
            val raws = List(n) { i -> val at = a + i * unit; Raw(at, if (i == n - 1) (b - at).coerceIn(unit, 2.0) * 0.85 else unit, t.centre + s[i], if (i == 0) Int.MIN_VALUE else s[i] - s[i - 1], goal = if (i == n - 1) chordDegrees(c, at) else null) }
            val steps = LineSearch(c, t, p, rng).solve(raws, last); last = steps.last()
            for ((i, r) in raws.withIndex()) out.add(Note(Role.COUNTER, r.at, r.dur * 0.94, c.mode.pitch(steps[i], c.harmony.at(r.at), i + 1 < n && steps[i + 1] < steps[i]), (0.46 + 0.03 * i) * c.dynamic))
        }
        return out
    }

    private fun chordDegrees(c: SectionContext, at: Double): IntArray {
        val ch = c.harmony.at(at)
        return (0 until c.mode.size).filter { ch.has(c.mode.cents(it, ch)) }.toIntArray().orTonic()
    }

    /** Guide tones in contrary motion to the tune, changing with the harmony. */
    private fun longTones(c: SectionContext, v: Voice): List<Note> {
        val rng = c.rng("long")
        val t = Tessitura(c, v)
        val raws = ArrayList<Raw>()
        var dir = 0.0; var prevTune = Double.NaN
        val minLen = 1.3 / c.qSec
        for (s in c.harmony.spans) {
            var q = s.start
            while (q < s.end - 0.5) {
                val e = if (s.dur * c.qSec > 6) minOf(s.end, q + Math.ceil(3.0 / c.qSec / c.barQ) * c.barQ) else s.end
                if (e - q < minLen && raws.isNotEmpty() && rng.chance(0.6f)) { q = e; continue }
                val now = c.tune.filter { it.at <= e && it.at + it.dur >= q }.map { it.pitch }.let { if (it.isEmpty()) Double.NaN else it.average() }
                if (!now.isNaN() && !prevTune.isNaN()) dir = (dir * 0.5 - Math.signum(now - prevTune) * 1.2).coerceIn(-3.0, 3.0)
                prevTune = now
                raws.add(Raw(q, e - q, t.centre + dir + rng.gaussian() * 0.8, Int.MIN_VALUE, goal = chordDegrees(c, q)))
                q = e
            }
        }
        if (raws.isEmpty()) return emptyList()
        // Rest one phrase in four when others carry the texture.
        val quiet = if (c.plan.phrases >= 2 && c.tune.isNotEmpty() && rng.chance(0.5f)) rng.nextInt(c.plan.phrases) else -1
        val steps = LineSearch(c, t, Profiles.of(com.storescore.engine.model.MelodyId.LYRICAL), rng).solve(raws, Int.MIN_VALUE)
        val max = (if (v.breathes) 4.5 else 8.0) / c.qSec
        return raws.indices.filter { quiet < 0 || raws[it].at < c.phraseStart(quiet) || raws[it].at >= c.phraseStart(quiet) + c.phraseQ }.map { i ->
            val r = raws[i]
            Note(Role.COUNTER, r.at, minOf(r.dur * 0.96, max), c.mode.pitch(steps[i], c.harmony.at(r.at)), 0.43 * c.dynamic, Articulation.LEGATO)
        }
    }

    /** Thirds or sixths below the tune, taking whichever belongs to the chord; the first phrase is left to the tune alone. */
    private fun parallel(c: SectionContext, v: Voice): List<Note> {
        val from = if (c.plan.phrases >= 2 && c.plan.occurrence % 2 == 0) c.phraseStart(1) else 0.0
        val out = ArrayList<Note>()
        for (n in c.tune) {
            if (n.at < from - 1e-6 || n.dur * c.qSec < 0.1 || n.at >= c.bodyQ) continue
            val s = c.mode.nearestStep(n.pitch)
            val ch = c.harmony.at(n.at)
            val third = if (c.mode.size == 7) 2 else 1; val sixth = if (c.mode.size == 7) 5 else 3
            val strong = c.groove.strength(n.at % c.barQ) > 0.55 || n.dur * c.qSec > 0.5
            var best: Double? = null; var cost = 1e9
            for (iv in intArrayOf(-third, -sixth, -third - 1, -sixth + 1, third)) {
                val p = c.mode.pitch(s + iv, ch)
                if (p < v.lo || p > v.hi + 2) continue
                val gap = abs(n.pitch - p)
                var k = (if (iv == -third) 0.0 else if (iv == -sixth) 0.6 else if (iv == third) 2.0 else 1.1) + (if (strong && !ch.has(c.mode.centsOf(p))) 1.6 else 0.0)
                if (gap in 5.6..7.4 || gap < 2.6) k += 1.0
                out.lastOrNull()?.let { k += abs(it.pitch - p) * 0.06 }
                if (k < cost) { cost = k; best = p }
            }
            best?.let { out.add(Note(Role.COUNTER, n.at, n.dur, it, n.vel * 0.72, if (n.art == Articulation.TRILL) Articulation.LEGATO else n.art, shift = n.shift)) }
        }
        return out
    }

    private fun shadow(c: SectionContext, v: Voice): List<Note> {
        val rng = c.rng("shadow")
        val tune = c.tune.filter { it.dur * c.qSec > 0.11 && it.at < c.bodyQ }
        if (tune.isEmpty()) return longTones(c, v)
        val avg = tune.map { it.pitch }.average()
        val oct = if (avg > (v.lo + v.hi) / 2 + 5) -12.0 else if (avg < (v.lo + v.hi) / 2 - 7) 12.0 else 0.0
        val start = if (c.plan.phrases >= 2) c.phraseStart(1) * (if (c.plan.occurrence % 2 == 0) 1 else 0) else 0.0
        val out = ArrayList<Note>()
        for (n in tune) {
            if (n.at < start - 1e-6) continue
            // Skipping weak notes and adding an occasional turn is what separates heterophony from unison.
            if (c.groove.strength(n.at % c.barQ) < 0.35 && rng.chance(0.3f)) { out.lastOrNull()?.let { if (n.at - (it.at + it.dur) < 0.3) it.dur = n.at + n.dur - it.at }; continue }
            val note = Note(Role.COUNTER, n.at, n.dur, fold(n.pitch + oct, v.lo - 2, v.hi + 2), n.vel * 0.72, if (v.tremolo && n.dur * c.qSec > 0.8) Articulation.TREMOLO else Articulation.NORMAL, shift = n.shift + 0.01 + 0.02 * rng.nextDouble(), free = n.free)
            if (v.decays && n.dur * c.qSec > 0.5 && rng.nextDouble() < c.style.ornament * 0.35) {
                val g = 0.08 / c.qSec
                out.add(Note(Role.COUNTER, n.at, g, c.mode.pitch(c.mode.nearestStep(note.pitch) + 1), note.vel * 0.8, shift = note.shift, free = n.free)); note.at += g; note.dur -= g
            }
            out.add(note)
        }
        return out
    }

    /** Call and response: the tune's last idea comes back from the other side, fitted to the new chord. */
    private fun echo(c: SectionContext, v: Voice): List<Note> {
        val rng = c.rng("echo")
        val t = Tessitura(c, v)
        val p = Profiles.of(c.style.melody)
        val out = ArrayList<Note>()
        for (ph in 0 until c.plan.phrases) for (s in 1..3) {
            val a = c.slotStart(ph, s); val b = c.slotEnd(ph, s)
            if (c.tune.any { it.at + it.dur > a + 0.6 && it.at < b - 0.3 }) continue
            val from = c.slotStart(ph, s - 1)
            val src = c.tune.filter { it.at >= from - 1e-6 && it.at < a - 1e-6 && it.dur * c.qSec > 0.11 }
            if (src.isEmpty()) continue
            val mid = src.map { c.mode.nearestStep(it.pitch) }
            val turn = if (rng.chance(0.35f)) -1 else 1
            val raws = src.mapIndexed { i, n -> Raw(a + n.at - from, n.dur, t.centre + (mid[i] - mid[0]) * turn, if (i == 0) Int.MIN_VALUE else (mid[i] - mid[i - 1]) * turn, goal = if (i == src.size - 1) chordDegrees(c, a + n.at - from) else null) }.filter { it.at < b - 0.2 }
            if (raws.isEmpty()) continue
            val steps = LineSearch(c, t, p, rng).solve(raws, Int.MIN_VALUE)
            for ((i, r) in raws.withIndex()) out.add(Note(Role.COUNTER, r.at, minOf(r.dur, b - r.at), c.mode.pitch(steps[i], c.harmony.at(r.at)), 0.52 * c.dynamic))
        }
        return out
    }
}
