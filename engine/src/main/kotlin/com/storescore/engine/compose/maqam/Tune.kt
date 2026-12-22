package com.storescore.engine.compose.maqam

import com.storescore.engine.model.Rng
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min

/** One note of the bare tune, before anybody plays it in his manner. Times in quarters from the start of the theme, [degree] in steps of the maqam. */
internal class Tn(val at: Double, val dur: Double, val degree: Int, val station: Station, val cents: Int, /** 0 passing .. 9 downbeat */ val weight: Int)

/** Where the tune has landed and the others may answer: from [from] to [to], leading from one degree to the next. */
internal class Slot(val from: Double, val to: Double, val degree: Int, val next: Int, val station: Station, val final: Boolean)

/** A melody of several units with its landings. */
internal class Theme(val quarters: Double, val unitQ: Double, val notes: List<Tn>, val slots: List<Slot>, val stations: List<Station>, val scheme: String)

/** Everything a theme depends on; equal ideas give equal tunes. */
internal data class Idea(
    val seed: Long, val variant: Int, val metre: Metre, val stations: List<Station>, val home: Station, val units: Int,
    /** Notes wanted per unit. */ val rate: Double, val manner: Manner, val low: Int, val high: Int,
    /** Eighths of a unit on which the iqa' has a dum or tak; the tune likes to speak with it. */ val accents: String = "",
    /** Opens at the ghammaz instead of the tonic: a refrain and its verse should not begin alike. */ val aloft: Boolean = false,
)

internal enum class Manner { SONG, DANCE, CHANT, HOOK, INSTRUMENTAL }

/**
 * Writes periods as this music builds them: a motif, its repetition with another tail, its sequence step by step, a stop on the ghammaz,
 * and a descent to a qafla. The rhythm of the motif stays while its place moves, which is what makes a listener follow.
 */
internal object Tune {
    // M motif, m the same with another tail, d and u one step down or up, k dwelling on the ghammaz, h a held note there that others answer,
    // r a run onwards, H half cadence, Q qafla. Literal repetition is as good as a sequence; more than two steps of one sequence are too many.
    private val long = mapOf(
        Manner.SONG to listOf("MmdH MmrQ", "MhMH kddQ", "MmMH khrQ", "MMdH kmrQ", "MhmH kkdQ", "MHMH khdQ", "MmdQ kmrQ", "hMmH kmdQ", "MMuH hkrQ", "MHmH kdkQ", "Mhdh kmrQ", "kkhH MmdQ"),
        Manner.DANCE to listOf("MHMQ MHMQ", "MMmQ kkdQ", "MmdQ MmdQ", "MHMH kkdQ", "MMdH MMdQ", "kkmH MMdQ", "MMMH kkkQ", "MmMQ khkQ", "MMhH kkdQ"),
        Manner.CHANT to listOf("MMhH kmdQ", "MHhQ MHhQ", "MMkH kmrQ", "kkhH MMdQ", "MhMH khdQ", "hhMH kkMQ"),
        Manner.HOOK to listOf("MMMQ MMdQ", "MMhH MMdQ", "MhMH khkQ", "MHMQ kkdQ", "MmMH khMQ", "MMmh MMmQ"),
        Manner.INSTRUMENTAL to listOf("MudH rkdQ", "MmdH kkrQ", "MmrH kurQ", "MuhH rddQ", "MrdH krdQ", "rhrH MmdQ", "MMdH rkrQ", "MhrH kkrQ", "hrmH kdrQ", "MMuH krhQ"),
    )
    private val short = mapOf(
        Manner.SONG to listOf("MmdQ", "MHkQ", "MmrQ", "MHmQ", "khdQ", "MhrQ", "hMmQ", "MMkQ"),
        Manner.DANCE to listOf("MHMQ", "MMdQ", "kkdQ", "MmdQ", "MMhQ", "MMMQ"),
        Manner.CHANT to listOf("MMhQ", "MmhQ", "kHhQ", "MHkQ", "hhMQ"),
        Manner.HOOK to listOf("MMMQ", "MMdQ", "MHMQ", "MhMQ"),
        Manner.INSTRUMENTAL to listOf("MdkQ", "MurQ", "rhdQ", "MHrQ", "MhrQ", "kdrQ", "MMrQ", "hrkQ"),
    )

