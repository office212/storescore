@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class, kotlin.wasm.unsafe.UnsafeWasmMemoryApi::class)
package com.storescore.web.player

import kotlin.wasm.unsafe.withScopedMemoryAllocator

// Kotlin's arrays are out of reach for the browser, so bytes change hands in the module's plain memory.

fun memory(): JsAny = js("wasmExports.memory")
fun steady(): Double = js("performance.now()")
fun yes(x: Boolean): JsAny = js("x")
fun num(x: Float): JsAny = js("x")
fun warn(text: String): Unit = js("console.warn(text)")

fun readInto(name: String, at: Int, into: ByteArray, offset: Int, n: Int): Boolean = withScopedMemoryAllocator { m ->
    val p = m.allocate(n + 8); val ok = read(name, at, p.address.toInt(), n)
    var i = 0
    while (i + 8 <= n) {
        val x = (p + i).loadLong(); val o = offset + i
        into[o] = x.toByte(); into[o + 1] = (x shr 8).toByte(); into[o + 2] = (x shr 16).toByte(); into[o + 3] = (x shr 24).toByte()
        into[o + 4] = (x shr 32).toByte(); into[o + 5] = (x shr 40).toByte(); into[o + 6] = (x shr 48).toByte(); into[o + 7] = (x shr 56).toByte()
        i += 8
    }
    while (i < n) { into[offset + i] = (p + i).loadByte(); i++ }
    ok
}

fun play(line: String, samples: ShortArray, frames: Int) = withScopedMemoryAllocator { m ->
    val p = m.allocate(4 * frames)
    for (i in 0 until frames) (p + 4 * i).storeInt((samples[2 * i].toInt() and 0xFFFF) or (samples[2 * i + 1].toInt() shl 16))
    pcm(line, p.address.toInt(), frames)
}

fun writeFile(at: Long, bytes: ByteArray, offset: Int, n: Int) = withScopedMemoryAllocator { m ->
    val p = m.allocate(n); for (i in 0 until n) (p + i).storeByte(bytes[offset + i])
    fileWrite(at.toDouble(), p.address.toInt(), n)
}
