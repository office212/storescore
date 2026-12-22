package com.storescore.engine.compose.jewish

import com.storescore.engine.model.Rng
import kotlin.math.abs
import kotlin.math.roundToInt

/** A note of a tune as it would stand on paper: [at] and [dur] in grid units, [sem] in semitones above the home tonic. */
internal class Tone(@JvmField val at: Int, @JvmField val dur: Int, @JvmField val degree: Int, @JvmField val sem: Int, @JvmField val bar: Int)

/** One strain. [tones] closes on the tonic; [open] is the last bar of a first ending, and [pickup] leads into the strain (negative times). */
internal class Strain(val letter: Char, val bars: List<Bar>, val tones: List<Tone>, val open: List<Tone>?, val openBar: Bar?, val pickup: List<Tone>, val plan: String, val cost: Double) {
    fun at(bar: Int, first: Boolean): Bar = if (first && openBar != null && bar == bars.size - 1) openBar else bars[bar]
}

internal class Tune(val genre: Genre, val meter: Meter, val home: Shteyger, val strains: Map<Char, Strain>, val pickupUnits: Int)

/** Compass of the singer in semitones around the tonic. */
internal class Compass(val low: Int, val high: Int)

/** What a bar of tune does with time. */
internal enum class Feel { RUN, DOT, LONG, PUSH, AIR, LAND }

/**
 * Writes tunes the way they are made by ear. A strain has a character of its own: running, dotted, broad, leaning over the beat. Its
 * phrase is a bar that moves and a bar that arrives, said again word for word more often than it is moved, then turned towards home.
 * Every strain is tried many times over the same motifs and the most singable attempt is kept.
 */
internal class TuneWriter(private val genre: Genre, private val meter: Meter, private val home: Shteyger, private val density: Double, private val barSec: Double, private val compass: Compass, private val pop: Boolean, private val seed: Long) {
    /** Rhythm in units, negative for a rest; [contour] holds one scale step per sounding note, counted from the first. */
    private class Motif(val rhythm: IntArray, val contour: IntArray, val kind: Int, /** The degree a saying of the mode begins on; null when the figure may stand anywhere. */ val seat: Int? = null) {
        val notes get() = contour.size
        val centre = (contour.max() + contour.min()) / 2.0
    }

    private val u = meter.units
    private val slow = genre.mood == Mood.SLOW
    private val dance = genre.mood == Mood.DANCE || genre == Genre.MARCH
    private val perBar = (genre.rate * (0.72 + 0.56 * density) * barSec).coerceIn(2.0, u * 0.95)
    private val syncopated = genre == Genre.BULGAR || genre == Genre.TERKISH || genre == Genre.SIMCHA || genre == Genre.FREYLEKHS || genre == Genre.STEP || genre == Genre.POP

    fun write(letters: String, bars: Int): Tune {
        val rng = Rng(Rng.derive(seed, "tune"))
        val pickup = if (rng.chance(if (genre.mood == Mood.FREE) 0f else 0.6f)) (if (meter.groups[0] == 3) intArrayOf(1, 1, 3) else if (genre.mood == Mood.DANCE) intArrayOf(2, 2, 1, 4) else intArrayOf(1, 2, 2, 4))[rng.nextInt(if (meter.groups[0] == 3) 3 else 4)] else 0
        val names = letters.toSortedSet().toList()
        val summit = if (names.size > 2) 'C' else names.last()
        val out = LinkedHashMap<Char, Strain>()
        val used = HashSet<String>(); val gaits = HashSet<String>()
        var before: Character? = null; var first: Character? = null
        for (l in names) {
            val r = Rng(Rng.derive(seed, l.code.toLong()))
            val who = character(r, before, first)
            if (first == null) first = who
            before = who
            val a = saying(r, who.a) ?: motif(r, who.a, null); val b = motif(r, who.b, a); val c = if (r.chance(0.35f)) fragment(r, a) ?: motif(r, who.c, b) else motif(r, who.c, b)
            // Harmony and plan are this seed's own choice. Left to the search, the plainest pair would win every time.
            val schemes = Schemes.choices(home, l, minOf(bars, 8), pop); val plans = plansFor(l, l == summit, bars)
            val scheme = r.pick(schemes); val other = r.pick(schemes); val plan = plans[r.weighted(FloatArray(plans.size) { plans[it].first })].second; val second = r.pick(plans).second
            // Where in the voice this strain lives, and the tone it starts from.
            val middle = when { l == 'A' -> 3.0 + 3.5 * r.nextDouble(); l == summit -> 8.5 + 2.0 * r.nextDouble(); l == 'D' -> 5.0 + 3.0 * r.nextDouble(); else -> 6.0 + 2.5 * r.nextDouble() }.coerceAtMost(compass.high - 4.5)
            val start = when { l == 'A' -> intArrayOf(0, 0, 3, 7, 7, 12)[r.nextInt(6)]; l == summit -> 12; else -> intArrayOf(7, 7, 5, 12, 3)[r.nextInt(5)] }.coerceAtMost(compass.high - 2)
            var best: Attempt? = null
            for (k in 0 until TRIES + 30) {
                // Some pairs of plan and harmony do not suit these motifs; then others are tried.
                val stuck = k >= TRIES
                if (stuck && best!!.cost < (if (bars == 16) 10.0 else 7.0)) break
                val t = attempt(l == summit, if (stuck) r.pick(schemes) else if (k % 3 == 2) other else scheme, if (stuck) r.pick(plans).second else if (k % 4 == 3) second else plan, bars, a, b, c, middle, start, Rng(Rng.derive(seed, l.code.toLong(), 7, k.toLong())), used, gaits, out.values.maxOfOrNull { x -> x.tones.maxOf { it.sem } })
                if (best == null || t.cost < best.cost) best = t
            }
            val t = best!!
            used.addAll(t.used); gaits.add(t.gait)
            out[l] = finish(l, t, pickup, used, Rng(Rng.derive(seed, l.code.toLong(), 9)))
        }
        return Tune(genre, meter, home, out, pickup)
    }

    // ---- character: what the strain does with time ----

