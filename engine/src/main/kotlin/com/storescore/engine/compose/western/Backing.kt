package com.storescore.engine.compose.western

import com.storescore.engine.compose.Chord
import com.storescore.engine.compose.HarmonicWorld
import com.storescore.engine.compose.Kind
import com.storescore.engine.compose.Note
import com.storescore.engine.compose.Texture
import com.storescore.engine.compose.Voice
import com.storescore.engine.compose.Voicer
import com.storescore.engine.compose.fold
import com.storescore.engine.model.*
import com.storescore.engine.model.AccompId.*
import kotlin.math.abs

/** Harmony as the instrument at hand plays it, never in the way of the tune. */
internal class Backing(private val c: Stage, private val role: Role) {
    private val p = c.band.of(role)
    private val style = c.style
    private val rng = c.rng("backing-$role")
    /** Choices that make the accompaniment of one theme itself, whenever that theme returns. */
    private val habit = c.themeRng("backing-$role")
    /** One player with the tune in his fingers has only a few left for the harmony. */
    private val shared = c.s.tune != null && c.style.instruments[role] == c.style.instruments[c.s.tune]
    private val reg: Voice = c.band.register(role).let { r ->
        val t = c.tuneLow ?: return@let r
        if (c.over && !shared && p.voice.hi >= maxOf(74.0, c.tuneHigh!! + 13)) { val lo = maxOf(r.lo, c.tuneHigh!! + 3); Voice(lo, minOf(p.voice.hi, lo + 14), r.breathes, r.decays, r.tremolo) }
        else if (c.over && !shared) Voice(r.lo, maxOf(r.hi, minOf(p.voice.hi, r.lo + 15)), r.breathes, r.decays, r.tremolo)
        else if (t - 3 < r.lo + 11) Voice(maxOf(minOf(p.floor.toDouble(), r.lo), 43.0, minOf(r.lo, t - 15)), maxOf(r.lo + 6, t - 3, if (p.hands == Hands.KEYS && p.floor < 48) 59.0 else 0.0), r.breathes, r.decays, r.tremolo) else r
    }
    private val alone = role == c.s.tune
    /** Someone has to supply the roots when there is no bass player. */
    private val low = !c.has(Role.BASS) && role == (c.band.harmonist ?: role) && c.plan.world != HarmonicWorld.MONODIC && p.hands != Hands.BOW && p.hands != Hands.SINGLE && p.hands != Hands.MALLETS && (p.floor <= 48 || p.hands == Hands.FRETS)
    /** A pianist never has less than an octave to spell a chord in; where that touches the tune, the note gives way when it happens. */
    private val least = if (p.hands == Hands.KEYS && p.floor < 48 && !shared) 59.0 else reg.lo + 8
    /** Lid on the chords: a third under the lower notes of the tune. */
    private val lid: Double = if (c.over || c.tuneLow == null) reg.hi else minOf(reg.hi, maxOf(c.tuneLow!! - 3, least))
    private val floorLow = maxOf(p.floor.toDouble(), if (p.hands == Hands.KEYS) 38.0 else p.floor.toDouble())
    private val out = ArrayList<Note>()
    private val start = c.from(role)
    private val voices = when { p.hands == Hands.FRETS -> 6; p.voices <= 3 -> p.voices; shared && low -> 2; shared -> 3; role == Role.PAD && c.has(Role.CHORDS) -> 3; style.color > 0.45f || p.hands == Hands.HARP -> 4; else -> 3 }
    private val grips: List<DoubleArray>
    /** With a bassist about, a jazz or funk guitarist stays off the low strings. */
    private val small = c.has(Role.BASS) && style.accomp in setOf(JAZZ_COMP, BOSSA_GUITAR, FUNK_STABS, SKANK, HOUSE_STABS, BLOCK_SOFT, BLOCK_RHYTHMIC)
    private val frets = p.tuning?.let { Fretboard(it, c.s.tonic) }

    init {
        val jazz = c.has(Role.BASS) && style.color > 0.4f && p.voices >= 3
        val v = Voicer(c.s.tonic, maxOf(reg.lo, if (p.hands == Hands.KEYS) (if (lid < 65) 48.0 else 50.0) else reg.lo).let { if (p.hands == Hands.ENSEMBLE && lid < 63 && p.floor <= 45) 45.0 else minOf(it, maxOf(48.0, p.floor.toDouble(), lid - 12)) }, lid, style.harmony == HarmonyId.CLASSICAL_FUNCTIONAL || style.harmony == HarmonyId.BAROQUE_SEQUENCE, p.hands == Hands.ENSEMBLE || p.hands == Hands.ORGAN || p.hands == Hands.MALLETS)
        var last = (reg.lo + lid) / 2
        grips = c.chart.spans.map { s ->
            // While this chord sounds the tune may dip lower than elsewhere.
            val top = if (c.over) lid else c.tuneIn(s.at, s.end)?.let { if (it < Stage.LOW) lid else minOf(lid, maxOf(it - 3, least)) } ?: lid
            // A guitarist finds a new grip for every chord, so one low corner of the tune does not cost the others their strings.
            val open = if (c.over) lid else c.tuneIn(s.at, s.end)?.let { if (it < Stage.LOW) lid else maxOf(minOf(it - 3, maxOf(reg.hi, 62.0)), least) } ?: lid
            if (frets != null && !(p.hands == Hands.FRETS && c.plan.world == HarmonicWorld.STACKED)) frets.shape(s.chord, low || !c.has(Role.BASS), maxOf(open, p.tuning!!.min() + 14.0)).let { g ->
                val up = if (small) g.filter { it >= 49 }.takeLast(4) else emptyList(); val h = if (up.size >= 3) up.toDoubleArray() else g
                if (!shared || h.size < 4) h else if (low) doubleArrayOf(h[0], h[h.size - 2], h[h.size - 1]) else h.takeLast(3).toDoubleArray()
            }.let { g -> if (!shared || !c.has(Role.BASS)) g else g.filter { it > 49 }.let { if (it.size >= 2) it.toDoubleArray() else g }
            }
            else if (p.voices == 1) {
                // A single line leans on the third and seventh and moves as little as it can.
                val good = s.chord.tones.filter { it in 270..430 || it in 880..1130 }.ifEmpty { s.chord.tones.toList() }
                val x = good.map { t -> val pc = c.s.tonic + (s.chord.root + t) / 100.0; (-3..5).map { pc + 12 * it }.filter { it in reg.lo - 0.5..maxOf(lid, reg.lo + 12) }.minByOrNull { abs(it - last) } ?: fold(pc, reg.lo, reg.hi) }.minBy { abs(it - last) }
                last = x; doubleArrayOf(x)
            } else v.next(s.chord, if (top - reg.lo < 13) minOf(3, voices) else voices, jazz, top)
        }
    }

