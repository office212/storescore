package com.storescore.engine.export

import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** Masking thresholds per scalefactor band. Short blocks use 3 windows x 13 bands: [window * 13 + band]. */
internal class Masking {
    val energy = FloatArray(39)
    val threshold = FloatArray(39)
    /** Rough number of bits this granule wants (perceptual entropy). */
    var demand = 0f; private set

    fun analyse(x: FloatArray, short: Boolean, lines: Int) {
        if (!short) long(x, lines) else short(x, lines)
        updateDemand(short)
    }

    private fun long(x: FloatArray, lines: Int) {
        val b = Mp3Tables.LONG
        for (s in 0 until 22) {
            var e = 0f; var logs = 0f; var n = 0
            // Pairs of lines: a stationary sine moves energy between neighbouring MDCT lines from block to block.
            var i = b[s]
            while (i < b[s + 1]) {
                val p = x[i] * x[i] + x[i + 1] * x[i + 1]
                e += p
                if (s >= 6) logs += ln(p + 1e-14f)
                n++; i += 2
            }
            energy[s] = e
            // Tone-like bands need more distance to the noise than noise-like ones.
            val tonal = if (s < 6) 0.8f else ((ln(e / n + 1e-14f) - logs / n) / 3f).coerceIn(0f, 1f)
            level[s] = e * (if (tonal > 0f) exp(-LN10 / 10 * (9f + 11f * tonal)) else NOISE)
        }
        spread(SPREAD_LONG, 22, 0)
        for (s in 0 until 22) threshold[s] = max(threshold[s], ATH_LONG[s])
        if (b[21] >= lines) threshold[21] = max(threshold[21], 1f)
    }

    private fun short(x: FloatArray, lines: Int) {
        val b = Mp3Tables.SHORT
        for (w in 0 until 3) {
            for (s in 0 until 13) {
                var e = 0f
                for (i in b[s] until b[s + 1]) { val v = x[w * 192 + i]; e += v * v }
                energy[w * 13 + s] = e
                level[s] = e * 0.06f
            }
            spread(SPREAD_SHORT, 13, w * 13)
            for (s in 0 until 13) threshold[w * 13 + s] = max(threshold[w * 13 + s], ATH_SHORT[s])
        }
    }

    private val level = FloatArray(22)

    private fun spread(matrix: FloatArray, n: Int, at: Int) {
        for (s in 0 until n) {
            var t = 0f
            for (m in 0 until n) t += matrix[s * n + m] * level[m]
            threshold[at + s] = t
        }
    }

    fun updateDemand(short: Boolean) {
        var d = 0f
        for (i in 0 until if (short) 39 else 22) {
            val width = if (short) Mp3Tables.SHORT_WIDTH[i % 13] else Mp3Tables.LONG_WIDTH[i]
            val r = energy[i] / threshold[i]
            if (r > 0.3f) d += width * ln(1f + sqrt(r / width) * 2f)
        }
        demand = d * 1.6f
    }

    companion object {
        private const val LN10 = 2.3025851f
        private val NOISE = 10f.pow(-0.9f)

        private fun hz(line: Double, n: Int) = line * 22050.0 / n
        private fun bark(f: Double) = 13 * atan(0.00076 * f) + 3.5 * atan((f / 7500).pow(2))

        /** Threshold in quiet, with a full-scale sine at 96 dB SPL. A shop never plays that loud, so this errs on the safe side. */
        private fun ath(border: IntArray, n: Int) = FloatArray(border.size - 1) { s ->
            var lowest = 1e9
            for (i in border[s] until border[s + 1]) {
                val k = max(hz(i + 0.5, n), 60.0) / 1000
                val db = 3.64 * k.pow(-0.8) - 6.5 * exp(-0.6 * (k - 3.3) * (k - 3.3)) + 0.001 * k.pow(4.0)
                lowest = min(lowest, db)
            }
            10.0.pow((min(lowest, 60.0) - 102) / 10).toFloat()
        }

        private fun spreading(border: IntArray, n: Int): FloatArray {
            val c = border.size - 1
            val z = DoubleArray(c) { bark(hz((border[it] + border[it + 1]) / 2.0, n)) }
            return FloatArray(c * c) {
                val to = it / c; val from = it % c
                val d = z[to] - z[from]
                val db = if (d >= 0) -12 * d else 27 * d
                (if (to == from) 1.0 else 10.0.pow(db / 10) * min(1.0, (border[to + 1] - border[to]).toDouble() / (border[from + 1] - border[from]))).toFloat()
            }
        }

        private val ATH_LONG = ath(Mp3Tables.LONG, 576)
        private val ATH_SHORT = ath(Mp3Tables.SHORT, 192)
        private val SPREAD_LONG = spreading(Mp3Tables.LONG, 576)
        private val SPREAD_SHORT = spreading(Mp3Tables.SHORT, 192)
    }
}

