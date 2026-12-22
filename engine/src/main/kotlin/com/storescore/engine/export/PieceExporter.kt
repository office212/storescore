package com.storescore.engine.export

import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.SAMPLE_RATE
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption

enum class ExportFormat(val extension: String, val mimeType: String) { WAV("wav", "audio/wav"), MP3("mp3", "audio/mpeg") }

sealed interface ExportResult {
    data class Done(val file: File, val frames: Long, val bytes: Long) : ExportResult
    data object Cancelled : ExportResult
}

/**
 * Renders a finished piece into a file. The target name only ever holds a complete file: work happens in a neighbouring
 * ".part" file that is synced and then renamed, and removed on cancellation or failure.
 */
class PieceExporter(
    private val format: ExportFormat,
    private val bitrateKbps: Int = 192,
    private val tag: Id3Tag? = null,
) {
    /**
     * [onProgress] receives 0..1 about once per second of audio. [isCancelled] is asked equally often.
     * Throws whatever the source or the file system throws, after cleaning up.
     */
    fun export(
        source: AudioSource,
        totalFrames: Long,
        target: File,
        onProgress: (Float) -> Unit = {},
        isCancelled: () -> Boolean = { false },
    ): ExportResult {
        target.absoluteFile.parentFile?.mkdirs()
        val part = File(target.absoluteFile.parentFile, target.name + ".part")
        var complete = false
        try {
            var done = 0L
            RandomAccessFile(part, "rw").use { file ->
                file.setLength(0)
                val buffered = BufferedFileSink(file)
                val encoder: AudioEncoder = when (format) {
                    ExportFormat.WAV -> WavWriter(buffered)
                    ExportFormat.MP3 -> Mp3Encoder(buffered, bitrateKbps, tag = tag)
                }
                val buf = FloatArray(2 * CHUNK)
                onProgress(0f)
                while (done < totalFrames) {
                    if (isCancelled()) return ExportResult.Cancelled
                    val second = minOf(totalFrames, done + SAMPLE_RATE)
                    while (done < second) {
                        val want = minOf(CHUNK.toLong(), second - done).toInt()
                        val n = source.render(buf, 0, want)
                        if (n == 0) throw IOException("the source ended after $done of $totalFrames frames")
                        encoder.write(buf, 0, n)
                        done += n
                    }
                    onProgress(done.toFloat() / totalFrames)
                }
                encoder.finish()
                buffered.flush()
                file.fd.sync()
            }
            if (isCancelled()) return ExportResult.Cancelled
            Files.move(part.toPath(), target.absoluteFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            complete = true
            return ExportResult.Done(target, done, target.length())
        } finally {
            if (!complete) part.delete()
        }
    }

    private companion object { const val CHUNK = 4096 }
}

/** Collects small writes; encoders write a few hundred bytes at a time. */
internal class BufferedFileSink(file: RandomAccessFile) : ByteSink {
    private val inner = FileSink(file)
    private val buf = ByteArray(1 shl 16)
    private var n = 0
    override val canPatch get() = true
    override fun write(data: ByteArray, offset: Int, length: Int) {
        if (n + length > buf.size) flush()
        if (length > buf.size) inner.write(data, offset, length)
        else { System.arraycopy(data, offset, buf, n, length); n += length }
    }
    override fun patch(position: Long, data: ByteArray) { flush(); inner.patch(position, data) }
    fun flush() { inner.write(buf, 0, n); n = 0 }
}
