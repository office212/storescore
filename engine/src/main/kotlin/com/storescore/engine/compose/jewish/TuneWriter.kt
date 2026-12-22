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

/**
 * Writes tunes the way they are made by ear: a short motif that is stated, answered, moved up or down a step and cut in half on the
 * way to a cadence. A strain is tried many times over the same motifs and the most singable attempt is kept.
 */
internal class TuneWriter(private val genre: Genre, private val meter: Meter, private val home: Shteyger, private val density: Double, private val barSec: Double, private val compass: Compass, private val pop: Boolean, private val seed: Long) {
    /** Rhythm in units, negative for a rest; [contour] holds one scale step per sounding note, counted from the first. */
    private class Motif(val rhythm: IntArray, val contour: IntArray) {
        val notes get() = contour.size
        val centre = (contour.max() + contour.min()) / 2.0
    }

    private val perBar = (genre.rate * (0.72 + 0.56 * density) * barSec).coerceIn(2.0, meter.units * 0.95)

    fun write(letters: String, bars: Int): Tune {
        val rng = Rng(Rng.derive(seed, "tune"))
        val a = motif(rng, perBar, null)
        val b = motif(rng, perBar * 0.9, a)
        val fastPickup = genre.mood == Mood.DANCE
        val pickup = if (rng.chance(if (genre.mood == Mood.FREE) 0f else 0.62f)) (if (meter.groups[0] == 3) intArrayOf(1, 1, 3) else if (fastPickup) intArrayOf(2, 2, 1, 4) else intArrayOf(1, 2, 2, 1))[rng.nextInt(3)] else 0
        val out = LinkedHashMap<Char, Strain>()
        // Strains rhyme: the walk home of the first is remembered by the others.
        var close: IntArray? = null; var closeRhythm: IntArray? = null
        for (l in letters.toSortedSet()) {
            val r = Rng(Rng.derive(seed, l.code.toLong()))
            val (x, y) = when (l) {
                'A' -> a to b
                'B' -> (if (r.chance(0.5f)) reshape(r, b, a) else motif(r, perBar * 1.05, a)) to (if (r.chance(0.5f)) reshape(r, a, b) else b)
                else -> motif(r, perBar * (if (r.chance(0.5f)) 0.65 else 1.15), b) to reshape(r, a, a)
            }
            // Harmony and plan are this seed's own choice. Left to the search, the plainest pair would win every time.
            val schemes = Schemes.choices(home, l, bars, pop); val plans = plansFor(l, bars)
            val scheme = r.pick(schemes); val other = r.pick(schemes); val plan = r.pick(plans); val second = r.pick(plans)
            var best: Attempt? = null
            for (k in 0 until TRIES) {
                val t = attempt(l, if (k % 3 == 2) other else scheme, if (k % 4 == 3) second else plan, x, y, Rng(Rng.derive(seed, l.code.toLong(), 7, k.toLong())), if (l != 'A' && k % 3 != 0) close else null, closeRhythm, out['A'])
                if (best == null || t.cost < best.cost) best = t
            }
            val t = best!!
            if (l == 'A') { close = t.close; closeRhythm = t.closeRhythm }
            out[l] = finish(l, t, pickup, Rng(Rng.derive(seed, l.code.toLong(), 9)))
        }
        return Tune(genre, meter, home, out, pickup)
    }

    // ---- motifs ----

    private fun motif(rng: Rng, want: Double, like: Motif?): Motif {
        repeat(40) {
            val r = rhythm(rng, want, like)
            val m = Motif(r, contour(rng, r))
            val span = m.contour.max() - m.contour.min()
            // Something to remember: not a bare scale in even notes, not a flat line.
            val even = r.all { it == r[0] }; val steps = (1 until m.notes).map { m.contour[it] - m.contour[it - 1] }
            val scale = steps.size > 2 && steps.all { it == steps[0] }
            if (span in 1..5 && !(even && scale && like == null) && !(steps.isNotEmpty() && steps.all { it == 0 })) return m
        }
        return Motif(rhythm(rng, want, like), intArrayOf(0)).let { m -> val n = m.rhythm.count { it > 0 }; Motif(m.rhythm, IntArray(n) { if (it % 2 == 0) 0 else 1 }) }
    }