    private fun grip(q: Double) = grips[c.chart.index(q)]
    private fun bassOf(ch: Chord): Double = fold(c.s.tonic + ch.bass / 100.0, floorLow, floorLow + 11.9)
    private fun fifthOf(ch: Chord): Double { val t = if (ch.tones.any { it == 700 }) 700 else ch.tones.filter { it in 500..800 }.firstOrNull() ?: ch.tones.last(); val b = bassOf(ch); val x = c.s.tonic + (ch.root + t) / 100.0; return fold(x, maxOf(floorLow, b - 6), b + 8) }

    private fun put(q: Double, d: Double, pitch: Double, v: Double, art: Articulation = Articulation.NORMAL, shift: Double = 0.0) {
        if (q < start - 1e-6 || q >= c.bodyQ - 0.05 || d <= 0) return
        out.add(Note(role, q, minOf(d, c.bodyQ - q), pitch, (v * c.dynamic).coerceIn(0.05, 0.98), art, shift = shift))
    }

    /** All notes together, rolled a little; strings are struck in order. [up] strokes catch the thin strings only. */
    private fun chord(q: Double, d: Double, v: Double, art: Articulation = Articulation.NORMAL, up: Boolean = false, top: Int = 99, at: Double = q) {
        var g = grip(at)
        if (p.hands == Hands.FRETS) {
            if (up) g = g.takeLast(3).toDoubleArray()
            val lag = if (v > 0.6) 0.007 else 0.011
            for ((i, x) in g.withIndex()) put(q, d, x, v * (if (up) 0.72 + 0.1 * i else 0.92 - 0.02 * i), art, shift = (if (up) g.size - 1 - i else i) * lag)
        } else {
            if (g.size > top) g = g.takeLast(top).toDoubleArray()
            val roll = if (p.hands == Hands.HARP) 0.028 else if (p.hands == Hands.KEYS && c.dance.not()) 0.004 else 0.0
            for ((i, x) in g.withIndex()) put(q, d, x, v * (if (i == g.size - 1) 1.0 else 0.88), art, shift = i * roll)
        }
    }

    private fun nextChange(q: Double): Double = c.chart.spans[c.chart.index(q)].end

    /** Does the tune rest here? Then there is room to say something. */
    private fun quiet(a: Double, b: Double): Boolean = c.tune.none { it.at < b - 0.05 && it.at + it.dur > a + 0.05 && it.at > a - 0.4 }

    fun write(id: AccompId): List<Note> {
        val soft = (if (alone) 0.8 else 1.0) * (if (c.s.kind == Kind.INTRO) 1.05 else 1.0)
        // A figure needs notes to run through; two of them are a chord, not a stream.
        val f = figure(id).let { if (it in moving && p.voices >= 3 && !low && grips.count { g -> g.size < 3 } * 3 > grips.size) (if (c.plan.speech == Speech.BOSSA) BOSSA_GUITAR else BLOCK_SOFT) else it }
        val sustained = p.hands == Hands.ENSEMBLE || p.hands == Hands.ORGAN || p.hands == Hands.BOW || p.hands == Hands.SINGLE
        when (f) {
            NONE, BLOCK_SOFT -> if (p.voices == 1) line(0.44 * soft) else if (sustained) held(0.44 * soft) else blocks(0.46 * soft)
            SUSTAINED -> if (sustained || p.hands == Hands.HARP) held(0.42 * soft) else blocks(0.44 * soft)
            TREMOLO_BED -> held(0.36 * soft, Articulation.TREMOLO)
            DRONE -> drone(0.42 * soft)
            HETEROPHONY -> drone(0.4 * soft)
            BLOCK_RHYTHMIC, HOUSE_STABS, FUNK_STABS -> accents(f, 0.52 * soft)
            JAZZ_COMP -> comp(0.5 * soft)
            STRUM_FOLK, STRUM_POP -> strum(f, 0.54 * soft)
            RASGUEADO -> rasgueado(0.56 * soft)
            BOSSA_GUITAR -> bossa(0.5 * soft)
            SKANK -> skank(0.55 * soft)
            MONTUNO -> montuno(0.52 * soft)
            STRIDE, OOM_PAH -> oompah(f, 0.52 * soft)
            else -> broken(f, 0.44 * soft)
        }
        return out
    }

