package com.storescore.engine.play

import com.storescore.engine.master.LoudnessMeter
import com.storescore.engine.master.MasterConfig
import com.storescore.engine.master.MasterState
import com.storescore.engine.master.Mastering
import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.Composer
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.Piece
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Rng
import com.storescore.engine.model.InstrumentBank
import com.storescore.engine.recipe.EnsembleRenderers
import com.storescore.engine.recipe.Recipes
import com.storescore.engine.synth.SynthBank
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.model.ScoreRendererFactory
import com.storescore.engine.model.StyleCatalog
import com.storescore.engine.model.StyleSpec
import com.storescore.engine.session.PresetSource

/** The makers of music that playback and export are built from. Thread safe as long as the parts are. */
class EngineParts(
    val catalog: StyleCatalog,
    val composer: Composer,
    renderers: ScoreRendererFactory,
    val presets: PresetSource,
    val bank: InstrumentBank = SynthBank,
) {
    val recipes = Recipes(catalog, bank, composer) { presets.fallbackStyleId }
    val renderers: ScoreRendererFactory = EnsembleRenderers(renderers)

    /** Openings made in advance. */
    val readiness = Readiness(this)

    private val pieces = object : LinkedHashMap<PieceRequest, Piece>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<PieceRequest, Piece>) = size > 8
    }

    /** The mixer does not change the notes, so all mixes of a piece share one composition. */
    fun piece(request: PieceRequest): Piece {
        val key = request.copy(mixer = MixerState())
        synchronized(pieces) { pieces[key]?.let { return it } }
        val piece = if (key.recipe != null) recipes.compose(key) else composer.compose(style(request.styleId), key)
        synchronized(pieces) { pieces[key] = piece }
        return piece
    }

    /** A style removed in an update must not silence a shop. */
    fun style(id: String): StyleSpec = catalog.find(id) ?: catalog.find(presets.fallbackStyleId) ?: catalog.all.first()

    /**
     * Like [piece], but a composition that fails is replaced: first by another take on the same style, then by the fallback style.
     * Returns the request that worked.
     */
    fun pieceOrSubstitute(request: PieceRequest): Pair<PieceRequest, Piece> {
        val attempts = listOf(request, request.copy(seed = Rng.derive(request.seed, "again")), request.copy(styleId = presets.fallbackStyleId, recipe = null))
        var problem: Throwable? = null
        for (r in attempts) try { return r to piece(r) } catch (e: Exception) { problem = problem ?: e }
        throw problem!!
    }

    /** [piece] from frame [at] on, mastered. */
    internal fun master(piece: Piece, live: MixerState, at: Long, ceilingDbtp: Double, expected: Double?, state: MasterState?) = Mastering(
        renderers.create(piece, live, at), MasterConfig(ceilingDbtp = ceilingDbtp, totalFrames = piece.totalFrames, startFrame = at, expectedInputLufs = expected), state,
    )

    /** Where [expectedLoudness] listens, [EXCERPT_HOPS] tenths of a second each time: a player that fetches its recordings has to have those here before. */
    fun excerpts(piece: Piece): List<Long> = EXCERPTS.map { (piece.totalFrames * it).toLong() }

    /** Loudness of the unmastered piece from three short excerpts, so that a quiet opening starts at the right level. Null if they are silent. */
    fun expectedLoudness(piece: Piece, mixer: MixerState): Double? {
        val meter = LoudnessMeter()
        val buf = FloatArray(2 * 4410)
        for (at in excerpts(piece)) {
            val source: AudioSource = renderers.create(piece, mixer, at)
            repeat(EXCERPT_HOPS) { meter.process(buf, 0, source.render(buf, 0, 4410)) }
        }
        return meter.integrated.takeIf { it.isFinite() }
    }

    companion object { const val EXCERPT_HOPS = 25; private val EXCERPTS = doubleArrayOf(0.2, 0.5, 0.75) }
}

internal fun frames(seconds: Double) = (seconds * SAMPLE_RATE).toLong()
