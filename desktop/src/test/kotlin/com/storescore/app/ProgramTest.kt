package com.storescore.app

import com.storescore.app.core.ExportFormat
import com.storescore.app.core.ExportState
import com.storescore.app.core.ExportTarget
import com.storescore.app.core.LanguageChoice
import com.storescore.app.core.PlayerStatus
import com.storescore.app.data.FileLibrary
import com.storescore.app.data.SessionStore
import com.storescore.app.di.CatalogPresets
import com.storescore.app.di.DesktopGraph
import com.storescore.app.playback.AudioOutput
import com.storescore.app.playback.Keeper
import com.storescore.app.playback.PlaybackHub
import com.storescore.app.playback.SilentSpeakers
import com.storescore.app.playback.Speaker
import com.storescore.engine.catalog.Presets
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.Composer
import com.storescore.engine.model.L10n
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.StyleSpec
import com.storescore.engine.play.EngineParts
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.SessionSource
import com.storescore.engine.synth.SynthRendererFactory
import org.apache.pdfbox.Loader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.PrintWriter
import java.nio.file.Files
import java.time.Instant
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.system.exitProcess

/** The whole program without its window. */
class ProgramTest {
    private val style = Presets.beginner.first().styles.first().styleId
    private fun until(what: String, sec: Int = 60, ok: () -> Boolean) { val end = System.nanoTime() + sec * 1_000_000_000L; while (!ok()) { assertTrue(what, System.nanoTime() < end); Thread.sleep(10) } }
    private fun DesktopGraph.status() = graph.player.state.value.status
    private val source = SessionSource.Endless(PlayItem.Style("1", style, 7)); private val title = L10n("Test", "בדיקה")
    private fun DesktopGraph.playSome(ms: Long = 3000) { start(false); graph.player.play(source, title); until("playing") { (graph.player.state.value.now?.positionMs ?: 0) > ms } }

    @Test fun `music plays, is heard, and goes on after the program was closed`() {
        val dir = Files.createTempDirectory("program").toFile(); val loud = AtomicLong(); val frames = AtomicLong()
        val speakers = SilentSpeakers { a, o, n -> frames.addAndGet(n.toLong()); var m = 0; for (i in 2 * o until 2 * (o + n)) m = maxOf(m, abs(a[i].toInt())); if (m > 500) loud.addAndGet(n.toLong()) }
        val a = desk(dir = dir, speakers = speakers); a.start(false)
        assertFalse(a.hasDuty())
        a.graph.player.play(SessionSource.Endless(PlayItem.Style("1", style, 7)), L10n("Test", "בדיקה"))
        until("playing") { a.status() == PlayerStatus.PLAYING }; until("heard") { loud.get() > 3 * 44100 }
        assertTrue(a.hasDuty())
        val title = a.graph.player.state.value.now!!.title; val at = a.graph.player.state.value.now!!.positionMs
        a.close()

        val b = desk(dir = dir, speakers = speakers); b.start(false)
        until("goes on") { b.status() == PlayerStatus.PLAYING }
        assertEquals(title, b.graph.player.state.value.now!!.title); assertTrue(b.graph.player.state.value.now!!.positionMs >= at - 6000)
        b.graph.player.pause(); until("paused") { b.status() == PlayerStatus.PAUSED }
        b.close()

        // Paused by hand: opening the window again does not make noise, it offers to go on.
        val c = desk(dir = dir, speakers = speakers); c.start(false); Thread.sleep(1500)
        assertFalse(c.status() == PlayerStatus.PLAYING)
        c.close()
    }

    // ---- another place in the piece ----

