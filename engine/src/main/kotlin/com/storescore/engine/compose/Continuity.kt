package com.storescore.engine.compose

import com.storescore.engine.model.Articulation
import com.storescore.engine.model.DrumSound
import com.storescore.engine.model.Role
import kotlin.math.log10
import kotlin.math.pow

/** How long instruments stay audible after the stroke, in seconds, in the lower and the upper half of their register. Measured through the synth (BalanceTool ring) at velocity 0.45;
 * recorded notes differ a lot from their neighbours, so the shortest quarter counts. */
internal object Ring {
    private val table: Map<String, Pair<Double, Double>> = (
        "grand_piano 0.7 0.6;concert_grand 0.8 0.6;bright_piano 0.6 0.5;soft_piano 1.1 0.4;felt_piano 1.1 0.4;upright_piano 0.6 0.4;honky_tonk 1.8 0.7;tack_piano 0.9 0.6;" +
        "parlour_piano 0.6 1.1;lofi_piano 0.6 0.4;muted_piano 0.4 0.3;prepared_piano 0.4 0.3;electric_grand 0.8 0.4;toy_piano 0.5 0.4;rhodes 1.4 0.9;rhodes_bright 1.2 0.8;" +
        "rhodes_mellow 1.5 1.0;wurli 0.7 0.5;wurli_dirty 0.7 0.4;fm_piano 1.5 0.9;clavinet 0.5 0.3;harpsichord 1.0 0.6;harpsichord_octave 0.7 0.5;harpsichord_lute 0.7 0.3;" +
        "clavichord 0.4 0.3;celesta 1.2 0.8;strings_pizz 0.3 0.3;violin_pizz 0.4 0.2;cello_pizz 0.5 0.3;strings_col_legno 0.1 0.1;harp 1.0 0.6;harp_near_board 0.6 0.5;" +
        "oud 0.6 0.4;oud_soft 0.5 0.5;oud_turkish 0.5 0.4;oud_bass 0.8 0.5;qanun 0.7 0.4;qanun_muted 0.1 0.1;buzuq 1.1 0.5;saz 1.2 1.0;saz_electric 0.9 0.5;cura 1.0 0.5;" +
        "cumbus 0.2 0.2;tar_lute 0.7 0.7;setar 0.8 0.8;tanbur 2.0 0.6;santur 1.0 0.5;santur_soft 1.3 0.9;rubab 0.4 0.3;yemeni_oud 0.3 0.2;nylon_guitar 0.7 0.6;" +
        "nylon_bright 0.5 0.4;nylon_soft 0.6 0.6;steel_guitar 1.5 0.8;steel_fingers 1.2 0.8;twelve_string 1.1 0.9;steel_muted 0.4 0.4;resonator_guitar 1.1 0.7;" +
        "parlor_guitar 1.0 0.7;jazz_guitar 2.3 1.1;clean_electric 2.4 0.9;tremolo_guitar 3.0 1.1;ambient_guitar 3.0 1.3;lead_guitar 2.5 1.5;surf_guitar 1.4 0.9;" +
        "lofi_guitar 2.4 1.1;funk_guitar 0.4 0.4;pedal_steel 1.7 0.9;hawaiian_guitar 2.9 1.2;mandolin 0.6 0.7;mandola 0.8 0.4;banjo 0.2 0.2;banjo_open 0.2 0.2;ukulele 0.8 0.6;" +
        "ukulele_baritone 3.6 1.8;bouzouki 0.6 0.5;baglamas 0.6 0.6;lute 0.6 0.5;zither 1.1 0.6;celtic_harp 1.9 0.7;upright_bass 1.6 0.8;upright_bass_slap 1.0 0.6;" +
        "jazz_bass_soft 1.8 0.9;acoustic_bass 1.6 2.5;finger_bass 2.8 2.8;vintage_bass 1.0 1.0;pick_bass 2.7 2.7;slap_bass 1.8 1.1;muted_bass 0.3 0.3;fretless_bass 3.2 3.4;" +
        "guitarron 0.6 0.3;gimbri 0.3 0.2;piano_bass 2.3 1.3;deep_808 1.2 1.2;timpani 0.4 0.2;rototoms 0.3 0.2;synth_pluck 0.5 0.5;soft_pluck 0.5 0.4;marimba_pluck 0.3 0.3;" +
        "sync_keys 1.6 1.6;pulse_seq 0.3 0.3;vibraphone 3.5 2.6;vibraphone_dry 1.3 2.4;vibraphone_bowed 4.0 4.0;marimba 1.1 0.5;marimba_bass 1.9 2.3;balafon 0.2 0.2;" +
        "xylophone 0.6 0.3;wood_xylophone 0.6 0.3;glockenspiel 0.3 0.8;glockenspiel_soft 0.6 0.9;music_box 0.6 0.4;music_box_old 0.5 0.2;kalimba 0.4 0.2;mbira 0.7 0.6;" +
        "tubular_bells 1.9 2.0;church_bell 1.6 1.2;hand_bells 2.6 1.4;fm_bells 1.1 0.9;crystal_bells 0.9 1.0;singing_bowl 3.9 3.1;crystal_bowl 4.0 3.8;gong 2.0 1.8;" +
        "gamelan 1.1 0.7;wind_chimes 0.9 0.7;glass_harp 4.0 4.0;temple_blocks 0.1 0.1;cowbells_tuned 0.4 0.2;koto 0.8 0.7;shamisen 0.2 0.1;guzheng 0.8 0.5;pipa 0.3 0.2;" +
        "sitar 1.0 0.7;tanpura 0.8 1.1;sarod 0.5 0.4;kora 0.6 0.4;ngoni 0.2 0.2;charango 0.4 0.2;cuatro 1.3 1.4;balalaika 0.4 0.2;cimbalom 1.4 0.8;steel_pan 0.4 0.3;" +
        "handpan 1.0 0.6;handpan_low 0.9 0.5;tongue_drum 0.7 0.4;strings_marcato 1.2 1.4;"
        ).split(";").map { it.trim() }.filter { it.isNotEmpty() }.associate { val p = it.split(" "); p[0] to (p[1].toDouble() to p[2].toDouble()) }