    /** The rhythm of one motif with a new line, or the same line upside down: related, not repeated. */
    private fun reshape(rng: Rng, m: Motif, other: Motif): Motif {
        val r = if (meter.groups.size == 2 && meter.groups[0] == meter.groups[1] && rng.chance(0.4f)) swap(m.rhythm) ?: m.rhythm else m.rhythm
        val n = r.count { it > 0 }
        if (rng.chance(0.45f) && n == m.notes) return Motif(r, IntArray(n) { -m.contour[it] })
        repeat(20) { val c = contour(rng, r); if (!c.contentEquals(other.contour) && c.max() - c.min() in 1..5) return Motif(r, c) }
        return Motif(r, IntArray(n) { -m.contour[it % m.notes] })
    }

    /** Second half first. */
    private fun swap(r: IntArray): IntArray? {
        var x = 0
        for (i in r.indices) { x += abs(r[i]); if (x == meter.groups[0]) return r.copyOfRange(i + 1, r.size) + r.copyOfRange(0, i + 1); if (x > meter.groups[0]) return null }
        return null
    }

    private val syncopated = genre == Genre.BULGAR || genre == Genre.TERKISH || genre == Genre.SIMCHA || genre == Genre.FREYLEKHS || genre == Genre.STEP || genre == Genre.POP
    /** A note that leans over the beat after a short one. */
    private fun limps(r: IntArray): Boolean { var x = 0; for (u in r) { if (x % 2 == 1 && abs(u) >= 2) return true; x += abs(u) }; return false }

    private fun rhythm(rng: Rng, want: Double, like: Motif?): IntArray {
        val g = meter.groups
        val slow = genre.mood == Mood.SLOW
        // Syncopation belongs to the klezmer and the wedding band, a silent downbeat to the dance floor.
        val whole = WHOLE[meter.units]?.filter { (syncopated || meter.units != 8 || !limps(it)) && (!slow || it[0] > 0) }
        val useWhole = whole != null && (meter.units != 8 || rng.chance(if (genre == Genre.BULGAR) 0.75f else if (genre == Genre.TERKISH) 0.6f else 0.22f))
        fun pick(all: List<IntArray>, n: Double): IntArray {
            val w = FloatArray(all.size) { i ->
                val c = all[i].count { it > 0 }
                var x = 1.0 / (0.25 + (c - n) * (c - n))
                if (all[i][0] < 0) x *= 0.16
                x.toFloat()
            }
            return all[rng.weighted(w)]
        }
        if (useWhole) {
            val all = if (genre == Genre.ZHOK) whole!!.filter { it.contentEquals(intArrayOf(4, 2)) || it[0] >= 3 || it.last() == 2 && it.size > 3 } else if (genre == Genre.TERKISH) whole!!.filter { it[0] == 3 || it[0] == 1 } else whole!!
            return pick(all, want)
        }
        val out = ArrayList<Int>()
        var first: IntArray? = null
        for ((i, len) in g.withIndex()) {
            val cells = CELLS.getValue(if (len == 6) 3 else len).filter { (syncopated || !limps(it)) && (!slow || it[0] > 0) }
            val n = want * len / meter.units
            val same = first != null && g[i] == g[0] && rng.chance(0.34f)
            val c = if (same) first!! else if (len == 6) pick(cells, n / 2).let { a -> a + pick(cells, n / 2) } else pick(if (i > 0) cells.filter { it[0] > 0 } else cells, n)
            if (first == null) first = c
            out.addAll(c.toList())
        }
        return out.toIntArray()
    }

    private fun contour(rng: Rng, r: IntArray): IntArray {
        val n = r.count { it > 0 }
        if (n == 1) return intArrayOf(0)
        val halves = if (n <= 4) listOf(n) else if (n <= 8) listOf((n + 1) / 2, n / 2) else List(n / 4) { 4 } + (if (n % 4 > 0) listOf(n % 4) else emptyList())
        val out = ArrayList<Int>()
        for (h in halves) {
            val c = if (h == 1) intArrayOf(0) else rng.pick(SHAPES[h])
            val start = if (out.isEmpty()) 0 else out.last() + intArrayOf(-1, 1, -1, 1, 0, 2, -2)[rng.nextInt(7)]
            for (x in c) out.add(start + x)
        }
        return out.toIntArray()
    }

