package com.storescore.engine.compose

import com.storescore.engine.model.MelodyId
import com.storescore.engine.model.MelodyId.*
import com.storescore.engine.model.Rng
import com.storescore.engine.model.RhythmId
import kotlin.math.abs
import kotlin.math.exp

internal class Hit(@JvmField val at: Double, @JvmField val dur: Double)

/** A melodic idea: a rhythm inside one slot and a shape in scale steps. Pitches are decided later, against the harmony. */
internal class Motif(val hits: List<Hit>, val shape: IntArray) {
    fun inverted() = Motif(hits, IntArray(shape.size) { -shape[it] })
    fun stretched(k: Double) = Motif(hits.map { Hit(it.at * k, it.dur * k) }, shape)
}

/**
 * How each melody family behaves. [slow]..[fast] are notes per second at density 0 and 1. Tag weights pick rhythm cells:
 * s syncopated, d dotted, t triplet, x sixteenths, u even running notes, r starts with a rest.
 * Schemes spell a phrase in four slots: letters are motifs, + and - sequence them up or down, i inverts, e echoes softly, _ rests, c cadences, x stretches over two slots (=).
 */
internal class Profile(
    val slow: Double, val fast: Double, val tags: Map<Char, Double>, val fidelity: Double, val leap: Double, val repeat: Double, val strong: Double,
    val span: Double, val pickup: Double, val legato: Double, val shapes: String, val schemes: List<String>,
)

internal object Profiles {
    private fun tags(s: Double, d: Double, t: Double, x: Double, u: Double, r: Double) = mapOf('s' to s, 'd' to d, 't' to t, 'x' to x, 'u' to u, 'r' to r)

