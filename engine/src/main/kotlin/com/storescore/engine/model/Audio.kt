package com.storescore.engine.model

/** Everything renders at one rate, interleaved stereo float, nominal range -1..1. */
const val SAMPLE_RATE = 44100

const val TARGET_LUFS = -14.0
const val LUFS_TOLERANCE = 0.5
const val MAX_TRUE_PEAK_DBTP = -1.0
const val MIN_CROSSFADE_SEC = 4.0
const val MAX_CROSSFADE_SEC = 8.0

const val MIN_PIECE_SEC = 60
const val MAX_PIECE_SEC = 4 * 60 * 60

/** English and Hebrew text carried by engine content (style and instrument names). */
@kotlinx.serialization.Serializable
data class L10n(val en: String, val he: String) {
    fun get(hebrew: Boolean): String = if (hebrew) he else en
}

/** A pull source of audio. Never blocks on anything but its own CPU work. */
interface AudioSource {
    /** Overwrites `frames` interleaved stereo frames in [out] starting at frame [offset]. Returns frames produced, fewer only at the end. */
    fun render(out: FloatArray, offset: Int, frames: Int): Int
}
