package com.storescore.engine.compose.western

import com.storescore.engine.compose.Groove
import com.storescore.engine.compose.Grooves
import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.RhythmId.*
import com.storescore.engine.model.StyleSpec

internal enum class Metre { QUAD, TRIPLE, COMPOUND, ODD }

/**
 * Musical time of one style at one tempo. Melodies are thought in units of about three to five seconds, the length of one motif:
 * two bars when the music is quick, one bar when it is slow. That way the same rhythmic ideas suit a slow ballad in sixteenths and a quick bossa in eighths.
 */
internal class Clock(style: StyleSpec, val qpm: Double) {
    val rhythm: RhythmId = style.rhythm
    val groove: Groove = Grooves.of(rhythm)
    val barQ = groove.barQ
    val metre: Metre = when {
        rhythm.beats == 3 && rhythm.unit == 4 -> Metre.TRIPLE
        groove.groups.all { it == 2.0 } || rhythm == BULGAR -> Metre.QUAD
        groove.groups.all { it == 1.5 } -> Metre.COMPOUND
        else -> Metre.ODD
    }
    val swung = rhythm in swings
    /** The grid of the melody, in quarters. */
    val step: Double = when (metre) {
        Metre.QUAD -> if (swung) 0.5 else if (qpm < (if (rhythm in busy) 124.0 else 98.0)) 0.25 else 0.5
        Metre.TRIPLE -> if (qpm > 172) 1.0 else 0.5
        Metre.COMPOUND, Metre.ODD -> 0.5
    }
    val unitBars: Int = when (metre) {
        Metre.QUAD -> maxOf(1, Math.round(16 * step / barQ).toInt())
        Metre.TRIPLE -> if (step == 1.0) 4 else 2
        Metre.COMPOUND -> if (barQ >= 6) 1 else 2
        Metre.ODD -> if (barQ * 60 / qpm < 2.5) 2 else 1
    }
    val unitQ = unitBars * barQ
    val steps = Math.round(unitQ / step).toInt()
    val qSec = 60 / qpm
    val unitSec = unitQ * qSec
    /** Units in half a theme: one phrase with a cadence. */
    val phraseUnits = if (metre == Metre.ODD && unitSec > 6.3) 2 else 4
    /** Fast Latin and Brazilian music is notated in two: the pattern of one bar then spreads over two. */
    val stretch: Int = if (rhythm in broad && qpm >= 106 || rhythm == SAMBA && qpm >= 140) 2 else 1

    /** 0..1, how much a listener leans on this moment of the unit. */
    fun strength(q: Double): Double {
        val x = q - Math.floor(q / barQ + 1e-6) * barQ
        val bar = Math.floor(q / barQ + 1e-6).toInt()
        if (x < 1e-6) return if (Math.floorMod(bar, unitBars) == 0 || metre == Metre.COMPOUND && unitBars == 2) 1.0 else if (metre == Metre.QUAD && barQ == 2.0) (if (bar % 2 == 0) 0.9 else 0.7) else 0.9
        for (s in groove.starts) if (Math.abs(s - x) < 1e-6) return 0.72
        val f = x - Math.floor(x + 1e-6)
        if (metre != Metre.COMPOUND && metre != Metre.ODD) {
            if (f < 1e-6) return if (step == 0.5) 0.5 else 0.6
            if (Math.abs(f - 0.5) < 1e-6) return if (step == 0.5) 0.22 else 0.35
            return 0.15
        }
        val e = x * 2
        return if (Math.abs(e - Math.round(e)) < 1e-6) 0.3 else 0.12
    }

    companion object {
        val swings = setOf(SWING, SWING_BALLAD, SHUFFLE, JAZZ_WALTZ)
        private val busy = setOf(FUNK, SOUL, SAMBA, REEL, AFROBEAT, BREAKBEAT_SOFT, HIPHOP_CHILL, TRIPHOP, LOFI_SWUNG, DOWNTEMPO, SON_CLAVE, RUMBA_FLAMENCA, RUMBA_BOLERO, INDIAN_KEHERWA, REGGAE_ONE_DROP, CHA_CHA)
        private val broad = setOf(BOSSA, RUMBA_BOLERO, CHA_CHA)
    }
}
