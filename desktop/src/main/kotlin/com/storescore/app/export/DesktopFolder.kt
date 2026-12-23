package com.storescore.app.export

import com.storescore.app.core.ExportedFile
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Music/StoreScore in the person's own folder, for music and documents together. */
class DesktopFolder(private val dir: File) : OutputFolder {
    override fun freeBytes(): Long { dir.mkdirs(); return dir.usableSpace }

    override fun create(name: String, mime: String): NewFile {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("cannot make $dir")
        val stem = name.substringBeforeLast('.'); val ext = name.substringAfterLast('.')
        val target = generateSequence(0) { it + 1 }.map { File(dir, if (it == 0) name else "$stem ($it).$ext") }.first { !it.exists() }
        val part = File(dir, "${target.name}.part")
        val file = RandomAccessFile(part, "rw").apply { setLength(0) }
        return object : NewFile {
            override val channel: FileChannel = file.channel
            override fun finish(): ExportedFile {
                file.fd.sync(); file.close()
                Files.move(part.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
                return ExportedFile(target.name, target.toURI().toString(), mime)
            }
            override fun abandon() { file.close(); part.delete() }
        }
    }
}