    // ---- strains ----

    private class Attempt(val scheme: List<Bar>, val tones: ArrayList<Tone>, val cost: Double, val close: IntArray, val closeRhythm: IntArray, val plan: String)

    private fun plansFor(letter: Char, bars: Int) = if (bars == 4) PLANS4 else if (letter == 'C') (if (genre.mood == Mood.SLOW) PLANS8C.filter { !it.startsWith("L L") } else PLANS8C) else PLANS8

    private fun attempt(letter: Char, harmony: String, plan: String, a: Motif, b: Motif, rng: Rng, close: IntArray?, closeRhythm: IntArray?, first: Strain?): Attempt {
        val scheme = Schemes.parse(harmony, home)
        val slots = plan.split(' ')
        val c = fragment(rng, a, b)
        val d = fragment(rng, b, a)
        // Each strain sits higher than the one before; the third is the summit.
        val top = compass.high; val low = compass.low
        val middle = when (letter) { 'A' -> 4.0; 'B' -> 7.5; else -> 10.0 }.coerceAtMost(top - 4.0)
        val tones = ArrayList<Tone>()
        var cost = 0.0
        var last = when (letter) { 'A' -> if (rng.chance(0.5f)) 0 else 7; 'B' -> 7; else -> 12.coerceAtMost(top - 1) }
        val first1 = HashMap<Char, Int>(); val recent = HashMap<Char, Int>(); var direction = 0
        var closeUsed = close ?: intArrayOf(); var rhythmUsed = closeRhythm ?: intArrayOf()
        for ((i, slot) in slots.withIndex()) {
            val bar = scheme[i]; val t0 = i * meter.units
            val arch = middle + 3.0 * kotlin.math.sin(Math.PI * (i + 0.5) / slots.size) - 1.2
            when (slot[0]) {
                'F' -> {
                    val octave = if (letter == 'C' && last >= 10 && top >= 12 && rng.chance(0.5f)) 7 else if (last >= 9 && last > 7 + 4 && top >= 12) 7 else 0
                    val s = bar.sem(octave)
                    cost += leap(last, s) * 1.5
                    val r = rng.pick(if (genre.mood == Mood.DANCE || genre == Genre.MARCH) FINALS_DANCE else FINALS)
                    var x = 0
                    for (u in scale(r)) { if (u > 0) tones.add(Tone(t0 + x, u, octave, s, i)); x += abs(u) }
                    last = s
                }
                'K' -> {
                    val r = if (closeRhythm != null && close != null && rng.chance(0.75f)) closeRhythm else cadenceRhythm(rng, if (rng.chance(0.5f)) a else b)
                    val n = r.count { it > 0 }
                    val options = if (close != null && close.size == n) listOf(close) else Schemes.closes(bar.mode, n).let { l -> List(3) { rng.pick(l) } }
                    val octaves = if (letter == 'C' && last >= 11 && top >= 16) intArrayOf(0, 7) else intArrayOf(0)
                    var best = Double.MAX_VALUE; var pick = options[0]; var shift = 0
                    for (o in options) for (oct in octaves) {
                        val s = bar.sem(o[0] + oct, bar.chords[0])
                        if (s > top) continue
                        val x = leap(last, s) + fit(bar, r, IntArray(n) { o[it] + oct }, 0) * 0.6 + rng.nextDouble() * 0.7
                        if (x < best) { best = x; pick = o; shift = oct }
                    }
                    cost += best.coerceAtMost(20.0); closeUsed = pick; rhythmUsed = r
                    last = place(tones, bar, i, r, IntArray(n) { pick[it] + shift })
                }
                'H' -> {
                    // A question: run to an open tone and wait there.
                    val goalChord = bar.chords.last()
                    val goals = (bar.degree(low)..bar.degree(top)).filter { val s = bar.sem(it, goalChord); goalChord.has(s) && Math.floorMod(s, 12) != 0 && abs(s - last) in 0..9 && s in low..top }
                    val goal = if (goals.isEmpty()) bar.degree(last) else goals.minBy { abs(bar.sem(it) - last) * 0.25 + abs(bar.sem(it) - arch) * 0.25 + rng.nextDouble() * 1.6 + (if (abs(bar.sem(it) - last) == 0) 0.8 else 0.0) }
                    val r = questionRhythm(rng, a)
                    val n = r.count { it > 0 }
                    last = place(tones, bar, i, r, path(rng, bar.degree(last), goal, n))
                }
                'L' -> {
                    // The shout: one tone held or hammered, for everyone to join.
                    val s0 = (bar.degree(low)..bar.degree(top)).filter { bar.chords[0].has(bar.sem(it)) && bar.sem(it) in low..top }.minBy { abs(bar.sem(it) - (if (first1.containsKey('L')) last.toDouble() else minOf(middle + 2, top - 1.0))) + rng.nextDouble() * 1.5 }
                    first1.putIfAbsent('L', s0)
                    val r = if (slot.length == 1) (if (genre.mood == Mood.SLOW) scale(intArrayOf(8)) else scale(rng.pick(SHOUTS))) else scale(intArrayOf(4, 4))
                    val s = bar.sem(s0); cost += leap(last, s)
                    last = place(tones, bar, i, r, IntArray(r.count { it > 0 }) { s0 })
                }
                else -> {
                    val m = when (slot[0]) { 'a' -> a; 'b' -> b; 'c' -> c; else -> d }
                    val moved = slot.length > 1
                    val before = recent[slot[0]]
                    var best = Double.MAX_VALUE; var anchor = 0
                    for (g in bar.degree(low)..bar.degree(top)) {
                        val s = bar.sem(g)
                        if (bar.sem(g + m.contour.min()) < low || bar.sem(g + m.contour.max()) > top) continue
                        var x = fit(bar, m.rhythm, m.contour, g, if (i == 0) 2.5 else if (i % 4 == 0) 1.5 else 1.0) + leap(last, s) + abs(bar.sem(g) + m.centre * 1.7 - arch) * 0.16 + rng.nextDouble() * 0.9
                        if (before != null) {
                            // Compared by ear, in steps, because the centre may have moved in between.
                            val shift = ((s - before) * 7 / 12.0).roundToInt()
                            x += if (moved) when (abs(shift)) { 0 -> 1.6; 1 -> if (direction == 0 || shift == direction) 0.0 else 0.9; 2 -> 0.5; 3 -> 1.2; else -> 2.6 } else when (abs(shift)) { 0 -> 0.0; 1 -> 1.4; 2 -> 1.8; else -> 3.2 }
                        }
                        if (x < best) { best = x; anchor = g }
                    }
                    cost += best.coerceAtMost(30.0)
                    val s = bar.sem(anchor)
                    if (before != null && moved) { val sh = Integer.signum(s - before); if (sh != 0) direction = sh }
                    recent[slot[0]] = s
                    last = place(tones, bar, i, m.rhythm, IntArray(m.notes) { anchor + m.contour[it] })
                }
            }
        }
        cost += judge(letter, tones, scheme, first)
        return Attempt(scheme, tones, cost, closeUsed, rhythmUsed, plan)
    }

