package com.storescore.engine.synth

/**
 * Decodes a take while it is being played, 256 frames at a time, straight from the mapped file, and resamples it.
 * Nothing is decoded ahead or kept, so the first note of any instrument is ready at once and long notes cost no memory.
 * The format is described in sounds/build/codec.c, whose decoder this one mirrors.
 */
internal class TakeReader(private val watch: Watch? = null) {
    private var pack: Pack? = null
    private var take: Take? = null
    private var stereo = false
    /** The current block after the last [KEEP] frames before it, as heard: left and right, or one channel. */
    private val a = FloatArray(KEEP + N); private val b = FloatArray(KEEP + N)
    private var have = 0
    /** Position inside the take of the first frame of the current block. */
    private var blockAt = 0
    /** Read position as 32.32 frames from the start of the take; may run past the end of a looped one. */
    private var pos = 0L
    private var synced = false

    // Decoder: predictor memory of up to two channels, and the undecoded rest.
    private val histA = FloatArray(MAXO + N); private val histB = FloatArray(MAXO + N)
    private val bytes = ByteArray(CHUNK + 8); private var byteAt = 0; private var byteEnd = 0; private var filePos = 0
    private var next = 0
    private val co = FloatArray(MAXO)

    val frame: Int get() = (pos ushr 32).toInt()
    /** True once a sound without a loop has been played to its end. */
    val done: Boolean get() = take!!.let { it.loop < 0 && frame >= it.frames - 4 }

    fun open(p: Pack, t: Take, at: Int) { pack = p; take = t; stereo = t.stereo; pos = at.toLong() shl 32; synced = false; told = -1 }
    fun close() { pack = null; take = null }

    fun skip(inc: Long, n: Int) { val from = frame; pos += inc * n; synced = false; if (watch != null) tell(watch, from, frame + TAPS); wrap() }

    /** The first and the last key block [watch] took note of, and with them everything between. */
    private var first = 0; private var told = -1

    /** Names the bytes that playing from frame [from] to [to] would have read. */
    private fun tell(watch: Watch, from: Int, to: Int) {
        val t = take!!; val p = pack!!
        val inB = t.loop in 0..from; val segment = if (inB) t.loop else 0; val end = if (inB || t.loop < 0) t.frames else t.loop
        val index = if (inB) t.indexB else t.indexA; val data = if (inB) t.dataB else t.dataA
        for (key in (maxOf(0, from - KEEP - segment)) / KEY_FRAMES..(minOf(to, end - 1) - segment) / KEY_FRAMES) {
            val start = segment + key * KEY_FRAMES; if (start <= told) continue
            val at = p.key(index, key)
            // How long the last key block is, the file does not say; so it counts as long as it can be.
            val bytes = if (start + KEY_FRAMES < end) p.key(index, key + 1) - at else ((end - start + N - 1) / N) * MAX_BLOCK * (if (stereo) 2 else 1)
            if (watch.reads(p, data + at, bytes + CHUNK)) { if (told < 0) first = start; told = start }
        }
    }

    private fun wrap() {
        val t = take!!
        if (t.loop < 0) return
        val len = (t.frames - t.loop).toLong() shl 32; val end = t.frames.toLong() shl 32
        if (pos < end) return
        while (pos >= end) pos -= len
        // Whoever came in behind the start of the loop has not read that yet.
        if (told >= 0 && first > t.loop) told = -1
    }

    /** Makes the block containing the read position current, from the last key block. The result equals continuous play. */
    private fun sync() {
        val t = take!!; val f = frame
        // The interpolator looks back three frames, across the seam of a loop as well.
        java.util.Arrays.fill(a, 0f); java.util.Arrays.fill(b, 0f)
        val inB = t.loop in 0..f
        val segment = if (inB) t.loop else 0
        val key = (f - segment) / KEY_FRAMES
        if (inB && f - t.loop < KEEP) {
            // Taps reach into what was played before the loop start. The first time round that is the attack, later the
            // loop's end; both are the same sound by construction of the loop, so the attack serves for both.
            seekKey(maxOf(0, (t.loop - 1) / KEY_FRAMES), 0)
            while (next < t.loop) block()
        } else if (key > 0 && (f - segment) % KEY_FRAMES < KEEP) { seekKey(key - 1, segment); while (next < segment + key * KEY_FRAMES) block() }
        else seekKey(key, segment)
        block()
        while (f >= blockAt + have) block()
        synced = true
    }

