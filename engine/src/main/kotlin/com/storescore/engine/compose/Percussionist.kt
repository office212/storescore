package com.storescore.engine.compose

import com.storescore.engine.model.DrumSound
import com.storescore.engine.model.DrumSound.*
import com.storescore.engine.model.HarmonyId
import com.storescore.engine.model.RhythmId
import com.storescore.engine.model.Role

/** Plays the groove: skeleton first, then variation, ghosting and fills according to how full the section is. */
internal object Percussionist {
    private val backbeat = setOf(SNARE, RIM, CLAP, BRUSH_TAP)
    private val noFills = setOf(RhythmId.NONE, RhythmId.NONE_3, RhythmId.RUBATO, RhythmId.FRAME_DRUM_SLOW)

    fun write(c: SectionContext, role: Role): List<Note> {
        val g = c.groove
        val main = role == Role.DRUMS || Role.DRUMS !in c.style.instruments
        val rng = c.rng("drums-$role")
        val th = c.themeRng("drums-$role")
        val out = ArrayList<Note>()
        val level = c.plan.level
        val sparse = level < 0.3 || c.plan.kind == Kind.INTRO && level < 0.55
        val full = level > 0.62
        val cycle = if (th.chance(0.5f)) intArrayOf(0, 1, 0, 2) else intArrayOf(0, 0, 1, 2)
        val still = g.id == RhythmId.NONE || g.id == RhythmId.NONE_3 || g.id == RhythmId.RUBATO
        // The kit thins out by dropping voices, always the same ones within a section.
        val drop = HashSet<DrumSound>()
        if (sparse && main) g.a.lines.map { it.sound }.filter { it == HAT_CLOSED || it == HAT_OPEN || it == TAMBOURINE || it == SNARE_GHOST || it == CRASH }.forEach { if (rng.chance(0.55f)) drop.add(it) }
        val bars = c.plan.bars
        for (b in 0 until bars) {
            val inPhrase = b % c.plan.phraseBars
            val last = b == bars - 1
            val phraseEnd = inPhrase == c.plan.phraseBars - 1
            if (still && c.barQ * c.qSec < 3 && b % 2 == 1) continue
            val fillBar = main && g.id !in noFills && last && c.plan.fillAtEnd && !c.plan.final
            val half = main && !fillBar && phraseEnd && (full && rng.chance(0.4f) || c.simcha && level > 0.4 && rng.chance(0.7f))
            val variation = when { sparse -> if (cycle[inPhrase % 4] == 2) 1 else 0; full && inPhrase % 4 == 1 && rng.chance(0.4f) -> 2; else -> cycle[inPhrase % 4] }
            val base = if (!main) g.perc else when (variation) { 0 -> g.a; 1 -> g.b; else -> g.c }
            val from = if (fillBar) (if (level > 0.6) 0.5 else 0.72) else if (half) 0.75 else 2.0
            fun add(p: DrumPattern, lo: Double, hi: Double) {
                for (l in p.lines) {
                    if (l.sound in drop) continue
                    for ((k, h) in l.hits.withIndex()) {
                        val x = k / g.steps.toDouble()
                        if (h == 0 || x < lo - 1e-9 || x >= hi - 1e-9) continue
                        val skeleton = h >= 6
                        if (!skeleton && rng.chance(if (sparse) 0.35f else if (full) 0.05f else 0.13f)) continue
                        var s = l.sound
                        if (sparse) { if (s == SNARE) s = RIM; if (s == KICK) s = KICK_SOFT }
                        var vel = (0.1 + h * 0.092) * (if (main) 0.86 else 0.68) * (0.8 + 0.3 * level) * c.dynamic
                        vel *= if (skeleton) 0.97 + 0.06 * rng.nextDouble() else 0.85 + 0.3 * rng.nextDouble()
                        out.add(Note(role, b * c.barQ + k * 0.25, length(s), s.ordinal.toDouble(), vel.coerceIn(0.04, 1.0), shift = if (s in backbeat) g.drag else 0.0))
                    }
                }
            }
            add(base, 0.0, from)
            if (from < 1) add(g.fill, from, 1.0)
            // Hand drummers improvise between the pillars even in the plain pattern.
            if (main && !sparse && !fillBar && rng.chance(0.3f) && !still) {
                val soft = base.lines.filter { it.sound !in drop && it.sound != CRASH && it.hits.any { h -> h in 1..5 } }
                val free = (0 until g.steps).filter { k -> base.lines.all { it.hits[k] == 0 } }
                if (soft.isNotEmpty() && free.isNotEmpty()) out.add(Note(role, b * c.barQ + rng.pick(free) * 0.25, 0.2, rng.pick(soft).sound.ordinal.toDouble(), 0.24 * c.dynamic))
            }
        }
        // A soft marker on the first bar of a fuller section.
        if (main && full && c.plan.kind != Kind.INTRO && !still && c.plan.index > 0) {
            val eastern = g.a.lines.any { it.sound == DUM }
            val calm = c.style.energy < 0.5f || c.style.harmony == HarmonyId.JAZZ_FUNCTIONAL
            out.add(Note(role, 0.0, 2.0, (if (eastern) SAGAT else if (calm) TRIANGLE else CRASH).ordinal.toDouble(), (if (calm || eastern) 0.3 else 0.42) * c.dynamic))
        }
        return out
    }

    fun length(s: DrumSound): Double = when (s) { CRASH, RIDE, RIDE_BELL, TRIANGLE, HAT_OPEN, DAF_RING -> 1.5; BRUSH_SWEEP, ROLL -> 0.9; DUM, DAF_DUM, BENDIR_DUM, DAVUL_DUM, KICK, KICK_SOFT, TOM_LOW -> 0.6; else -> 0.25 }
}
