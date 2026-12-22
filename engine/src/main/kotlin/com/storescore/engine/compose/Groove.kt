package com.storescore.engine.compose

import com.storescore.engine.model.DrumSound
import com.storescore.engine.model.DrumSound.*
import com.storescore.engine.model.RhythmId

/** One drum voice over one bar: velocity digits 0..9 on a grid of sixteenths. */
internal class DrumLine(val sound: DrumSound, val hits: IntArray)
internal class DrumPattern(val lines: List<DrumLine>)

internal enum class Feel { ACOUSTIC, LAID_BACK, TIGHT, DANCE }

/**
 * Everything a rhythm family means to the band: the drum language ([a] basic, [b] and [c] variations, [fill]), a second percussion layer,
 * the chord accents ([comp]), how the bar divides ([groups], in quarters), and where notes sit in time.
 */
internal class Groove(
    val id: RhythmId, val a: DrumPattern, val b: DrumPattern, val c: DrumPattern, val fill: DrumPattern, val perc: DrumPattern,
    val comp: IntArray, val groups: DoubleArray, val feel: Feel, val swing16: Boolean, val minSwing: Double,
    /** How late the backbeat sits, seconds. */
    val drag: Double,
) {
    val barQ = id.beats * 4.0 / id.unit
    val steps = Math.round(barQ * 4).toInt()
    val compound = id.unit == 8 && groups.all { it == 1.5 }
    /** Quarters per metronome beat: dotted quarters in 6/8 and 12/8, quarters everywhere else including the uneven eighth meters. */
    val beatQ = if (compound) 1.5 else 1.0
    val starts = DoubleArray(groups.size).also { var x = 0.0; for (i in groups.indices) { it[i] = x; x += groups[i] } }
    /** Group boundary nearest the middle of the bar, where a second chord may enter. */
    val split: Double = if (groups.size == 1) (if (barQ == 3.0) 2.0 else barQ / 2) else starts.drop(1).minByOrNull { Math.abs(it - barQ / 2) }!!

    fun strength(qInBar: Double): Double {
        if (qInBar < 1e-6) return 1.0
        for (i in 1 until starts.size) if (Math.abs(starts[i] - qInBar) < 1e-6) return if (Math.abs(qInBar - split) < 1e-6) 0.85 else 0.75
        val f = qInBar - Math.floor(qInBar + 1e-6)
        val unit = if (id.unit == 8) 0.5 else 1.0
        if (id.unit != 8 && f < 1e-6) return 0.6
        val h = qInBar / 0.5 - Math.floor(qInBar / 0.5 + 1e-6)
        return if (h < 1e-6) (if (unit == 0.5) 0.4 else 0.3) else 0.15
    }

    /** Applies swing or compound lilt to a position in quarters from the bar line grid. */
    fun warp(q: Double, swing: Double): Double {
        if (swing < 0.01) return q
        val bar = Math.floor(q / barQ + 1e-9)
        val x = q - bar * barQ
        var g = starts.size - 1
        while (g > 0 && starts[g] > x + 1e-9) g--
        val p = x - starts[g]
        if (groups[g] == 1.5) { // lilt: long first eighth, short second
            val e = p / 0.5
            val k = swing * 0.16
            val w = if (e <= 1) e * (1 + k) else if (e <= 2) (1 + k) + (e - 1) * (1 - k * 1.4) else (2 - 0.4 * k) + (e - 2) * (1 + 0.4 * k)
            return bar * barQ + starts[g] + w * 0.5
        }
        val unit = if (swing16) 0.5 else 1.0
        val n = Math.floor(p / unit + 1e-9)
        val f = p / unit - n
        // Written triplets are already where they belong.
        val tri = Math.abs(f * 3 - Math.round(f * 3)) < 0.02 && Math.abs(f - Math.round(f)) > 0.02
        if (tri) return q
        val mid = 0.5 + swing / 6
        val w = if (f <= 0.5) f / 0.5 * mid else mid + (f - 0.5) / 0.5 * (1 - mid)
        return bar * barQ + starts[g] + (n + w) * unit
    }
}