    private fun seekKey(key: Int, segment: Int) {
        val t = take!!
        filePos = (if (segment > 0) t.dataB else t.dataA) + pack!!.key(if (segment > 0) t.indexB else t.indexA, key)
        byteAt = 0; byteEnd = 0; next = segment + key * KEY_FRAMES
    }

    /** Decodes the next block and keeps the tail of the previous one in front of it. */
    private fun block() {
        val t = take!!
        if (next >= t.frames) { if (t.loop >= 0) seekKey(0, t.loop) else { silence(); return } }
        else if (next == t.loop) seekKey(0, t.loop)
        val inB = t.loop in 0..next
        val segment = if (inB) t.loop else 0; val end = if (inB || t.loop < 0) t.frames else t.loop
        if ((next - segment) % KEY_FRAMES == 0) { java.util.Arrays.fill(histA, 0f); java.util.Arrays.fill(histB, 0f) }
        System.arraycopy(a, have, a, 0, KEEP)
        channel(histA)
        val n = minOf(N, end - next)
        if (stereo) {
            System.arraycopy(b, have, b, 0, KEEP)
            channel(histB)
            for (i in 0 until n) { val m = histA[MAXO + i]; val s = histB[MAXO + i]; a[KEEP + i] = m + s; b[KEEP + i] = m - s }
        } else System.arraycopy(histA, MAXO, a, KEEP, n)
        blockAt = next; have = n; next += n
    }

    private fun silence() {
        System.arraycopy(a, have, a, 0, KEEP); System.arraycopy(b, have, b, 0, KEEP)
        java.util.Arrays.fill(a, KEEP, KEEP + N, 0f); java.util.Arrays.fill(b, KEEP, KEEP + N, 0f)
        blockAt = next; have = N; next += N
    }

    private fun channel(h: FloatArray) {
        // The longest block is 4 + 2 * 16 + 480 bytes.
        if (byteEnd - byteAt < MAX_BLOCK) {
            filePos += byteAt; byteAt = 0; byteEnd = CHUNK
            pack!!.read(filePos, bytes, CHUNK)
        }
        System.arraycopy(h, N, h, 0, MAXO)
        val d = bytes; var o = byteAt
        val order = d[o].toInt(); val st = STEP[d[o + 1].toInt() and 127]
        val widths = (d[o + 2].toInt() and 255) or ((d[o + 3].toInt() and 255) shl 8)
        o += 4
        val c = co
        for (i in 0 until order) { c[i] = ((d[o].toInt() and 255) or (d[o + 1].toInt() shl 8)) * (1f / 4096f); o += 2 }
        var acc = 0L; var fill = 0; var i = MAXO
        for (s in 0..3) {
            val w = (widths ushr (4 * s)) and 15; val stop = i + SUB
            val mask = (1L shl w) - 1; val up = 64 - w
            while (i < stop) {
                var x = 0f
                if (w > 0) {
                    while (fill < w) { acc = acc or ((d[o++].toLong() and 255) shl fill); fill += 8 }
                    x = (((acc and mask) shl up) shr up).toFloat() * st
                    acc = acc ushr w; fill -= w
                }
                // The sums are written in the encoder's order; float addition is not associative.
                var p = 0f
                var k = 0
                while (k + 3 < order) {
                    p += c[k] * h[i - 1 - k]; p += c[k + 1] * h[i - 2 - k]; p += c[k + 2] * h[i - 3 - k]; p += c[k + 3] * h[i - 4 - k]
                    k += 4
                }
                while (k < order) { p += c[k] * h[i - 1 - k]; k++ }
                h[i++] = p + x
            }
        }
        byteAt = o
    }