    /** Seconds a stroke stays clearly audible; infinite where the player can hold the note. */
    fun of(id: String, pitch: Double): Double {
        val v = Ranges.voice(id)
        val (a, b) = table[id] ?: return if (v.decays) 0.6 else Double.POSITIVE_INFINITY
        val x = ((pitch - v.lo - 2) / (v.hi - v.lo - 8)).coerceIn(0.0, 1.4)
        return a * (b / a).pow(x)
    }

    /** The table holds notes of velocity 0.45. A softer stroke starts nearer to silence and gets there sooner. */
    fun of(id: String, pitch: Double, vel: Double): Double = of(id, pitch) * (1 + 1.35 * log10(vel.coerceAtLeast(0.02) / 0.45)).coerceIn(0.25, 1.15)
}

/**
 * Keeps the room from falling silent. In a shop half a second of nothing sounds as if the app had died, so wherever the sounding notes,
 * their natural decay included, leave a gap, an accompanying player keeps the harmony ringing: held if the instrument can hold, broken gently if it cannot.
 */
internal object Continuity {
    /** Longest silence between sounds, and the shorter ones allowed at the joins, where two sections each contribute a part. */
    private const val GAP = 0.33
    /** A dance may stop on a beat; calmer music never quite lets go. */
    private fun gap(c: SectionContext) = if (c.plan.still || c.style.energy > 0.5f || c.groove.feel == Feel.DANCE && c.style.energy > 0.42f) GAP else 0.2
    private val ticks = setOf(DrumSound.HAT_CLOSED.ordinal, DrumSound.SNARE_GHOST.ordinal, DrumSound.TAMBOURINE.ordinal)
    private const val JOIN = 0.15

    fun audible(c: SectionContext, n: Note): Double {
        // Hand percussion is mixed far behind the band and does not carry a room alone.
        if (n.role == Role.PERC) return 0.0
        // In calm music a closed hat is a tick far behind the band: a bar of nothing but hats reads as a hole.
        if (n.role == Role.DRUMS && c.style.energy <= 0.5f && n.pitch.toInt() in ticks) return 0.0
        if (n.role == Role.DRUMS) return if (n.vel > 0.28) 0.16 else 0.0
        val id = c.style.instruments[n.role] ?: return 0.0
        val held = n.dur * c.qSec * (if (n.art == Articulation.STACCATO) 0.55 else 1.0)
        if (n.art == Articulation.TREMOLO) return held
        return minOf(held + 0.05, Ring.of(id, n.pitch) * (0.65 + 0.8 * n.vel).coerceAtMost(1.15))
    }

    /** The final ritardando makes a beat last up to half as long again. */
    private fun slowing(c: SectionContext, q: Double) = c.plan.ritard > 0 && q > c.bodyQ - 4

    class Gap(val from: Double, val to: Double)

