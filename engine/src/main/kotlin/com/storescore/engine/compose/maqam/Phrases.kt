package com.storescore.engine.compose.maqam

/**
 * The idiom: how each jins is opened, dwelt in, questioned and closed. Figures are scale steps from the tonic of the jins; what makes them
 * Bayati or Saba is where they lean, what they circle and which way they fall, so every jins has its own. Rhythm comes later, from [Cells].
 * Written for this program out of common practice (openings from the tonic or up from the fourth below, falling sequences, cadences through
 * the second step and the note below); no figure is taken from a known piece.
 */
internal class Idiom(open: String, turn: String, ask: String, close: String) {
    private fun p(s: String) = s.trim().split("|").map { x -> x.trim().split(" ").map { it.toInt() }.toIntArray() }
    /** Openings: they set out the tonic and look towards the ghammaz. */
    val open = p(open)
    /** Middle motifs, good for sequences. */
    val turn = p(turn)
    /** Half cadences, resting on the ghammaz. */
    val ask = p(ask)
    /** Qaflat, ending on the tonic. */
    val close = p(close + "|2 1 0 0|1 0 -1 0 0|3 2 1 0 0|1 1 0 0|1 0 0 -1 0|0 0 -1 -1 0|2 1 1 0 0|3 2 2 1 1 0|0 1 0 0")
}

