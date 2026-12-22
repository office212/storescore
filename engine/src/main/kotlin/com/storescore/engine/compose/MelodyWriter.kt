package com.storescore.engine.compose

import com.storescore.engine.model.Articulation
import com.storescore.engine.model.MelodyId
import com.storescore.engine.model.Rng
import com.storescore.engine.model.Role
import com.storescore.engine.model.ScaleId
import kotlin.math.abs

/** Register plan of a voice inside one section: usable steps, where the tonic lies, and where the line wants to be. */
internal class Tessitura(c: SectionContext, v: Voice) {
    val low: Int
    val high: Int
    val tonic: Int
    val centre: Double
    val size = c.mode.size

    init {
        var a = c.mode.nearestStep(v.lo); while (c.mode.pitch(a) < v.lo - 0.01) a++
        var b = c.mode.nearestStep(v.hi); while (c.mode.pitch(b) > v.hi + 0.01) b--
        if (b - a < size) b = a + size
        val monodic = c.world == HarmonicWorld.MONODIC || c.style.melody == MelodyId.NIGUN || c.style.melody == MelodyId.CHANT
        // Modal tunes need the tonic near the bottom with an octave above it; tonal tunes may sit around it.
        var t = Math.floorDiv(a, size) * size
        while (t < a + (if (monodic) 1 else 0)) t += size
        // The comfortable middle, a little below the arithmetic one: background music should not sit in a bright top register.
        val heart = (v.lo + v.hi) / 2 - 1.5
        if (!monodic) t = (Math.floorDiv(a, size) - 1..Math.floorDiv(b, size) + 1).map { it * size }.filter { it >= a - 2 && it <= b - 2 }.minByOrNull { abs(c.mode.pitch(it) + 4 - heart) } ?: t
        tonic = t
        val mid = (t + 2.5 + c.mode.nearestStep(heart)) / 2
        val ideal = when (c.plan.stage) { 0 -> if (monodic) t + 1.5 else mid; 1 -> if (monodic) t + c.plan.scale.dominant + 0.5 else mid + 1.8 * size / 7; 2 -> t + size - 0.5; else -> t + c.plan.scale.dominant * 0.7 }
        centre = ideal.coerceIn(a + 2.0, b - 2.0)
        // Two octaves of compass sound like exercises; a tune lives in about a tenth.
        val reach = size * 0.95 + 1
        low = maxOf(a, Math.floor(centre - reach).toInt()); high = minOf(b, Math.ceil(centre + reach).toInt())
    }
}

internal class Raw(
    @JvmField val at: Double, @JvmField val dur: Double, @JvmField val target: Double,
    /** Interval the motif asks for from the previous note, or MIN_VALUE when free. */
    @JvmField val wish: Int, @JvmField val soft: Boolean = false, @JvmField val goal: IntArray? = null,
)

/** Writes the tune of a section: motifs on a phrase plan, pitched by a search that weighs harmony, shape and singability together. */
internal object MelodyWriter {
    /** Alone on the stage a movement in single notes is the contrast to all the figuration. */
    private fun plain(c: SectionContext) = c.plan.character != null && c.style.instruments.size == 1 && (c.plan.texture == Texture.CHORALE || c.plan.texture == Texture.ALONE)

    private fun selfAccompanied(c: SectionContext, v: Voice): Boolean {
        if (c.plan.character == null || c.world == HarmonicWorld.MONODIC || c.plan.kind == Kind.ENDING) return false
        // A suite for one instrument has nobody else to break the chords.
        if (c.style.instruments.size == 1) return !v.breathes && c.plan.texture in setOf(Texture.ARPEGGIO, Texture.OSTINATO, Texture.OCTAVES)
        return v.decays && c.plan.texture == Texture.ALONE && c.plan.roles.size == 1
    }

    private val broad = listOf("ax = b c", "ax = a- c", "ax = ai c")

    fun write(c: SectionContext, role: Role, voice: Voice): List<Note> {
        val t = Tessitura(c, voice)
        val notes = when {
            c.plan.kind == Kind.TAQSIM -> FreeMelody.taqsim(c, role, t)
            c.style.melody == MelodyId.TAQSIM && c.plan.kind == Kind.INTERLUDE -> FreeMelody.taqsim(c, role, t)
            c.style.melody == MelodyId.AMBIENT_TONES -> FreeMelody.ambient(c, role, t)
            c.style.melody == MelodyId.MINIMAL_CELLS -> FreeMelody.minimal(c, role, t)
            // A pianist or guitarist left alone plays tune and accompaniment at once.
            c.style.melody == MelodyId.ARPEGGIO_TUNE && !plain(c) || selfAccompanied(c, voice) -> FreeMelody.arpeggioTune(c, role, t)
            else -> phrased(c, role, t, voice)
        }
        return Ornaments.apply(c, notes, voice)
    }