    private class Character(val a: Feel, val b: Feel, val c: Feel, val broad: Boolean)
    private val characters = listOf(
        Character(Feel.RUN, Feel.LAND, Feel.RUN, false), Character(Feel.DOT, Feel.LAND, Feel.RUN, false), Character(Feel.LONG, Feel.RUN, Feel.LONG, true),
        Character(Feel.LAND, Feel.RUN, Feel.RUN, false), Character(Feel.LONG, Feel.LAND, Feel.RUN, true), Character(Feel.AIR, Feel.LAND, Feel.RUN, false),
        Character(Feel.LONG, Feel.LONG, Feel.DOT, true), Character(Feel.DOT, Feel.DOT, Feel.LAND, false), Character(Feel.PUSH, Feel.LAND, Feel.RUN, false),
        Character(Feel.PUSH, Feel.RUN, Feel.LAND, false), Character(Feel.LAND, Feel.DOT, Feel.RUN, true),
    )
    private fun character(r: Rng, before: Character?, first: Character?): Character {
        val fit = characters.filter { (syncopated || it.a != Feel.PUSH) && (!slow || it.a != Feel.AIR) && it !== before && it !== first && (before == null || it.broad != before.broad || it.a != before.a && it.b != before.b) }
        return if (before != null && r.chance(0.7f)) r.pick(fit.filter { it.broad != before.broad }.ifEmpty { fit }) else r.pick(fit)
    }

    private fun rhythm(r: Rng, feel: Feel, like: IntArray?): IntArray {
        val book = (if (u == 6 && meter.groups[0] == 3) THREES else BARS[u]) ?: return cells(r, feel)
        val want = when (feel) { Feel.RUN -> perBar * 1.15; Feel.DOT, Feel.PUSH, Feel.AIR -> perBar; Feel.LONG, Feel.LAND -> perBar * 0.62 }
        // One long note is an arrival, not a motif.
        val all = book.getValue(feel).filter { x -> x.count { it > 0 } > 1 && (like == null || !x.contentEquals(like)) }
        return all[r.weighted(FloatArray(all.size) { i -> val n = all[i].count { it > 0 }; (1.0 / (0.6 + (n - want) * (n - want))).toFloat() })]
    }

    /** Bars nobody wrote a list for are put together from their beat groups. */
    private fun cells(r: Rng, feel: Feel): IntArray {
        val out = ArrayList<Int>(); val g = meter.groups
        for ((i, len) in g.withIndex()) {
            if (feel == Feel.LAND && i >= (g.size + 1) / 2) { if (i == (g.size + 1) / 2) out.add(g.drop(i).sum()); continue }
            val c = CELLS.getValue(if (len == 6) 3 else len); val want = perBar * len / u * (if (feel == Feel.LONG) 0.6 else 1.1)
            repeat(if (len == 6) 2 else 1) { val x = c.minBy { abs(it.size - want) + r.nextDouble() * 1.6 + (if (feel == Feel.DOT && it.contentEquals(intArrayOf(3, 1))) -2 else 0) }; out.addAll(x.toList()) }
        }
        return out.toIntArray()
    }

    // ---- contour: where it goes ----

    private fun motif(r: Rng, feel: Feel, other: Motif?): Motif {
        repeat(30) {
            val x = rhythm(r, feel, other?.rhythm); val n = x.count { it > 0 }
            val kind = r.nextInt(KINDS)
            if (other != null && kind == other.kind) return@repeat
            val c = contour(r, n, kind, feel == Feel.LAND) ?: return@repeat
            val span = c.max() - c.min()
            if (span > 5 || span == 0 && feel != Feel.LONG && n > 2 || span == 0 && other != null && other.contour.max() == other.contour.min()) return@repeat
            if (other != null && c.contentEquals(other.contour)) return@repeat
            return Motif(x, c, kind)
        }
        val x = rhythm(r, feel, null); val n = x.count { it > 0 }
        return Motif(x, IntArray(n) { minOf(it, 2 * (n - 1) - it) % 4 }, -1)
    }

    /** Every mode has its sayings, turns that tell the ear at once where it is. */
    private fun saying(r: Rng, feel: Feel): Motif? {
        if (!r.chance(if (home == Shteyger.FREYGISH || home == Shteyger.MI_SHEBERACH || home == Shteyger.MALACH) 0.7f else 0.35f)) return null
        val book = SAYINGS[home] ?: return null
        repeat(12) {
            val x = rhythm(r, feel, null); val n = x.count { it > 0 }
            val all = book.filter { it.size == n }; if (all.isEmpty()) return@repeat
            val d = r.pick(all); return Motif(x, IntArray(n) { d[it] - d[0] }, 100, d[0])
        }
        return null
    }

    /** The gestures singers know by name, stretched to the number of notes. Null when the gesture needs more. */
    private fun contour(r: Rng, n: Int, kind: Int, lands: Boolean): IntArray? {
        if (n == 1) return intArrayOf(0)
        if (n == 2) return intArrayOf(0, intArrayOf(1, -1, 0, 3, -2, 2, 4, -3)[r.nextInt(8)])
        val up = if (r.chance(0.5f)) 1 else -1
        val half = (n + 1) / 2
        return when (kind) {
            // Knocking on one tone, then a step away.
            0 -> { val k = if (n <= 3) 2 else r.range(3, minOf(n, 5)); IntArray(n) { if (it < k) 0 else up * (it - k + 1).coerceAtMost(3) } }
            // A leap up, and step by step down into the gap.
            1 -> { val j = r.pick(if (n >= 5) listOf(3, 4, 5) else listOf(3, 3, 4)); IntArray(n) { if (it == 0) 0 else j - (it - 1).coerceAtMost(j) } }
            // Held against the leap: the same tone twice, then up.
            2 -> { val j = r.pick(listOf(3, 4, 2)); IntArray(n) { if (it < 2) 0 else j - (it - 2) } }
            3 -> if (n > 6) null else IntArray(n) { it }
            4 -> if (n > 6) null else IntArray(n) { -it }
            // Over the hill.
            5 -> IntArray(n) { if (it < half) it.coerceAtMost(3) else (minOf(half - 1, 3) - (it - half + 1)) }
            // Down into the valley and back.
            6 -> IntArray(n) { if (it < half) -it.coerceAtMost(3) else -(minOf(half - 1, 3) - (it - half + 1)) }
            // Round one tone.
            7 -> IntArray(n) { intArrayOf(0, 1, 0, -1, 0, 1, 0, 0)[it % 8] }
            // Each tone twice.
            8 -> if (n < 4) null else IntArray(n) { up * (it / 2) }
            // The chord, then a step.
            9 -> if (n > 5) null else IntArray(n) { intArrayOf(0, 2, 4, 3, 2)[it] }
            10 -> if (n < 4) null else IntArray(n) { val run = n - 1 - it; if (it == 0) 0 else -2 + (n - 2 - run).coerceAtMost(4) }
            // A sigh repeated.
            11 -> if (n < 4) null else IntArray(n) { val k = it % (n - half).coerceAtLeast(2); (if (k == 0) 1 else if (k == 1) 0 else -1) - it / (n - half).coerceAtLeast(2) }.let { x -> IntArray(n) { x[it] - x[0] } }
            else -> { val start = IntArray(n) { 0 }; for (i in 1 until n) start[i] = start[i - 1] + (if (i == n - 1 && lands) -up * 2 else if (i % 3 == 2) 0 else up); start }
        }
    }

