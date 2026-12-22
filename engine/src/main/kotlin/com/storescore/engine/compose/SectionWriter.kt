package com.storescore.engine.compose

import com.storescore.engine.model.*

/** Composes one section: tune first, then everyone who listens to it, then transitions and the check for holes. */
internal object SectionWriter {
    fun write(o: Outline, plan: SectionPlan): List<NoteEvent> {
        val c = SectionContext(o, plan)
        val notes = ArrayList<Note>()
        val tuneRole = plan.tune
        if (tuneRole != null) {
            val v = c.tuneVoice(tuneRole)
            c.tune = MelodyWriter.write(c, tuneRole, v)
            // An opening may only hint at the tune: the accompaniment is alone for a moment and the motif comes in on a slot line.
            if (c.plan.hint) { val at = c.introQ + c.hintQ; c.tune = c.tune.filter { it.at > at - 0.3 } }
            // Sparse styles may roll a long rest first; at the start of a shorter piece the first tone does not wait.
            if (plan.index == 0 && o.brief) (c.tune.minByOrNull { it.at } ?: Note(tuneRole, c.bodyQ, 3.0 / c.qSec, (v.lo + v.hi) / 2, 0.5 * c.dynamic)).let { n ->
                val latest = 6.0 / c.qSec
                if (n.at > latest && latest < c.bodyQ - 1) c.tune = listOf(Note(n.role, latest, minOf(n.dur, maxOf(1.0, n.at - latest)), c.harmony.at(latest).let { ch -> c.plan.tonic + ch.pcs.minByOrNull { pc -> val d = mod(((n.pitch - c.plan.tonic) * 100).toInt() - pc, 1200); minOf(d, 1200 - d) }!! / 100.0 }.let { fold(it, n.pitch - 6, n.pitch + 6) }, n.vel, Articulation.LEGATO)) + c.tune
            }
            notes += c.tune
        }
        for (r in plan.roles) when (r) {
            Role.LEAD -> {}
            Role.COUNTER -> if (tuneRole != r) notes += CounterWriter.write(c)
            Role.CHORDS, Role.ARP, Role.PAD -> notes += if (tuneRole == r) Accompaniment(c, r).shell() else Accompaniment(c, r).write()
            Role.BASS -> if (tuneRole != r) notes += BassWriter(c).write()
            Role.DRUMS, Role.PERC -> notes += Percussionist.write(c, r)
        }
        if (plan.texture == Texture.OCTAVES) Textures.octaves(c, notes)
        if (plan.summit) Textures.ground(c, notes)
        if (plan.lastOfMovement) settle(c, notes)
        if (plan.final) EndingWriter.write(c, notes)
        if (c.simcha && !c.plan.final && c.plan.level > 0.35 && c.plan.kind != Kind.TAQSIM && c.plan.kind != Kind.INTRO) tutti(c, notes)
        Continuity.fill(c, notes)
        // Notes brought closer ring shorter, so the second pass looks for what that has opened up.
        if (plan.still) { Textures.close(c, notes); Continuity.fill(c, notes); Textures.close(c, notes) }
        if (plan.summit) Textures.open(c, notes)
        for (n in notes) if (n.role != Role.DRUMS && n.role != Role.PERC) c.style.instruments[n.role]?.let { n.pitch = Ranges.playable(it, n.pitch) }
        return Humanizer.events(c, notes)
    }

    /** A movement closes by thinning out over its last bar while the harmony rings into the next one. */
    private fun settle(c: SectionContext, notes: MutableList<Note>) {
        val from = c.bodyQ - c.barQ
        val quiet = Rng(Rng.derive(c.plan.seed, "settle")).chance(0.5f)
        for (n in notes) if (n.at >= from && n.role != c.plan.tune) n.vel *= 1 - 0.3 * (n.at - from) / c.barQ
        if (quiet) notes.removeAll { it.at > from + 1e-6 && (it.role == Role.DRUMS || it.role == Role.PERC) && it.vel < 0.5 }
    }

    /**
     * Simcha: the band stops on a shared rhythm at the end of a part, the dominant or tonic hammered in unison while the tune holds its last note,
     * and a snare run throws everyone into the next one.
     */
    private fun tutti(c: SectionContext, notes: MutableList<Note>) {
        val rng = c.rng("tutti")
        val from = c.bodyQ - c.barQ
        if (c.plan.bars < 4 || c.barQ < 2) return
        notes.removeAll { it.at >= from - 1e-6 && it.role != c.plan.tune }
        for (n in notes) if (n.role != c.plan.tune && n.at + n.dur > from) n.dur = maxOf(0.1, from - n.at - 0.02)
        val base = c.barQ - 2
        val hits = rng.pick(listOf(doubleArrayOf(0.0, 0.5, 1.0), doubleArrayOf(0.0, 0.75, 1.0), doubleArrayOf(0.0, 1.0), doubleArrayOf(0.0, 0.25, 0.5, 1.0)))
        val beats = if (base >= 2) doubleArrayOf(0.0, 1.0) + hits.map { it + base }.toDoubleArray() else hits
        for (x in beats) {
            val q = from + x
            val ch = c.harmony.at(q)
            for (r in c.plan.roles) if (r != c.plan.tune) {
                val v = c.voice(r)
                fun p(cents: Int) = fold(c.plan.tonic + cents / 100.0, v.lo, v.hi)
                when (r) {
                    Role.BASS -> notes.add(Note(r, q, 0.42, p(ch.bass), 0.66 * c.dynamic, Articulation.ACCENT))
                    Role.CHORDS, Role.ARP, Role.PAD -> for (pc in ch.pcs.take(3)) notes.add(Note(r, q, 0.42, p(pc), 0.56 * c.dynamic, Articulation.ACCENT))
                    Role.COUNTER, Role.LEAD -> notes.add(Note(r, q, 0.42, p(ch.pcs[0]), 0.5 * c.dynamic, Articulation.ACCENT))
                    Role.DRUMS -> { notes.add(Note(r, q, 0.5, DrumSound.KICK.ordinal.toDouble(), 0.7 * c.dynamic)); notes.add(Note(r, q, 0.3, DrumSound.SNARE.ordinal.toDouble(), 0.6 * c.dynamic)) }
                    Role.PERC -> notes.add(Note(r, q, 0.3, DrumSound.TAMBOURINE.ordinal.toDouble(), 0.42 * c.dynamic))
                }
            }
        }
        if (c.has(Role.DRUMS)) for (i in 0..2) notes.add(Note(Role.DRUMS, c.bodyQ - 0.75 + i * 0.25, 0.2, (if (i == 2) DrumSound.TOM_LOW else DrumSound.SNARE).ordinal.toDouble(), (0.4 + 0.08 * i) * c.dynamic))
    }
}

