package com.storescore.engine.compose.western

import com.storescore.engine.compose.Continuity
import com.storescore.engine.compose.Feel
import com.storescore.engine.compose.HarmonicWorld
import com.storescore.engine.compose.Note
import com.storescore.engine.compose.Ring
import com.storescore.engine.compose.fold
import com.storescore.engine.compose.mod
import com.storescore.engine.model.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** From the page to the room: one feel for the whole band, small human errors, and no holes in the air. */
internal class Performer(private val c: Stage) {
    private val s = c.s; private val style = c.style
    private val sec = 1 / c.qSec

    fun perform(raw: List<Note>): List<NoteEvent> {
        val notes = ArrayList(raw.filter { it.at < c.bodyQ - 1e-6 && it.dur > 0 })
        sparate(notes)
        unmask(notes)
        resonance(notes)
        if (s.final) close(notes)
        return events(notes)
    }

    /** Nothing may cover the tune: what sounds with it keeps a third away, or stops, or moves down, or is left out. */
    private fun unmask(notes: ArrayList<Note>) {
        val own = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Note, Boolean>()).apply { addAll(c.tune); addAll(c.echo) }
        val tune = notes.filter { it in own && it.role == s.tune && it.dur * c.qSec > 0.1 && it !in c.echo }.sortedBy { it.at }
        if (tune.isEmpty()) return
        val drop = HashSet<Note>(); var from = 0; val longest = tune.maxOf { it.dur }
        for (n in notes.sortedBy { it.at }) {
            if (n in own || n.role != s.tune && n.role != Role.CHORDS && n.role != Role.ARP && n.role != Role.PAD) continue
            while (from < tune.size && tune[from].at + longest < n.at) from++
            val gap = 0.1 * sec; val end = n.at + minOf(n.dur, audible(n) * sec)
            fun bad(x: Double, m: Note) = if (c.over || m.pitch < Stage.LOW) x > m.pitch - 2.6 && x < m.pitch + 2.6 else x > m.pitch - 2.6
            fun first(x: Double): Note? { for (i in from until tune.size) { val m = tune[i]; if (m.at > end - gap) break; if (m.at + m.dur > n.at + gap && bad(x, m)) return m }; return null }
            val m = first(n.pitch) ?: continue
            if (m.at - n.at > 0.4 * sec) { n.dur = m.at - n.at - 0.02; continue }
            val low = n.pitch - 12; val p = c.band.of(n.role)
            if (low >= maxOf(p.floor.toDouble(), 45.0) && first(low) == null && notes.none { it !== n && it !in drop && abs(it.at - n.at) < 0.1 && it.role != Role.DRUMS && it.role != Role.PERC && abs(it.pitch - low) < 2.6 }) n.pitch = low else drop.add(n)
        }
        if (drop.isNotEmpty()) notes.removeAll(drop)
    }

    /** Two parts on one instrument share its keys: the tune wins, and a key is not struck twice at once. */
    private fun sparate(notes: ArrayList<Note>) {
        val byId = notes.filter { it.role != Role.DRUMS && it.role != Role.PERC }.groupBy { style.instruments[it.role] }
        val drop = HashSet<Note>()
        for (g in byId.values) {
            if (g.size < 2) continue
            val key = g.groupBy { Math.round(it.pitch * 100) }
            for (l in key.values) {
                val o = l.sortedWith(compareBy({ it.at }, { if (it.role == s.tune) 0 else if (it.role == Role.BASS) 1 else 2 }))
                for (i in 1 until o.size) {
                    val a = o[i - 1]; val b = o[i]
                    if (b.at - a.at < 0.03) { if (a.role != b.role || a.shift == b.shift) { drop.add(b); a.dur = maxOf(a.dur, b.dur) } }
                    else if (a.at + a.dur > b.at) a.dur = maxOf(0.05, b.at - a.at)
                }
            }
        }
        if (drop.isNotEmpty()) notes.removeAll(drop)
    }

    private fun audible(n: Note): Double {
        if (n.role == Role.PERC) return 0.0
        if (n.role == Role.DRUMS) { val k = n.pitch.toInt(); return if (style.energy <= 0.5f && (k == DrumSound.HAT_CLOSED.ordinal || k == DrumSound.SNARE_GHOST.ordinal || k == DrumSound.TAMBOURINE.ordinal)) 0.0 else if (n.vel > 0.28) 0.16 else 0.0 }
        val held = n.dur * c.qSec * (if (n.art == Articulation.STACCATO) 0.55 else 1.0)
        if (n.art == Articulation.TREMOLO) return held
        return minOf(held + 0.05, Ring.of(style.instruments.getValue(n.role), n.pitch, n.vel))
    }

    private fun dies(r: Role) = Ring.of(c.band.of(r).id, 60.0).isFinite()

    /** Wherever everything has died away, somebody lets the harmony ring on. A shop hears half a second of silence as a fault. */
    private fun resonance(notes: ArrayList<Note>) {
        val order = listOf(Role.PAD, Role.CHORDS, Role.ARP, Role.COUNTER, Role.BASS, Role.LEAD).filter { c.band.has(it) }
        val r = order.filter { c.has(it) && it != s.tune }.let { l -> l.firstOrNull { !dies(it) } ?: l.firstOrNull() } ?: s.tune ?: order.firstOrNull() ?: return
        val p = c.band.of(r); val v = c.band.register(r)
        // A soloist whose strings die quickly would have to pluck on and on under himself. If somebody in the band can hold a note, he holds it, far behind.
        val halo = if (r == s.tune && dies(r)) order.firstOrNull { !c.has(it) && it != Role.BASS && it != r && c.band.of(it).id != p.id && c.band.of(it).polyphonic && !dies(it) } else null
        val held = HashSet<Int>()
        val limit = (if (c.dance && style.energy > 0.42f || style.energy > 0.5f) 0.33 else 0.22) * sec
        var end = 0.0; val more = ArrayList<Note>()
        fun hole(a: Double, b: Double) {
            if (halo != null) {
                val h = c.band.register(halo)
                for (k in c.chart.index(a + 1e-3)..c.chart.index(maxOf(a, b - 1e-3))) if (held.add(k)) {
                    val x = c.chart.spans[k]; val from = maxOf(0.0, x.at); val to = minOf(c.bodyQ, x.end)
                    for (pc in x.chord.pcs.take(3)) { var q = from; while (q < to - 0.05 * sec) { val e = minOf(to, q + 9 * sec); more.add(Note(halo, q, e - q, fold(s.tonic + pc / 100.0, h.lo, h.hi), 0.26 * c.dynamic.coerceAtLeast(0.6), Articulation.LEGATO)); q = e } }
                }
                return
            }
            // First let what is sounding sound longer, then break the chord softly.
            val latest = notes.filter { it.role == r && it.at < a + 1e-6 }.maxOfOrNull { it.at } ?: -99.0
            // A stab stays a stab; something else has to fill the air after it.
            val near = notes.filter { it.role == r && it.at > latest - 0.06 && it.at < a + 1e-6 && it.at + it.dur > a - 0.8 * sec && it.art != Articulation.STACCATO }
            if (!dies(r)) {
if (near.isNotEmpty() && b - a < 3 * sec) {
                    // Written time, not sounded time: a swung note is written before it is heard.
                    val last = near.maxOf { it.at }
                    val to = notes.filter { it.role == r && it.at > last + 0.06 }.minOfOrNull { it.at } ?: c.bodyQ
                    for (n in near) if (n.at > last - 0.06) n.dur = maxOf(n.dur, minOf(b, to) - n.at - (if (r == s.tune) 0.08 * sec else 0.0))
                    return
                }
                var q = a
                while (q < b - 0.05 * sec) {
                    val x = c.chart.spans[c.chart.index(q)]; val e = minOf(b, if (x.end - q > 0.4 * sec) x.end else b, q + 8 * sec)
                    for ((i, pc) in x.chord.pcs.take(minOf(3, p.voices)).withIndex()) more.add(Note(r, q, e - q, fold(s.tonic + pc / 100.0, v.lo, v.hi), 0.32 * c.dynamic, Articulation.LEGATO, shift = i * 0.015))
                    q = e
                }
            } else {
                val soft = maxOf(0.32 * c.dynamic, 0.2)
                val ring = Ring.of(p.id, (v.lo + v.hi) / 2, soft) * 0.85 + 0.12
                val unit = listOf(2.0, 1.0, 0.5, 0.25).firstOrNull { it * c.qSec <= ring } ?: 0.25
                var q = if (a <= 0.0) 0.0 else Math.ceil((a + 0.02 * sec) / unit) * unit
                if (q - a > limit * 0.9) q = a + 0.08 * sec
                var k = 0
                val climb = (a * 7).toInt() % 2 == 0
                while (q < b - 0.12 * sec) {
                    val pcs = c.chart.at(q).pcs; val i = if (climb) k % 4 else (4 - k % 4) % 4
                    val x = fold(s.tonic + pcs[i % pcs.size] / 100.0, v.lo, v.hi).let { if (i >= pcs.size && it + 12 <= v.hi) it + 12 else it }
                    more.add(Note(r, q, maxOf(unit * 1.4, 1.2 * sec).coerceAtMost(maxOf(unit, c.bodyQ - q)), x, if (k == 0) soft * 1.18 else soft)); q += if (s.ritard > 0 && q > c.bodyQ - 2.2) unit / 2 else unit; k++
                }
            }
        }
        // Measured in real time, because a slowing last bar stretches whatever hole is in it.
        for (n in notes.sortedBy { it.at + it.shift * sec }) {
            val h = audible(n); if (h <= 0) continue
            val at = seconds(n.at, n.free) + n.shift
            if (at - end > (if (end == 0.0) 0.12 else limit * c.qSec)) hole(quarter(end), quarter(at))
            end = maxOf(end, at + h)
        }
        val close = seconds(c.bodyQ, true)
        if (close - end > 0.12) hole(quarter(end), c.bodyQ)
        notes += more
    }

    /** The last chord: everyone, softly spread, the tonic on top, held until it is gone. */
    private fun close(notes: ArrayList<Note>) {
        val q = c.bodyQ
        val ring = (c.plan.totalFrames - s.closeFrame).toDouble() / SAMPLE_RATE * sec
        val home = c.home
        val lead = s.tune ?: c.band.leader
        val here = c.style.instruments.keys.filter { c.has(it) || it == lead }
        val tuneAt = c.tune.lastOrNull { it.shift > -0.05 }?.pitch
        for (r in Role.entries) if (r in here && r != Role.DRUMS && r != Role.PERC) {
            val p = c.band.of(r); val v = c.band.register(r)
            if (r == lead) {
                val base = tuneAt ?: c.band.sweet(r)
                val x = (-3..6).map { s.tonic + 12 * it }.filter { it >= p.voice.lo - 0.5 && it <= p.voice.hi + 0.5 }.minByOrNull { kotlin.math.abs(it - base) } ?: fold(s.tonic, p.voice.lo, p.voice.hi)
                notes.add(Note(r, q, ring, x, 0.56 * c.dynamic, shift = 0.11, free = true))
                if (r == c.band.harmonist) for ((i, pc) in home.pcs.withIndex()) { val y = fold(s.tonic + pc / 100.0, maxOf(p.floor.toDouble(), 40.0), x - 3); if (i < p.voices && y < x - 1) notes.add(Note(r, q, ring, y, 0.42 * c.dynamic, shift = i * 0.012, free = true)) }
            } else if (r == Role.BASS) notes.add(Note(r, q, ring, fold(s.tonic + home.bass / 100.0, v.lo, v.hi), 0.52 * c.dynamic, free = true))
            else {
                val top = tuneAt?.let { minOf(v.hi, it) } ?: v.hi
                val g = p.tuning?.takeIf { c.plan.world != HarmonicWorld.MONODIC }?.let { Fretboard(it, s.tonic).shape(home, true, maxOf(top, it.min() + 24.0)) } ?: if (r == Role.COUNTER) doubleArrayOf(fold(s.tonic + home.pcs.getOrElse(1) { 0 } / 100.0, v.lo, maxOf(top, v.lo + 12))) else rest(v.lo, maxOf(top, v.lo + 12), p.voices)
                for ((i, x) in g.withIndex()) notes.add(Note(r, q, ring, x, 0.4 * c.dynamic, shift = if (p.decays) minOf(0.075, i * 0.02) else 0.0, free = true))
            }
        }
        // A plucked or struck last chord is gone long before a slow piece ends: touch it once more, higher and softer.
        val rest = ring * c.qSec
        val alive = here.any { r -> r != Role.DRUMS && r != Role.PERC && !c.band.of(r).decays }
        if (!alive && rest > 3.6) {
            val r = c.band.harmonist ?: lead ?: return; val v = c.band.register(r)
            // While the first touch can still be heard, so that nobody takes the pause for the end.
            val lasts = notes.filter { it.at >= q - 1e-6 && it.role != Role.DRUMS && it.role != Role.PERC }.maxOf { audible(it) + it.shift }
            // All of it has to fit in front of the silence at the end.
            val room = rest - 1.2; val after = minOf(2.6, lasts * 0.85, room - 1.0)
            val at = q + after * sec; val step = minOf(0.4, (room - after) / 4, Ring.of(style.instruments.getValue(r), v.lo + 8) * 0.8) * sec
            for ((i, pc) in home.pcs.take(3).let { if (lead == null) it.drop(1) + it.first() else it }.withIndex()) notes.add(Note(r, at + i * step, ring - (at - q) - i * step, fold(s.tonic + pc / 100.0, v.lo + 4, v.hi), 0.3 * c.dynamic, free = true))
            if (lead != null) notes.add(Note(lead, at + 3 * step, ring - (at - q) - 3 * step, notes.last { it.role == lead && it.at >= q - 1e-6 && Math.floorMod(Math.round((it.pitch - s.tonic) * 100), 1200L) == 0L }.pitch, 0.32 * c.dynamic, free = true))
        }
        for (r in listOf(Role.DRUMS, Role.PERC)) if (r in here && c.groove.id != RhythmId.NONE && c.groove.id != RhythmId.NONE_3) notes.add(Note(r, q, 2.0, (if (c.dance && style.energy > 0.5f) DrumSound.CRASH else DrumSound.TRIANGLE).ordinal.toDouble(), 0.3 * c.dynamic, free = true))
    }

    /** Tonic below, fifth, and the third with the colour on top: spaced like the last chord of a piece, not packed like a cluster. */
    private fun rest(lo: Double, hi: Double, most: Int): DoubleArray {
        val out = ArrayList<Double>(); val pcs = c.home.pcs
        val order = listOf(pcs[0]) + pcs.drop(1).sortedBy { mod(it - pcs[0], 1200).let { d -> if (d in 600..800) 0 else if (d in 270..500) 1 else 2 } }
        for (pc in order) {
            if (out.size >= most) break
            val base = s.tonic + pc / 100.0
            val x = (-5..6).map { base + 12 * it }.filter { it in lo - 0.01..hi + 0.01 && out.none { o -> abs(o - it) < (if (o < 55 || it < 55) 3.5 else 2.5) } }.minByOrNull { if (out.isEmpty()) it else abs(it - out.last() - 7) } ?: continue
            out.add(x)
        }
        if (out.isEmpty()) out.add(fold(s.tonic + pcs[0] / 100.0, lo, hi))
        return out.sorted().toDoubleArray()
    }

    private class Hand(val spread: Double, val late: Double)
    private fun hand(r: Role): Hand {
        val laid = c.groove.feel == Feel.LAID_BACK || c.plan.speech == Speech.LAID || style.harmony == HarmonyId.SOUL_7THS || style.harmony == HarmonyId.GOSPEL
        val spread = when (c.groove.feel) { Feel.TIGHT -> 0.002; Feel.DANCE -> 0.005; Feel.LAID_BACK -> 0.007; Feel.ACOUSTIC -> 0.006 }
        return when (r) {
            Role.DRUMS -> Hand(spread * 0.5, 0.0); Role.PERC -> Hand(spread * 0.7, 0.001); Role.BASS -> Hand(spread * 0.7, if (laid) 0.005 else 0.0)
            Role.CHORDS -> Hand(spread, if (laid) 0.008 else 0.002); Role.ARP -> Hand(spread * 0.8, 0.001); Role.PAD -> Hand(spread * 1.4, 0.0)
            Role.LEAD -> Hand(spread * 1.1, if (laid) 0.015 else if (c.clock.swung) 0.01 else if (c.groove.feel == Feel.TIGHT) 0.0 else 0.004); Role.COUNTER -> Hand(spread * 1.1, if (laid) 0.011 else 0.005)
        }
    }

    private val swing: Double = run {
        val x = maxOf(style.swing.toDouble(), c.groove.minSwing).coerceIn(0.0, 1.0)
        // Swing flattens as the tempo climbs, and in music written in two there is none.
        if (c.clock.stretch == 2) 0.0 else if (s.qpm > 150 && !c.groove.swing16) x * (1 - ((s.qpm - 150) / 260).coerceAtMost(0.45)) else x
    }
    private val rubato = when (style.rhythm) { RhythmId.RUBATO -> 0.11; RhythmId.NONE, RhythmId.NONE_3 -> if (c.plan.speech == Speech.MINIMAL || c.plan.speech == Speech.AMBIENT || c.plan.speech == Speech.BAROQUE) 0.0 else 0.05; else -> 0.0 }
    private val phraseQ = c.unitQ * maxOf(2, c.clock.phraseUnits / 2)

    /** Written time to seconds from the start of the section. */
    fun seconds(q: Double, free: Boolean): Double {
        var x = if (free) q else c.groove.warp(q - c.introQ, swing) + c.introQ
        if (rubato > 0 && x < c.bodyQ && x > c.introQ) { val k = (x - c.introQ) / phraseQ; x += rubato * phraseQ / (2 * PI) * sin(2 * PI * (k - Math.floor(k))) * 0.5 }
        if (s.ritard > 0) { val zone = minOf(c.barQ, 4.0, c.bodyQ); val from = c.bodyQ - zone; if (x > from) { val y = (x - from).coerceAtMost(zone) / zone; x += s.ritard * y * y } }
        return x * c.qSec
    }

    private fun quarter(t: Double): Double { var a = 0.0; var b = c.bodyQ; repeat(24) { val m = (a + b) / 2; if (seconds(m, true) < t) a = m else b = m }; return a }

    private fun events(notes: ArrayList<Note>): List<NoteEvent> {
        val total = c.plan.totalFrames; val span = s.endFrame - s.startFrame
        val out = ArrayList<NoteEvent>(notes.size)
        notes.sortWith(compareBy({ it.at }, { it.role.ordinal }, { it.pitch }))
        val quietEnd = total - (SAMPLE_RATE * 0.7).toLong()
        val tight = c.groove.feel == Feel.TIGHT
        for (r in Role.entries) {
            val h = hand(r); val rng = c.rng("hands-$r"); var drift = 0.0; var lastAt = -9.0; var noise = 0.0
            for (n in notes) {
                if (n.role != r) continue
                // Struck together, wrong together; and the error wanders slowly instead of jumping.
                if (n.at != lastAt) { drift = drift * 0.75 + rng.gaussian() * h.spread * 0.66; noise = rng.gaussian() * h.spread * 0.4; lastAt = n.at }
                val closing = s.closeFrame >= 0 && n.at >= c.bodyQ - 1e-6
                val t0 = if (closing) (s.closeFrame - s.startFrame).toDouble() / SAMPLE_RATE + (n.at - c.bodyQ) * c.qSec else seconds(n.at, n.free)
                val t1 = if (closing) t0 + n.dur * c.qSec else seconds(n.at + n.dur, n.free)
                val f = s.startFrame + ((t0 + drift + noise + h.late + n.shift) * SAMPLE_RATE).toLong().coerceIn(0, maxOf(0, span - 1))
                var end = f + maxOf(0.05, t1 - t0) * SAMPLE_RATE
                end = if (closing) minOf(end, quietEnd - rng.nextDouble() * 0.4 * SAMPLE_RATE) else minOf(end, (total - SAMPLE_RATE / 2).toDouble())
                // The last chord is struck once; it may die, but it is not renewed.
                val frames = (end - f).toInt().let { if (closing) minOf(it, SAMPLE_RATE * 15) else it }; if (frames < 900) continue
                val vel = (n.vel * (1 + rng.gaussian() * (if (tight) 0.02 else 0.04))).coerceIn(0.03, 1.0)
                out.add(NoteEvent(r, f, frames, n.pitch.toFloat(), vel.toFloat(), n.art, n.glide.toFloat()))
            }
        }
        // Held for ever is not held but forgotten: a long note is renewed on the way.
        val most = SAMPLE_RATE * 15
        val long = out.filter { it.frames > most }
        if (long.isNotEmpty()) { out.removeAll(long.toSet()); for (e in long) { var a = e.start; val n = (e.frames + most - 1) / most; val d = e.frames / n; for (i in 0 until n) { val st = a; a += d; if (st < s.endFrame) out.add(NoteEvent(e.role, st, d, e.pitch, e.velocity * (if (i == 0) 1f else 0.9f), if (i == 0) e.articulation else Articulation.LEGATO, if (i == 0) e.glideFrom else Float.NaN)) } } }
        out.sortWith(compareBy({ it.start }, { it.role.ordinal }, { it.pitch }))
        return out
    }
}
