package com.storescore.app

import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.storescore.app.data.SafeFile
import com.storescore.app.system.Computer
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.io.File
import kotlin.math.roundToInt

/** Where the window stood last time, so that it opens there again. */
class WindowPlace(file: File) {
    private val file = SafeFile(file)
    /** The last place of the window while it was neither maximised nor full screen. */
    private var free = listOf(0, 0, 0, 0)
    private var asked = DpSize.Zero
    /** What some Linux desktops take off the size for their own frame. Left in, the window would shrink a little every day. */
    private var frame: DpSize? = null

    fun state(screens: List<Rectangle> = monitors()): WindowState {
        val n = file.read { t -> t.trim().split(' ').map { it.toIntOrNull() ?: return@read null }.takeIf { it.size == 5 } }
        return state(n, screens).also { s -> asked = s.size; free = n?.take(4) ?: listOf(100, 100, s.size.width.value.toInt(), s.size.height.value.toInt()) }
    }

    fun keep(s: WindowState) {
        val at = s.position
        if (s.placement == WindowPlacement.Fullscreen || s.isMinimized || !at.isSpecified) return
        val big = s.placement == WindowPlacement.Maximized
        if (!big) {
            val f = frame ?: (asked - s.size).let { if (it.width.value in 0f..60f && it.height.value in 0f..60f) it else DpSize.Zero }.also { frame = it }
            free = listOf(at.x, at.y, s.size.width + f.width, s.size.height + f.height).map { it.value.roundToInt() }
        }
        Computer.quietly("window") { file.write((free + if (big) 1 else 0).joinToString(" ")) }
    }

    companion object {
        private fun monitors() = Computer.quietly("screens") { GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.map { it.defaultConfiguration.bounds } }.orEmpty()

        internal fun state(n: List<Int>?, screens: List<Rectangle>): WindowState {
            val biggest = screens.maxByOrNull { it.width.toLong() * it.height } ?: Rectangle(0, 0, 1280, 800)
            val fresh = DpSize(minOf(1180, biggest.width * 9 / 10).dp, minOf(800, biggest.height * 9 / 10).dp)
            if (n == null) return WindowState(position = WindowPosition(Alignment.Center), size = fresh)
            val size = DpSize(n[2].coerceIn(MIN_WIDTH, 10_000).dp, n[3].coerceIn(MIN_HEIGHT, 10_000).dp)
            // The second monitor may be gone. The bar at the top has to be reachable.
            val reachable = screens.any { it.intersects(Rectangle(n[0] + 40, n[1], (n[2] - 80).coerceAtLeast(1), 30)) }
            return WindowState(if (n[4] == 1) WindowPlacement.Maximized else WindowPlacement.Floating, position = if (reachable) WindowPosition(n[0].dp, n[1].dp) else WindowPosition(Alignment.Center), size = if (reachable) size else fresh)
        }
        const val MIN_WIDTH = 400
        const val MIN_HEIGHT = 560
    }
}
