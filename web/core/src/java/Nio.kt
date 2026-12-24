@file:Suppress("unused", "UNUSED_PARAMETER")
package java.nio

class ByteOrder private constructor() { companion object { val LITTLE_ENDIAN = ByteOrder(); val BIG_ENDIAN = ByteOrder() } }

/** Bytes that may live elsewhere, such as a sound pack on the server of which only the pieces that are played get here. */
interface Bytes {
    val size: Int
    /** So many bytes from the beginning on are here already. */
    val here: Int get() = 0
    fun read(at: Int, into: ByteArray, offset: Int, length: Int)
}

class ByteBuffer(private val of: Bytes) {
    private class Here(val a: ByteArray) : Bytes {
        override val size get() = a.size
        override fun read(at: Int, into: ByteArray, offset: Int, length: Int) { a.copyInto(into, offset, at, at + length) }
    }
    private var at = 0
    private var limit = of.size
    private var little = false
    private val one = ByteArray(8)
    // Numbers are read one by one, and to ask outside for each of them would take many times as long as to read it.
    private var near = one
    private var nearAt = Int.MIN_VALUE
    fun capacity() = of.size
    fun position() = at
    fun position(to: Int): ByteBuffer { at = to; return this }
    fun remaining() = limit - at
    fun hasRemaining() = at < limit
    fun flip(): ByteBuffer { limit = at; at = 0; return this }
    fun clear(): ByteBuffer { at = 0; limit = of.size; return this }
    fun order(o: ByteOrder): ByteBuffer { little = o === ByteOrder.LITTLE_ENDIAN; return this }
    fun duplicate() = ByteBuffer(of)
    fun array(): ByteArray = (of as Here).a
    fun get(into: ByteArray, offset: Int = 0, length: Int = into.size): ByteBuffer { of.read(at, into, offset, length); at += length; return this }
    fun get(): Byte = number(1).toByte()
    private fun number(n: Int): Int {
        if (nearAt < 0 || at < nearAt || at + n > nearAt + near.size) {
            val m = minOf(4096, of.here - at)
            if (m >= n) { near = ByteArray(m); of.read(at, near, 0, m); nearAt = at } else { near = one; of.read(at, one, 0, n); nearAt = Int.MIN_VALUE }
        }
        val from = if (nearAt < 0) 0 else at - nearAt; var x = 0
        for (i in 0 until n) x = x or ((near[from + i].toInt() and 255) shl (8 * (if (little) i else n - 1 - i)))
        at += n; return x
    }
    val short: Short get() = number(2).toShort()
    val int: Int get() = number(4)
    val float: Float get() = Float.fromBits(number(4))
    fun put(b: Byte): ByteBuffer { array()[at++] = b; return this }
    fun put(b: ByteArray): ByteBuffer { b.copyInto(array(), at); at += b.size; return this }
    fun put(b: ByteArray, offset: Int, length: Int): ByteBuffer { b.copyInto(array(), at, offset, offset + length); at += length; return this }
    private fun number(x: Int, n: Int): ByteBuffer { val a = array(); for (i in 0 until n) a[at + i] = (x shr (8 * (if (little) i else n - 1 - i))).toByte(); at += n; return this }
    fun putShort(x: Short) = number(x.toInt(), 2)
    fun putInt(x: Int) = number(x, 4)
    fun asIntBuffer() = IntBuffer(this)
    companion object {
        fun allocateDirect(n: Int) = allocate(n)
        fun allocate(n: Int) = ByteBuffer(Here(ByteArray(n)))
        fun wrap(a: ByteArray) = ByteBuffer(Here(a))
    }
}

/** Numbers of four bytes in a buffer of bytes. */
class IntBuffer(private val of: ByteBuffer) {
    fun put(from: IntArray, offset: Int, n: Int): IntBuffer { for (i in offset until offset + n) of.putInt(from[i]); return this }
    fun get(into: IntArray): IntBuffer { for (i in into.indices) into[i] = of.int; return this }
}