    /** What a singer would object to in the whole strain. */
    private fun judge(letter: Char, tones: List<Tone>, scheme: List<Bar>, first: Strain?): Double {
        var x = 0.0
        val lo = tones.minOf { it.sem }; val hi = tones.maxOf { it.sem }
        if (hi - lo < 7) x += (7 - hi + lo) * 0.9
        if (hi - lo > 15) x += (hi - lo - 15) * 1.0
        // One summit, not a plateau.
        val peaks = tones.filter { it.sem == hi }.map { it.bar }.distinct().size
        x += maxOf(0, peaks - 2) * 0.8
        var same = 0; var big = 0
        for (i in 1 until tones.size) {
            val d = tones[i].sem - tones[i - 1].sem
            same = if (d == 0) same + 1 else 0
            if (same > 3) x += 0.6
            if (abs(d) > 4) big++
            if (i > 1) {
                val p = tones[i - 1].sem - tones[i - 2].sem
                // A leap is balanced by a step back.
                if (abs(p) >= 7 && (Integer.signum(d) == Integer.signum(p) || abs(d) > 4)) x += 1.4
                // Two leaps the same way outline a chord or nothing.
                if (p != 0 && d != 0 && Integer.signum(d) == Integer.signum(p) && abs(p) > 2 && abs(d) > 2 && abs(p + d) > 9) x += 1.2
            }
            if (abs(d) == 6 || abs(d) == 10 || abs(d) == 11 || abs(d) > 12) x += 2.5
        }
        x += maxOf(0.0, big - tones.size * 0.22) * 0.7
        // The colour tones that name the mode have to be sung, on a note one can hear.
        val f = scheme.count { it.centre == 0 && it.mode == home } > scheme.size / 2
        if (f && home == Shteyger.FREYGISH && (1 until tones.size).none { setOf(Math.floorMod(tones[it].sem, 12), Math.floorMod(tones[it - 1].sem, 12)) == setOf(1, 4) }) x += 2.0
        if (f && home == Shteyger.MI_SHEBERACH && (1 until tones.size).none { setOf(Math.floorMod(tones[it].sem, 12), Math.floorMod(tones[it - 1].sem, 12)) == setOf(3, 6) }) x += 2.0
        if (letter != 'A' && first != null) { val rise = tones.map { it.sem }.average() - first.tones.map { it.sem }.average(); if (rise < 2) x += (2 - rise) * 0.8 }
        return x
    }

