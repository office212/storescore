package com.storescore.engine.compose.western

import com.storescore.engine.compose.HarmonicWorld
import com.storescore.engine.compose.Kind
import com.storescore.engine.compose.Note
import com.storescore.engine.compose.Texture
import com.storescore.engine.compose.Titles
import com.storescore.engine.model.*

/**
 * Composes everything that is neither maqam nor Jewish music, from the top down: a theme is written with care, then a form that states it,
 * varies it, hands it on and brings it home, then parts for the players who are there.
 */
internal object WesternComposer {
    fun compose(style: StyleSpec, request: PieceRequest): Piece = WesternPiece(request, WesternForm.plan(style, Rng.derive(request.seed, style.id), request.durationSec))
}

internal class WesternPiece(override val request: PieceRequest, val plan: Plan) : Piece {
    override val title: L10n = Titles.make(plan.style, plan.seed)
    override val totalFrames: Long = plan.totalFrames
    override val parts: List<PartSpec> = Mix.parts(plan.style)
    override val space: Float = plan.style.space
    override val sections: List<SectionInfo> = plan.sections.map { SectionInfo(it.index, it.startFrame, it.endFrame, it.movement, it.label, it.qpm.toFloat(), it.energy, Math.round(it.tonic).toInt(), it.tune) }
    override fun events(index: Int): List<NoteEvent> = Arranger.write(Stage(plan, plan.sections[index]))
}

