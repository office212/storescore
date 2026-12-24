package com.storescore.app.system

import java.io.File
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** A small text file next to the user's data, for the case that something goes wrong in a shop. It never leaves the computer. */
object Log {
    private const val LIMIT = 500_000L
    private var file: File? = null

    @Synchronized fun open(dir: File) { dir.mkdirs(); file = File(dir, "log.txt").also { if (it.length() > LIMIT) { File(dir, "log.old.txt").let { o -> o.delete(); it.renameTo(o) } } } }

    fun info(text: String) = write(text)
    fun warn(text: String, e: Throwable? = null) = write("WARNING $text" + (e?.let { ": $it" } ?: ""))
    /** Whoever calls this where nothing more may go wrong has to guard the call itself: where memory is full, not even its words may find room. */
    fun error(text: String, e: Throwable) { try { write("ERROR $text\n${e.stackTraceToString()}") } catch (_: Throwable) { } }

    @Synchronized private fun write(text: String) {
        val line = "${LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS)} $text\n"
        System.err.print(line)
        try { file?.appendText(line) } catch (_: Exception) { /* A full disk must not stop the music for the sake of a log. */ }
    }
}
