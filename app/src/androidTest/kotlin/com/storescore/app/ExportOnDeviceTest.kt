package com.storescore.app

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.Device.app
import com.storescore.app.Device.note
import com.storescore.app.Device.waitFor
import com.storescore.app.core.ExportFormat
import com.storescore.app.core.ExportState
import com.storescore.app.core.ExportTarget
import com.storescore.engine.catalog.Presets
import com.storescore.engine.model.PieceRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Real files in the shared folders, read back by Android's own MP3 decoder and PDF renderer. */
@RunWith(AndroidJUnit4::class)
class ExportOnDeviceTest {
    @Before fun fresh() = Device.fresh()

    @Test fun aMinuteOfMusicBecomesAnMp3AndTwoCertificates() {
        val e = app.graph.exporter
        val t = System.nanoTime()
        e.export(ExportTarget.Piece(PieceRequest(Presets.beginner[0].styles[0].styleId, 21, 60), "Test אבג"), ExportFormat.MP3, true)
        waitFor("protection in the background", 20) { Device.shell("dumpsys activity services ${app.packageName}/.export.ExportService").contains("isForeground=true") }
        waitFor("file", 180) { e.state.value !is ExportState.Running }
        val done = e.state.value as ExportState.Done
        note("one minute exported in ${(System.nanoTime() - t) / 1_000_000} ms: ${done.files.map { it.name }}")
        assertEquals(listOf("audio/mpeg", "application/pdf", "application/pdf"), done.files.map { it.mime })
        assertEquals(60.0, decodedSeconds(Uri.parse(done.files[0].uri)), 0.15)
        for ((i, f) in done.files.drop(1).withIndex()) app.contentResolver.openFileDescriptor(Uri.parse(f.uri), "r")!!.use { fd ->
            PdfRenderer(fd).use { pdf ->
                assertEquals(1, pdf.pageCount)
                pdf.openPage(0).use { page ->
                    val b = Bitmap.createBitmap(2 * page.width, 2 * page.height, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
                    page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    Device.file("certificate_$i.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    assertTrue("the page is not empty", (0 until b.height step 7).any { y -> b.getPixel(b.width / 2, y) != Color.WHITE })
                }
            }
        }
        done.files.forEach { app.contentResolver.delete(Uri.parse(it.uri), null, null) }
        e.dismiss()
    }

    private fun decodedSeconds(uri: Uri): Double {
        val x = MediaExtractor().apply { setDataSource(app, uri, null); selectTrack(0) }
        val format = x.getTrackFormat(0)
        assertEquals("audio/mpeg", format.getString(MediaFormat.KEY_MIME)); assertEquals(44100, format.getInteger(MediaFormat.KEY_SAMPLE_RATE))
        val c = MediaCodec.createDecoderByType("audio/mpeg").apply { configure(format, null, null, 0); start() }
        val info = MediaCodec.BufferInfo(); var bytes = 0L; var fed = false; var peak = 0
        while (true) {
            if (!fed) c.dequeueInputBuffer(10_000).takeIf { it >= 0 }?.let { i ->
                val n = x.readSampleData(c.getInputBuffer(i)!!, 0)
                if (n < 0) { fed = true; c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM) } else { c.queueInputBuffer(i, 0, n, x.sampleTime, 0); x.advance() }
            }
            val o = c.dequeueOutputBuffer(info, 10_000)
            if (o >= 0) {
                val s = c.getOutputBuffer(o)!!.order(java.nio.ByteOrder.nativeOrder()).asShortBuffer()
                while (s.hasRemaining()) peak = maxOf(peak, s.get().toInt())
                bytes += info.size; c.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
        }
        c.release(); x.release()
        assertTrue("silent file", peak > 2000)
        return bytes / 4 / 44100.0
    }
}
