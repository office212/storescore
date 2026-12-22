package com.storescore.engine.compose.jewish

import com.storescore.engine.compose.Ring
import com.storescore.engine.model.*

/**
 * A singer breathes; the room does not go silent. Wherever nothing would be heard for longer than a breath, someone who is there anyway
 * carries it: the held chord is held on, the tsimbl or guitar breaks its chord once more, a player on his own keeps the tone.
 */
internal object Breath {
    private const val BREATH = 0.30
    private val order = listOf(Role.PAD, Role.CHORDS, Role.ARP, Role.BASS, Role.COUNTER, Role.LEAD)

    fun keep(s: Scene, seconds: (Double) -> Double) {
        val melodic = s.style.instruments.keys.filter { it != Role.DRUMS && it != Role.PERC }
        if (melodic.isEmpty()) return
        val ending = s.sec.part == Part.ENDING
        val until = if (ending) s.hits.maxOfOrNull { it.at } ?: return else s.sec.quarters
        repeat(5) {
            val holes = ArrayList<DoubleArray>()
            var end = 0.0; var place = 0.0
            for (h in s.hits.sortedBy { it.at }) {
                if (h.at > until) break
                val ring = audible(s, h, seconds); if (ring <= 0.0) continue
                val at = seconds(h.at)
                if (at - end > (if (place == 0.0) 0.1 else BREATH)) holes.add(doubleArrayOf(place, h.at))
                if (at + ring > end) { end = at + ring; place = quarter(end, seconds) }
            }
            if (!ending && seconds(until) - end > 0.14) holes.add(doubleArrayOf(place, until))
            if (holes.isEmpty()) return
            for (g in holes) carry(s, g[0], g[1], melodic, seconds)
        }
    }

    private fun quarter(sec: Double, seconds: (Double) -> Double): Double {
        var a = 0.0; var b = 4000.0
        repeat(40) { val m = (a + b) / 2; if (seconds(m) < sec) a = m else b = m }
        return a
    }

    private fun audible(s: Scene, h: Hit, seconds: (Double) -> Double): Double {
        // Hand drums stand far behind the band, and a soft hat is a tick, not a sound that fills a shop.
        if (h.role == Role.PERC) return 0.0
        if (h.role == Role.DRUMS) return if (h.vel <= 0.31 || s.style.energy <= 0.5f && h.pitch.toInt() in ticks) 0.0 else 0.16
        val held = (seconds(h.at + h.dur) - seconds(h.at)) * (if (h.art == Articulation.STACCATO) 0.55 else 1.0)
        if (h.art == Articulation.TREMOLO) return held
        return minOf(held, Ring.of(s.style.instruments.getValue(h.role), h.pitch) * (0.65 + 0.8 * h.vel * 0.93).coerceAtMost(1.15) * 0.97)
    }
    private val ticks = setOf(DrumSound.HAT_CLOSED.ordinal, DrumSound.SNARE_GHOST.ordinal, DrumSound.TAMBOURINE.ordinal)

    private fun carry(s: Scene, from: Double, to: Double, melodic: List<Role>, seconds: (Double) -> Double) {
        val here = order.filter { it in melodic && (it in s.sec.roles || s.sec.roles.none { r -> r in melodic }) }.ifEmpty { order.filter { it in melodic } }
        val lead = s.outline.leader
        fun holds(r: Role) = s.player(r).let { Ring.of(it.id, (it.lo + it.hi) / 2.0).isInfinite() }
        // Whoever can hold and has just been playing holds on.
        for (r in here.filter { it != lead && holds(it) } + listOfNotNull(lead?.takeIf { l -> holds(l) && here.none { it != l } })) {
            val last = s.hits.filter { it.role == r && it.at < from + 1e-6 && it.pitch > 0 }
            val at = last.maxOfOrNull { it.at } ?: continue
            val chord = last.filter { it.at > at - 0.05 }
            if (seconds(to) - seconds(at + chord.maxOf { it.dur }) > 6 || chord.any { it.art == Articulation.STACCATO || it.art == Articulation.TRILL && r == lead }) continue
            // Alone, the singer still takes his breath, only a short one.
            val stop = if (r == lead) quarter(seconds(to) - 0.2, seconds) else to
            for (h in chord) if (h.at + h.dur < stop) h.dur = stop - h.at
            return
        }
        val r = here.firstOrNull { it != lead } ?: here.first()
        val p = s.player(r); val ch = s.chordAt(maxOf(0.0, from - 0.01)); val centre = if (r == Role.BASS) p.lo + 9 else minOf(maxOf(58.0, p.lo + 7), p.hi - 6)
        val tones = Band.voicing(ch, s.sec.tonic, centre, if (r == Role.BASS) 1 else 3).let { v -> if (r == Role.BASS) listOf(p.lo + Math.floorMod(s.sec.tonic + ch.root - p.lo.toInt(), 12)) else v }
        if (holds(r)) { for (x in tones.take(if (r == Role.COUNTER || p.stops == 1) 1 else p.stops)) s.add(r, from, to - from, x, 0.34); return }
        // Broken once more, softly, on the grid of the bar.
        val ring = Ring.of(p.id, tones[0]) * 0.85
        val step = maxOf(s.unitQ, Math.floor(ring * 0.75 / s.qSec / s.unitQ) * s.unitQ)
        var q = maxOf(0.0, Math.floor(from / s.unitQ + 1e-6) * s.unitQ); var k = 0
        while (q < to - 0.1 && k < 32) {
            val t = tones[intArrayOf(0, 1, 2, 1)[k % 4] % tones.size]
            s.add(r, q, step * 1.5, t, (if (s.sec.part == Part.ENDING) 0.36 else 0.42), if (step * s.qSec > 0.25 && p.tremolo && ring < 0.45) Articulation.TREMOLO else Articulation.NORMAL)
            q += step; k++
        }
    }
}