    fun of(m: MelodyId): Profile = when (m) {
        LYRICAL -> Profile(0.8, 2.1, tags(0.35, 0.6, 0.1, 0.25, 0.4, 0.7), 0.55, 1.0, 0.5, 1.0, 1.1, 0.45, 0.97, "afrlt", listOf("a b a+ c", "a a+ b c", "a _ b c", "a b b- c", "a ai b c", "ax = b c"))
        SPARSE -> Profile(0.35, 1.1, tags(0.6, 0.4, 0.1, 0.1, 0.1, 1.2), 0.4, 0.8, 0.8, 1.0, 1.0, 0.15, 0.95, "flrt", listOf("a _ b c", "_ a _ c", "a _ a- c", "a c _ _", "a _ _ c"))
        RIFF -> Profile(1.2, 2.9, tags(1.6, 0.5, 0.1, 0.9, 0.4, 1.0), 1.4, 0.9, 0.2, 0.7, 0.55, 0.1, 0.7, "ztrp", listOf("a a a b", "a a b c", "a a+ a b", "a b a _", "a _ a b"))
        HOOK -> Profile(1.0, 2.4, tags(1.3, 0.5, 0.1, 0.4, 0.5, 0.9), 1.1, 0.8, 0.15, 0.9, 0.8, 0.5, 0.85, "ptlr", listOf("a _ a c", "a a+ _ c", "a b a c", "a a b _"))
        BEBOP -> Profile(1.6, 3.8, tags(0.9, 0.2, 1.0, 0.15, 2.2, 1.6), 0.25, 0.7, 1.4, 0.75, 1.3, 0.55, 0.92, "zfal", listOf("a b _ c", "_ a b c", "a b c _", "b a+ _ c", "a _ b c"))
        BLUES_LICKS -> Profile(1.0, 2.8, tags(1.3, 0.3, 1.8, 0.1, 0.6, 1.3), 0.9, 0.7, 0.3, 0.6, 0.9, 0.6, 0.88, "fptz", listOf("a b c _", "a a c _", "a _ a c", "_ a b c"))
        ARPEGGIO_TUNE -> Profile(1.4, 3.4, tags(0.1, 0.3, 0.3, 0.2, 2.5, 0.2), 0.6, 1.0, 1.2, 1.1, 0.9, 0.0, 1.0, "aftrl", listOf("a a+ b c", "a b a- c", "a b b- c", "b a b+ c", "a a- b c", "a b a+ c", "b b+ a c"))
        CLASSICAL_PERIOD -> Profile(1.0, 2.8, tags(0.05, 0.9, 0.2, 0.7, 0.9, 0.35), 0.9, 0.9, 0.5, 1.2, 1.0, 0.4, 0.92, "altrf", listOf("a a+ b c", "a b a c", "a a- b c", "a b ai c"))
        BAROQUE_SPIN -> Profile(1.8, 4.2, tags(0.02, 0.4, 0.05, 1.2, 3.0, 0.8), 1.5, 0.8, 1.2, 0.9, 1.2, 0.3, 0.88, "zaft", listOf("a b b- b--", "a b b- c", "a ai b c", "a b b+ c"))
        MINIMAL_CELLS -> Profile(1.4, 4.0, tags(0.5, 0.1, 0.0, 0.5, 2.0, 0.6), 2.0, 0.8, 0.5, 0.9, 0.6, 0.0, 0.9, "tz", listOf("a a a a"))
        ORNAMENTED -> Profile(0.9, 2.4, tags(0.5, 1.0, 0.4, 0.7, 0.6, 0.6), 0.5, 1.4, 0.5, 0.8, 0.95, 0.35, 0.97, "tafr", listOf("a a- b c", "a b a+ c", "a _ b c", "a b b- c"))
        TAQSIM -> Profile(1.2, 3.2, tags(0.3, 0.4, 0.3, 0.8, 0.6, 1.0), 0.4, 1.5, 0.3, 0.6, 1.0, 0.0, 0.97, "tfa", listOf("a _ b c", "a a+ b c", "a b _ c", "a b b- c"))
        NIGUN -> Profile(1.0, 2.7, tags(0.5, 1.9, 0.1, 0.4, 0.55, 0.6), 1.3, 0.8, 0.1, 1.0, 1.0, 0.65, 0.93, "pralt", listOf("a a+ a++ c", "a a b c", "a a+ b c", "a b a c", "a b b- c", "a b b+ c", "ax = b c", "a ai b c"))
        KLEZMER -> Profile(1.5, 3.6, tags(0.6, 1.2, 0.7, 1.2, 1.1, 0.4), 0.9, 0.9, 0.35, 0.9, 1.0, 0.5, 0.82, "tzfp", listOf("a a b c", "a b a c", "a a+ b c", "a a- b c"))
        FOLK_DANCE -> Profile(2.2, 5.2, tags(0.15, 0.5, 0.1, 0.5, 1.9, 0.1), 0.9, 0.75, 0.4, 1.1, 1.0, 0.4, 0.86, "azlf", listOf("a b a c", "a a b c", "a b b- c", "a a+ b c"))
        CHANT -> Profile(0.5, 1.5, tags(0.05, 0.15, 0.0, 0.05, 1.0, 0.6), 0.8, 2.6, -0.1, 0.7, 0.55, 0.2, 1.0, "ppt", listOf("a b _ c", "a a b c", "a _ b c"))
        PLAYFUL -> Profile(1.2, 3.0, tags(0.4, 1.0, 0.2, 0.5, 1.2, 0.8), 1.2, 0.5, 0.3, 1.2, 1.0, 0.3, 0.6, "zlpa", listOf("a ae b c", "a _ a+ c", "a a+ b c", "a b a c"))
        CALL_RESPONSE -> Profile(1.1, 2.7, tags(1.1, 0.5, 0.3, 0.5, 0.7, 0.9), 0.9, 0.9, 0.3, 0.9, 0.9, 0.3, 0.88, "fatr", listOf("a _ a+ _", "a _ b c", "a ae b _", "a _ b _"))
        AMBIENT_TONES -> Profile(0.15, 0.6, tags(0.2, 0.1, 0.0, 0.0, 0.1, 1.0), 0.1, 0.3, 0.6, 1.4, 1.0, 0.0, 1.0, "f", listOf("a _ a _"))
    }

    /** A tune for dancing: short sequenced motifs, sixteenths thrown in, a run-up into nearly every phrase. */
    val simcha = Profile(1.7, 3.7, tags(0.9, 1.2, 0.1, 1.3, 0.8, 0.5), 1.6, 0.8, 0.0, 1.0, 1.0, 0.85, 0.8, "przal", listOf("a a b c", "a a+ b c", "a b a c", "a a+ a++ c", "a b a+ c"))
    /** Second and third parts climb: the same motif again and again, one step higher each time. */
    val climbing = listOf("a a+ a++ c", "a a+ a++ b", "a a+ b b+", "a b a+ c", "a a++ a+ c")

