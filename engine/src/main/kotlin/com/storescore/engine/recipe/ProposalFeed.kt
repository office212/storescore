package com.storescore.engine.recipe

import com.storescore.engine.model.*

/**
 * An endless stream of different tracks from one recipe. The same recipe, seed and length give the same stream, and any place in it can be looked at directly.
 * Thread safe. The first look at an index lays out one piece; keep it off the main thread in a scrolling list.
 */
class ProposalFeed internal constructor(
    private val recipes: Recipes, val recipe: MusicRecipe, val seed: Long, val lengthSec: Int,
    /** Set when this stream was made by [moreLikeThis]. */
    val likeness: Proposal? = null,
) {
    private val seen = object : LinkedHashMap<Int, Proposal>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Proposal>) = size > 200
    }

    /** Free of any work: what [at] will be made from. */
    fun request(index: Int): PieceRequest = request(recipe, seed, index.toLong(), lengthSec, likeness?.request?.seed)

    fun at(index: Int): Proposal {
        require(index >= 0)
        synchronized(seen) { seen[index]?.let { return it } }
        val p = recipes.propose(request(index), index)
        synchronized(seen) { seen[index] = p }
        return p
    }

    /** Same character and same seats, new tunes. */
    fun moreLikeThis(p: Proposal): ProposalFeed = ProposalFeed(recipes, p.request.recipe ?: recipe, Rng.derive(p.request.seed, "more"), lengthSec, p)

    /** The same stream with pieces of another length. */
    fun ofLength(sec: Int): ProposalFeed = ProposalFeed(recipes, recipe, seed, sec, likeness)

    companion object {
        /** Track [index] of the stream [seed]. Sessions that play a recipe use this too, so what plays on is what the stream shows. */
        fun request(recipe: MusicRecipe, seed: Long, index: Long, sec: Int, like: Long? = null, mixer: MixerState = MixerState()) =
            PieceRequest(recipe.styleId, Variation.seed(seed, index, like), sec, mixer, recipe)
    }
}
