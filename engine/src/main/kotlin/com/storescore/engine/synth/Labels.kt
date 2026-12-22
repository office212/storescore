package com.storescore.engine.synth

import kotlin.math.abs

/**
 * Takes whose stored key is wrong, found by measuring their partials: whole layers an octave off, and single misread notes.
 * Whoever builds one of these packs anew with right keys takes its line out here.
 * [again]: the take before had the same key, strength and turn.
 */
internal object Labels {
    fun key(pack: String, art: String, key: Float, vel: Int, turn: Int, again: Boolean): Float = when (pack) {
        "upright_bass" -> key - 12
        // Endings belong to the note they were cut from; where both layers have one for a key, the second is the vibrato's.
        // The fundamental of the loud A leans 8 cents below its other partials; the take is centred between them.
        "eastern_violin" -> if (art == "vibrato" || art == "release" && (again || VIBRATO.any { abs(key - it) < 0.1f })) key - (if (art == "vibrato" && vel == 1 && abs(key - 81f) < 0.02f) 12.04f else 12f) else key
        "ocarina" -> if (art == "staccato") key + 12 else key
        "grand_yamaha" -> if (key > 107.5f && art == "pluck") 108.93f else key
        "clarinet" -> if (abs(key - 90f) < 0.02f) 89.05f else key
        "nylon_guitar" -> if (vel == 2 && abs(key - 43.67f) < 0.02f) 55.82f else if (vel > 0) key else if (abs(key - 58.66f) < 0.02f) 57.91f else if (abs(key - 68.26f) < 0.02f) 80.26f else if (abs(key - 70.36f) < 0.02f) 68.91f else key
        "upright" -> if (key > 25 || art != "pluck") key else if (abs(key - 23.81f) < 0.02f) 22.56f else if (key > 24.3f) 22.19f else key
        // Read from the stroke alone; the ring of the strings lies a little higher.
        "santur" -> if (vel == 2 && turn == 0 && abs(key - 65f) < 0.02f) 65.04f else key
        // Two of the drums were taken for others. Two strokes share a key; the turn tells them apart.
        "timpani" -> if (key > 57.5f && key < 58.2f) 49.95f else if (DRUM.any { abs(key - it) < 0.004f } && !(key > 52.07f && key < 52.08f && turn > 0)) 47.5f else key
        else -> key
    }

    /** Single strokes that die far too early in a way their level curve does not show; the notes beside them are played instead. */
    fun spoiled(pack: String, key: Float, vel: Int): Boolean = when (pack) {
        // Under the string lies a rumble of 19 Hz, which is louder than its end.
        "harpsichord_octave" -> abs(key - 73f) < 0.3f
        "grand_yamaha" -> vel == 0 && abs(key - 102.3f) < 0.3f
        else -> false
    }

    private val DRUM = floatArrayOf(52.0405f, 52.0581f, 52.0757f, 52.1197f, 52.3203f, 52.3723f)
    private val VIBRATO = floatArrayOf(72f, 76f, 84f, 88f)
}