/** The real ending: the dominant has just resolved, everyone lands on the closing sonority, and the tonic is the last thing heard. */
internal object EndingWriter {
    fun write(c: SectionContext, notes: MutableList<Note>) {
        val q0 = c.bodyQ
        val rng = c.rng("ending")
        val sec = 1 / c.qSec
        notes.removeAll { it.at >= q0 - 1e-6 && it.role != c.plan.tune }
        val home = HarmonyWriter.homeChord(c)
        val ring = 30.0 * sec // cut to the real length of the tail by the humaniser
        val dance = c.groove.feel == Feel.DANCE
        fun pitch(cents: Int, lo: Double, hi: Double) = fold(c.plan.tonic + cents / 100.0, lo, hi)
        var latest = q0
        for (r in c.plan.roles) {
            val v = c.voice(r)
            when (r) {
                Role.CHORDS, Role.PAD -> if (c.plan.tune != r || v.decays) {
                    val chord = Voicer(c.plan.tonic, v.lo, v.hi, true, r == Role.PAD).next(home, if (home.tones.size > 3) 4 else 3, c.has(Role.BASS) && home.tones.size > 3)
                    chord.forEachIndexed { i, p -> notes.add(Note(r, q0, ring, p, (if (r == Role.PAD) 0.36 else 0.44) * c.dynamic, shift = i * (if (dance) 0.01 else 0.06))) }
                    if (!c.has(Role.BASS) && r == Role.CHORDS) notes.add(Note(r, q0, ring, pitch(0, maxOf(36.0, v.lo - 12), maxOf(47.0, v.lo)), 0.46 * c.dynamic))
                }
                Role.ARP -> if (c.plan.tune != r) { // rises through the chord and stops on the tonic
                    val ladder = ArrayList<Double>()
                    val base = pitch(0, v.lo, v.hi)
                    for (o in 0..1) for (pc in home.pcs.sorted()) { val p = base + o * 12 + pc / 100.0; if (p <= v.hi + 3) ladder.add(p) }
                    while (ladder.size > 1 && c.mode.degree(c.mode.nearestStep(ladder.last())) != 0) ladder.removeAt(ladder.size - 1)
                    ladder.forEachIndexed { i, p -> val at = q0 + (i * 0.16 + 0.1) * sec; latest = maxOf(latest, at); notes.add(Note(r, at, ring, p, (0.4 - 0.015 * i) * c.dynamic, free = true)) }
                }
                Role.BASS -> notes.add(Note(r, q0, ring, pitch(0, v.lo, v.hi), 0.56 * c.dynamic))
                Role.COUNTER -> if (c.plan.tune != r) notes.add(Note(r, q0, ring, pitch(home.pcs.getOrElse(1) { 0 }, v.lo, v.hi), 0.36 * c.dynamic, Articulation.LEGATO))
                Role.LEAD -> {}
                Role.DRUMS, Role.PERC -> {
                    val s = when {
                        c.groove.a.lines.any { it.sound == DrumSound.DUM } -> DrumSound.DUM
                        c.groove.a.lines.any { it.sound == DrumSound.BENDIR_DUM || it.sound == DrumSound.DAVUL_DUM } -> DrumSound.DAF_DUM
                        dance -> DrumSound.KICK
                        else -> DrumSound.KICK_SOFT
                    }
                    notes.add(Note(r, q0, 1.0, s.ordinal.toDouble(), 0.42 * c.dynamic))
                    if (r == Role.DRUMS && !dance) notes.add(Note(r, q0, 3 * sec, DrumSound.TRIANGLE.ordinal.toDouble(), 0.22 * c.dynamic))
                }
            }
        }
        for (n in notes) if (n.at >= q0 - 1e-6 && n.role == c.plan.tune) n.dur = ring
        // One last soft tonic from above, so the ear leaves with the home note.
        val r = listOf(Role.ARP, Role.CHORDS, Role.PAD, Role.LEAD, Role.COUNTER, Role.BASS).firstOrNull { it in c.style.instruments } ?: return
        if (r in c.plan.roles || r == Role.LEAD) {
            val v = c.voice(r)
            val at = latest + (if (dance) 0.35 else 0.55 + 0.3 * rng.nextDouble()) * sec
            val top = pitch(0, v.lo, v.hi).let { if (it + 12 <= v.hi + 2) it + 12 else it }
            if (r != Role.LEAD) notes.add(Note(r, at, ring, top, 0.3 * c.dynamic, free = true))
        }
    }
}