/**
 * Quantises and codes one granule of one channel.
 *
 * Instead of the standard's two nested search loops, the step size of every band is computed directly from the noise it may carry
 * (the power-law quantiser makes noise proportional to step^1.5 times the mean root of the lines). That fixes the scalefactors.
 * A single search over the global gain then raises or lowers all noise together until the bits fit, which keeps the noise-to-mask ratio
 * equal in all bands.
 */
internal class Mp3Quantizer {
    /** Quantised magnitudes and signs in bitstream order. */
    val ix = IntArray(576)
    private val negative = BooleanArray(576)
    private val x34 = FloatArray(576)

    // Side information.
    var blockType = 0; private set
    var globalGain = 0; private set
    var scale = 0; private set
    var compress = 0; private set
    val subblock = IntArray(3)
    val sf = IntArray(39)
    var bigValues = 0; private set // in lines
    var count1End = 0; private set
    var quadTable = 0; private set
    val tables = IntArray(3)
    var region0 = 0; private set
    var region1 = 0; private set
    var scalefactorBits = 0; private set
    var bits = 0; private set

    // Bands in bitstream order; for short blocks a band is one window of one scalefactor band.
    private var bandCount = 22
    private val start = IntArray(40)
    private val wanted = FloatArray(39)
    private val largest = FloatArray(39)
    private val minus = IntArray(39)
    private var searchStart = 0

    /** Finds the best quantisation of [x] that takes at most [budget] bits including scalefactors. */
    fun encode(x: FloatArray, type: Int, mask: Masking, budget: Int, lines: Int) {
        blockType = type
        val short = type == SHORT_BLOCK
        layout(x, short, lines)
        val base = scalefactors(mask, short)
        if (base == Int.MIN_VALUE) { silent(short); return }
        val room = budget - scalefactorBits

        // Smallest gain (finest step) that fits.
        var lo = max(FINEST, limitForLargest(base)) - 1 // assumed not to fit
        var hi = UNKNOWN
        var step = 4
        var probe = min(max(lo + 1, searchStart), 255 - base)
        while (hi - lo > 1) {
            if (quantize(base + probe, short) <= room) hi = probe else lo = probe
            probe = when {
                hi == UNKNOWN -> { step *= 2; lo + step / 2 }
                hi - lo > step -> max(lo + 1, hi - step).also { step *= 2 }
                else -> (lo + hi) / 2
            }
            if (base + probe > 255) { probe = 255 - base; if (lo >= probe) break }
        }
        val best = if (hi == UNKNOWN) 255 - base else hi
        searchStart = best
        globalGain = base + best
        quantize(globalGain, short)
        // Nothing audible fits: send no data at all, not even scalefactors, so that the budget is never exceeded.
        if (room < 0 || count1End == 0) { silent(short); return }
        bits = finalCount(short) + scalefactorBits
    }

    private fun silent(short: Boolean) {
        ix.fill(0); sf.fill(0); subblock.fill(0)
        scale = 0; compress = 0; scalefactorBits = 0; globalGain = 0; bigValues = 0; count1End = 0; quadTable = 0
        tables.fill(0); region0 = if (short) 8 else 7; region1 = 0; bits = 0
    }

    private fun layout(x: FloatArray, short: Boolean, lines: Int) {
        var o = 0
        if (!short) {
            bandCount = 22
            for (i in 0..22) start[i] = Mp3Tables.LONG[i]
            for (i in 0 until 576) put(o++, if (i < lines) x[i] else 0f)
        } else {
            bandCount = 39
            val b = Mp3Tables.SHORT
            for (s in 0 until 13) for (w in 0 until 3) {
                start[s * 3 + w] = o
                for (i in b[s] until b[s + 1]) put(o++, if (i < lines / 3) x[w * 192 + i] else 0f)
            }
            start[39] = 576
        }
    }