    /** Half of a motif said twice: the way a phrase hurries to its end. */
    private fun fragment(rng: Rng, m: Motif): Motif? {
        val g = meter.groups; var x = 0; var i = 0
        while (i < m.rhythm.size && x < g[0]) { x += abs(m.rhythm[i]); i++ }
        if (x != g[0] || m.rhythm.take(i).any { it < 0 } || u - g[0] != g[0] || i < 2) return null
        val head = m.rhythm.copyOfRange(0, i); val c = m.contour.copyOfRange(0, i)
        val step = intArrayOf(-1, -1, 0, 1)[rng.nextInt(4)]
        return Motif(head + head, c + IntArray(i) { c[it] + step }, 90)
    }

    // ---- strains ----

    private class Attempt(val scheme: List<Bar>, val tones: ArrayList<Tone>, val cost: Double, val used: List<String>, val gait: String, val plan: String)

    /**
     * Letters are bars: a, b, c motifs; a' the motif moved; a* the same beginning with another end; L a held shout; H a half close; K the
     * walk home; F home. A letter that comes back plain is the same bar note for note, and brings its chord with it.
     */
    private fun plansFor(letter: Char, summit: Boolean, bars: Int): List<Pair<Float, String>> = when {
        bars == 4 -> PLANS4
        bars == 16 -> PLANS16
        summit && letter != 'A' -> if (slow) PLANS_TOP.filter { !it.second.startsWith("L L") } else PLANS_TOP.filter { roomFor(it.second) }
        else -> PLANS8.filter { roomFor(it.second) }
    }

    private fun roomFor(plan: String) = dance && barSec < 1.0 || plan.split(' ').groupingBy { it }.eachCount().values.max() <= 3

    private fun harmony(text: String, bars: Int): Array<Bar> {
        val s = Schemes.parse(text, home)
        if (bars <= 8) return s.toTypedArray()
        // Sixteen bars are the eight sung twice, the first time left open.
        val prep = if (home == Shteyger.MAJOR || home == Shteyger.MALACH) "4" else if (home == Shteyger.MI_SHEBERACH) "1m" else "4m"
        return (s.take(6) + Schemes.parse(prep, home) + Schemes.parse(openChord(null), home) + s).toTypedArray()
    }