internal object Phrases {
    private val idioms: Map<Jins, Idiom> = mapOf(
        // Rast rises broadly from its tonic, often out of the fourth below, and closes from beneath through the half-flat seventh.
        Jins.RAST to Idiom(
            "0 1 2 3 4|0 -3 0 1 2|0 0 1 2 1 0|0 1 2 1 0 1|-3 -2 -1 0 1 2|0 2 1 0 -1 0|0 1 2 3 2 1 2|0 0 0 1 2|0 1 2 3 4 3 2|0 -1 0 1 2 1 2|0 1 0 -1 0 1 2 3|0 4 4 3 2|2 2 1 2 3 2|0 1 2 2 3 4|0 -1 -2 -3 0 1 2",
            "2 3 2 1|4 3 2 3|2 1 0 1|3 4 3 2 1|2 3 4 3 2|4 4 3 2 3|3 2 1 2|4 5 4 3|2 2 3 4 3 2|4 3 2 1 2 3|2 1 2 3 2|3 3 2 1 2|4 3 4 5 4 3 2|2 4 3 2 1 0|4 5 4 3 2 3",
            "2 3 4|3 4 5 4|2 3 4 5 4|4 5 4 3 4|0 1 2 3 4|6 5 4|5 6 5 4|1 2 3 4 3 4|2 3 2 3 4|4 3 2 3 4|7 6 5 4|5 5 4 3 4",
            "2 1 0|3 2 1 0|4 3 2 1 0|2 1 0 -1 0|-3 -2 -1 0|1 0 -1 -2 -1 0|2 3 2 1 0|1 2 1 0 -1 0|2 1 0 -1 -2 -1 0|3 2 1 2 1 0|2 1 0 -1 -2 -3 -1 0|4 3 2 1 0 -1 0|0 1 0 -1 0|3 2 3 2 1 0",
        ),
        // Bayati is spoken low: it leans on the second step, leaps to the fourth and slides back, touching the whole tone below.
        Jins.BAYATI to Idiom(
            "0 3 3 2 1 0|0 1 2 3|0 -1 0 1 2|0 1 2 1 0|0 3 2 1 0|2 2 1 0 1|3 3 2 1 2|0 0 1 2 3 2|-1 0 1 2 1 0|0 1 2 3 2 1 2|-3 0 0 1 2|0 2 1 0 -1 0|0 0 3 3 4 3 2|3 4 3 2 1 2 3|2 3 2 1 0 -1 0|0 1 0 -1 0 1 2 3",
            "2 1 0 1|3 2 1 2|2 3 2 1|3 4 3 2|1 2 1 0|4 3 2 3|3 3 2 1|2 2 3 2 1|3 4 3 2 1|2 1 2 3 2|4 3 4 3 2|3 2 3 4 3 2|1 0 1 2 1|4 4 3 2 1 2|3 2 1 0 1 2|2 3 4 3 2 1",
            "2 3|1 2 3|4 3|5 4 3|2 4 3|2 3 4 3|4 5 4 3|0 1 2 3|4 4 3 2 3|6 5 4 3|3 4 5 4 3|2 3 2 1 2 3|3 2 3 4 3|1 2 3 4 3",
            "2 1 0|3 2 1 0|2 1 0 -1 0|1 2 1 0|2 3 2 1 0|1 0 -1 0|0 2 1 0 -1 0|4 3 2 1 0|1 2 1 0 -1 0|3 2 1 2 1 0|2 1 2 1 0|3 4 3 2 1 0|2 1 0 -1 -2 -1 0|3 2 1 0 -1 0|2 2 1 1 0",
        ),
        // Sikah hovers around its own tonic, with the note a quarter tone below it, and rests a third above.
        Jins.SIKAH to Idiom(
            "0 1 2|0 -1 0 1 2|0 2 1 0|-2 -1 0|0 1 2 1 0|2 2 1 2 3 2|0 0 1 2 1 0|0 -1 0 1 0|-2 0 1 2|0 2 2 1 2 3 2|0 1 0 -1 0 1 2|2 3 2 1 0 -1 0|0 0 -1 0 1 2 1|0 1 2 3 2 1 2",
            "2 1 0 1|2 3 2 1|1 2 1 0|3 2 1 2|2 1 0 -1|4 3 2 1|2 2 1 0 1|3 4 3 2 1|2 3 4 3 2|1 0 -1 0 1|3 3 2 1 2|2 1 2 3 2 1",
            "1 2|0 1 2|3 2|4 3 2|2 3 2|0 1 2 3 2|3 4 3 2|2 1 2 3 2|5 4 3 2|2 3 4 3 2|1 2 3 2|2 2 3 4 3 2",
            "2 1 0|1 0 -1 0|2 1 0 -1 0|0 1 0 -1 0|1 2 1 0|2 3 2 1 0|2 1 0 -1 -2 -1 0|4 3 2 1 0|0 -1 -2 -1 0|3 2 1 0|1 2 1 0 -1 0|-2 -1 0|3 2 1 2 1 0 -1 0",
        ),
        // The wide step of Hijaz is walked, never leapt; the tune dwells on the third and fourth and pours down to the tonic.
        Jins.HIJAZ to Idiom(
            "0 1 2 3|0 1 2 1 0|0 -1 0 1 2|3 3 2 1 0|0 1 0 -1 0|2 3 2 1 0|0 0 1 2 3 2|3 2 1 2|0 1 2 3 4 3|0 2 1 0 -1 0|0 1 2 3 2 1 2|-1 0 1 2 1 0|3 4 3 2 1 0|0 3 3 2 1 0|2 2 3 2 1 2|0 0 1 0 1 2 3",
            "3 2 1 2|2 1 0 1|3 4 3 2|2 3 2 1|1 2 1 0|4 3 2 3|3 3 2 1|2 3 4 3 2|3 4 3 2 1|1 2 3 2 1|4 5 4 3 2|2 2 1 2 3|3 2 3 4 3 2|4 4 3 2 1 2|2 1 2 3 2 1",
            "2 3|1 2 3|4 3|5 4 3|2 3 4 3|0 1 2 3|2 1 2 3|4 5 4 3|3 2 3 4 3|6 5 4 3|2 3 2 3|3 4 5 4 3|1 2 3 4 3",
            "2 1 0|3 2 1 0|2 1 0 -1 0|1 0 -1 0|2 3 2 1 0|1 2 1 0|4 3 2 1 0|3 2 1 2 1 0|1 0 1 0 -1 0|2 1 0 1 0|3 4 3 2 1 0|2 1 0 -1 -2 -1 0|3 2 1 0 -1 0|1 1 0 -1 0",
        ),
        // Hijaz on both sides of the tonic: the tune turns around it from above and beneath.
        Jins.HIJAZ_KAR to Idiom(
            "0 1 0 -1 0|0 -1 0 1 2|0 1 2 3 2|3 2 1 0|0 -1 -2 -1 0|0 0 -1 0 1 0|2 1 0 -1 0|0 1 2 1 0 -1 0|-3 -2 -1 0 1|0 1 2 3 4|1 0 -1 0 1 2|0 1 2 2 3 2",
            "2 1 0 1|1 0 -1 0|3 2 1 2|0 -1 -2 -1|3 4 3 2|2 3 2 1|4 3 2 3|1 2 1 0|1 0 -1 -2|2 3 4 3 2|3 3 2 1 2|1 0 1 2 1",
            "2 3 4|1 2 3|4 3|5 4 3|2 3 4 3|3 4 5 4|0 1 2 3|4 5 4 3|2 1 2 3|6 5 4|3 4 3 2 3",
            "2 1 0|1 0 -1 0|3 2 1 0|2 1 0 -1 0|-2 -1 0|1 0 -1 -2 -1 0|-3 -2 -1 0|2 3 2 1 0|1 2 1 0|0 1 0 -1 0|4 3 2 1 0|2 1 0 -1 -2 -1 0|3 2 1 0 -1 0",
        ),
        // Saba cannot leave its third: it climbs to the narrow fourth and sinks again, and the fifth above only makes it sadder.
        Jins.SABA to Idiom(
            "0 1 2 3 2|2 2 3 2 1 2|0 1 2 1 0|2 3 2 1 0|0 -1 0 1 2|0 1 2 2 3 2|2 1 2 3 2|0 0 1 2 3 2 1|2 3 2 1 2 1 0|0 1 2|3 3 2 1 0 1|-1 0 1 2 3 2|2 2 1 0 1 2",
            "3 2 1 2|2 3 2 1|2 1 0 1|1 2 1 0|2 4 3 2|3 3 2 1 2|4 3 2 1|2 1 2 3 2|2 3 4 3 2|5 4 3 2 3|2 2 3 2 1|3 2 1 0 1 2",
            "1 2|3 2|0 1 2|2 3 2|1 2 3 2|4 3 2|2 1 2|5 4 3 2|2 4 3 2|3 4 3 2|2 3 2 1 2|0 1 2 3 2",
            "2 1 0|3 2 1 0|1 0 -1 0|2 1 0 -1 0|2 3 2 1 0|1 2 1 0|3 2 1 0 1 0|2 1 2 1 0|4 3 2 1 0|1 0 1 0|3 2 1 0 -1 0|2 3 2 1 0 -1 0|1 1 0 -1 0",
        ),
        // Nahawand sings long lines between tonic and fifth, with its raised seventh beneath.
        Jins.NAHAWAND to Idiom(
            "0 1 2 3 4|0 2 4 4 3 2|0 -1 0 1 2|4 3 2 1 0|0 1 2 1 0|4 4 5 4 3 2|0 4 3 2 3|-3 0 1 2|0 0 1 2 3 2|2 1 0 -1 0|4 5 4 3 4|0 1 2 3 2 1 0|2 3 4 3 2 1|0 2 1 0 -1 0 1|-3 0 0 1 2 1",
            "4 3 2 3|3 2 1 2|2 1 0 1|4 5 4 3|2 3 4 3|3 4 3 2 1|5 4 3 4|2 3 2 1|5 5 4 3 4|4 3 2 1 2 3|2 4 3 2 1|3 3 2 1 2|4 6 5 4 3|1 2 3 2 1",
            "2 3 4|3 4|5 4|4 5 4 3 4|6 5 4|3 4 5 4|0 2 4|1 2 3 4|4 3 2 3 4|7 6 5 4|2 3 4 5 4|5 6 5 4|4 3 4 5 4",
            "2 1 0|4 3 2 1 0|1 0 -1 0|2 1 0 -1 0|3 2 1 0|2 3 2 1 0|1 2 1 0 -1 0|4 2 1 0|0 2 1 0 -1 0|3 2 1 0 -1 0|2 1 -1 0|1 -1 0|4 3 2 1 -1 0|3 2 1 2 1 0",
        ),
        // Kurd falls: phrase after phrase comes down to the low second and settles.
        Jins.KURD to Idiom(
            "0 1 2 3|3 3 2 1 0|0 -1 0 1 0|0 1 2 1 0|0 3 2 1 0|2 3 2 1 0|0 0 1 2 3 2|3 4 3 2 1|0 2 1 0 -1 0|-1 0 1 2|3 2 1 2 1 0|0 1 2 3 4 3|0 3 3 4 3 2|2 2 1 0 -1 0",
            "2 1 0 1|3 2 1 2|4 3 2 3|2 3 2 1|1 0 -1 0|3 4 3 2|4 4 3 2 3|3 3 2 1 2|2 1 0 -1|1 2 1 0|5 4 3 4 3|2 3 4 3 2 1|3 2 1 0 1",
            "2 3|1 2 3|4 3|5 4 3|2 3 4 3|6 5 4 3|4 5 4 3|0 1 2 3|3 2 3 4 3|3 4 5 4 3|2 4 3",
            "2 1 0|3 2 1 0|1 0 -1 0|2 1 0 -1 0|1 2 1 0|2 3 2 1 0|4 3 2 1 0|1 0 1 0|-2 -1 0|3 2 1 0 -1 0|3 2 1 2 1 0|1 -1 0|2 2 1 0",
        ),
        Jins.AJAM to Idiom(
            "0 2 4 4|0 1 2 3 4|4 4 3 2 1 0|0 0 2 2 4|2 3 4 3 2|0 1 2 0|-3 0 0 1 2|4 5 4 3 2|0 2 1 0 -1 0|0 1 2 1 0|0 4 3 4 5 4|2 2 3 4|0 1 2 3 2 1 2|4 2 3 1 2 0",
            "4 3 2 3|2 3 4 3|3 2 1 2|4 5 4 3|2 1 0 1|3 4 3 2 1|4 4 3 2 3|5 4 3 4|2 4 3 2|3 3 2 1 2|4 3 2 1 2 3|2 3 2 1",
            "3 4|2 3 4|5 4|6 5 4|4 5 4 3 4|3 4 5 4|0 2 4|7 6 5 4|2 3 4 5 4|4 3 2 3 4|1 2 3 4|5 5 4 3 4",
            "2 1 0|4 3 2 1 0|1 0 -1 0|3 2 1 0|2 1 -1 0|2 3 2 1 0|1 2 -1 0|4 2 1 0|0 1 -1 0|2 1 0 -1 0|3 2 1 2 1 0|-3 -2 -1 0|1 2 1 0 -1 0",
        ),
        // Nikriz lives on its raised fourth and fifth and comes home through the Hijaz on its second step.
        Jins.NIKRIZ to Idiom(
            "0 1 2 3 4|4 3 2 1 0|4 4 3 2 3 4|0 1 2 1 0|0 4 4 3 2 1|0 0 1 2 3 4|4 5 4 3 2|0 -1 0 1 2|4 3 2 1 2|0 1 2 3 2 1 0|2 3 4 3 2 1|0 4 3 4 5 4",
            "4 3 2 3|3 2 1 2|4 5 4 3|2 1 0 1|3 4 3 2 1|4 3 2 1 2|4 4 3 2 1|2 3 4 3 2|5 4 3 4|3 2 1 0 1|2 3 2 1",
            "3 4|2 3 4|5 4|4 5 4 3 4|6 5 4|3 4 5 4|4 3 2 3 4|1 2 3 4|5 6 5 4|4 3 4|7 6 5 4",
            "2 1 0|4 3 2 1 0|3 2 1 0|1 2 1 0|2 1 0 -1 0|3 2 1 2 1 0|2 3 2 1 0|1 0 -1 0|4 3 2 1 0 -1 0|3 4 3 2 1 0|1 0 -1 -2 -1 0",
        ),
        // For five-note modes and the like: small moves around the tonic and the note of rest.
        Jins.PLAIN to Idiom(
            "0 1 2 1 0|0 0 1 2|0 2 2 1 0|0 -1 0 1 0|2 2 1 0 1|3 3 2 1 0|0 1 2 3 2|0 0 -1 0 1 2|3 2 3 2 1 0|0 -1 -2 -1 0|0 1 0 2 1 0",
            "2 1 0 1|3 2 1 2|1 0 -1 0|2 3 2 1|3 3 2 1|2 2 1 0 1|3 4 3 2|1 2 1 0|2 1 2 3 2",
            "2 3|1 2 3|4 3|2 3 4 3|5 4 3|0 1 2 3|3 2 3|3 4 3 2 3",
            "2 1 0|1 0 -1 0|3 2 1 0|1 0|2 1 0 -1 0|-2 -1 0|1 2 1 0|0 1 0 -1 0|2 2 1 0",
        ),
    )

    fun of(j: Jins): Idiom = idioms[j] ?: when (j) { Jins.MUSTAAR -> idioms.getValue(Jins.SIKAH); Jins.ATHAR_KURD -> idioms.getValue(Jins.NIKRIZ); else -> idioms.getValue(Jins.PLAIN) }
}
