package com.storescore.engine.compose.western

import com.storescore.engine.compose.Chord
import com.storescore.engine.compose.Mode
import com.storescore.engine.compose.mod
import com.storescore.engine.model.HarmonyId
import com.storescore.engine.model.MelodyId
import com.storescore.engine.model.Rng
import com.storescore.engine.model.ScaleId
import com.storescore.engine.model.StyleSpec
import kotlin.math.abs
import kotlin.math.sign

/** A note of a tune: time in quarters from the start of the theme, pitch in cents above the tonic. */
internal class Tone(@JvmField val at: Double, @JvmField val dur: Double, @JvmField val cents: Int, @JvmField val weight: Double, @JvmField val unit: Int, /** Last note of a phrase. */ @JvmField val close: Boolean = false, @JvmField val grace: Boolean = false) {
    fun with(at: Double = this.at, dur: Double = this.dur, cents: Int = this.cents, close: Boolean = this.close) = Tone(at, dur, cents, weight, unit, close, grace)
    val end get() = at + dur
}

/** One finished musical idea: its tune, its harmony, its length in units and where its phrases begin. */
internal class Theme(val tones: List<Tone>, val chart: Chart, val units: Int, val unitQ: Double, val phrase: Int, val scheme: String, val score: Double, val motif: List<Int>, /** Which closing formulas it used, so that its neighbours use others. */ val closes: Set<Int> = emptySet()) {
    val lengthQ get() = units * unitQ
    val low = tones.minOfOrNull { it.cents } ?: 0
    val high = tones.maxOfOrNull { it.cents } ?: 1200
    val centre = if (tones.isEmpty()) 700.0 else tones.sumOf { it.cents * it.dur } / tones.sumOf { it.dur }
}

/**
 * Writes themes the way a composer does: finds a motif worth repeating, states it, answers it, takes it somewhere, brings it to a cadence.
 * Several complete themes are written and only the best one, by the rules of good melody, is kept.
 */
internal class ThemeWriter(private val style: StyleSpec, private val clock: Clock, private val speech: Speech, /** Semitones around the tonic within which the leading instrument can sing, when the key is given. */ reach: ClosedFloatingPointRange<Double>? = null) {
    private val mode = Mode(style.scale, 0.0)
    private val n = mode.size
    /** Seven-step thinking carried over to scales of five or six notes. */
    private fun steps(x: Double) = Math.round(x * n / 7.0).toInt()
    private val pool = Cells.pool(clock, speech)
    private val jazzy = style.harmony in setOf(HarmonyId.JAZZ_FUNCTIONAL, HarmonyId.BOSSA, HarmonyId.LOFI_LOOP, HarmonyId.SOUL_7THS, HarmonyId.JAZZ_MODAL, HarmonyId.IMPRESSIONIST, HarmonyId.GOSPEL, HarmonyId.HOUSE_VAMP, HarmonyId.FUNK_VAMP)
    private val lo = maxOf(-steps(5.0), reach?.let { Math.ceil(it.start * n / 12 - 0.01).toInt() } ?: -99); private val hi = minOf(n + steps(4.0), reach?.let { Math.floor(it.endInclusive * n / 12 + 0.01).toInt() } ?: 99)
    private val states = hi - lo + 1
    /** Music whose tune is sung, not played upon. */
    private val song = speech == Speech.FOLK || speech == Speech.LYRIC || speech == Speech.PLAY || speech == Speech.LAID
    private companion object { const val WIDE = 40 }

    private class Bit(val cell: Cell, val target: IntArray, val hold: Double, val cadence: Int)
    private class Motif(val cell: Cell, val shape: IntArray, val worth: Double)

    fun write(units: Int, contrast: Boolean, blues: Boolean, seed: Long, /** The theme this one has to stand beside; its motif is developed or avoided. */ beside: Theme? = null, tries: Int = 9, /** A solo is a new tune over old changes. */ over: Chart? = null, busier: Double = 1.0): Theme {
        val chart = over ?: Changes.theme(style, clock, units, contrast, blues, Rng(Rng.derive(seed, "changes")))
        val rng = Rng(Rng.derive(seed, "theme"))
        // Two or three ways of closing, decided once: the question and the answer never end in the same words, nor does the neighbouring theme.
        val book = Closes.of(speech); val used = beside?.closes ?: emptySet()
        val fresh = book.indices.filter { it !in used }.toMutableList()
        val closes = IntArray(3) { fresh.removeAt(rng.nextInt(fresh.size)) }
        val rhyme = rng.chance(0.22f)
        val arrive = IntArray(3) { arrival(rng) }.also { if (rhyme) it[2] = it[0] else if (it[2] == it[0]) it[2] = arrival(rng); if (units <= 4) it[2] = minOf(it[2], clock.steps / 2) }
        // Songs that go round may rest on the third or the fifth; the rest come home.
        val land = if (!contrast && speech in open && rng.chance(0.4f)) rng.pick(listOf(2, 2, 4)) else 0
        // Character is decided once, so that every attempt is an attempt at the same tune.
        val scheme = if (blues) "blues" else pickScheme(units, contrast, rng)
        val arc = pickArc(units, contrast, blues, rng)
        val want = wanted(rng) * busier
        var best: Theme? = null
        for (k in 0 until tries) {
            val r = Rng(Rng.derive(seed, 77, k.toLong()))
            val t = attempt(units, contrast, blues, scheme, arc, want, chart, r, beside, Ends(closes, arrive, land, eventOf(units, rng)))
            if (best == null || t.score > best.score) best = t
        }
        return best!!
    }

    private enum class Event { HELD, RUN, AIR }
    private class Ends(val formula: IntArray, val arrive: IntArray, val land: Int, val event: Pair<Event, Int>?)

