package com.storescore.engine.recipe

import com.storescore.engine.model.*
import com.storescore.engine.model.ScaleId.*

/**
 * The scales that a style can move to and still be itself, with weights. Only asked when the listener has not chosen a scale.
 * Everything here is measured by the mood: a lament has no place in a dance.
 */
internal class Kinship(private val habits: Habits) {

    /** [tempered]: somebody plays an instrument that has no quarter tones in real life. */
    fun of(style: StyleSpec, energy: Float, tempered: Boolean): List<Pair<ScaleId, Float>> {
        val lively = energy > .55f || style.rhythm in DANCES
        val found = when {
            style.scale.maqam && (style.harmony == HarmonyId.MAQAM || style.harmony == HarmonyId.MODAL_DRONE) ->
                MAQAMAT.map { (s, calm, dance) -> s to (if (lively) dance else calm) * (if (FAMILIES.any { style.scale in it && s in it }) 1.5f else 1f) }
                    .filter { (s, _) -> !tempered || !s.quarterTones }
            style.category == StyleCategory.HASIDIC && style.harmony in SHTAYGER_HARMONY -> SHTAYGERS.map { (s, calm, dance) -> s to if (lively) dance else calm }
            // Elsewhere the arrangers of the catalog have shown which scales this harmony and this kind of music bear.
            else -> ScaleId.entries.filter { it != WHOLE_TONE && !(it.quarterTones && tempered) }.mapNotNull { s ->
                val inHarmony = habits.scalesByHarmony.of(style.harmony, s); val inCategory = habits.scales.of(style.category, s)
                if (inHarmony < .05f || inCategory < .015f) null else s to inHarmony + inCategory
            }
        }
        return found.filter { it.first != style.scale && it.second > 0f }
    }

    private companion object {
        val DANCES = setOf(RhythmId.MALFUF, RhythmId.AYOUB, RhythmId.SAIDI, RhythmId.KHALIJI, RhythmId.DABKE, RhythmId.HASIDIC_DANCE, RhythmId.HORA, RhythmId.BULGAR, RhythmId.KLEZMER_SHER)
        val SHTAYGER_HARMONY = setOf(HarmonyId.HASIDIC_MINOR, HarmonyId.HASIDIC_MAJOR, HarmonyId.HASIDIC_FREYGISH, HarmonyId.KLEZMER)

        /** Weight in calm and in lively music. Saba is the maqam of grief, Ajam the brightest. */
        val MAQAMAT = listOf(
            Triple(BAYATI, 1f, 1f), Triple(HUSAYNI, .7f, .7f), Triple(RAST, 1f, 1f), Triple(HIJAZ, 1f, .9f), Triple(NAHAWAND, 1f, .8f), Triple(KURD, .8f, .5f),
            Triple(SIKAH, .6f, .8f), Triple(HUZAM, .6f, .5f), Triple(AJAM, .4f, .9f), Triple(SABA, .6f, 0f), Triple(HIJAZ_KAR, .3f, .4f),
        )
        /** Maqamat that share their first jins or are the usual neighbours in a modulation. */
        val FAMILIES = listOf(setOf(BAYATI, HUSAYNI, SABA, KURD), setOf(RAST, SUZNAK, NAHAWAND, NIKRIZ), setOf(HIJAZ, HIJAZ_KAR, NAHAWAND), setOf(SIKAH, HUZAM, IRAQ, RAST), setOf(AJAM, NAHAWAND, KURD))
        val SHTAYGERS = listOf(
            Triple(MINOR, 1f, 1f), Triple(HARMONIC_MINOR, .8f, .8f), Triple(AHAVA_RABA, .9f, 1f), Triple(MI_SHEBERACH, .5f, .4f), Triple(MAGEN_AVOT, .5f, .1f),
            Triple(MAJOR, .6f, .9f), Triple(ADONAI_MALACH, .4f, .4f),
        )
    }
}

internal val ScaleId.quarterTones get() = maqam && cents.any { it % 100 != 0 }
