package com.storescore.engine.compose

import com.storescore.engine.model.Articulation
import com.storescore.engine.model.MelodyId
import com.storescore.engine.model.Rng
import com.storescore.engine.model.Role
import kotlin.math.abs
import kotlin.math.sin

/** Tunes that are not built from metrical motifs: improvised taqsim, floating tones, repeating cells, and melody inside figuration. */
internal object FreeMelody {
    /**
     * Unmetered improvisation. It follows the sayr: tonic neighbourhood, up to the ghammaz, a glance above it, and a stepwise return with a full cadence.
     * Gestures alternate between long ornamented tones and quick runs; silence between them is part of the style.
     */
    fun taqsim(c: SectionContext, role: Role, t: Tessitura): List<Note> {
        val rng = c.rng("taqsim")
        val v = c.voice(role)
        val out = ArrayList<Note>()
        val dom = c.plan.scale.dominant
        val total = c.bodyQ
        val sec = 1 / c.qSec
        var q = if (c.plan.index == 0) 0.0 else 0.15 * sec
        var here = t.tonic
        val end = if (c.plan.final) c.bodyQ else total - 0.4 * sec
        fun tone(step: Int, lenSec: Double, vel: Double, falling: Boolean, art: Articulation = Articulation.NORMAL) {
            val d = lenSec * sec
            if (q + 0.1 * sec > end) return
            out.add(Note(role, q, minOf(d, end - q) * 0.97, c.mode.pitch(step, null, falling), vel * c.dynamic, art, free = true)); q += d
        }
        // Places to rest, in the order the maqam wants them.
        val path = when (c.plan.kind) {
            Kind.TAQSIM -> listOf(0, 2, 0, dom, dom + 1, dom, t.size, t.size - 1, dom, 2, 0)
            else -> listOf(dom, t.size, dom, 2, 0)
        }
        val gestures = maxOf(3, (total * c.qSec / 3.4).toInt())
        for (g in 0 until gestures) {
            if (q > end - 0.8 * sec) break
            val x = g / (gestures - 1.0)
            val last = g == gestures - 1
            val goal = if (last) t.tonic else (t.tonic + path[(x * (path.size - 1)).toInt()] + (if (rng.chance(0.25f)) (if (rng.chance(0.5f)) 1 else -1) else 0)).coerceIn(t.low, t.high)
            val kind = if (g == 0) 0 else rng.weighted(floatArrayOf(0.35f, 0.4f, 0.25f))
            when (kind) {
                0 -> { // lean in from the neighbour, then hold
                    if (rng.chance(0.6f)) tone(goal + (if (rng.chance(0.6f)) 1 else -1), 0.14, 0.55, true)
                    tone(goal, rng.range(1.1f, 2.0f).toDouble(), 0.66, false, if (v.tremolo) Articulation.TREMOLO else Articulation.LEGATO)
                }
                1 -> { // a run that gathers speed towards the goal and circles it
                    val dist = goal - here
                    val over = if (rng.chance(0.5f)) (if (dist >= 0) 2 else -2) else 0
                    var s = here
                    val turn = goal + over
                    var pace = 0.24 + 0.06 * rng.nextDouble()
                    while (s != turn) { s += if (turn > s) 1 else -1; tone(s, pace, 0.55 + 0.02 * abs(s - here), turn < s); pace = maxOf(0.115, pace * 0.9) }
                    while (s != goal) { s += if (goal > s) 1 else -1; tone(s, 0.15, 0.55, goal < s) }
                    tone(goal, rng.range(0.7f, 1.5f).toDouble(), 0.64, false, if (v.tremolo) Articulation.TREMOLO else Articulation.LEGATO)
                }
                else -> { // sequence of small falling cells
                    val from = goal + (if (goal - here < 0) 3 else 2)
                    for (k in 0..2) for (j in intArrayOf(1, 0, -1)) tone((from - k + j).coerceAtLeast(t.low), if (j == 1) 0.2 else 0.15, if (j == 1) 0.62 else 0.52, true)
                    tone(goal, rng.range(0.6f, 1.2f).toDouble(), 0.62, false)
                }
            }
            here = goal
            q += rng.range(0.15f, 0.55f) * sec
        }
        // Qafla: the falling signature that tells everyone the taqsim has come home.
        if (!c.plan.final && end - q > 1.6 * sec) {
            for (s in intArrayOf(3, 2, 1, 2, 1)) tone(t.tonic + s, 0.2, 0.6, true)
            tone(t.tonic, 1.6, 0.66, true, Articulation.LEGATO)
            while (end - q > 2.6 * sec) { q += 0.5 * sec; tone(t.tonic + (if (rng.chance(0.5f)) dom else 2), 0.5, 0.5, true); tone(t.tonic + 1, 0.3, 0.48, true); tone(t.tonic, 1.4, 0.55, true, Articulation.LEGATO) }
        }
        if (c.plan.final) finalTone(c, role, t, out)
        return out
    }