    /** The one place in a theme where the pattern breaks: a long high note, a run, or a silence before the answer. */
    private fun event(e: Event, b: Bit, at: Double, arc: Int, want: Double, chart: Chart, r: Rng): Bit = when (e) {
        Event.HELD -> {
            val n = clock.steps; val cut = if (clock.metre == Metre.QUAD) n * (if (r.chance(0.5f)) 5 else 6) / 8 else n * 2 / 3
            val c = Cell(intArrayOf(0, cut, cut + (n - cut) / 2), intArrayOf(cut, (n - cut) / 2, n - cut - (n - cut) / 2), n)
            Bit(c, place(intArrayOf(0, -1, -2), c, at, arc + steps(2.0), chart), 0.7, 0)
        }
        Event.RUN -> {
            val c = Cells.pick(pool.run, minOf(want * 1.7, clock.unitSec * 3.4), r); val up = r.chance(0.5f); val k = c.size
            // Up or down the scale, turning once before the end.
            val s = IntArray(k) { i -> val t = k * 2 / 3; (if (i <= t) i else 2 * t - i) * (if (up) 1 else -1) }
            Bit(c, place(s, c, at, arc, chart), 0.6, 0)
        }
        Event.AIR -> {
            val keep = b.cell.on.indices.filter { b.cell.on[it] < clock.steps / 2 }.ifEmpty { listOf(0) }
            val on = keep.map { b.cell.on[it] }; val len = keep.mapIndexed { j, i -> if (j == keep.size - 1) maxOf(1, minOf(b.cell.len[i], clock.steps * 3 / 8)) else b.cell.len[i] }
            Bit(Cell(on.toIntArray(), len.toIntArray(), clock.steps), IntArray(keep.size) { b.target[keep[it]] }, b.hold, 0)
        }
    }
    private fun eventOf(units: Int, rng: Rng): Pair<Event, Int>? {
        if (units < 4 || speech == Speech.BAROQUE || speech == Speech.MINIMAL || speech == Speech.AMBIENT || speech == Speech.REEL || !rng.chance(if (song && speech != Speech.LAID) 0.6f else 0.85f)) return null
        val w = when (speech) { Speech.LYRIC, Speech.BOSSA, Speech.CLASSIC -> floatArrayOf(4f, 2f, 1.5f); Speech.LAID, Speech.DANCE, Speech.ISLAND -> floatArrayOf(2f, 0.7f, 4f); Speech.SWING, Speech.FUNK, Speech.LATIN -> floatArrayOf(2f, 2.5f, 2.5f); Speech.FOLK, Speech.PLAY -> floatArrayOf(3f, 1.2f, 1f); else -> floatArrayOf(2f, 3f, 1f) }
        // Mostly just before the last cadence, where a story has its turn.
        val at = if (units == 4) rng.pick(listOf(1, 2)) else rng.pick(listOf(units - 2, units - 2, units - 3, units / 2 - 2))
        return Event.entries[rng.weighted(w)] to at
    }
    private val open = setOf(Speech.BOSSA, Speech.LAID, Speech.DANCE, Speech.FUNK, Speech.LYRIC, Speech.ISLAND, Speech.LATIN, Speech.AMBIENT, Speech.MINIMAL)

    /** The step on which a closing note arrives: mostly the middle of the unit, but also at once, late, or ahead of the beat where the music pushes. */
    private fun arrival(rng: Rng): Int {
        val n = clock.steps
        val pushy = speech in setOf(Speech.BOSSA, Speech.SWING, Speech.LAID, Speech.DANCE, Speech.FUNK, Speech.LATIN, Speech.BLUES)
        return when {
            clock.metre == Metre.ODD || speech == Speech.AMBIENT -> if (speech == Speech.AMBIENT && clock.metre != Metre.ODD) rng.pick(listOf(0, 0, clock.steps / 4)) else -1
            n == 16 -> { val at = intArrayOf(8, 4, 6, 7, 10, 12, 0); at[rng.weighted(if (pushy) (if (speech == Speech.LAID) floatArrayOf(3f, 1.2f, 2.2f, 1f, 0f, 0f, 0.8f) else floatArrayOf(3f, 1.2f, 2.2f, 1.6f, 1f, 1f, 0.8f)) else floatArrayOf(4.2f, 1.6f, 0.4f, 0f, 0.4f, 2f, 0.9f))] }
            clock.metre == Metre.TRIPLE -> intArrayOf(n / 2, n / 3, n * 2 / 3, 0)[rng.weighted(floatArrayOf(4f, 1f, 1.3f, 1f))]
            else -> intArrayOf(n / 2, n / 4, n * 3 / 4, 0)[rng.weighted(floatArrayOf(4f, 1.2f, 1.8f, 0.8f))]
        }
    }

    /** Notes per unit the style wants: density, slowed for slow talkers. */
    private fun wanted(rng: Rng): Double {
        val base = when (speech) { Speech.AMBIENT -> 1.5; Speech.LAID -> 3.6; Speech.LYRIC, Speech.CLASSIC -> 4.6; Speech.BAROQUE, Speech.MINIMAL, Speech.REEL -> 9.0; Speech.FOLK -> if (clock.metre == Metre.COMPOUND) 7.4 else 5.6; else -> 5.6 }
        // Nobody wants more than about three notes a second from background music.
        val cap = clock.unitSec * (if (speech == Speech.BAROQUE || speech == Speech.REEL || speech == Speech.SWING) 3.2 else 2.4)
        return (base + (style.density - 0.45) * 9 + (rng.nextDouble() - 0.5) * 3.4).coerceIn(1.0, maxOf(2.0, cap * (0.75 + 0.55 * style.density)))
    }