    fun perQuarter(c: SectionContext, p: Profile): Double {
        val calm = 0.74 + 0.25 * c.style.energy + 0.25 * c.plan.level + (if (c.plan.kind == Kind.SOLO) 0.18 else 0.0) - (if (c.plan.kind == Kind.INTERLUDE) 0.2 else 0.0)
        return (lerp(p.slow, p.fast, c.style.density.toDouble()) * calm * c.qSec * c.pace * (if (c.plan.summit) 1.2 else 1.0)).coerceIn(0.2, 4.0)
    }

    /** Notes per quarter for the motifs themselves. In long pieces it does not depend on how full the section is, so a theme that comes back is the same theme. */
    private fun themePace(c: SectionContext, p: Profile): Double =
        if (c.plan.character == null) perQuarter(c, p)
        else ((lerp(p.slow, p.fast, c.style.density.toDouble())) * (0.86 + 0.25 * c.style.energy) * 60 / c.plan.themeQpm * c.pace).coerceIn(0.2, 4.0)

    /** The two ideas a theme is made of: the one that names it and the one that contrasts. */
    fun motifs(c: SectionContext, p: Profile, theme: Rng): Pair<Motif, Motif> {
        val pq = themePace(c, p)
        fun make(s: Int, k: Double) = Profiles.motif(c.groove, c.slotStart(0, s), c.slotEnd(0, s), pq * k, p, theme)
        val a = make(0, 0.95)
        return a to make(1, 1.15)
    }

