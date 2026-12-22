package com.storescore.engine.compose

import com.storescore.engine.model.HarmonyId
import com.storescore.engine.model.ScaleId
import kotlin.math.abs

internal fun mod(a: Int, b: Int) = Math.floorMod(a, b)
internal fun lerp(a: Double, b: Double, t: Double) = a + (b - a) * t

/** How harmony may be built on a scale. Quarter tones get no triads at all; pentatonic-type scales get stacks of their own notes. */
internal enum class HarmonicWorld { TRIADIC, STACKED, MONODIC }

internal val ScaleId.hasQuarterTones: Boolean get() = cents.any { it % 100 != 0 } || descending.any { it % 100 != 0 }

internal fun harmonicWorld(h: HarmonyId, s: ScaleId): HarmonicWorld = when {
    h == HarmonyId.MAQAM || h == HarmonyId.MODAL_DRONE -> HarmonicWorld.MONODIC
    s.maqam && s.hasQuarterTones -> HarmonicWorld.MONODIC
    s == ScaleId.HIRAJOSHI || s == ScaleId.IN_SCALE || s == ScaleId.PELOG_LIKE || s == ScaleId.WHOLE_TONE -> HarmonicWorld.STACKED
    else -> HarmonicWorld.TRIADIC
}

/** Chord roots and tones are cents, so the same type carries Western chords and maqam drones. [root] and [bass] are relative to the tonic. */
internal class Chord(val sym: String, val root: Int, val tones: IntArray, val bass: Int = root) {
    val pcs: IntArray = tones.map { mod(root + it, 1200) }.distinct().toIntArray()
    fun has(centsPc: Int): Boolean = pcs.any { val d = abs(it - mod(centsPc, 1200)); d < 25 || d > 1175 }
    val third: Int? get() = tones.firstOrNull { it in 270..430 }
    val seventh: Int? get() = tones.firstOrNull { it in 880..1130 }
    val dominant: Boolean get() = tones.contains(400) && tones.contains(1000)
    fun withBass(b: Int) = Chord(sym, root, tones, b)
    override fun toString() = sym
}

/** A scale placed on a tonic. Notes are addressed by step: 0 is the tonic itself, size is the octave above it. */
internal class Mode(val scale: ScaleId, val tonic: Double) {
    private val up = scale.cents
    private val down = scale.descending
    val size = up.size
    private val blue = scale == ScaleId.BLUES || scale == ScaleId.MINOR_PENTATONIC
    private var cacheKey: Chord? = null
    private var cacheVal: IntArray = IntArray(size)

    fun degree(step: Int) = mod(step, size)
    fun inScale(pc: Int) = up.any { abs(it - pc) < 25 } || down.any { abs(it - pc) < 25 }

    /**
     * Chromatic adjustment of each degree under [chord]: over V7 in minor the seventh degree is raised, over iv in major the sixth is lowered.
     * One degree per foreign chord tone, never the tonic, so the tune always has a full scale to walk on.
     */
    private fun alterations(chord: Chord): IntArray {
        if (chord === cacheKey) return cacheVal
        val out = IntArray(size)
        if (!blue) for (t in chord.tones) {
            val pc = mod(chord.root + t, 1200)
            if (inScale(pc)) continue
            val raise = t == 400 || t == 1100 || t == 600 || t == 800
            for (dir in if (raise) intArrayOf(100, -100) else intArrayOf(-100, 100)) {
                val d = up.indices.firstOrNull { it != 0 && out[it] == 0 && up[it] + dir == pc && !chord.has(up[it]) }
                if (d != null) { out[d] = dir; break }
            }
        }
        cacheVal = out; cacheKey = chord
        return out
    }

    fun cents(step: Int, chord: Chord? = null, falling: Boolean = false): Int {
        val d = degree(step)
        val alt = if (chord == null) 0 else alterations(chord)[d]
        val base = if (falling && alt == 0 && !(chord != null && chord.has(up[d]) && !chord.has(down[d]))) down[d] else up[d]
        return Math.floorDiv(step, size) * 1200 + base + alt
    }

    fun pitch(step: Int, chord: Chord? = null, falling: Boolean = false): Double = tonic + cents(step, chord, falling) / 100.0

    fun nearestStep(pitch: Double): Int {
        val guess = Math.floor((pitch - tonic) / 12.0 * size).toInt()
        return (guess - 2..guess + 2).minByOrNull { abs(pitch(it) - pitch) }!!
    }

