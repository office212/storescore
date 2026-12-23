@file:Suppress("unused")
package java.util

import com.storescore.web.jvm.Class

class Locale(val language: String, val country: String = "") {
    fun toLanguageTag() = if (country.isEmpty()) language else "$language-$country"
    override fun toString() = toLanguageTag()
    override fun equals(other: Any?) = other is Locale && other.toLanguageTag() == toLanguageTag()
    override fun hashCode() = toLanguageTag().hashCode()
    companion object {
        val ROOT = Locale("en"); val US = Locale("en", "US"); val ENGLISH = Locale("en")
        private var now = US
        fun getDefault() = now
        fun setDefault(l: Locale) { now = l }
        fun forLanguageTag(tag: String) = Locale(tag.substringBefore('-'), tag.substringAfter('-', "").substringAfterLast('-'))
    }
}

class UUID private constructor(private val text: String) {
    override fun toString() = text
    val mostSignificantBits: Long get() = text.replace("-", "").substring(0, 16).toULong(16).toLong()
    companion object { fun randomUUID() = UUID(com.storescore.web.js.uuid()) }
}

/** Goes through its keys in the order of the enum, as Java's does; the arranger relies on it. */
class EnumMap<K : Enum<K>, V>(@Suppress("UNUSED_PARAMETER") type: Class<K>) : AbstractMutableMap<K, V>() {
    private val list = ArrayList<Entry<K, V>>()
    private class Entry<K, V>(override val key: K, override var value: V) : MutableMap.MutableEntry<K, V> {
        override fun setValue(newValue: V): V { val old = value; value = newValue; return old }
        override fun equals(other: Any?) = other is Map.Entry<*, *> && other.key == key && other.value == value
        override fun hashCode() = key.hashCode() xor value.hashCode()
        override fun toString() = "$key=$value"
    }
    override fun put(key: K, value: V): V? {
        var i = 0; while (i < list.size && list[i].key.ordinal < key.ordinal) i++
        if (i < list.size && list[i].key == key) return list[i].setValue(value)
        list.add(i, Entry(key, value)); return null
    }
    override fun get(key: K): V? { for (e in list) if (e.key == key) return e.value; return null }
    override fun containsKey(key: K): Boolean { for (e in list) if (e.key == key) return true; return false }
    override fun remove(key: K): V? { val i = list.indexOfFirst { it.key == key }; return if (i < 0) null else list.removeAt(i).value }
    override val entries: MutableSet<MutableMap.MutableEntry<K, V>> = object : AbstractMutableSet<MutableMap.MutableEntry<K, V>>() {
        override val size get() = list.size
        override fun add(element: MutableMap.MutableEntry<K, V>): Boolean { put(element.key, element.value); return true }
        @Suppress("UNCHECKED_CAST") override fun iterator() = (list as MutableList<MutableMap.MutableEntry<K, V>>).iterator()
    }
}

/** Keys count as equal only when they are the same object. Kotlin gives no address, so the keys' own hash finds them and === decides. */
class IdentityHashMap<K : Any, V> : AbstractMutableMap<K, V>() {
    private class Key(val of: Any) { override fun hashCode() = of.hashCode(); override fun equals(other: Any?) = other is Key && other.of === of }
    private val map = HashMap<Key, V>()
    override fun put(key: K, value: V): V? = map.put(Key(key), value)
    override fun get(key: K): V? = map[Key(key)]
    override fun containsKey(key: K) = Key(key) in map
    override fun remove(key: K): V? = map.remove(Key(key))
    override val size get() = map.size
    override fun clear() = map.clear()
    override val entries: MutableSet<MutableMap.MutableEntry<K, V>> get() = throw UnsupportedOperationException()
}

object Collections {
    fun <T : Any> newSetFromMap(map: IdentityHashMap<T, Boolean>): MutableSet<T> = object : AbstractMutableSet<T>() {
        override val size get() = map.size
        override fun add(element: T) = map.put(element, true) == null
        override fun contains(element: T) = map.containsKey(element)
        override fun iterator(): MutableIterator<T> = throw UnsupportedOperationException()
    }
    fun rotate(list: MutableList<*>, by: Int) {
        @Suppress("UNCHECKED_CAST") val l = list as MutableList<Any?>
        if (l.isEmpty()) return
        val old = l.toList(); for (i in old.indices) l[(i + by).mod(old.size)] = old[i]
    }
}

object Arrays {
    fun fill(a: FloatArray, x: Float) = a.fill(x)
    fun fill(a: FloatArray, from: Int, to: Int, x: Float) = a.fill(x, from, to)
    fun fill(a: IntArray, x: Int) = a.fill(x)
}

/** A binary heap. */
class PriorityQueue<T : Any>(@Suppress("UNUSED_PARAMETER") room: Int, private val order: Comparator<in T>) {
    private val h = ArrayList<T>()
    val size: Int get() = h.size
    fun isEmpty() = h.isEmpty()
    fun isNotEmpty() = h.isNotEmpty()
    fun clear() = h.clear()
    fun peek(): T? = if (h.isEmpty()) null else h[0]
    operator fun plusAssign(x: T) { add(x) }
    fun addAll(all: Collection<T>): Boolean { for (x in all) add(x); return true }
    fun add(x: T): Boolean {
        h.add(x); var i = h.size - 1
        while (i > 0) { val up = (i - 1) / 2; if (order.compare(h[up], x) <= 0) break; h[i] = h[up]; i = up }
        h[i] = x; return true
    }
    fun remove(): T = poll() ?: throw NoSuchElementException()
    fun poll(): T? {
        if (h.isEmpty()) return null
        val top = h[0]; val x = h.removeAt(h.size - 1); val n = h.size; if (n == 0) return top
        var i = 0
        while (true) {
            var c = 2 * i + 1; if (c >= n) break
            if (c + 1 < n && order.compare(h[c + 1], h[c]) < 0) c++
            if (order.compare(x, h[c]) <= 0) break
            h[i] = h[c]; i = c
        }
        h[i] = x; return top
    }
}