    private fun phrased(c: SectionContext, role: Role, t: Tessitura, voice: Voice): List<Note> {
        val p = if (c.simcha) Profiles.simcha else Profiles.of(c.style.melody)
        // The low and the high parts of a dance: the first stays home, the later ones climb.
        val climb = c.simcha && (c.plan.theme == 'B' || c.plan.theme == 'C')
        val book = if (climb) Profiles.climbing else p.schemes
        val theme = c.themeRng("motifs"); val fresh = c.rng("melody")
        val pq = perQuarter(c, p)
        val occ = c.plan.occurrence
        val solo = c.plan.kind == Kind.SOLO
        val s0 = c.phraseStart(0)
        val slotA = c.slotStart(0, 0) to c.slotEnd(0, 0); val slotB = c.slotStart(0, 1) to c.slotEnd(0, 1)
        fun make(r: Rng, s: Pair<Double, Double>, k: Double) = Profiles.motif(c.groove, s.first, s.second, pq * k, p, r)
        // a names the theme; b contrasts with it. They belong to the theme letter, so every return is recognisable.
        val (a, b) = motifs(c, p, theme)
        val schemes = List(4) { theme.pick(book) }
        val shapes = List(4) { theme.nextInt(4) }
        val b2 = if (occ % 2 == 1 || solo) make(fresh, slotB, 1.2) else b
        val a2 = if (solo) make(fresh, slotA, 1.1) else if (occ >= 2 && fresh.chance(0.35f)) a.inverted() else a
        val lift = when { occ == 0 -> 0.0; occ % 3 == 1 -> 0.7; occ % 3 == 2 -> -0.5; else -> 1.2 }
        val scaleK = t.size / 7.0

        val out = ArrayList<Note>()
        var last = Int.MIN_VALUE
        val n = c.plan.phrases
        for (ph in 0 until n) {
            val finalPhrase = c.plan.final && ph == n - 1
            var scheme = if (ph % 2 == 1 && !solo && fresh.chance(0.5f)) schemes[0] else schemes[ph % 4]
            if (solo) scheme = fresh.pick(book)
            if (occ > 0 && ph == n - 1 && fresh.chance(0.5f)) scheme = fresh.pick(book)
            var tokens = scheme.split(" ")
            if (tokens[0] == "_" && ph == 0 && !c.has(Role.CHORDS) && !c.has(Role.ARP) && !c.has(Role.PAD)) tokens = listOf("a") + tokens.drop(1)
            // The theme remembered: its first idea at half speed, over two slots.
            if (c.plan.broad && ph % 2 == 0) tokens = fresh.pick(broad).split(" ")
            if (finalPhrase) tokens = listOf("a", "b", "b-", "w")
            else if (ph == n - 1 && tokens[3] != "c") tokens = tokens.take(3) + "c"
            val arc = arc(ph, n, shapes[ph % 4], c)
            val raws = ArrayList<Raw>()
            if (ph > 0 && tokens[0] != "_" && fresh.chance(p.pickup.toFloat())) pickup(c, ph, raws, t, arc[0], fresh, scaleK)
            for ((s, tok) in tokens.withIndex()) {
                val from = c.slotStart(ph, s); val to = c.slotEnd(ph, s)
                val anchor = t.centre + (arc[s] * p.span + lift + (if (climb) 0.9 * minOf(ph, 3) else 0.0)) * scaleK
                when (tok[0]) {
                    '_', '=' -> {}
                    'c' -> cadence(c, raws, from, to, anchor, t, p, pq, fresh, ph == n - 1)
                    'w' -> approach(c, raws, from, to, t, fresh)
                    else -> {
                        var m = if (tok[0] == 'a') (if (ph % 2 == 0 || !solo) a2 else a2) else (if (ph == n - 1) b2 else b)
                        if ('i' in tok) m = m.inverted()
                        val stretch = tok.length > 1 && tok[1] == 'x'
                        val shift = tok.count { it == '+' } * 1.0 - tok.count { it == '-' } * 1.0 - (if ('e' in tok) 2.0 else 0.0)
                        val room = if (stretch) c.slotEnd(ph, s + 1) - from else to - from
                        val hits = if (stretch) m.stretched(2.0).hits else m.hits
                        // The slot may be shorter than the motif when a bar divides unevenly.
                        for ((i, h) in hits.withIndex()) if (h.at < room - 0.1) raws.add(
                            Raw(from + h.at, minOf(h.dur, room - h.at), anchor + shift + m.shape[i], if (i == 0) Int.MIN_VALUE else m.shape[i] - m.shape[i - 1], 'e' in tok),
                        )
                    }
                }
            }
            if (raws.isEmpty()) continue
            if (occ > 0 || ph >= 2) vary(raws, c, fresh, 0.1 + 0.05 * minOf(occ, 4), pq)
            breathe(raws, c, voice)
            val steps = LineSearch(c, t, p, fresh).solve(raws, last)
            last = steps.last()
            render(c, role, raws, steps, p, voice, out, t)
        }
        if (s0 > 0 && out.isEmpty()) return out
        return out
    }

    /** Height of the four slots of a phrase. One phrase of the section, about two thirds in, carries the climax. */
    private fun arc(ph: Int, n: Int, variant: Int, c: SectionContext): DoubleArray {
        val climax = if (n == 1) 0 else ((n - 1) * 0.67).let { Math.round(it).toInt() }
        if (c.plan.stage == 3) return doubleArrayOf(2.0, 1.0, 0.0, -1.5)
        val base = if (ph == climax) arrayOf(doubleArrayOf(1.0, 3.0, 2.0, -0.5), doubleArrayOf(0.5, 1.5, 3.5, 0.0), doubleArrayOf(2.0, 3.0, 1.0, -0.5), doubleArrayOf(0.0, 2.5, 3.0, 0.0))[variant]
        else arrayOf(doubleArrayOf(0.0, 1.0, 1.5, 0.0), doubleArrayOf(1.0, 0.0, 1.0, -0.5), doubleArrayOf(-0.5, 0.5, 1.5, 1.0), doubleArrayOf(0.5, 1.5, 0.0, -1.0))[variant]
        return base
    }

    private fun pickup(c: SectionContext, ph: Int, raws: MutableList<Raw>, t: Tessitura, level: Double, rng: Rng, k: Double) {
        val unit = if (c.simcha) (if (rng.chance(0.65f)) 0.25 else 0.5) else if (c.qSec < 0.42 && c.groove.id.unit != 8) 1.0 else 0.5
        val n = if (c.simcha && unit == 0.25) 2 + rng.nextInt(2) else 1 + rng.nextInt(if (unit == 0.5) 3 else 2)
        val start = c.phraseStart(ph)
        for (i in n downTo 1) raws.add(Raw(start - i * unit, unit, t.centre + (level - i) * k, if (i == n) Int.MIN_VALUE else 1, soft = true))
    }

