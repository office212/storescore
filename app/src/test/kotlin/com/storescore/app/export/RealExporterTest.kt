package com.storescore.app.export

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.core.ExportFormat
import com.storescore.app.core.ExportState
import com.storescore.app.core.ExportTarget
import com.storescore.app.core.ExportedFile
import com.storescore.app.di.StoreScoreApp
import com.storescore.engine.catalog.Presets
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.session.ItemLimit
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.Playlist
import com.storescore.engine.session.SessionSource
import com.storescore.engine.synth.SynthBank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.RandomAccessFile
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class RealExporterTest {
    @get:Rule val tmp = TemporaryFolder()
    init { org.robolectric.shadows.ShadowLog.stream = System.out }
    private val app = ApplicationProvider.getApplicationContext<StoreScoreApp>()
    private var carried = 0
    private var failAt = Long.MAX_VALUE
    private val style = Presets.beginner.first().styles.first().styleId

    private inner class Folder(val free: Long = Long.MAX_VALUE) : OutputFolder {
        override fun freeBytes() = free
        override fun create(name: String, mime: String): NewFile {
            val f = File(tmp.root, name); val r = RandomAccessFile(f, "rw")
            return object : NewFile {
                override val channel get() = if (r.length() > failAt) throw java.io.IOException("write failed: ENOSPC (No space left on device)") else r.channel
                override fun finish(): ExportedFile { r.close(); return ExportedFile(name, f.toURI().toString(), mime) }
                override fun abandon() { r.close(); f.delete() }
            }
        }
    }

    private fun exporter(folder: OutputFolder = Folder()) = RealExporter(app, app.parts, SynthBank, app.library, { carried++ }, folder, { p, out -> out.write("%PDF-${p.pageCount}".toByteArray()) }) { LocalDate.of(2026, 12, 22) }
    private fun RealExporter.await(): ExportState { repeat(1200) { if (state.value !is ExportState.Running) return state.value; Thread.sleep(50) }; error("still running") }
    private fun names() = tmp.root.list()!!.sorted()

    /** Walks from frame to frame, so a single wrong length shows. */
    private fun mp3Seconds(f: File): Double {
        val b = f.readBytes(); var p = 0
        if (b[0] == 'I'.code.toByte()) p = 10 + ((b[6].toInt() shl 21) or (b[7].toInt() shl 14) or (b[8].toInt() shl 7) or b[9].toInt())
        var frames = 0
        while (p + 4 <= b.size) {
            assertEquals("sync at $p", 0xFF, b[p].toInt() and 0xFF); assertEquals(0xFB, b[p + 1].toInt() and 0xFF)
            val rate = intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320)[(b[p + 2].toInt() and 0xF0) shr 4]
            p += 144000 * rate / 44100 + ((b[p + 2].toInt() shr 1) and 1); frames++
        }
        assertEquals(b.size, p)
        return frames * 1152 / 44100.0
    }

    @Test fun `a one minute piece becomes an MP3 and two certificates`() {
        val e = exporter()
        e.export(ExportTarget.Piece(PieceRequest(style, 11, 60), "Rosh: a/b"), ExportFormat.MP3, true)
        val done = e.await() as ExportState.Done
        assertEquals(listOf("Rosh a b.mp3", "Rosh a b - אישור.pdf", "Rosh a b - certificate.pdf"), done.files.map { it.name })
        assertEquals(60.0, mp3Seconds(File(tmp.root, "Rosh a b.mp3")), 0.1)
        for (n in done.files.drop(1)) assertEquals("%PDF-", String(File(tmp.root, n.name).readBytes().copyOf(5)))
        assertEquals(1, carried)
    }

    @Test fun `a playlist brings a cue sheet and a track list that match the audio`() {
        val p = Playlist("p", "Evening", listOf(PlayItem.Style("1", style, 3, ItemLimit.Tracks(1)), PlayItem.LongForm("2", PieceRequest(style, 4, 60), "Finale")))
        val e = exporter()
        e.export(ExportTarget.Session(SessionSource.OfPlaylist(p), "Evening", LocalDate.of(2026, 12, 22)), ExportFormat.WAV, false)
        assertTrue(e.await().toString(), e.state.value is ExportState.Done)
        assertEquals(listOf("Evening.cue", "Evening.txt", "Evening.wav"), names())
        val cue = File(tmp.root, "Evening.cue").readText()
        assertTrue(cue, "FILE \"Evening.wav\" WAVE" in cue && "TRACK 02 AUDIO" in cue && "Finale" in cue)
    }

    @Test fun `cancelling leaves nothing behind`() {
        val e = exporter()
        e.export(ExportTarget.Piece(PieceRequest(style, 11, 3600), "Long"), ExportFormat.WAV, true)
        while ((e.state.value as ExportState.Running).progress < 0.01f) Thread.sleep(10)
        e.cancel()
        assertEquals(ExportState.Idle, e.await()); assertEquals(emptyList<String>(), names())
    }

    @Test fun `a full phone is recognised before and during the work`() {
        val target = ExportTarget.Piece(PieceRequest(style, 11, 60), "x")
        val small = exporter(Folder(free = 1000)); small.export(target, ExportFormat.MP3, false)
        assertEquals(ExportState.Failed(target, noSpace = true), small.await())
        failAt = 0 // the certificate no longer fits
        val e = exporter(object : OutputFolder by Folder() {
            override fun create(name: String, mime: String): NewFile = if (mime == "application/pdf") throw java.io.IOException("open failed: ENOSPC (No space left on device)") else Folder().create(name, mime).let { n -> failAt = Long.MAX_VALUE; n }
        })
        e.export(target, ExportFormat.MP3, true)
        assertEquals(ExportState.Failed(target, noSpace = true), e.await()); assertEquals(emptyList<String>(), names())
    }

    @Test fun `file names`() {
        assertEquals("a b c", OutputFolder.fileName(" a/b\u200F:c. ")); assertEquals("StoreScore", OutputFolder.fileName("///")); assertEquals("מוזיקה לערב", OutputFolder.fileName("מוזיקה לערב"))
    }

    @Test fun `on old phones the file appears under its name only when it is whole`() {
        val folder = AppFolder(app)
        val f = folder.create("a.mp3", "audio/mpeg")
        val dir = File(app.getExternalFilesDir(null), "Music")
        ChannelSink(f.channel).apply { write(ByteArray(100_000), 0, 100_000); patch(5, byteArrayOf(1)); flush() }
        assertTrue(!File(dir, "a.mp3").exists())
        assertTrue(f.finish().uri.startsWith("content://com.storescore.app.files/")); assertEquals(100_000L, File(dir, "a.mp3").length()); assertEquals(1, File(dir, "a.mp3").readBytes()[5].toInt())
        assertEquals("a (1).mp3", folder.create("a.mp3", "audio/mpeg").finish().name)
    }
}
