@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")
@file:OptIn(InternalComposeUiApi::class)
package com.storescore.app

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireOwner
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.storescore.app.core.LanguageChoice
import com.storescore.app.core.Settings
import com.storescore.app.core.ThemeChoice
import com.storescore.app.di.CatalogPresets
import com.storescore.app.di.DesktopGraph
import com.storescore.app.export.locale
import com.storescore.app.playback.SilentSpeakers
import com.storescore.app.playback.Speakers
import com.storescore.app.system.Autostart
import com.storescore.app.system.Computer
import com.storescore.app.ui.nav.Route
import com.storescore.app.ui.screens.Catalog
import com.storescore.app.ui.visual.Graphics
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.play.EngineParts
import com.storescore.engine.synth.SynthRendererFactory
import org.jetbrains.skia.EncodedImageFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.swing.Swing
import java.io.File
import java.nio.file.Files
import javax.swing.SwingUtilities

val shots = File("build/screenshots").apply { mkdirs() }

/** The real program without a window: its own folder, a speaker that makes no sound, and no effect on the computer. */
fun desk(
    settings: Settings = Settings(businessType = "CAFE", businessName = "Café Noga"), dir: File = Files.createTempDirectory("storescore").toFile(), speakers: Speakers = SilentSpeakers(), autostart: Autostart = Autostart(Computer.Kind.LINUX, dir, null),
    awake: (Boolean) -> Unit = {}, parts: EngineParts = EngineParts(Styles, ProceduralComposer, SynthRendererFactory, CatalogPresets),
) = DesktopGraph(File(dir, "data"), speakers, autostart, File(dir, "Music"), awake, parts).also { g -> g.library.update { it.copy(settings = settings) } }

/** Draws the inside of the window into pictures, on the thread that also draws the real one. Time goes as fast as the pictures are drawn. */
fun stage(desk: DesktopGraph, width: Int = 1180, height: Int = 800, scale: Float = 1f, start: Route? = null, act: Stage.() -> Unit) {
    Catalog.load(); Graphics.shaded = false
    val s = Stage(desk, (width * scale).toInt(), (height * scale).toInt(), scale, start)
    try { s.settle(1200); s.act() } finally { s.close() }
}

class Stage(private val desk: DesktopGraph, width: Int, height: Int, scale: Float, start: Route?) {
    private var at by mutableStateOf(start); private var openings by mutableIntStateOf(0)
    private var time = 0L
    private val trees = ArrayList<SemanticsOwner>()
    private fun <T> onScreen(work: () -> T): T { var r: Result<T>? = null; SwingUtilities.invokeAndWait { r = runCatching(work) }; return r!!.getOrThrow() }
    private val scene = onScreen {
        ImageComposeScene(width, height, Density(scale), Dispatchers.Swing) {
            CompositionLocalProvider(LocalLifecycleOwner provides Awake) { Box(Told(trees)) { Content(desk, desk.library.data.value.settings.language.locale(), at, openings) } }
        }
    }

    fun go(route: Route, ms: Int = 1200) { onScreen { at = route; openings++ }; settle(ms) }

    /** Lets animations and background work go on for a while. The light never stands still, so waiting for rest would take forever. */
    fun settle(ms: Int = 600) = repeat(ms / 40) { onScreen { time += 40_000_000; scene.render(time).close() }; Thread.sleep(4) }

    /** Music runs in real time, pictures do not. */
    fun until(what: String, sec: Int = 60, ok: () -> Boolean) { val end = System.nanoTime() + sec * 1_000_000_000L; while (!ok()) { check(System.nanoTime() < end) { "$what: not after $sec s" }; settle(40) } }

    /** Where the element with this name is, as a screen reader finds it. */
    fun find(name: String): Rect = onScreen { trees.flatMap { it.getAllSemanticsNodes(true) }.first { name in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }.boundsInRoot }

    fun click(x: Float, y: Float, button: PointerButton = PointerButton.Primary) { drag(Offset(x, y), Offset(x, y), button); settle() }

    /** [held] looks while the button is still down. */
    fun drag(from: Offset, to: Offset, button: PointerButton = PointerButton.Primary, held: () -> Unit = {}) {
        fun send(e: PointerEventType, at: Offset, b: PointerButton? = null, ms: Int = 80) { onScreen { scene.sendPointerEvent(e, at, button = b) }; settle(ms) }
        send(PointerEventType.Move, from); send(PointerEventType.Press, from, button)
        if (from != to) for (i in 1..8) send(PointerEventType.Move, from + (to - from) * (i / 8f), ms = 40)
        held(); send(PointerEventType.Release, to, button)
    }

    fun wheel(at: Offset, by: Offset) { onScreen { scene.sendPointerEvent(PointerEventType.Scroll, at, scrollDelta = by) }; settle() }

    /** As in the real window: what nothing on the page wants goes to the window. */
    fun press(key: Key) { for (t in listOf(KeyEventType.KeyDown, KeyEventType.KeyUp)) onScreen { val e = KeyEvent(key, t); scene.sendKeyEvent(e) || shortcut(e, desk.graph) }; settle(80) }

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

/** Hands out what a screen reader would be told of the page. The scene for pictures keeps it to itself. */
private data class Told(val trees: MutableList<SemanticsOwner>) : ModifierNodeElement<Told.Node>() {
    class Node(private val trees: MutableList<SemanticsOwner>) : Modifier.Node() { override fun onAttach() { trees += requireOwner().semanticsOwner } }
    override fun create() = Node(trees)
    override fun update(node: Node) = Unit
}

/** A real window tells the screens that they can be seen; the test does it here. */
private object Awake : LifecycleOwner {
    override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
}

fun look(language: LanguageChoice = LanguageChoice.ENGLISH, theme: ThemeChoice = ThemeChoice.DARK) = Settings(businessType = "CAFE", businessName = if (language == LanguageChoice.HEBREW) "קפה נוגה" else "Café Noga", language = language, theme = theme)
