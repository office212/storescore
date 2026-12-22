package com.storescore.engine.compose

import com.storescore.engine.model.*

/** Starting mix. Instruments arrive equally loud, so these numbers are purely the arrangement: tune in front, harmony behind. */
internal object Balance {
    fun parts(style: StyleSpec): List<PartSpec> {
        val g = Grooves.of(style.rhythm)
        val loud = style.energy.toDouble()
        val world = harmonicWorld(style.harmony, style.scale)
        val beatDriven = g.feel == Feel.TIGHT || g.feel == Feel.DANCE
        val dry = 0.04 + 0.62 * style.space
        val hasLead = Role.LEAD in style.instruments
        return Role.entries.filter { it in style.instruments }.map { r ->
            val gain = when (r) {
                Role.LEAD -> if (style.melody == MelodyId.AMBIENT_TONES) -2.0 else 0.0
                Role.COUNTER -> -3.5
                Role.CHORDS -> (if (hasLead) -5.5 else -2.5) + (if (style.accomp == AccompId.FUNK_STABS || style.accomp == AccompId.SKANK || style.accomp == AccompId.HOUSE_STABS) -0.5 else 0.0) + (if (world == HarmonicWorld.MONODIC) -1.0 else 0.0)
                Role.ARP -> if (hasLead) -6.0 else -3.5
                Role.PAD -> -9.0 + 3.0 * style.space * (if (style.harmony == HarmonyId.AMBIENT_FLOAT) 1.0 else 0.35)
                Role.BASS -> if (beatDriven) -1.5 else -2.5
                Role.DRUMS -> (if (beatDriven) -5.0 else -8.0) + 3.0 * loud
                Role.PERC -> (if (Role.DRUMS in style.instruments) -10.0 else -7.0) + 2.5 * loud
            }
            val pan = when (r) { Role.LEAD -> 0.05; Role.COUNTER -> 0.36; Role.CHORDS -> -0.24; Role.ARP -> 0.3; Role.PAD, Role.BASS, Role.DRUMS -> 0.0; Role.PERC -> -0.38 }
            val send = when (r) { Role.LEAD -> 1.0; Role.COUNTER -> 1.1; Role.CHORDS -> 0.85; Role.ARP -> 1.05; Role.PAD -> 1.2; Role.BASS -> 0.18; Role.DRUMS -> 0.4; Role.PERC -> 0.65 }
            PartSpec(r, style.instruments.getValue(r), gain.toFloat(), pan.toFloat(), (dry * send).coerceIn(0.0, 1.0).toFloat())
        }
    }
}