    fun centsOf(pitch: Double): Int = Math.round((pitch - tonic) * 100).toInt()
}

/** Roman numeral reader: b/# accidental, numeral (case gives quality), suffix, optional ^3/^5/^7 inversion, optional /target for applied chords. */
internal object Roman {
    private val base = mapOf("I" to 0, "II" to 200, "III" to 400, "IV" to 500, "V" to 700, "VI" to 900, "VII" to 1100)
    private val re = Regex("^([b#]?)(VII|VI|V|IV|III|II|I|vii|vi|v|iv|iii|ii|i)([^/^]*)(?:\\^([357]))?(?:/(.+))?$")

    fun parse(sym: String): Chord {
        val m = requireNotNull(re.matchEntire(sym)) { "bad chord $sym" }
        val (acc, num, suffix, inv, target) = m.destructured
        var root = base.getValue(num.uppercase()) + (if (acc == "b") -100 else if (acc == "#") 100 else 0)
        if (target.isNotEmpty()) root += parse(target).root
        val major = num[0].isUpperCase()
        val tones = when (suffix) {
            "" -> if (major) intArrayOf(0, 400, 700) else intArrayOf(0, 300, 700)
            "7" -> if (major) intArrayOf(0, 400, 700, 1000) else intArrayOf(0, 300, 700, 1000)
            "M7" -> if (major) intArrayOf(0, 400, 700, 1100) else intArrayOf(0, 300, 700, 1100)
            "6" -> if (major) intArrayOf(0, 400, 700, 900) else intArrayOf(0, 300, 700, 900)
            "9" -> if (major) intArrayOf(0, 400, 700, 1000, 200) else intArrayOf(0, 300, 700, 1000, 200)
            "M9" -> intArrayOf(0, 400, 700, 1100, 200)
            "a9" -> if (major) intArrayOf(0, 400, 700, 200) else intArrayOf(0, 300, 700, 200)
            "7b9" -> intArrayOf(0, 400, 700, 1000, 100)
            "13" -> intArrayOf(0, 400, 700, 1000, 900)
            "9#11" -> intArrayOf(0, 400, 700, 1000, 200, 600)
            "7s" -> intArrayOf(0, 500, 700, 1000)
            "s4" -> intArrayOf(0, 500, 700)
            "s2" -> intArrayOf(0, 200, 700)
            "o" -> intArrayOf(0, 300, 600)
            "o7" -> intArrayOf(0, 300, 600, 900)
            "h7" -> intArrayOf(0, 300, 600, 1000)
            "+" -> intArrayOf(0, 400, 800)
            "5" -> intArrayOf(0, 700)
            else -> error("bad suffix in $sym")
        }
        root = mod(root, 1200)
        val bass = when (inv) { "3" -> root + tones[1]; "5" -> root + tones[2]; "7" -> root + tones[3]; else -> root }
        return Chord(sym, root, tones, mod(bass, 1200))
    }
}

/** Chooses chord voicings that move as little as possible, keep out of the mud, and avoid parallel fifths and octaves against the bass. */
internal class Voicer(private val tonic: Double, private val lo: Double, private val hi: Double, private val strict: Boolean, private val open: Boolean = false) {
    private var prev: DoubleArray? = null
    private var prevBass = 0

    fun next(chord: Chord, voices: Int, rootless: Boolean, /** Lowered while a tune hangs low. */ hi: Double = this.hi): DoubleArray {
        if (voices > 2) { val v = find(chord, voices, rootless, hi); return if (v != null) keep(v, chord) else next(chord, voices - 1, rootless, hi) }
        return keep(find(chord, voices, rootless, hi) ?: DoubleArray(1) { val x = tonic + mod(chord.root + (chord.third ?: 0), 1200) / 100.0; val near = prev?.average() ?: ((lo + hi) / 2); (-4..5).map { x + 12 * it }.filter { it in lo - 0.01..maxOf(hi, lo + 12) }.minBy { abs(it - near) } }, chord)
    }

    private fun keep(v: DoubleArray, chord: Chord): DoubleArray { prev = v; prevBass = chord.bass; return v }

