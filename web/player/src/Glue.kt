@file:JsModule("./glue.mjs")
@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package com.storescore.web.player

external fun start(memory: JsAny, text: (String) -> Unit, arrived: (Int, Boolean) -> Unit, wait: () -> Unit, reach: (Boolean) -> Unit, stale: () -> Unit)
external fun tell(text: String)
external fun pcm(line: String, at: Int, frames: Int)
external fun pending(line: String): Int
/** Seconds of music that the speaker should have at least. */
external fun least(): Double
external fun control(line: String, what: String, x: JsAny?)
external fun breathe(then: () -> Unit)
external fun stint(): Double
external fun packs(url: String)
external fun size(name: String): Int
external fun headSize(name: String): Int
external fun loadHeads(writes: Boolean, done: () -> Unit)
external fun read(name: String, at: Int, into: Int, n: Int): Boolean
external fun want(id: Int, list: String): Boolean
external fun sooner(ids: String)
external fun hasDisk(): Boolean
external fun fileOpen(id: Int, name: String)
external fun fileWrite(id: Int, at: Double, from: Int, n: Int): Boolean
external fun fileClose(id: Int, mime: String): String