    fun write(i: Idea): Theme {
        val head = Rng(Rng.derive(i.seed, "scheme"))
        val scheme = buildString {
            var left = i.units
            while (left > 0) {
                if (left >= 8) { append(head.pick(long.getValue(i.manner)).replace(" ", "")); left -= 8 }
                else if (left >= 4) { append(head.pick(short.getValue(i.manner))); left -= 4 }
                else { append(if (left == 1) "Q" else if (left == 2) "MQ" else "MdQ"); left = 0 }
            }
        }
        return Writer(i, scheme).run()
    }

    private val figures = listOf("0 1 0 -1", "0 -1 0 1", "0 1 2 1", "2 1 0 1", "0 -1 -2 -1", "1 0 -1 0", "0 1 0", "0 -1 0", "0 1 2", "2 1 0", "1 0", "0 1").map { x -> x.split(" ").map { it.toInt() }.toIntArray() }

    private class Writer(val i: Idea, val scheme: String) {
        val degs = ArrayList<Int>(); val ats = ArrayList<Double>(); val durs = ArrayList<Double>(); val sts = ArrayList<Station>()
        val landings = ArrayList<Triple<Int, Double, Double>>() // note index, from, to
        val used = HashSet<List<Int>>()
        val m = i.metre
        val unitQ = m.eighths * 0.5
        val rate get() = i.rate
        var cap = i.high; var peak = false
        /** Some tunes speak only after the dum has fallen. */
        val late = Rng(Rng.derive(i.seed, "late")).chance(0.36f)

        fun station(u: Int): Station {
            val st = i.stations; val half = if (scheme.length <= st.size) u else u * st.size / scheme.length
            return st[half.coerceAtMost(st.size - 1)]
        }

        fun run(): Theme {
            var motif = intArrayOf(); var cell = m.body[0]; var place = intArrayOf()
            var prev = i.stations[0].root
            val flavour = Rng(Rng.derive(i.seed, "cells"))
            val runCell = m.body.filter { c -> c.size >= 5 && c.dur.max() - c.dur.min() < 0.51 }.ifEmpty { m.body }.let { pick(flavour, it, rate * 1.25) }
            var motifStation = station(0)
            for ((u, s) in scheme.withIndex()) {
                val st = station(u)
                // One summit: a long tune keeps its highest notes for the second half.
                cap = if (scheme.length >= 8 && u % 8 !in 4..6) min(i.high, maxOf(st.rest + 1, prev)) else i.high
                peak = scheme.length >= 8 && u % 8 == 4
                val rng = Rng(Rng.derive(i.seed, 3, u.toLong(), if (u >= scheme.length - 2 || s == 'r' || scheme.length >= 8 && u == 5) i.variant.toLong() else 0L))
                val fresh = u == 0 || scheme[u - 1] in "HQ"
                when (s) {
                    'M' -> {
                        if (motif.isEmpty() || motifStation != st) {
                            val (c, d) = say(rng, Phrases.of(st.jins).open, st.root, st, if (u == 0) null else prev, null, rate)
                            motif = d; cell = c; motifStation = st
                        }
                        place = motif
                        put(u, cell, place, st)
                    }
                    'm' -> { place = tail(rng, if (place.isEmpty()) motif else place, st); put(u, cell, place, st) }
                    'd', 'u' -> {
                        val base = if (place.isEmpty()) motif else place
                        var by = if (s == 'd') -1 else 1
                        // After a run or a stop the motif is taken up again where the line now stands.
                        if (u > 0 && scheme[u - 1] in "rH") by = (prev + by - base[0]).coerceIn(-4, 4)
                        if (base.min() + by < i.low || base.min() + by < st.root - 3) by = 1
                        if (base.max() + by > cap) by = min(-1, cap - base.max()).coerceAtLeast(-3)
                        // A sequence that would only repeat a figure on a weak place may move by two steps.
                        place = IntArray(base.size) { base[it] + by }
                        put(u, cell, place, st)
                    }
                    'k' -> {
                        // Often in the rhythm of the motif, so that the new thought belongs to the old one.
                        // Up at the octave there is no room above the fifth: there the tune dwells on the high tonic itself.
                        val on = if (st.rest + 1 > cap) st.root else st.rest
                        val (c, d) = say(rng, Phrases.of(st.jins).turn, st.root, st, if (fresh) on else prev, on, rate, if (rng.chance(0.55f)) cell else null)
                        place = d; cell = c; motif = d; motifStation = st
                        put(u, c, d, st)
                    }
                    'h' -> {
                        // One long note, perhaps with a neighbour. Another player has the rest of the bar.
                        val c = pick(rng, m.hold, 2.0)
                        val on = if (fresh || abs(prev - st.rest) <= 2) st.rest else if (abs(prev - st.root) <= 2) st.root else prev
                        val near = if (rng.chance(0.6f)) 1 else -1
                        val d = when (c.size) { 1 -> intArrayOf(on); 2 -> intArrayOf(on + near, on); else -> IntArray(c.size) { k -> if (k == c.size - 1 || k % 2 == 0) on else on + near } }
                        put(u, c, d, st)
                        landings.add(Triple(ats.size - 1, ats.last(), (u + 1) * unitQ))
                    }
                    'r' -> {
                        // Travel to where the coming cadence starts from.
                        val goal = if (u + 1 < scheme.length && scheme[u + 1] == 'Q') target(u + 1).root + 2 + rng.nextInt(2) else st.rest + 1
                        val c = if (rng.chance(0.6f)) runCell else body(rng, rate * 1.2)
                        val d = travel(rng, prev, goal.coerceIn(i.low, i.high), c.size)
                        // A tune that opens with a run has that for its motif.
                        if (motif.isEmpty()) { motif = d; cell = c; motifStation = st }
                        put(u, c, d, st)
                    }
                    else -> {
                        val ask = s == 'H'
                        val t = if (ask) st else target(u)
                        val idiom = Phrases.of(t.jins)
                        // A question may also stop on the tonic of an upper jins, which is a ghammaz of the maqam itself.
                        val bank = if (ask && t.root == 0) idiom.ask else idiom.close
                        // The bank rests where its jins does; Husayni and its like rest a step higher.
                        val lift = if (ask && t.root == 0) t.rest - (t.root + t.jins.rest).let { r -> if (t.jins == Jins.PLAIN) 3 else r } else 0
                        val (c, d) = finish(rng, bank, t.root + lift, t, prev)
                        put(u, c, d, t)
                        val a = ats[ats.size - 1]
                        landings.add(Triple(ats.size - 1, a, (u + 1) * unitQ))
                    }
                }
                prev = degs.last()
            }
            breathe()
            return resolve()
        }

