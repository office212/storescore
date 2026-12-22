package com.storescore.engine.compose

import com.storescore.engine.model.*

/** A note in musical time: [at] and [dur] in quarters from the start of the section, before swing and humanisation. */
internal class Note(
    @JvmField val role: Role, @JvmField var at: Double, @JvmField var dur: Double, @JvmField var pitch: Double, @JvmField var vel: Double,
    @JvmField var art: Articulation = Articulation.NORMAL, @JvmField var glide: Double = Double.NaN,
    /** Deliberate displacement in seconds: strums, grace notes, micro-timing of a groove. */
    @JvmField var shift: Double = 0.0,
    /** Free-rhythm notes are neither swung nor quantised. */
    @JvmField val free: Boolean = false,
)

internal class Span(@JvmField val start: Double, @JvmField val dur: Double, @JvmField val chord: Chord) { val end get() = start + dur }

internal class HarmonyPlan(val spans: List<Span>) {
    fun index(q: Double): Int {
        var lo = 0; var hi = spans.size - 1
        while (lo < hi) { val m = (lo + hi + 1) / 2; if (spans[m].start <= q + 1e-6) lo = m else hi = m - 1 }
        return lo
    }
    fun at(q: Double): Chord = spans[index(q)].chord
}

/** Shared view of one section for all the players. */
internal class SectionContext(val outline: Outline, val plan: SectionPlan) {
    val style = outline.style
    val groove = outline.groove
    val world = harmonicWorld(style.harmony, plan.scale)
    val mode = Mode(plan.scale, plan.tonic)
    val barQ = groove.barQ
    val bodyQ = plan.bars * barQ
    val phraseQ = plan.phraseBars * barQ
    val introQ = plan.extraBars * barQ
    val qSec = 60 / plan.qpm
    val harmony: HarmonyPlan = HarmonyWriter.write(this)
    /** Filled by the melody writer first; accompaniment and counter-lines listen to it. */
    var tune: List<Note> = emptyList()

    fun rng(label: String) = Rng(Rng.derive(plan.seed, label))
    fun themeRng(label: String) = Rng(Rng.derive(plan.themeSeed, label))
    fun has(r: Role) = r in plan.roles
    fun voice(r: Role) = Ranges.forRole(style, r)
    fun phraseStart(p: Int) = introQ + p * phraseQ

    /** Four slots per phrase, whatever the metre; a two-bar phrase splits its bars at the metre's own half. */
    fun slotStart(p: Int, s: Int): Double {
        val b = phraseStart(p)
        return if (plan.phraseBars >= 4) b + s * phraseQ / 4 else b + (s / 2) * barQ + (if (s % 2 == 1) groove.split else 0.0)
    }
    fun slotEnd(p: Int, s: Int) = if (s == 3) phraseStart(p) + phraseQ else slotStart(p, s + 1)

    /** Where a hinted tune comes in: the last slot line within six seconds, and never as late as the cadence. */
    val hintQ get() = (2 downTo 0).map { slotStart(0, it) - introQ }.first { it * qSec <= 6.0 || it == 0.0 }

    /** Wedding music: a Jewish tune over a dance beat asks for drive, stops and climbing parts. */
    val simcha = isSimcha(style)

    /**
     * The accompaniment figure of this section. Large bands change colour by who plays; one or two players can only change what their hands do,
     * so contrasting parts and later movements move to a related figure.
     */
    val accomp: AccompId = if (plan.texture != Texture.OWN && plan.texture != Texture.HANDED && plan.texture != Texture.OCTAVES || plan.still || plan.summit) textured() else run {
        val own = style.accomp
        val kin = related.firstOrNull { own in it }
        if (kin == null || style.instruments.size > 4 || plan.kind == Kind.ENDING || (plan.theme == 'A' && plan.themeMovement == 0 && plan.kind != Kind.INTERLUDE)) own
        else Rng(Rng.derive(outline.seed, 61, plan.movement.toLong(), (if (plan.kind == Kind.INTERLUDE) 'I' else plan.theme).code.toLong())).let { r -> if (plan.theme == 'A' && r.chance(0.4f)) own else r.pick(kin) }
    }

    private fun textured(): AccompId {
        val held = listOf(Role.CHORDS, Role.ARP, Role.PAD).firstOrNull { it in style.instruments }?.let { !voice(it).decays } ?: false
        val monodic = world == HarmonicWorld.MONODIC
        return when (plan.texture) {
            Texture.CHORALE -> if (monodic) AccompId.DRONE else if (held || plan.still) AccompId.SUSTAINED else AccompId.BLOCK_SOFT
            Texture.ARPEGGIO, Texture.OCTAVES -> if (plan.texture == Texture.OCTAVES && style.accomp !in quietHands && style.energy >= 0.35f) style.accomp else if (monodic) AccompId.OSTINATO else if (held) (if (style.energy > 0.4f) AccompId.BLOCK_RHYTHMIC else AccompId.ARP_WAVE) else Rng(plan.themeSeed).pick(listOf(AccompId.ARP_WAVE, AccompId.ARP_UP, AccompId.BROKEN_TENTHS))
            Texture.OSTINATO -> AccompId.OSTINATO
            else -> if (plan.still) (if (monodic) AccompId.DRONE else AccompId.SUSTAINED) else style.accomp
        }
    }

    /** Speed of the tune against the beat. A theme that comes back keeps its own. */
    val pace = plan.character?.let { if (plan.themeMovement != plan.movement) 1.0 else it.pace } ?: 1.0

    /** Register of the tune: the still centre stays in the lower part of the instrument, the accompanist's solos in his middle. */
    fun tuneVoice(r: Role): Voice = voice(r).let { if (plan.still && it.hi - it.lo > 15) Voice(it.lo + 1, it.lo + 14, it.breathes, it.decays, it.tremolo) else if (plan.summit && style.instruments.size == 1) Voice(it.lo + 3, it.hi + 6, it.breathes, it.decays, it.tremolo) else it }

    /** Overall loudness of the section, about 0.8..1.1. */
    val dynamic = 0.78 + 0.2 * plan.level + 0.12 * style.energy
}

internal fun isSimcha(s: StyleSpec) = (s.melody == MelodyId.NIGUN || s.melody == MelodyId.KLEZMER) && s.category == StyleCategory.HASIDIC && Grooves.of(s.rhythm).feel == Feel.DANCE

/** Figures that hold back; a summit asks for more. */
private val quietHands = setOf(AccompId.NONE, AccompId.BLOCK_SOFT, AccompId.SUSTAINED, AccompId.DRONE, AccompId.TREMOLO_BED)

private val related = listOf(
    listOf(AccompId.BROKEN_TENTHS, AccompId.ARP_WAVE, AccompId.ARP_UP, AccompId.BLOCK_SOFT, AccompId.ALBERTI),
    listOf(AccompId.FINGERPICK, AccompId.STRUM_FOLK, AccompId.ARP_UP, AccompId.ARP_WAVE),
    listOf(AccompId.STRUM_POP, AccompId.FINGERPICK, AccompId.STRUM_FOLK),
    listOf(AccompId.JAZZ_COMP, AccompId.BLOCK_SOFT, AccompId.STRIDE),
)
