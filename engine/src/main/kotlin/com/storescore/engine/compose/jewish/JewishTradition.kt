package com.storescore.engine.compose.jewish

import com.storescore.engine.compose.Titles
import com.storescore.engine.compose.Tradition
import com.storescore.engine.model.*
import java.util.concurrent.ConcurrentHashMap

/**
 * Hasidic, klezmer and other Jewish music: nigunim in two to four strains, wedding dances with a step of their own, doina and recitative.
 * Styles in a maqam belong to the maqam composer, whoever sings them.
 */
internal object JewishTradition : Tradition {
    private val harmonies = setOf(HarmonyId.HASIDIC_MINOR, HarmonyId.HASIDIC_FREYGISH, HarmonyId.HASIDIC_MAJOR, HarmonyId.KLEZMER)

    override fun plays(style: StyleSpec): Boolean = !style.scale.maqam && (style.category == StyleCategory.HASIDIC || style.harmony in harmonies)

    override fun compose(style: StyleSpec, request: PieceRequest): Piece = JewishPiece(style, request, SetPlan.plan(style, Rng.derive(request.seed, style.id), request.durationSec, request.seed))
}

internal class JewishPiece(val style: StyleSpec, override val request: PieceRequest, val outline: Outline) : Piece {
    /** Written when first needed and the same whoever asks first. */
    private val tunes = ConcurrentHashMap<Int, Tune>()

    override val title: L10n = Titles.make(style, outline.seed)
    override val totalFrames: Long = outline.totalFrames
    override val parts: List<PartSpec> = Mix.parts(style, outline)
    override val space: Float = style.space
    override val sections: List<SectionInfo> = outline.sections.map { s ->
        val label = when (s.part) { Part.INTRO -> "Intro"; Part.BRIDGE -> "Bridge"; Part.FREE -> if (s.tune.free == Genre.DOINA) "Doina" else "Recitative"; Part.ENDING -> "Ending"; else -> s.letter.toString() }
        // Where the two trade halves of a strain, the second one has the tune as well: naming it keeps both halves as written.
        val second = Role.COUNTER in s.roles && (s.second == Second.LEADS || s.second == Second.TRADES && s.part == Part.STRAIN)
        SectionInfo(s.index, s.startFrame, s.endFrame, s.tune.index, label, s.bpm.toFloat(), s.level.toFloat(), s.tonic, if (second) Role.COUNTER else outline.leader)
    }

    fun tune(t: TunePlan): Tune = tunes.getOrPut(t.index) {
        val pop = style.harmony == HarmonyId.POP_MINOR || t.genre == Genre.SIMCHA || t.genre == Genre.POP && style.melody == MelodyId.HOOK
        TuneWriter(t.genre, t.meter, t.mode, style.density.toDouble(), t.barSec, t.compass, pop, t.seed).write(t.form, t.bars)
    }

    override fun events(index: Int): List<NoteEvent> = Performer.play(outline, index, ::tune)
}

/** Starting balance: the tune in front, the second voice at its shoulder, the band behind them. */
internal object Mix {
    fun parts(style: StyleSpec, o: Outline): List<PartSpec> {
        val g = o.tunes[0].genre
        val dry = 0.05f + 0.55f * style.space
        val stabs = g.mood == Mood.DANCE || g == Genre.MARCH || g == Genre.WALTZ || g == Genre.ZHOK
        return Role.entries.filter { it in style.instruments }.map { r ->
            val id = style.instruments.getValue(r); val p = Player(id)
            val gain = if (r == o.leader) 0f else when (r) {
                Role.LEAD -> 0f
                Role.COUNTER -> -5.5f
                // A plucked or struck chord cuts through where a held one lies under the tune.
                Role.CHORDS -> if (stabs) (if (p.decays) -9f else -4.5f) else if (p.decays) (if (g.mood == Mood.POP) -10.5f else -5.5f) else if (g.mood == Mood.SLOW) -2.5f else -6f
                Role.ARP -> -6.5f
                Role.PAD -> -10.5f
                Role.BASS -> if (g.mood == Mood.DANCE || g.mood == Mood.POP) -4.5f else -3f
                Role.DRUMS -> -11f + 2.5f * style.energy + (if ("brush" in id) 2f else 0f)
                Role.PERC -> (if (Role.DRUMS in style.instruments) -6f else -7f) + 2.5f * style.energy
            }
            val pan = when (r) { Role.LEAD -> 0.04f; Role.COUNTER -> 0.34f; Role.CHORDS -> -0.26f; Role.ARP -> 0.3f; Role.PERC -> -0.34f; else -> 0f }
            val send = when (r) { Role.LEAD -> 1f; Role.COUNTER -> 1.1f; Role.CHORDS -> 0.85f; Role.ARP -> 1f; Role.PAD -> 1.2f; Role.BASS -> 0.16f; Role.DRUMS -> 0.4f; Role.PERC -> 0.6f }
            PartSpec(r, id, gain, pan, (dry * send).coerceIn(0f, 1f))
        }
    }
}
