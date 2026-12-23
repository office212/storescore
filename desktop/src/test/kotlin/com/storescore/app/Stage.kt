package com.storescore.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.storescore.app.core.LanguageChoice
import com.storescore.app.core.Settings
import com.storescore.app.core.ThemeChoice
import com.storescore.app.di.DesktopGraph
import com.storescore.app.export.locale
import com.storescore.app.playback.SilentSpeakers
import com.storescore.app.playback.Speakers
import com.storescore.app.system.Autostart
import com.storescore.app.system.Computer
import com.storescore.app.ui.nav.Route
import com.storescore.app.ui.screens.Catalog
import com.storescore.app.ui.visual.Graphics
import org.jetbrains.skia.EncodedImageFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.swing.Swing
import java.io.File
import java.nio.file.Files
import javax.swing.SwingUtilities

val shots = File("build/screenshots").apply { mkdirs() }

/** The real program without a window: its own folder, a speaker that makes no sound, and no effect on the computer. */
fun desk(settings: Settings = Settings(businessType = "CAFE", businessName = "Café Noga"), dir: File = Files.createTempDirectory("storescore").toFile(), speakers: Speakers = SilentSpeakers(), autostart: Autostart = Autostart(Computer.Kind.LINUX, dir, null)) =
    DesktopGraph(File(dir, "data"), speakers, autostart, File(dir, "Music"), {}).also { g -> g.library.update { it.copy(settings = settings) } }

/** Draws the inside of the window into pictures, on the thread that also draws the real one. Time goes as fast as the pictures are drawn. */
fun stage(desk: DesktopGraph, width: Int = 1180, height: Int = 800, scale: Float = 1f, start: Route? = null, act: Stage.() -> Unit) {
    Catalog.load(); Graphics.shaded = false
    val s = Stage(desk, (width * scale).toInt(), (height * scale).toInt(), scale, start)
    try { s.settle(1200); s.act() } finally { s.close() }
}

class Stage(desk: DesktopGraph, width: Int, height: Int, scale: Float, start: Route?) {
    private var at by mutableStateOf(start); private var openings by mutableIntStateOf(0)
    private var time = 0L
    private fun <T> onScreen(work: () -> T): T { var r: Result<T>? = null; SwingUtilities.invokeAndWait { r = runCatching(work) }; return r!!.getOrThrow() }
    private val scene = onScreen {
        ImageComposeScene(width, height, Density(scale), Dispatchers.Swing) {
            CompositionLocalProvider(LocalLifecycleOwner provides Awake) { Content(desk, desk.library.data.value.settings.language.locale(), at, openings) }
        }
    }

    fun go(route: Route, ms: Int = 1200) { onScreen { at = route; openings++ }; settle(ms) }

    /** Lets animations and background work go on for a while. The light never stands still, so waiting for rest would take forever. */
    fun settle(ms: Int = 600) = repeat(ms / 40) { onScreen { time += 40_000_000; scene.render(time).close() }; Thread.sleep(4) }

    fun click(x: Float, y: Float) {
        onScreen { scene.sendPointerEvent(PointerEventType.Move, Offset(x, y)); scene.sendPointerEvent(PointerEventType.Press, Offset(x, y)) }; settle(80)
        onScreen { scene.sendPointerEvent(PointerEventType.Release, Offset(x, y)) }; settle()
    }

    /** [shaded]: without a graphics chip the light program takes most of a second for each picture, so it only draws the one that is kept. */
    fun shoot(name: String, shaded: Boolean = true) {
        val png = onScreen {
            Graphics.shaded = shaded; time += 40_000_000; scene.render(time).close(); time += 40_000_000
            scene.render(time).use { it.encodeToData(EncodedImageFormat.PNG)!!.bytes }.also { Graphics.shaded = false }
        }
        File(shots, "$name.png").writeBytes(png)
    }

    fun close() = onScreen { scene.close() }
}

/** A real window tells the screens that they can be seen; the test does it here. */
private object Awake : LifecycleOwner {
    override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
}

fun look(language: LanguageChoice = LanguageChoice.ENGLISH, theme: ThemeChoice = ThemeChoice.DARK) = Settings(businessType = "CAFE", businessName = if (language == LanguageChoice.HEBREW) "קפה נוגה" else "Café Noga", language = language, theme = theme)