    private fun attempt(summit: Boolean, harmony: String, plan: String, count: Int, a: Motif, b: Motif, c: Motif, middle: Double, start: Int, rng: Rng, used: Set<String>, gaits: Set<String>, highest: Int?): Attempt {
        val scheme = harmony(harmony, count)
        val slots = plan.split(' ')
        val top = compass.high; val low = compass.low
        val tones = ArrayList<Tone>()
        var cost = 0.0; var last = start; var gait = ""
        val formulas = ArrayList<String>()
        val recent = HashMap<Char, Int>(); val placed = HashMap<String, Int>(); var direction = 0
        var shout = Int.MIN_VALUE; var echo: Cadences.Formula? = null
        for ((i, slot) in slots.withIndex()) {
            val bar = scheme[i]; val t0 = i * u
            // Rising to two thirds of the way and falling home.
            val arch = middle + 2.6 * kotlin.math.sin(Math.PI * (i + 1.0) / (slots.size + 1)) - 1.0
            when (slot[0]) {
                'F' -> {
                    val octave = if (last >= 9 && top >= 12) 7 else 0
                    val f = echo ?: Cadences.homes(meter, dance).minBy { x -> (if (x.text in used && x.lengths.size > 2) 3.0 else 0.0) + (if (x.degrees.size > 1 && abs(perBar * 0.6 - x.degrees.size) > 2) 1.0 else 0.0) + rng.nextDouble() * 2.5 + (if (bar.sem(x.degrees.min() + octave) < low) 9 else 0) }
                    if (echo == null) formulas.add(f.text)
                    cost += leap(last, bar.sem(f.degrees[0] + octave)) * 1.2
                    last = place(tones, bar, i, scale(f.lengths), IntArray(f.degrees.size) { f.degrees[it] + octave })
                }
                'K' -> {
                    val echoing = i + 1 < slots.size && last < 10 && rng.chance(0.14f)
                    val pool = if (echoing) Cadences.echoes(meter).ifEmpty { Cadences.walks(home, meter) } else Cadences.walks(home, meter)
                    // Both bars of an echo go home, so the chords of the scheme give way.
                    val both = if (echoing && Cadences.echoes(meter).isNotEmpty()) Schemes.parse(CLOSE.getValue(home), home)[0] else null
                    val on = both ?: bar
                    var x = Double.MAX_VALUE; var pick = pool[0]; var shift = 0
                    for (f in pool) for (oct in if (last >= 10 && top >= 14) intArrayOf(0, 7) else intArrayOf(0)) {
                        val n = f.degrees.size; val d = IntArray(n) { f.degrees[it] + oct }
                        if (d.any { on.sem(it, on.chords[0]) > top || on.sem(it, on.chords[0]) < low }) continue
                        if (f.lengths.any { it == 1 } && barSec / u < 0.13) continue
                        val y = leap(last, on.sem(d[0], on.chords[0])) * 0.8 + (fit(on, scale(f.lengths), d, 0) * 0.4).coerceAtMost(3.0) + maxOf(0.0, abs(n - perBar * 0.7) - 2.0) * 0.45 + rng.nextDouble() * 5.2 + (if (f.degrees.distinct().size == 1) 1.0 else 0.0) + (if (f.text in used) 5.0 else 0.0) + (if (f.gait in gaits) 1.6 else 0.0)
                        if (y < x) { x = y; pick = f; shift = oct }
                    }
                    cost += x.coerceAtMost(12.0); formulas.add(pick.text); gait = pick.gait
                    if (both != null) { scheme[i] = both; scheme[i + 1] = both; echo = pick }
                    last = place(tones, on, i, scale(pick.lengths), IntArray(pick.degrees.size) { pick.degrees[it] + shift })
                }
                'H' -> {
                    // A question: come to an open tone and wait there.
                    val f = Cadences.halves(meter).minBy { x -> (if (x.text in used) 4.0 else 0.0) + (if (x.lengths.any { it == 1 } && barSec / u < 0.13) 4.0 else 0.0) + maxOf(0.0, x.degrees.size - perBar * 0.8) + rng.nextDouble() * 3 }
                    val chord = bar.chords.last()
                    val goals = (bar.degree(low)..bar.degree(top)).filter { val s = bar.sem(it, chord); chord.has(s) && Math.floorMod(s, 12) != 0 && s in low..top && f.degrees.all { d -> bar.sem(it + d, chord) in low..top } }
                    val goal = if (goals.isEmpty()) bar.degree(last) else goals.minBy { g -> val s = bar.sem(g, chord); leap(last, bar.sem(g + f.degrees[0], chord)) + abs(s - arch) * 0.25 + rng.nextDouble() * 1.6 + (if (summit && s < arch) 0.8 else 0.0) }
                    formulas.add(f.text)
                    val d = IntArray(f.degrees.size) { goal + f.degrees[it] }
                    cost += leap(last, bar.sem(d[0], chord))
                    last = place(tones, bar, i, scale(f.lengths), d)
                }
                'L' -> {
                    // The shout: one tone held or hammered, for everyone to join.
                    val old = placed[slot]
                    if (old != null) { scheme[i] = scheme[old]; last = copy(tones, old, i); continue }
                    val s0 = (bar.degree(low)..bar.degree(top)).filter { bar.chords[0].has(bar.sem(it)) && bar.sem(it) in low..top }.minBy { abs(bar.sem(it) - (if (shout == Int.MIN_VALUE) minOf(middle + 3, top - 1.0) else shout.toDouble())) + rng.nextDouble() * 1.5 }
                    val r = scale(rng.pick(if (slow) SHOUTS_SLOW else SHOUTS)); val s = bar.sem(s0); shout = s
                    cost += leap(last, s) * 0.7; placed[slot] = i
                    last = place(tones, bar, i, r, IntArray(r.count { it > 0 }) { s0 })
                }
                else -> {
                    val m = when (slot[0]) { 'a' -> a; 'b' -> b; else -> c }
                    val old = placed[slot]
                    if (old != null) {
                        val was = scheme[old]; val same = was.centre == bar.centre && was.mode == bar.mode
                        // Word for word. The band follows the singer, unless the new chord fits the old words.
                        if (same || rng.chance(0.75f)) {
                            val mine = tones.filter { it.bar == old }
                            val fits = same && was.chords.size == 1 && fit(bar, m.rhythm, IntArray(mine.size) { mine[it].degree }, 0) < 1.0 && mine.all { bar.sem(it.degree, bar.chord(it.at % u, u)) == it.sem }
                            if (!fits) scheme[i] = was
                            cost += leap(last, mine[0].sem)
                            last = copy(tones, old, i); continue
                        }
                    }
                    val star = slot.endsWith('*') && placed.containsKey(slot.dropLast(1))
                    if (star) {
                        // The same beginning, another end.
                        val from = placed.getValue(slot.dropLast(1)); val mine = tones.filter { it.bar == from }; val head = mine.count { it.at % u < u / 2 }.coerceIn(1, mine.size)
                        scheme[i] = if (scheme[from].centre == bar.centre && scheme[from].chords[0].same(bar.chords[0])) bar else scheme[from]
                        val on = scheme[i]; var x = Double.MAX_VALUE; var d = IntArray(mine.size) { mine[it].degree }
                        for (g in -4..4) for (dir in -1..1) {
                            val y = IntArray(mine.size) { if (it < head) mine[it].degree else mine[head - 1].degree + g + dir * (it - head) }
                            if (y.any { on.sem(it) !in low..top } || (0 until y.size).all { y[it] == mine[it].degree }) continue
                            val z = fit(on, m.rhythm, y, 0) + leap(on.sem(y[head - 1]), on.sem(y[head.coerceAtMost(y.size - 1)])) + rng.nextDouble() * 1.5
                            if (z < x) { x = z; d = y }
                        }
                        cost += leap(last, mine[0].sem); placed[slot] = i
                        last = place(tones, on, i, m.rhythm, d); continue
                    }
                    val moved = slot.length > 1
                    val before = recent[slot[0]]
                    var best = Double.MAX_VALUE; var anchor = bar.degree(last)
                    for (g in bar.degree(low)..bar.degree(top)) {
                        val s = bar.sem(g)
                        if (bar.sem(g + m.contour.min()) < low || bar.sem(g + m.contour.max()) > top) continue
                        var x = fit(bar, m.rhythm, m.contour, g, if (i == 0) 2.5 else if (i % 4 == 0) 1.5 else 1.0) + leap(last, s) + abs(bar.sem(g) + m.centre * 1.7 - arch) * 0.16 + rng.nextDouble() * 0.9
                        if (m.seat != null && bar.centre == 0 && bar.mode == home) x += if (g == m.seat || summit && g == m.seat + 7) -1.0 else if (Math.floorMod(g - m.seat, 7) == 0) 0.5 else 2.0
                        if (before != null) {
                            // Compared by ear, in steps, because the centre may have moved in between.
                            val shift = ((s - before) * 7 / 12.0).roundToInt()
                            x += if (moved) when (abs(shift)) { 0 -> 1.6; 1 -> if (direction == 0 || shift == direction) 0.0 else 0.9; 2 -> 0.5; 3 -> 1.0; else -> 2.6 } else when (abs(shift)) { 0 -> 0.0; 1 -> 1.4; 2 -> 1.8; else -> 3.2 }
                        }
                        if (x < best) { best = x; anchor = g }
                    }
                    cost += best.coerceAtMost(20.0)
                    val s = bar.sem(anchor)
                    if (before != null && moved) { val sh = Integer.signum(s - before); if (sh != 0) direction = sh }
                    recent[slot[0]] = s; placed[slot] = i
                    last = place(tones, bar, i, m.rhythm, IntArray(m.notes) { anchor + m.contour[it] })
                }
            }
        }
        cost += settle(scheme, tones)
        cost += judge(summit, tones, scheme, highest)
        return Attempt(scheme.toList(), tones, cost, formulas, gait, plan)
    }