        /**
         * Phrases that all start on the dum and stop at the end of the bar are a grid, not a song. A tune may hold its last note over the
         * line until a late entry, and may walk up to a phrase before the bar begins. It keeps to the habits it has shown.
         */
        fun breathe() {
            val r = Rng(Rng.derive(i.seed, "breath"))
            val over = r.chance(0.6f); val pickup = r.chance(0.55f); val two = r.chance(0.5f); val brief = r.chance(0.45f)
            var n = 1
            while (n < ats.size) {
                val line = Math.floor(ats[n] / unitQ + 1e-6).toInt() * unitQ
                val first = ats[n - 1] < line - 1e-6
                if (first) {
                    val u = Math.round(line / unitQ).toInt(); val land = landings.indexOfFirst { it.first == n - 1 }
                    val late = ats[n] - line
                    if (land < 0) { if (over && late > 0.4) durs[n - 1] = ats[n] - ats[n - 1] }
                    else if (pickup && late < 0.01 && scheme[u - 1] != 'h' && durs[n - 1] >= 1.5) {
                        // Walks to the first note by step from the side of the held one; from next door, by way of the other neighbour.
                        val to = degs[n]; val gap = degs[n - 1] - to
                        val side = (if (gap >= 2) 1 else if (gap <= -2) -1 else if (gap == 1) -1 else if (gap == -1) 1 else -1).let { if (to + it < i.low) 1 else if (to + it > i.high) -1 else it }
                        val count = if (two && abs(gap) >= 3 && durs[n - 1] >= 2) 2 else 1
                        for (k in count downTo 1) {
                            val g = n; ats.add(g + count - k, line - k * 0.5); durs.add(g + count - k, 0.5); degs.add(g + count - k, to + k * side); sts.add(g + count - k, sts[g + count - k])
                        }
                        durs[n - 1] = min(durs[n - 1], line - count * 0.5 - ats[n - 1])
                        val x = landings[land]; landings[land] = Triple(x.first, x.second, line - count * 0.5)
                        for (q in landings.indices) if (landings[q].first >= n) landings[q] = landings[q].let { Triple(it.first + count, it.second, it.third) }
                        n += count
                    }
                    // Or a stop is short, and the others have more room.
                    else if (brief && scheme[u - 1] == 'H' && durs[n - 1] >= 2) durs[n - 1] = if (u % 4 == 0) 1.5 else 1.0
                }
                n++
            }
        }