/** Hands out the parts of one section. The tune is written first; everyone else listens to it. */
internal object Arranger {
    fun write(c: Stage): List<NoteEvent> {
        val s = c.s; val notes = ArrayList<Note>()
        val tune = s.tune
        if (tune != null) {
            val soft = if (tune == Role.LEAD) 1.0 else 1.08
            c.tune = Singer.play(c, tune, Singer.tones(c), soft, c.band.sweet(tune) - (if (s.still) 3 else 0) + (if (s.occurrence % 4 == 3 && s.level > 0.6) 5 else 0))
            if (c.lone && s.kind == Kind.SOLO && !s.final) c.tune = Bass(c, tune).write()
            else if (c.lone) {
                // Between his own phrases he walks on, or the time would stop.
                val sung = c.tune
                notes += Bass(c, tune).write().filter { n -> sung.none { it.at < n.at + n.dur + 0.4 && it.at + minOf(it.dur, 2.0) > n.at - 0.05 } }.onEach { it.vel *= 0.8 }
            }
            notes += c.tune
            if (c.band.of(tune).id in thirds && c.plan.world == com.storescore.engine.compose.HarmonicWorld.TRIADIC && s.kind == Kind.THEME && (s.theme == 'B' || s.theme == 'A' && s.occurrence >= 2 && s.occurrence % 3 == 2)) inThirds(c, notes)
            else if (bells(c, tune)) underBells(c, notes)
            else if (s.texture == Texture.OCTAVES || s.summit) doubled(c, notes)
        }
        for (r in Role.entries) {
            if (!c.has(r) || r == tune) continue
            when (r) {
                Role.LEAD, Role.COUNTER -> notes += Answer.write(c, r)
                Role.CHORDS, Role.ARP -> notes += Backing(c, r).write(if (r == Role.ARP && c.has(Role.CHORDS) && c.style.accomp !in moving) AccompId.NONE.let { AccompId.ARP_WAVE } else c.style.accomp)
                Role.PAD -> notes += Backing(c, r).pad()
                Role.BASS -> notes += Bass(c).write()
                Role.DRUMS, Role.PERC -> notes += Drummer.write(c, r)
            }
        }
        // Whoever has the tune and nobody to accompany him does it himself, if the instrument can.
        val harmony = c.band.pitched.filter { it != tune && it != Role.BASS && it != Role.COUNTER && c.has(it) }
        if (tune != null && harmony.isEmpty() && c.band.of(tune).complete && s.texture != Texture.ALONE) notes += Backing(c, tune).write(alone(c, c.band.of(tune)))
        // An accompanist who takes the tune steps forward, and the others make room; his place in the mix is that of an accompanist.
        if (tune != null && tune != Role.LEAD && Role.LEAD in c.style.instruments) { val own = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Note, Boolean>()).apply { addAll(c.tune) }; for (n in notes) n.vel = if (n in own) minOf(0.92, n.vel * 1.25) else n.vel * (if (n.role == Role.DRUMS || n.role == Role.PERC) 0.85 else 0.76) }
        return Performer(c).perform(notes)
    }

    /** The other hand of a player without company. */
    private fun alone(c: Stage, p: Player): AccompId {
        val a = c.style.accomp
        if (a != AccompId.NONE && a != AccompId.SUSTAINED && a != AccompId.TREMOLO_BED && a != AccompId.HETEROPHONY) return a
        return if (c.plan.world == HarmonicWorld.MONODIC) AccompId.DRONE else if (p.decays) (if (c.clock.swung) AccompId.STRIDE else AccompId.ARP_WAVE) else AccompId.SUSTAINED
    }

    /** Instruments with paired strings that sing in two voices as a matter of course. */
    private val thirds = setOf("bouzouki", "mandolin")

    private fun inThirds(c: Stage, notes: MutableList<Note>) {
        val tune = c.s.tune ?: return; val v = c.band.of(tune).voice
        val echo = ArrayList<Note>()
        for (n in c.tune) if (n.dur * c.qSec > 0.16 && n.shift > -0.03) {
            val ch = c.chart.at(n.at); val st = c.step(Math.round((n.pitch - c.s.tonic) * 100).toInt(), ch)
            // A third, or a fourth where the third is not in the chord and the note is meant to rest.
            val x = listOf(2, 3).map { c.s.tonic + c.mode.cents(st - it, ch) / 100.0 }.let { l -> if (n.dur * c.qSec > 0.5) l.firstOrNull { ch.has(Math.round((it - c.s.tonic) * 100).toInt()) } ?: l[0] else l[0] }
            if (x >= v.lo - 0.1) echo.add(Note(tune, n.at, n.dur, x, n.vel * 0.74, n.art, shift = 0.006))
        }
        c.echo = echo; notes += echo
    }

    /** Glockenspiels and small bells have no body: in a real arrangement they put the shine on a line that somebody else sings an octave below. */
    private fun bells(c: Stage, tune: Role) = tune == Role.LEAD && c.band.of(tune).voice.lo >= 72 && c.s.kind != Kind.SOLO && carrier(c) != null
    private fun carrier(c: Stage): Role? = c.band.harmonist?.takeIf { r -> r != Role.LEAD && c.has(r) && c.band.of(r).polyphonic && c.band.of(r).let { it.voice.lo <= 66 && it.hands != Hands.FRETS } }

    private fun underBells(c: Stage, notes: MutableList<Note>) {
        val by = carrier(c) ?: return; val v = c.band.of(by).voice
        val echo = ArrayList<Note>()
        for (n in c.tune) if (n.dur * c.qSec > 0.14 && n.shift > -0.03) { val x = n.pitch - 12; if (x in v.lo - 2..v.hi + 2) { echo.add(Note(by, n.at, n.dur, x, minOf(0.8, n.vel * 1.05), n.art, shift = 0.004)); n.vel *= 0.62 } }
        c.echo = echo; notes += echo
    }

    private fun doubled(c: Stage, notes: MutableList<Note>) {
        val tune = c.s.tune ?: return
        val v = c.band.of(tune).voice
        val by = if (v.decays && c.band.of(tune).polyphonic) tune else return
        val mean = c.tune.sumOf { it.pitch } / maxOf(1, c.tune.size)
        val up = mean + 12 <= v.hi + 1
        val echo = ArrayList<Note>()
        for (n in c.tune.toList()) if (n.dur * c.qSec > 0.14 && n.shift > -0.03) { val x = n.pitch + (if (up) 12 else -12); if (x >= v.lo - 5 && x <= v.hi + 2) echo.add(Note(by, n.at, n.dur, x, n.vel * 0.6, n.art, shift = 0.004)) }
        c.echo = echo; notes += echo
    }
}

/** Figures that keep the air moving by themselves. */
internal val moving = setOf(AccompId.ARP_UP, AccompId.ARP_WAVE, AccompId.ALBERTI, AccompId.BROKEN_TENTHS, AccompId.FINGERPICK, AccompId.OSTINATO, AccompId.MUSIC_BOX_FIGURE)
