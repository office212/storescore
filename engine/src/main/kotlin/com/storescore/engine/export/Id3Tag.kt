package com.storescore.engine.export

import java.io.ByteArrayOutputStream

/** A small ID3v2.3 tag. Text is UTF-16 with byte order mark, which every player reads and which carries Hebrew. */
data class Id3Tag(
    val title: String,
    val artist: String = "StoreScore",
    /** Style, seed and licence note. */
    val comment: String = "",
    val album: String = "",
    val genre: String = "",
    val year: Int? = null,
    val lengthMs: Long? = null,
) {
    fun toBytes(): ByteArray {
        val body = ByteArrayOutputStream()
        fun frame(id: String, data: ByteArray) {
            body.write(id.toByteArray(Charsets.ISO_8859_1))
            for (s in intArrayOf(24, 16, 8, 0)) body.write(data.size shr s)
            body.write(0); body.write(0)
            body.write(data)
        }
        fun utf16(s: String) = byteArrayOf(-1, -2) + s.toByteArray(Charsets.UTF_16LE)
        fun text(id: String, s: String) { if (s.isNotEmpty()) frame(id, byteArrayOf(1) + utf16(s)) }
        text("TIT2", title); text("TPE1", artist); text("TALB", album); text("TCON", genre)
        year?.let { text("TYER", it.toString()) }
        lengthMs?.let { text("TLEN", it.toString()) }
        text("TSSE", "StoreScore encoder")
        if (comment.isNotEmpty()) frame("COMM", byteArrayOf(1) + "eng".toByteArray() + utf16("") + byteArrayOf(0, 0) + utf16(comment))
        val b = body.toByteArray()
        val h = byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0,
            (b.size shr 21 and 127).toByte(), (b.size shr 14 and 127).toByte(), (b.size shr 7 and 127).toByte(), (b.size and 127).toByte())
        return h + b
    }
}