    /** What the written figure becomes in these hands and in this section. */
    private fun figure(id: AccompId): AccompId {
        val held = p.hands == Hands.ENSEMBLE || p.hands == Hands.ORGAN || p.hands == Hands.BOW || p.hands == Hands.SINGLE
        val t = c.s.texture
        if (c.plan.world == HarmonicWorld.MONODIC) return if (id in setOf(DRONE, HETEROPHONY, OSTINATO, FINGERPICK, ARP_WAVE, ARP_UP) && !held) (if (id == HETEROPHONY) DRONE else id) else DRONE
        if (c.s.still) return if (held) SUSTAINED else BLOCK_SOFT
        when (t) {
            Texture.CHORALE -> return if (held) SUSTAINED else BLOCK_SOFT
            Texture.ARPEGGIO -> if (!held) return if (id in moving) id else habit.pick(listOf(ARP_WAVE, BROKEN_TENTHS, ARP_UP))
            Texture.OSTINATO -> if (!held) return OSTINATO
            else -> {}
        }
        if (role == Role.ARP) return if (held) BLOCK_SOFT else if (id in moving) id else if (p.voice.lo >= 64) MUSIC_BOX_FIGURE else habit.pick(listOf(ARP_WAVE, ARP_UP, OSTINATO))
        if (held) return when (id) { ARP_UP, ARP_WAVE, ALBERTI, BROKEN_TENTHS, FINGERPICK, MUSIC_BOX_FIGURE, STRUM_FOLK, OSTINATO, HETEROPHONY, DRONE, NONE -> SUSTAINED; STRUM_POP, BOSSA_GUITAR, STRIDE, RASGUEADO -> if (p.voices <= 2) SUSTAINED else BLOCK_SOFT; JAZZ_COMP -> if (p.hands == Hands.ORGAN) JAZZ_COMP else SUSTAINED; else -> if (p.voices <= 2) SUSTAINED else id }
        val byHands = when (p.hands) {
            Hands.KEYS, Hands.MALLETS -> when (id) { STRUM_FOLK, STRUM_POP -> if (c.dance || style.energy > 0.45f) BLOCK_RHYTHMIC else ARP_WAVE; RASGUEADO -> BLOCK_RHYTHMIC; FINGERPICK -> ARP_WAVE; BOSSA_GUITAR -> BOSSA_GUITAR; TREMOLO_BED -> BLOCK_SOFT; else -> id }
            Hands.FRETS -> when (id) { TREMOLO_BED, SUSTAINED -> if (!c.has(Role.BASS) && p.tuning!![0] <= 50 && c.clock.metre != Metre.ODD) FINGERPICK else BLOCK_SOFT; BLOCK_RHYTHMIC -> if (c.clock.metre == Metre.QUAD && style.harmony in setOf(HarmonyId.GREEK, HarmonyId.ITALIAN, HarmonyId.COUNTRY, HarmonyId.FOLK_SIMPLE)) STRUM_FOLK else id; ALBERTI, BROKEN_TENTHS, ARP_UP, ARP_WAVE -> FINGERPICK; BLOCK_SOFT -> if (p.voice.lo < 58 && c.clock.metre != Metre.ODD && !c.clock.swung) FINGERPICK else BLOCK_SOFT; STRIDE -> OOM_PAH; MONTUNO -> STRUM_POP; else -> id }
            Hands.HARP -> when (id) { STRUM_FOLK, STRUM_POP, JAZZ_COMP, FUNK_STABS, HOUSE_STABS, SKANK, STRIDE, RASGUEADO, MONTUNO, BLOCK_SOFT -> if (style.energy > 0.55f) BLOCK_RHYTHMIC else ARP_WAVE; else -> id }
            else -> id
        }
        // A small band changes its colour through what the hands do.
        if (c.s.theme != 'A' && style.instruments.size <= 4 && byHands in moving && c.s.kind == Kind.THEME) return habit.pick(if (p.hands == Hands.FRETS) listOf(FINGERPICK, FINGERPICK, STRUM_FOLK) else listOf(byHands, ARP_WAVE, BROKEN_TENTHS, BLOCK_SOFT))
        return byHands
    }

    /** Long chords; common tones stay where they are. */
    fun held(v: Double, art: Articulation = Articulation.NORMAL) {
        // A bow has an end, and so has a singer's breath; a pad has neither.
        val bowed = p.hands == Hands.BOW || p.hands == Hands.ENSEMBLE && ("string" in p.id || "choir" in p.id || "brass" in p.id) || p.breathes
        val most = maxOf(if (bowed && c.barQ * c.qSec > 6) c.barQ / 2 else c.barQ, Math.floor((if (bowed) 4.6 else 8.0) / c.qSec / c.barQ) * c.barQ)
        val open = HashMap<Long, Note>()
        for ((i, s) in c.chart.spans.withIndex()) {
            val g = grips[i]
            val seen = HashSet<Long>()
            for (x in g) {
                val k = Math.round(x * 100); seen.add(k)
                val o = open[k]
                if (o != null && o.at + o.dur >= s.at - 0.02 && s.end - o.at <= most * 1.4 && p.voices > 2) { o.dur = minOf(s.end, c.bodyQ) - o.at; continue }
                var q = s.at
                while (q < s.end - 0.1) {
                    val d = if (s.end - q <= most * 1.3) s.end - q else most
                    val n0 = out.size
                    // The upper voice may use the new bow for another note of the chord.
                    val turn = if (bowed && q > s.at && x == g.last() && g.size >= 3 && rng.chance(0.6f)) s.chord.pcs.map { fold(c.s.tonic + it / 100.0, x - 5.5, x + 6.4) }.filter { it != x && it > g[g.size - 2] + 2.5 && it <= maxOf(lid, x) && it - 0.1 <= reg.hi }.minByOrNull { abs(it - x) } ?: x else x
                    put(maxOf(q, start), q + d - maxOf(q, start), turn, v * (if (bowed && q > s.at) 0.9 else 1.0) * (0.94 + 0.06 * rng.nextDouble()), if (art == Articulation.NORMAL && p.hands != Hands.ORGAN && i > 0) Articulation.LEGATO else art, shift = if (art == Articulation.NORMAL && p.hands == Hands.ENSEMBLE) -0.03 else 0.0)
                    if (out.size > n0) open[k] = out.last()
                    q += d
                }
            }
            open.keys.retainAll(seen)
        }
        if (low) roots(v * 1.05, false)
    }

    /** One player, one line: an inner voice that moves when the tune does not. */
    private fun line(v: Double) {
        for ((i, s) in c.chart.spans.withIndex()) {
            val x = grips[i][0]
            val half = s.dur / 2
            val room = s.dur * c.qSec > 2.2
            val other = s.chord.tones.map { c.s.tonic + (s.chord.root + it) / 100.0 }.map { fold(it, x - 6, x + 6) }.filter { abs(it - x) in 1.5..5.5 && it >= reg.lo - 0.5 }
            if (room && other.isNotEmpty()) { put(s.at, half, x, v); put(s.at + half, half * 0.96, other.minBy { abs(it - x) }, v * 0.92, Articulation.LEGATO) }
            else put(s.at, s.dur * 0.97, x, v, Articulation.NORMAL)
        }
    }

    private fun roots(v: Double, twice: Boolean) {
        for (s in c.chart.spans) {
            var q = s.at
            while (q < s.end - 0.1) {
                val d = minOf(s.end - q, c.barQ)
                put(q, d * 0.98, bassOf(s.chord), v * (if (q == s.at) 1.0 else 0.85))
                if (twice && d >= c.barQ - 0.01 && c.groove.starts.size > 1) put(q + c.groove.split, d - c.groove.split, fifthOf(s.chord), v * 0.8)
                q += d
            }
        }
    }

