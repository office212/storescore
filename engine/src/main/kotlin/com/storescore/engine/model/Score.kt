package com.storescore.engine.model

import kotlinx.serialization.Serializable

/** A piece has at most one part per role; the mixer addresses parts by role. */
@Serializable
enum class Role(val title: L10n) {
    LEAD(L10n("Melody", "מנגינה")),
    COUNTER(L10n("Second voice", "קול שני")),
    CHORDS(L10n("Harmony", "הרמוניה")),
    ARP(L10n("Figuration", "ליווי נע")),
    PAD(L10n("Background", "רקע")),
    BASS(L10n("Bass", "בס")),
    DRUMS(L10n("Drums", "תופים")),
    PERC(L10n("Percussion", "כלי הקשה")),
}

enum class Articulation { NORMAL, LEGATO, STACCATO, TREMOLO, TRILL, ACCENT }

/**
 * One sounding event. Times are absolute frames from the start of the piece, already humanized and swung.
 * [pitch] is fractional MIDI: 64.5 is a true quarter tone above E4. For kits it is a [DrumSound] ordinal.
 * [glideFrom] is the pitch to slide from, NaN for none.
 */
class NoteEvent(
    @JvmField val role: Role,
    @JvmField val start: Long,
    @JvmField val frames: Int,
    @JvmField val pitch: Float,
    @JvmField val velocity: Float,
    @JvmField val articulation: Articulation = Articulation.NORMAL,
    @JvmField val glideFrom: Float = Float.NaN,
) {
    val end: Long get() = start + frames
}

data class PartSpec(
    val role: Role,
    val instrumentId: String,
    /** Balance relative to a loudness-calibrated instrument, in dB. */
    val gainDb: Float,
    /** -1 left .. 1 right */
    val pan: Float,
    /** 0..1 */
    val reverb: Float,
)

data class SectionInfo(
    val index: Int,
    val startFrame: Long,
    val endFrame: Long,
    /** Movement this section belongs to; long pieces have several. */
    val movement: Int,
    /** e.g. "A", "B", "Bridge", "Intro", "Ending" */
    val label: String,
    val bpm: Float,
    val energy: Float,
    val rootMidi: Int,
    /** The part that has the tune here, when the composer knows; whoever deals the parts out must leave it alone. */
    val tune: Role? = null,
)

/**
 * A composed piece. The outline (form, keys, tempo map, parts) is computed at once and is cheap even for 4 hours;
 * the notes of a section are composed on demand. [events] is a pure function of the request and the index,
 * so a renderer can start anywhere, which is what makes resume, seek and live instrument swap cheap.
 */
interface Piece {
    val request: PieceRequest
    val title: L10n
    /** Exactly request.durationSec * SAMPLE_RATE, including the ring-out of the real ending. */
    val totalFrames: Long
    val parts: List<PartSpec>
    val space: Float
    val sections: List<SectionInfo>
    /** Events starting inside section [index], sorted by start. Notes may ring past the section end, never past [totalFrames]. */
    fun events(index: Int): List<NoteEvent>
}

/** Everything needed to recreate a piece bit for bit. This is what gets saved. */
@Serializable
data class PieceRequest(
    val styleId: String,
    val seed: Long,
    val durationSec: Int,
    val mixer: MixerState = MixerState(),
    /** Set when the listener chose the instruments. [styleId] then equals its style. */
    val recipe: MusicRecipe? = null,
)

@Serializable
data class PartMix(
    /** null keeps the style's own instrument. */
    val instrumentId: String? = null,
    /** User volume, 0..2, 1 is the engine's own balance. */
    val volume: Float = 1f,
    val mute: Boolean = false,
    val solo: Boolean = false,
)

@Serializable
data class MixerState(val parts: Map<Role, PartMix> = emptyMap()) {
    fun of(role: Role): PartMix = parts[role] ?: PartMix()
    fun with(role: Role, mix: PartMix) = MixerState(parts + (role to mix))
    /** Effective linear gain after mute and solo. */
    fun gain(role: Role): Float {
        val p = of(role)
        val anySolo = parts.values.any { it.solo }
        return if (p.mute || (anySolo && !p.solo)) 0f else p.volume
    }
}

interface Composer {
    fun compose(style: StyleSpec, request: PieceRequest): Piece
}

interface ScoreRendererFactory {
    /** A dry, un-mastered renderer positioned at [startFrame]; notes already sounding there are picked up mid-flight. */
    fun create(piece: Piece, mixer: MixerState, startFrame: Long = 0): AudioSource
}
