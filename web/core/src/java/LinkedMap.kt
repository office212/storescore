package com.storescore.web.jvm

/** Java's LinkedHashMap, which Kotlin's own is not: it can put what was used last at the end and drop the eldest, which is how the engine keeps its caches small. */
open class LinkedHashMap<K, V>(room: Int = 16, @Suppress("UNUSED_PARAMETER") load: Float = 0.75f, private val byUse: Boolean = false) : AbstractMutableMap<K, V>() {
    constructor(from: Map<out K, V>) : this(from.size) { putAll(from) }
    private class Node<K, V>(override val key: K, override var value: V) : MutableMap.MutableEntry<K, V> {
        var before: Node<K, V>? = null; var after: Node<K, V>? = null
        override fun setValue(newValue: V): V { val old = value; value = newValue; return old }
        override fun equals(other: Any?) = other is Map.Entry<*, *> && other.key == key && other.value == value
        override fun hashCode() = key.hashCode() xor value.hashCode()
        override fun toString() = "$key=$value"
    }
    private val map = HashMap<K, Node<K, V>>(room)
    private var first: Node<K, V>? = null
    private var last: Node<K, V>? = null

    protected open fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>): Boolean = false

    private fun append(n: Node<K, V>) { n.before = last; n.after = null; if (last == null) first = n else last!!.after = n; last = n }
    private fun unlink(n: Node<K, V>) { val b = n.before; val a = n.after; if (b == null) first = a else b.after = a; if (a == null) last = b else a.before = b }
    private fun used(n: Node<K, V>) { if (byUse && n !== last) { unlink(n); append(n) } }

    override val size: Int get() = map.size
    override fun containsKey(key: K) = map.containsKey(key)
    override fun get(key: K): V? { val n = map[key] ?: return null; used(n); return n.value }
    override fun put(key: K, value: V): V? {
        val old = map[key]; if (old != null) { used(old); return old.setValue(value) }
        val n = Node(key, value); map[key] = n; append(n)
        first?.let { if (removeEldestEntry(it)) remove(it.key) }
        return null
    }
    override fun remove(key: K): V? { val n = map.remove(key) ?: return null; unlink(n); return n.value }
    override fun clear() { map.clear(); first = null; last = null }
    override val entries: MutableSet<MutableMap.MutableEntry<K, V>> = object : AbstractMutableSet<MutableMap.MutableEntry<K, V>>() {
        override val size get() = map.size
        override fun add(element: MutableMap.MutableEntry<K, V>): Boolean { put(element.key, element.value); return true }
        override fun iterator() = object : MutableIterator<MutableMap.MutableEntry<K, V>> {
            private var next = first; private var now: Node<K, V>? = null
            override fun hasNext() = next != null
            override fun next(): MutableMap.MutableEntry<K, V> { val n = next ?: throw NoSuchElementException(); now = n; next = n.after; return n }
            override fun remove() { this@LinkedHashMap.remove(now!!.key) }
        }
    }
}