    private fun place(out: ArrayList<Tone>, bar: Bar, i: Int, r: IntArray, degrees: IntArray): Int {
        var x = 0; var k = 0
        for (u in r) {
            if (u > 0) { val d = degrees[k++]; out.add(Tone(i * meter.units + x, u, d, bar.sem(d, bar.chord(x, meter.units)), i)) }
            x += abs(u)
        }
        return out.last().sem
    }

    /** How a figure sits on its chord. Strong and long notes should belong; a sigh that resolves down a step is welcome in slow song. */
    private fun fit(bar: Bar, r: IntArray, contour: IntArray, anchor: Int, opens: Double = 1.0): Double {
        var x = 0; var k = 0; var cost = 0.0
        for (u in r) {
            if (u > 0) {
                val g = anchor + contour[k]; val ch = bar.chord(x, meter.units); val s = bar.sem(g, ch)
                if (!ch.has(s)) {
                    var w = if (x == 0) 2.0 else if (meter.strong[x]) 1.2 else if (u >= 3) 0.9 else 0.12
                    if (k == 0) w = maxOf(w, 1.0) * opens
                    if (u >= meter.units / 2) w += 0.8
                    val next = if (k + 1 < contour.size) contour[k + 1] - contour[k] else 0
                    if (next == -1) w *= if (genre.mood == Mood.SLOW) 0.35 else 0.6 else if (next == 1) w *= 0.75
                    cost += w
                }
                if (k > 0) { val p = bar.sem(anchor + contour[k - 1], ch); val d = abs(s - p); if (d == 6 || d >= 10) cost += 1.6 else if (d == 3 && abs(contour[k] - contour[k - 1]) == 1 && home != Shteyger.FREYGISH && home != Shteyger.MI_SHEBERACH) cost += 0.5 }
                k++
            }
            x += abs(u)
        }
        return cost
    }

    private fun leap(from: Int, to: Int): Double = when (abs(to - from)) { 0 -> 0.35; 1, 2 -> 0.0; 3, 4 -> 0.35; 5 -> 0.6; 7 -> 0.9; 6 -> 3.0; 8, 9 -> 1.8; 12 -> 1.8; else -> 4.5 }

    /** Stepwise from where the tune stands to where it wants to stop, turning around the goal when there is time to spare. */
    private fun path(rng: Rng, from: Int, goal: Int, n: Int): IntArray {
        if (n == 1) return intArrayOf(goal)
        val out = IntArray(n); out[n - 1] = goal
        val dir = if (from > goal) 1 else if (from < goal) -1 else if (rng.chance(0.5f)) 1 else -1
        for (k in 1 until n) {
            val i = n - 1 - k
            out[i] = if (k <= abs(from - goal)) goal + dir * k else goal + dir * abs(from - goal) + TURN[(k - abs(from - goal)) % 4] * (if (from == goal) dir else -dir)
        }
        return out
    }

