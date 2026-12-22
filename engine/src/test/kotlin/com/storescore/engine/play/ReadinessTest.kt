package com.storescore.engine.play

import com.storescore.engine.catalog.BusinessType
import com.storescore.engine.catalog.Presets
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.*
import com.storescore.engine.session.*
import com.storescore.engine.synth.SynthBank
import com.storescore.engine.synth.SynthRendererFactory
import org.junit.Assert.*
import org.junit.Test
import java.time.Duration
import java.time.Instant

class ReadinessTest {
    private val nine = at("2026-05-04T09:00")
    private fun preset(seed: Long, id: String = "x") = SessionSource.Endless(PlayItem.Preset("tap$seed", id, seed))
    private fun Sim.hear(seconds: Int): List<Short> { val out = ArrayList<Short>(); listen = { p, n -> for (i in 0 until 2 * n) out += p[i] }; sec(seconds); return out }

    @Test fun `a tap plays what is ready, and it sounds exactly as if it had not been prepared`() {
        val plain = Sim(nine); plain.engine.play(preset(1), null)
        val s = Sim(nine); s.fake.parts.readiness.prepare(preset(1), nine, JLM)
        val composed = s.fake.composed.size; val rendered = s.fake.rendered.size
        s.now = nine.plusSeconds(4000); s.engine.play(preset(99), L10n("a", "a"))
        assertEquals("the ready seed was taken over", 1L, (s.engine.state().source as SessionSource.Endless).item.seed)
        assertEquals(plain.hear(8), s.hear(8))
        assertEquals("the opening was not made twice", composed, s.fake.composed.indexOfFirst { it.seed != s.fake.composed[0].seed }.let { if (it < 0) s.fake.composed.size else it })
        assertTrue(s.fake.rendered.drop(rendered).none { it.first == s.fake.rendered[0].first && it.third == 0L })
        assertEquals("used up", 0, s.fake.parts.readiness.size)
        s.engine.stop(); s.engine.play(preset(5), null); assertEquals(5L, (s.engine.state().source as SessionSource.Endless).item.seed)
    }

    @Test fun `another preset or another mixer is not confused with it`() {
        val s = Sim(nine); s.fake.parts.readiness.prepare(preset(1), nine, JLM)
        s.engine.play(preset(2, "y"), null); assertEquals(2L, (s.engine.state().source as SessionSource.Endless).item.seed)
        s.engine.stop()
        s.engine.play(SessionSource.Endless(PlayItem.Preset("t", "x", 3, mixer = MixerState().with(Role.BASS, PartMix(mute = true)))), null)
        assertEquals(3L, (s.engine.state().source as SessionSource.Endless).item.seed)
    }

    @Test fun `browsing keeps only the last thing looked at, next to what was prepared`() {
        val s = Sim(nine); val r = s.fake.parts.readiness
        r.prepare(preset(1), nine, JLM)
        for (i in 0..3) r.hint(SessionSource.Endless(PlayItem.Style("t", STYLES[i % 2], 50L + i)), nine, JLM)
        assertEquals(2, r.size)
        assertTrue(r.has(preset(9), nine)); assertTrue(r.has(SessionSource.Endless(PlayItem.Style("u", STYLES[1], 9)), nine))
        r.hint(preset(7), nine, JLM); assertEquals("already there", 2, r.size)
    }

    private val day = SessionSource.Day(DayProgram("d", "Day", listOf(
        Block("a", t("09:00"), BlockContent.OfItem(PlayItem.Preset("p", "x", 1)), name = "Morning"), Block("b", t("09:20"), BlockContent.OfItem(PlayItem.Preset("q", "x", 2)), name = "Noon"),
    ), t("18:00")))

    @Test fun `a program that was made ready some minutes ago still meets the clock`() {
        val s = Sim(nine.plusSeconds(60)); s.fake.parts.readiness.prepare(day, s.now, JLM)
        val opening = s.fake.composed.single()
        s.now = s.now.plusSeconds(400); s.engine.play(day, null); s.sec(1)
        assertEquals(opening, s.engine.state().now!!.let { n -> s.fake.composed[0].takeIf { it.seed == n.request.seed } })
        s.run(Duration.between(s.now, at("2026-05-04T09:19:50"))); assertEquals("Morning", s.engine.state().now!!.blockName)
        s.sec(15); assertEquals("Noon", s.engine.state().now!!.blockName); assertEquals(0, s.problems.size)
    }

    @Test fun `a program that was made ready too long ago or in another block is planned anew`() {
        for (wait in listOf(700L, 300L)) {
            val s = Sim(nine.plusSeconds(960)); s.fake.parts.readiness.prepare(day, s.now, JLM); val old = s.fake.composed.single().seed
            s.now = s.now.plusSeconds(wait); s.engine.play(day, null); s.sec(1)
            assertEquals("Noon", s.engine.state().now!!.blockName); assertNotEquals(old, s.engine.state().now!!.request.seed)
        }
    }

    @Test fun `the last session is ready at the second where it stopped`() {
        val a = Sim(nine); a.engine.play(preset(1), null); a.sec(40); a.engine.stop(); val snap = a.engine.snapshot()!!
        val b = Sim(nine.plusSeconds(90_000)); b.engine.restore(snap, RestartReason.USER_OPENED_APP, null)
        b.engine.prepareResume(snap, b.now); assertEquals(1, b.fake.parts.readiness.size)
        b.engine.resume(); assertEquals(EngineStatus.PREPARING, b.engine.state().status); b.sec(1)
        assertEquals(0, b.fake.parts.readiness.size); assertEquals(41.0, b.engine.state().now!!.positionMs / 1000.0, 0.2)
    }

    /** Prints what it costs with the real composer and synthesizer; the promise itself is measured on Android by StartupTest. */
    @Test fun `real openings start at once`() {
        val source = object : PresetSource {
            override fun styles(presetId: String) = Presets.get(presetId).styles.map { WeightedStyle(it.styleId, it.weight.toFloat()) }
            override val fallbackStyleId = STYLES[0]
        }
        val parts = EngineParts(Styles, ProceduralComposer, SynthRendererFactory, source)
        fun tap(id: String): Long {
            val e = SessionEngine(parts, Instant::now, { System.nanoTime() / 1_000_000 }, { JLM }); val out = ShortArray(4410)
            val t0 = System.nanoTime(); e.play(SessionSource.Endless(PlayItem.Preset("t", id, 77)), null)
            while (e.read(out, 0, 2205) == 0) Thread.sleep(1)
            return ((System.nanoTime() - t0) / 1_000_000).also { e.close() }
        }
        SynthBank.all
        val used = { System.gc(); java.lang.Runtime.getRuntime().run { totalMemory() - freeMemory() } / 1_000_000.0 }
        val before = used(); val t0 = System.nanoTime(); val each = ArrayList<Long>()
        for (b in BusinessType.entries) { val t = System.nanoTime(); parts.readiness.prepare(preset(5, Presets.firstFor(b).id), Instant.now(), JLM, 1.5); each += (System.nanoTime() - t) / 1_000_000 }
        val total = (System.nanoTime() - t0) / 1_000_000
        val mb = (used() - before) / parts.readiness.size
        val ready = BusinessType.entries.map { Presets.firstFor(it).id }.distinct().map(::tap)
        val warm = Presets.beginner.map { tap(it.id) }
        println("prepared ${each.size} openings in $total ms (each $each), %.1f MB each; tap to audio ready $ready, warm but not ready $warm".format(mb))
        assertTrue("$ready", ready.sorted()[ready.size / 2] < 150)
    }
}
