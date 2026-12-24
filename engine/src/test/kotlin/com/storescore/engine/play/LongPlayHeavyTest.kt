package com.storescore.engine.play

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.export.AudioEncoder
import com.storescore.engine.model.Rng
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.Playlist
import com.storescore.engine.session.PresetSource
import com.storescore.engine.session.SessionSource
import com.storescore.engine.session.WeightedStyle
import com.storescore.engine.synth.SynthRendererFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

/** Nobody touches a shop's music from morning to evening, and a phone gives an app some 200 MB. So what has been heard must be let go. */
class LongPlayHeavyTest {
    private val parts = EngineParts(Styles, ProceduralComposer, SynthRendererFactory, object : PresetSource {
        override fun styles(presetId: String) = emptyList<WeightedStyle>()
        override val fallbackStyleId = "bossa-cafe"
    })

    /** In MB, after everything that nobody holds has gone. */
    private fun held(): Double { repeat(3) { System.gc() }; return java.lang.Runtime.getRuntime().run { totalMemory() - freeMemory() } / 1e6 }

    private fun assertSteady(what: String, held: List<Double>) {
        println("MEMORY $what, MB: " + held.joinToString(" ") { "%.0f".format(it) })
        assertTrue("$what $held", held.takeLast(3).average() - held.subList(3, 6).average() < 12)
    }

    @Test fun `an hour of music holds no more than its beginning`() {
        var now = Instant.parse("2026-05-04T09:00:00Z"); var steady = 1_000_000L
        val engine = SessionEngine(parts, { now }, { steady }, { ZoneOffset.UTC }, threaded = false, onProblem = { throw it })
        engine.play(SessionSource.Endless(PlayItem.Style("e", "bossa-cafe", 7)), null)
        val pcm = ShortArray(2 * SAMPLE_RATE / 10); val held = ArrayList<Double>(); var title: Any? = null
        while (held.size < 14) {
            while (engine.buffer!!.pump()) Unit
            repeat(10) { engine.read(pcm, 0, SAMPLE_RATE / 10); now = now.plusMillis(100); steady += 100 }; engine.tick()
            val heard = engine.state().now?.title; if (heard != title) { title = heard; held += held() }
        }
        assertSteady("at the beginning of each piece", held)
    }

    /** Every place that somebody chooses is a renderer of its own, with its orchestra. */
    @Test fun `nor do a hundred places chosen one after the other`() {
        var now = Instant.parse("2026-05-04T09:00:00Z"); var steady = 1_000_000L; val fate = Rng(5)
        val engine = SessionEngine(parts, { now }, { steady }, { ZoneOffset.UTC }, threaded = false, onProblem = { throw it })
        engine.play(SessionSource.Endless(PlayItem.Style("e", "bossa-cafe", 7)), null)
        val pcm = ShortArray(2 * SAMPLE_RATE / 10); val held = ArrayList<Double>(); var silent = 0
        fun play(tenths: Int) = repeat(tenths) {
            // As much as a phone makes meanwhile that is ten times faster than the music, so that not every place is made for a minute and a half.
            var n = SAMPLE_RATE; while (n > 0 && engine.buffer!!.pump()) n -= 2048
            silent += SAMPLE_RATE / 10 - engine.read(pcm, 0, SAMPLE_RATE / 10); now = now.plusMillis(100); steady += 100; if (it % 2 == 0) engine.tick()
        }
        play(60); silent = 0
        repeat(100) { i ->
            val t = engine.state().now!!; engine.seek(t.request, (fate.nextFloat() * t.durationMs).toLong()); play(6 + fate.nextInt(20))
            if (i % 10 == 9) held += held()
        }
        assertSteady("after every ten places", held); assertEquals("silent frames", 0, silent)
    }

    @Test fun `nor does a file of an hour while it is made`() {
        val nowhere = object : AudioEncoder { override fun write(buf: FloatArray, offset: Int, frames: Int) = Unit; override fun finish() = Unit }
        val file = OfflineRender(parts).playlist(Playlist("p", "x", listOf(PlayItem.Style("e", "bossa-cafe", 7))), -1.5, 3600)
        assertSteady("after every five minutes of a file", List(12) { file.writeTo(nowhere, 300L * SAMPLE_RATE) { true }; held() })
        assertTrue(file.tracks().tracks.size > 9)
    }
}