    private fun pickScheme(units: Int, contrast: Boolean, rng: Rng): String {
        val riff = style.melody == MelodyId.RIFF || style.melody == MelodyId.HOOK || style.melody == MelodyId.MINIMAL_CELLS || speech == Speech.DANCE || speech == Speech.FUNK
        val four = when {
            contrast -> listOf("aAcH aAcG", "abAH abcG", "aAbH aAdG", "acAH dcAG")
            style.melody == MelodyId.CALL_RESPONSE -> listOf("abaH abcF", "abAH abaF", "aBaH aBcF")
            speech == Speech.AMBIENT -> listOf("abAH abcF", "aAbH aAcF", "a.AH a.cF")
            riff -> listOf("abaH abAF", "aAbH aAcF", "aabH aabF", "aabH ccaF", "abaH acbF", "abcH abaF")
            speech == Speech.BAROQUE -> listOf("aAAH bAAF", "abAH acAF", "aAAH aAcF")
            speech == Speech.CLASSIC -> listOf("abaH abcF", "aAcH aAcF", "abAH abcF", "aAbH aAcF", "abcH abdF")
            speech == Speech.FOLK || speech == Speech.REEL || speech == Speech.PLAY -> listOf("abaH abcF", "aabH aabF", "abaH cbaF", "aAbH aAcF", "abAH cbAF", "abcH ccaF", "abcH abdF")
            speech == Speech.LAID -> listOf("abaH abAF", "aAbH aAcF", "a.aH a.AF", "abAH abcF")
            else -> listOf("abaH abcF", "aAbH aAbF", "aAcH aAdF", "abAH abcF", "abAH cbAF", "aAbH ccaF", "abcH abdF")
        }
        val s = rng.pick(four).split(" ")
        if (units < 4) return if (units == 3) (if (rng.chance(0.5f)) "aAF" else "abF") else "aF"
        if (clock.phraseUnits == 2) return s.joinToString("") { "" + it[0] + it[3] }.repeat((units + 3) / 4).take(units).let { if (it.last().isUpperCase() && it.last() != 'A') it else it.dropLast(1) + "F" }
        // Four units alone make a small period: a question of two, an answer of two.
        return when (units) { 4 -> if (contrast) rng.pick(listOf("aHbG", "aHAG", "bHaG")) else rng.pick(listOf("aHaF", "aHaF", "aHAF", "aHcF")); else -> s.joinToString("") }
    }

    /** Height of each unit's main tone in scale steps: where the line is going over the whole theme. The last value is the landing. */
    private fun pickArc(units: Int, contrast: Boolean, blues: Boolean, rng: Rng): IntArray {
        val arcs = if (contrast) listOf(
            intArrayOf(7, 6, 5, 4, 5, 6, 7, 4), intArrayOf(5, 6, 7, 4, 8, 7, 5, 1), intArrayOf(4, 5, 6, 6, 7, 8, 6, 4), intArrayOf(8, 7, 5, 4, 7, 5, 4, 1),
        ) else listOf(
            intArrayOf(2, 3, 4, 1, 2, 5, 6, 0), intArrayOf(4, 4, 3, 1, 4, 5, 3, 0), intArrayOf(7, 6, 5, 4, 7, 5, 3, 0), intArrayOf(0, 2, 4, 4, 2, 4, 7, 0), intArrayOf(2, 4, 3, 1, 2, 5, 4, 0),
            intArrayOf(4, 2, 5, 4, 4, 7, 4, 0), intArrayOf(0, 1, 2, -1, 0, 3, 5, 0), intArrayOf(4, 5, 7, 4, 4, 8, 6, 7), intArrayOf(2, 0, 3, 1, 2, 4, 2, 0), intArrayOf(0, -1, 2, 1, 0, 2, 4, 0), intArrayOf(4, 6, 5, 4, 4, 6, 9, 7),
        )
        val a = rng.pick(arcs)
        val b = if (blues) intArrayOf(4, 2, 4, 3, 6, 0) else a
        val out = IntArray(units) { i -> b[if (blues) i * 6 / units else if (units == 4) i + 4 else i * 8 / units] }
        // Flat arcs are for hypnotic music, tall ones for singers.
        val span = when (speech) { Speech.AMBIENT, Speech.MINIMAL, Speech.LAID -> 0.75; Speech.LYRIC, Speech.CLASSIC -> 1.0; else -> 0.9 }
        return IntArray(units) { steps(out[it] * span) }.also { if (!contrast && !blues) it[units - 1] = if (out[units - 1] >= 6) n else 0 }
    }

    private class Habit(val same: Double, val third: Double, val leap: Double, val keep: Double, val swing: Double)
    /** Song from the south of Spain moves by step, falls, and turns around a note; it hardly leaps. */
    private val cante = style.harmony == com.storescore.engine.model.HarmonyId.ANDALUSIAN || style.scale == ScaleId.PHRYGIAN_DOMINANT
    /** Greek and Italian dances are sung by a whole table: neighbours on the scale, and a sigh at the end. */
    private val dancing = style.harmony == HarmonyId.GREEK || style.harmony == HarmonyId.ITALIAN
    private val habit = if (cante) Habit(0.1, 0.08, 0.3, 0.72, 0.05) else if (dancing) Habit(0.12, 0.1, 0.3, 0.72, 0.03) else when (speech) {
        Speech.LYRIC -> Habit(0.10, 0.14, 0.6, 0.68, 0.0); Speech.CLASSIC -> Habit(0.14, 0.24, 0.7, 0.66, 0.1); Speech.BAROQUE -> Habit(0.02, 0.16, 0.5, 0.82, 0.3)
        Speech.BOSSA -> Habit(0.24, 0.16, 0.55, 0.55, 0.15); Speech.SWING -> Habit(0.08, 0.28, 0.6, 0.62, 0.05); Speech.BLUES -> Habit(0.18, 0.12, 0.45, 0.6, 0.1)
        Speech.FOLK -> Habit(0.16, 0.24, 0.55, 0.62, 0.05); Speech.PLAY -> Habit(0.2, 0.3, 0.6, 0.6, 0.15); Speech.REEL -> Habit(0.04, 0.3, 0.4, 0.66, 0.25)
        Speech.LAID -> Habit(0.12, 0.2, 0.6, 0.6, 0.05); Speech.DANCE, Speech.FUNK -> Habit(0.28, 0.2, 0.5, 0.55, 0.15); Speech.LATIN -> Habit(0.2, 0.22, 0.5, 0.6, 0.1); Speech.ISLAND -> Habit(0.24, 0.24, 0.45, 0.6, 0.05)
        Speech.AMBIENT -> Habit(0.02, 0.4, 0.5, 0.5, 0.0); Speech.MINIMAL -> Habit(0.05, 0.4, 0.3, 0.4, 0.7)
    }

