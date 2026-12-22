package com.storescore.engine.compose

import com.storescore.engine.model.Rng
import com.storescore.engine.model.ScaleId
import com.storescore.engine.model.ScaleId.*

/**
 * Maqam behaviour: where modulations go, and how the tune travels (sayr).
 * Accompaniment on quarter tones is drone, octave, pure fifth or fourth, and doubling; there are no triads here on purpose.
 */
internal object Maqam {
    /** A related maqam whose tonic sits [shift] cents above the home tonic. */
    class Move(val to: ScaleId, val shift: Int)

    fun moves(from: ScaleId): List<Move> = when (from) {
        RAST -> listOf(Move(SUZNAK, 0), Move(NAHAWAND, 0), Move(BAYATI, 200), Move(HIJAZ, 700), Move(NIKRIZ, 0))
        SUZNAK -> listOf(Move(RAST, 0), Move(HIJAZ, 700), Move(NAHAWAND, 0))
        BAYATI -> listOf(Move(RAST, 500), Move(HIJAZ, 500), Move(NAHAWAND, 500), Move(HUSAYNI, 0), Move(SABA, 0))
        HUSAYNI -> listOf(Move(BAYATI, 0), Move(RAST, 500), Move(BAYATI, 700))
        SABA -> listOf(Move(HIJAZ, 300), Move(BAYATI, 0), Move(KURD, 0))
        HIJAZ -> listOf(Move(NAHAWAND, 500), Move(RAST, 500), Move(HIJAZ_KAR, 0), Move(BAYATI, 0))
        HIJAZ_KAR -> listOf(Move(NAHAWAND, 500), Move(KURD, 0), Move(HIJAZ, 700))
        NAHAWAND -> listOf(Move(HIJAZ, 700), Move(NIKRIZ, 0), Move(KURD, 700), Move(RAST, 0))
        KURD -> listOf(Move(NAHAWAND, 500), Move(BAYATI, 0), Move(HIJAZ_KAR, 0))
        AJAM -> listOf(Move(NAHAWAND, 0), Move(NAHAWAND, 900), Move(KURD, 400))
        SIKAH -> listOf(Move(RAST, -350), Move(HUZAM, 0), Move(BAYATI, -150))
        HUZAM -> listOf(Move(SIKAH, 0), Move(HIJAZ, 350), Move(RAST, -350))
        IRAQ -> listOf(Move(BAYATI, 350), Move(RAST, 150), Move(SIKAH, 500))
        NIKRIZ -> listOf(Move(NAHAWAND, 0), Move(HIJAZ, 200), Move(RAST, 0))
        // Modes outside the maqam system: parallel and relative colours that share most notes.
        MAJOR -> listOf(Move(MINOR, 900), Move(LYDIAN, 500), Move(MIXOLYDIAN, 700))
        MINOR, HARMONIC_MINOR -> listOf(Move(MAJOR, 300), Move(DORIAN, 500), Move(HARMONIC_MINOR, 700))
        MELODIC_MINOR -> listOf(Move(MAJOR, 300), Move(DORIAN, 0))
        DORIAN -> listOf(Move(MIXOLYDIAN, 500), Move(MINOR, 0), Move(DORIAN, 700))
        PHRYGIAN -> listOf(Move(PHRYGIAN_DOMINANT, 0), Move(MINOR, 500), Move(MAJOR, 800))
        LYDIAN -> listOf(Move(MAJOR, 0), Move(MAJOR, 700), Move(DORIAN, 900))
        MIXOLYDIAN -> listOf(Move(DORIAN, 700), Move(MAJOR, 0), Move(MAJOR, 500))
        MAJOR_PENTATONIC -> listOf(Move(MAJOR_PENTATONIC, 700), Move(MINOR_PENTATONIC, 900), Move(MAJOR_PENTATONIC, 500))
        MINOR_PENTATONIC -> listOf(Move(MAJOR_PENTATONIC, 300), Move(MINOR_PENTATONIC, 500), Move(DORIAN, 0))
        BLUES -> listOf(Move(BLUES, 500), Move(DORIAN, 0), Move(BLUES, 700))
        PHRYGIAN_DOMINANT, AHAVA_RABA -> listOf(Move(MINOR, 500), Move(MI_SHEBERACH, 500), Move(MAJOR, 800))
        DOUBLE_HARMONIC -> listOf(Move(HARMONIC_MINOR, 500), Move(PHRYGIAN_DOMINANT, 0))
        HIRAJOSHI -> listOf(Move(IN_SCALE, 700), Move(HIRAJOSHI, 500), Move(MINOR_PENTATONIC, 0))
        IN_SCALE -> listOf(Move(HIRAJOSHI, 500), Move(IN_SCALE, 700))
        PELOG_LIKE -> listOf(Move(PELOG_LIKE, 700), Move(PELOG_LIKE, 500))
        WHOLE_TONE -> listOf(Move(WHOLE_TONE, 100), Move(LYDIAN, 0))
        MI_SHEBERACH -> listOf(Move(AHAVA_RABA, 700), Move(MINOR, 0), Move(MAJOR, 700))
        ADONAI_MALACH -> listOf(Move(MAJOR, 0), Move(MAGEN_AVOT, 900), Move(MAJOR, 500))
        MAGEN_AVOT -> listOf(Move(MAJOR, 300), Move(AHAVA_RABA, 700), Move(MINOR, 0))
    }

