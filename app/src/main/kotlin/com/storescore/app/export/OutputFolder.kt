package com.storescore.app.export

import com.storescore.app.core.ExportedFile
import com.storescore.engine.export.ByteSink
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** One file being written. Nobody sees it under its name before [finish]. */
interface NewFile {
    val channel: FileChannel
    fun finish(): ExportedFile
    fun abandon()
}

/** Where exports go. */
interface OutputFolder {
    fun create(name: String, mime: String): NewFile
    fun freeBytes(): Long

    companion object {
        /** Any title makes a valid file name. */
        fun fileName(title: String): String =
            title.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}\\p{Cf}]+"), " ").replace(Regex("\\s+"), " ").trim().trimEnd('.').take(90).trim().ifEmpty { "StoreScore" }
    }
}

/** Collects the encoders' small writes. */
class ChannelSink(private val channel: FileChannel) : ByteSink {
    private val buffer = ByteBuffer.allocateDirect(1 shl 16)
    override val canPatch get() = true

    override fun write(data: ByteArray, offset: Int, length: Int) {
        var o = offset; var left = length
        while (left > 0) {
            if (!buffer.hasRemaining()) flush()
            val n = minOf(left, buffer.remaining())
            buffer.put(data, o, n); o += n; left -= n
        }
    }

    override fun patch(position: Long, data: ByteArray) {
        flush()
        val b = ByteBuffer.wrap(data); var at = position
        while (b.hasRemaining()) at += channel.write(b, at)
    }

    fun flush() { buffer.flip(); while (buffer.hasRemaining()) channel.write(buffer); buffer.clear() }
}
