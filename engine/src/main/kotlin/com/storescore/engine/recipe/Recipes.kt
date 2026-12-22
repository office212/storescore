package com.storescore.engine.recipe

import com.storescore.engine.model.*
import kotlin.math.roundToInt

/**
 * Composes from exactly what the listener chose. A request with a recipe goes in, a finished piece comes out; the same request always gives the same piece.
 */
class Recipes(private val catalog: StyleCatalog, private val bank: InstrumentBank, private val composer: Composer, private val fallbackStyleId: () -> String = { catalog.all.first().id }) {
    private val habits by lazy { Habits(catalog.all) }
    private val arranger by lazy { Arranger(bank, habits) }

    /** A style removed in an update must not take the recipe with it. */
    internal fun style(recipe: MusicRecipe): StyleSpec = catalog.find(recipe.styleId) ?: catalog.find(fallbackStyleId()) ?: catalog.all.first()

    internal fun arrangement(request: PieceRequest): Arrangement {
        val recipe = requireNotNull(request.recipe) { "not made from a recipe" }
        return arranger.arrange(recipe, style(recipe), Variation(request.seed))
    }

    /** What the composer is given for this request. */
    fun spec(request: PieceRequest): StyleSpec = arrangement(request).spec

    fun compose(request: PieceRequest): Piece = compose(request, arrangement(request))

    internal fun compose(request: PieceRequest, a: Arrangement): Piece = Ensemble(composer.compose(a.spec, request), a, bank)

    // ---- for the recipe screen ----

    /** Those who will play: the chosen instruments, or the style's own when none is chosen. */
    fun instruments(recipe: MusicRecipe): List<String> = arranger.instruments(recipe, style(recipe))
    /** The chosen one, or the style's own: as long as none is chosen, about half of the proposals stay in it and the others visit its relatives. */
    fun scale(recipe: MusicRecipe): ScaleId = recipe.scale ?: style(recipe).scale
    /** What will be heard: a drum in a style without a beat brings one. */
    fun rhythm(recipe: MusicRecipe): RhythmId = recipe.rhythm ?: style(recipe).rhythm
    fun energy(recipe: MusicRecipe): Float = recipe.energy ?: style(recipe).energy
    /** Quarter notes per minute from the slowest to the fastest proposal. */
    fun bpm(recipe: MusicRecipe): IntRange {
        recipe.bpm?.let { return it..it }
        val s = style(recipe)
        return arranger.range(s, rhythm(recipe), (recipe.energy ?: s.energy) - s.energy).let { it.start.roundToInt()..it.endInclusive.roundToInt() }
    }

    /** All scales, those that go best with the style first. */
    fun scales(recipe: MusicRecipe): List<ScaleId> = style(recipe).let { s -> ScaleId.entries.sortedByDescending { (if (it == s.scale) 9f else 0f) + habits.scales.of(s.category, it) } }
    fun rhythms(recipe: MusicRecipe): List<RhythmId> = style(recipe).let { s -> RhythmId.entries.sortedByDescending { (if (it == s.rhythm) 9f else 0f) + habits.rhythms.of(s.category, it) } }

    /** "Oud, Qanun and Darbuka"; the style's name when the instruments are its own. */
    fun name(recipe: MusicRecipe): L10n =
        if (recipe.instruments.none(bank::has)) style(recipe).name else Words.list(instruments(recipe).map { bank.info(it).name })

    /** Everybody heard in a piece made from [request], for the certificate and the export. */
    fun players(request: PieceRequest): List<String> = arrangement(request).let { a ->
        (a.spec.instruments.map { (role, id) -> request.mixer.of(role).instrumentId ?: id } + a.desks.values.flatten()).distinct()
    }

    fun feed(recipe: MusicRecipe, seed: Long, lengthSec: Int = DEFAULT_LENGTH, like: PieceRequest? = null): ProposalFeed = ProposalFeed(this, recipe, seed, lengthSec, like)

    companion object { const val DEFAULT_LENGTH = 210 }

    internal fun propose(request: PieceRequest, index: Int): Proposal {
        val a = arrangement(request)
        val spec = a.spec
        val lead = spec.instruments[Role.LEAD]
        return Proposal(
            index, request, composer.compose(spec, request).title,
            Words.character(spec, spec.bpmLow, spec.tonics.first(), lead?.let(bank::info), a.partner?.let(bank::info), a.cast, alone = a.instruments.none { it != lead && !bank.info(it).kit }),
            spec.bpmLow, spec.instruments.entries.sortedBy { it.key }.associate { it.key to it.value },
        )
    }
}

/** Ignores the live mixer, which changes the balance and not the piece. */
fun PieceRequest.sameMusic(o: PieceRequest?): Boolean = o != null && seed == o.seed && styleId == o.styleId && durationSec == o.durationSec && recipe == o.recipe
