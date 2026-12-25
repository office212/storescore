package com.storescore.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.isTraySupported
import androidx.compose.ui.window.rememberTrayState
import com.storescore.app.core.AppGraph
import com.storescore.app.core.PlayerStatus
import com.storescore.app.di.CatalogPresets
import com.storescore.app.di.DesktopGraph
import com.storescore.app.export.locale
import com.storescore.app.platform.Back
import com.storescore.app.platform.Counter
import com.storescore.app.platform.Files
import com.storescore.app.platform.LocalUiLocale
import com.storescore.app.platform.Words
import com.storescore.app.platform.isHebrew
import com.storescore.app.system.AssistantDoor
import com.storescore.app.system.Autostart
import com.storescore.app.system.Computer
import com.storescore.app.system.Log
import com.storescore.app.system.Mcp
import com.storescore.app.system.OneProgram
import com.storescore.app.ui.components.Banner
import com.storescore.app.ui.components.BannerKind
import com.storescore.app.ui.components.StoreIcons
import com.storescore.app.ui.nav.AppRoot
import com.storescore.app.ui.nav.Route
import com.storescore.app.ui.screens.Catalog
import com.storescore.app.ui.screens.setting
import com.storescore.app.ui.screens.togglePlay
import com.storescore.app.ui.theme.Space
import com.storescore.app.ui.visual.Graphics
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.play.EngineParts
import com.storescore.engine.share.Guide
import com.storescore.engine.synth.SynthRendererFactory
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.jetbrains.skia.Image
import org.jetbrains.skiko.GraphicsApi
import org.jetbrains.skiko.SkiaLayer
import java.awt.Dimension
import java.util.Locale

fun main(args: Array<String>) {
    if (Mcp.FLAG in args) return forAssistant()
    val test = args.firstOrNull { it.startsWith("--selftest=") }?.let { SelfTest.prepare(java.io.File(it.substringAfter('=')).absoluteFile) }
    val one = OneProgram(Computer.dataDir)
    if (!one.claim()) return
    Log.open(Computer.dataDir)
    Log.info("StoreScore ${BuildConfig.VERSION_NAME} on ${System.getProperty("os.name")} ${System.getProperty("os.version")}, Java ${System.getProperty("java.version")}")
    Thread.setDefaultUncaughtExceptionHandler { t, e -> Log.error("thread ${t.name}", e) }
    val desk = if (test == null) DesktopGraph() else DesktopGraph(speakers = test.speakers).also { d -> d.library.update { it.copy(settings = SelfTest.SETTINGS) } }
    // The computer is switched off, or the person signs out.
    Runtime.getRuntime().addShutdownHook(Thread { desk.close(); one.release() })
    val hidden = Autostart.HIDDEN in args
    desk.start(hidden)
    Thread { Catalog.warmUp() }.apply { isDaemon = true; start() }
    val program = Program(desk, visible = !hidden || !isTraySupported)
    one.listen { program.show() }
    desk.openDoor { query -> program.link = query; program.show() }
    // A click on the icon in the Dock, after the window was closed over playing music.
    if (Computer.kind == Computer.Kind.MAC) Computer.quietly("dock") { java.awt.Desktop.getDesktop().addAppEventListener(java.awt.desktop.AppReopenedListener { program.show() }) }
    test?.drive(program)
    application(exitProcessOnExit = true) { Shell(program, ::exitApplication) }
}

/** Started by an assistant, without a window. What it asks for is done by the program that plays; that one is started only when it is needed. */
private fun forAssistant() {
    // Nothing but the protocol may be written there.
    val out = java.io.FileOutputStream(java.io.FileDescriptor.out); System.setOut(System.err)
    val door = AssistantDoor(Computer.dataDir); val guide by lazy { Guide(EngineParts(Styles, ProceduralComposer, SynthRendererFactory, CatalogPresets).recipes) }
    Mcp({ guide }) { tool, args -> door.ask(tool, args, Computer::startProgram) }.serve(System.`in`, out)
    kotlin.system.exitProcess(0)
}

/** What the window, the icon beside the clock and a second start of the program share. */
class Program(val desk: DesktopGraph, visible: Boolean, val tray: Boolean = isTraySupported) {
    var visible by mutableStateOf(visible)
    /** Changes whenever somebody asks for the window, also when it is only covered by another. */
    var calls by mutableIntStateOf(0)
    /** The first time the window closes over playing music, the person is told where the music went. */
    var told by mutableStateOf(false)
    val place = WindowPlace(java.io.File(Computer.dataDir, "window"))
    init { desk.health.staysBesideClock = tray }
    /** Music or a day program that somebody handed over, until the window has shown it. */
    var link by mutableStateOf<String?>(null)
    fun show() { visible = true; calls++ }
}

