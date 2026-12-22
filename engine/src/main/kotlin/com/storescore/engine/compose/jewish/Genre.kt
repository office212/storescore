package com.storescore.engine.compose.jewish

import com.storescore.engine.model.HarmonyId
import com.storescore.engine.model.MelodyId
import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.Rng
import com.storescore.engine.model.StyleSpec

/** A bar as the tune feels it: [units] grid steps, grouped as the feet group them. [barQ] is its length in quarters. */
internal class Meter(val units: Int, val barQ: Double, vararg val groups: Int) {
    val strong: BooleanArray = BooleanArray(units).also { var x = 0; for (g in groups) { it[x] = true; x += g } }
    val unitQ get() = barQ / units
    init { require(groups.sum() == units) }
}

internal enum class Mood { FREE, SLOW, WALK, DANCE, POP }

/**
 * The kinds of tune in the repertoire. Each has its own step, tempo behaviour and way of accompanying, so none of them is
 * another one played faster. [rate] is how many notes a second a singer or fiddler puts into it.
 */
internal enum class Genre(val mood: Mood, val rate: Double, /** How much a tune gathers speed from first to last round. */ val gather: Double = 0.0) {
    DVEYKES(Mood.SLOW, 1.55), SONG(Mood.SLOW, 2.0), TISH(Mood.WALK, 2.5, 0.03), MARCH(Mood.WALK, 2.9), WALTZ(Mood.WALK, 2.3), ZHOK(Mood.WALK, 2.9),
    RIKUD(Mood.DANCE, 4.4, 0.05), FREYLEKHS(Mood.DANCE, 5.4, 0.05), SHER(Mood.DANCE, 4.9, 0.02), BULGAR(Mood.DANCE, 4.7, 0.03), KHOSIDL(Mood.WALK, 3.2, 0.05), TERKISH(Mood.WALK, 3.4),
    HORA(Mood.DANCE, 3.6, 0.04), POLKA(Mood.DANCE, 4.6, 0.02), SIMCHA(Mood.POP, 3.4), POP(Mood.POP, 2.5), TANGO(Mood.WALK, 2.7), LADINO(Mood.WALK, 2.6),
    SEVEN(Mood.DANCE, 4.2, 0.02), STEP(Mood.WALK, 3.0), DOINA(Mood.FREE, 2.6), KHAZONES(Mood.FREE, 2.0), OTHER(Mood.WALK, 2.6);

    val klezmer get() = this == FREYLEKHS || this == SHER || this == BULGAR || this == KHOSIDL || this == TERKISH || this == ZHOK || this == DOINA

    companion object {
        fun meter(s: StyleSpec): Meter = when (s.rhythm) {
            RhythmId.HASIDIC_DANCE, RhythmId.KLEZMER_SHER, RhythmId.POLKA, RhythmId.MALFUF, RhythmId.AYOUB, RhythmId.KHALIJI -> Meter(8, 2.0, 4, 4)
            RhythmId.BULGAR -> Meter(8, 4.0, 3, 3, 2)
            RhythmId.KALAMATIANO -> Meter(7, 3.5, 3, 2, 2)
            RhythmId.SLOW_6_8, RhythmId.JIG, RhythmId.TARANTELLA -> Meter(6, 3.0, 3, 3)
            RhythmId.AFRO_6_8, RhythmId.BULERIA -> Meter(12, 6.0, 3, 3, 3, 3)
            RhythmId.KARSILAMA -> Meter(9, 4.5, 2, 2, 2, 3)
            RhythmId.CURCUNA, RhythmId.SAMAI_THAQIL -> Meter(10, 5.0, 3, 2, 2, 3)
            RhythmId.ZEIBEKIKO -> Meter(18, 9.0, 4, 4, 4, 6)
            RhythmId.CHIFTETELLI, RhythmId.MASMOUDI -> Meter(16, 8.0, 4, 4, 4, 4)
            else -> if (s.rhythm.beats == 3 && s.rhythm.unit == 4) Meter(6, 3.0, 2, 4) else Meter(8, 4.0, 4, 4)
        }

        private fun sung(s: StyleSpec) = s.melody == MelodyId.NIGUN || s.melody == MelodyId.LYRICAL || s.melody == MelodyId.SPARSE || s.melody == MelodyId.CHANT

        /** What a band would play for this recipe; several answers are right for some, so a set can hold different dances. */
        fun of(s: StyleSpec, rng: Rng, tune: Int): Genre {
            val old = s.harmony == HarmonyId.KLEZMER || s.melody == MelodyId.KLEZMER
            val x = rng.nextFloat()
            return when (s.rhythm) {
                RhythmId.RUBATO -> DVEYKES
                RhythmId.NONE, RhythmId.NONE_3 -> SONG
                RhythmId.NIGUN_WALK -> TISH
                RhythmId.HASIDIC_DANCE -> if (old && x < 0.7f) FREYLEKHS else RIKUD
                RhythmId.KLEZMER_SHER -> if (tune == 0 || x < 0.55f) SHER else FREYLEKHS
                RhythmId.BULGAR -> BULGAR
                RhythmId.POLKA -> POLKA
                RhythmId.MARCH -> MARCH
                RhythmId.HORA -> if (!old) HORA else if (x < 0.5f) KHOSIDL else if (x < 0.82f) TERKISH else HORA
                RhythmId.HASIDIC_WALTZ, RhythmId.WALTZ -> if (old && x < 0.6f) ZHOK else WALTZ
                RhythmId.DISCO, RhythmId.HOUSE, RhythmId.DEEP_HOUSE, RhythmId.SYNTHWAVE, RhythmId.FUNK -> SIMCHA
                RhythmId.POP_STRAIGHT, RhythmId.POP_HALFTIME, RhythmId.SOFT_BACKBEAT, RhythmId.SOUL, RhythmId.LOFI_SWUNG, RhythmId.HIPHOP_CHILL, RhythmId.DOWNTEMPO, RhythmId.SHUFFLE -> POP
                RhythmId.TANGO -> TANGO
                RhythmId.SLOW_6_8 -> LADINO
                RhythmId.KALAMATIANO -> SEVEN
                RhythmId.YEMENITE_STEP, RhythmId.FRAME_DRUM_SLOW, RhythmId.DABKE, RhythmId.FOLK_STOMP -> STEP
                else -> OTHER
            }
        }

        /** The free opening or centre of a piece without a beat: klezmer doina or cantorial recitative. Null when the style just sings. */
        fun free(s: StyleSpec): Genre? = when {
            s.rhythm != RhythmId.RUBATO -> null
            s.harmony == HarmonyId.MODAL_DRONE || s.melody == MelodyId.KLEZMER && s.harmony == HarmonyId.KLEZMER -> DOINA
            s.melody == MelodyId.TAQSIM || s.melody == MelodyId.ORNAMENTED -> KHAZONES
            else -> null
        }
    }
}
