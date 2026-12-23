@file:Suppress("unused", "UNUSED_PARAMETER")
package java.security

/** SHA-256 as published in FIPS 180-4. The browser's own only answers later, and the engine wants the number now. */
class MessageDigest private constructor() {
    private val all = java.io.ByteArrayOutputStream()
    fun update(b: ByteArray) = all.write(b)
    fun update(b: Byte) = all.write(b.toInt())
    fun digest(b: ByteArray): ByteArray { update(b); return digest() }
    fun digest(): ByteArray {
        val m = all.toByteArray(); all.reset()
        val p = m.copyOf((m.size + 9 + 63) / 64 * 64); p[m.size] = 0x80.toByte()
        val bits = m.size * 8L; for (i in 0 until 8) p[p.size - 1 - i] = (bits shr (8 * i)).toByte()
        val h = START.copyOf(); val w = IntArray(64)
        for (block in p.indices step 64) {
            for (i in 0 until 16) { var x = 0; for (k in 0 until 4) x = (x shl 8) or (p[block + 4 * i + k].toInt() and 255); w[i] = x }
            for (i in 16 until 64) {
                val a = w[i - 15]; val b = w[i - 2]
                w[i] = w[i - 16] + (a.rotateRight(7) xor a.rotateRight(18) xor (a ushr 3)) + w[i - 7] + (b.rotateRight(17) xor b.rotateRight(19) xor (b ushr 10))
            }
            val s = h.copyOf()
            for (i in 0 until 64) {
                val e = s[4]; val a = s[0]
                val t1 = s[7] + (e.rotateRight(6) xor e.rotateRight(11) xor e.rotateRight(25)) + ((e and s[5]) xor (e.inv() and s[6])) + K[i] + w[i]
                val t2 = (a.rotateRight(2) xor a.rotateRight(13) xor a.rotateRight(22)) + ((a and s[1]) xor (a and s[2]) xor (s[1] and s[2]))
                for (k in 7 downTo 1) s[k] = s[k - 1]
                s[4] += t1; s[0] = t1 + t2
            }
            for (i in 0 until 8) h[i] += s[i]
        }
        return ByteArray(32) { (h[it / 4] shr (24 - 8 * (it % 4))).toByte() }
    }
    companion object {
        fun getInstance(name: String): MessageDigest { require(name == "SHA-256"); return MessageDigest() }
        /** The first bits of the fractional parts of the roots of the first primes, which is how the standard defines them. */
        private val primes = generateSequence(2) { it + 1 }.filter { n -> (2 until n).none { n % it == 0 } }.take(64).toList()
        /** 32 bits after the point of the [root]th root of [n], found bit by bit in whole numbers, because a Double is a little too short. */
        private fun bits(n: Int, root: Int): Int {
            var lo = 0L; var hi = 1L shl 40
            while (hi - lo > 1) { val mid = (lo + hi) / 2; if (tooBig(mid, n, root)) hi = mid else lo = mid }
            return lo.toInt()
        }
        /** Whether (x / 2^32)^root > n. */
        private fun tooBig(x: Long, n: Int, root: Int): Boolean {
            var limbs = intArrayOf(1)
            repeat(root) { limbs = times(limbs, x) }
            val shift = root // the product counts in units of 2^-32 each
            val whole = limbs.drop(shift); var v = 0L; for (i in whole.indices.reversed()) { v = (v shl 32) or (whole[i].toLong() and 0xFFFFFFFFL); if (v > n) return true }
            return v >= n && (v > n || limbs.take(shift).any { it != 0 })
        }
        private fun times(a: IntArray, x: Long): IntArray {
            val lo = x and 0xFFFFFFFFL; val hi = x ushr 32; val out = LongArray(a.size + 2)
            for (i in a.indices) {
                val d = a[i].toLong() and 0xFFFFFFFFL
                var c = d * lo + 0L
                add(out, i, c and 0xFFFFFFFFL); add(out, i + 1, c ushr 32)
                c = d * hi; add(out, i + 1, c and 0xFFFFFFFFL); add(out, i + 2, c ushr 32)
            }
            return IntArray(out.size) { out[it].toInt() }
        }
        private fun add(out: LongArray, at: Int, v: Long) { var i = at; var c = v; while (c != 0L) { val s = out[i] + c; out[i] = s and 0xFFFFFFFFL; c = s ushr 32; i++ } }
        private val K = IntArray(64) { bits(primes[it], 3) }
        private val START = IntArray(8) { bits(primes[it], 2) }
    }
}

class SecureRandom { fun nextInt(): Int = com.storescore.web.js.random(); fun nextLong(): Long = (nextInt().toLong() shl 32) or (nextInt().toLong() and 0xFFFFFFFFL) }
