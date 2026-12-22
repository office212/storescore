package com.storescore.engine.recipe

import com.storescore.engine.model.Rng

/**
 * What sets one track of a recipe apart from the next. The whole of it is read from the seed, so a saved request needs nothing else.
 *
 * The low 24 bits of the seed are the character: a position on a sequence that walks through all choices in even steps. The rest is the tune.
 * Counting the character up gives neighbours that differ in everything by about half the possible range; keeping it and changing the rest
 * gives close relatives. Any other seed, a typed one for example, simply lands somewhere.
 */
internal class Variation(val seed: Long) {
    val character: Int = (seed and MASK).toInt()
    private val nuance = Rng(Rng.derive(seed, "nuance"))
    /** Small differences between close relatives, -1..1. */
    val a = nuance.range(-1f, 1f)
    val b = nuance.range(-1f, 1f)

    /** 0 until 1; evenly spread over any run of neighbours. */
    fun at(d: Trait): Double { val x = character * d.step + d.from; return x - Math.floor(x) }

    fun <T> pick(d: Trait, items: List<T>): T = items[(at(d) * items.size).toInt()]

    /** One of [count], each equally often but in no recognisable order: strict turns would sound like a machine. */
    fun turn(label: String, count: Int): Int {
        if (count <= 1) return 0
        val round = List(2 * count) { it % count }.toMutableList()
        val rng = Rng(Rng.derive(Rng.derive(character.toLong() / round.size, label), count.toLong()))
        for (i in round.lastIndex downTo 1) { val j = rng.nextInt(i + 1); val x = round[i]; round[i] = round[j]; round[j] = x }
        return round[character % round.size]
    }

    /** Half of all tracks keep the style's own scale. */
    val ownScale: Boolean get() = at(Trait.SCALE) < .5

    companion object {
        const val BITS = 24
        const val MASK = (1L shl BITS) - 1

        /** Track [index] of the stream [feed]. With [like], the character of that seed throughout. */
        fun seed(feed: Long, index: Long, like: Long? = null): Long {
            val tune = Rng.derive(feed, 0x7475, index) and MASK.inv()
            if (like != null) return tune or (like and MASK)
            // The first one presents the style as it is known; the surprises come after it.
            var first = Rng.derive(feed, 0x6368) and MASK
            while (!Variation(first).ownScale) first++
            return tune or ((first + index) and MASK)
        }
    }
}

/** Steps are irrational and unrelated to each other, and none is near a simple fraction, so neither neighbours nor traits fall into step. */
internal enum class Trait(val step: Double, val from: Double) {
    TEMPO(0.6180339887, .11), TONIC(0.4142135623, .37), MELODY(0.6457513110, .23), TEXTURE(0.4494897427, .71), FORM(0.5677643628, .53),
    CURVE(0.3588989435, .05), ENERGY(0.6055512754, .47), DENSITY(0.4772255750, .83), ORNAMENT(0.3166247903, .61), BASS(0.5497787143, .29), RHYTHM(0.3819660112, .67), SCALE(0.4031242374, .19), CAST(0.5574385243, .41),
}