    private fun finalTone(c: SectionContext, role: Role, t: Tessitura, out: MutableList<Note>) {
        out.removeAll { it.at >= c.bodyQ - 0.2 }
        out.lastOrNull()?.let { it.dur = minOf(it.dur, c.bodyQ - 0.15 - it.at).coerceAtLeast(0.1) }
        out.add(Note(role, c.bodyQ, 4.0, c.mode.pitch(t.tonic), 0.55 * c.dynamic))
    }

    /** Single tones with air around them. Wide, consonant steps; now and then a second tone answers above. */
    fun ambient(c: SectionContext, role: Role, t: Tessitura): List<Note> {
        val rng = c.rng("ambient")
        val out = ArrayList<Note>()
        var prev = t.centre
        // A constellation of three to five degrees belongs to the theme and keeps coming back in new orders.
        val th = c.themeRng("stars")
        val stars = IntArray(3 + th.nextInt(3)) { th.nextInt(c.mode.size) }
        val step = maxOf(c.barQ / 2, 1.4 / c.qSec) / Math.sqrt(c.pace)
        var q = if (c.has(Role.PAD) || c.has(Role.CHORDS) || c.has(Role.ARP)) rng.nextInt(3).toDouble() else 0.0
        val pPlay = (0.35 + 0.55 * c.style.density) * minOf(1.0, 0.4 + 0.6 * c.pace)
        while (q < c.bodyQ - 1) {
            if (rng.nextDouble() < pPlay || out.isEmpty()) {
                val chord = c.harmony.at(q)
                val cand = (t.low..t.high).filter { s -> val pc = mod(c.mode.cents(s, chord), 1200); (chord.has(pc) || c.mode.degree(s) in stars) && !(chord.has(pc - 100) && !chord.has(pc)) }
                if (cand.isNotEmpty()) {
                    val s = cand.minByOrNull { s -> abs(s - prev) * 0.35 + abs(s - t.centre) * 0.25 + (if (abs(s - prev) < 0.5) 2.0 else 0.0) + (if (c.mode.degree(s) in stars) 0.0 else 1.0) + rng.nextDouble() * 2.2 }!!
                    val d = minOf(step * rng.range(1.0f, 2.2f), c.bodyQ - q)
                    out.add(Note(role, q, d, c.mode.pitch(s, chord), 0.5 * c.dynamic, Articulation.LEGATO))
                    if (rng.chance(0.25f)) { // soft answer a chord tone higher
                        val up = cand.firstOrNull { it >= s + 2 }
                        if (up != null) out.add(Note(role, q + step * 0.5, d * 0.6, c.mode.pitch(up, chord), 0.36 * c.dynamic, Articulation.LEGATO))
                    }
                    prev = s.toDouble()
                }
            }
            q += step * (if (rng.chance(0.3f)) 1.5 else 1.0)
            q = Math.round(q * 2) / 2.0
        }
        mono(out)
        if (c.plan.final) finalTone(c, role, t, out)
        return out
    }

    /** A short cell loops against the bar and changes by one note at a time. Accents therefore wander, which is the whole interest. */
    fun minimal(c: SectionContext, role: Role, t: Tessitura): List<Note> {
        val th = c.themeRng("cell"); val rng = c.rng("cell")
        val p = Profiles.of(c.style.melody)
        val pq = MelodyWriter.perQuarter(c, p)
        val unit = if (pq > 2.6 && c.groove.id.unit != 8) 0.25 else if (pq > 0.9) 0.5 else 1.0
        // Never the length of the bar, or the pattern would just sit there.
        val barUnits = Math.round(c.barQ / unit).toInt()
        val len = listOf(5, 6, 7, 9, 10).filter { barUnits % it != 0 }.let { th.pick(it) }
        val cell = IntArray(len) { if (it > 0 && th.chance((0.42 - 0.25 * c.style.density).toFloat())) Int.MIN_VALUE else th.nextInt(5) - 1 }
        val out = ArrayList<Note>()
        var i = 0
        var q = 0.0
        var reps = 0
        val rotate = c.plan.occurrence % len
        while (q < c.bodyQ - 1e-6) {
            val phase = ((q / c.phraseQ) % 1.0)
            val resting = c.plan.phrases > 1 && phase > 0.8 && c.plan.kind != Kind.INTRO
            val x = cell[(i + rotate) % len]
            if (x != Int.MIN_VALUE && !resting) {
                val chord = c.harmony.at(q)
                var s = (t.centre + x * t.size / 6.0).let { Math.round(it).toInt() }
                val strong = i % len == 0 || q % c.barQ < 1e-6
                // Accented notes settle on the harmony, others keep the cell's own colour unless they grate.
                fun rough(st: Int): Boolean { val pc = mod(c.mode.cents(st, chord), 1200); return if (strong) !chord.has(pc) else chord.has(pc - 100) && !chord.has(pc) }
                var k = 0
                while (rough(s) && k < 4) { k++; s += if (k % 2 == 1) k else -k }
                val swell = 0.05 * sin(q / c.phraseQ * 2 * Math.PI)
                out.add(Note(role, q, unit * 0.92, c.mode.pitch(s.coerceIn(t.low, t.high), chord), ((if (strong) 0.56 else 0.46) + swell) * c.dynamic))
            }
            q += unit; i++
            if (i % len == 0) {
                reps++
                if (reps % 2 == 0) { val j = 1 + rng.nextInt(len - 1); cell[j] = if (cell[j] == Int.MIN_VALUE) rng.nextInt(5) - 1 else if (rng.chance(0.25f)) Int.MIN_VALUE else (cell[j] + (if (rng.chance(0.5f)) 1 else -1)).coerceIn(-2, 5) }
            }
        }
        if (c.plan.final) finalTone(c, role, t, out)
        return out
    }