@Composable
private fun ApplicationScope.Shell(p: Program, exit: () -> Unit) {
    val settings = p.desk.library.data.collectAsState().value.settings
    val locale = settings.language.locale()
    CompositionLocalProvider(LocalUiLocale provides locale) {
        val icon = remember { BitmapPainter(Image.makeFromEncoded(Files.open("icon.png").use { it.readBytes() }).toComposeImageBitmap(), filterQuality = FilterQuality.High) }
        val tray = rememberTrayState()
        val state by p.desk.graph.player.state.collectAsState()
        val stuck = state.status == PlayerStatus.ERROR
        val now = if (stuck) stringResource(R.string.player_error) else state.now?.title?.get(locale.isHebrew)
        if (p.tray) Tray(icon, tray, now?.let { "StoreScore: $it" } ?: "StoreScore", onAction = p::show) {
            Item(stringResource(R.string.desk_open), onClick = p::show)
            Item(stringResource(if (state.status == PlayerStatus.PLAYING || state.status == PlayerStatus.PREPARING) R.string.cmp_pause else R.string.cmp_play), onClick = p.desk.graph::togglePlay)
            Item(stringResource(R.string.cmp_next), enabled = state.now != null, onClick = p.desk.graph.player::next)
            // Else somebody who wants silence would have to open the window for it.
            if (stuck) Item(stringResource(R.string.player_error_stop), onClick = p.desk.graph.player::stop)
            Separator()
            Item(stringResource(R.string.desk_quit), onClick = exit)
        }
        val size = remember { p.place.state() }
        // The counter screen takes the whole monitor and gives it back as it was.
        LaunchedEffect(Counter.open > 0) {
            if (Counter.open > 0) { val before = size.placement; size.placement = WindowPlacement.Fullscreen; try { awaitCancellation() } finally { size.placement = before } }
        }
        LaunchedEffect(size) { snapshotFlow { Triple(size.size, size.position, size.placement) }.collectLatest { delay(1000); p.place.keep(size) } }
        Window(
            onCloseRequest = {
                if (p.tray && p.desk.hasDuty()) {
                    p.visible = false
                    if (!p.told) { p.told = !stuck; tray.sendNotification(Notification("StoreScore", Words.text(locale, if (stuck) R.string.desk_hidden_stuck else R.string.desk_hidden), Notification.Type.None)) }
                } else exit()
            },
            state = size, visible = p.visible, title = "StoreScore", icon = icon, onKeyEvent = { shortcut(it, p.desk.graph) },
        ) {
            LaunchedEffect(Unit) {
                window.minimumSize = Dimension(WindowPlace.MIN_WIDTH, WindowPlace.MIN_HEIGHT)
                val card = videoCard(window)
                // Without a driver, or over a remote connection, Windows offers a "chip" that is really the processor.
                Graphics.shaded = window.renderApi !in setOf(GraphicsApi.SOFTWARE_COMPAT, GraphicsApi.SOFTWARE_FAST) && "Microsoft Basic" !in card
                Log.info("graphics: ${window.renderApi} $card, light program: ${Graphics.shaded}")
            }
            LaunchedEffect(p.calls) { if (p.calls > 0) { size.isMinimized = false; window.toFront(); window.requestFocus() } }
            Content(p.desk, locale, link = p.link, onLink = { p.link = null })
        }
    }
}

/** Everything inside the window. Also what tests and the self-test draw. */
@Composable
fun Content(desk: DesktopGraph, locale: Locale, start: Route? = null, openings: Int = 0, link: String? = null, onLink: () -> Unit = {}) {
    CompositionLocalProvider(LocalUiLocale provides locale, LocalLayoutDirection provides if (locale.isHebrew) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        val silent by desk.hub.noSpeaker.collectAsState()
        Box(Modifier.fillMaxSize().drawWithContent { drawContent(); if (Counter.light < 1f) drawRect(Color.Black, alpha = 1f - Counter.light) }) {
            // A new language is a new app: dates, numbers and the reading direction all change with it.
            key(locale) { AppRoot(desk.graph, { choice -> desk.graph.setting { it.copy(language = choice) } }, start, openings, link, onLink) }
            if (silent) com.storescore.app.ui.theme.StoreScoreTheme { Banner(stringResource(R.string.desk_no_speaker), Modifier.align(Alignment.TopCenter).padding(Space.lg).widthIn(max = 520.dp), BannerKind.Warning, stringResource(R.string.desk_no_speaker_text), StoreIcons.VolumeUp) }
        }
    }
}

/** Escape goes back, the space bar plays and rests: only when no field or button wanted the key first. */
internal fun shortcut(e: KeyEvent, graph: AppGraph): Boolean {
    if (e.type != KeyEventType.KeyDown) return false
    return when (e.key) {
        Key.Escape -> Back.press()
        Key.Spacebar, Key.MediaPlayPause -> { graph.togglePlay(); true }
        Key.MediaNext -> { graph.player.next(); true }
        else -> false
    }
}

/** Only Windows is asked: elsewhere the drawing library itself refuses chips that are none. */
private fun videoCard(window: java.awt.Container): String {
    if (Computer.kind != Computer.Kind.WINDOWS) return ""
    fun find(c: java.awt.Component): SkiaLayer? = c as? SkiaLayer ?: (c as? java.awt.Container)?.components?.firstNotNullOfOrNull(::find)
    return Computer.quietly("video card") { find(window)?.renderInfo?.lines()?.firstOrNull { it.startsWith("Video card") } }.orEmpty()
}