        fun target(u: Int): Station = if (u == scheme.length - 1) i.home else station(u)

        fun put(u: Int, c: Cell, d: IntArray, st: Station) {
            for (k in 0 until c.size) { ats.add(u * unitQ + c.at[k]); durs.add(c.dur[k]); degs.add(d[k].coerceIn(i.low, i.high)); sts.add(st) }
        }

        fun body(rng: Rng, want: Double): Cell = pick(rng, (if (late && !rng.chance(0.2f)) m.upbeat else m.onbeat), want)
        fun pick(rng: Rng, from: List<Cell>, want: Double): Cell {
            val w = FloatArray(from.size) { val x = from[it].size - want; (exp(-x * x / 1.8) * exp(0.28 * from[it].with(i.accents))).toFloat() + 1e-5f }
            return from[rng.weighted(w)]
        }

        /** The best of a handful of figure and rhythm pairs, best meaning that weighty notes fall on weighty beats and small notes move by step. */
        fun say(rng: Rng, bank: List<IntArray>, root: Int, st: Station, from: Int?, around: Int?, want: Double, rhythm: Cell? = null): Pair<Cell, IntArray> {
            var best: Pair<Cell, IntArray>? = null; var top = -1e9
            repeat(14) {
                val c = rhythm ?: body(rng, want)
                val f = fit(rng.pick(bank), c.size, rng) ?: return@repeat
                // Dwelling on the ghammaz: the figure is moved to where it circles that note.
                val shift = if (around == null) root else around - (f.average().toInt()).coerceAtLeast(0)
                val d = IntArray(f.size) { f[it] + shift }
                if (d.min() < i.low || d.max() > cap) return@repeat
                var x = score(c, d, st) + rng.nextDouble() * 0.9
                if (peak) x += 0.5 * (d.max() - st.rest).coerceIn(0, 3)
                // To and fro between two notes says nothing.
                x -= 0.7 * (3 until d.size).count { k -> d[k] == d[k - 2] && d[k - 1] == d[k - 3] && d[k] != d[k - 1] }
                if (d.size > 3 && c.dur.toSet().size == 1) x -= 0.5
                if (from != null) x -= 0.35 * abs(d[0] - from).coerceAtLeast(1)
                if (d.toList() in used) x -= 1.5
                if (d.toSet().size < 3) x -= if (d.size >= 5) 2.4 else 0.8
                // The first words of a tune say where home is.
                if (from == null) { if (root !in d.toList()) x -= if (i.aloft) 0.4 else 2.0; if (i.aloft) { if (abs(d[0] - st.rest) <= 1) x += 2.2 } else if (abs(d[0] - root) <= 1) x += 1.6 }
                if (x > top) { top = x; best = c to d }
            }
            val b = best ?: (if (rhythm != null) say(rng, bank, root, st, from, around, want) else null) ?: body(rng, want).let { c -> c to IntArray(c.size) { k -> root + (if (k % 2 == 1) 1 else 0) } }
            used.add(b.second.toList())
            return b
        }

        fun finish(rng: Rng, bank: List<IntArray>, root: Int, st: Station, from: Int): Pair<Cell, IntArray> {
            var best: Pair<Cell, IntArray>? = null; var top = -1e9
            repeat(18) {
                val c = pick(rng, m.end, (rate * 0.8).coerceAtLeast(3.0))
                val raw = rng.pick(bank)
                val f = fit(raw, c.size, rng, true) ?: return@repeat
                val d = IntArray(f.size) { f[it] + root }
                // One long note is a cadence only when it is reached from next door.
                if (d.size == 1 && abs(d[0] - from) != 1) return@repeat
                if (d.min() < i.low || d.max() > i.high) return@repeat
                // Enter the cadence from next door, never by a jump, and not by striking the same note for ever.
                val gap = abs(d[0] - from)
                var x = score(c, d, st) * 0.7 - (if (gap <= 1) 0.0 else if (gap == 2) 0.35 else 0.7 * gap) + rng.nextDouble()
                if (d.toList() in used) x -= 0.8
                if (x > top) { top = x; best = c to d }
            }
            val b = best ?: m.end.minBy { it.size }.let { c -> c to travel(rng, from, (root + bank[0].last()).coerceIn(i.low, i.high), c.size) }
            used.add(b.second.toList())
            // Still far away: walk in from there.
            if (abs(b.second[0] - from) > 3) { val c = b.first; val goal = b.second.last(); if (c.size > 2) return c to travel(rng, from + (if (from > goal) -1 else 1), goal, c.size) }
            return b
        }