    /** Half of a motif said twice: the way a phrase hurries to its end. */
    private fun fragment(rng: Rng, m: Motif, other: Motif): Motif {
        val g = meter.groups
        var x = 0; var i = 0
        while (i < m.rhythm.size && x < g[0]) { x += abs(m.rhythm[i]); i++ }
        val rest = meter.units - g[0]
        if (x != g[0] || m.rhythm.take(i).any { it < 0 } || rest != g[0]) return other
        val head = m.rhythm.copyOfRange(0, i); val c = m.contour.copyOfRange(0, i)
        val step = if (rng.chance(0.65f)) -1 else 1
        val r = head + head
        val second = if (c.size < 2) step else c[0] + step
        return Motif(r, c + IntArray(i) { c[it] - c[0] + second })
    }

    private fun cadenceRhythm(rng: Rng, m: Motif): IntArray {
        if (m.rhythm.none { it < 0 } && m.notes in 3..8 && rng.chance(0.6f)) return m.rhythm
        val out = ArrayList<Int>()
        for (len in meter.groups) { val cells = CELLS[len]?.filter { it[0] > 0 } ?: listOf(intArrayOf(len)); out.addAll(cells.minBy { abs(it.size - perBar * len / meter.units) + rng.nextDouble() * 1.5 }.toList()) }
        return if (out.size in 1..8) out.toIntArray() else meter.groups
    }

    private fun questionRhythm(rng: Rng, m: Motif): IntArray {
        // The motif's own beginning, then a long tone.
        val g = meter.groups[0]
        if (genre.mood == Mood.SLOW || g >= meter.units || rng.chance(0.25f)) return scale(if (rng.chance(0.6f)) intArrayOf(2, 6) else intArrayOf(8))
        var x = 0; val head = ArrayList<Int>()
        for (u in m.rhythm) { if (x + abs(u) > g) break; head.add(abs(u)); x += abs(u) }
        if (x < g) head.add(g - x)
        head.add(meter.units - g)
        return head.toIntArray()
    }

    /** Patterns are written in eighths of a bar. */
    private fun scale(r: IntArray): IntArray {
        if (meter.units == 8) return r
        val out = IntArray(r.size); var x = 0; var done = 0
        for (i in r.indices) { x += abs(r[i]); val e = if (i == r.size - 1) meter.units else (x * meter.units / 8.0).roundToInt(); out[i] = (e - done) * Integer.signum(r[i]); done = e }
        return out.filter { it != 0 }.toIntArray()
    }

    /** First ending and upbeat, both cut from the strain itself. */
    private fun finish(letter: Char, t: Attempt, pickup: Int, rng: Rng): Strain {
        val scheme = t.scheme; val n = scheme.size
        val tones = t.tones
        val lead = tones.filter { it.at / meter.units == n - 2 }
        // Repeats get a question at the end the first time round.
        var open: List<Tone>? = null; var openBar: Bar? = null
        if (rng.chance(0.75f)) {
            val home = Schemes.parse(openChord(rng), this.home)[0]
            val from = lead.last().sem
            val goals = (home.degree(compass.low)..home.degree(compass.high)).filter { val s = home.sem(it); home.chords[0].has(s) && Math.floorMod(s, 12) != 0 && abs(s - from) <= 5 }
            if (goals.isNotEmpty()) {
                val g = goals.minBy { abs(home.sem(it) - from) + rng.nextDouble() * 2 }
                val list = ArrayList<Tone>()
                place(list, home, n - 1, scale(if (genre.mood == Mood.DANCE && rng.chance(0.4f)) intArrayOf(2, 2, 4) else intArrayOf(6, -2)), IntArray(3) { g })
                open = list; openBar = home
            }
        }
        val start = tones.first()
        val up = ArrayList<Tone>()
        if (pickup > 0 && start.at == 0) {
            val b = scheme[0]; val d = start.degree
            val style = rng.nextInt(3)
            // From below by step, on the fifth below, or on the same tone.
            for (k in 0 until pickup.coerceAtMost(3)) {
                val left = pickup.coerceAtMost(3) - k
                val e = when (style) { 0 -> d - left; 1 -> if (d >= 0 && b.sem(d - 3) >= compass.low && pickup == 1) d - 3 else d - left; else -> if (d - left >= b.degree(compass.low)) d - left else d }
                val unit = if (pickup == 4) 2 else 1
                up.add(Tone(-left * unit, unit, e, b.sem(e), 0))
            }
            if (up.any { it.sem < compass.low - 1 }) up.clear()
        }
        return Strain(letter, scheme, tones, open, openBar, up, t.plan, t.cost)
    }