    /** Quiet chords where the bar asks for them, with an inner reply when the tune is silent. */
    private fun blocks(v: Double) {
        if (slowHand) return ballad(v)
        val slow = c.barQ * c.qSec > 3.0
        val pattern = habit.nextInt(3)
        for (s in c.chart.spans) {
            var q = s.at
            while (q < s.end - 0.1) {
                val bar = Math.floor((q - c.introQ) / c.barQ + 1e-6)
                val end = minOf(s.end, c.introQ + (bar + 1) * c.barQ)
                val len = end - q
                if (low) { put(q, len, bassOf(s.chord), v * 0.98) }
                if (c.clock.metre == Metre.TRIPLE && len > 2.5 && !c.s.still) {
                    if (low) { chord(q + 1, 0.95, v * 0.8); if (pattern > 0 || slow) chord(q + 2, 0.9, v * 0.7) } else { chord(q, 1.9, v); if (pattern == 1) chord(q + 2, 0.95, v * 0.72) }
                } else if (len > 2.6 && !c.s.still && !(low && !slow && pattern == 0)) {
                    val mid = if (c.clock.metre == Metre.QUAD) c.groove.split.coerceAtMost(len - 0.5) else c.groove.split.coerceAtMost(len - 0.5)
                    if (low) { chord(q + (if (pattern == 0) 1.0 else 0.0), mid, v * 0.85); chord(q + mid + (if (slow) 1.0 else 0.0), len - mid - (if (slow) 1.0 else 0.0), v * 0.74) }
                    else { chord(q, if (slow || pattern == 1) mid else len, v); if (slow || pattern == 1) chord(q + mid, len - mid, v * 0.78, top = 3) }
                } else chord(q, len, v)
                q = end
            }
        }
        replies(v)
    }

    private val slowHand get() = (c.clock.swung || c.plan.speech == Speech.LAID) && p.hands == Hands.KEYS && c.clock.metre == Metre.QUAD && c.barQ * c.qSec > 2.6 && !c.s.still

    /** A ballad pianist: each chord is placed once, opened or answered from inside, and no two bars are laid down alike. */
    private fun ballad(v: Double) {
        var prior = -1
        // A loop keeps its four bars; a ballad does not.
        val loop = if (c.plan.speech == Speech.LAID) IntArray(4) { habit.nextInt(15) } else null
        for (s in c.chart.spans) {
            var q = s.at
            while (q < s.end - 0.1) {
                val bar = Math.floor((q - c.introQ) / c.barQ + 1e-6); val end = minOf(s.end, c.introQ + (bar + 1) * c.barQ); val len = end - q
                val g = grip(q); val top = g.last(); val vv = v * (0.93 + 0.14 * rng.nextDouble())
                if (low) put(q, len, bassOf(s.chord), vv)
                var way = loop?.let { it[Math.floorMod(bar.toInt(), 4)] % (if (len > 2.6) 5 else 3) } ?: rng.nextInt(if (len > 2.6) 5 else 3); if (way == prior) way = (way + 1) % (if (len > 2.6) 5 else 3); prior = way
                val n = g.size
                when (way) {
                    0 -> { chord(q, len, vv); if (len > 1.6 && quiet(q + len - 1, q + len)) put(q + len - 1.0 + 0.5, 0.6, top, vv * 0.62) }
                    1 -> { // from the bottom, a note at a time, the hand left lying
                        for ((i, x) in g.withIndex()) put(q + i * 0.5, len - i * 0.5, x, vv * (0.8 + 0.05 * i)) }
                    2 -> { // the shell first, the colour after it
                        for (x in g.take(maxOf(1, n - 1))) put(q, len, x, vv * 0.9); if (len > 1.4) put(q + 1.0, len - 1.0, top, vv * 0.78) }
                    3 -> { chord(q, 2.4, vv); for (x in g.takeLast(2)) put(q + 2.5, len - 2.5, x, vv * 0.72) }
                    else -> { // late, after the tune has spoken
                        if (n > 0) put(q, len, g[0], vv * 0.8); for ((i, x) in g.drop(1).withIndex()) put(q + 1.5, len - 1.5, x, vv * (0.86 + 0.04 * i)) }
                }
                q = end
            }
        }
        replies(v)
    }

    /** Two or three notes from the chord while the tune takes a breath. */
    private fun replies(v: Double) {
        if (c.s.still || c.tune.isEmpty() || style.density < 0.2f || p.voices <= 2) return
        val g = c.clock.step.let { if (it * c.qSec < 0.18) it * 2 else it }
        for ((i, n) in c.tune.withIndex()) {
            val a = n.at + n.dur; val b = c.tune.getOrNull(i + 1)?.at ?: c.bodyQ
            val from = Math.ceil((a + 0.1) / g) * g
            if (b - from < 3 * g - 1e-6 || (b - from) * c.qSec < 0.8 || !rng.chance(0.45f)) continue
            val grip = grip(from); val climb = rng.chance(0.55f)
            for (k in 0 until minOf(3, ((b - from) / g).toInt())) put(from + k * g, g * (if (p.decays) 2.2 else 1.0), (grip.getOrElse(if (climb) grip.size - 3 + k else grip.size - 1 - k) { grip.last() }), v * 0.8)
        }
    }