    /** A cadence slot: a few notes of approach, a goal note on a strong beat, then air. */
    private fun cadence(c: SectionContext, raws: MutableList<Raw>, from: Double, to: Double, anchor: Double, t: Tessitura, p: Profile, pq: Double, rng: Rng, close: Boolean) {
        val seg = Profiles.segments(c.groove, from, to)
        val at = if (seg.size >= 3 && rng.chance(0.6f)) seg[seg.size / 2].first else if (seg.size == 2 && rng.chance(0.45f)) seg[1].first else from
        if (at > from + 0.1) for (h in Profiles.rhythm(c.groove, from, at, pq, p, rng)) raws.add(Raw(from + h.at, h.dur, anchor, Int.MIN_VALUE))
        val hold = ((to - at) * (0.55 + 0.25 * rng.nextDouble())).coerceAtMost(3.2 / c.qSec)
        raws.add(Raw(at, maxOf(0.5, hold), anchor, Int.MIN_VALUE, goal = goals(c, at, close)))
    }

    private fun goals(c: SectionContext, at: Double, close: Boolean): IntArray {
        val chord = c.harmony.at(at)
        val home = chord.root == 0
        return when {
            close && home -> intArrayOf(0)
            c.world == HarmonicWorld.MONODIC -> if (close) intArrayOf(0) else intArrayOf(c.plan.scale.dominant)
            else -> (0 until c.mode.size).filter { chord.has(c.mode.cents(it, chord)) }.toIntArray().let { if (it.isEmpty()) intArrayOf(0) else it }
        }
    }

    /** Last slot before the closing chord: broad notes leading into the tonic, which sounds with the final harmony. */
    private fun approach(c: SectionContext, raws: MutableList<Raw>, from: Double, to: Double, t: Tessitura, rng: Rng) {
        val seg = Profiles.segments(c.groove, from, to)
        for ((i, s) in seg.withIndex()) {
            val len = s.second - s.first
            if (len >= 2 && rng.chance(0.6f)) { raws.add(Raw(s.first, len / 2, t.tonic + 2.5 - i, Int.MIN_VALUE)); raws.add(Raw(s.first + len / 2, len / 2, t.tonic + 1.5 - i, Int.MIN_VALUE)) }
            else raws.add(Raw(s.first, len, t.tonic + 2.0 - i, Int.MIN_VALUE))
        }
        raws.add(Raw(c.bodyQ, 4.0, t.tonic.toDouble(), Int.MIN_VALUE, goal = intArrayOf(0)))
    }

    /** Surface development of a returning theme: long notes broken into two, or pairs of short ones joined. */
    private fun vary(raws: MutableList<Raw>, c: SectionContext, rng: Rng, amount: Double, pq: Double) {
        var i = 0
        while (i < raws.size - 1) {
            val r = raws[i]; val nx = raws[i + 1]
            if (r.goal == null && r.dur >= 1.0 && r.dur * c.qSec > 0.45 && rng.nextDouble() < amount) {
                raws[i] = Raw(r.at, r.dur / 2, r.target, r.wish, r.soft)
                raws.add(i + 1, Raw(r.at + r.dur / 2, r.dur / 2, (r.target + nx.target) / 2 + (if (rng.chance(0.5f)) 1 else 0), Int.MIN_VALUE, r.soft)); i++
            } else if (r.goal == null && nx.goal == null && r.dur <= 0.5 && abs(r.at + r.dur - nx.at) < 1e-6 && c.groove.strength(nx.at - Math.floor(nx.at / c.barQ + 1e-6) * c.barQ) < 0.35 && rng.nextDouble() < amount * 0.8) {
                raws[i] = Raw(r.at, r.dur + nx.dur, r.target, r.wish, r.soft); raws.removeAt(i + 1)
            }
            i++
        }
    }

    /** No line runs longer than a player could breathe, and no singer would. */
    private fun breathe(raws: MutableList<Raw>, c: SectionContext, voice: Voice) {
        val limit = if (voice.breathes) 5.0 else 8.0
        var since = raws[0].at
        var i = 1
        while (i < raws.size) {
            val gap = raws[i].at - (raws[i - 1].at + raws[i - 1].dur)
            if (gap * c.qSec > 0.22) since = raws[i].at
            else if ((raws[i].at - since) * c.qSec > limit) {
                val r = raws[i - 1]
                val d = maxOf(0.25, r.dur - 0.35 / c.qSec)
                raws[i - 1] = Raw(r.at, if (d < r.dur) d else r.dur, r.target, r.wish, r.soft, r.goal)
                if (r.dur * c.qSec < 0.5 && raws[i].goal == null && raws.size > 4) { raws.removeAt(i); if (i < raws.size) since = raws[i].at; continue }
                since = raws[i].at
            }
            i++
        }
    }