    private fun put(o: Int, v: Float) {
        negative[o] = v < 0f
        val a = abs(v)
        val r = sqrt(a)
        root[o] = r
        x34[o] = sqrt(a * r)
    }

    private val root = FloatArray(576)

    /** Chooses scalefactors; returns the global gain at which every band has exactly its allowed noise, or MIN_VALUE for silence. */
    private fun scalefactors(mask: Masking, short: Boolean): Int {
        var top = -1e9f
        for (b in 0 until bandCount) {
            var roots = 0f; var m = 0f
            for (i in start[b] until start[b + 1]) { roots += root[i]; if (x34[i] > m) m = x34[i] }
            largest[b] = m
            if (m < 1e-9f) { wanted[b] = Float.NaN; continue }
            val allowed = mask.threshold[if (short) b % 3 * 13 + b / 3 else b]
            val noise = 210f + 4f * (2f / 3f) * log2(6.75f * allowed / roots)
            // Coarser than "all lines become zero" has no meaning.
            val zero = 210f + 16f / 3f * log2(m / 0.5946f)
            wanted[b] = min(noise, zero)
            top = max(top, wanted[b])
        }
        if (top < -1e8f) return Int.MIN_VALUE

        subblock.fill(0)
        if (short) for (w in 0 until 3) {
            var windowTop = -1e9f
            for (s in 0 until 13) { val g = wanted[s * 3 + w]; if (!g.isNaN()) windowTop = max(windowTop, g) }
            if (windowTop > -1e8f) subblock[w] = floor((top - windowTop) / 8f + 0.25f).toInt().coerceIn(0, 7)
        }
        // Without enough range in the scalefactors the overall gain has to come down to what the neediest band can reach.
        fun reach(sc: Int): Float {
            var g = top
            for (b in 0 until bandCount) {
                if (wanted[b].isNaN()) continue
                g = min(g, wanted[b] + sub(b, short) + limit(b, short) * (2 shl sc) + 1.5f)
            }
            return g
        }
        val fine = reach(0); val coarse = reach(1)
        scale = if (fine >= top - 2f || fine >= coarse - 2f) 0 else 1
        val g = if (scale == 0) fine else coarse
        val unit = 2 shl scale
        var s1 = 0; var s2 = 0
        val split = if (short) 18 else 11
        val coded = if (short) 36 else 21
        for (b in 0 until 39) {
            sf[b] = if (b >= coded || b >= bandCount || wanted[b].isNaN()) 0
            else floor((g - sub(b, short) - wanted[b]) / unit + 0.6f).toInt().coerceIn(0, limit(b, short))
            if (b < split) s1 = max(s1, sf[b]) else s2 = max(s2, sf[b])
        }
        pickCompress(s1, s2, split, coded - split)
        for (b in 0 until bandCount) minus[b] = sf[b] * unit + sub(b, short)
        return floor(g + 0.5f).toInt()
    }

    private fun sub(b: Int, short: Boolean) = if (short) 8 * subblock[b % 3] else 0

    private fun limit(b: Int, short: Boolean) = if (short) (if (b < 18) 15 else if (b < 36) 7 else 0) else (if (b < 11) 15 else if (b < 21) 7 else 0)

    private fun pickCompress(s1: Int, s2: Int, n1: Int, n2: Int) {
        scalefactorBits = Int.MAX_VALUE
        for (c in 0 until 16) {
            val a = Mp3Tables.SLEN[c] shr 2; val b = Mp3Tables.SLEN[c] and 3
            if (s1 >= (1 shl a) || s2 >= (1 shl b)) continue
            val t = n1 * a + n2 * b
            if (t < scalefactorBits) { scalefactorBits = t; compress = c }
        }
    }

    /** The finest offset at which no value exceeds what the tables can code. */
    private fun limitForLargest(base: Int): Int {
        var o = -base
        for (b in 0 until bandCount) if (largest[b] > 0f) {
            val g = 210 + minus[b] + 16f / 3f * log2(largest[b] / 8200f)
            o = max(o, floor(g).toInt() + 1 - base)
        }
        return o
    }