    /** The contour of an idea over its rhythm, relative to its first note. Quick notes run by step, leaps go into longer notes and are filled in afterwards. */
    private fun shape(cell: Cell, r: Rng, down: Boolean? = null, plain: Boolean = false): IntArray {
        val k = cell.size
        val out = IntArray(k)
        if (k < 2) return out
        if (k >= 4 && r.chance(habit.swing.toFloat())) { // rocking figure around an axis
            val fig = r.pick(listOf(intArrayOf(0, 2, 1, 2), intArrayOf(0, 2, 4, 2), intArrayOf(4, 2, 0, 2), intArrayOf(0, 1, 0, 2), intArrayOf(2, 0, 1, 0), intArrayOf(0, 4, 2, 4)))
            for (i in 0 until k) out[i] = fig[i % 4] - fig[0]
            return out
        }
        var dir = when (down) { true -> -1; false -> 1; null -> if (r.chance(if (cante) 0.35f else 0.55f)) 1 else -1 }
        // One distinctive interval per idea, preferably into a note that has time to be heard.
        val spots = (1 until k).filter { cell.on[it] - cell.on[it - 1] >= 2 || k <= 3 }
        val leapAt = if (!plain && spots.isNotEmpty() && r.chance(habit.leap.toFloat())) spots[r.weighted(FloatArray(spots.size) { cell.len[spots[it]].toFloat() + (if (spots[it] == 1) 1.5f else 0f) })] else -1
        var after = false
        for (i in 1 until k) {
            val gap = cell.on[i] - cell.on[i - 1]
            var d: Int
            if (i == leapAt) {
                val size = (if (n < 7) 1 else 2) + r.weighted(if (song) floatArrayOf(0.42f, 0.34f, 0.18f, 0.06f) else floatArrayOf(0.22f, 0.36f, 0.22f, 0.2f)); val up = r.chance(0.68f)
                d = if (up) size else -minOf(size, 4); dir = -d.sign; after = true
            } else {
                if (!after && !r.chance(habit.keep.toFloat())) dir = -dir
                d = if (gap <= 1) dir else if (r.chance(habit.same.toFloat())) 0 else if (!after && r.chance((if (n < 7) habit.third * 0.25 else habit.third).toFloat())) 2 * dir else dir
                after = false
            }
            out[i] = out[i - 1] + d
        }
        return out
    }

    /** What makes an idea worth hearing again. */
    private fun worth(cell: Cell, s: IntArray): Double {
        val k = s.size
        if (k <= 2) return 0.0
        var w = 0.0
        val range = s.max() - s.min()
        w -= if (range < 2) 1.6 else if (range in 3..7) 0.0 else if (range == 2) 0.5 else 0.5 * (range - 7)
        // An idea that spans an octave makes every return of it a leap; a voice keeps it within a sixth.
        if (song && n == 7 && range > 5) w -= 0.8 * (range - 5)
        val d = IntArray(k - 1) { s[it + 1] - s[it] }
        val turns = (1 until d.size).count { d[it] * d[it - 1] < 0 }
        w -= 0.45 * maxOf(0, turns - 1 - k / 6)
        val leaps = d.count { abs(it) >= 3 }
        w -= 0.7 * maxOf(0, leaps - 1)
        if (leaps == 1) w += 0.5
        val same = d.count { it == 0 }
        w -= 0.7 * maxOf(0, same - (k + 1) / 3)
        if (s.distinct().size <= 2 && k > 3) w -= 0.8
        // The long note should be somewhere special: at the top, the bottom or the end of the line.
        val long = s.indices.maxBy { cell.len[it] }
        if (s[long] == s.max() || long == k - 1) w += 0.3
        return w
    }

    private fun motif(want: Double, r: Rng, from: List<Cell>, not: Motif?): Motif {
        var best: Motif? = null
        repeat(5) {
            val c = Cells.toward(Cells.pick(from, want, r, not?.cell), want, clock, r).let { if (r.chance(0.4f)) Cells.vary(it, clock, speech, r) else it }.let { if (speech == Speech.REEL) it else Cells.lilting(it, clock) }
            val s = shape(c, r, not?.let { o -> o.shape.last() > 0 })
            var w = worth(c, s) + r.nextDouble() * 0.6
            if (not != null) w += 0.12 * minOf(5, Cells.distance(c, not.cell))
            val m = Motif(c, s, w)
            if (best == null || w > best!!.worth) best = m
        }
        return best!!
    }

    private fun grown(m: Motif, want: Double, r: Rng): Motif {
        var best: Motif? = null
        repeat(4) {
            val c = Cells.vary(m.cell, clock, speech, r).let { if (speech == Speech.REEL) it else Cells.lilting(it, clock) }
            val s = shape(c, r, m.shape.last() > 0); val x = Motif(c, s, worth(c, s) + r.nextDouble() * 0.4 - abs(c.size - want) * 0.05)
            if (best == null || x.worth > best!!.worth) best = x
        }
        return best!!
    }

    private fun mainNote(c: Cell): Int { var b = 0; var bw = -1.0; for (i in 0 until c.size) { val w = clock.strength(c.on[i] * clock.step) * 1.3 + minOf(c.len[i], 6) * 0.2; if (w > bw) { bw = w; b = i } }; return b }

