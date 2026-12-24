package com.storescore.engine.recipe

import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.*
import com.storescore.engine.play.*
import com.storescore.engine.session.*
import com.storescore.engine.synth.SynthRendererFactory
import org.junit.Assert.*
import org.junit.Test
import java.time.Duration
import java.time.Instant
import kotlin.math.abs

/** Tapping, swiping, changing and leaving running: what a listener does with proposals. */
class RecipePlaybackTest {
    private val nine = at("2026-05-04T09:00")
    private val takht = MusicRecipe("cairo-cafe", listOf(Core.OUD, Core.QANUN, Core.KIT_DARBUKA))
    private fun stream(from: Int, recipe: MusicRecipe = takht, sec: Int = 60) = SessionSource.Endless(PlayItem.Recipe("s", recipe, 7, from = from, trackSec = sec))
    private fun request(index: Int, recipe: MusicRecipe = takht, sec: Int = 60) = ProposalFeed.request(recipe, 7, index.toLong(), sec)
    private fun Sim.now() = engine.state().now!!.request

    @Test fun `the stream plays on in the order in which it is shown`() {
        val s = Sim(nine); s.engine.play(stream(3), null); s.sec(5)
        val heard = ArrayList<PieceRequest>()
        repeat(80) { s.sec(4); if (heard.lastOrNull() != s.now()) heard += s.now() }
        assertEquals((3 until 3 + heard.size).map { request(it) }, heard)
        assertTrue(heard.size >= 5); assertEquals(0L, s.silent / SAMPLE_RATE); assertEquals(0, s.problems.size)
        assertEquals(request(3 + heard.size), s.engine.state().next!!.request)
    }

    @Test fun `next goes to the next proposal, and an interrupted stream goes on where it was`() {
        val s = Sim(nine); s.engine.play(stream(0), null); s.sec(20); s.engine.next(); s.sec(6)
        assertEquals(request(1), s.now())
        val snap = SessionCodec.decode(SessionSnapshot.serializer(), SessionCodec.encode(SessionSnapshot.serializer(), s.engine.snapshot()!!))!!
        assertEquals(s.engine.snapshot(), snap)
        val b = Sim(s.now.plusSeconds(3)); b.engine.restore(snap, RestartReason.SYSTEM_KILL, null); b.sec(1)
        assertEquals(request(1), b.now()); assertTrue(b.engine.state().now!!.positionMs > 3000)
        b.sec(70); assertEquals(request(2), b.now())
    }

    @Test fun `a proposal that is ready answers a swipe while another plays, without a gap`() {
        val s = Sim(nine); s.engine.play(stream(0), null); s.sec(10)
        val r = s.fake.parts.readiness
        r.propose((1..5).map { request(it) }) { true }
        assertEquals((1..Readiness.MOST_PROPOSALS).map { request(it) }, r.proposed())
        val made = s.fake.composed.count { it == request(1) }; val rendered = s.fake.rendered.size
        s.engine.setSleepTimer(Duration.ofMinutes(30))
        s.engine.play(stream(1), null); s.sec(3)
        assertEquals(request(1), s.now()); assertEquals(0L, s.silent)
        assertEquals("composed in advance", made, s.fake.composed.count { it == request(1) })
        assertTrue("rendered in advance", s.fake.rendered.drop(rendered).none { it.first == request(1) && it.third == 0L })
        assertFalse("used up", request(1) in r.proposed())
        assertNotNull("trying proposals does not end the sleep timer", s.engine.state().sleepEndsAt)
        s.engine.play(SessionSource.Endless(PlayItem.Style("t", STYLES[0], 1)), null); assertNull(s.engine.state().sleepEndsAt)
    }

    @Test fun `once the sleep timer has run out the next proposal is heard again`() {
        val s = Sim(nine); s.engine.play(stream(0), null); s.engine.setSleepTimer(Duration.ofMinutes(1)); s.sec(65); assertEquals(EngineStatus.IDLE, s.engine.state().status)
        s.engine.play(stream(1), null); s.sec(3); assertEquals(EngineStatus.PLAYING, s.engine.state().status); assertEquals(1f, s.engine.gains.at(s.steady), 0f)
    }

    @Test fun `browsing far keeps only what is in view, and stops when nobody needs it any more`() {
        val r = FakeEngine().parts.readiness
        for (i in 0..40 step 2) r.propose((i..i + 2).map { request(it) }) { true }
        assertEquals(setOf(request(40), request(41), request(42)), r.proposed().toSet())
        var asked = 0
        r.propose(listOf(request(90), request(91))) { ++asked < 5 }
        assertEquals(emptyList<PieceRequest>(), r.proposed())
        r.clear(); r.propose(listOf(request(1))) { true }; r.clear(); assertEquals(1, r.proposed().size)
        r.clearProposals(); assertEquals(0, r.proposed().size)
    }

    @Test fun `another recipe starts with its own music although the seeds are the same`() {
        val other = takht.copy(instruments = listOf(Core.NEY, Core.QANUN))
        assertEquals(request(0).seed, request(0, other).seed)
        val s = Sim(nine); s.engine.play(stream(0), null); s.sec(10); s.engine.play(stream(0, other), null); s.sec(4)
        assertEquals(request(0, other), s.now()); assertEquals(0L, s.silent)
        assertTrue("from its start", s.engine.state().now!!.positionMs < 5000)
    }