    /** Quantises with one global gain and estimates the bits with a quick region split. */
    private fun quantize(gain: Int, short: Boolean): Int {
        for (b in 0 until bandCount) {
            val k = STEP[gain - minus[b] + STEP_ZERO]
            if (largest[b] * k < 0.5946f) { ix.fill(0, start[b], start[b + 1]); continue }
            for (i in start[b] until start[b + 1]) ix[i] = (x34[i] * k + 0.4054f).toInt()
        }
        var end = 576
        while (end > 0 && ix[end - 1] == 0 && ix[end - 2] == 0) end -= 2
        // Quadruples of values up to one at the top, pairs below.
        var big = end
        while (big > 0 && ix[big - 1] <= 1 && ix[big - 2] <= 1) big -= 2
        if ((end - big) % 4 != 0) { if (end + 2 <= 576) end += 2 else big += 2 }
        bigValues = big; count1End = end
        var a = 0; var b = 0
        val qa = Mp3Tables.QUADS[0].length; val qb = Mp3Tables.QUADS[1].length
        var i = big
        while (i < end) {
            val q = ix[i] * 8 + ix[i + 1] * 4 + ix[i + 2] * 2 + ix[i + 3]
            val signs = Integer.bitCount(q)
            a += qa[q] + signs; b += qb[q] + signs
            i += 4
        }
        quadTable = if (b < a) 1 else 0
        var total = min(a, b)
        if (blockType != LONG_BLOCK) {
            region0 = if (short) 8 else 7
            region1 = 0
            val r = min(big, 36)
            tables[0] = pickTable(0, r); total += tableBits
            tables[1] = pickTable(r, big); total += tableBits
            tables[2] = 0
        } else {
            var n = 0
            while (n < 22 && Mp3Tables.LONG[n] < big) n++
            region0 = (n / 3 - 1).coerceIn(0, 15)
            region1 = (n * 2 / 3 - region0 - 2).coerceIn(0, 7)
            val r0 = min(big, Mp3Tables.LONG[region0 + 1]); val r1 = min(big, Mp3Tables.LONG[region0 + region1 + 2])
            tables[0] = pickTable(0, r0); total += tableBits
            tables[1] = pickTable(r0, r1); total += tableBits
            tables[2] = pickTable(r1, big); total += tableBits
        }
        lastTotal = total
        return total
    }

    private var lastTotal = 0
    private var tableBits = 0

    private fun pickTable(from: Int, to: Int): Int {
        if (from >= to) { tableBits = 0; return 0 }
        var m = 0
        for (i in from until to) if (ix[i] > m) m = ix[i]
        if (m == 0) { tableBits = 0; return 0 }
        if (m > 15) {
            val c = ESCAPE_COST
            var sum = 0L; var escapes = 0
            var i = from
            while (i < to) {
                var x = ix[i]; var y = ix[i + 1]
                if (x > 14) { x = 15; escapes++ }
                if (y > 14) { y = 15; escapes++ }
                sum += c[x * 16 + y]
                i += 2
            }
            return escapeTable(m, sum, escapes)
        }
        val k = CLASS_OF[m]
        val c = COST[k]!!
        var sum = 0L
        var i = from
        while (i < to) { sum += c[ix[i] * 16 + ix[i + 1]]; i += 2 }
        return pickPacked(k, sum)
    }

    private fun escapeTable(m: Int, sum: Long, escapes: Int): Int {
        var t = 16; while (m - 15 >= (1 shl Mp3Tables.LINBITS[t])) t++
        var u = 24; while (m - 15 >= (1 shl Mp3Tables.LINBITS[u])) u++
        val a = (sum and 0xFFFFF).toInt() + escapes * Mp3Tables.LINBITS[t]
        val b = (sum shr 20 and 0xFFFFF).toInt() + escapes * Mp3Tables.LINBITS[u]
        tableBits = min(a, b)
        return if (a <= b) t else u
    }