    /** Notes the ear weighs against the chord, how heavily they stand outside it. A long or leaning note has to belong, or fall a step into place. */
    private fun outside(tones: List<Tone>, bar: Bar, i: Int): Double {
        val mine = tones.filter { it.bar == i }; var x = 0.0
        for ((k, t) in mine.withIndex()) {
            val c = bar.chord(t.at % u, u)
            // The minor third against a major chord grates however short it is.
            if (!c.minor && Math.floorMod(t.sem - c.root, 12) == 3 && t.dur * 4 >= u) x += 1.0
            if (c.has(t.sem)) continue
            val heavy = t.dur * 8 >= u * 3 || t.at % u == 0 && t.dur * 4 >= u
            val n = mine.getOrNull(k + 1)
            // A half step above a chord tone rubs, unless it falls into it.
            val rubs = t.dur * 4 >= u && c.has(t.sem - 1) && !(n != null && n.sem == t.sem - 1)
            x += if (!heavy) 0.12 * t.dur * 8 / u + (if (rubs) 1.0 else 0.0) else if (n != null && abs(n.degree - t.degree) == 1 && bar.chord(n.at % u, u).has(n.sem)) 0.5 else 3.0
        }
        return x
    }

    /** The band listens: where the tune leans on a note the planned chord does not hold, another chord of the mode is played, or two in the bar. */
    private fun settle(scheme: Array<Bar>, tones: List<Tone>): Double {
        var left = 0.0
        val known = HashMap<String, Array<Chord>>()
        for (i in scheme.indices) {
            val bar = scheme[i]; val now = outside(tones, bar, i)
            if (now < 1.0) continue
            val same = "${bar.centre}/${bar.mode}/" + tones.filter { it.bar == i }.joinToString { "${it.sem}:${it.dur}" } + (if (i >= scheme.size - 2) "end$i" else "")
            val chords = known.getOrPut(same) {
                val all = CHORDS.getValue(bar.mode).map { Chord((it.root + bar.centre) % 12, it.minor, it.seventh) }
                var best = now; var pick = bar.chords
                fun weigh(c: Array<Chord>, price: Double) {
                    val x = outside(tones, Bar(bar.centre, bar.mode, c), i) + price + (if (c.any { it.same(bar.chords[0]) }) -0.3 else 0.0) + (if (i > 0 && c[0].same(scheme[i - 1].chords.last())) 0.15 else 0.0)
                    if (x < best - 0.2) { best = x; pick = c }
                }
                for (c in all) if (i < scheme.size - 2 || c.root != bar.centre) weigh(arrayOf(c), if (i == 0 && c.root != bar.centre) 1.0 else 0.4)
                if (meter.groups.size != 3 && u % 2 == 0) for (c in all) for (d in all) if (!c.same(d) && (i != scheme.size - 1 || d.root == bar.centre) && (i != scheme.size - 2 || d.root != bar.centre)) weigh(arrayOf(c, d), 0.9)
                pick
            }
            scheme[i] = Bar(bar.centre, bar.mode, chords)
            left += outside(tones, scheme[i], i)
        }
        return left * 1.2
    }

