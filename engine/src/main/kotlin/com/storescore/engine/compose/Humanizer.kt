package com.storescore.engine.compose

import com.storescore.engine.model.*
import kotlin.math.PI
import kotlin.math.sin

/** From musical time to frames: swing, rubato and the final ritardando, then the small, correlated imprecision of people playing together. */
internal object Humanizer {
    private class Hand(val spread: Double, val late: Double)

    private fun hand(c: SectionContext, r: Role): Hand {
        val laid = c.style.harmony == HarmonyId.LOFI_LOOP || c.style.harmony == HarmonyId.SOUL_7THS || c.style.harmony == HarmonyId.GOSPEL || c.groove.feel == Feel.LAID_BACK
        val spread = when (c.groove.feel) { Feel.TIGHT -> 0.0022; Feel.DANCE -> 0.0055; Feel.LAID_BACK -> 0.008; Feel.ACOUSTIC -> 0.007 }
        return when (r) {
            Role.DRUMS -> Hand(spread * 0.5, 0.0)
            Role.PERC -> Hand(spread * 0.8, 0.001)
            Role.BASS -> Hand(spread * 0.7, if (laid) 0.006 else 0.001)
            Role.CHORDS -> Hand(spread, if (laid) 0.009 else 0.002)
            Role.ARP -> Hand(spread * 0.8, 0.001)
            Role.PAD -> Hand(spread * 1.5, 0.0)
            Role.LEAD -> Hand(spread * 1.2, if (laid) 0.016 else if (c.groove.feel == Feel.TIGHT) 0.001 else 0.005)
            Role.COUNTER -> Hand(spread * 1.2, if (laid) 0.012 else 0.007)
        }
    }

    fun swingOf(c: SectionContext): Double {
        val s = maxOf(c.style.swing.toDouble(), c.groove.minSwing).coerceIn(0.0, 1.0)
        // Swing flattens out as the tempo climbs, as players do.
        val bpm = c.plan.qpm
        return if (bpm > 150 && !c.groove.swing16) s * (1 - ((bpm - 150) / 260).coerceAtMost(0.45)) else s
    }

    /** Position in the section, in quarters, to seconds from its start. */
    fun seconds(c: SectionContext, q: Double, swung: Boolean, swing: Double): Double {
        var x = if (swung) c.groove.warp(q, swing) else q
        val rubato = when (c.style.rhythm) { RhythmId.RUBATO -> 0.13; RhythmId.NONE, RhythmId.NONE_3 -> if (c.style.harmony == HarmonyId.MINIMALIST || c.style.harmony == HarmonyId.AMBIENT_FLOAT) 0.0 else 0.045; else -> 0.0 }
        if (rubato > 0 && x < c.bodyQ) {
            // Each phrase leans in and lingers at its end; it arrives on time.
            val p = x - c.introQ
            if (p >= 0) { val k = p / c.phraseQ; x += rubato * c.phraseQ / (2 * PI) * sin(2 * PI * (k - Math.floor(k))) * 0.5 }
        }
        if (c.plan.ritard > 0) {
            val zone = minOf(c.barQ, 4.0)
            val from = c.bodyQ - zone
            if (x > from) { val y = (x - from).coerceAtMost(zone) / zone; x += c.plan.ritard * y * y }
        }
        return x * c.qSec
    }

    fun events(c: SectionContext, notes: MutableList<Note>): List<NoteEvent> {
        val plan = c.plan
        val swing = swingOf(c)
        val start = plan.startFrame
        val total = c.outline.totalFrames
        val span = plan.endFrame - start
        val electronic = c.groove.feel == Feel.TIGHT
        val out = ArrayList<NoteEvent>(notes.size)
        restrike(c, notes)
        notes.sortWith(compareBy({ it.at }, { it.role.ordinal }, { it.pitch }))
        val ringEnd = total - (SAMPLE_RATE * 0.9).toLong()
        for (r in Role.entries) {
            val h = hand(c, r)
            val rng = c.rng("hands-$r")
            var drift = 0.0
            var lastAt = -1.0
            var noise = 0.0
            for (n in notes) {
                if (n.role != r) continue
                // Notes struck together share the hand's error; the error wanders slowly instead of jumping.
                if (n.at != lastAt) { drift = drift * 0.75 + rng.gaussian() * h.spread * 0.66; noise = rng.gaussian() * h.spread * 0.4; lastAt = n.at }
                val finger = if (electronic || n.shift != 0.0) 0.0 else rng.nextDouble() * 0.004
                val closing = plan.closeFrame >= 0 && n.at >= c.bodyQ - 1e-6
                val t0 = if (closing) (plan.closeFrame - start).toDouble() / SAMPLE_RATE + (n.at - c.bodyQ) * c.qSec else seconds(c, n.at, !n.free, swing)
                val t1 = if (closing) t0 + n.dur * c.qSec else seconds(c, n.at + n.dur, !n.free, swing)
                val t = t0 + drift + noise + finger + h.late + n.shift
                val f = start + (t * SAMPLE_RATE).toLong().coerceIn(0, maxOf(0, span - 1))
                var end = f + maxOf(0.045, t1 - t0) * SAMPLE_RATE
                if (closing) end = minOf(end, ringEnd - (rng.nextDouble() * 0.35 * SAMPLE_RATE)) else end = minOf(end, (total - SAMPLE_RATE / 2).toDouble())
                val frames = (end - f).toInt()
                if (frames < 800) continue
                val vel = (n.vel * (1 + rng.gaussian() * (if (electronic) 0.02 else 0.045))).coerceIn(0.03, 1.0)
                out.add(NoteEvent(r, f, frames, n.pitch.toFloat(), vel.toFloat(), n.art, n.glide.toFloat()))
            }
        }
        out.sortWith(compareBy({ it.start }, { it.role.ordinal }, { it.pitch }))
        return out
    }

    /** Held notes are renewed on a bar line every so often: players breathe, and a listener who jumps into the middle still hears them. */
    private fun restrike(c: SectionContext, notes: MutableList<Note>) {
        val hold = maxOf(1.0, Math.floor(HOLD_SEC / c.qSec / c.barQ)) * c.barQ
        val more = ArrayList<Note>()
        for (n in notes) {
            if (n.dur <= hold * 1.15 || n.at >= c.bodyQ - 1e-6) continue
            val end = n.at + n.dur
            var q = (Math.floor((n.at + hold) / c.barQ + 1e-6)) * c.barQ
            if (q - n.at < 0.5) q = n.at + hold
            n.dur = q - n.at
            while (q < end - 0.1) {
                val d = if (end - q <= hold * 1.15) end - q else hold
                more.add(Note(n.role, q, d, n.pitch, n.vel * 0.94, n.art, shift = n.shift, free = n.free)); q += d
            }
        }
        notes += more
    }

    private const val HOLD_SEC = 14.0
}