    private fun pickPacked(k: Int, sum: Long): Int {
        val t = CLASSES[k]
        var best = (sum and 0xFFFFF).toInt(); var at = t[0]
        if (t.size > 1) { val v = (sum shr 20 and 0xFFFFF).toInt(); if (v < best) { best = v; at = t[1] } }
        if (t.size > 2) { val v = (sum shr 40 and 0xFFFFF).toInt(); if (v < best) { best = v; at = t[2] } }
        tableBits = best
        return at
    }

    // Per-band prefix sums for the exhaustive region search.
    private val prefix = Array(8) { LongArray(23) }
    private val bandMax = IntArray(22)
    private val escapesUpTo = IntArray(23)

    /** For normal blocks, tries every split into three regions. Returns the exact number of Huffman bits. */
    private fun finalCount(short: Boolean): Int {
        if (blockType != LONG_BLOCK || bigValues == 0) return lastTotal
        val l = Mp3Tables.LONG
        var bands = 0
        while (bands < 22 && l[bands] < bigValues) bands++
        for (b in 0 until bands) {
            val e = min(l[b + 1], bigValues)
            var m = 0
            for (i in l[b] until e) if (ix[i] > m) m = ix[i]
            bandMax[b] = m
            for (k in 1..6) {
                // Classes too small for this band can never cover it.
                var s = 0L
                if (k >= (if (m > 15) 7 else CLASS_OF[m])) {
                    val c = COST[k]!!
                    var i = l[b]
                    while (i < e) { s += c[ix[i] * 16 + ix[i + 1]]; i += 2 }
                }
                prefix[k][b + 1] = prefix[k][b] + s
            }
            var s = 0L; var esc = 0
            var i = l[b]
            while (i < e) {
                var x = ix[i]; var y = ix[i + 1]
                if (x > 14) { x = 15; esc++ }
                if (y > 14) { y = 15; esc++ }
                s += ESCAPE_COST[x * 16 + y]; i += 2
            }
            prefix[7][b + 1] = prefix[7][b] + s
            escapesUpTo[b + 1] = escapesUpTo[b] + esc
        }
        var others = lastTotal
        // The quick estimate consists of quads plus pairs; keep the quads.
        val r0q = min(bigValues, l[region0 + 1]); val r1q = min(bigValues, l[region0 + region1 + 2])
        pickTable(0, r0q); others -= tableBits
        pickTable(r0q, r1q); others -= tableBits
        pickTable(r1q, bigValues); others -= tableBits
        var best = Int.MAX_VALUE; var b0 = 0; var b1 = 0
        for (a in 0..min(15, bands - 1)) {
            rangeTable(0, a + 1); val first = tableBits
            if (first >= best) break
            for (c in 0..7) {
                val x = min(a + 1, bands); val y = min(a + c + 2, bands)
                if (a + c + 2 > 22) break
                rangeTable(x, y); val second = tableBits
                if (first + second >= best) break
                rangeTable(y, bands)
                if (first + second + tableBits < best) { best = first + second + tableBits; b0 = a; b1 = c }
                if (y == bands) break
            }
        }
        region0 = b0; region1 = b1
        val y = min(b0 + b1 + 2, bands)
        tables[0] = rangeTable(0, min(b0 + 1, bands)); tables[1] = rangeTable(min(b0 + 1, bands), y); tables[2] = rangeTable(y, bands)
        return others + best
    }

    private fun rangeTable(from: Int, to: Int): Int {
        var m = 0
        for (b in from until to) if (bandMax[b] > m) m = bandMax[b]
        if (m == 0) { tableBits = 0; return 0 }
        if (m > 15) return escapeTable(m, prefix[7][to] - prefix[7][from], escapesUpTo[to] - escapesUpTo[from])
        val k = CLASS_OF[m]
        return pickPacked(k, prefix[k][to] - prefix[k][from])
    }