    /**
     * A tune carried by its own accompaniment, as a guitarist or pianist plays alone. The tune is made of motifs like any other;
     * the hand fills the time between its notes with figures invented for each phrase, runs that lead into the next tune note, and the odd silence.
     */
    fun arpeggioTune(c: SectionContext, role: Role, t: Tessitura): List<Note> {
        val p = Profiles.of(c.style.melody)
        val rng = c.rng("arp"); val th = c.themeRng("arp")
        val out = ArrayList<Note>()
        val unit = if (c.groove.id.unit == 8) 0.5 else if (c.qSec > 0.7 && c.style.density > 0.55f || c.plan.summit && c.qSec > 0.62) 0.25 else 0.5
        // The tune itself moves at a singing pace whatever the hand does underneath.
        val pace = ((0.75 + 0.75 * c.style.density + 0.25 * c.plan.level) * c.qSec * c.pace).coerceIn(0.3, 1.5)
        val singing = Profiles.of(MelodyId.LYRICAL)
        fun motif(r: Rng, s: Int, k: Double) = Profiles.motif(c.groove, c.slotStart(0, s), c.slotEnd(0, s), pace * k, singing, r)
        // Left alone in somebody else's piece, the player has that piece's theme in hand.
        val (a, b) = if (c.style.melody == MelodyId.ARPEGGIO_TUNE) motif(th, 0, 0.9).let { it to motif(th, 1, 1.15) } else MelodyWriter.motifs(c, p, c.themeRng("motifs"))
        val schemes = List(3) { th.pick(p.schemes) }
        val own = List(2) { figure(th) }
        var last = Int.MIN_VALUE
        for (ph in 0 until c.plan.phrases) {
            val close = ph == c.plan.phrases - 1
            val raws = ArrayList<Raw>()
            // The third phrase brings a new idea, and later verses more of them.
            val other = if (ph % 4 == 2 || (c.plan.occurrence > 0 && rng.chance(0.45f))) motif(rng, 1, rng.range(0.85f, 1.3f).toDouble()) else b
            val scheme = (if (rng.chance(0.3f)) rng.pick(p.schemes) else schemes[ph % 3]).split(" ")
            val lift = if (close) 0.5 else doubleArrayOf(0.0, 1.0, 2.0, 0.5)[ph % 4]
            for (s in 0..2) {
                val from = c.slotStart(ph, s); val room = c.slotEnd(ph, s) - from
                val m = if (scheme[s][0] == 'a') a else other
                val shift = scheme[s].count { it == '+' } - scheme[s].count { it == '-' } + lift + rng.nextDouble() * 0.8
                for ((i, h) in m.hits.withIndex()) if (h.at < room - 0.1) raws.add(Raw(from + h.at, minOf(h.dur, room - h.at), t.centre + shift + m.shape[i], if (i == 0) Int.MIN_VALUE else m.shape[i] - m.shape[i - 1]))
            }
            val cad = c.slotStart(ph, 3); val end = c.slotEnd(ph, 3)
            val chord3 = c.harmony.at(cad)
            raws.add(Raw(cad, end - cad, t.centre - 0.5, Int.MIN_VALUE, goal = if (close && chord3.root == 0) intArrayOf(0) else (0 until c.mode.size).filter { chord3.has(c.mode.cents(it, chord3)) }.toIntArray().orTonic()))
            // A held note is never longer than the string would sing.
            var i = 0
            while (i < raws.size) { val r = raws[i]; if (r.goal == null && r.dur >= 2 && r.dur * c.qSec > 2.2) { raws[i] = Raw(r.at, r.dur / 2, r.target, r.wish); raws.add(i + 1, Raw(r.at + r.dur / 2, r.dur / 2, r.target + rng.range(-1, 2), Int.MIN_VALUE)) }; i++ }
            val steps = LineSearch(c, t, p, rng).solve(raws, last); last = steps.last()

            val fig = if (ph < 2 && c.plan.occurrence == 0) own[ph % 2] else if (rng.chance(0.3f)) own[rng.nextInt(2)] else figure(rng)
            val turn = rng.chance(0.5f)
            val away = rng.nextInt(4) // how the hand leaves the cadence: up, down, held chord, or the figure goes on
            for ((n, r) in raws.withIndex()) {
                val cadence = n == raws.size - 1
                // The hand lifts before the next phrase.
                val until = if (cadence) end - minOf(0.28 / c.qSec, (end - cad) * 0.3) else raws[n + 1].at
                val top = c.mode.pitch(steps[n], c.harmony.at(r.at))
                out.add(Note(role, r.at, until - r.at, top, (if (cadence) 0.58 else 0.62 + 0.05 * c.groove.strength(r.at - Math.floor(r.at / c.barQ + 1e-6) * c.barQ)) * c.dynamic, Articulation.LEGATO))
                val next = if (cadence) Int.MIN_VALUE else steps[n + 1]
                val gap = if (cadence) 0 else next - steps[n]
                // Steps between two tune notes a third or more apart, or a neighbour before a repeated one.
                val links = if (cadence || !rng.chance(0.5f)) 0 else if (abs(gap) >= 2) minOf(abs(gap) - 1, 2) else if (gap == 0) 1 else 0
                val slots = Math.ceil((until - r.at) / unit - 1e-6).toInt()
                for (j in 1 until slots) {
                    val q = r.at + j * unit
                    if (q >= until - 0.05) break
                    val chord = c.harmony.at(q)
                    val left = slots - j
                    if (left <= links) {
                        val st = if (gap == 0) steps[n] + (if (turn) 1 else -1) else next - left * (if (gap > 0) 1 else -1)
                        out.add(Note(role, q, unit, c.mode.pitch(st, chord, gap < 0), 0.48 * c.dynamic, Articulation.LEGATO)); continue
                    }
                    if (rng.chance(if (c.plan.still) 0.62f else 0.07f)) continue
                    val below = chordTonesBelow(c, chord, top)
                    if (below.isEmpty()) continue
                    val k = Math.round(q / unit).toInt()
                    val x = if (cadence) when (away) { 0 -> maxOf(1, 5 - j); 1 -> minOf(j, 5); 2 -> if (j > 3) continue else 4 - j; else -> fig[mod(k, fig.size)] } else fig[mod(if (turn && k / fig.size % 2 == 1) -k else k, fig.size)]
                    if (cadence && j * unit * c.qSec > 2.6 && j % 2 == 1) continue
                    out.add(Note(role, q, minOf(unit * 2.2, until - q), below[(x - 1).let { i -> val turnRound = maxOf(1, 2 * (below.size - 1)); val m = i % turnRound; if (m < below.size) m else turnRound - m }], (if (c.groove.strength(q - Math.floor(q / c.barQ + 1e-6) * c.barQ) > 0.6) 0.42 else 0.36) * c.dynamic))
                }
            }
        }
        if (c.plan.final) finalTone(c, role, t, out)
        return out
    }