internal object Grooves {
    private val codes: Map<String, DrumSound> = mapOf(
        "K" to KICK, "k" to KICK_SOFT, "S" to SNARE, "g" to SNARE_GHOST, "R" to RIM, "C" to CLAP, "bt" to BRUSH_TAP, "bs" to BRUSH_SWEEP,
        "h" to HAT_CLOSED, "o" to HAT_OPEN, "p" to HAT_PEDAL, "r" to RIDE, "rb" to RIDE_BELL, "cr" to CRASH, "t1" to TOM_LOW, "t2" to TOM_MID, "t3" to TOM_HIGH,
        "sh" to SHAKER, "tb" to TAMBOURINE, "cb" to COWBELL, "cl" to CLAVE, "wb" to WOODBLOCK, "tr" to TRIANGLE, "c1" to CONGA_LOW, "c2" to CONGA_HIGH, "c3" to CONGA_SLAP,
        "b1" to BONGO_LOW, "b2" to BONGO_HIGH, "gu" to GUIRO, "xb" to CAJON_BASS, "xs" to CAJON_SLAP, "sb" to SLEIGH_BELLS,
        "D" to DUM, "T" to TEK, "ka" to KA, "Q" to SAK, "RL" to ROLL, "J" to RIQ_JINGLE, "dd" to DAF_DUM, "dr" to DAF_RING, "bd" to BENDIR_DUM, "bk" to BENDIR_TAK,
        "sg" to SAGAT, "vd" to DAVUL_DUM, "vt" to DAVUL_TEK,
    )
    /** Stroke notation for hand drums: capital strokes are the skeleton, small ones the ornaments between them. */
    private val strokes: Map<Char, Pair<DrumSound, Int>> = mapOf(
        'D' to (DUM to 9), 'd' to (DUM to 5), 'T' to (TEK to 8), 't' to (TEK to 5), 'k' to (KA to 3), 'K' to (KA to 5), 'S' to (SAK to 8), 'R' to (ROLL to 5), 'J' to (RIQ_JINGLE to 6), 'j' to (RIQ_JINGLE to 3),
    )

    fun parse(text: String, steps: Int, inherit: DrumPattern? = null): DrumPattern {
        val lines = LinkedHashMap<DrumSound, IntArray>()
        inherit?.lines?.forEach { lines[it.sound] = it.hits }
        val fresh = HashSet<DrumSound>()
        fun put(s: DrumSound, i: Int, v: Int) {
            if (fresh.add(s)) lines[s] = IntArray(steps)
            lines.getValue(s)[i] = v
        }
        for (part in text.split(";")) {
            val t = part.trim(); if (t.isEmpty()) continue
            val code = t.substringBefore(' ')
            val body = t.substringAfter(' ').replace(" ", "")
            if (code.startsWith("-")) { if (code == "-E") listOf(DUM, TEK, KA, SAK, ROLL).forEach { lines.remove(it) } else lines.remove(codes.getValue(code.drop(1))); continue }
            require(body.length == steps) { "pattern '$t' has ${body.length} steps, needs $steps" }
            if (code == "E") {
                listOf(DUM, TEK, KA, SAK, ROLL).forEach { lines.remove(it) }
                body.forEachIndexed { i, c -> if (c != '.') strokes.getValue(c).let { put(it.first, i, it.second) } }
            } else {
                val s = requireNotNull(codes[code]) { "unknown drum code $code" }
                lines.remove(s); fresh.add(s); lines[s] = IntArray(steps)
                body.forEachIndexed { i, c -> if (c != '.') lines.getValue(s)[i] = c - '0' }
            }
        }
        return DrumPattern(lines.map { DrumLine(it.key, it.value) }.filter { l -> l.hits.any { it > 0 } })
    }

    class Spec(
        val a: String, val b: String, val c: String, val fill: String, val perc: String, val comp: String,
        val feel: Feel = Feel.ACOUSTIC, val swing16: Boolean = false, val minSwing: Double = 0.0, val drag: Double = 0.0,
    )

    private fun groupsOf(id: RhythmId): DoubleArray = when (id) {
        RhythmId.BULERIA -> doubleArrayOf(1.5, 1.5, 1.0, 1.0, 1.0)
        RhythmId.ZEIBEKIKO -> doubleArrayOf(2.0, 2.0, 2.0, 3.0)
        RhythmId.KALAMATIANO -> doubleArrayOf(1.5, 1.0, 1.0)
        RhythmId.SAMAI_THAQIL, RhythmId.CURCUNA -> doubleArrayOf(1.5, 1.0, 1.0, 1.5)
        RhythmId.KARSILAMA -> doubleArrayOf(1.0, 1.0, 1.0, 1.5)
        RhythmId.BULGAR -> doubleArrayOf(1.5, 1.5, 1.0)
        else -> when {
            id.unit == 8 && id.beats % 3 == 0 -> DoubleArray(id.beats / 3) { 1.5 }
            id.beats == 3 -> doubleArrayOf(3.0)
            else -> DoubleArray(id.beats / 2) { 2.0 }
        }
    }

    private val all: Map<RhythmId, Groove> by lazy {
        RhythmId.entries.associateWith { id ->
            val s = WesternRhythms.of(id) ?: DanceRhythms.of(id) ?: EasternRhythms.of(id) ?: error("no rhythm for $id")
            val steps = Math.round(id.beats * 16.0 / id.unit).toInt()
            val a = parse(s.a, steps)
            val comp = s.comp.replace(" ", "")
            require(comp.length == steps) { "comp of $id has ${comp.length} steps, needs $steps" }
            Groove(
                id, a, parse(s.b, steps, a), parse(s.c, steps, a), parse(s.fill, steps, a), parse(s.perc, steps),
                IntArray(steps) { if (comp[it] == '.') 0 else comp[it] - '0' }, groupsOf(id), s.feel, s.swing16, s.minSwing, s.drag,
            )
        }
    }

    fun of(id: RhythmId): Groove = all.getValue(id)
}