    private fun render(c: SectionContext, role: Role, raws: List<Raw>, steps: IntArray, p: Profile, voice: Voice, out: MutableList<Note>, t: Tessitura) {
        val top = steps.max()
        for ((i, r) in raws.withIndex()) {
            val falling = i + 1 < steps.size && steps[i + 1] < steps[i]
            val chord = c.harmony.at(minOf(r.at, c.bodyQ - 0.01)).let { if (r.at >= c.bodyQ - 1e-6) HarmonyWriter.homeChord(c) else it }
            val inBar = r.at - Math.floor(r.at / c.barQ + 1e-6) * c.barQ
            val next = if (i + 1 < raws.size) raws[i + 1].at else r.at + r.dur + 1
            val joined = next - (r.at + r.dur) < 0.05
            var d = if (joined && r.goal == null) r.dur * (if (r.dur * c.qSec > 0.6) maxOf(p.legato, 0.85) else p.legato) else r.dur * 0.95
            if (voice.breathes && !joined) d = minOf(d, r.dur - 0.08 / c.qSec)
            // Prune a held note from the previous phrase that would run into a pickup.
            if (i == 0) out.lastOrNull()?.let { if (it.at + it.dur > r.at - 0.1) it.dur = maxOf(0.2, r.at - 0.1 - it.at) }
            val rise = (steps[i] - t.low).toDouble() / maxOf(1, t.high - t.low)
            var v = 0.56 + 0.1 * c.groove.strength(inBar) + 0.12 * rise + (if (steps[i] == top) 0.04 else 0.0)
            if (r.soft) v *= 0.8
            if (r.goal != null) v *= 0.93
            val art = when { p.legato < 0.75 && r.dur <= 0.5 -> Articulation.STACCATO; p.legato >= 0.95 && joined -> Articulation.LEGATO; else -> Articulation.NORMAL }
            out.add(Note(role, r.at, maxOf(0.12, d), c.mode.pitch(steps[i], chord, falling), v * c.dynamic, art))
        }
    }
}

/**
 * Second-order dynamic programming over scale steps. The state is the last two notes, so the search can see leaps that need recovering,
 * dissonances that need resolving, and a third identical note.
 */
internal class LineSearch(private val c: SectionContext, private val t: Tessitura, private val p: Profile, private val rng: Rng) {
    private val w = t.high - t.low + 1
    private var from = DoubleArray(0)
    private var to = DoubleArray(0)
    /** Augmented seconds are the flavour of Jewish, Balkan and Arabic modes and a blunder in classical minor. */
    private val augmented = when (moodOf(c.plan.scale)) {
        Mood.FREYGISH, Mood.UKRAINIAN -> 0.1
        else -> if (c.world != HarmonicWorld.TRIADIC || c.mode.size < 7) 0.1 else if (Ornaments.dialect(c.style) == Ornaments.Dialect.JEWISH || Ornaments.dialect(c.style) == Ornaments.Dialect.FLAMENCO) 0.5 else 2.6
    }