    /** Asked for hundreds of thousands of times a theme, so every chord is worked out once. */
    private val costs = java.util.IdentityHashMap<Chord, DoubleArray>()
    private fun table(ch: Chord): DoubleArray = costs.getOrPut(ch) { DoubleArray(2 * WIDE + 1) { rub(it - WIDE, ch) } }
    private fun cost(step: Int, ch: Chord): Double = if (step in -WIDE..WIDE) table(ch)[step + WIDE] else rub(step, ch)
    private fun rub(step: Int, ch: Chord): Double {
        val pc = mod(mode.cents(step, ch), 1200)
        // In the chord, but a semitone from its third or its root: lovely in a voicing, sour as the long note of a song.
        if (song && ch.has(pc)) { val rel = mod(pc - ch.root, 1200); if (rel == 200 && 300 in ch.tones || rel == 1100) return 0.6 }
        if (ch.has(pc)) { val rel = mod(pc - ch.root, 1200); return if (rel == 0) 0.06 else if (rel in 300..400 || rel == 700) 0.0 else 0.12 }
        // A semitone above a chord tone fights with it; anything else is colour.
        val rub = ch.pcs.any { val d = mod(pc - it, 1200); d in 60..140 }
        val rel = mod(pc - ch.root, 1200)
        // Nor does a sung note sit well just under one, like a third below a suspended fourth.
        if (song && !rub && ch.pcs.any { val d = mod(it - pc, 1200); d in 60..140 }) return 1.1
        return if (rub) 1.7 else if (jazzy) (if (rel == 200 || rel == 900) 0.22 else 0.6) else if (rel == 200) 0.65 else 0.9
    }

    private fun place(m: IntArray, cell: Cell, at: Double, anchor: Int, chart: Chart): IntArray {
        // The main note of the idea looks for the chord tone nearest to where the arc wants it, the rest hangs on it.
        val main = mainNote(cell); var bestOff = 0; var bestC = 1e9
        for (off in -steps(6.0)..steps(16.0)) {
            var c = abs(off + m[main] - anchor) * 0.3
            for (i in m.indices) { val q = at + cell.on[i] * clock.step; val w = clock.strength(cell.on[i] * clock.step) * 0.8 + minOf(cell.len[i], 6) * 0.12; val s = off + m[i]; c += w * cost(s, chart.at(q)) + (if (s < lo || s > hi) 4.0 else 0.0) }
            if (c < bestC) { bestC = c; bestOff = off }
        }
        return IntArray(m.size) { bestOff + m[it] }
    }

    private fun attempt(units: Int, contrast: Boolean, blues: Boolean, scheme: String, arc: IntArray, want: Double, chart: Chart, r: Rng, beside: Theme?, ends: Ends): Theme {
        val a = motif(want, r, pool.head, null)
        val b = motif(want * 0.95, r, if (r.chance(0.5f)) pool.head else pool.run, a)
        // In a song the later ideas grow out of the first ones: the same rhythm, hardly changed, on a new line.
        val c = if (song) grown(a, want * 1.1, r) else motif(want * 1.15, r, pool.run, a)
        val d = if (song) grown(b, want, r) else motif(want, r, pool.head + pool.run, b)
        val half = Cells.pick(pool.half, want * 0.85, r); val full = Cells.pick(pool.full, want * 0.85, r)
        val bits = arrayOfNulls<Bit>(units)
        val u = clock.unitQ
        val first = HashMap<Char, Int>()
        val plan = if (blues) bluesPlan(units, r) else scheme
        for (i in 0 until units) {
            val ch = plan[i]; val at = i * u
            when (ch) {
                '.' -> bits[i] = Bit(Cell(IntArray(0), IntArray(0), clock.steps), IntArray(0), 0.0, 0)
                'H', 'F', 'G' -> {
                    // The cadence begins like the idea it closes, then lets go.
                    val stem = if (r.chance(if (song) 0.75f else 0.5f)) a.cell else null
                    // The middle close, a second one if there is one, and the last.
                    val which = if (ch == 'F') 2 else if (i >= units / 2 && ch != 'G') 1 else 0
                    val cell = land(close(stem, if (ch == 'F') full else half), ends.arrive[which].let { if (blues && ch == 'F') { val away = leaving(chart, at); if (away <= 4) 0 else if (it in 0..4) it else 4 } else if (ch == 'F' && it >= 0) maxOf(it, homecoming(chart, at)) else it }).let { x ->
                        // The last bar of a blues belongs to the turnaround.
                        if (blues && ch == 'F' && units == 6) Cell(x.on, IntArray(x.size) { j -> minOf(x.len[j], maxOf(1, minOf(clock.steps / 2, leaving(chart, at)) - x.on[j])) }, x.steps) else x }
                    bits[i] = Bit(cell, cadence(cell, at, ch, arc[i], (bits[i - 1]?.target?.lastOrNull() ?: arc[i]), chart, Closes.of(speech)[ends.formula[which]], ends.land), 0.8, if (ch == 'F') 2 else 1)
                }
                'A', 'B' -> { // the same idea on another step
                    val key = ch.lowercaseChar(); val src = first[key]
                    if (src == null) { val m = if (key == 'a') a else b; bits[i] = Bit(m.cell, place(m.shape, m.cell, at, arc[i], chart), 0.55, 0); first[key] = i }
                    else {
                        val s = bits[src]!!; var bs = 0; var bc = 1e9
                        for (shift in -4..4) if (shift != 0) {
                            val main = mainNote(s.cell); var x = abs(s.target[main] + shift - arc[i]) * 0.22 + abs(abs(shift) - 1) * 0.1
                            for (j in s.target.indices) { val q = s.cell.on[j] * clock.step; x += (clock.strength(q) * 0.8 + minOf(s.cell.len[j], 6) * 0.12) * cost(s.target[j] + shift, chart.at(at + q)) }
                            if (x < bc) { bc = x; bs = shift }
                        }
                        bits[i] = Bit(s.cell, IntArray(s.target.size) { s.target[it] + bs }, 0.8, 0)
                    }
                }
                else -> {
                    val src = first[ch]
                    if (src != null) bits[i] = bits[src]!!.let { Bit(it.cell, it.target, 1.0, 0) }
                    else { val m = when (ch) { 'a' -> a; 'b' -> b; 'c' -> c; else -> d }; bits[i] = Bit(m.cell, place(m.shape, m.cell, at, arc[i], chart), 0.5, 0); first[ch] = i }
                }
            }
        }
        ends.event?.let { (e, at) -> if (!blues && at < units && bits[at]!!.cadence == 0 && bits[at]!!.cell.size > 0) bits[at] = event(e, bits[at]!!, at * u, arc[at], want, chart, r) }
        return solve(units, bits.map { it!! }, chart, plan, a, r).let { Theme(it.tones, it.chart, it.units, it.unitQ, it.phrase, it.scheme, it.score, it.motif, ends.formula.toSet()) }
    }

