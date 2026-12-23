@file:Suppress("unused", "UNUSED_PARAMETER")
package java.io

open class IOException(message: String? = null, cause: Throwable? = null) : Exception(message, cause)

class InputStream(private val bytes: ByteArray) : AutoCloseable {
    fun readBytes(): ByteArray = bytes
    fun bufferedReader() = Reader(bytes.decodeToString())
    override fun close() {}
}

class Reader(private val text: String) : AutoCloseable { fun readText() = text; override fun close() {} }

abstract class OutputStream : AutoCloseable {
    abstract fun write(data: ByteArray, offset: Int, length: Int)
    fun write(data: ByteArray) = write(data, 0, data.size)
    open fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)
    open fun flush() {}
    override fun close() {}
}

open class ByteArrayOutputStream(size: Int = 32) : OutputStream() {
    protected var buf = ByteArray(maxOf(size, 16)); protected var count = 0
    private fun room(n: Int) { if (count + n > buf.size) buf = buf.copyOf(maxOf(2 * buf.size, count + n)) }
    override fun write(b: Int) { room(1); buf[count++] = b.toByte() }
    override fun write(data: ByteArray, offset: Int, length: Int) { room(length); data.copyInto(buf, count, offset, offset + length); count += length }
    fun toByteArray(): ByteArray = buf.copyOf(count)
    fun size(): Int = count
    fun reset() { count = 0 }
}

/** A browser has no folders; this names a file whose bytes stay in memory until the page offers it as a download. */
class File(val path: String) {
    constructor(parent: File?, child: String) : this(if (parent == null || parent.path.isEmpty()) child else "${parent.path}/$child")
    val name: String get() = path.substringAfterLast('/')
    val parentFile: File? get() = path.substringBeforeLast('/', "").takeIf { it.isNotEmpty() }?.let(::File)
    val absoluteFile: File get() = this
    val isFile: Boolean get() = path in kept
    val isDirectory: Boolean get() = false
    fun exists() = isFile
    fun length(): Long = kept[path]?.size()?.toLong() ?: 0L
    fun mkdirs() = true
    fun delete() = kept.remove(path) != null
    fun toPath() = this
    override fun toString() = path
    companion object {
        val kept = HashMap<String, Kept>()
        fun move(from: File, to: File) { kept[to.path] = kept.remove(from.path) ?: throw IOException("no ${from.path}") }
        /** Hands the bytes over and forgets them. */
        fun take(f: File): ByteArray = (kept.remove(f.path) ?: throw IOException("no ${f.path}")).toByteArray()
    }
    class Kept : ByteArrayOutputStream(1 shl 20) {
        fun put(at: Int, data: ByteArray, offset: Int, length: Int) {
            val back = count; if (at < back) { data.copyInto(buf, at, offset, offset + minOf(length, back - at)); val rest = length - (back - at); if (rest > 0) write(data, offset + length - rest, rest) }
            else write(data, offset, length)
        }
        fun get(at: Int, into: ByteArray) { buf.copyInto(into, 0, at, at + into.size) }
    }
}

class RandomAccessFile(private val of: File, mode: String) : AutoCloseable {
    private val data = File.kept.getOrPut(of.path) { File.Kept() }
    private var at = 0
    val filePointer: Long get() = at.toLong()
    val channel = java.nio.channels.FileChannel.InMemory(data)
    val fd = Fd
    fun length(): Long = data.size().toLong()
    fun setLength(n: Long) { require(n == 0L); data.reset(); at = 0 }
    fun seek(to: Long) { at = to.toInt() }
    fun write(b: ByteArray, offset: Int = 0, length: Int = b.size) { data.put(at, b, offset, length); at += length }
    override fun close() {}
    object Fd { fun sync() {} }
}