    private fun find(chord: Chord, voices: Int, rootless: Boolean, hi: Double): DoubleArray? {
        var tones = chord.tones.toList()
        if (rootless && tones.size >= 4) tones = tones.filter { it != 0 }
        // With more tones than voices, the fifth goes first, then the root: third, seventh and colour name the chord.
        while (tones.size > voices) tones = when {
            700 in tones && tones.size > 2 -> tones - 700
            0 in tones && tones.size > 2 -> tones - 0
            else -> tones.dropLast(1)
        }
        val first = search(chord, tones, voices, hi)
        // A ninth that only fits as a semitone in the middle of the chord is not worth its colour: plain third, fifth and seventh then.
        val plain = chord.tones.filter { it in 270..500 || it in 600..800 || it in 880..1130 }
        if (chord.tones.size < 5 || voices != 3 || plain.size != 3 || plain == tones) return first?.first
        val second = search(chord, plain, voices, hi)
        return if (second != null && (first == null || second.second + 0.6 < first.second)) second.first else first?.first
    }

    private fun search(chord: Chord, tones: List<Int>, voices: Int, hi: Double): Pair<DoubleArray, Double>? {
        val pcs = tones.map { mod(chord.root + it, 1200) / 100.0 }.distinct()
        val centre = (lo + hi) / 2
        var best: DoubleArray? = null
        var bestCost = Double.MAX_VALUE
        for (first in pcs.indices) {
            var base = tonic + pcs[first]
            while (base - 12 >= lo) base -= 12
            while (base < lo) base += 12
            while (base <= hi - 3) {
                for (drop in 0..1) {
                    val v = stack(base, pcs, first, voices, drop == 1, hi) ?: continue
                    val c = cost(v, chord, centre)
                    if (c < bestCost) { bestCost = c; best = v }
                }
                base += 12
            }
        }
        return best?.let { it to bestCost }
    }

    private fun stack(base: Double, pcs: List<Double>, first: Int, voices: Int, spread: Boolean, hi: Double): DoubleArray? {
        val sorted = pcs.map { mod(((it - pcs[first]) * 100).toInt(), 1200) / 100.0 }.sorted()
        val out = ArrayList<Double>()
        var i = 0
        while (out.size < voices) { out.add(base + sorted[i % sorted.size] + 12 * (i / sorted.size)); i++ }
        if (spread) { if (voices < 3) return null; out[1] = out[1] + 12; out.sort() }
        if (out.last() > hi + 0.01) return null
        return out.toDoubleArray()
    }

    private fun cost(v: DoubleArray, chord: Chord, centre: Double): Double {
        var c = abs(v.average() - centre) * 0.18
        for (i in 1 until v.size) {
            val gap = v[i] - v[i - 1]
            if (v[i - 1] < 48 && gap < 4.9) c += 5.0
            if (v[i - 1] < 52 && gap < 2.9) c += 3.0
            if (gap < 1.6) c += if (i == v.size - 1) 2.5 else if (i == 1 && v[0] < 57) 2.2 else 0.8
            if (open && gap < 2.6) c += 0.8
            if (gap > 12.5) c += 2.0
            // Three neighbours in a row are a cluster; the ninth wants air on one side.
            if (i > 1 && gap < 2.6 && v[i - 1] - v[i - 2] < 2.6) c += 4.0
        }
        val p = prev ?: return c
        if (p.size == v.size) for (i in v.indices) { val d = abs(v[i] - p[i]); c += if (d < 0.1) 0.0 else 0.5 + d * 0.55 }
        else c += abs(v.last() - p.last()) + abs(v[0] - p[0])
        val topMove = v.last() - p.last()
        if (strict && abs(topMove) > 0.1 && chord.bass != prevBass) {
            val before = mod(((p.last() - tonic) * 100).toInt() - prevBass, 1200)
            val after = mod(((v.last() - tonic) * 100).toInt() - chord.bass, 1200)
            if (before == after && (after == 0 || after == 700)) c += 14.0
        }
        return c
    }
}

/** Moves a pitch by octaves into the range, or as close as it gets. */
internal fun fold(p: Double, lo: Double, hi: Double): Double {
    var x = p
    while (x < lo) x += 12
    while (x > hi) x -= 12
    return if (x < lo && lo - x > x + 12 - hi) x + 12 else x
}

/** A list of goal degrees that is never empty. */
internal fun IntArray.orTonic(): IntArray = if (isEmpty()) intArrayOf(0) else this