    /**
     * Adds [n] frames, moving by [inc] (32.32) per frame, to the buses. [tilt] darkens: 0 leaves the sound alone, 1 removes everything
     * above the filter's corner. [z] keeps the filter's two memories.
     */
    fun mix(inc: Long, l: FloatArray, r: FloatArray, off: Int, n: Int, gl: Float, dl: Float, gr: Float, dr: Float, tilt: Float, z: FloatArray) {
        if (!synced) sync()
        val t = take!!
        val bank = SINC[if (inc <= 4900000000L) 0 else if (inc <= 6400000000L) 1 else 2]
        var x = gl; var y = gr; var o = off; val stop = off + n
        var za = z[0]; var zb = z[1]; val hold = 1f - tilt
        val two = stereo
        while (o < stop) {
            // Frames that can be read before the taps leave the current block.
            var at = pos - (blockAt.toLong() shl 32)
            val room = ((have - 4).toLong() shl 32) - at
            if (room <= 0) {
                val before = blockAt + have
                block()
                // The block after a loop's end starts again at the loop: keep position and block in step.
                if (blockAt != before) pos += (blockAt - before).toLong() shl 32
                continue
            }
            val m = minOf((stop - o).toLong(), (room + inc - 1) / inc).toInt()
            var i = 0
            while (i < m) {
                val k = (at ushr 32).toInt() + KEEP - 3
                val w = ((at ushr 23).toInt() and 511) * TAPS
                at += inc
                var s = a[k] * bank[w] + a[k + 1] * bank[w + 1] + a[k + 2] * bank[w + 2] + a[k + 3] * bank[w + 3] +
                    a[k + 4] * bank[w + 4] + a[k + 5] * bank[w + 5] + a[k + 6] * bank[w + 6] + a[k + 7] * bank[w + 7]
                za += CORNER * (s - za); s = za + (s - za) * hold
                var q = s
                if (two) {
                    q = b[k] * bank[w] + b[k + 1] * bank[w + 1] + b[k + 2] * bank[w + 2] + b[k + 3] * bank[w + 3] +
                        b[k + 4] * bank[w + 4] + b[k + 5] * bank[w + 5] + b[k + 6] * bank[w + 6] + b[k + 7] * bank[w + 7]
                    zb += CORNER * (q - zb); q = zb + (q - zb) * hold
                }
                l[o] += s * x; r[o] += q * y; x += dl; y += dr
                o++; i++
            }
            pos += inc * m
            if (t.loop < 0 && frame >= t.frames + 8) break
        }
        z[0] = if (kotlin.math.abs(za) < 1e-12f) 0f else za; z[1] = if (kotlin.math.abs(zb) < 1e-12f) 0f else zb
    }

    companion object {
        const val N = 256
        const val SUB = 64
        const val KEY_FRAMES = 16 * N
        const val MAXO = 16
        const val TAPS = 8
        /** Frames kept from the previous block: the taps before the read position plus those the last block could not serve. */
        const val KEEP = 8
        private const val MAX_BLOCK = 4 + 2 * MAXO + 480
        private const val CHUNK = 1536
        /** One pole at about 1.6 kHz. */
        private const val CORNER = 0.204f
        private val STEP = FloatArray(128) { StrictMath.pow(2.0, it / 4.0 - 6.0).toFloat() }

        /** Kaiser-windowed sinc, 512 positions between two frames. Upward transposition lowers the cutoff, so nothing folds back. */
        private val SINC = arrayOf(table(0.46), table(0.36), table(0.26))

        private fun table(cut: Double): FloatArray {
            val out = FloatArray(512 * TAPS)
            fun i0(x: Double): Double { var s = 1.0; var t = 1.0; for (k in 1..20) { t *= (x / 2 / k) * (x / 2 / k); s += t }; return s }
            for (p in 0 until 512) {
                val f = (p + 0.5) / 512; var sum = 0.0; val c = DoubleArray(TAPS)
                for (k in 0 until TAPS) {
                    val d = k - 3 - f; val u = d / 4.0
                    val win = if (u * u >= 1) 0.0 else i0(5.0 * StrictMath.sqrt(1 - u * u)) / i0(5.0)
                    c[k] = win * (if (d == 0.0) 2 * cut else sn(2 * Math.PI * cut * d) / (Math.PI * d)); sum += c[k]
                }
                for (k in 0 until TAPS) out[p * TAPS + k] = (c[k] / sum).toFloat()
            }
            return out
        }
    }
}