    private fun drone(v: Double) {
        val pulse = p.decays
        val pluck = p.hands == Hands.FRETS || p.hands == Hands.HARP
        for (s in c.chart.spans) {
            val pcs = s.chord.pcs.map { c.s.tonic + it / 100.0 }
            val lo = maxOf(reg.lo - (if (low) 7 else 0), p.floor.toDouble())
            val notes = pcs.mapIndexed { i, x -> fold(x, lo, lo + 14).let { if (i > 0 && it < fold(pcs[0], lo, lo + 14) && it + 12 <= lidOr(lo)) it + 12 else it } }.distinct().take(maxOf(1, p.voices))
            if (!pulse) { var q = s.at; while (q < s.end - 0.1) { val d = minOf(maxOf(c.barQ, Math.floor(9 / c.qSec / c.barQ) * c.barQ), s.end - q); for (x in notes) put(q, d, x, v * 0.9, Articulation.LEGATO); q += d }; continue }
            // Plucked drones: the open strings one after another, then the tonic again. The pattern keeps the time.
            var q = s.at; var bar = 0
            while (q < s.end - 0.1) {
                val end = minOf(s.end, q + c.barQ)
                val seq = if (pluck) listOf(0, 1, 2, 1) else listOf(0, 1)
                val beats = c.groove.starts.toList().flatMap { g -> val w = c.groove.groups[c.groove.starts.toList().indexOf(g)]; if (pluck && w >= 2 && c.qSec * w > 1.0) listOf(g, g + w / 2) else listOf(g) }
                for ((k, b) in beats.withIndex()) if (q + b < end - 0.05) { if (k == 0) put(q, end - q, notes[0], v); else put(q + b, end - q - b, notes.getOrElse(seq[k % seq.size]) { notes.last() }, v * 0.78) }
                if (bar % 2 == 1 && rng.chance(0.4f)) put(end - 0.5, 0.5, notes.last(), v * 0.6)
                q = end; bar++
            }
        }
    }
    private fun lidOr(lo: Double) = maxOf(lid, lo + 14)

    /** Bars of the pattern the band plays; in fast Latin music a pattern spreads over two written bars. */
    private inline fun bars(block: (Double, Int) -> Unit) {
        val len = c.barQ * c.clock.stretch
        var q = c.introQ; var i = 0
        if (c.introQ > 0) { var x = 0.0; while (x < c.introQ - 0.01) { block(x, i++); x += len } }
        i = 0
        while (q < c.bodyQ - 0.05) { block(q, i++); q += len }
    }

    /** Rhythms for stabs on the sixteenth grid. A track uses three of them over eight bars. */
    private val stabs = listOf("...7..7....7..6.", "7..7..6...7.....", "..7...6...7...5.", "7......7..6.....", "...7...6..7.....", "......7....7....", "7..6..7....6..5.")

    private fun accents(id: AccompId, v: Double) {
        val k = c.clock.stretch * 0.25
        val own = id == HOUSE_STABS && c.groove.steps == 16 && c.clock.metre == Metre.QUAD
        val all = c.groove.comp.withIndex().filter { it.value > 0 }
        val book = if (own) habit.nextInt(stabs.size).let { f -> val st = 1 + habit.nextInt(stabs.size - 1); List(3) { stabs[(f + it * st) % stabs.size] } }.map { x -> x.toList().withIndex().filter { it.value != '.' }.map { IndexedValue(it.index, it.value - '0') } } else listOf(all)
        val thin = c.level < 0.4
        val answer = habit.nextInt(3); val turns = habit.pick(listOf(intArrayOf(0, 0, 0, 1, 0, 0, 2, 1), intArrayOf(0, 1, 0, 1, 0, 1, 0, 2), intArrayOf(0, 0, 1, 1, 0, 0, 1, 2)))
        bars { b, i ->
            val hits = if (own) book[turns[i % 8]] else book[0]
            // Four bars speak, and each phrase has its own full stop: a hole, or a push into the next one.
            val stop = i % 4 == 3 && hits.size > 2
            val here = hits.filter { !thin || it.value >= 6 || it.index == 0 }.let { l -> if (!stop || l.size <= 2) l else when (answer) { 0 -> l.dropLast(2); 1 -> l.filterIndexed { j, _ -> j % 2 == 0 }; else -> l.drop(1) } }
            for ((j, h) in here.withIndex()) {
                val q = b + h.index * k
                // Every other bar drops or adds something, or it is a machine.
                if (i % 2 == 1 && answer == 0 && j == here.size - 1 && here.size > 2 && c.tune.isNotEmpty() && !quiet(q, q + 1)) continue
                val nx = here.getOrNull(j + 1)?.let { b + it.index * k } ?: (b + c.barQ * c.clock.stretch)
                val off = h.index % 4 != 0
                val at = if (off && nextChange(q) - q < 0.6) nextChange(q) + 0.01 else q
                val d = when (id) { FUNK_STABS -> 0.3; HOUSE_STABS -> if (h.index % 4 == 0) 0.75 else 0.45; else -> minOf(nx - q, if (off) 1.0 else 1.8) * 0.9 }
                if (low && j == 0) put(q, minOf(2.0, c.barQ), bassOf(c.chart.at(q)), v)
                chord(q, d, v * (0.62 + h.value * 0.045), if (id == FUNK_STABS && p.decays) Articulation.STACCATO else Articulation.NORMAL, at = minOf(at, c.bodyQ - 0.1), top = if (p.hands == Hands.KEYS) 4 else 3)
            }
            if (i % 2 == 1 && answer == 1 && c.clock.metre == Metre.QUAD && !thin) { val q = b + (c.groove.steps - 1) * k; if (quiet(q - 0.5, q + 0.5)) chord(q, 0.25, v * 0.6, Articulation.STACCATO) }
        }
    }

    /** Jazz comping: short remarks between the phrases of the soloist, never the same bar four times. */
    private fun comp(v: Double) {
        if (slowHand) return ballad(v)
        val four = listOf(
            "0L 1.5S", "0.5S 2.5L", "1.5L", "0L", "1S 2.5L", "0S 1.5L 3.5S", "0.5L 3S", "0L 2.5S", "1.5S 3.5L", "0.5S 1.5L",
        )
        val three = listOf("0L", "0S 1.5L", "1L", "0.5S 2L", "0L 2.5S", "1.5L")
        val pool = if (c.barQ == 3.0) three else four
        val mine = List(4) { habit.pick(pool) }
        val ballad = c.qSec > 0.75
        bars { b, i ->
            val pat = if (ballad) (if (i % 2 == 0) "0L 2L" else "0L 2.5S").let { if (c.barQ == 3.0) "0L" else it } else if (rng.chance(0.3f)) rng.pick(pool) else mine[i % 4]
            val h = pat.split(" ").map { it.dropLast(1).toDouble() to it.last() }
            for ((j, x) in h.withIndex()) {
                val q = b + x.first; if (q >= minOf(b + c.barQ, c.bodyQ) - 0.05) continue
                val off = x.first % 1.0 > 0.1
                val at = if (off && nextChange(q) - q < 0.55) nextChange(q) + 0.01 else q
                val room = (h.getOrNull(j + 1)?.let { b + it.first } ?: (b + c.barQ + 0.5)) - q
                chord(q, if (x.second == 'S') 0.4 else minOf(room, nextChange(minOf(at, c.bodyQ - 0.1)) - q + (if (at > q) 0.0 else 0.0)).coerceAtLeast(0.5), v * (if (x.second == 'S') 1.04 else 0.92), if (x.second == 'S' && !ballad) Articulation.STACCATO else Articulation.NORMAL, at = minOf(at, c.bodyQ - 0.1))
                if (low && j == 0) put(b, 1.8, bassOf(c.chart.at(b)), v * 0.95)
            }
            // The chord is also heard where it changes under a silent hand.
            for (s in c.chart.spans) if (s.at > b + 0.1 && s.at < b + c.barQ - 0.1 && h.none { abs(b + it.first - s.at) < 0.6 }) chord(s.at, minOf(1.5, s.dur), v * 0.85)
        }
        if (ballad) replies(v)
    }

