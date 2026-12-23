@file:Suppress("unused", "UNUSED_PARAMETER")
package java.nio.channels
import java.io.File
import java.nio.ByteBuffer
class FileChannel(private val of: File.Kept) {
    enum class MapMode { READ_ONLY }
    fun map(mode: MapMode, from: Long, size: Long): ByteBuffer = ByteBuffer.wrap(of.toByteArray())
}
