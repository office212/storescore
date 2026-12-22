package com.storescore.engine.export

import com.storescore.engine.master.Signals
import com.storescore.engine.master.asSource
import com.storescore.engine.master.toArray
import com.storescore.engine.model.AudioSource
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import javax.sound.sampled.AudioSystem
import kotlin.math.abs

class PieceExporterTest {
    private val dir: File = Files.createTempDirectory("storescore").toFile()
    @After fun clean() { dir.deleteRecursively() }

    private val audio = Signals.tone(440.0, -6.0, 3.3).toArray()
    private val frames = audio.size / 2L

    private fun checkWav(bytes: ByteArray) {
        AudioSystem.getAudioInputStream(ByteArrayInputStream(bytes)).use { s ->
            assertEquals(frames, s.frameLength); assertEquals(44100f, s.format.sampleRate); assertEquals(2, s.format.channels); assertEquals(16, s.format.sampleSizeInBits)
            val pcm = s.readBytes()
            assertEquals(frames * 4, pcm.size.toLong())
            for (i in audio.indices) {
                val v = (pcm[2 * i].toInt() and 255) or (pcm[2 * i + 1].toInt() shl 8)
                assertTrue(abs(v - audio[i] * 32767) < 1.6)
            }
        }
    }

    @Test fun `wav to file and to stream`() {
        val f = File(dir, "a.wav")
        val steps = ArrayList<Float>()
        val r = PieceExporter(ExportFormat.WAV).export(audio.asSource(), frames, f, { steps += it }) as ExportResult.Done
        assertEquals(frames, r.frames); assertEquals(44 + frames * 4, r.bytes)
        checkWav(f.readBytes())
        assertEquals(listOf(0f, 1f), listOf(steps.first(), steps.last())); assertEquals(steps.sorted(), steps); assertTrue(steps.size >= 4)
        val out = ByteArrayOutputStream()
        WavWriter(StreamSink(out), frames).apply { write(audio, 0, audio.size / 2); finish() }
        checkWav(out.toByteArray())
        assertThrows(IllegalArgumentException::class.java) { WavWriter(StreamSink(out)) }
    }

    @Test fun `mp3 to file`() {
        val f = File(dir, "sub/a.mp3")
        PieceExporter(ExportFormat.MP3, 256, Id3Tag("ניסיון")).export(audio.asSource(), frames, f)
        assertEquals(audio.size, TestMp3Decoder(f.readBytes()).decodeTrimmed().size)
        assertEquals(listOf("a.mp3"), f.parentFile.list()!!.toList())
    }

    @Test fun `only part of a longer source is taken`() {
        val f = File(dir, "p.wav")
        PieceExporter(ExportFormat.WAV).export(audio.asSource(), 1000, f)
        assertEquals(4044L, f.length())
    }

    @Test fun `cancel and failure leave nothing and keep the previous file`() {
        val f = File(dir, "a.mp3").apply { writeText("previous") }
        var asked = 0
        assertEquals(ExportResult.Cancelled, PieceExporter(ExportFormat.MP3).export(audio.asSource(), frames, f, isCancelled = { ++asked > 2 }))
        val broken = object : AudioSource { var n = 0; override fun render(out: FloatArray, offset: Int, frames: Int): Int { if (++n > 5) throw IllegalStateException("broken"); return frames } }
        assertThrows(IllegalStateException::class.java) { PieceExporter(ExportFormat.WAV).export(broken, frames, f) }
        assertThrows(IOException::class.java) { PieceExporter(ExportFormat.WAV).export(audio.asSource(), frames + 1, f) }
        assertEquals("previous", f.readText())
        assertEquals(1, dir.list()!!.size)
        assertFalse(File(dir, "a.mp3.part").exists())
    }
}