    /** Stretches of the section, in quarters, in which nothing can be heard. */
    fun gaps(c: SectionContext, notes: List<Note>): List<Gap> {
        val sec = 1 / c.qSec
        val out = ArrayList<Gap>()
        var end = 0.0
        for (n in notes.filter { it.at < c.bodyQ - 1e-6 }.sortedBy { it.at + it.shift * sec }) {
            val heard = audible(c, n)
            // What cannot be heard does not interrupt a silence either.
            if (heard <= 0) continue
            val at = n.at + n.shift * sec
            // A slowing last bar stretches whatever hole is in it.
            val limit = if (end == 0.0) JOIN else if (slowing(c, at)) gap(c) * 0.6 else gap(c)
            if (at - end > limit * sec) out.add(Gap(end, at))
            end = maxOf(end, at + heard * sec / (if (slowing(c, at)) 1.45 else 1.0))
        }
        if (c.bodyQ - end > (if (c.plan.ritard > 0) JOIN * 0.6 else JOIN) * sec) out.add(Gap(end, c.bodyQ))
        return out
    }

    fun fill(c: SectionContext, notes: MutableList<Note>) {
        val gaps = gaps(c, notes)
        if (gaps.isEmpty()) return
        val order = listOf(Role.PAD, Role.CHORDS, Role.ARP, Role.BASS, Role.COUNTER, Role.LEAD).filter { it in c.style.instruments }.let { l -> if (c.plan.still && Role.BASS in l) l - Role.BASS + Role.BASS else l }
        fun holds(r: Role) = Ring.of(c.style.instruments.getValue(r), c.voice(r).let { (it.lo + it.hi) / 2 }).isInfinite()
        // Someone who is playing anyway comes first, the tune's own player last.
        val r = order.filter { c.has(it) && it != c.plan.tune }.let { l -> l.firstOrNull(::holds) ?: l.firstOrNull() } ?: order.firstOrNull { it != c.plan.tune && holds(it) } ?: order.firstOrNull { it != c.plan.tune } ?: order.firstOrNull() ?: return
        val v = c.voice(r)
        val solo = r == Role.LEAD || r == Role.COUNTER || r == Role.BASS
        val rng = c.rng("resonance")
        val sec = 1 / c.qSec
        val mine = notes.filter { it.role == r }
        // In the still centre the resonance is half the music, not a background to it.
        val lift = if (c.plan.still) 1.35 else 1.0
        for (g in gaps) if (holds(r)) {
            var q = maxOf(0.0, g.from - (if (solo) 0.0 else 0.12 * sec))
            val end = if (g.to >= c.bodyQ - 1e-6) c.bodyQ else g.to + (if (solo) 0.0 else 0.15 * sec)
            while (q < end - 0.05 * sec) {
                val span = c.harmony.spans[c.harmony.index(q)]
                val e = minOf(end, if (span.end - q > 0.4 * sec) span.end else end, q + 8 * sec)
                // Let the chord that just ended ring on instead of striking it again.
                val ending = mine.filter { it.at < q - 1e-6 && it.at >= span.start - 1e-6 && it.at + it.dur <= q + 0.7 * sec && it.at + it.dur > q - 0.8 * sec && it.art != Articulation.STACCATO }
                if (ending.isNotEmpty() && e - ending[0].at < 12 * sec) for (n in ending) n.dur = maxOf(n.dur, e - n.at)
                else for ((i, pc) in span.chord.pcs.take(if (solo) 1 else 3).withIndex()) notes.add(Note(r, q, e - q, fold(c.plan.tonic + pc / 100.0, v.lo, v.hi), 0.34 * lift * c.dynamic, Articulation.LEGATO, shift = i * 0.015))
                q = e
            }
        } else {
            // Struck instruments break the chord on the beat, just often enough to stay in the air.
            val ring = Ring.of(c.style.instruments.getValue(r), (v.lo + v.hi) / 2) * 0.85 + gap(c) * 0.6
            val unit = listOf(2.0, 1.0, 0.5, 0.25).firstOrNull { it * c.qSec <= ring } ?: 0.25
            val climb = rng.chance(0.6f)
            var q = if (g.from == 0.0) 0.0 else Math.ceil((g.from + 0.02 * sec) / unit) * unit
            if (q - g.from > gap(c) * sec) q = g.from + 0.1 * sec
            var k = 0
            while (q < g.to - 0.12 * sec) {
                val pcs = c.harmony.at(q).pcs
                val i = if (climb) k % 4 else (4 - k % 4) % 4
                val p = fold(c.plan.tonic + pcs[i % pcs.size] / 100.0, v.lo, v.hi).let { if (i >= pcs.size && it + 12 <= v.hi) it + 12 else it }
                notes.add(Note(r, q, maxOf(unit * 1.4, 1.2 * sec).coerceAtMost(maxOf(unit, c.bodyQ - q)), p, (if (k == 0) 0.42 else 0.36) * lift * c.dynamic))
                q += if (slowing(c, q + unit * 0.5)) unit / 2 else unit; k++
            }
        }
    }
}
