package com.storescore.engine.compose

import com.storescore.engine.model.Articulation
import com.storescore.engine.model.HarmonyId
import com.storescore.engine.model.HarmonyId.*
import com.storescore.engine.model.MelodyId
import com.storescore.engine.model.Role
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.model.StyleSpec
import kotlin.math.abs

/** Ornament dialects. The amount comes from the style; the vocabulary comes from the tradition. */
internal object Ornaments {
    enum class Dialect { NONE, EASTERN, JEWISH, CELTIC, BAROQUE, CLASSICAL, JAZZ, BLUES, FLAMENCO, SLIDING, POP }

    fun dialect(s: StyleSpec): Dialect = when {
        s.melody == MelodyId.AMBIENT_TONES || s.melody == MelodyId.MINIMAL_CELLS || s.melody == MelodyId.ARPEGGIO_TUNE -> Dialect.NONE
        s.harmony == MAQAM || (s.scale.maqam && s.scale.hasQuarterTones) -> Dialect.EASTERN
        s.melody == MelodyId.KLEZMER || s.melody == MelodyId.NIGUN || s.category == StyleCategory.HASIDIC -> Dialect.JEWISH
        s.melody == MelodyId.BEBOP -> Dialect.JAZZ
        s.melody == MelodyId.BLUES_LICKS -> Dialect.BLUES
        else -> byHarmony(s)
    }

    private fun byHarmony(s: StyleSpec): Dialect = when (s.harmony) {
        JAZZ_FUNCTIONAL, JAZZ_MODAL, BOSSA, LATIN_MONTUNO -> Dialect.JAZZ
        SOUL_7THS, GOSPEL, FUNK_VAMP, BLUES_12 -> Dialect.BLUES
        CLASSICAL_FUNCTIONAL, ROMANTIC, IMPRESSIONIST, ITALIAN, HOLIDAY -> Dialect.CLASSICAL
        BAROQUE_SEQUENCE -> Dialect.BAROQUE
        CELTIC, FOLK_SIMPLE, COUNTRY -> Dialect.CELTIC
        ANDALUSIAN, GREEK -> Dialect.FLAMENCO
        HASIDIC_MINOR, HASIDIC_FREYGISH, HASIDIC_MAJOR, KLEZMER -> Dialect.JEWISH
        MODAL_DRONE -> Dialect.SLIDING
        MAQAM -> Dialect.EASTERN
        POP_DIATONIC, POP_MINOR, LOFI_LOOP, REGGAE, CINEMATIC, SYNTHWAVE -> Dialect.POP
        AMBIENT_FLOAT, MINIMALIST, HOUSE_VAMP -> Dialect.NONE
    }

