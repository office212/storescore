@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class, kotlin.wasm.unsafe.UnsafeWasmMemoryApi::class)
package com.storescore.app.platform

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.storescore.app.system.read
import com.storescore.app.system.size
import java.io.InputStream
import kotlin.wasm.unsafe.Pointer
import kotlin.wasm.unsafe.withScopedMemoryAllocator

/** Bytes that the browser writes into the plain memory of this program, as a Kotlin array. */
fun fromPage(n: Int, fill: (Int) -> Unit): ByteArray = withScopedMemoryAllocator { m ->
    val p = m.allocate(n + 8); fill(p.address.toInt()); val out = ByteArray(n); var i = 0
    while (i + 4 <= n) { val x = (p + i).loadInt(); out[i] = x.toByte(); out[i + 1] = (x shr 8).toByte(); out[i + 2] = (x shr 16).toByte(); out[i + 3] = (x shr 24).toByte(); i += 4 }
    while (i < n) { out[i] = (p + i).loadByte(); i++ }
    out
}

fun <T> toPage(bytes: ByteArray, take: (Int) -> T): T = withScopedMemoryAllocator { m ->
    val p: Pointer = m.allocate(bytes.size + 1); for (i in bytes.indices) (p + i).storeByte(bytes[i]); take(p.address.toInt())
}

/** What the build has put into app.bin, which is here before anything is drawn. */
object Files {
    fun bytes(path: String): ByteArray { val n = size(path); check(n >= 0) { "missing on the page: $path" }; return fromPage(n) { read(path, it) } }
    fun open(path: String) = InputStream(bytes(path))
    fun lines(path: String, each: (List<String>) -> Unit) = bytes(path).decodeToString().trimEnd('\n').split('\n').forEach { each(it.split('\t', limit = 3)) }
    private val names: Map<Int, String> by lazy { HashMap<Int, String>().also { m -> lines("files.tsv") { (id, path) -> m[id.toInt()] = path } } }
    fun resource(id: Int): InputStream = open("res/${names.getValue(id)}")
}

/** One of the simple vector drawings of the app: paths in one colour each. */
fun drawing(id: Int): ImageVector {
    val lines = Files.resource(id).readBytes().decodeToString().split('\n'); val (w, h, vw, vh) = lines[0].split('\t').map { it.toFloat() }
    val b = ImageVector.Builder(defaultWidth = w.dp, defaultHeight = h.dp, viewportWidth = vw, viewportHeight = vh)
    for (l in lines.drop(1)) {
        val (rule, fill, path) = l.split('\t')
        b.addPath(
            PathParser().parsePathString(path).toNodes(), if (rule == "evenOdd") PathFillType.EvenOdd else PathFillType.NonZero,
            fill = SolidColor(fill.removePrefix("#").toLongOrNull(16)?.let { if (it > 0xFFFFFF) Color(it) else Color(it or 0xFF000000) } ?: Color.White),
        )
    }
    return b.build()
}