    /** What a singer would object to in the whole strain. */
    private fun judge(summit: Boolean, tones: List<Tone>, scheme: Array<Bar>, highest: Int?): Double {
        var x = 0.0
        val lo = tones.minOf { it.sem }; val hi = tones.maxOf { it.sem }; val bars = scheme.size
        if (hi - lo < 7) x += (7 - hi + lo) * 0.9
        if (hi - lo > 15) x += (hi - lo - 15) * 1.0
        // The highest tone of the tune comes late in the tune, and is held.
        if (summit) { if (tones.none { it.sem == hi && it.dur * 8 >= u * 3 }) x += 2.5; if (highest != null && hi <= highest) x += 1.5 + (highest - hi) * 0.6 } else if (hi > 12) x += (hi - 12) * 0.9
        var same = 0; var big = 0; var turns = 0; var moves = 0; var way = 0
        for (i in 1 until tones.size) {
            val d = tones[i].sem - tones[i - 1].sem
            same = if (d == 0) same + 1 else 0
            if (same > 5) x += 0.6
            if (abs(d) > 4) big++
            if (d != 0) { moves++; val s = Integer.signum(d); if (way != 0 && s != way) turns++; way = s }
            if (i > 1) {
                val p = tones[i - 1].sem - tones[i - 2].sem
                // A leap is balanced by a step back.
                if (abs(p) >= 5 && (Integer.signum(d) == Integer.signum(p) || abs(d) > 4)) x += 1.0
                // Two leaps the same way outline a chord or nothing.
                if (p != 0 && d != 0 && Integer.signum(d) == Integer.signum(p) && abs(p) > 2 && abs(d) > 2 && abs(p + d) > 9) x += 1.2
            }
            if (abs(d) == 6 || abs(d) == 10 || abs(d) == 11 || abs(d) > 12) x += 2.5
        }
        // A line that turns at every other note is a sewing machine.
        x += maxOf(0.0, turns / maxOf(1.0, moves.toDouble()) - 0.42) * 14
        x += maxOf(0.0, big - tones.size * 0.16) * 0.7
        // Something has to happen in time as well: a held tone before the end, and not one rhythm all the way.
        if (tones.none { it.bar < bars - 2 && it.dur * 2 >= u }) x += 2.5
        val kinds = (0 until bars).groupingBy { b -> tones.filter { it.bar == b }.joinToString(",") { "${it.at % u}" } }.eachCount()
        x += maxOf(0.0, kinds.values.max() / bars.toDouble() - 0.5) * 8
        // The same bar four times in eight is a needle stuck in its groove, except where the dance is short of breath itself.
        val words = (0 until bars).groupingBy { b -> tones.filter { it.bar == b }.joinToString(",") { "${it.at % u}:${it.sem}" } }.eachCount()
        val often = if (dance && barSec < 1.0) 4 else 3
        x += maxOf(0, words.values.max() - often * bars / 8) * 5.0
        // The colour tones that name the mode have to be sung, on a note one can hear.
        val f = scheme.count { it.centre == 0 && it.mode == home } > scheme.size / 2
        fun meets(a: Int, b: Int) = (1 until tones.size).any { val p = Math.floorMod(tones[it].sem, 12); val q = Math.floorMod(tones[it - 1].sem, 12); p == a && q == b || p == b && q == a }
        if (f && home == Shteyger.FREYGISH && !meets(1, 4)) x += 2.5
        if (f && home == Shteyger.MI_SHEBERACH) { if (!meets(3, 6)) x += 2.5; if (!meets(6, 7)) x += 1.0 }
        return x
    }

    private fun place(out: ArrayList<Tone>, bar: Bar, i: Int, r: IntArray, degrees: IntArray): Int {
        var x = 0; var k = 0
        for (v in r) {
            if (v > 0 && k < degrees.size) { val d = degrees[k++]; out.add(Tone(i * u + x, v, d, bar.sem(d, bar.chord(x, u)), i)) }
            x += abs(v)
        }
        return out.last().sem
    }

    private fun copy(out: ArrayList<Tone>, from: Int, to: Int): Int {
        for (t in out.filter { it.bar == from }) out.add(Tone(t.at + (to - from) * u, t.dur, t.degree, t.sem, to))
        return out.last().sem
    }

    /** How a figure sits on its chord. Strong and long notes should belong; a sigh that resolves down a step is welcome in slow song. */
    private fun fit(bar: Bar, r: IntArray, contour: IntArray, anchor: Int, opens: Double = 1.0): Double {
        var x = 0; var k = 0; var cost = 0.0
        for (v in r) {
            if (v > 0 && k < contour.size) {
                val g = anchor + contour[k]; val ch = bar.chord(x, u); val s = bar.sem(g, ch)
                if (!ch.has(s)) {
                    var w = if (x == 0) 2.0 else if (meter.strong[x]) 1.2 else if (v >= 3) 0.9 else 0.12
                    if (k == 0) w = maxOf(w, 1.0) * opens
                    if (v * 2 >= u) w += 0.8
                    val next = if (k + 1 < contour.size) contour[k + 1] - contour[k] else 0
                    if (next == -1) w *= if (slow) 0.35 else 0.6 else if (next == 1) w *= 0.75
                    cost += w
                }
                if (k > 0) { val p = bar.sem(anchor + contour[k - 1], ch); val d = abs(s - p); if (d == 6 || d >= 10) cost += 1.6 else if (d == 3 && abs(contour[k] - contour[k - 1]) == 1 && home != Shteyger.FREYGISH && home != Shteyger.MI_SHEBERACH) cost += 0.5 }
                k++
            }
            x += abs(v)
        }
        return cost
    }

    private fun leap(from: Int, to: Int): Double = when (abs(to - from)) { 0 -> 0.2; 1, 2 -> 0.0; 3, 4 -> 0.3; 5 -> 0.5; 7 -> 0.7; 6 -> 3.0; 8, 9 -> 1.4; 12 -> 1.6; else -> 4.5 }

    /** Patterns are written in eighths of a bar, or sixths. */
    private fun scale(r: IntArray): IntArray {
        val sum = r.sumOf { abs(it) }
        if (sum == u) return r
        val out = IntArray(r.size); var x = 0; var done = 0
        for (i in r.indices) { x += abs(r[i]); val left = r.size - 1 - i; val e = if (left == 0) u else (x * u / sum.toDouble()).roundToInt().coerceIn(minOf(done + 1, u - left), u - left); out[i] = (e - done) * Integer.signum(r[i]); done = e }
        return out
    }

    /** First ending and upbeat, both cut from the strain itself. */
    private fun finish(letter: Char, t: Attempt, pickup: Int, used: HashSet<String>, rng: Rng): Strain {
        val scheme = t.scheme; val n = scheme.size; val tones = t.tones
        val lead = tones.filter { it.at / u == n - 2 }
        // Repeats get a question at the end the first time round.
        var open: List<Tone>? = null; var openBar: Bar? = null
        if (rng.chance(0.78f)) {
            val b = Schemes.parse(openChord(rng), this.home)[0]; val from = lead.last().sem
            val f = Cadences.halves(meter).minBy { x -> (if (x.text in used) 4.0 else 0.0) + maxOf(0.0, x.degrees.size - 3.0) + rng.nextDouble() * 3 }
            val goals = (b.degree(compass.low)..b.degree(compass.high)).filter { g -> val s = b.sem(g); b.chords[0].has(s) && Math.floorMod(s, 12) != 0 && abs(b.sem(g + f.degrees[0]) - from) <= 5 && f.degrees.all { b.sem(g + it) in compass.low..compass.high } }
            if (goals.isNotEmpty()) {
                val g = goals.minBy { abs(b.sem(it) - from) + rng.nextDouble() * 4 }
                val list = ArrayList<Tone>(); place(list, b, n - 1, scale(f.lengths), IntArray(f.degrees.size) { g + f.degrees[it] })
                open = list; openBar = b; used.add(f.text)
            }
        }
        val start = tones.first()
        val up = ArrayList<Tone>()
        if (pickup > 0 && start.at == 0) {
            val b = scheme[0]; val d = start.degree
            val style = rng.nextInt(4)
            // From below by step, from the fifth, from above, or knocking on the same tone.
            val k = if (pickup == 4) 2 else pickup.coerceAtMost(3)
            for (j in 0 until k) {
                val left = k - j
                val e = when (style) { 0 -> d - left; 1 -> if (k == 1) d - 3 else d - left; 2 -> if (k > 1) d + left else d; else -> d }
                val unit = if (pickup == 4) 2 else 1
                up.add(Tone(-left * unit, unit, e, b.sem(e), 0))
            }
            if (up.any { it.sem < compass.low - 1 || it.sem > compass.high }) up.clear()
        }
        return Strain(letter, scheme, tones, open, openBar, up, t.plan, t.cost)
    }

