package com.storescore.app

import com.storescore.app.core.ExportFormat
import com.storescore.app.core.ExportState
import com.storescore.app.core.ExportTarget
import com.storescore.app.core.LanguageChoice
import com.storescore.app.core.PlayerStatus
import com.storescore.app.di.DesktopGraph
import com.storescore.app.playback.SilentSpeakers
import com.storescore.engine.catalog.Presets
import com.storescore.engine.model.L10n
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.SessionSource
import org.apache.pdfbox.Loader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/** The whole program without its window. */
class ProgramTest {
    private val style = Presets.beginner.first().styles.first().styleId
    private fun until(what: String, sec: Int = 60, ok: () -> Boolean) { val end = System.nanoTime() + sec * 1_000_000_000L; while (!ok()) { assertTrue(what, System.nanoTime() < end); Thread.sleep(10) } }
    private fun DesktopGraph.status() = graph.player.state.value.status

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
