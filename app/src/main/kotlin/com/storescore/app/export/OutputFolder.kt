package com.storescore.app.export

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import com.storescore.app.core.ExportedFile
import com.storescore.engine.export.ByteSink
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** One file being written. Nobody sees it under its name before [finish]. */
interface NewFile {
    val channel: FileChannel
    fun finish(): ExportedFile
    fun abandon()
}

/** Where exports go: Music/StoreScore for music, Download/StoreScore for documents. */
interface OutputFolder {
    fun create(name: String, mime: String): NewFile
    fun freeBytes(): Long

    companion object {
        fun of(context: Context): OutputFolder = if (Build.VERSION.SDK_INT >= 29) SharedFolder(context) else AppFolder(context)

        /** Any title makes a valid file name. */
        fun fileName(title: String): String =
            title.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}\\p{Cf}]+"), " ").replace(Regex("\\s+"), " ").trim().trimEnd('.').take(90).trim().ifEmpty { "StoreScore" }
    }
}

/** Scoped storage: no permission is needed for files an app adds itself. */
@RequiresApi(29)
private class SharedFolder(private val context: Context) : OutputFolder {
    override fun freeBytes() = StatFs(Environment.getExternalStorageDirectory().path).availableBytes

    override fun create(name: String, mime: String): NewFile {
        val music = mime.startsWith("audio/")
        val collection = if (music) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) else MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name); put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, (if (music) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_DOWNLOADS) + "/StoreScore")
            // Hidden from every other app until it is complete.
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            if (music) put(MediaStore.Audio.Media.IS_MUSIC, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(collection, values) ?: throw IOException("no place for $name")
        val fd: ParcelFileDescriptor = try { resolver.openFileDescriptor(uri, "rw") ?: throw IOException("cannot open $uri") } catch (e: Exception) { resolver.delete(uri, null, null); throw e }
        val out = ParcelFileDescriptor.AutoCloseOutputStream(fd)
        return object : NewFile {
            override val channel = out.channel
            override fun finish(): ExportedFile {
                channel.force(true); out.close()
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                val shown = resolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
                return ExportedFile(shown ?: name, uri.toString(), mime)
            }
            override fun abandon() { try { out.close() } finally { resolver.delete(uri, null, null) } }
        }
    }
}

/** Android 8 and 9, where the shared folders would need permission for all files. The app's own folder is visible over USB and can be shared from. */
internal class AppFolder(private val context: Context) : OutputFolder {
    private fun dir(music: Boolean) = File(context.getExternalFilesDir(null) ?: context.filesDir, if (music) "Music" else "Documents").apply { mkdirs() }
    override fun freeBytes() = StatFs(dir(true).path).availableBytes

    override fun create(name: String, mime: String): NewFile {
        val dir = dir(mime.startsWith("audio/"))
        val stem = name.substringBeforeLast('.'); val ext = name.substringAfterLast('.')
        val target = generateSequence(0) { it + 1 }.map { File(dir, if (it == 0) name else "$stem ($it).$ext") }.first { !it.exists() }
        val part = File(dir, ".${target.name}.part")
        val file = RandomAccessFile(part, "rw").apply { setLength(0) }
        return object : NewFile {
            override val channel: FileChannel = file.channel
            override fun finish(): ExportedFile {
                file.fd.sync(); file.close()
                if (!part.renameTo(target)) throw IOException("cannot rename $part")
                val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", target)
                return ExportedFile(target.name, uri.toString(), mime)
            }
            override fun abandon() { file.close(); part.delete() }
        }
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