    private fun openChord(rng: Rng?): String {
        val all = when (home) {
            Shteyger.FREYGISH -> listOf("b7m", "4m", "b7m")
            Shteyger.MAGEN_AVOT, Shteyger.DORIAN -> listOf("b7", "4m", "5m")
            Shteyger.MI_SHEBERACH -> listOf("5m", "2")
            Shteyger.PHRYGIAN -> listOf("b2")
            else -> listOf("5")
        }
        return rng?.pick(all) ?: all[0]
    }

    private companion object {
        const val TRIES = 40
        const val KINDS = 13
        fun r(s: String): List<IntArray> = s.split(',').map { p -> p.trim().split(' ').map { it.toInt() }.toIntArray() }
        val CELLS = mapOf(2 to r("2, 1 1"), 3 to r("3, 2 1, 1 1 1, 1 2"), 4 to r("4, 2 2, 3 1, 2 1 1, 1 1 2, 1 1 1 1"))
        /** In degrees of the mode, 0 the tonic. */
        val SAYINGS = mapOf(
            // Up from the flat seventh into the major third; round the fourth; the fall from the fifth over the wide step.
            Shteyger.FREYGISH to r("0 2 3, 2 1 0, -1 0 2, 4 3 2, 2 3 2 1, 0 2 3 4, 2 1 0 -1, -1 0 1 2, 4 5 4 3, 3 3 2 1, 2 3 4 3 2, 0 1 2 3 4, 2 1 2 1 0, 4 3 2 1 2, -1 0 2 1 0, 4 4 5 4 3, 2 2 3 2 1 0, 4 5 4 3 2 3, 0 1 2 1 0 -1, -1 0 1 2 3 2, 2 3 2 1 2 0, 4 3 2 3 4 3 2, 0 0 2 2 3 2 1, 2 1 0 1 2 3 4, 4 5 4 3 2 3 2 1, 0 1 2 3 4 3 2 1"),
            // The raised fourth leans on the fifth and sighs to the minor third.
            Shteyger.MI_SHEBERACH to r("4 3 4, 4 3 2, 0 2 4, 2 3 4, 4 3 2 3, 2 3 4 3, 0 2 3 4, 4 5 4 3, 3 2 1 0, 7 6 5 4, 4 3 4 3 2, 0 2 3 4 4, 4 5 4 3 4, 4 3 2 1 0, 2 3 4 5 4, 4 4 3 2 3 4, 4 5 4 3 2 3, 0 2 3 4 3 2, 7 6 5 4 3 4, 4 3 4 5 4 3 2, 7 6 5 4 5 4 3, 4 3 2 3 4 3 2 1, 7 6 5 4 5 4 3 4"),
            // Major that knows its flat seventh.
            Shteyger.MALACH to r("0 2 4, 4 5 4, 7 6 5, 4 5 6 5, 7 6 5 4, 0 2 4 4, 4 4 5 4, 0 2 4 6 5, 4 5 6 5 4, 7 6 5 4 5, 4 3 2 1 2, 4 4 5 6 5 4, 0 2 4 5 6 5, 7 6 5 4 3 2, 4 5 6 5 4 3 2, 7 7 6 5 6 5 4 4, 4 5 6 5 4 3 4 2"),
            Shteyger.MINOR to r("4 4 5 4, 0 2 4 4, 4 7 6 5 4, 0 0 1 2 1, 4 4 3 2 1 2, 0 4 4 3 2 1"),
            Shteyger.HARMONIC to r("0 -1 0 1 2, 4 5 4 3, 0 -1 0 2, 4 3 2 1 0 -1, 0 2 4 5 4 3, 2 1 0 -1 0"),
            Shteyger.MAGEN_AVOT to r("3 2 1 0, 0 2 3 4 3, 4 3 2 3, 3 4 3 2 1 2, 0 0 2 3 3, 6 5 4 3 4"),
            Shteyger.MAJOR to r("-3 0 1 2, 0 2 4 4, 4 5 4 2, 2 3 4 4 5 4, 4 7 6 5 4, 2 2 1 0 1 2"),
        )
        /** Whole bars, by what they do. */
        val BARS = mapOf(
            8 to mapOf(
                Feel.RUN to r("2 2 2 2, 2 2 1 1 2, 1 1 1 1 2 2, 2 2 1 1 1 1, 1 1 1 1 1 1 2, 1 1 2 1 1 2, 2 1 1 1 1 2, 1 1 1 1 1 1 1 1, 2 1 1 2 1 1, 2 1 1 2 2, 1 1 2 2 2"),
                Feel.DOT to r("3 1 3 1, 3 1 2 2, 2 2 3 1, 3 1 1 1 2, 3 1 4, 3 1 1 1 1 1, 1 1 2 3 1"),
                Feel.LONG to r("6 2, 6 1 1, 4 2 2, 4 4, 4 3 1, 4 1 1 1 1, 4 2 1 1, 2 6, 5 1 1 1"),
                Feel.PUSH to r("3 3 2, 1 2 1 4, 1 2 1 2 2, 3 1 2 2, 2 1 2 1 2, 1 2 1 1 1 2, 3 3 1 1"),
                Feel.AIR to r("-2 2 2 2, -1 1 1 1 2 2, -2 1 1 2 2, -2 2 4, -2 2 1 1 2, -1 1 1 1 1 1 2, -2 1 1 4"),
                Feel.LAND to r("4 -4, 6 -2, 2 2 4, 1 1 6, 4 4, 3 1 4, 2 6, 1 1 2 4, 2 1 1 4, 1 1 1 1 4, 8, 2 4 -2"),
            ),
            6 to mapOf(
                Feel.RUN to r("2 1 1 2, 1 1 2 2, 2 2 1 1, 2 2 2, 1 1 1 1 2, 2 1 1 1 1, 1 1 1 1 1 1"),
                Feel.DOT to r("3 1 2, 3 1 1 1, 2 3 1"),
                Feel.LONG to r("4 2, 4 1 1, 5 1, 6, 2 4"),
                Feel.PUSH to r("3 1 2, 1 2 1 2, 2 3 1"),
                Feel.AIR to r("-2 2 2, -1 1 2 2, -2 2 1 1, -2 1 1 2"),
                Feel.LAND to r("6, 4 -2, 2 4, 1 1 4, 5 -1, 2 2 -2"),
            ),
            7 to mapOf(
                Feel.RUN to r("2 1 2 2, 1 1 1 2 2, 3 2 1 1, 2 1 2 1 1, 1 1 1 1 1 2, 2 1 1 1 2, 1 1 1 1 1 1 1"),
                Feel.DOT to r("3 2 2, 2 1 2 2, 1 2 2 2"),
                Feel.LONG to r("3 4, 5 2, 3 2 2, 5 1 1"),
                Feel.PUSH to r("1 2 2 2, 1 2 1 1 2"),
                Feel.AIR to r("-1 1 1 2 2, -1 2 2 2, -3 2 2"),
                Feel.LAND to r("3 2 -2, 3 4, 2 1 4, 1 1 1 4, 7"),
            ),
        )
        val THREES = mapOf(
            Feel.RUN to r("1 1 1 2 1, 2 1 1 1 1, 2 1 2 1, 1 1 1 1 1 1, 2 1 3"),
            Feel.DOT to r("3 2 1, 2 1 2 1, 1 2 3"),
            Feel.LONG to r("3 3, 5 1, 3 1 1 1, 6"),
            Feel.PUSH to r("1 2 1 2, 2 1 1 2"),
            Feel.AIR to r("-1 1 1 2 1, -1 1 1 3, -3 1 1 1"),
            Feel.LAND to r("3 -3, 6, 2 1 3, 1 1 1 3, 3 3, 5 -1"),
        )
        val SHOUTS = r("8, 4 4, 6 2, 4 2 2, 6 -2, 3 1 4"); val SHOUTS_SLOW = r("8, 6 2, 6 -2")
        val CLOSE = mapOf(
            Shteyger.MINOR to "5.1m", Shteyger.HARMONIC to "5.1m", Shteyger.MAGEN_AVOT to "b7.1m", Shteyger.DORIAN to "b7.1m", Shteyger.PHRYGIAN to "b2.1m",
            Shteyger.FREYGISH to "b7m.1", Shteyger.MI_SHEBERACH to "5m.1m", Shteyger.MAJOR to "5.1", Shteyger.MALACH to "5.1",
        )
        /** The chords a band knows in each mode, by root in semitones over the centre. */
        val CHORDS: Map<Shteyger, List<Chord>> = run {
            // A star adds the seventh.
            fun c(s: String) = s.split(' ').map { Chord(it.trimEnd('m', '*').toInt(), 'm' in it, '*' in it) }
            mapOf(
                Shteyger.MINOR to c("0m 5m 7 7* 3 10 8"), Shteyger.HARMONIC to c("0m 5m 7 7* 3 10 8"), Shteyger.MAGEN_AVOT to c("0m 5m 7m 10 3 8"), Shteyger.DORIAN to c("0m 5 7m 10 3"),
                Shteyger.PHRYGIAN to c("0m 1 10m 5m 3 8"), Shteyger.FREYGISH to c("0 5m 10m 1 10m* 8"), Shteyger.MI_SHEBERACH to c("0m 2 7m 10 3 2*"), Shteyger.MAJOR to c("0 5 7 7* 9m 2m 4m"), Shteyger.MALACH to c("0 0* 5 7 10 2m 7m 9m"),
            )
        }
        /** Question and answer that begin alike come first; wandering plans are rare. */
        val PLANS8 = listOf(
            4f to "a b a c a b K F", 5f to "a b a H a b K F", 3f to "a b a* H a b K F", 2f to "a a b H a a K F", 1.5f to "a b a b a b K F", 1.5f to "a a b c a a K F", 0.6f to "a b c H a b K F",
            2f to "a b a b' c c K F", 2f to "a b a H c c K F", 2f to "a a' b H a a' K F", 2f to "a b a b' a b K F", 2f to "a a* a H a a* K F", 1.5f to "a b a c b b K F", 1f to "a b a' b' a b K F", 1f to "a a a c a a K F",
        )
        val PLANS_TOP = listOf(
            2f to "L L a b L L K F", 3f to "L a L a c c K F", 3f to "L a L H a a K F", 2f to "a b a H a b K F", 1.5f to "a a' a' H a b K F", 2f to "L L b H a b K F", 2f to "L a L a' L a K F", 2f to "a a* a H c c' K F", 1.5f to "a b L H a b K F", 1.5f to "L a L* H c c K F".replace("L*", "L'"),
        )
        val PLANS4 = listOf(2f to "a a* K F", 3f to "a b K F", 2f to "a a K F", 1f to "a c K F", 1f to "L a K F")
        val PLANS16 = listOf(3f to "a b a c a b c H a b a c a b K F", 2f to "a a b c a a b H a a b c a a K F", 2f to "a b a b' c c b H a b a b' c c K F", 2f to "a a' b H c c b H a a' b H c c K F", 2f to "L a L a c c b H L a L a c c K F")
    }
}