    /** Traditional pitch of the tonic, as a pitch class that may be a quarter tone; null where any pitch will do. */
    fun homeTonic(scale: ScaleId, tonics: List<Int>, rng: Rng): Double? {
        val halfFlat = scale == SIKAH || scale == HUZAM || scale == IRAQ
        if (tonics.isNotEmpty()) {
            val t = tonics[rng.nextInt(tonics.size)]
            // The Sikah family stands on a half-flat note: E or E flat in the list both mean E half-flat.
            return if (!halfFlat) t.toDouble() else if (t == 3 || t == 10 || t == 8 || t == 1) t + 0.5 else (t + 11.5) % 12
        }
        return when (scale) {
            RAST, SUZNAK -> rng.pick(listOf(0.0, 0.0, 7.0, 5.0))
            BAYATI, HUSAYNI, SABA, HIJAZ -> rng.pick(listOf(2.0, 2.0, 7.0, 9.0))
            KURD -> rng.pick(listOf(2.0, 2.0, 9.0))
            NAHAWAND, NIKRIZ, HIJAZ_KAR -> rng.pick(listOf(0.0, 0.0, 7.0, 2.0))
            AJAM -> rng.pick(listOf(10.0, 0.0, 5.0))
            SIKAH, HUZAM -> 3.5
            IRAQ -> 10.5
            else -> null
        }
    }

    /**
     * A drone chord over [degree]: root, its pure fifth or else pure fourth if the scale owns it, and the octave.
     * In the Sikah family the tonic has no pure fifth in reach of the instruments, so the third below the ghammaz supports it instead.
     */
    fun dyad(scale: ScaleId, degree: Int): Chord {
        val c = scale.cents
        val root = c[mod(degree, c.size)]
        fun has(x: Int) = c.any { it == mod(x, 1200) }
        val tones = when {
            has(root + 700) -> intArrayOf(0, 700)
            has(root + 500) -> intArrayOf(0, 500)
            has(root + 350) -> intArrayOf(0, 350)
            else -> intArrayOf(0)
        }
        return Chord("dr$degree", root, tones)
    }

    /** Slots of drone roots for one phrase. The ground moves rarely and mostly to the ghammaz or the fourth, and is home for cadences. */
    fun ground(scale: ScaleId, rng: Rng, opening: Boolean, closing: Boolean, moving: Boolean): List<Chord> {
        val dom = scale.dominant
        val fourth = scale.cents.indexOfFirst { it == 500 }.let { if (it < 0) dom else it }
        val under = scale.size() - 1
        val t = dyad(scale, 0); val d = dyad(scale, dom); val f = dyad(scale, fourth); val s = dyad(scale, under)
        if (!moving) return listOf(t, t, if (closing || rng.chance(0.5f)) t else d, t)
        return when {
            closing -> rng.pick(listOf(listOf(t, d, s, t), listOf(d, f, t, t), listOf(f, t, s, t), listOf(t, t, s, t)))
            opening -> rng.pick(listOf(listOf(t, t, t, d), listOf(t, t, d, t), listOf(t, f, t, d)))
            else -> rng.pick(listOf(listOf(d, d, t, t), listOf(f, f, d, t), listOf(d, d, d, d), listOf(t, d, f, d)))
        }
    }

    private fun ScaleId.size() = cents.size

    /** Chords made of a pentatonic (or similar) scale's own steps, so nothing foreign ever sounds against the tune. */
    fun stack(scale: ScaleId, degree: Int, voices: Int): Chord {
        val c = scale.cents; val n = c.size
        fun at(i: Int) = Math.floorDiv(i, n) * 1200 + c[mod(i, n)]
        val root = at(degree)
        val tones = (0 until voices).map { at(degree + 2 * it) - root }.toIntArray()
        return Chord("st$degree", mod(root, 1200), tones)
    }
}