    /** Twelve bars: the line, the line again over the subdominant, the answer. Every line leaves room behind it. */
    private fun bluesPlan(units: Int, r: Rng): String = if (units == 6) r.pick(listOf("a.a.bF", "abaBcF", "a.a.cF", "abABcF")) else r.pick(listOf("aa.HaA.HcbF.", "ab.Hab.HccF.", "aA.HaA.HcdF."))

    /** The step of the last unit on which the harmony has come home; the tune does not get there before it. */
    private fun homecoming(chart: Chart, at: Double): Int { val x = chart.spans.last(); return if (x.chord.root == 0 && x.at > at) minOf(clock.steps * 3 / 4, Math.ceil((x.at - at) / clock.step - 1e-6).toInt()) else 0 }

    /** The step on which the harmony leaves home again within the unit that begins [at]. */
    private fun leaving(chart: Chart, at: Double): Int = chart.spans.firstOrNull { it.at > at + 0.01 && it.chord.root != 0 }?.let { Math.round((it.at - at) / clock.step).toInt() } ?: clock.steps

    /** Lets the last note of a closing cell arrive on step [at] and stay. */
    private fun land(c: Cell, at: Int): Cell {
        if (at < 0 || c.on.last() == at || at >= clock.steps) return c
        val end = if (at >= clock.steps * 5 / 8) clock.steps else clock.steps - 2
        if (at == 0) return Cell(intArrayOf(0), intArrayOf(end), c.steps)
        val on = c.on.dropLast(1).filter { it < at }.toMutableList()
        // The way there may not have a hole in it.
        if (on.isEmpty()) on.add(maxOf(0, at - 4))
        while (at - on.last() > 4) on.add(on.last() + (if (at - on.last() >= 8) 4 else 2))
        return Cell((on + at).toIntArray(), IntArray(on.size + 1) { i -> if (i == on.size) end - at else (on.getOrNull(i + 1) ?: at) - on[i] }, c.steps)
    }

    private fun close(stem: Cell?, cad: Cell): Cell {
        if (stem == null || stem.steps != cad.steps) return cad
        val at = cad.on.last()
        val on = stem.on.filter { it < at - 1 }
        if (on.isEmpty() || on.size < 2) return cad
        val len = on.indices.map { i -> minOf(stem.len[i], (if (i + 1 < on.size) on[i + 1] else at) - on[i]) }
        return Cell((on + at).toIntArray(), (len + cad.len.last()).toIntArray(), cad.steps)
    }

    private fun cadence(cell: Cell, at: Double, kind: Char, arc: Int, from: Int, chart: Chart, tail: IntArray, land: Int): IntArray {
        val k = cell.size
        val end = at + cell.on.last() * clock.step
        val ch = chart.at(end + 0.01)
        val goal = if (kind == 'F') {
            val octave = if (lo > 0 || abs(from - n) + 1 < abs(from) && hi >= n) n else 0
            val home = (if (arc >= n && hi >= n) n else octave).let { h -> val x = (h + land * n / 7).let { if (song && it - n >= lo && abs(it - n - from) < abs(it - from)) it - n else it }; if (land > 0 && cost(x, ch) < 0.3 && !(song && abs(x - from) > 3)) x else h }
            // A tune over a loop may land on the third or the fifth; everything else goes home.
            if (cost(home, ch) < 0.5) home else (maxOf(lo, home - 3)..minOf(hi, home + 4)).minBy { cost(it, ch) * 3 + abs(it - home) * 0.3 }
        } else {
            val open = setOf(1, 2, 4, 6).map { it * n / 7 }
            (lo + 1..hi - 2).minBy { cost(it, ch) * 2.5 + abs(it - arc) * 0.35 + (if (mod(it, n) in open) 0.0 else 0.35) }
        }
        val out = IntArray(k)
        out[k - 1] = goal
        // Backwards from the goal by the formula; before that the line comes from wherever it was.
        for (i in k - 2 downTo 0) { val b = k - 2 - i; val m = tail.size; val t = goal + (if (b < m) tail[b] else tail[m - 1] + (b - m + 1)); out[i] = if (b < minOf(3, m)) t else Math.round(t + (from - t) * minOf(1.0, (b - 1) / maxOf(1.0, k - 2.0))).toInt() }
        return out
    }