    private fun strum(id: AccompId, v: Double) {
        // D down, u up, B bass note, a dash waits.
        val pats = when {
            c.clock.metre == Metre.TRIPLE -> listOf("B-D-D-", "B-D-Du", "B-DuD-")
            c.clock.metre == Metre.COMPOUND -> listOf("B--D-u", "B-uD-u", "B--D--")
            c.clock.metre == Metre.ODD -> listOf(c.groove.groups.joinToString("") { g -> if (g == 1.5) "D-u" else if (g == 1.0) "Du" else "D-u-".padEnd((g * 2).toInt(), '-').take((g * 2).toInt()) }.replaceFirst('D', 'B'))
            c.barQ == 2.0 -> listOf("B-D-", "B-Du")
            id == STRUM_FOLK -> listOf("B-D-B-Du", "B-DuB-Du", "B-D-b-D-", "B-Du-uDu")
            else -> listOf("D-Du-uDu", "D-D--uDu", "D--u-uD-", "D-Du-uD-")
        }
        val base = habit.pick(pats); val alt = habit.pick(pats)
        val fast = 0.5 * c.qSec < 0.17
        bars { b, i ->
            val pt = if (i % 4 == 3) alt else base
            for ((k, ch) in pt.withIndex()) {
                val q = b + k * 0.5 * c.clock.stretch
                if (q >= c.bodyQ - 0.1 || ch == '-') continue
                if (ch == 'u' && (fast || c.level < 0.22)) continue
                val hold = (1.0 + (if (pt.getOrNull(k + 1) == '-') 0.5 else 0.0)) * c.clock.stretch
                when (ch) {
                    'B', 'b' -> { val g = grip(q); val x = if (low) (if (ch == 'b' || k > 0 && c.chart.index(q) == c.chart.index(b)) fifthOf(c.chart.at(q)) else bassOf(c.chart.at(q))) else g[0]; put(q, hold * 1.6, x, v * 1.0); if (id == STRUM_POP || c.level > 0.7) chord(q, hold, v * 0.7) }
                    'D' -> chord(q, hold, v * (if (k % 4 == 2) 1.0 else 0.85), top = 4)
                    'u' -> chord(q, 0.6 * c.clock.stretch, v * 0.72, up = true)
                }
            }
        }
    }

    /** Flamenco strumming: rolled strokes into the accents of the compas, taps between. */
    private fun rasgueado(v: Double) {
        if (style.rhythm == RhythmId.RUMBA_FLAMENCA && c.clock.metre == Metre.QUAD && p.hands == Hands.FRETS) return rumba(v)
        val k = 0.25
        bars { b, i ->
            for ((g, s) in c.groove.starts.withIndex()) {
                val q = b + s; if (q >= c.bodyQ - 0.1) continue
                val w = c.groove.groups[g]
                val a = c.groove.comp.getOrElse((s / k).toInt()) { 5 }
                chord(q, w, v * (0.75 + a * 0.035))
                if (w >= 1.5 && c.level > 0.35) { chord(q + w - 0.5, 0.4, v * 0.62, up = true); if (i % 2 == 1 && g == c.groove.starts.size - 1) for (j in 0..2) chord(q + w - 1 + j / 6.0 * 2, 0.2, v * (0.5 + 0.08 * j), up = j % 2 == 1) }
            }
        }
    }

    /** The rumba fan: down and up strokes with a slap of the flat hand between them, and a rolled stroke into every fourth bar. */
    private fun rumba(v: Double) {
        val book = listOf("DduxuDxu", "D-uxuDxu", "D-DuxuDu", "DxuDuxDu")
        val main = habit.pick(book); val alt = habit.pick(book)
        val step = c.barQ / 8
        val thin = c.level < 0.45 || c.s.kind == Kind.INTRO
        bars { b, i ->
            val pt = if (i % 4 == 1) alt else main
            for ((k, ch) in pt.withIndex()) {
                val q = b + k * step; if (q >= c.bodyQ - 0.1 || ch == '-') continue
                if (thin && (ch == 'u' && k % 4 != 2 || ch == 'x')) continue
                if (i % 4 == 3 && k >= 6 && !thin) { if (k == 6) for (j in 0..3) chord(q + j * step / 2, step * 0.6, v * (0.5 + 0.11 * j), up = j % 2 == 1); continue }
                val breathe = 0.93 + 0.14 * rng.nextDouble()
                when (ch) {
                    'D' -> chord(q, step * 1.7, v * (if (k == 0) 1.02 else 0.94) * breathe)
                    'd' -> chord(q, step * 0.9, v * 0.66 * breathe, top = 3)
                    'u' -> chord(q, step * 0.9, v * 0.68 * breathe, up = true)
                    // The hand falls on the strings: all pitch is choked, only the knock remains.
                    'x' -> chord(q, 0.05 / c.qSec, v * 0.8 * breathe, Articulation.STACCATO)
                }
            }
        }
    }