    fun solve(raws: List<Raw>, before: Int): IntArray {
        val n = raws.size
        val own = Array(n) { DoubleArray(w) }
        val tone = Array(n) { BooleanArray(w) }
        val leading = Array(n) { BooleanArray(w) }
        val heard = Array(n) { DoubleArray(w) }
        for ((i, r) in raws.withIndex()) {
            val chord = if (r.at >= c.bodyQ - 1e-6) HarmonyWriter.homeChord(c) else c.harmony.at(r.at)
            val inBar = r.at - Math.floor(r.at / c.barQ + 1e-6) * c.barQ
            val strength = c.groove.strength(inBar)
            val long = (r.dur * c.qSec / 0.9).coerceAtMost(1.5)
            for (s in 0 until w) {
                val step = t.low + s
                val cents = c.mode.cents(step, chord)
                heard[i][s] = cents / 100.0
                val pc = mod(cents, 1200)
                val isTone = chord.has(pc)
                tone[i][s] = isTone
                leading[i][s] = pc in 1090..1110 && chord.has(1100)
                var x = abs(step - r.target) * 0.72 * 7 / t.size + rng.nextDouble() * 0.4
                if (c.world == HarmonicWorld.MONODIC) {
                    // On a drone every degree is at home; the tonic, the ghammaz and the third are simply better places to stay.
                    val d = c.mode.degree(step)
                    if (d != 0 && d != c.plan.scale.dominant && d != 2) x += 0.45 * (strength + long) * p.strong
                } else if (!isTone) {
                    x += (1.5 * strength * strength + 1.1 * long * strength + 0.35 * long) * p.strong
                    // A semitone above a chord tone is the one dissonance that sounds like a mistake when held.
                    if (chord.has(pc - 100)) x += 1.6 * (long + strength * 0.5)
                }
                // The blue fifth is a passing colour; leaning on it all night is tiring.
                if (c.plan.scale == ScaleId.BLUES && c.mode.degree(step) == 3 && !isTone) x += 1.2 + 1.5 * strength
                r.goal?.let { g -> x += if (c.mode.degree(step) in g) abs(step - r.target) * 0.1 else 9.0 }
                own[i][s] = x
            }
        }
        val inf = 1e9
        from = heard[0]; to = heard[0]
        var cur = Array(w) { DoubleArray(w) { inf } }
        val back = Array(n) { Array(w) { IntArray(w) } }
        for (s in 0 until w) { val b = if (before == Int.MIN_VALUE) s else (before - t.low).coerceIn(0, w - 1); val k = own[0][s] + (if (before == Int.MIN_VALUE) 0.0 else interval(b, s) * 0.5); if (k < cur[b][s]) cur[b][s] = k }
        for (i in 1 until n) {
            val nxt = Array(w) { DoubleArray(w) { inf } }
            val gap = raws[i].at - (raws[i - 1].at + raws[i - 1].dur)
            val soften = if (gap >= 0.45) 0.55 else 1.0
            val wish = raws[i].wish
            from = heard[i - 1]; to = heard[i]
            val leaps = Array(w) { b -> DoubleArray(w) { s -> interval(b, s) * soften } }
            for (a in 0 until w) for (b in 0 until w) {
                val base = cur[a][b]
                if (base >= inf) continue
                val l1 = b - a
                for (s in 0 until w) {
                    val iv = s - b
                    var k = leaps[b][s]
                    if (wish != Int.MIN_VALUE) k += p.fidelity * minOf(3, abs(iv - wish))
                    if (abs(l1) >= 3) { if (iv == 0) k += 0.3 else if ((iv > 0) == (l1 > 0)) k += (if (abs(iv) >= 2) 2.6 else 0.9) * soften else if (abs(iv) >= 4) k += 1.0 }
                    if (iv == 0 && l1 == 0) k += 0.7 + p.repeat
                    if (!tone[i - 1][b] && c.world != HarmonicWorld.MONODIC) { if (abs(iv) >= 2) k += 1.7 * soften; if (abs(l1) >= 3) k += 0.8 }
                    if (leading[i - 1][b] && !leading[i][s] && iv != 1) k += 0.9 * soften
                    val total = base + k + own[i][s]
                    if (total < nxt[b][s]) { nxt[b][s] = total; back[i][b][s] = a }
                }
            }
            cur = nxt
        }
        var ba = 0; var bb = 0; var best = Double.MAX_VALUE
        for (a in 0 until w) for (b in 0 until w) if (cur[a][b] < best) { best = cur[a][b]; ba = a; bb = b }
        val out = IntArray(n)
        out[n - 1] = bb + t.low
        var a = ba; var b = bb
        for (i in n - 1 downTo 1) { val pa = back[i][a][b]; out[i - 1] = a + t.low; b = a; a = pa }
        return out
    }

    private fun interval(a: Int, b: Int): Double {
        val d = abs(to[b] - from[a])
        val k = when {
            d < 0.1 -> return 0.35 + p.repeat
            d <= 2.6 -> return 0.0
            abs(a - b) == 1 && d in 2.7..3.3 -> augmented
            d <= 4.6 -> if (abs(a - b) == 1) 0.15 else 0.45
            d <= 5.2 -> 0.75
            d <= 6.6 -> 1.9
            d <= 7.2 -> 1.0
            d <= 9.6 -> 1.8
            d in 11.9..12.1 -> 1.9
            else -> 4.5
        }
        return k * p.leap
    }
}