    /** Settles all pitches together: near the plan, at peace with the harmony, singable. A shortest path over scale steps with memory of the last move. */
    private fun solve(units: Int, bits: List<Bit>, chart: Chart, plan: String, motif: Motif, r: Rng): Theme {
        class N(val q: Double, val len: Double, val target: Int, val hold: Double, val w: Double, val cad: Int, val unit: Int, val last: Boolean, val slow: Double)
        val notes = ArrayList<N>()
        for ((u, b) in bits.withIndex()) for (i in 0 until b.cell.size) {
            val q = u * clock.unitQ + b.cell.on[i] * clock.step
            // What counts as a passing note in a dance is a whole second in a spa, and has to agree with its chord.
            val slow = if (song) ((b.cell.len[i] * clock.unitSec / clock.steps - 0.55) * 0.6).coerceIn(0.0, 0.5) else 0.0
            notes.add(N(q, b.cell.len[i] * clock.step, b.target[i], b.hold, clock.strength(b.cell.on[i] * clock.step) * 0.75 + minOf(b.cell.len[i], 8) * 0.09 + slow, if (i == b.cell.size - 1) b.cadence else 0, u, i == b.cell.size - 1, slow))
        }
        val k = notes.size
        if (k == 0) return Theme(emptyList(), chart, units, clock.unitQ, clock.phraseUnits, plan, -99.0, emptyList())
        val under = notes.map { t -> val a = chart.index(t.q + 0.01); val z = chart.index(t.q + t.len - 0.4); if (z > a) (a + 1..z).map { chart.spans[it].chord } else emptyList() }
        // A tune people can hum stays within about a tenth, wherever its plan puts it.
        val sorted = notes.map { it.target }.sorted(); val middle = (sorted[k / 10] + sorted[k - 1 - k / 10]) / 2.0; val wide = steps(8.0) / 2.0
        val stray = DoubleArray(states) { if (song) maxOf(0.0, abs(lo + it - middle) - wide) * 0.8 else 0.0 }
        // Memory: 0 stood still or stepped, 1 leapt up, 2 leapt down.
        val sz = states * 3
        var prev = DoubleArray(sz) { 1e9 }; val back = Array(k) { IntArray(sz) }
        val leapAt = 3
        for (i in 0 until k) {
            val t = notes[i]; val ch = chart.at(t.q + 0.01)
            val cur = DoubleArray(sz) { 1e9 }
            val before = if (i > 0) table(chart.at(notes[i - 1].q + 0.01)) else null
            val pitch = IntArray(states) { mode.cents(lo + it, ch) }; val was = if (i > 0) chart.at(notes[i - 1].q + 0.01).let { h -> IntArray(states) { x -> mode.cents(lo + x, h) } } else pitch
            for (s in 0 until states) {
                val step = lo + s
                // A held note has to agree with every chord it is held over.
                var e = cost(step, ch)
                for (x in under[i]) e = maxOf(e, cost(step, x) * 0.9)
                var c = (t.w * 1.5 + t.slow * 3) * e + abs(step - t.target) * 0.42 * t.hold + (if (abs(step - t.target) > 2) 0.4 else 0.0)
                c += stray[s]
                if (t.cad == 2 && step != t.target) c += 3.0
                if (t.cad == 1) c += e * 1.4
                if (i == 0) { cur[s * 3] = c; continue }
                val p = notes[i - 1]
                val gap = t.q - (p.q + p.len)
                val rest = gap > 0.9 * clock.step * 2
                for (o in 0 until states) {
                    val d = s - o; val ad = abs(d)
                    val pe = before!![lo + o + WIDE]
                    var x = 0.0
                    if (ad > 5) x += (ad - 5) * (if (rest) 0.4 else 1.0)
                    if (song && n == 7 && ad > 3) x += (ad - 3) * (if (rest) 0.4 else 0.75)
                    if (n < 7 && ad > 1) x += 0.25 * (ad - 1)
                    if (ad == 6 || ad == 4 && n == 5) x += 0.2
                    if (!rest && pe > 0.45 && ad != 1) x += 1.1 * p.w * pe + 0.25
                    if (!rest && ad >= 2) { val semis = abs(pitch[s] - was[o]); if (semis == 600 || semis in 1000..1130) x += 1.3 }
                    // Coming back to the plan's own interval matters more than hitting its exact steps.
                    val want = t.target - p.target
                    x += abs(d - want) * 0.5 * minOf(t.hold, p.hold) + (if (d.sign != want.sign && abs(want) > 0) (if (d == 0) (if (t.unit % clock.phraseUnits == clock.phraseUnits - 1) 1.0 else 0.6) else 0.35) else 0.0)
                    if (t.q - p.q < 0.26 && ad > 2) x += 0.8
                    for (m in 0..2) {
                        val v = prev[o * 3 + m]; if (v >= 1e8) continue
                        var y = v + x + c
                        if (m == 1 && !rest) { if (d > 0) y += if (ad >= 2) 1.4 else 0.35 } else if (m == 2 && !rest) { if (d < 0) y += if (ad >= 2) 1.4 else 0.35 }
                        val nm = if (d >= leapAt) 1 else if (d <= -leapAt) 2 else 0
                        val j = s * 3 + nm
                        if (y < cur[j]) { cur[j] = y; back[i][j] = o * 3 + m }
                    }
                }
            }
            prev = cur
        }
        var j = prev.indices.minBy { prev[it] }; val total = prev[j]
        val path = IntArray(k)
        for (i in k - 1 downTo 0) { path[i] = lo + j / 3; j = back[i][j] }
        val tones = ArrayList<Tone>(k)
        for (i in 0 until k) {
            val t = notes[i]; val ch = chart.at(t.q + 0.01)
            val falling = i + 1 < k && path[i + 1] < path[i]
            var cents = mode.cents(path[i], ch, falling)
            // Raised sixth and seventh in minor belong to rising lines; a leading tone that falls away loses its sharp unless the harmony holds it.
            if (style.scale == ScaleId.HARMONIC_MINOR && falling && mod(cents, 1200) == 1100 && !ch.has(1100)) cents -= 100
            tones.add(Tone(t.q, t.len, cents, t.w, t.unit, t.last && (t.cad > 0)))
        }
        return Theme(tones, chart, units, clock.unitQ, clock.phraseUnits, plan, judge(tones, path, total / k, units) + motif.worth * 0.5, motif.shape.toList())
    }