    private fun openChord(rng: Rng): String = when (home) {
        Shteyger.FREYGISH -> rng.pick(listOf("b7m", "4m", "b7m"))
        Shteyger.MAGEN_AVOT, Shteyger.DORIAN -> rng.pick(listOf("b7", "4m", "5m"))
        Shteyger.MI_SHEBERACH -> rng.pick(listOf("5m", "2"))
        Shteyger.PHRYGIAN -> "b2"
        else -> "5"
    }

    private companion object {
        const val TRIES = 36
        /** Around a tone and back: the way to spend time without going anywhere. */
        val TURN = intArrayOf(0, 1, 0, -1)
        fun r(s: String): List<IntArray> = s.split(',').map { p -> p.trim().split(' ').map { it.toInt() }.toIntArray() }
        /** Beats divided as dancers and singers divide them, by length of the beat group in units. */
        val CELLS = mapOf(
            2 to r("2, 1 1"),
            3 to r("3, 2 1, 1 1 1, 1 2"),
            4 to r("4, 2 2, 3 1, 2 1 1, 1 1 2, 1 1 1 1, 1 2 1, -2 2, -1 1 1 1, -2 1 1"),
        )
        /** Bars that cannot be cut in the middle. */
        val WHOLE = mapOf(
            8 to r("3 3 2, 3 1 2 2, 1 2 1 2 2, 6 2, 8, 3 3 1 1, 2 1 1 1 1 2, 3 1 1 1 2, 1 1 1 1 1 1 2, 2 1 2 1 2, 1 2 1 1 2 1, 1 1 1 1 2 2, 3 1 1 1 1 1, 2 2 1 1 1 1, 1 1 1 1 1 1 1 1"),
            6 to r("2 2 2, 4 2, 3 1 2, 2 1 1 2, 1 1 2 2, 2 2 1 1, 1 1 1 1 1 1, 6, 2 4, 2 1 1 1 1, 3 1 1 1, 4 1 1, 1 1 1 1 2, -2 2 2"),
            7 to r("3 2 2, 2 1 2 2, 1 1 1 2 2, 3 2 1 1, 2 1 2 1 1, 1 1 1 1 1 1 1, 3 4, 1 1 1 2 1 1, 2 1 1 1 1 1"),
        )
        fun c(s: String): List<IntArray> = r(s)
        /** Turns of phrase, in steps, by number of notes. */
        val SHAPES: List<List<IntArray>> = listOf(
            emptyList(), emptyList(),
            c("0 1, 0 -1, 0 2, 0 0, 0 -2, 0 3"),
            c("0 1 2, 0 -1 -2, 0 1 0, 0 -1 0, 0 0 1, 0 2 1, 0 2 4, 0 0 -1, 0 3 2, 0 -1 1, 0 1 -1"),
            c("0 1 2 1, 0 1 2 0, 0 1 2 3, 0 -1 -2 -3, 0 0 1 2, 0 2 1 0, 0 1 0 -1, 0 -1 0 1, 0 2 4 2, 0 0 1 0, 0 1 1 0, 0 -1 -2 0, 0 0 -1 -2, 0 2 1 -1, 0 3 2 1, 0 -1 0 2, 0 0 2 1, 0 1 -1 0"),
        )
        val FINALS = r("6 -2, 8, 4 -4, 6 -2")
        val FINALS_DANCE = r("4 -4, 2 2 4, 4 4, 2 2 2 -2, 4 -4")
        val SHOUTS = r("8, 4 4, 8, 6 2, 4 2 2")
        val PLANS8 = listOf("a b a H a b K F", "a a b H a a K F", "a b a H a' c K F", "a a' a' H c c' K F", "a b a' b' c c' K F", "a a' b H b b' K F", "a a' b b' a a' K F", "a b a b' c c' K F", "a a b b' a c K F", "a b c H a b K F", "a a' b c a a' K F", "a b c d a b K F", "a a b b c c' K F", "a b a c a b K F")
        val PLANS8C = listOf("L L a a' b b' K F", "L c L' c' a a' K F", "a a' a' H c c' K F", "a b a' b' c c' K F", "L a L a' c c' K F", "a a' b H b b' K F", "a a' a' b c c' K F")
        val PLANS4 = listOf("a a' K F", "a b K F", "a a K F", "a c K F")
    }
}
