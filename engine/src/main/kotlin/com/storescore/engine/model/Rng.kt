package com.storescore.engine.model

/**
 * The only source of randomness in the engine. SplitMix64: identical output on every device and JVM,
 * which is what makes "same seed, same track" true. Never use kotlin.random or java.util.Random.
 */
class Rng(seed: Long) {
    private var state = seed

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL
        return mix(state)
    }

    fun nextFloat(): Float = ((nextLong() ushr 40).toInt()) / 16777216f
    fun nextDouble(): Double = (nextLong() ushr 11) * (1.0 / (1L shl 53))

    /** Uniform in 0 until [bound]. */
    fun nextInt(bound: Int): Int {
        require(bound > 0)
        return ((nextLong() ushr 33) % bound).toInt()
    }

    fun range(lo: Float, hi: Float): Float = lo + (hi - lo) * nextFloat()
    fun range(lo: Int, hiInclusive: Int): Int = lo + nextInt(hiInclusive - lo + 1)
    fun chance(p: Float): Boolean = nextFloat() < p
    fun <T> pick(items: List<T>): T = items[nextInt(items.size)]

    /** Picks an index with probability proportional to [weights]. */
    fun weighted(weights: FloatArray): Int {
        var total = 0f
        for (w in weights) total += w
        var x = nextFloat() * total
        for (i in weights.indices) { x -= weights[i]; if (x < 0f) return i }
        return weights.size - 1
    }

    /** Roughly normal, mean 0, standard deviation 1, bounded to about +-3. For humanization. */
    fun gaussian(): Float = (nextFloat() + nextFloat() + nextFloat() + nextFloat() - 2f) * 1.7320508f

    companion object {
        private fun mix(z0: Long): Long {
            var z = z0
            z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
            z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
            return z xor (z ushr 31)
        }

        /** Derives an independent, stable seed. Use it so section N never depends on having composed section N-1. */
        fun derive(seed: Long, vararg salt: Long): Long {
            var h = mix(seed + -0x61c8864680b583ebL)
            for (s in salt) h = mix(h xor (s * -0x4b47d0c5a1a2d3f1L + 0x2545F4914F6CDD1DL))
            return h
        }

        fun derive(seed: Long, label: String): Long {
            var h = -0x340d631b7bdddcdbL // FNV-1a 64
            for (c in label) { h = h xor c.code.toLong(); h *= 0x100000001b3L }
            return derive(seed, h)
        }
    }
}
