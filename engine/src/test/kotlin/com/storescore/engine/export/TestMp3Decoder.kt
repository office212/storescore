package com.storescore.engine.export

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Plain decoder for what our encoder may emit (MPEG-1 Layer III, 44.1 kHz, stereo or mid/side, no CRC, no intensity, no mixed blocks),
 * written straight from the formulas of the standard without any shortcut, so that it checks the encoder independently of its fast paths.
 * It throws on any structural inconsistency.
 */
class TestMp3Decoder(private val data: ByteArray) {
    var frames = 0; var midSideFrames = 0; val blockTypes = IntArray(4)
    var delay = 0; var padding = 0; var announcedFrames = 0; var announcedBytes = 0; var firstFrameAt = 0
    var maxPart = 0; var reservoirUse = 0

    private class Bits(val d: ByteArray, var pos: Int) {
        fun get(n: Int): Int { var v = 0; repeat(n) { v = v * 2 + (d[pos shr 3].toInt() shr (7 - (pos and 7)) and 1); pos++ }; return v }
    }

    private class Node { var zero: Node? = null; var one: Node? = null; var value = -1 }
    private fun trie(p: Mp3Tables.Pairs, n: Int, limit: (Int) -> Boolean): Node {
        val root = Node()
        for (v in 0 until n) if (limit(v)) {
            var at = root
            check(p.length[v] > 0) { "missing code $v" }
            for (b in p.length[v] - 1 downTo 0) {
                check(at.value < 0) { "code is not prefix free" }
                at = if (p.code[v] shr b and 1 == 0) at.zero ?: Node().also { at.zero = it } else at.one ?: Node().also { at.one = it }
            }
            check(at.value < 0 && at.zero == null && at.one == null)
            at.value = v
        }
        return root
    }
    private val maxOf = intArrayOf(0, 1, 2, 2, 0, 3, 3, 5, 5, 5, 7, 7, 7, 15, 0, 15) + IntArray(16) { 15 }
    private val pairTries = Array(32) { t -> Mp3Tables.PAIRS[t]?.let { p -> trie(p, 256) { v -> v / 16 <= maxOf[t] && v % 16 <= maxOf[t] } } }
    private val quadTries = Array(2) { trie(Mp3Tables.QUADS[it], 16) { true } }
    private fun read(t: Node, b: Bits): Int { var n = t; while (n.value < 0) n = (if (b.get(1) == 0) n.zero else n.one) ?: error("invalid code"); return n.value }

    private val overlap = Array(2) { Array(32) { DoubleArray(18) } }
    private val v = Array(2) { DoubleArray(1024) }
    private val out = ArrayList<FloatArray>()

    private class Part {
        var length = 0; var big = 0; var gain = 0; var comp = 0; var type = 0
        val tables = IntArray(3); val sub = IntArray(3); var r0 = 0; var r1 = 0; var pre = 0; var scale = 0; var quad = 0; var scfsi = 0
        val sf = IntArray(39); val x = DoubleArray(576)
    }