    @Test fun `another place is shown at once, heard without a gap and never taken back`() {
        val writes = ConcurrentLinkedQueue<Long>(); val d = desk(speakers = SilentSpeakers { _, _, _ -> writes += System.nanoTime() }); d.playSome(); val p = d.graph.player
        val before = p.state.value.now!!; val to = before.durationMs / 2; val t = System.nanoTime(); p.seek(before.request, to)
        until("shown", 5) { p.state.value.now!!.positionMs >= to }; var last = System.nanoTime(); var busy = 0L
        while (System.nanoTime() < t + 5_000_000_000) { val s = p.state.value; assertEquals(PlayerStatus.PLAYING, s.status); assertTrue("${s.now}", s.now!!.positionMs >= to); System.nanoTime().let { busy = maxOf(busy, it - last); last = it }; Thread.sleep(5) }
        val gap = writes.filter { it > t }.zipWithNext { a, b -> b - a }.max() / 1_000_000; assertTrue("$gap ms without sound", gap < AudioOutput.BUFFER_MS + busy / 1_000_000) // a machine that has too much to do holds up this loop as well
        // Meant for a piece that is not the one being heard.
        p.seek(before.request.copy(seed = 1), 0); Thread.sleep(1000); assertTrue(p.state.value.now!!.positionMs > to)
        d.close()
    }

    @Test fun `a place chosen in a pause is silent, and is where the music goes on after the program was closed`() {
        val dir = Files.createTempDirectory("place").toFile(); val frames = AtomicLong(); val speakers = SilentSpeakers { _, _, n -> frames.addAndGet(n.toLong()) }
        val a = desk(dir = dir, speakers = speakers); a.playSome(); val p = a.graph.player
        p.pause(); until("paused") { a.status() == PlayerStatus.PAUSED }; Thread.sleep(700)
        val now = p.state.value.now!!; val to = now.durationMs / 2; val taken = frames.get(); p.seek(now.request, now.durationMs / 4); p.seek(now.request, to); Thread.sleep(300)
        repeat(200) { val s = p.state.value; assertEquals(PlayerStatus.PAUSED, s.status); assertEquals(to.toDouble(), s.now!!.positionMs.toDouble(), 100.0); Thread.sleep(10) }
        assertEquals("sound in a pause", taken, frames.get()); a.close()

        val b = desk(dir = dir, speakers = speakers); b.start(false); Thread.sleep(1500); assertFalse(b.status() == PlayerStatus.PLAYING)
        b.graph.player.continueLast(); until("goes on") { b.status() == PlayerStatus.PLAYING }
        assertEquals(now.title, b.graph.player.state.value.now!!.title); assertTrue("${b.graph.player.state.value.now}", b.graph.player.state.value.now!!.positionMs in to - 1000..to + 5000)
        b.close()
    }

    // ---- music that cannot be made ----

    @Test fun `music that got stuck comes back by itself, and the computer stays awake for it`() {
        val broken = Broken(); val awake = CopyOnWriteArrayList<Boolean>(); val d = desk(parts = broken.parts, awake = { awake += it }); d.start(false)
        d.graph.player.play(source, title); until("stuck") { d.status() == PlayerStatus.ERROR }
        assertTrue("closing the window must not end the program", d.hasDuty()); Thread.sleep(1500); broken.fails = false
        until("music", 20) { d.status() == PlayerStatus.PLAYING && d.graph.player.state.value.now != null }
        assertEquals(listOf(true), awake); d.close()
    }

    @Test fun `whoever stops the tries has silence, and can go on later`() {
        val broken = Broken(); val awake = CopyOnWriteArrayList<Boolean>(); val d = desk(parts = broken.parts, awake = { awake += it }); d.start(false)
        d.graph.player.play(source, title); until("stuck") { d.status() == PlayerStatus.ERROR }
        d.graph.player.stop(); until("silence") { d.status() == PlayerStatus.IDLE }; broken.fails = false
        Thread.sleep(8000); assertEquals(PlayerStatus.IDLE, d.status()); assertTrue(d.graph.player.state.value.offerContinue); assertEquals(listOf(true, false), awake); assertFalse(d.hasDuty())
        d.graph.player.continueLast(); until("music") { d.status() == PlayerStatus.PLAYING }; d.close()
    }

