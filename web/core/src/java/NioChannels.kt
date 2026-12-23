@file:Suppress("unused", "UNUSED_PARAMETER")
package java.nio.channels

import java.io.File
import java.nio.ByteBuffer

abstract class FileChannel {
    enum class MapMode { READ_ONLY }
    protected var end = 0L
    /** Writes [n] bytes at [at]. */
    protected abstract fun put(at: Long, data: ByteArray, n: Int)
    open fun map(mode: MapMode, from: Long, size: Long): ByteBuffer = throw UnsupportedOperationException()
    fun write(b: ByteBuffer): Int = write(b, end).also { end += it }
    fun write(b: ByteBuffer, at: Long): Int { val data = ByteArray(b.remaining()); b.get(data); put(at, data, data.size); return data.size }

    class InMemory(private val of: File.Kept) : FileChannel() {
        override fun put(at: Long, data: ByteArray, n: Int) = of.put(at.toInt(), data, 0, n)
        override fun map(mode: MapMode, from: Long, size: Long): ByteBuffer = ByteBuffer.wrap(of.toByteArray())
    }
}
