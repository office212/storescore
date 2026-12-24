package com.storescore.app

import com.storescore.app.core.ExportFormat
import com.storescore.app.core.ExportState
import com.storescore.app.core.ExportTarget
import com.storescore.app.core.LanguageChoice
import com.storescore.app.core.PlayerStatus
import com.storescore.app.core.Settings
import com.storescore.app.di.DesktopGraph
import com.storescore.app.playback.SilentSpeakers
import com.storescore.app.playback.Speaker
import com.storescore.app.playback.Speakers
import com.storescore.app.playback.SystemSpeakers
import com.storescore.app.system.Autostart
import com.storescore.app.system.Computer
import com.storescore.app.system.Log
import com.storescore.app.ui.screens.togglePlay
import com.storescore.app.ui.visual.Graphics
import com.storescore.engine.catalog.Presets
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.synth.SoundPacks
import java.awt.Robot
import java.awt.Window
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import kotlin.math.abs
import kotlin.system.exitProcess

/**
 * StoreScore --selftest=folder: the installed program opens its window, plays, exports and photographs itself, writes down what worked, and ends.
 * This is how the build machines prove that an installer contains a program that runs, on systems nobody here has at hand.
 */
class SelfTest(private val out: File) {
    private val report = StringBuilder(); private var failed = 0
    private val peak = AtomicInteger()
    private val hasSpeaker = try { SystemSpeakers.open(100).close(); true } catch (_: Exception) { false }

    /** What goes to the loudspeakers is measured on its way. A build machine without a sound card gets one that only keeps the time. */
    val speakers = Speakers { ms ->
        val real = (if (hasSpeaker) SystemSpeakers else SilentSpeakers()).open(ms)
        object : Speaker by real {
            override fun write(pcm: ShortArray, offset: Int, frames: Int): Int {
                for (i in 2 * offset until 2 * (offset + frames)) if (abs(pcm[i].toInt()) > peak.get()) peak.set(abs(pcm[i].toInt()))
                return real.write(pcm, offset, frames)
            }
        }
    }

    private fun say(line: String) { report.append(line).append('\n'); Log.info("selftest: $line") }
    private fun step(name: String, work: () -> String) = try { say("ok      $name: ${work()}") } catch (e: Throwable) { failed++; say("FAILED  $name: $e"); Log.error(name, e) }
    private fun until(sec: Int, what: String, ok: () -> Boolean) { val end = System.nanoTime() + sec * 1_000_000_000L; while (!ok()) { check(System.nanoTime() < end) { "$what: not after $sec s" }; Thread.sleep(20) } }
    private fun window(): Window = Window.getWindows().first { it.isShowing && it is javax.swing.JFrame }

    private fun photograph(name: String): String {
        val w = window(); SwingUtilities.invokeAndWait { w.toFront() }; Thread.sleep(300)
        val picture = Robot(w.graphicsConfiguration.device).createScreenCapture(w.bounds)
        ImageIO.write(picture, "png", File(out, "$name.png"))
        val colours = HashSet<Int>(); for (y in 0 until picture.height step 7) for (x in 0 until picture.width step 7) colours += picture.getRGB(x, y)
        return "${picture.width} x ${picture.height}, ${colours.size} colours"
    }