    fun apply(c: SectionContext, notes: List<Note>, voice: Voice): List<Note> {
        val d = dialect(c.style)
        val amount = c.style.ornament.toDouble() * (if (c.plan.still) 0.3 else 1.0)
        if (d == Dialect.NONE || notes.isEmpty()) return notes
        val rng = c.rng("ornaments")
        val out = ArrayList<Note>()
        val sec = 1 / c.qSec
        fun neighbour(n: Note, by: Int): Double {
            val s = c.mode.nearestStep(n.pitch)
            val chord = c.harmony.at(minOf(n.at, c.bodyQ - 0.01))
            return c.mode.pitch(s + by, chord, by > 0 && n.free)
        }
        /** The instrument needs to know the upper note, or it would shake a tempered whole tone across a quarter-tone mode. */
        fun trill(n: Note) {
            val up = neighbour(n, 1)
            if (up - n.pitch in 0.4..3.0) { n.art = Articulation.TRILL; n.glide = up }
        }
        /** Small notes taken out of the front of the main note, so the beat itself is never late. */
        fun front(n: Note, lenSec: Double, vararg pitches: Double) {
            val each = lenSec * sec
            if (n.dur < each * (pitches.size + 1.4)) return
            for ((i, p) in pitches.withIndex()) out.add(Note(n.role, n.at + i * each, each * 0.95, p, n.vel * (if (i == 0) 0.85 else 0.75), Articulation.LEGATO, free = n.free, shift = n.shift))
            n.at += pitches.size * each; n.dur -= pitches.size * each
        }
        for ((i, n) in notes.withIndex()) {
            val prev = notes.getOrNull(i - 1)
            val next = notes.getOrNull(i + 1)
            val long = n.dur * c.qSec
            val goingDown = next != null && next.pitch < n.pitch - 0.2 && next.at - (n.at + n.dur) < 0.3
            val fromAbove = prev != null && prev.pitch > n.pitch + 0.2
            val leapUp = prev != null && n.pitch - prev.pitch in 2.5..9.0 && n.at - (prev.at + prev.dur) < 0.3
            val roll = rng.nextDouble()
            val p = amount * (0.3 + 0.35 * minOf(1.0, long / 0.8))
            if (n.at >= c.bodyQ - 1e-6 || long < 0.16) { out.add(n); continue }
            // A long nigun tone is never left bare: it breaks at its end, and the voice leans into the next one.
            val sob = d == Dialect.JEWISH && c.groove.feel != Feel.DANCE && long > 0.9 && next != null && rng.chance((0.25 + 0.5 * amount).toFloat())
            if (sob && roll >= p) {
                val tail = 0.08 * sec
                n.dur -= tail * 1.6; out.add(n); out.add(Note(n.role, n.at + n.dur + tail * 0.2, tail, neighbour(n, 1), n.vel * 0.58, Articulation.STACCATO, free = n.free)); continue
            }
            if (roll < p) when (d) {
                Dialect.EASTERN -> when (rng.nextInt(5)) {
                    0 -> front(n, 0.075, neighbour(n, 1))
                    1 -> front(n, 0.07, n.pitch, neighbour(n, 1))
                    2 -> if (long > 0.55) front(n, 0.075, neighbour(n, 1), n.pitch, neighbour(n, -1)) else front(n, 0.07, neighbour(n, -1))
                    3 -> if (long > 0.7 && !voice.decays) trill(n) else if (voice.tremolo && long > 0.5) n.art = Articulation.TREMOLO
                    else -> if (!voice.decays && prev != null) n.glide = neighbour(n, if (fromAbove) 1 else -1)
                }
                // Krekhts: the note breaks upward for an instant, a sob rather than a trill.
                Dialect.JEWISH -> when (rng.nextInt(5)) {
                    0, 1 -> if (goingDown || long > 0.4) {
                        val tail = 0.07 * sec
                        if (n.dur > tail * 4) { n.dur -= tail * 1.5; out.add(n); out.add(Note(n.role, n.at + n.dur + tail * 0.2, tail, neighbour(n, 1), n.vel * 0.6, Articulation.STACCATO, free = n.free)); continue }
                    }
                    2 -> front(n, 0.07, neighbour(n, 1))
                    3 -> if (long > 0.6 && !voice.decays) trill(n) else front(n, 0.07, neighbour(n, -1))
                    else -> if (!voice.decays) n.glide = n.pitch - 1 else front(n, 0.065, n.pitch, neighbour(n, 1))
                }
                Dialect.CELTIC -> when {
                    prev != null && abs(prev.pitch - n.pitch) < 0.1 -> front(n, 0.05, neighbour(n, 2)) // cut separates repeated notes
                    long > 0.42 && rng.chance(0.5f) -> front(n, 0.085, n.pitch, neighbour(n, 1), n.pitch, neighbour(n, -1)) // roll
                    else -> front(n, 0.055, neighbour(n, 1))
                }
                Dialect.BAROQUE -> when {
                    long > 0.55 -> front(n, 0.085, neighbour(n, 1), n.pitch, neighbour(n, 1))
                    fromAbove -> front(n, 0.08, neighbour(n, 1), n.pitch, neighbour(n, 1))
                    else -> front(n, 0.075, n.pitch, neighbour(n, -1))
                }
                Dialect.CLASSICAL -> when {
                    long > 0.8 && c.style.harmony != HOLIDAY -> { // appoggiatura: a real leaning note, a third of the value
                        val lean = n.dur * 0.3
                        out.add(Note(n.role, n.at, lean, neighbour(n, 1), n.vel, Articulation.LEGATO)); n.at += lean; n.dur -= lean; n.vel *= 0.88
                    }
                    long > 0.5 -> front(n, 0.09, n.pitch, neighbour(n, 1), n.pitch, neighbour(n, -1))
                    else -> front(n, 0.07, neighbour(n, 1))
                }
                Dialect.JAZZ -> when {
                    c.style.melody == MelodyId.BEBOP && prev != null && long < 0.5 && n.at - 0.5 > prev.at + 0.4 -> { // enclosure: scale above, semitone below, then the target
                        val at = n.at - 0.5
                        if (prev.at + prev.dur > at) prev.dur = maxOf(0.15, at - prev.at)
                        out.add(Note(n.role, at, 0.24, neighbour(n, 1), n.vel * 0.85)); out.add(Note(n.role, at + 0.25, 0.24, n.pitch - 1, n.vel * 0.85))
                    }
                    voice.decays -> front(n, 0.055, n.pitch - 1)
                    else -> n.glide = n.pitch - 1
                }
                Dialect.BLUES -> { val third = c.mode.centsOf(n.pitch).let { mod(it, 1200) }; if (voice.decays) front(n, 0.06, n.pitch - 1) else n.glide = n.pitch - (if (third in 290..710) 1.0 else 2.0) }
                Dialect.FLAMENCO -> when {
                    long > 0.35 -> front(n, 0.065, n.pitch, neighbour(n, 1))
                    goingDown -> front(n, 0.06, neighbour(n, 1))
                    else -> if (voice.tremolo && long > 0.5) n.art = Articulation.TREMOLO
                }
                Dialect.SLIDING -> if (voice.decays) front(n, 0.06, neighbour(n, 1)) else n.glide = neighbour(n, if (fromAbove) 1 else -1)
                Dialect.POP -> if (leapUp && !voice.decays) n.glide = n.pitch - 1 else if (roll < p * 0.5) front(n, 0.06, neighbour(n, -1))
                Dialect.NONE -> {}
            }
            // Plucked eastern instruments keep a long note alive by tremolo, ornament or not.
            if (voice.tremolo && n.art == Articulation.NORMAL && long > 0.9 && (d == Dialect.EASTERN || d == Dialect.FLAMENCO)) n.art = Articulation.TREMOLO
            out.add(n)
        }
        out.sortBy { it.at }
        return out
    }
}