    /** Decoded interleaved stereo, all frames after the info frame. */
    fun decode(): FloatArray {
        var p = 0
        if (String(data, 0, 3, Charsets.ISO_8859_1) == "ID3") p = 10 + (data[6].toInt() shl 21 or (data[7].toInt() shl 14) or (data[8].toInt() shl 7) or data[9].toInt())
        firstFrameAt = p
        var reservoir = ByteArray(0)
        var first = true
        while (p < data.size) {
            val h = Bits(data, p * 8)
            check(h.get(11) == 0x7FF) { "lost sync at $p" }
            check(h.get(5) == 0b11011) { "wrong version, layer or protection" }
            val rate = Mp3Encoder.BITRATES[h.get(4)]
            check(h.get(2) == 0); val pad = h.get(1); h.get(1)
            check(h.get(2) == 1); val mode = h.get(2); h.get(4)
            check(mode == 0 || mode == 2)
            val size = 144000 * rate / 44100 + pad
            check(p + size <= data.size) { "truncated frame" }
            if (first) { first = false; if (String(data, p + 36, 4) == "Info") { info(p + 40); p += size; continue } }
            val begin = h.get(9); check(h.get(3) == 0); val scfsi = intArrayOf(h.get(4), h.get(4))
            check(begin <= reservoir.size) { "frame $frames reaches back $begin of ${reservoir.size}" }
            reservoirUse = maxOf(reservoirUse, begin)
            val parts = Array(2) { Array(2) { Part() } }
            for (g in 0 until 2) for (c in 0 until 2) parts[g][c].apply {
                length = h.get(12); big = h.get(9); check(big <= 288); gain = h.get(8); comp = h.get(4)
                if (h.get(1) == 1) {
                    type = h.get(2); check(type != 0); check(h.get(1) == 0)
                    tables[0] = h.get(5); tables[1] = h.get(5); for (k in 0 until 3) sub[k] = h.get(3)
                    r0 = if (type == 2) 8 else 7; r1 = 99
                } else { for (k in 0 until 3) tables[k] = h.get(5); r0 = h.get(4); r1 = h.get(3) }
                pre = h.get(1); scale = h.get(1); quad = h.get(1)
                if (g == 1) this.scfsi = scfsi[c]
                maxPart = maxOf(maxPart, length)
            }
            check(h.pos == (p + 36) * 8)
            val main = reservoir.copyOfRange(reservoir.size - begin, reservoir.size) + data.copyOfRange(p + 36, p + size)
            val b = Bits(main, 0)
            for (g in 0 until 2) {
                for (c in 0 until 2) part(parts[g][c], b)
                if (mode == 2) for (i in 0 until 576) {
                    val m = parts[g][0].x[i]; val s = parts[g][1].x[i]
                    parts[g][0].x[i] = (m + s) / sqrt(2.0); parts[g][1].x[i] = (m - s) / sqrt(2.0)
                }
                if (mode == 2) check(parts[g][0].type == parts[g][1].type)
                val pcm = FloatArray(1152)
                for (c in 0 until 2) synth(parts[g][c], c, pcm)
                out += pcm
                blockTypes[parts[g][0].type]++
            }
            if (mode == 2) midSideFrames++
            reservoir = main.copyOfRange(maxOf(0, main.size - 511), main.size)
            frames++
            p += size
        }
        val all = FloatArray(out.size * 1152)
        for ((i, a) in out.withIndex()) a.copyInto(all, i * 1152)
        return all
    }

    /** The original signal: delay and padding cut off as the info frame says. */
    fun decodeTrimmed(): FloatArray {
        val a = decode()
        check(frames == announcedFrames) { "$frames frames, announced $announcedFrames" }
        check(data.size - firstFrameAt == announcedBytes) { "byte count" }
        return a.copyOfRange(2 * (delay + 529), 2 * (delay + 529) + 2 * (frames * 1152 - delay - padding))
    }

    private fun info(at: Int) {
        val b = java.nio.ByteBuffer.wrap(data)
        check(b.getInt(at) == 15)
        announcedFrames = b.getInt(at + 4); announcedBytes = b.getInt(at + 8)
        val t = Bits(data, (at + 12 + 100 + 4 + 21) * 8)
        delay = t.get(12); padding = t.get(12)
        val crcAt = at + 12 + 100 + 4 + 34
        check(Mp3Encoder.crc16(0, data.copyOfRange(firstFrameAt, crcAt), crcAt - firstFrameAt) == (b.getShort(crcAt).toInt() and 0xFFFF)) { "info CRC" }
    }