    private class Cell(val len: Double, val hits: List<Hit>, val tag: String)
    private val table: Map<Double, List<Cell>> by lazy {
        fun cells(len: Double, vararg spec: String) = spec.map { sp ->
            val body = sp.substringBefore('|').trim(); val tag = sp.substringAfter('|', "").trim()
            var x = 0.0
            val hits = ArrayList<Hit>()
            for (tok in body.split(" ")) {
                val rest = tok[0] == 'r'
                val d = when (val v = (if (rest) tok.drop(1) else tok)) { "3" -> 3.0; "T" -> 1 / 3.0; "U" -> 2 / 3.0; "S" -> 1 / 6.0; else -> v.toDouble() }
                if (!rest) hits.add(Hit(x, d)); x += d
            }
            check(abs(x - len) < 0.02) { "cell $sp lasts $x, not $len" }
            Cell(len, hits, tag + if (body[0] == 'r') "r" else "")
        }
        mapOf(
            1.0 to cells(1.0, "1", ".5 .5|u", ".75 .25|d", "r.5 .5", ".25 .25 .5|x", ".5 .25 .25|x", ".25 .25 .25 .25|xu", ".25 .5 .25|sx", "T T T|t", "U T|t"),
            1.5 to cells(1.5, "1.5", "1 .5", ".5 .5 .5|u", ".75 .25 .5|d", ".5 1|s", "r.5 .5 .5", "r1 .5", ".5 .25 .25 .5|x", "1 .25 .25|x", ".25 .25 .25 .25 .25 .25|xu"),
            2.0 to cells(
                2.0, "2", "1 1", "1.5 .5", "1 .5 .5", ".5 .5 1", ".5 .5 .5 .5|u", "r.5 .5 1", "r.5 .5 .5 .5|u", "r1 1", "r1 .5 .5", ".5 1.5|s", ".5 1 .5|s", "r.5 1.5|s", "r.5 1 .5|s", ".75 .25 1|d", "1 .75 .25|d",
                ".75 .25 .75 .25|d", "1.5 .25 .25|x", ".25 .25 .5 1|x", "1 .25 .25 .5|x", ".5 .25 .25 .5 .5|x", ".25 .25 .25 .25 1|x", ".5 .5 .25 .25 .5|x", ".25 .25 .25 .25 .25 .25 .25 .25|xu", ".75 .75 .5|s", "r.5 .75 .75|s", ".75 .5 .75|s",
                "1.75 .25|d", "1.25 .25 .5|d", ".5 .5 .75 .25|d", "r.75 .25 1|d", "r.5 .5 .75 .25|d", "1 .5 .25 .25|x", "T T T 1|t", "1 T T T|t", "U T U T|t", "r1 T T T|t", "U T 1|t",
            ),
            3.0 to cells(
                3.0, "3", "2 1", "1 1 1", "1 2", "1.5 .5 1", "2 .5 .5", "1 .5 .5 1", "r1 1 1", ".5 .5 1 1", "1 1 .5 .5", ".5 .5 .5 .5 1|u", ".5 .5 .5 .5 .5 .5|u", "1 .5 .5 .5 .5|u", "1.5 1.5|s", "r.5 .5 1 1", "r1 .5 .5 .5 .5|u",
                "1.5 .25 .25 1|x", "1 .75 .25 1|d", "2.5 .25 .25|x", "1.75 .25 1|d", "2 .75 .25|d", "1 1.5 .5|d", ".75 .25 1 1|d", ".5 1 .5 1|s", "1.5 .5 .5 .5", ".25 .25 .25 .25 1 1|x", "1 1 T T T|t", "2.5 .5", "r2 1",
            ),
        )
    }

    /** The tune speaks the groove's language: syncopated over Latin and urban rhythms, triplets over swing, square over marches. */
    private fun accent(g: Groove, tag: Char): Double = when (tag) {
        's' -> when (g.id) {
            RhythmId.BOSSA, RhythmId.SAMBA, RhythmId.SON_CLAVE, RhythmId.CHA_CHA, RhythmId.AFROBEAT, RhythmId.REGGAE_ONE_DROP, RhythmId.FUNK, RhythmId.SOUL, RhythmId.HOUSE, RhythmId.DEEP_HOUSE, RhythmId.TANGO, RhythmId.RUMBA_FLAMENCA, RhythmId.RUMBA_BOLERO -> 4.0
            RhythmId.SWING, RhythmId.JAZZ_WALTZ, RhythmId.LOFI_SWUNG, RhythmId.HIPHOP_CHILL, RhythmId.POP_STRAIGHT, RhythmId.DISCO, RhythmId.SYRTOS, RhythmId.YEMENITE_STEP, RhythmId.BULGAR -> 2.0
            RhythmId.MARCH, RhythmId.WALTZ, RhythmId.POLKA, RhythmId.NONE, RhythmId.NONE_3, RhythmId.HASIDIC_WALTZ, RhythmId.TAIKO_SLOW -> 0.4
            else -> 1.0
        }
        't' -> when (g.id) { RhythmId.SWING, RhythmId.SWING_BALLAD, RhythmId.SHUFFLE, RhythmId.JAZZ_WALTZ -> 2.0; RhythmId.HOUSE, RhythmId.SYNTHWAVE, RhythmId.FUNK, RhythmId.POLKA, RhythmId.SAMBA -> 0.1; else -> 1.0 }
        'd' -> when (g.id) { RhythmId.TANGO, RhythmId.MARCH, RhythmId.HASAPIKO, RhythmId.HORA, RhythmId.NIGUN_WALK, RhythmId.KIDS_BOUNCE -> 1.8; RhythmId.SWING, RhythmId.SHUFFLE, RhythmId.BOSSA, RhythmId.SWING_BALLAD, RhythmId.LOFI_SWUNG -> 0.15; else -> 1.0 }
        else -> 1.0
    }

