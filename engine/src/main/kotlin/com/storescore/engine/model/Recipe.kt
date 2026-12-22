package com.storescore.engine.model

import kotlinx.serialization.Serializable

/**
 * What the listener chose: a style and the instruments to play it. This is the centre of the app; everything generated comes from one.
 * [instruments] are heard, all of them and no others, in every piece made from the recipe; empty means the style's own.
 * The remaining fields replace the style's own values when set.
 */
@Serializable
data class MusicRecipe(
    val styleId: String,
    val instruments: List<String> = emptyList(),
    val scale: ScaleId? = null,
    val rhythm: RhythmId? = null,
    /** Quarter notes per minute, as in [StyleSpec.bpmLow]. */
    val bpm: Int? = null,
    /** 0 very calm .. 1 lively */
    val energy: Float? = null,
) {
    companion object { const val MAX_INSTRUMENTS = 8 }
}

/** One generated track in the stream that a recipe yields. The [request] alone recreates it. */
data class Proposal(
    val index: Int,
    val request: PieceRequest,
    val title: L10n,
    /** What sets this one apart, in a few plain words: "Slow, oud leads, Bayati". */
    val character: L10n,
    val bpm: Int,
    /** Role to instrument id, as it will sound; the lead first. */
    val instruments: Map<Role, String>,
)