        fun score(c: Cell, d: IntArray, st: Station): Double {
            var s = 0.0; var total = 0.0
            for (k in d.indices) {
                val w = m.weight(c.at[k]) * c.dur[k]; total += w
                val rel = d[k] - st.root
                s += w * when { rel == 0 || d[k] == st.rest -> 1.0; rel == 2 || rel == st.rest - st.root - 1 -> 0.45; else -> 0.15 }
                if (k > 0) {
                    val leap = abs(d[k] - d[k - 1])
                    if (leap >= 2) { s -= 0.35 * leap; total += 0.0; if (c.dur[k - 1] < 0.5) s -= 2.5 }
                    if (leap >= 2 && k > 1 && abs(d[k - 1] - d[k - 2]) >= 2) s -= 1.5
                    // Repeating a sixteenth is a stammer in the tune, though a player may do it as an ornament.
                    if (leap == 0 && c.dur[k - 1] < 0.5) s -= 0.6
                    if (k > 1 && d[k] == d[k - 1] && d[k] == d[k - 2]) s -= 0.8
                }
            }
            return 3 * s / total.coerceAtLeast(1.0)
        }

        /** The motif again, turning elsewhere at its end. */
        fun tail(rng: Rng, d: IntArray, st: Station): IntArray {
            val o = d.copyOf(); val n = o.size
            if (n < 3) { o[n - 1] += if (rng.chance(0.5f)) 1 else -1; return o }
            val from = n - (if (n >= 6) 3 else 2)
            val goal = if (o[n - 1] >= st.rest) o[n - 1] - 2 else if (rng.chance(0.6f)) st.rest else o[n - 1] + 1
            for (k in from until n) o[k] = o[k - 1] + Integer.signum(goal - o[k - 1]).let { if (it == 0) (if (rng.chance(0.5f)) 1 else -1) else it }
            if (o.contentEquals(d)) o[n - 1] -= 1
            for (k in o.indices) o[k] = o[k].coerceIn(i.low, i.high)
            return o
        }

        /**
         * A way from one note to another in exactly [n] notes: a small figure let down or lifted step by step, the runs this music is full of,
         * or the plain scale where there is no room for that.
         */
        fun travel(rng: Rng, from: Int, to: Int, n: Int): IntArray {
            var best: IntArray? = null; var top = 1e9
            if (n >= 5) for (f in figures) for (step in intArrayOf(-1, 1)) {
                val groups = (n - 1) / f.size
                val last = f[(n - 1) % f.size] + step * groups
                val start = to - last
                val o = IntArray(n) { start + f[it % f.size] + step * (it / f.size) }
                // Sequences with the figure cut short by one note sound like a mistake.
                var x = abs(o[0] - from) * 1.0 + (if (n % f.size == 1 || n % f.size == 0) 0.0 else 0.9) + rng.nextDouble() * 1.4
                if (o[0] == from) x += 0.4
                x += 0.5 * (1 until n).count { abs(o[it] - o[it - 1]) >= 3 } + 0.5 * (3 until n).count { o[it] == o[it - 2] && o[it - 1] == o[it - 3] }
                if (o.min() < i.low || o.max() > i.high || abs(o[0] - from) > 2) continue
                if (Integer.signum(to - from).let { it != 0 && it != step }) x += 0.8
                if (x < top) { top = x; best = o }
            }
            best?.let { return it }
            val dir = if (to == from) (if (rng.chance(0.5f)) 1 else -1) else Integer.signum(to - from)
            val need = abs(to - from)
            val o = IntArray(n)
            if (need >= n - 1) { for (k in 0 until n) o[k] = to - dir * (n - 1 - k); return o }
            // Linger at the start by turning around it, then walk.
            val idle = n - 1 - need
            for (k in 0 until n) o[k] = if (k <= idle) from + (if (k % 2 == 1 && k < idle) -dir else 0) else from + dir * (k - idle)
            if (idle % 2 == 1 && idle >= 1) o[idle] = from
            for (k in o.indices) o[k] = o[k].coerceIn(i.low, i.high)
            return o
        }