    /** Runs next to the real program, whose window is opening. */
    fun drive(p: Program) = Thread({
        val desk = p.desk; val player = desk.graph.player
        say("StoreScore ${BuildConfig.VERSION_NAME}, ${System.getProperty("os.name")} ${System.getProperty("os.version")} ${System.getProperty("os.arch")}, Java ${System.getProperty("java.version")}, sound output: $hasSpeaker, icon beside the clock: ${p.tray}")
        step("window") { until(60, "window") { Window.getWindows().any { it.isShowing && it is javax.swing.JFrame } }; Thread.sleep(3000); "light program ${Graphics.shaded}" }
        step("recorded instruments") { check(SoundPacks.source.toString().isNotEmpty()); DesktopGraph.packs()!!.listFiles()!!.count { it.extension == "ssp" }.also { check(it > 50) { it } }.toString() }
        step("picture") { photograph("home") }
        step("music") {
            val t = System.nanoTime(); desk.graph.togglePlay()
            until(60, "playing") { player.state.value.status == PlayerStatus.PLAYING }; val ms = (System.nanoTime() - t) / 1_000_000
            until(30, "position") { (player.state.value.now?.positionMs ?: 0) > 8000 }
            check(peak.get() > 1000) { "silent, peak ${peak.get()}" }
            "${player.state.value.now!!.title.en}, after $ms ms, peak ${peak.get()}"
        }
        step("another place in the music") {
            val before = player.state.value.now!!; val to = before.durationMs / 2; val t = System.nanoTime(); player.seek(before.request, to)
            until(2, "the new place") { player.state.value.now!!.positionMs >= to }; val ms = (System.nanoTime() - t) / 1_000_000
            // However long the new music takes to make, nothing may show the old place again.
            repeat(80) { Thread.sleep(50); player.state.value.let { check(it.status == PlayerStatus.PLAYING && it.now!!.positionMs >= to) { "${it.status} at ${it.now?.positionMs}, not $to" } } }
            check(player.state.value.now!!.positionMs > to + 2000) { "stands still" }
            peak.set(0); until(5, "sound at the new place") { peak.get() > 1000 }
            "half of the piece, shown after $ms ms, peak ${peak.get()}"
        }
        step("picture while playing") { photograph("playing") }
        step("Hebrew") { desk.library.update { it.copy(settings = it.settings.copy(language = LanguageChoice.HEBREW)) }; Thread.sleep(2500); photograph("hebrew") }
        step("closed window") {
            fun used() = ProcessHandle.current().info().totalCpuDuration().get().toMillis()
            fun share(ms: Long): Long { val a = used(); Thread.sleep(ms); return (used() - a) * 100 / ms }
            val open = share(4000); p.visible = false; Thread.sleep(1500); val at = player.state.value.now!!.positionMs; val closed = share(6000)
            check(player.state.value.now!!.positionMs - at > 5000) { "the music stopped with the window" }
            p.show(); until(10, "window") { Window.getWindows().any { it.isShowing && it is javax.swing.JFrame } }
            "music goes on; processor $open% of one core with the window, $closed% without, ${Runtime.getRuntime().run { totalMemory() - freeMemory() } / 1_000_000} MB used"
        }
        step("export") {
            val t = System.nanoTime()
            desk.graph.exporter.export(ExportTarget.Piece(PieceRequest(Presets.beginner.first().styles.first().styleId, 11, 120), "בוקר Morning"), ExportFormat.MP3, true)
            until(300, "export") { desk.graph.exporter.state.value !is ExportState.Running }
            val s = System.nanoTime() - t; val done = desk.graph.exporter.state.value as? ExportState.Done ?: error(desk.graph.exporter.state.value)
            for (f in done.files) File(java.net.URI(f.uri)).let { check(it.length() > 10_000) { it }; it.copyTo(File(out, it.name), true) }
            "two minutes of music in ${s / 1_000_000_000} s: " + done.files.joinToString { it.name }
        }
        step("start with the computer") {
            val a = Autostart(); if (!a.possible) "not installed, so not possible" else { val before = a.on; a.on = true; check(a.on); a.on = before; check(a.on == before); "can be switched on and off" }
        }
        step("staying awake") { Computer.stayAwake(true); Thread.sleep(500); "asked" }
        step("pause") { player.pause(); until(10, "paused") { player.state.value.status == PlayerStatus.PAUSED }; "paused" }
        step("another place in a pause") {
            Thread.sleep(700); val now = player.state.value.now!!; val to = now.durationMs / 4; player.seek(now.request, to)
            until(5, "the new place") { player.state.value.now?.let { abs(it.positionMs - to) < 100 } == true }
            peak.set(0); Thread.sleep(1500)
            check(player.state.value.status == PlayerStatus.PAUSED && peak.get() == 0) { "${player.state.value.status}, peak ${peak.get()}" }
            player.resume(); until(10, "going on from there") { player.state.value.let { it.status == PlayerStatus.PLAYING && it.now!!.positionMs in to + 500..to + 10_000 } }
            player.pause(); until(10, "paused") { player.state.value.status == PlayerStatus.PAUSED }
            "silent until play, then on from there"
        }
        say(if (failed == 0) "ALL OK" else "$failed FAILED")
        File(out, "report.txt").writeText(report.toString())
        exitProcess(if (failed == 0) 0 else 1)
    }, "selftest").start()

    companion object {
        /** Its own data and music folders, so that a test never touches what somebody made. */
        fun prepare(out: File): SelfTest {
            out.mkdirs(); System.setProperty("storescore.data", File(out, "data").path); System.setProperty("storescore.music", File(out, "music").path)
            return SelfTest(out)
        }
        val SETTINGS = Settings(businessType = "CAFE", businessName = "Café Noga", language = LanguageChoice.ENGLISH)
    }
}