    private fun judge(t: List<Tone>, p: IntArray, perNote: Double, units: Int): Double {
        var s = -perNote * 2.2
        val k = p.size
        if (k < 4) return s
        val top = p.max(); val range = top - p.min()
        val good = steps(if (speech == Speech.AMBIENT || speech == Speech.LAID || speech == Speech.MINIMAL) 7.0 else if (song) 8.0 else 9.0)
        s -= abs(range - good).let { if (it <= 2) 0.0 else (it - 2) * (if (range > good) 0.6 else 0.35) }
        // One summit, late rather than early.
        val peaks = p.indices.filter { p[it] == top && (it == 0 || p[it - 1] != top) }
        s -= 0.18 * (peaks.size - 1)
        val at = t[peaks.last()].at / (t.last().end); if (at in 0.45..0.9) s += 0.5
        val d = IntArray(k - 1) { p[it + 1] - p[it] }
        val moving = d.count { it != 0 }.coerceAtLeast(1)
        val stepwise = d.count { abs(it) == 1 }.toDouble() / moving
        s -= abs(stepwise - (if (speech == Speech.AMBIENT || speech == Speech.MINIMAL) 0.45 else if (cante) 0.85 else if (dancing) 0.8 else if (song) 0.75 else 0.66)) * 2.0
        s -= 2.0 * maxOf(0.0, d.count { it == 0 }.toDouble() / d.size - 0.25)
        if (speech != Speech.PLAY && speech != Speech.DANCE) s -= 0.4 * (1 until d.size).count { d[it] == 0 && d[it - 1] == 0 }
        // A rhythm needs an event: one note that stays, air somewhere, and units that do not all speak alike.
        if (speech != Speech.BAROQUE && speech != Speech.MINIMAL && speech != Speech.REEL) {
            val ds = t.map { it.dur }.sorted(); if (ds.last() >= ds[k / 2] * 2.4) s += 0.4
            if ((1 until k).any { t[it].at - t[it - 1].end > clock.step * 1.5 }) s += 0.25
            val kinds = t.groupBy { it.unit }.values.map { l -> l.map { Math.round((it.at % clock.unitQ) * 8) } }.distinct().size
            s -= 0.45 * maxOf(0, minOf(if (song) 3 else 4, units / 2) - kinds)
        }
        val zig = (1 until d.size).count { d[it] * d[it - 1] < 0 }.toDouble() / d.size
        s -= 2.0 * maxOf(0.0, zig - 0.45)
        // After a leap the ear wants steps; leap upon leap is an exercise, not a song.
        if (n == 7 && speech != Speech.AMBIENT && speech != Speech.MINIMAL) s -= 4.0 * maxOf(0.0, (1 until d.size).count { abs(d[it]) >= 3 && abs(d[it - 1]) >= 2 || abs(d[it]) >= 2 && abs(d[it - 1]) >= 3 }.toDouble() / d.size - 0.08)
        return s
    }
}

/** Ways of ending a phrase, read backwards from the last note in scale steps above or below it. Every kind of music has its own. */
internal object Closes {
    private fun p(vararg s: String) = s.map { it.split(" ").map(String::toInt).toIntArray() }
    private val common = p("1 2 3", "1 2 1 3", "-1 1 2", "1 -1 1", "2 1 2", "-1 -2 -3", "-3 -2 -1", "1 3 2", "2 4 3", "1 1 2")
    private val song = common + p("1 0 1 2", "-2 -1 1", "4 3 2", "2 3 4", "1 4 3", "-1 0 1")
    private val folk = p("1 2 3", "1 2 0", "-1 0 1", "0 1 2", "0 0 1", "1 1 2", "-1 -2 -3", "-3 -2 -1", "2 1 2", "2 4 2", "1 -1 0", "0 -1 1", "4 2 1", "-3 0 2", "1 3 2 4")
    /** Singers step into the last note. */
    private val sung = song.filter { abs(it[0]) <= 2 }
    private val table = folk.filter { abs(it[0]) <= 2 }
    private val classic = p("1 2 3", "1 0 1 2", "-1 1 2", "-1 0 1", "1 1 2 3", "1 -1 0 1", "1 3 2 4", "0 -1 1 2", "1 2 4 2", "-1 -2 0", "1 3 5", "-1 1 3", "2 1 2 3", "1 2 1 2")
    private val swing = p("1 -1", "-1 1", "2 1 -1", "-2 -1 1", "1 2 4", "-1 -2 -4", "2 4 5", "-3 -1 1", "1 3 5 4", "2 0 1", "4 2 1", "-1 1 2 3", "1 0 -1", "-2 0 1")
    private val bossa = p("1 2 1", "1 1 2", "0 1 1", "2 1 2", "-1 0 -1", "1 -1 1", "-2 -1 0", "2 3 2", "1 0 1", "3 2 1", "-1 1 1", "0 2 1")
    private val blues = p("1 2 1", "1 0 1", "-1 0 1", "-1 -2 0", "1 2 3", "2 1 2", "1 -1 1", "0 1 2", "-1 1 0", "1 3 2", "3 2 1", "0 -1 -2")
    private val beat = p("1 0 1", "-1 0 -1", "0 1 0", "2 0 1", "1 2 0", "-1 1 0", "0 0 -1", "3 2 1", "-2 -1 0", "2 1 0", "1 1 -1", "4 2 1")
    private val still = p("1", "-1", "2", "-2", "3", "4 2", "-3", "1 3", "2 4", "-1 2")

    fun of(s: Speech): List<IntArray> = when (s) {
        Speech.LYRIC -> sung; Speech.CLASSIC, Speech.BAROQUE -> classic; Speech.FOLK, Speech.PLAY -> table; Speech.REEL -> folk; Speech.SWING -> swing; Speech.BOSSA -> bossa; Speech.BLUES -> blues
        Speech.FUNK, Speech.DANCE, Speech.LATIN, Speech.ISLAND, Speech.LAID -> beat; Speech.AMBIENT, Speech.MINIMAL -> still
    }
}