    @Test fun `a program that was closed while music was stuck goes on with the piece after the one that failed`() {
        val dir = Files.createTempDirectory("stuck").toFile(); val broken = Broken(); val a = desk(dir = dir, parts = broken.parts); a.start(false)
        a.graph.player.play(source, title); until("stuck") { a.status() == PlayerStatus.ERROR }; a.close()
        val b = desk(dir = dir); b.start(false); until("music") { b.status() == PlayerStatus.PLAYING && b.graph.player.state.value.now != null }
        b.graph.player.state.value.let { assertEquals(title, it.sourceTitle); assertTrue(it.now!!.request.seed != broken.last!!.seed); assertTrue("${it.now}", it.now!!.positionMs < 5000) }; b.close()
    }

    /** Memory so full that not even the error can be written down. */
    private class Full : OutOfMemoryError("test") { override fun printStackTrace(s: PrintWriter) = throw OutOfMemoryError("test, while it was written down") }

    /** Without the looks the picture stands still, no opening comes, and no trouble is ever noticed. */
    @Test fun `an error in one look does not end the looking`() {
        val dir = Files.createTempDirectory("looks").toFile(); val bad = AtomicBoolean()
        val clock = { if (bad.getAndSet(false)) throw Full(); Instant.now() }
        val asked = CopyOnWriteArrayList<Boolean>(); val keeper = object : Keeper { override fun guard(shouldPlay: Boolean) { asked += shouldPlay; if (asked.size == 1) throw Full() } }
        val hub = PlaybackHub(EngineParts(Styles, ProceduralComposer, SynthRendererFactory, CatalogPresets), FileLibrary(File(dir, "library.json")), SessionStore(File(dir, "session.json")), keeper, SilentSpeakers(), clock)
        fun at() = hub.state.value.now?.positionMs ?: 0
        hub.play(source, title); until("music after an error in the command") { at() > 1000 }
        assertEquals("the computer has to be kept awake after all", listOf(true, true), asked)
        bad.set(true); until("the error") { !bad.get() }; val then = at(); until("the music is still looked after", 5) { at() > then + 2000 }
        hub.close()
    }

    /** The program would say that it plays, and nobody would hear anything until it was started again. */
    @Test fun `an error at the speaker does not end the sound`() {
        val frames = AtomicLong(); val real = SilentSpeakers { _, _, n -> frames.addAndGet(n.toLong()) }; val tries = AtomicInteger()
        val d = desk(speakers = { ms -> if (tries.getAndIncrement() < 2) throw Full() else real.open(ms) }); d.start(false)
        d.graph.player.play(source, title); until("sound", 20) { frames.get() > 2 * 44100 }; d.close()
    }

    /** In a process of its own, because there anything may fail, also what tells the result of a test. */
    @Test fun `music goes on after memory was full for some seconds`() {
        val out = File.createTempFile("full", ".txt"); val java = File(System.getProperty("java.home"), "bin/java").path
        val process = ProcessBuilder(java, "-Xmx400m", "-Djava.awt.headless=true", "-cp", System.getProperty("java.class.path"), FullMemory::class.java.name).redirectErrorStream(true).redirectOutput(out).start()
        try { assertTrue("not done after two minutes: ${out.readText().takeLast(3000)}", process.waitFor(2, TimeUnit.MINUTES)); assertEquals(out.readText().takeLast(3000), 0, process.exitValue()) } finally { process.destroyForcibly() }
    }

