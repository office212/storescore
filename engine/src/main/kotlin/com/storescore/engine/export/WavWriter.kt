package com.storescore.engine.export

import com.storescore.engine.master.Dither
import com.storescore.engine.model.SAMPLE_RATE
import java.io.OutputStream
import java.io.RandomAccessFile

/** A place for encoded audio. [patch] rewrites bytes already written and is only available where the target can seek. */
interface ByteSink {
    val canPatch: Boolean
    fun write(data: ByteArray, offset: Int, length: Int)
    fun patch(position: Long, data: ByteArray)
}

class StreamSink(private val out: OutputStream) : ByteSink {
    override val canPatch get() = false
    override fun write(data: ByteArray, offset: Int, length: Int) = out.write(data, offset, length)
    override fun patch(position: Long, data: ByteArray): Unit = throw UnsupportedOperationException("stream cannot seek")
}

class FileSink(private val file: RandomAccessFile) : ByteSink {
    private val start = file.filePointer
    override val canPatch get() = true
    override fun write(data: ByteArray, offset: Int, length: Int) = file.write(data, offset, length)
    override fun patch(position: Long, data: ByteArray) {
        val at = file.filePointer
        file.seek(start + position); file.write(data); file.seek(at)
    }
}

/** Common shape of the encoders: feed interleaved stereo, then [finish]. */
interface AudioEncoder {
    fun write(buf: FloatArray, offset: Int, frames: Int)
    /** Flushes and completes headers. Does not close the target. */
    fun finish()
}

/**
 * 16-bit stereo WAV with triangular dither. Give [totalFrames] when the target cannot seek; otherwise the header is corrected at the end.
 */
class WavWriter(private val sink: ByteSink, private val totalFrames: Long? = null) : AudioEncoder {
    private val dither = Dither()
    private val bytes = ByteArray(8192)
    private var written = 0L

    init {
        require(sink.canPatch || totalFrames != null) { "a stream target needs the length in advance" }
        val h = header(totalFrames ?: 0)
        sink.write(h, 0, h.size)
    }

    override fun write(buf: FloatArray, offset: Int, frames: Int) {
        var i = 2 * offset
        val end = i + 2 * frames
        while (i < end) {
            val n = minOf(end - i, bytes.size / 2)
            for (k in 0 until n) {
                val v = dither.quantize(buf[i + k]).toInt()
                bytes[2 * k] = v.toByte(); bytes[2 * k + 1] = (v shr 8).toByte()
            }
            sink.write(bytes, 0, 2 * n)
            i += n
        }
        written += frames
    }

    override fun finish() {
        if (written == totalFrames) return
        check(sink.canPatch) { "announced $totalFrames frames but got $written" }
        sink.patch(0, header(written))
    }

    private fun header(frames: Long): ByteArray {
        val data = frames * 4
        require(data <= 0xFFFFFFFFL - 36) { "too long for WAV" }
        val b = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt((data + 36).toInt()).put("WAVEfmt ".toByteArray()).putInt(16)
        b.putShort(1).putShort(2).putInt(SAMPLE_RATE).putInt(SAMPLE_RATE * 4).putShort(4).putShort(16)
        b.put("data".toByteArray()).putInt(data.toInt())
        return b.array()
    }
}