        /** Stretches or trims a figure to the notes a rhythm has, leaving its outline alone. */
        fun fit(f: IntArray, n: Int, rng: Rng, close: Boolean = false): IntArray? {
            if (abs(f.size - n) > (if (f.size <= 3) 3 else 4) || n < 1) return null
            val o = f.toMutableList()
            while (o.size < n) {
                val leap = (1 until o.size).firstOrNull { abs(o[it] - o[it - 1]) >= 2 }
                if (leap != null && rng.chance(0.7f)) { o.add(leap, o[leap - 1] + Integer.signum(o[leap] - o[leap - 1])); continue }
                if (n - o.size >= 2 && rng.chance(0.7f)) {
                    // A turn around a note of the figure.
                    val k = rng.nextInt(maxOf(1, o.size - 1)); val v = o[k]; val next = o.getOrElse(k + 1) { v }
                    val side = if (next > v) -1 else 1
                    o.add(k + 1, v + side); o.add(k + 2, v); continue
                }
                val free = (0 until maxOf(1, o.size - 1)).filter { k -> o.getOrNull(k + 1) != o[k] && o.getOrNull(k - 1) != o[k] }
                val k = if (free.isEmpty()) 0 else if (rng.chance(0.5f)) free[0] else rng.pick(free)
                o.add(k, o[k])
            }
            while (o.size > n) {
                if (n == 1) return intArrayOf(o.last())
                var worst = 1; var cost = 99.0
                for (k in 1 until o.size - 1) { val x = abs(o[k + 1] - o[k - 1]) + (if (o[k] == o.max() || o[k] == o.min()) 1.5 else 0.0) + (if (o[k + 1] == o[k - 1]) 0.8 else 0.0) + rng.nextDouble() * 0.5; if (x < cost) { cost = x; worst = k } }
                if (o.size == 2) { o.removeAt(0); continue }
                // A cadence is its last two notes; what goes is taken from before the step home.
                if (close && worst == o.indexOfLast { it != o.last() }) worst = 0
                o.removeAt(worst)
            }
            return o.toIntArray()
        }

        fun resolve(): Theme {
            val n = degs.size
            val taste = Rng(Rng.derive(i.seed, "leading"))
            val sharpen = taste.chance(0.8f); val sharpenRest = taste.chance(0.45f)
            val out = ArrayList<Tn>(n)
            for (k in 0 until n) {
                val d = degs[k]; val st = sts[k]
                val next = (k + 1 until minOf(n, k + 4)).firstOrNull { degs[it] != d }?.let { degs[it] } ?: d
                val before = (k - 1 downTo maxOf(0, k - 3)).firstOrNull { degs[it] != d }?.let { degs[it] } ?: d
                var cents = st.cents(d, next > d)
                val short = durs[k] <= 1.01
                if (short && d == st.root - 1 && next == st.root && before == st.root && st.jins.lead > 0 && sharpen) cents = st.rootCents - st.jins.lead
                // The raised note below the ghammaz is a touch, never a place to stay.
                if (durs[k] <= 0.51 && d == st.rest - 1 && next == st.rest && before == st.rest && st.jins.restLead > 0 && sharpenRest && st.root % 7 == 0) cents = st.cents(st.rest, false) - st.jins.restLead
                out.add(Tn(ats[k], durs[k], d, st, cents, m.weight(ats[k] % unitQ)))
            }
            val slots = landings.mapIndexed { x, (k, a, b) ->
                val next = degs.getOrElse(k + 1) { i.home.rest }
                Slot(a, b, degs[k], next, sts[k], x == landings.size - 1)
            }
            return Theme(scheme.length * unitQ, unitQ, out, slots, List(scheme.length) { target(it).let { t -> if (scheme[it] == 'Q') t else station(it) } }, scheme)
        }
    }
}