    private fun bossa(v: Double) {
        // The thumb walks on one and three, the fingers answer in the partido alto pattern over two bars.
        val s = c.clock.stretch / 2.0
        val book = listOf("0 1 2.5 4 5.5 7", "0 1.5 3 4.5 6 7.5", "1 2.5 4 5.5 7.5", "0 1.5 3 5 6.5", "1 2 3.5 5 6.5", "0 1.5 2.5 4 5.5 7.5", "0 2.5 4 5 7.5")
        val picks = List(3) { habit.pick(book) }; val a = picks[0].split(" ").map { it.toDouble() }; val other = picks[1].split(" ").map { it.toDouble() }; val third = picks[2].split(" ").map { it.toDouble() }
        val len = 8 * s; var turn = 0
        var b = if (c.introQ > 0) 0.0 else c.introQ
        while (b < c.bodyQ - 0.05) {
            if (low || p.hands == Hands.FRETS && !c.has(Role.BASS)) for (t in 0..3) { val q = b + t * 2 * s; if (q < c.bodyQ - 0.1) { val ch = c.chart.at(q); put(q, 1.9 * s, if (t % 2 == 0 || c.chart.index(q) != c.chart.index(q - 2 * s)) bassOf(ch) else fifthOf(ch), v * 0.95) } }
            // The hand has a pattern and a second one for the third time, and lets go where the phrase ends.
            val two = when (turn++ % 8) { 2 -> other; 5 -> third; 6 -> other.filter { it > 0.5 }.ifEmpty { other }; 3, 7 -> a.filter { it < 5 } + 7.5; else -> a }
            for ((j, h) in two.withIndex()) {
                val q = b + h * s; if (q >= c.bodyQ - 0.1) continue
                val nx = (two.getOrNull(j + 1) ?: 8.0) - h
                val at = if (nextChange(q) - q <= 0.55 * s + 0.01 && h % 1 > 0.1) nextChange(q) + 0.01 else q
                val g = grip(minOf(at, c.bodyQ - 0.1)).let { if (p.hands == Hands.FRETS) it.takeLast(minOf(4, maxOf(3, it.size - 1))).toDoubleArray() else it }
                for ((i, x) in g.withIndex()) put(q, minOf(nx, 1.6) * s * 0.9, x, v * (if (j % 2 == 0) 0.86 else 0.95) * (0.92 + 0.03 * i), shift = i * 0.002)
            }
            b += len
        }
    }

    private fun skank(v: Double) = bars { b, _ ->
        val ska = style.rhythm == RhythmId.SKA
        val t = if (ska) listOf(0.5, 1.5, 2.5, 3.5) else listOf(1.0, 3.0)
        for (x in t) { val q = b + x; if (q < c.bodyQ - 0.1) { chord(q, 0.3, v, Articulation.STACCATO); if (!ska && c.level > 0.6 && x == 3.0) chord(q + 0.5, 0.2, v * 0.6, Articulation.STACCATO, up = true) } }
        if (low) put(b, 1.4, bassOf(c.chart.at(b)), v)
    }

    /** Broken octaves around the off-beats, the engine of Cuban music. */
    private fun montuno(v: Double) {
        val s = c.clock.stretch
        val hits = if (habit.chance(0.5f)) listOf(0.0, 0.5, 1.0, 1.75, 2.25, 2.75, 3.25, 3.75) else listOf(0.0, 0.75, 1.25, 1.75, 2.25, 2.75, 3.25, 3.75)
        bars { b, i ->
            for ((j, h) in hits.withIndex()) {
                val q = b + h * s; if (q >= c.bodyQ - 0.1) continue
                val at = if (nextChange(q) - q < 0.4 * s) nextChange(q) + 0.01 else q
                val g = grip(minOf(at, c.bodyQ - 0.1))
                if (j % 2 == 0) { val x = g.last(); put(q, 0.4 * s, x, v); if (x - 12 >= reg.lo - 7) put(q, 0.4 * s, x - 12, v * 0.85) }
                else for (x in g.dropLast(1).takeLast(2)) put(q, 0.4 * s, x, v * 0.78)
            }
        }
        if (low) roots(v * 0.9, false)
    }

    private fun oompah(id: AccompId, v: Double) = bars { b, i ->
        val st = c.groove.starts; val quad = c.clock.metre == Metre.QUAD && c.barQ >= 3.9
        val beats: List<Pair<Double, Char>> = when {
            c.clock.metre == Metre.TRIPLE -> listOf(0.0 to 'L', 1.0 to 'H', 2.0 to 'H')
            quad -> (0 until (c.barQ / 4 + 0.01).toInt().coerceAtLeast(1)).flatMap { k -> listOf(4.0 * k to 'L', 4.0 * k + 1 to 'H', 4.0 * k + 2 to 'F', 4.0 * k + 3 to 'H') }
            c.barQ == 2.0 -> listOf(0.0 to (if (i % 2 == 0) 'L' else 'F'), 0.5 to 'H', 1.0 to (if (i % 2 == 0) 'F' else 'L'), 1.5 to 'H')
            else -> st.withIndex().flatMap { (k, s) -> val w = c.groove.groups[k]; listOf(s to (if (k == 0) 'L' else 'F'), s + (if (w == 1.5) 1.0 else w / 2) to 'H') }
        }
        val fast = c.barQ == 2.0 && c.qSec < 0.36
        for ((x, k) in beats) {
            val q = b + x; if (q >= c.bodyQ - 0.1) continue
            val ch = c.chart.at(q)
            when (k) {
                'H' -> if (!(fast && c.level < 0.3)) chord(q, if (id == STRIDE) 0.8 else 0.5, v * (if (x > 2.5) 0.8 else 0.86), if (id == OOM_PAH && c.qSec < 0.75) Articulation.STACCATO else Articulation.NORMAL, top = 3)
                else -> if (low) { val y = if (k == 'L' || nextChange(q - 0.01) - q < 0.02) bassOf(ch) else fifthOf(ch); put(q, if (id == STRIDE) 1.0 else 0.8, y, v); if (id == STRIDE && y - 12 >= p.floor - 5 && c.level > 0.55) put(q, 1.0, y - 12, v * 0.8) } else if (id == STRIDE && x == 0.0) chord(q, 0.8, v * 0.7, top = 2)
            }
        }
    }