    /** Fills one metric group with a rhythm cell near the wanted density. */
    private fun group(g: Groove, len: Double, perQuarter: Double, p: Profile, rng: Rng): List<Hit> {
        val cells = table[len] ?: return listOf(Hit(0.0, len))
        val w = FloatArray(cells.size) { i ->
            val c = cells[i]
            var x = exp(-Math.pow((c.hits.size / len - perQuarter) / 0.42, 2.0))
            for (t in c.tag) x *= (p.tags[t] ?: 1.0) * accent(g, t)
            (x + 1e-7).toFloat()
        }
        return cells[rng.weighted(w)].hits
    }

    /** Metric groups between two positions of the section, with neighbouring single beats joined into pairs. */
    fun segments(g: Groove, from: Double, to: Double): List<Pair<Double, Double>> {
        val out = ArrayList<Pair<Double, Double>>()
        var bar = Math.floor(from / g.barQ + 1e-6) * g.barQ
        while (bar < to - 1e-6) {
            var i = 0
            while (i < g.groups.size) {
                var len = g.groups[i]
                val st = bar + g.starts[i]
                if (len == 1.0 && i + 1 < g.groups.size && g.groups[i + 1] == 1.0) { len = 2.0; i++ }
                val a = maxOf(st, from); val b = minOf(st + len, to)
                if (b - a > 1e-6) out.add(a to b)
                i++
            }
            bar += g.barQ
        }
        return out
    }

    fun rhythm(g: Groove, from: Double, to: Double, perQuarter: Double, p: Profile, rng: Rng): List<Hit> {
        val out = ArrayList<Hit>()
        for ((a, b) in segments(g, from, to)) for (h in group(g, b - a, perQuarter, p, rng)) out.add(Hit(a - from + h.at, h.dur))
        // Low density: let notes sing across the group boundary instead of re-striking on every one.
        var i = 0
        while (i < out.size - 1) {
            if (out.size > 1 && abs(out[i].at + out[i].dur - out[i + 1].at) < 1e-6 && out[i].dur >= 1 && out[i + 1].dur >= 1 && rng.chance((0.75 - perQuarter * 0.6).coerceIn(0.0, 0.6).toFloat())) {
                out[i] = Hit(out[i].at, out[i].dur + out[i + 1].dur); out.removeAt(i + 1)
            } else i++
        }
        if (out.isEmpty()) out.add(Hit(0.0, to - from))
        return out
    }

    /** a arch, f fall, r rise, l leap then steps back, t turn round a note, z zigzag, p repeated notes. */
    fun shape(kind: Char, n: Int, rng: Rng): IntArray {
        val s = IntArray(n)
        if (n <= 1) return s
        val dir = if (rng.chance(0.5f)) 1 else -1
        when (kind) {
            'a' -> { val top = 1 + rng.nextInt(maxOf(1, n - 1)); val inc = if (n <= 4 && rng.chance(0.5f)) 2 else 1; for (i in 1 until n) s[i] = s[i - 1] + if (i <= top) inc else -1 }
            'f' -> for (i in 1 until n) s[i] = s[i - 1] - (if (n <= 3 && rng.chance(0.4f)) 2 else 1)
            'r' -> for (i in 1 until n) s[i] = s[i - 1] + (if (n <= 3 && rng.chance(0.4f)) 2 else 1)
            'l' -> { s[1] = rng.range(2, 5); for (i in 2 until n) s[i] = s[i - 1] - 1 }
            't' -> { val o = intArrayOf(0, 1, 0, -1, 0, 1, 2, 1); for (i in 1 until n) s[i] = o[i % 8] * dir }
            'z' -> for (i in 1 until n) s[i] = s[i - 1] + (if (i % 2 == 1) 2 else -1) * dir
            'p' -> { val hold = 1 + rng.nextInt(minOf(n - 1, 3)); for (i in 1 until n) s[i] = if (i <= hold) 0 else s[i - 1] + dir }
        }
        return s
    }

    fun motif(g: Groove, from: Double, to: Double, perQuarter: Double, p: Profile, rng: Rng): Motif {
        val h = rhythm(g, from, to, perQuarter, p, rng)
        return Motif(h, shape(p.shapes[rng.nextInt(p.shapes.length)], h.size, rng))
    }
}
