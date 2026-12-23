package java.util.concurrent.atomic
class AtomicReference<T>(private var v: T) {
    fun get(): T = v
    fun set(x: T) { v = x }
    fun getAndSet(x: T): T { val old = v; v = x; return old }
    fun compareAndSet(was: T, x: T): Boolean { if (v !== was) return false; v = x; return true }
}
class AtomicBoolean(private var v: Boolean = false) {
    fun get() = v
    fun set(x: Boolean) { v = x }
    fun getAndSet(x: Boolean): Boolean { val old = v; v = x; return old }
    fun compareAndSet(was: Boolean, x: Boolean): Boolean { if (v != was) return false; v = x; return true }
}
