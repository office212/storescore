@file:Suppress("unused", "NOTHING_TO_INLINE")
package com.storescore.web.jvm

import java.io.InputStream
import java.nio.charset.Charset
import kotlin.math.absoluteValue
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.reflect.KClass
import kotlin.time.TimeSource

// What Kotlin on the JVM sees without an import. The build adds an import of this package to every shared source; see web/core/build.gradle.kts.

@Target(AnnotationTarget.FIELD, AnnotationTarget.PROPERTY) annotation class JvmField
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY, AnnotationTarget.PROPERTY_GETTER) annotation class JvmStatic
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CONSTRUCTOR) annotation class JvmOverloads
/** One thread per page or worker, so there is nothing to order. */
@Target(AnnotationTarget.FIELD, AnnotationTarget.PROPERTY) annotation class Volatile
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY_GETTER) annotation class Synchronized

inline fun <R> synchronized(@Suppress("UNUSED_PARAMETER") lock: Any, block: () -> R): R = block()

object Math {
    const val PI = kotlin.math.PI
    fun floor(x: Double) = kotlin.math.floor(x)
    fun ceil(x: Double) = kotlin.math.ceil(x)
    fun rint(x: Double) = kotlin.math.round(x)
    fun sqrt(x: Double) = kotlin.math.sqrt(x)
    fun sin(x: Double) = kotlin.math.sin(x)
    fun cos(x: Double) = kotlin.math.cos(x)
    fun tan(x: Double) = kotlin.math.tan(x)
    fun exp(x: Double) = kotlin.math.exp(x)
    fun log(x: Double) = kotlin.math.ln(x)
    fun log10(x: Double) = kotlin.math.log10(x)
    fun pow(x: Double, y: Double) = x.pow(y)
    fun signum(x: Double) = kotlin.math.sign(x)
    fun abs(x: Double) = x.absoluteValue
    fun abs(x: Float) = x.absoluteValue
    fun abs(x: Int) = x.absoluteValue
    fun abs(x: Long) = x.absoluteValue
    fun max(a: Double, b: Double) = kotlin.math.max(a, b)
    fun max(a: Float, b: Float) = kotlin.math.max(a, b)
    fun max(a: Int, b: Int) = kotlin.math.max(a, b)
    fun max(a: Long, b: Long) = kotlin.math.max(a, b)
    fun min(a: Double, b: Double) = kotlin.math.min(a, b)
    fun min(a: Float, b: Float) = kotlin.math.min(a, b)
    fun min(a: Int, b: Int) = kotlin.math.min(a, b)
    fun min(a: Long, b: Long) = kotlin.math.min(a, b)
    fun round(x: Double): Long = if (x.isNaN()) 0 else x.roundToLong()
    fun round(x: Float): Int = if (x.isNaN()) 0 else x.toDouble().roundToLong().coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
    fun floorMod(a: Int, b: Int) = a.mod(b)
    fun floorMod(a: Long, b: Long) = a.mod(b)
    fun floorMod(a: Long, b: Int) = a.mod(b)
    fun floorDiv(a: Int, b: Int) = a.floorDiv(b)
    fun floorDiv(a: Long, b: Long) = a.floorDiv(b)
    fun floorDiv(a: Long, b: Int) = a.floorDiv(b)
}
typealias StrictMath = Math

object System {
    private val start = TimeSource.Monotonic.markNow()
    fun nanoTime(): Long = start.elapsedNow().inWholeNanoseconds
    fun currentTimeMillis(): Long = com.storescore.web.js.now().toLong()
    fun getProperty(@Suppress("UNUSED_PARAMETER") name: String): String? = null
    fun arraycopy(from: FloatArray, a: Int, to: FloatArray, b: Int, n: Int) { from.copyInto(to, b, a, a + n) }
    fun arraycopy(from: ShortArray, a: Int, to: ShortArray, b: Int, n: Int) { from.copyInto(to, b, a, a + n) }
    fun arraycopy(from: ByteArray, a: Int, to: ByteArray, b: Int, n: Int) { from.copyInto(to, b, a, a + n) }
    fun arraycopy(from: IntArray, a: Int, to: IntArray, b: Int, n: Int) { from.copyInto(to, b, a, a + n) }
    fun arraycopy(from: DoubleArray, a: Int, to: DoubleArray, b: Int, n: Int) { from.copyInto(to, b, a, a + n) }
}

/** Never started here: the browser gives a page no threads. Work is pumped instead, as the engine's tests do. */
class Thread(@Suppress("UNUSED_PARAMETER") work: () -> Unit, val name: String = "") {
    var isDaemon = false
    fun start(): Unit = throw UnsupportedOperationException("no threads in a browser")
    companion object { fun yield() {} }
}

class Class<T : Any>(private val of: KClass<T>) {
    val simpleName: String get() = of.simpleName ?: "?"
    val name: String get() = simpleName
    val classLoader: ClassLoader? get() = ClassLoader
}
val <T : Any> KClass<T>.java: Class<T> get() = Class(this)
val <T : Any> T.javaClass: Class<T> get() = @Suppress("UNCHECKED_CAST") Class(this::class as KClass<T>)

object ClassLoader {
    /** Files that the JVM would find inside the program, handed over by whoever starts this one. */
    val files = HashMap<String, ByteArray>()
    fun getResourceAsStream(name: String): InputStream? = files[name]?.let(::InputStream)
}