    /** Writes scalefactors and Huffman data; exactly [bits] bits. */
    fun write(out: BitWriter) {
        if (bits == 0) return
        val short = blockType == SHORT_BLOCK
        val s1 = Mp3Tables.SLEN[compress] shr 2; val s2 = Mp3Tables.SLEN[compress] and 3
        val split = if (short) 18 else 11
        for (b in 0 until if (short) 36 else 21) out.put(sf[b], if (b < split) s1 else s2)
        val e0: Int; val e1: Int
        if (blockType != LONG_BLOCK) { e0 = min(36, bigValues); e1 = bigValues }
        else { e0 = min(bigValues, Mp3Tables.LONG[region0 + 1]); e1 = min(bigValues, Mp3Tables.LONG[region0 + region1 + 2]) }
        pairs(out, 0, e0, tables[0]); pairs(out, e0, e1, tables[1]); pairs(out, e1, bigValues, tables[2])
        val q = Mp3Tables.QUADS[quadTable]
        var i = bigValues
        while (i < count1End) {
            val k = ix[i] * 8 + ix[i + 1] * 4 + ix[i + 2] * 2 + ix[i + 3]
            out.put(q.code[k], q.length[k])
            for (j in i until i + 4) if (ix[j] != 0) out.put(if (negative[j]) 1 else 0, 1)
            i += 4
        }
    }

    private fun pairs(out: BitWriter, from: Int, to: Int, table: Int) {
        if (table == 0) return
        val p = Mp3Tables.PAIRS[table]!!; val lin = Mp3Tables.LINBITS[table]
        var i = from
        while (i < to) {
            val x = ix[i]; val y = ix[i + 1]
            val cx = min(x, 15); val cy = min(y, 15)
            out.put(p.code[cx * 16 + cy], p.length[cx * 16 + cy])
            if (lin > 0 && cx == 15) out.put(x - 15, lin)
            if (x != 0) out.put(if (negative[i]) 1 else 0, 1)
            if (lin > 0 && cy == 15) out.put(y - 15, lin)
            if (y != 0) out.put(if (negative[i + 1]) 1 else 0, 1)
            i += 2
        }
    }

    private companion object {
        /** Noise 27 dB under the masking threshold is as fine as it gets; bits beyond that would be wasted. */
        const val FINEST = -24
        const val UNKNOWN = 1000
        const val STEP_ZERO = 200
        /** 2^(-3/16 (gain - 210)) for effective gains from -200 on. */
        val STEP = FloatArray(STEP_ZERO + 256) { 2.0.pow(-0.1875 * (it - STEP_ZERO - 210)).toFloat() }

        fun log2(v: Float) = ln(v) * 1.442695f

        /** Tables grouped by the largest value they can code. */
        val CLASSES = arrayOf(intArrayOf(), intArrayOf(1), intArrayOf(2, 3), intArrayOf(5, 6), intArrayOf(7, 8, 9), intArrayOf(10, 11, 12), intArrayOf(13, 15))
        val CLASS_OF = IntArray(16) { when { it == 0 -> 0; it == 1 -> 1; it == 2 -> 2; it == 3 -> 3; it <= 5 -> 4; it <= 7 -> 5; else -> 6 } }

        /** Code lengths plus sign bits of all tables of a class, packed 20 bits apart so that one addition counts them all. */
        val COST: Array<LongArray?> = Array(7) { k -> if (k == 0) null else pack(CLASSES[k]) }
        val ESCAPE_COST = pack(intArrayOf(16, 24))

        fun pack(tables: IntArray) = LongArray(256) { i ->
            val signs = (if (i shr 4 != 0) 1 else 0) + (if (i and 15 != 0) 1 else 0)
            var v = 0L
            for ((n, t) in tables.withIndex()) v = v or ((Mp3Tables.PAIRS[t]!!.length[i] + signs).toLong() shl (20 * n))
            v
        }
    }
}

/** Appends bits, most significant first, to a growing byte buffer. */
internal class BitWriter(capacity: Int = 8192) {
    var data = ByteArray(capacity); private set
    var size = 0; private set
    private var hold = 0L
    private var held = 0

    fun put(value: Int, bits: Int) {
        if (bits == 0) return
        hold = (hold shl bits) or (value.toLong() and ((1L shl bits) - 1))
        held += bits
        while (held >= 8) {
            if (size == data.size) data = data.copyOf(size * 2)
            held -= 8
            data[size++] = (hold shr held).toByte()
        }
    }

    fun align() { if (held > 0) put(0, 8 - held) }
    val bitCount: Long get() = size * 8L + held

    /** Drops the first [n] bytes. */
    fun discard(n: Int) { System.arraycopy(data, n, data, 0, size - n); size -= n }
    fun reset() { size = 0; held = 0; hold = 0 }
}
