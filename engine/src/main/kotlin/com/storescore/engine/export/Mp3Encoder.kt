package com.storescore.engine.export

import com.storescore.engine.model.SAMPLE_RATE
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * MPEG-1 Layer III encoder, constant bit rate, 44.1 kHz stereo, written for this project from the published algorithm
 * (ISO/IEC 11172-3) and the CC0 tables noted in [Mp3Tables]. See docs/MP3.md.
 *
 * Mid/side coding per frame, short blocks on attacks, bit reservoir, and an Info header with the exact encoder delay and padding,
 * so players that honour it reproduce the original length to the sample.
 *
 * Pass [totalFrames] when the target cannot seek; otherwise the Info header is corrected in [finish].
 */
class Mp3Encoder(
    private val sink: ByteSink,
    val bitrateKbps: Int = 192,
    private val totalFrames: Long? = null,
    tag: Id3Tag? = null,
) : AudioEncoder {
    private val rateIndex = BITRATES.indexOf(bitrateKbps).also { require(it >= 9) { "bit rate must be one of 128, 160, 192, 224, 256, 320" } }
    private val cutoffHz = when (bitrateKbps) { 128 -> 16000; 160 -> 17000; 192 -> 18000; 224 -> 19000; else -> 20000 }
    private val lines = (cutoffHz * 576.0 / 22050).toInt() / 6 * 6
    private val bands = (lines + 17) / 18

    private val pcm = FloatArray(2 * 576)
    private var filled = 0
    private var received = 0L

    private val analysis = Array(2) { Mp3Analysis() }
    // Attack detection: recent energies per channel, and which of the two known granules need short blocks.
    private val past = Array(2) { DoubleArray(3) }
    private var shortNext = false
    private var shortNow = false
    private var carry = false
    private var previousType = LONG_BLOCK
    private var pushed = 0L

    // One frame: two granules, two channels.
    private val spectrum = Array(2) { Array(2) { FloatArray(576) } }
    private val types = IntArray(2)
    private var granule = 0
    private val mid = FloatArray(576)
    private val side = FloatArray(576)
    private val masks = Array(2) { Array(4) { Masking() } } // left, right, mid, side
    private val quantizers = Array(2) { Array(2) { Mp3Quantizer() } }
    private val budgets = Array(2) { IntArray(2) }
    private var usualDemand = 0f

    // Bitstream: main data is written continuously; headers are inserted when a frame's space is completely filled.
    private val main = BitWriter(16384)
    private val headers = ArrayDeque<ByteArray>()
    private val headerWriter = BitWriter(64)
    private val frameBuffer = ByteArray(1500)
    private var pendingSpace = 0 // main-data bytes of all frames not yet written out, including the one being encoded
    private var remainder = 0
    private var frames = 0L
    private var audioBytes = 0L
    private var infoAt = 0L
    private var infoSize = 0
    private var crc = 0
    private var finished = false

    init {
        val id3 = tag?.toBytes() ?: ByteArray(0)
        sink.write(id3, 0, id3.size)
        infoAt = id3.size.toLong()
        require(sink.canPatch || totalFrames != null) { "a stream target needs the length in advance" }
        infoSize = frameSize(0)
        val info = infoFrame(totalFrames ?: 0, 0)
        sink.write(info, 0, info.size)
    }

    override fun write(buf: FloatArray, offset: Int, frames: Int) {
        var o = offset; var left = frames
        while (left > 0) {
            val n = min(left, 576 - filled)
            System.arraycopy(buf, 2 * o, pcm, 2 * filled, 2 * n)
            o += n; left -= n; filled += n
            if (filled == 576) { granule(); filled = 0 }
        }
        received += frames
    }

    override fun finish() {
        if (finished) return
        finished = true
        check(totalFrames == null || totalFrames == received) { "announced $totalFrames frames but got $received" }
        val wanted = framesFor(received)
        pcm.fill(0f, 2 * filled)
        while (frames < wanted) { granule(); pcm.fill(0f) }
        // Whatever space is left at the end is padding.
        main.align()
        while (headers.isNotEmpty()) {
            val need = main.size
            if (need < pendingSpace) repeat(pendingSpace - need) { main.put(0, 8) }
            drain()
        }
        if (sink.canPatch) sink.patch(infoAt, infoFrame(received, crc))
    }

    // ---- per granule ----

    private fun granule() {
        var early = false; var late = false
        for (c in 0 until 2) {
            val a = analysis[c]
            a.push(pcm, c, 0)
            val p = past[c]
            for (g in 0 until 6) {
                val e = a.energies[g]
                val usual = (p[0] + p[1] + p[2]) / 3
                if (e > 7 * usual && e > 3e-7) { if (g < 4) early = true else late = true }
                p[0] = p[1]; p[1] = p[2]; p[2] = e
            }
        }
        // An attack in the last third of a granule is covered by the short windows of the next one.
        shortNow = shortNext
        shortNext = early || carry
        carry = late
        if (pushed++ == 0L) return

        val type = when {
            shortNow -> SHORT_BLOCK
            shortNext -> if (previousType == SHORT_BLOCK) SHORT_BLOCK else START_BLOCK
            previousType == SHORT_BLOCK -> STOP_BLOCK
            else -> LONG_BLOCK
        }
        // A start window must be followed by a short one, a stop window comes only after a short one.
        previousType = type
        types[granule] = type
        for (c in 0 until 2) analysis[c].transform(type, bands, spectrum[granule][c])
        if (++granule == 2) { granule = 0; frame() }
    }

    // ---- per frame ----

    private fun frame() {
        for (g in 0 until 2) {
            val short = types[g] == SHORT_BLOCK
            for (c in 0 until 2) masks[g][c].analyse(spectrum[g][c], short, lines)
        }
        val ms = chooseMidSide()
        val first = if (ms) 2 else 0

        val space = frameSize(remainder) - HEADER
        remainder = nextRemainder(remainder)
        val reservoir = pendingSpace - main.size // free bytes in earlier frames
        val average = space * 8
        var demand = 0f
        for (g in 0 until 2) for (c in 0 until 2) demand += masks[g][first + c].demand
        usualDemand = if (usualDemand == 0f) demand else usualDemand + (demand - usualDemand) * 0.02f
        val need = if (usualDemand > 0) demand / usualDemand else 1f
        // Easy frames save into the reservoir, hard ones draw on it.
        val saved = reservoir * 8
        var total = if (need > 1f) average + min(saved * 0.7f, average * (need - 1f)).toInt()
        else max((average * max(0.75f, need)).toInt(), average - max(0, MAX_RESERVOIR * 8 - saved))
        total = min(total, average + saved)

        var left = total; var weightLeft = demand + 4 * FLOOR
        for (g in 0 until 2) for (c in 0 until 2) {
            val w = masks[g][first + c].demand + FLOOR
            val b = min(MAX_PART, (left * (w / weightLeft)).toInt())
            budgets[g][c] = b
            val x = if (!ms) spectrum[g][c] else combine(spectrum[g], if (c == 0) mid else side, c == 0)
            quantizers[g][c].encode(x, types[g], masks[g][first + c], b, lines)
            // What one part leaves over helps the following ones.
            left -= quantizers[g][c].bits
            weightLeft -= w
        }

        val begin = reservoir
        header(ms, begin)
        pendingSpace += space
        for (g in 0 until 2) for (c in 0 until 2) quantizers[g][c].write(main)
        main.align()
        // A decoder can only reach 511 bytes back.
        val free = pendingSpace - main.size
        if (free > MAX_RESERVOIR) repeat(free - MAX_RESERVOIR) { main.put(0, 8) }
        frames++
        drain()
    }

    private fun combine(s: Array<FloatArray>, out: FloatArray, sum: Boolean): FloatArray {
        val l = s[0]; val r = s[1]
        if (sum) for (i in 0 until 576) out[i] = (l[i] + r[i]) * HALF else for (i in 0 until 576) out[i] = (l[i] - r[i]) * HALF
        return out
    }

    private fun chooseMidSide(): Boolean {
        var lr = 0f; var ms = 0f
        for (g in 0 until 2) {
            val short = types[g] == SHORT_BLOCK
            val m = masks[g]
            m[2].analyse(combine(spectrum[g], mid, true), short, lines)
            m[3].analyse(combine(spectrum[g], side, false), short, lines)
            for (b in 0 until if (short) 39 else 22) {
                // Noise in mid and side ends up in both ears, so the stricter ear decides for both.
                val t = min(m[0].threshold[b], m[1].threshold[b])
                m[2].threshold[b] = t; m[3].threshold[b] = t
            }
            m[2].updateDemand(short); m[3].updateDemand(short)
            lr += m[0].demand + m[1].demand; ms += m[2].demand + m[3].demand
        }
        return ms < lr
    }

    // ---- bitstream ----

    private fun frameSize(rest: Int) = 144000 * bitrateKbps / SAMPLE_RATE + (if (rest + 144000 * bitrateKbps % SAMPLE_RATE >= SAMPLE_RATE) 1 else 0)
    private fun nextRemainder(rest: Int) = (rest + 144000 * bitrateKbps % SAMPLE_RATE) % SAMPLE_RATE

    private fun fourBytes(w: BitWriter, padded: Boolean, ms: Boolean) {
        w.put(0xFFF, 12); w.put(1, 1); w.put(1, 2); w.put(1, 1) // MPEG-1, layer III, no CRC
        w.put(rateIndex, 4); w.put(0, 2); w.put(if (padded) 1 else 0, 1); w.put(0, 1)
        w.put(1, 2); w.put(if (ms) 2 else 0, 2) // joint stereo
        w.put(0, 1); w.put(1, 1); w.put(0, 2) // not copyright-restricted, original
    }

    private var padRemainder = 0

    private fun header(ms: Boolean, mainDataBegin: Int) {
        val w = headerWriter
        w.reset()
        val padded = frameSize(padRemainder) > frameSize(0)
        padRemainder = nextRemainder(padRemainder)
        fourBytes(w, padded, ms)
        w.put(mainDataBegin, 9); w.put(0, 3); w.put(0, 8)
        for (g in 0 until 2) for (c in 0 until 2) {
            val q = quantizers[g][c]
            w.put(q.bits, 12); w.put(q.bigValues / 2, 9); w.put(q.globalGain, 8); w.put(q.compress, 4)
            if (q.blockType != LONG_BLOCK) {
                w.put(1, 1); w.put(q.blockType, 2); w.put(0, 1)
                w.put(q.tables[0], 5); w.put(q.tables[1], 5)
                for (k in 0 until 3) w.put(q.subblock[k], 3)
            } else {
                w.put(0, 1)
                for (k in 0 until 3) w.put(q.tables[k], 5)
                w.put(q.region0, 4); w.put(q.region1, 3)
            }
            w.put(0, 1); w.put(q.scale, 1); w.put(q.quadTable, 1)
        }
        headers.addLast(w.data.copyOf(HEADER))
    }

    /** Writes out every frame whose main-data space is full. */
    private fun drain() {
        while (headers.isNotEmpty()) {
            val h = headers.first()
            val size = 144000 * bitrateKbps / SAMPLE_RATE + (h[2].toInt() shr 1 and 1)
            val space = size - HEADER
            if (main.size < space) return
            headers.removeFirst()
            System.arraycopy(h, 0, frameBuffer, 0, HEADER)
            System.arraycopy(main.data, 0, frameBuffer, HEADER, space)
            main.discard(space)
            pendingSpace -= space
            sink.write(frameBuffer, 0, size)
            crc = crc16(crc, frameBuffer, size)
            audioBytes += size
        }
    }

    /** A silent frame that carries length, seek table, delay and padding in the layout players know from the LAME tag. */
    private fun infoFrame(total: Long, musicCrc: Int): ByteArray {
        val b = java.nio.ByteBuffer.allocate(infoSize)
        val w = BitWriter(8); fourBytes(w, false, false)
        b.put(w.data, 0, 4)
        b.position(HEADER)
        val count = framesFor(total)
        var bytes = 0L; var rest = 0
        // The padding pattern repeats every 49 frames; adding them up one by one is still instant.
        for (i in 0 until count) { bytes += frameSize(rest); rest = nextRemainder(rest) }
        b.put("Info".toByteArray()).putInt(15).putInt(count.toInt()).putInt((bytes + infoSize).toInt())
        for (i in 0 until 100) b.put((i * 256 / 100).toByte())
        b.putInt(0)
        // Several decoders only read delay and padding after a version string they know; this is the generic libavcodec one.
        b.put("Lavc".toByteArray()).put("SScr".toByteArray()).put(0)
        b.put(1).put((cutoffHz / 100).toByte())
        b.putInt(0).putShort(0).putShort(0).put(0).put(min(255, bitrateKbps).toByte())
        val padding = count * 1152 - total - DELAY
        b.put((DELAY shr 4).toByte()).put(((DELAY and 15 shl 4) or (padding shr 8).toInt()).toByte()).put(padding.toByte())
        b.put(0).put(0).putShort(0).putInt((bytes + infoSize).toInt()).putShort(musicCrc.toShort())
        b.putShort(crc16(0, b.array(), b.position()).toShort())
        return b.array()
    }

    companion object {
        val BITRATES = listOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320)
        /** Samples between input and output that are ours; decoders add 529 of their own. */
        const val DELAY = 528
        private const val DECODER_DELAY = 529
        private const val HEADER = 36
        private const val MAX_RESERVOIR = 511
        private const val MAX_PART = 4095
        private const val FLOOR = 30f
        private val HALF = sqrt(0.5f)

        /** Enough frames for the decoder to deliver the last sample. */
        internal fun framesFor(total: Long): Long = (total + DELAY + DECODER_DELAY + 1151) / 1152

        private val CRC = IntArray(256) { var v = it; repeat(8) { v = if (v and 1 != 0) (v shr 1) xor 0xA001 else v shr 1 }; v }
        internal fun crc16(start: Int, data: ByteArray, n: Int): Int {
            var c = start
            for (i in 0 until n) c = (c shr 8) xor CRC[(c xor data[i].toInt()) and 255]
            return c
        }
    }
}
