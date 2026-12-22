package com.storescore.engine.synth

import com.storescore.engine.model.InstrumentInfo

/** Slow movement shared by a whole part: vibraphone motor, electric piano autopan, rotary speaker. Driven by absolute time. */
internal class Motion(val hz: Double, val depth: Float, val pan: Float = 0f)

internal sealed class Patch {
    /** Pseudo-stereo amount, 0..0.4. Cancels exactly in mono. */
    var width = 0f
    var motion: Motion? = null
    /** Body resonances applied to the whole part; vibrato moving through them is what makes a fiddle sound alive. */
    var body: List<Biquad> = emptyList()
}

/** Notes prepared once by [model] and played back resampled. */
internal class StruckPatch(
    val layers: Int = 3,
    /** Semitones between prepared notes. */
    val step: Int = 3,
    /** Damping after note-off, ms to -60 dB. */
    val releaseMs: Double = 180.0,
    val glideMs: Double = 70.0,
    val vibCents: Double = 0.0, val vibHz: Double = 5.0,
    /** Slow pitch wander of a tape or an old music box, common to the part. */
    val wowCents: Double = 0.0,
    /** Strokes per second when a long note is played as a tremolo. */
    val tremoloHz: Double = 11.0,
    val model: (Strike, Double, Double) -> Unit,
) : Patch()

internal class KitPatch(val kit: Kit) : Patch()

/** Bowed, blown, sung, electronic: oscillators over prepared tables with a performer's control on top. */
internal class SusPatch(
    val spec: Spec,
    val attackMs: Double = 60.0, val releaseMs: Double = 120.0,
    /** Decay to [sustain] for plucked synths; sustain 1 holds. */
    val decayMs: Double = 1000.0, val sustain: Double = 1.0,
    val vibHz: Double = 5.2, val vibCents: Double = 14.0, val vibDelayMs: Double = 250.0, val vibAmp: Double = 0.05,
    val driftCents: Double = 4.0, val driftAmp: Double = 0.06,
    val noise: Double = 0.0, val noiseHz: Double = 0.0, val noiseMul: Double = 2.0, val noiseQ: Double = 1.2,
    val chiff: Double = 0.0, val chiffMs: Double = 40.0,
    /** Start this many cents off and settle, as reeds, lips and slides do. */
    val scoop: Double = 0.0, val scoopMs: Double = 45.0,
    val voices: Int = 1, val detune: Double = 0.0, val spread: Float = 0.6f,
    /** Bandwidth in cents for the many-player tables; 0 uses single-cycle tables. */
    val pad: Double = 0.0,
    val bright: Double = 0.4, val brightVel: Double = 0.7, val brightEnv: Double = 0.0, val brightMs: Double = 200.0,
    val brightDrift: Double = 0.05, val brightLfo: Double = 0.0, val brightLfoHz: Double = 0.15,
    val glideMs: Double = 45.0,
    val tremoloHz: Double = 9.0,
    /** The pitch wobble is common to all notes, as in an organ's scanner or rotary speaker. */
    val sharedVib: Boolean = false,
) : Patch()

internal class Instrument(val info: InstrumentInfo, val patch: Patch, val index: Int) {
    /** Linear gain that brings a mid-register phrase to -23 LUFS. */
    val calibration: Float by lazy(LazyThreadSafetyMode.PUBLICATION) { db((Calibration.of(info.id) ?: 0f).toDouble()).toFloat() }
}