    @Test fun `a single proposal ends, and four hours are laid out`() {
        val s = Sim(nine); val one = PlayItem.LongForm("l", request(2))
        s.engine.play(SessionSource.OfPlaylist(Playlist("p", "One", listOf(one))), null); s.sec(5); assertEquals(request(2), s.now())
        s.sec(70); assertEquals(EngineStatus.IDLE, s.engine.state().status)
        val long = PlayItem.Recipe("r", takht, 7, trackSec = MAX_PIECE_SEC)
        val plan = TrackPlanner(FakePresets).plan(SessionSource.Endless(long), nine, JLM)
        assertEquals(MAX_PIECE_SEC, plan.trackAt(0)!!.request.durationSec)
        assertEquals(1L, plan.trackAt(MAX_PIECE_SEC.toLong() * SAMPLE_RATE)!!.index)
    }

    @Test fun `a recipe fills playlists and programs like any other music, new every day`() {
        val item = PlayItem.Recipe("r", takht, 7, ItemLimit.Minutes(30), title = "Our oud")
        val endless = item.copy(id = "e", limit = ItemLimit.Endless)
        val program = DayProgram("d", "Day", listOf(Block("a", t("09:00"), BlockContent.OfItem(endless)), Block("b", t("12:00"), BlockContent.OfPlaylist(Playlist("p", "P", listOf(item, PlayItem.Preset("q", "x", 1)))))), t("18:00"))
        assertEquals(emptyList<Problem>(), Validation.check(program))
        val planner = TrackPlanner(FakePresets)
        fun day(d: String) = planner.plan(SessionSource.Day(program), at("${d}T09:00"), JLM).let { p -> generateSequence(p.trackAt(0)) { p.next(it) }.takeWhile { it.startFrame < 9L * 3600 * SAMPLE_RATE }.toList() }
        val monday = day("2026-05-04"); val tuesday = day("2026-05-05")
        val made = monday.filter { it.request.recipe != null }
        assertTrue(made.size > 40); assertTrue(made.all { it.request.recipe == takht }); assertEquals(made.size, made.map { it.request.seed }.toSet().size)
        assertEquals(monday.map { it.request }, day("2026-05-04").map { it.request })
        assertTrue("another day, other music", tuesday.map { it.request.seed }.intersect(made.map { it.request.seed }.toSet()).isEmpty())
        val source: SessionSource = SessionSource.Day(program)
        assertEquals(source, SessionCodec.decode(SessionSource.serializer(), SessionCodec.encode(SessionSource.serializer(), source)))
    }

    @Test fun `the certificate names the instruments and the recipe, and its number covers them`() {
        val parts = EngineParts(Styles, ProceduralComposer, SynthRendererFactory, FakePresets)
        val names = object : MusicNames {
            override fun style(styleId: String) = parts.style(styleId).name
            override fun instruments(request: PieceRequest) = parts.recipes.players(request).map { parts.bank.info(it).name }
        }
        val c = Certificates(names, "1").forPiece(request(0), "T", null, java.time.LocalDate.of(2026, 12, 22))
        assertEquals(setOf("Oud", "Qanun", "Darbuka"), c.manifest.items.single().instruments.map { it.en }.toSet())
        val back = CertificateManifest.parse(c.manifest.toJson())!!
        assertEquals(takht, back.items.single().recipe); assertTrue(back.numberMatches())
        assertFalse(back.copy(items = back.items.map { it.copy(recipe = takht.copy(bpm = 99)) }).numberMatches())
    }

    /** With the real composer and synthesizer on this computer; prints the times. A phone is measured by the app's own StartupTest. */
    @Test fun `real proposals answer at once`() {
        val parts = EngineParts(Styles, ProceduralComposer, SynthRendererFactory, FakePresets)
        val recipes = listOf(takht, MusicRecipe("bossa-cafe", listOf(Core.GRAND_PIANO, Core.STRING_ENSEMBLE)))
        val feed = parts.recipes.feed(recipes[0], 1); feed.at(0)
        val t0 = System.nanoTime(); for (i in 1..100) feed.at(i)
        val look = (System.nanoTime() - t0) / 1e8
        val cold = ArrayList<Long>(); val swipes = ArrayList<Long>(); var gaps = 0
        for (r in recipes) {
            val e = SessionEngine(parts, Instant::now, { System.nanoTime() / 1_000_000 }, { JLM }); val out = ShortArray(2 * 2205)
            val a = System.nanoTime(); e.play(stream(0, r, 210), null)
            while (e.read(out, 0, 2205) == 0) Thread.sleep(1)
            cold += (System.nanoTime() - a) / 1_000_000
            for (k in 1..4) {
                if (k % 2 == 1) parts.readiness.propose(listOf(request(k, r, 210))) { true }
                val b = System.nanoTime(); e.play(stream(k, r, 210), null)
                // Read at the speed of a loudspeaker.
                var next = System.nanoTime()
                while (e.state().now?.request?.sameMusic(request(k, r, 210)) != true) {
                    if (e.read(out, 0, 2205) < 2205) gaps++
                    next += 50_000_000; val wait = next - System.nanoTime(); if (wait > 0) Thread.sleep(wait / 1_000_000)
                    assertTrue(System.nanoTime() - b < 10_000_000_000)
                }
                swipes += (System.nanoTime() - b) / 1_000_000
            }
            e.close()
        }
        println("look at one proposal %.2f ms, first tap to audio $cold ms, swipe to the new music leading $swipes ms (every other one ready), gaps $gaps".format(look))
        assertEquals(0, gaps); assertTrue("$cold", cold.max() < 2000)
    }
}