    /** The music rests while a sample is played, and must not rest for ever because the sample never ends. */
    @Test fun `a speaker that dies during a sample gives the music back`() {
        for (throws in listOf(false, true)) {
            val heard = AtomicLong(); val opened = AtomicInteger(); val fine = SilentSpeakers { _, _, n -> heard.addAndGet(n.toLong()) }
            // The second one to be opened is that of the sample. It takes nothing any more after half a second, or cannot even be closed.
            val d = desk(speakers = { ms ->
                if (opened.incrementAndGet() != 2) fine.open(ms) else object : Speaker {
                    val real = SilentSpeakers().open(ms); val gone = CountDownLatch(1); var n = 0
                    override val pending get() = real.pending
                    override fun write(pcm: ShortArray, offset: Int, frames: Int): Int { if (n++ < 20) return real.write(pcm, offset, frames); if (!throws) gone.await(); return 0 }
                    override fun close() { gone.countDown(); real.close(); if (throws) throw IllegalStateException("closed already") }
                }
            })
            d.start(false); d.graph.player.play(source, title); until("music") { heard.get() > 44100 }
            d.graph.player.audition("nu-disco-floor"); until("the sample") { opened.get() >= 2 && d.graph.player.state.value.audition != null }
            until("the music is back", 12) { d.graph.player.state.value.audition == null }; val then = heard.get(); until("and heard", 5) { heard.get() > then + 44100 }; d.close()
        }
    }

    @Test fun `an export makes the music, the certificates and nothing else`() {
        val dir = Files.createTempDirectory("export").toFile()
        val d = desk(look(LanguageChoice.HEBREW), dir)
        d.graph.exporter.export(ExportTarget.Piece(PieceRequest(style, 11, 60), "Rosh: a/b"), ExportFormat.MP3, true)
        until("done", 120) { d.graph.exporter.state.value !is ExportState.Running }
        val done = d.graph.exporter.state.value as ExportState.Done
        assertEquals(listOf("Rosh a b.mp3", "Rosh a b - אישור.pdf", "Rosh a b - certificate.pdf"), done.files.map { it.name })
        val music = File(dir, "Music")
        assertEquals(done.files.map { it.name }.sorted(), music.list()!!.sorted())
        assertTrue(File(music, "Rosh a b.mp3").length() > 1_000_000)
        for (f in done.files.drop(1)) Loader.loadPDF(File(java.net.URI(f.uri))).use { assertEquals(1, it.numberOfPages) }
        d.graph.exporter.dismiss()
        d.graph.exporter.certificate(ExportTarget.Piece(PieceRequest(style, 11, 60), "Rosh: a/b"))
        until("done again") { d.graph.exporter.state.value is ExportState.Done }
        // Nothing is ever written over.
        assertTrue(File(music, "Rosh a b - certificate (1).pdf").isFile)
        d.close()
    }
}

/** The real program while memory is really full. It ends with 0 if there is sound again afterwards, and if somebody still looks after it. */
object FullMemory {
    @Volatile private var hog: Array<Any?>? = null
    private fun fill(ms: Long) {
        val keep = arrayOfNulls<Any?>(1_000_000); hog = keep; var n = 0; var size = 1 shl 20; val end = System.nanoTime() + ms * 1_000_000
        while (System.nanoTime() < end) try { if (n < keep.size) keep[n++] = ByteArray(size) else Thread.sleep(1) } catch (_: OutOfMemoryError) { if (size > 64) size /= 2 }
        hog = null
    }

    @JvmStatic fun main(args: Array<String>) {
        val frames = AtomicLong(); val d = desk(speakers = SilentSpeakers { _, _, n -> frames.addAndGet(n.toLong()) }); d.start(false); val player = d.graph.player
        fun at() = player.state.value.now?.positionMs ?: 0
        player.play(SessionSource.Endless(PlayItem.Style("1", "bossa-cafe", 7)), L10n("Test", "בדיקה")); while (at() < 4000) Thread.sleep(50)
        // An error need not come at the same point each time.
        repeat(2) { round ->
            fill(2500); System.gc(); var well = 0; var seconds = 0
            while (well < 3) {
                val f = frames.get(); val p = at(); Thread.sleep(1000); if (frames.get() - f > 22050 && at() != p) well++ else well = 0
                if (++seconds == 30) { println("${player.state.value.status} at ${at()}, ${frames.get()} frames were heard, round $round"); exitProcess(1) }
            }
        }
        exitProcess(0)
    }
}
