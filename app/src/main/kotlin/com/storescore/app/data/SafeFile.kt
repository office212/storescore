package com.storescore.app.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * A small text file that is either the old or the new version, never half of one, and keeps the version before it as a spare.
 * Not thread safe; each file has one writer.
 */
class SafeFile(private val file: File) {
    private val fresh = File(file.path + ".new")
    private val spare = File(file.path + ".bak")

    /** The newest version that [parse] accepts. A damaged file is set aside for diagnosis, not deleted. */
    fun <T : Any> read(parse: (String) -> T?): T? {
        for (f in listOf(file, fresh, spare)) {
            if (!f.exists()) continue
            val value = try { parse(f.readText()) } catch (_: IOException) { null }
            if (value != null) return value
            if (f == file) f.copyTo(File(file.path + ".damaged"), overwrite = true)
        }
        return null
    }

    /** [durable] also survives a power cut right after this call; without it a write costs far less and still survives the death of the process. */
    fun write(text: String, durable: Boolean = true) {
        file.parentFile?.mkdirs()
        FileOutputStream(fresh).use { out ->
            out.write(text.toByteArray())
            out.flush()
            if (durable) out.fd.sync()
        }
        if (file.exists()) { spare.delete(); file.renameTo(spare) }
        if (!fresh.renameTo(file)) throw IOException("cannot replace $file")
    }

    fun delete() { file.delete(); fresh.delete(); spare.delete() }
}