    private fun part(p: Part, b: Bits) {
        val end = b.pos + p.length
        if (p.length == 0) { check(p.big == 0); return }
        check(p.scfsi == 0)
        val s1 = Mp3Tables.SLEN[p.comp] / 4; val s2 = Mp3Tables.SLEN[p.comp] % 4
        val short = p.type == 2
        for (i in 0 until if (short) 36 else 21) p.sf[i] = b.get(if (i < (if (short) 18 else 11)) s1 else s2)
        val q = IntArray(576)
        val l = Mp3Tables.LONG
        val e0 = if (short) 36 else l[p.r0 + 1]
        val e1 = if (p.type != 0) 576 else l[p.r0 + p.r1 + 2]
        var i = 0
        while (i < 2 * p.big) {
            val t = p.tables[if (i < e0) 0 else if (i < e1) 1 else 2]
            if (t != 0) {
                val pair = read(pairTries[t] ?: error("table $t"), b)
                for (k in 0 until 2) {
                    var x = if (k == 0) pair / 16 else pair % 16
                    if (x == 15) x += b.get(Mp3Tables.LINBITS[t])
                    if (x != 0 && b.get(1) == 1) x = -x
                    q[i + k] = x
                }
            }
            i += 2
        }
        while (b.pos < end) {
            check(i + 4 <= 576)
            val x = read(quadTries[p.quad], b)
            for (k in 0 until 4) if (x shr (3 - k) and 1 == 1) q[i + k] = if (b.get(1) == 1) -1 else 1
            i += 4
        }
        check(b.pos == end) { "part length off by ${b.pos - end}" }
        val unit = if (p.scale == 1) 1.0 else 0.5
        fun dequant(n: Int, g: Double) = (if (n < 0) -1 else 1) * abs(n).toDouble().pow(4.0 / 3) * 2.0.pow(g)
        if (!short) {
            for (s in 0 until 22) for (k in l[s] until l[s + 1]) p.x[k] = dequant(q[k], (p.gain - 210) / 4.0 - unit * (if (s < 21) p.sf[s] else 0))
        } else {
            var o = 0; val sb = Mp3Tables.SHORT
            // Stored as [subband * 18 + window * 6 + line] for the transform.
            for (s in 0 until 13) for (w in 0 until 3) for (k in sb[s] until sb[s + 1])
                p.x[k / 6 * 18 + w * 6 + k % 6] = dequant(q[o++], (p.gain - 210 - 8 * p.sub[w]) / 4.0 - unit * (if (s < 12) p.sf[s * 3 + w] else 0))
        }
    }

    private fun synth(p: Part, c: Int, pcm: FloatArray) {
        val x = p.x
        if (p.type != 2) for (b in 1 until 32) for (i in 0 until 8) {
            val a = doubleArrayOf(-0.6, -0.535, -0.33, -0.185, -0.095, -0.041, -0.0142, -0.0037)[i]
            val cs = 1 / sqrt(1 + a * a); val ca = a / sqrt(1 + a * a)
            val u = x[b * 18 - 1 - i]; val d = x[b * 18 + i]
            x[b * 18 - 1 - i] = u * cs - d * ca; x[b * 18 + i] = d * cs + u * ca
        }
        val time = Array(32) { DoubleArray(18) }
        for (b in 0 until 32) {
            val y = DoubleArray(36)
            if (p.type != 2) {
                for (i in 0 until 36) { var s = 0.0; for (k in 0 until 18) s += x[b * 18 + k] * COS36[i][k]; y[i] = s * Mp3Analysis.WINDOWS[p.type][i] }
            } else for (w in 0 until 3) for (i in 0 until 12) {
                var s = 0.0; for (k in 0 until 6) s += x[b * 18 + w * 6 + k] * cos(PI / 24 * (2 * i + 7) * (2 * k + 1))
                y[6 + 6 * w + i] += s * sin(PI / 12 * (i + 0.5))
            }
            for (i in 0 until 18) {
                time[b][i] = (y[i] + overlap[c][b][i]) * (if (b % 2 == 1 && i % 2 == 1) -1 else 1)
                overlap[c][b][i] = y[18 + i]
            }
        }
        val vv = v[c]
        for (s in 0 until 18) {
            System.arraycopy(vv, 0, vv, 64, 960)
            for (i in 0 until 64) { var t = 0.0; for (k in 0 until 32) t += SYNTH[i][k] * time[k][s]; vv[i] = t }
            for (j in 0 until 32) {
                var t = 0.0
                for (i in 0 until 8) {
                    t += vv[i * 128 + j] * 32 * Mp3Tables.WINDOW[i * 64 + j]
                    t += vv[i * 128 + 96 + j] * 32 * Mp3Tables.WINDOW[i * 64 + 32 + j]
                }
                pcm[2 * (s * 32 + j) + c] = t.toFloat()
            }
        }
    }

    private companion object {
        val COS36 = Array(36) { i -> DoubleArray(18) { k -> cos(PI / 72 * (2 * i + 19) * (2 * k + 1)) } }
        val SYNTH = Array(64) { i -> DoubleArray(32) { k -> cos((16 + i) * (2 * k + 1) * PI / 64) } }
    }
}
