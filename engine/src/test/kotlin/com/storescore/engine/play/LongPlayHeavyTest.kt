package com.storescore.engine.play

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.PresetSource
import com.storescore.engine.session.SessionSource
import com.storescore.engine.session.WeightedStyle
import com.storescore.engine.synth.SynthRendererFactory
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

/** Nobody touches a shop's music from morning to evening, and a phone gives an app some 200 MB. So what has been heard must be let go. */
class LongPlayHeavyTest {
    @Test fun `an hour of music holds no more than its beginning`() {
        val parts = EngineParts(Styles, ProceduralComposer, SynthRendererFactory, object : PresetSource { override fun styles(presetId: String) = emptyList<WeightedStyle>(); override val fallbackStyleId = "bossa-cafe" })
        var now = Instant.parse("2026-05-04T09:00:00Z"); var steady = 1_000_000L
        val engine = SessionEngine(parts, { now }, { steady }, { ZoneOffset.UTC }, threaded = false, onProblem = { throw it })
        val used = { repeat(3) { System.gc() }; java.lang.Runtime.getRuntime().run { totalMemory() - freeMemory() } / 1e6 }
        engine.play(SessionSource.Endless(PlayItem.Style("e", "bossa-cafe", 7)), null)
        val pcm = ShortArray(2 * SAMPLE_RATE / 10); val held = ArrayList<Double>(); var title: Any? = null
        while (held.size < 14) {
            while (engine.buffer!!.pump()) Unit
            repeat(10) { engine.read(pcm, 0, SAMPLE_RATE / 10); now = now.plusMillis(100); steady += 100 }; engine.tick()
            val heard = engine.state().now?.title; if (heard != title) { title = heard; held += used() }
        }
        println("MEMORY at the beginning of each piece, MB: " + held.joinToString(" ") { "%.0f".format(it) })
        assertTrue("$held", held.takeLast(3).average() - held.subList(3, 6).average() < 12)
    }
}