object Charsets {
    val UTF_8 = Charset("UTF-8"); val US_ASCII = Charset("US-ASCII"); val ISO_8859_1 = Charset("ISO-8859-1"); val UTF_16LE = Charset("UTF-16LE")
}
fun String.toByteArray(charset: Charset = Charsets.UTF_8): ByteArray = when (charset) {
    Charsets.UTF_8 -> encodeToByteArray()
    Charsets.UTF_16LE -> ByteArray(2 * length) { (this[it / 2].code shr (8 * (it and 1))).toByte() }
    else -> ByteArray(length) { val c = this[it].code; (if (c < (if (charset === Charsets.US_ASCII) 128 else 256)) c else '?'.code).toByte() }
}
fun ByteArray.toString(charset: Charset): String = if (charset === Charsets.UTF_8) decodeToString() else CharArray(size) { (this[it].toInt() and 255).toChar() }.concatToString()

/** The few forms the shared sources use: %s %d %x %f with flags, a width and decimals. */
fun String.format(vararg args: Any?): String {
    val out = StringBuilder(); var i = 0; var next = 0
    while (i < length) {
        val c = this[i++]
        if (c != '%') { out.append(c); continue }
        val from = i; while (!this[i].isLetter() && this[i] != '%') i++
        val spec = substring(from, i); val kind = this[i++]
        if (kind == '%') { out.append('%'); continue }
        val a = args[next++]; val flags = spec.takeWhile { it in "-0,+ " }; val rest = spec.drop(flags.length)
        val width = rest.substringBefore('.').toIntOrNull() ?: 0; val decimals = rest.substringAfter('.', "").toIntOrNull()
        var t = when (kind) {
            's' -> a.toString()
            'd' -> a.toString().let { if (',' in flags) grouped(it) else it }
            'x' -> when (a) { is Byte -> (a.toInt() and 255).toString(16); is Int -> a.toUInt().toString(16); is Long -> a.toULong().toString(16); else -> error("%x of $a") }
            'f' -> fixed((a as Number).toDouble(), decimals ?: 6).let { if (',' in flags) grouped(it) else it }
            else -> error("format $this")
        }
        if ('+' in flags && !t.startsWith("-")) t = "+$t"
        out.append(if ('-' in flags) t.padEnd(width) else if ('0' in flags) (if (t.startsWith("-")) "-" + t.drop(1).padStart(width - 1, '0') else t.padStart(width, '0')) else t.padStart(width))
    }
    return out.toString()
}
fun String.Companion.format(@Suppress("UNUSED_PARAMETER") locale: java.util.Locale?, format: String, vararg args: Any?): String = format.format(*args)
fun String.format(@Suppress("UNUSED_PARAMETER") locale: java.util.Locale?, vararg args: Any?): String = format(*args)

private fun grouped(t: String): String {
    val sign = if (t.startsWith("-")) "-" else ""; val whole = t.removePrefix("-").substringBefore('.'); val rest = t.removePrefix("-").drop(whole.length)
    return sign + whole.reversed().chunked(3).joinToString(",").reversed() + rest
}
internal fun fixed(x: Double, decimals: Int): String {
    if (x.isNaN()) return "NaN"
    if (x.isInfinite()) return if (x > 0) "Infinity" else "-Infinity"
    var scale = 1L; repeat(decimals) { scale *= 10 }
    val n = (x.absoluteValue * scale + 0.5).toLong(); val whole = (n / scale).toString()
    return (if (x < 0) "-" else "") + if (decimals == 0) whole else whole + "." + (n % scale).toString().padStart(decimals, '0')
}

fun <K : Comparable<K>, V> Map<out K, V>.toSortedMap(): Map<K, V> = entries.sortedBy { it.key }.associate { it.key to it.value }
fun CharSequence.toSortedSet(): MutableSet<Char> = LinkedHashSet(toSet().sorted())
fun <T : Comparable<T>> Iterable<T>.toSortedSet(): MutableSet<T> = LinkedHashSet(toSet().sorted())

fun <K, V> Map<out K, V>.getOrDefault(key: K, other: V): V { @Suppress("UNCHECKED_CAST") val m = this as Map<K, V>; return if (m.containsKey(key)) @Suppress("UNCHECKED_CAST") (m[key] as V) else other }
fun <K, V : Any> MutableMap<K, V>.putIfAbsent(key: K, value: V): V? = this[key] ?: run { put(key, value); null }
fun <K, V : Any> MutableMap<K, V>.merge(key: K, value: V, both: (V, V) -> V): V { val old = this[key]; val new = if (old == null) value else both(old, value); put(key, new); return new }
fun <K, V : Any> MutableMap<K, V>.computeIfAbsent(key: K, make: (K) -> V): V = this[key] ?: make(key).also { put(key, it) }
fun <T> MutableCollection<T>.removeIf(which: (T) -> Boolean): Boolean { val i = iterator(); var any = false; while (i.hasNext()) if (which(i.next())) { i.remove(); any = true }; return any }

object Integer {
    const val MAX_VALUE = Int.MAX_VALUE; const val MIN_VALUE = Int.MIN_VALUE
    fun bitCount(x: Int) = x.countOneBits()
    fun numberOfTrailingZeros(x: Int) = x.countTrailingZeroBits()
    fun numberOfLeadingZeros(x: Int) = x.countLeadingZeroBits()
    fun highestOneBit(x: Int) = x.takeHighestOneBit()
    fun lowestOneBit(x: Int) = x.takeLowestOneBit()
    fun rotateLeft(x: Int, n: Int) = x.rotateLeft(n)
    fun signum(x: Int) = kotlin.math.sign(x.toDouble()).toInt()
    fun reverse(x: Int): Int { var r = 0; for (i in 0 until 32) r = (r shl 1) or ((x ushr i) and 1); return r }
    fun compare(a: Int, b: Int) = a.compareTo(b)
}
