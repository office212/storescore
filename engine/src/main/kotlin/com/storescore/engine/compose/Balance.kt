package com.storescore.engine.compose

import com.storescore.engine.model.*

/** Starting mix. Instruments arrive equally loud note for note, so these numbers are the arrangement: tune in front, harmony behind.
 * The corrections come from soloing every role through the synth and measuring it against the tune (see BalanceProbe). */
internal object Balance {
    fun parts(style: StyleSpec): List<PartSpec> {
        val g = Grooves.of(style.rhythm)
        val loud = style.energy.toDouble()
        val world = harmonicWorld(style.harmony, style.scale)
        val beatDriven = g.feel == Feel.TIGHT || g.feel == Feel.DANCE
        val dry = 0.04 + 0.62 * style.space
        val hasLead = Role.LEAD in style.instruments
        // Single plucked tones with air between them lose against anything held, so tune and carpet meet halfway.
        val fragile = style.melody == MelodyId.AMBIENT_TONES || style.melody == MelodyId.SPARSE
        val plucked = hasLead && Ranges.voice(style.instruments.getValue(Role.LEAD)).decays
        // How long the harmony hangs in the air next to the tune's own short tones.
        val carpet = listOf(Role.CHORDS, Role.PAD).mapNotNull { style.instruments[it] }.maxOfOrNull { Ring.of(it, 62.0) } ?: 0.0
        val held = if (!hasLead || !fragile) 0.0 else when {
            style.melody == MelodyId.AMBIENT_TONES -> if (plucked) 6.5 else 4.5
            // Too much of it and the piece pumps: loud when the tune speaks, faint when it rests.
            plucked -> if (carpet > Ring.of(style.instruments.getValue(Role.LEAD), 66.0) * 1.3) 4.5 else 1.0
            else -> 0.5
        }
        fun sustained(r: Role) = !Ranges.voice(style.instruments.getValue(r)).decays
        val short = style.accomp in setOf(AccompId.OOM_PAH, AccompId.HOUSE_STABS, AccompId.SKANK, AccompId.FUNK_STABS, AccompId.MONTUNO)
        return Role.entries.filter { it in style.instruments }.map { r ->
            val gain = when (r) {
                Role.LEAD -> if (style.melody == MelodyId.AMBIENT_TONES && !plucked) -0.5 else minOf(3.0, held * 0.8)
                Role.COUNTER -> -3.5
                Role.CHORDS -> (if (hasLead) -5.5 else -2.5) + (if (short) 1.5 else 0.0) + (if (world != HarmonicWorld.MONODIC) 0.0 else if (sustained(r) && style.accomp != AccompId.DRONE) -3.0 else 1.0) - (if (sustained(r)) held else held * 0.5)
                Role.ARP -> (if (hasLead) -6.0 else -3.5) - held * 0.4
                Role.PAD -> -9.0 + 3.0 * style.space * (if (style.harmony == HarmonyId.AMBIENT_FLOAT) 1.0 else 0.35) - held
                Role.BASS -> (if (beatDriven) -1.5 else -2.5) - (if (fragile) held * 0.7 else 0.0)
                Role.DRUMS -> (if (g.feel == Feel.DANCE) -7.0 else if (beatDriven) -5.5 else -8.0) + 3.0 * loud + (if ("brush" in style.instruments.getValue(r)) 3.0 else 0.0)
                Role.PERC -> (if (Role.DRUMS in style.instruments) -5.5 else -7.5) + 2.5 * loud
            }
            val pan = when (r) { Role.LEAD -> 0.05; Role.COUNTER -> 0.36; Role.CHORDS -> -0.24; Role.ARP -> 0.3; Role.PAD, Role.BASS, Role.DRUMS -> 0.0; Role.PERC -> -0.38 }
            val send = when (r) { Role.LEAD -> 1.0; Role.COUNTER -> 1.1; Role.CHORDS -> 0.85; Role.ARP -> 1.05; Role.PAD -> 1.2; Role.BASS -> 0.18; Role.DRUMS -> 0.4; Role.PERC -> 0.65 }
            PartSpec(r, style.instruments.getValue(r), gain.toFloat(), pan.toFloat(), (dry * send).coerceIn(0.0, 1.0).toFloat())
        }
    }
}