    /** A hand pattern: which chord tone below the tune comes next, 1 the nearest. Lengths other than the bar make it wander over the beat. */
    private fun figure(r: Rng): IntArray {
        val n = r.pick(listOf(4, 6, 8, 8, 8, 12, 16, 7))
        val f = IntArray(n)
        var dir = if (r.chance(0.5f)) 1 else -1
        f[0] = 1 + r.nextInt(4)
        for (i in 1 until n) {
            if (r.chance(0.4f)) dir = -dir
            var x = f[i - 1] + dir * (if (r.chance(0.3f)) 2 else 1)
            if (x !in 1..5) { dir = -dir; x = f[i - 1] + dir }
            f[i] = x
        }
        return f
    }

    fun chordTonesBelow(c: SectionContext, chord: Chord, top: Double): List<Double> {
        val out = ArrayList<Double>()
        for (o in 0..9) for (pc in chord.pcs) { val x = c.plan.tonic - 24 + o * 12 + pc / 100.0; if (x < top - 1.9 && x > top - (if (c.plan.summit) 21 else 15)) out.add(x) }
        return out.sortedDescending()
    }

    private fun mono(notes: MutableList<Note>) {
        notes.sortBy { it.at }
        for (i in 0 until notes.size - 1) notes[i].dur = minOf(notes[i].dur, notes[i + 1].at - notes[i].at + 0.5).coerceAtLeast(0.25)
    }
}