    /** Broken chords. The hand plays shapes, not random notes: every figure returns to its bass and keeps one direction. */
    private fun broken(id: AccompId, v0: Double) {
        val v = v0 * (if (role == Role.ARP && c.has(Role.CHORDS)) 0.86 else 1.0)
        val metre = c.clock.metre
        // Between about five notes a second and one and a half.
        var g = if (metre == Metre.COMPOUND || metre == Metre.ODD) 0.5 else if (c.qSec >= 0.8) 0.25 else 0.5
        if (id == BROKEN_TENTHS || id == MUSIC_BOX_FIGURE && c.level < 0.5) if (g * c.qSec < 0.3 && metre != Metre.COMPOUND) g *= 2
        if (g * c.qSec < 0.19) g *= if (metre == Metre.COMPOUND || metre == Metre.ODD || metre == Metre.TRIPLE) 1.0 else 2.0
        if (c.s.still || c.level < 0.3 && metre == Metre.QUAD && g * c.qSec < 0.35) g *= 2
        val per = when (metre) { Metre.QUAD -> 8; Metre.TRIPLE -> (3 / g).toInt().coerceAtLeast(2); Metre.COMPOUND -> 6; Metre.ODD -> (c.barQ / g).toInt() }
        // 0 is the lowest note of the grip, 9 the bass.
        val wide = p.voices >= 4
        val shapes: List<IntArray> = when (id) {
            ALBERTI -> if (per % 8 == 0) listOf(intArrayOf(0, 2, 1, 2, 0, 2, 1, 2)) else listOf(intArrayOf(0, 1, 2, 1, 2, 1))
            ARP_UP -> if (per % 8 == 0) listOf(intArrayOf(0, 1, 2, 3, 4, 3, 2, 1), intArrayOf(0, 1, 2, 3, 0, 1, 2, 3)) else listOf(intArrayOf(0, 1, 2, 3, 2, 1), intArrayOf(0, 1, 2, 3, 4, 3))
            BROKEN_TENTHS -> if (per % 8 == 0) listOf(intArrayOf(0, 2, 3, 2, 1, 2, 3, 2), intArrayOf(0, 2, 1, 3, 2, 3, 1, 2)) else listOf(intArrayOf(0, 2, 3, 2, 3, 2), intArrayOf(0, 1, 3, 2, 3, 1))
            FINGERPICK -> if (per % 8 == 0) listOf(intArrayOf(0, 3, 1, 4, 0, 3, 1, 3), intArrayOf(0, 2, 3, 4, 1, 3, 4, 2), intArrayOf(0, 3, 4, 2, 1, 3, 4, 3)) else listOf(intArrayOf(0, 2, 3, 4, 3, 2), intArrayOf(0, 3, 4, 3, 2, 3))
            OSTINATO -> if (per % 8 == 0) listOf(intArrayOf(0, 2, 3, 0, 2, 3, 0, 2), intArrayOf(0, 3, 2, 3, 1, 3, 2, 3), intArrayOf(3, 1, 2, 1, 3, 1, 2, 0)) else listOf(intArrayOf(0, 2, 1, 2, 3, 2), intArrayOf(0, 1, 2, 0, 1, 2))
            MUSIC_BOX_FIGURE -> if (per % 8 == 0) listOf(intArrayOf(2, -1, 3, 1, 2, -1, 4, 3), intArrayOf(3, 2, 1, -1, 3, 2, 4, -1)) else listOf(intArrayOf(1, -1, 3, 2, 3, -1), intArrayOf(3, 2, 1, 2, 3, -1))
            else -> if (per % 8 == 0) listOf(intArrayOf(0, 1, 2, 3, 4, 3, 2, 1), intArrayOf(0, 2, 3, 4, 3, 2, 3, 2), intArrayOf(0, 1, 3, 2, 4, 2, 3, 1)) else listOf(intArrayOf(0, 1, 2, 3, 2, 1), intArrayOf(0, 2, 3, 4, 3, 2))
        }
        val shape = habit.pick(shapes)
        val bar = if (metre == Metre.QUAD) per * g else c.barQ
        var b = if (c.introQ > 0) 0.0 else c.introQ
        while (b < c.bodyQ - 0.05) {
            val end = minOf(b + bar, c.bodyQ, if (b < c.introQ - 0.01) c.introQ else 1e9)
            var k = 0; var span = -1; var last = -1.0
            while (b + k * g < end - 0.05) {
                val q = b + k * g; val si = c.chart.index(q); val ch = c.chart.spans[si]
                val fresh = si != span; span = si
                var i = shape[k % shape.size]
                if (fresh && i != 0 && ch.at >= q - 0.01) i = 0
                val grip = grips[si]
                if (i >= 0 && (grip.size > 1 || low || p.voices < 2 || fresh || k % 4 == 0)) {
                    val basst = low && (i == 0)
                    val x = if (basst) bassOf(ch.chord) else { val m = if (low) i - 1 else i; val base = if (p.hands == Hands.FRETS && grip.size > 3 && !low) grip.drop(1).toDoubleArray() else if (p.hands == Hands.FRETS && low) grip.drop(1).toDoubleArray().ifEmptyUse(grip) else grip; if (m < base.size) base[maxOf(0, m)] else (base[m % base.size] + 12).let { y -> if (y <= maxOf(lid, reg.lo + 12)) y else base[maxOf(0, base.size - 2 - (m - base.size) % maxOf(1, base.size - 1))] } }
                    // The same string twice in a row is a gap in the pattern, not a note of it.
                    if (x == last && !c.dance) { last = -1.0; k++; continue }
                    last = x
                    // Let it ring until the harmony changes, as a pedal or an open string would.
                    val ring = if (p.decays) minOf(maxOf(g * 3, if (basst) bar else 1.2 / c.qSec), ch.end - q) else g
                    put(q, maxOf(g, ring), x, v * (if (i == 0) 1.06 else if (k % 2 == 0) 0.9 else 0.8) * (0.96 + 0.08 * rng.nextDouble()), if (p.decays) Articulation.NORMAL else Articulation.LEGATO)
                }
                k++
            }
            b = end
        }
        if (!wide && low) roots(v * 0.8, false)
    }
    private fun DoubleArray.ifEmptyUse(o: DoubleArray) = if (isEmpty()) o else this

    /** The bed under everything: long, soft, and changing only when the harmony does. */
    fun pad(): List<Note> { if (p.decays && p.hands != Hands.ENSEMBLE) return write(if (p.hands == Hands.FRETS) FINGERPICK else ARP_WAVE); if (c.plan.world == HarmonicWorld.MONODIC) drone(0.4) else held(0.42); return out }
}
