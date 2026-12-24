package com.storescore.engine.play

import com.storescore.engine.model.*
import com.storescore.engine.session.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** What happens when music cannot be made: a shop must not stay silent because of a trouble that is over. */
class TryAgainTest {
    private val nine = at("2026-05-04T09:00")
    private val endless = SessionSource.Endless(PlayItem.Style("e", STYLES[1], 7))
    private val day = SessionSource.Day(DayProgram("d", "Day", listOf(Block("b", t("09:00"), BlockContent.OfItem(PlayItem.Preset("p", "x", 100)))), t("18:00")))
    private val EngineState.at get() = now!!.positionMs / 1000.0
    /** Nothing at all can be rendered while [on]. */
    private class Trouble(var on: Boolean = false) { val fake = FakeEngine().also { it.renderFails = { _, _ -> on } } }
    private val Sim.status get() = engine.state().status

    @Test fun `music comes back by itself when the trouble is over`() {
        for (source in listOf(endless, day)) for (minutes in listOf(0, 3, 45)) {
            val x = Trouble(); val s = Sim(nine, x.fake); s.engine.play(source, L10n("A", "א")); s.sec(30)
            val m = MixerState().with(Role.BASS, PartMix(volume = .5f)); s.engine.setMixer(m); s.engine.setSleepTimer(Duration.ofHours(3)); s.sec(2)
            val before = s.engine.state()
            x.on = true; s.sec(30); assertEquals(EngineStatus.ERROR, s.status); assertEquals(before.sleepEndsAt, s.engine.state().sleepEndsAt)
            if (minutes > 0) { s.sec(minutes * 60); assertEquals(EngineStatus.ERROR, s.status) }
            x.on = false; val tried = s.problems.size; s.sec(601)
            val after = s.engine.state()
            assertEquals(EngineStatus.PLAYING, after.status); assertEquals(tried, s.problems.size); assertEquals(m, after.mixer); assertEquals(before.sleepEndsAt, after.sleepEndsAt); assertEquals(before.sourceTitle, after.sourceTitle)
            assertNotEquals("not the piece that failed", before.now!!.request, s.fake.composed.last())
        }
    }

    /** Where memory is full, dealing with an error ends in the next one. If the first were forgotten with that, there would be silence for ever, and the screen would say that music plays. */
    @Test fun `an error while an error is dealt with is not the end of the music`() {
        for (source in listOf(endless, day)) for (begun in listOf(true, false)) for (n in 0..59 step 2) {
            val x = Trouble(); val s = Sim(nine, x.fake); var looks = -1; var errors = 0
            x.fake.renderFails = { _, _ -> x.on.also { if (it && looks < 0) looks = 0 } }
            if (begun) { s.engine.play(source, null); s.sec(5); x.on = true; s.until { looks >= 0 } } else { x.on = true; s.engine.play(source, null) }
            // One look at a clock fails, or ten in a row.
            s.onLook = { if (looks >= 0 && looks++ in n until n + (if (n % 4 == 0) 1 else 10)) { errors++; throw Sim.Full } }
            s.sec(15); val name = "$source $begun $n: $errors errors, ${s.lost} looks lost, ${s.problems.size} problems"; assertTrue(name, errors > 0); x.on = false
            s.until(100) { s.status == EngineStatus.PLAYING }; val heard = s.fed; s.sec(5); assertEquals(name, 5L * SAMPLE_RATE, s.fed - heard)
        }
    }

    /** Whoever presses in vain while memory is full must not have ended the tries with that. */
    @Test fun `an error in the middle of play or next is not the end of the tries`() {
        for (source in listOf(endless, day)) for (press in listOf<(SessionEngine) -> Unit>({ it.resume() }, { it.next() })) for (n in 0..7) {
            val x = Trouble(); val s = Sim(nine, x.fake); s.engine.play(source, null); s.sec(5); x.on = true; s.until { s.status == EngineStatus.ERROR }; s.sec(2)
            var looks = 0; s.onLook = { if (looks++ == n) throw Sim.Full }; runCatching { press(s.engine) }; s.onLook = {}
            s.sec(1); assertEquals("$source $n", EngineStatus.ERROR, s.status); x.on = false; s.until(700) { s.status == EngineStatus.PLAYING }
        }
    }

    @Test fun `it is tried soon, and then less and less often`() {
        val x = Trouble(true); val s = Sim(nine, x.fake); s.engine.play(endless, null); s.sec(3); assertEquals(EngineStatus.ERROR, s.status)
        val times = ArrayList<Long>(); var last = s.problems.size
        repeat(3600) { s.sec(1); if (s.problems.size > last) { if (times.isEmpty() || it - times.last() > 3) times += it.toLong(); last = s.problems.size } }
        assertEquals("$times", listOf(5L, 20, 80, 260, 860, 1460, 2060, 2660, 3260), times.map { it }.let { t -> t.zip(listOf(5L, 20, 80, 260, 860, 1460, 2060, 2660, 3260)).map { (a, b) -> if (kotlin.math.abs(a - b) <= 12) b else a } })
        assertTrue("${s.problems.size} problems in an hour", s.problems.size <= 50)
    }

    /** The pages offer to end the tries, and a button that comes and goes with every try cannot be pressed. */
    @Test fun `it says that it is stuck until there is music, however long a try takes`() {
        for (source in listOf(endless, day)) for (slow in listOf(false, true)) {
            // On a weak phone the trouble shows only after some seconds of work, and before the first note is heard.
            val f = FakeEngine(); var on = true; f.renderFails = { p, at -> on && (!slow || at >= 10_000) }; val s = Sim(nine, f); if (slow) { s.honest = true; s.speed = .05 }
            s.engine.play(source, null); val before = HashSet<EngineStatus>(); while (s.status != EngineStatus.ERROR) { before += s.status; s.run(Duration.ofMillis(100), 5) }
            assertEquals("nothing is heard yet", setOf(EngineStatus.PREPARING), before)
            val tried = s.problems.size; var under = 0
            repeat(1200) { s.run(Duration.ofMillis(100), 5); assertEquals(EngineStatus.ERROR, s.status); assertNull(s.engine.state().now); if (s.engine.isSounding) under++ }
            assertTrue("${s.problems.size - tried} problems, $under", s.problems.size > tried + 3 && (!slow || under > 200))
            if (slow) {
                // Whoever presses play sees that something is being done, and whoever presses pause has silence.
                s.until { s.engine.isSounding }; s.engine.resume(); assertEquals(EngineStatus.PREPARING, s.status); s.until { s.status == EngineStatus.ERROR && s.engine.isSounding }
                s.engine.pause(); assertEquals(EngineStatus.IDLE, s.status); assertTrue(s.engine.state().offerContinue); s.engine.resume(); s.until { s.status == EngineStatus.ERROR }
            }
            on = false; s.speed = Double.MAX_VALUE; val seen = ArrayList<EngineStatus>(); while (seen.lastOrNull() != EngineStatus.PLAYING) { s.run(Duration.ofMillis(100), 5); if (seen.lastOrNull() != s.status) seen += s.status }
            assertEquals(listOf(EngineStatus.ERROR, EngineStatus.PLAYING), seen.takeLast(2)); assertEquals(seen.toString(), 2, seen.size)
        }
    }

    @Test fun `music that played well for a while is tried soon again after another trouble`() {
        val x = Trouble(true); val s = Sim(nine, x.fake); s.engine.play(endless, null); s.sec(400); x.on = false; s.sec(601); assertEquals(EngineStatus.PLAYING, s.status)
        s.sec(700); x.on = true; s.until { s.status == EngineStatus.ERROR }; x.on = false; s.sec(7); assertEquals(EngineStatus.PLAYING, s.status)
    }

    @Test fun `nothing starts by itself any more once somebody wants silence`() {
        val ends = mapOf<String, (Sim) -> Unit>("stop" to { it.engine.stop() }, "pause" to { it.engine.pause() }, "another app" to { it.engine.onAudio(AudioEvent.TAKEN_OVER) },
            "sleep" to { it.engine.setSleepTimer(Duration.ofMinutes(1)); it.sec(61) })
        for (source in listOf(endless, day)) for ((name, end) in ends) {
            val x = Trouble(true); val s = Sim(nine, x.fake); s.engine.play(source, null); s.sec(120); assertEquals(name, EngineStatus.ERROR, s.status)
            end(s); x.on = false
            repeat(20) { s.sec(60); assertTrue("$name: ${s.status}", s.status == EngineStatus.IDLE || s.status == EngineStatus.WAITING && name == "sleep") }
            // A restart does not change that.
            val r = Sim(s.now, FakeEngine()); r.engine.restore(s.engine.snapshot()!!, RestartReason.SYSTEM_KILL, null); r.sec(5); assertNotEquals(name, EngineStatus.PLAYING, r.status)
            assertTrue(name, s.engine.state().offerContinue); s.engine.resume(); s.sec(2); assertEquals(name, EngineStatus.PLAYING, s.status)
        }
    }

    @Test fun `a call holds it up, and so does a sample`() {
        val x = Trouble(true); val s = Sim(nine, x.fake); s.engine.play(endless, null); s.sec(3); x.on = false
        s.engine.onAudio(AudioEvent.INTERRUPT); s.sec(60); assertEquals(EngineStatus.ERROR, s.status)
        s.engine.onAudio(AudioEvent.REGAINED); s.engine.hold(true); s.sec(60); assertEquals(EngineStatus.ERROR, s.status); s.engine.hold(false); s.sec(2); assertEquals(EngineStatus.PLAYING, s.status)
        x.on = true; s.sec(60); assertEquals(EngineStatus.ERROR, s.status); x.on = false
        s.engine.onAudio(AudioEvent.OUTPUT_LOST); s.sec(200); assertEquals(EngineStatus.ERROR, s.status); s.engine.onOutputReturned(); s.sec(2); assertEquals(EngineStatus.PLAYING, s.status)
    }

    @Test fun `a command tries at once, and a restart as well`() {
        for (act in listOf<(SessionEngine) -> Unit>({ it.resume() }, { it.next() }, { it.play(endless, null) })) {
            val x = Trouble(true); val s = Sim(nine, x.fake); s.engine.play(endless, null); s.sec(400); assertEquals(EngineStatus.ERROR, s.status); x.on = false
            val saved = s.engine.snapshot()!!; act(s.engine); s.sec(2); assertEquals(EngineStatus.PLAYING, s.status)
            val r = Sim(s.now); r.engine.restore(saved, RestartReason.SYSTEM_KILL, null); r.sec(2); assertEquals(EngineStatus.PLAYING, r.status)
        }
    }

    @Test fun `what somebody chooses in the second in which a piece breaks is what plays`() {
        val other = SessionSource.Endless(PlayItem.Style("o", STYLES[2], 3)); val f = FakeEngine(); val s = Sim(nine, f); s.engine.play(endless, null); s.sec(5)
        val first = s.engine.state().now!!.request.seed; val wanted = s.engine.ifPlayed(other, s.now)!!.request; var chosen = false
        f.renderFails = { p, _ -> (!chosen && p.request.seed != first && p.request.seed != wanted.seed).also { if (it) { chosen = true; s.engine.play(other, null) } } }
        s.until { chosen }; s.sec(10)
        assertEquals(wanted, s.engine.state().now!!.request); assertEquals(0, s.silent)
    }

    @Test fun `between two tries music is meant to play, and nothing is composed for the screen`() {
        assertEquals(setOf(EngineStatus.PREPARING, EngineStatus.PLAYING, EngineStatus.ERROR), EngineStatus.entries.filter { it.shouldPlay }.toSet())
        val x = Trouble(true); val s = Sim(nine, x.fake); s.engine.play(day, null); s.sec(3); assertEquals(EngineStatus.ERROR, s.status)
        val n = x.fake.composed.size; assertNull(s.engine.state().next); assertEquals(n, x.fake.composed.size)
    }

    @Test fun `an owner that has to fetch recordings is asked first, always about the same music`() {
        for (source in listOf(endless, day)) for (minutes in listOf(0, 30)) {
            val x = Trouble(true); val s = Sim(nine, x.fake); val asked = ArrayList<SessionEngine.Start>(); var here = false
            s.engine.play(source, null); s.sec(3 + 60 * minutes); s.may = { asked += it; here }; x.on = false; s.sec(601); assertEquals(EngineStatus.ERROR, s.status)
            // Whoever fetches takes less than a minute; after that a program would no longer be where it was.
            asked.clear(); s.sec(5); val told = asked.last(); assertTrue("${asked.size}", asked.size > 10); assertEquals(1, asked.takeLast(10).map { it.request }.toSet().size)
            val problems = s.problems.size; s.fake.rendered.clear(); here = true; s.sec(1)
            assertEquals(EngineStatus.PLAYING, s.status); assertEquals(problems, s.problems.size); assertEquals(told.request, s.fake.rendered.first().first)
        }
        // A question that fails is no reason to stay silent, and neither is a no that would never end: the owner decides that.
        val x = Trouble(true); val s = Sim(nine, x.fake); s.engine.play(endless, null); s.sec(3); s.may = { error("no answer") }; x.on = false; s.sec(6); assertEquals(EngineStatus.PLAYING, s.status)
    }

    @Test fun `what is saved meanwhile knows the mixer that was chosen, and no other`() {
        val own = MixerState().with(Role.LEAD, PartMix(volume = .3f)); val chosen = MixerState().with(Role.BASS, PartMix(volume = .5f))
        // The first piece brings a mixer of its own. It must not be forced on those that follow.
        val list = SessionSource.OfPlaylist(Playlist("l", "List", listOf(5L to own, 6L to MixerState(), 7L to MixerState()).map { (seed, m) -> PlayItem.SavedTrack("$seed", PieceRequest(STYLES[0], seed, 200, m), "$seed") }))
        for (m in listOf(null, chosen)) {
            val x = Trouble(true); val s = Sim(nine, x.fake); s.engine.play(list, null); m?.let(s.engine::setMixer); s.sec(3); assertEquals(EngineStatus.ERROR, s.status)
            val r = Sim(s.now); r.engine.restore(s.engine.snapshot()!!, RestartReason.SYSTEM_KILL, null); r.sec(3)
            x.on = false; s.sec(5)
            for (e in listOf(r, s)) { val now = e.engine.state().now!!.request; assertEquals(m ?: if (now.seed == 5L) own else MixerState(), now.mixer) }
            assertEquals(s.engine.state().now!!.request, r.engine.state().now!!.request)
        }
    }

    @Test fun `a process that dies again and again keeps its place`() {
        val s = Sim(nine); s.engine.play(endless, null); s.sec(400); val saved = s.engine.snapshot()!!; assertTrue(saved.track!!.index > 0 && saved.positionFrames > 0)
        // Nothing of it is composed yet when the phone ends this one as well.
        val r = Sim(s.now); r.engine.restore(saved, RestartReason.SYSTEM_KILL, null); val again = r.engine.snapshot()!!
        assertEquals(saved.track!!.request, again.track!!.request); assertEquals(saved.positionFrames, again.positionFrames)
        // It is this very piece that cannot be made: the one after it is next, not the second one of the plan.
        val f = FakeEngine(); f.renderFails = { p, _ -> p.request == saved.track!!.request }; val b = Sim(s.now, f); b.engine.restore(saved, RestartReason.SYSTEM_KILL, null); b.sec(3)
        assertEquals(s.engine.state().next!!.request, b.engine.state().now!!.request); assertEquals(1, b.problems.size)
    }

    @Test fun `a program that cannot play waits for the next day once the shop is closed`() {
        val x = Trouble(true); val s = Sim(at("2026-05-04T17:50"), x.fake); s.engine.play(day, null); s.sec(660)
        assertEquals(EngineStatus.WAITING, s.status); x.on = false; s.now = at("2026-05-05T08:59:58"); s.sec(4); assertEquals(EngineStatus.PLAYING, s.status)
    }

    @Test fun `music that nobody has planned for the night is not tried for ever`() {
        val x = Trouble(true); val s = Sim(nine, x.fake); s.engine.play(endless, null); s.sec(3); s.now = s.now.plusSeconds(7201); s.steady += 7_201_000; s.sec(1)
        assertEquals(EngineStatus.IDLE, s.status); assertTrue(s.engine.state().offerContinue); x.on = false; s.sec(900); assertEquals(EngineStatus.IDLE, s.status)
    }

    @Test fun `several bad pieces in a row are passed over without a gap`() {
        // The second, third and fourth piece break after some seconds, or cannot even begin.
        for (from in listOf(0L, 5L)) {
            val f = FakeEngine(); val order = ArrayList<Long>(); f.renderFails = { p, at -> if (p.request.seed !in order) order += p.request.seed; order.indexOf(p.request.seed) in 1..3 && at >= from * SAMPLE_RATE }
            val s = Sim(nine, f); s.engine.play(endless, null); s.sec(5); s.sec((s.engine.state().now!!.durationMs / 1000).toInt() + 30)
            assertEquals("from $from", EngineStatus.PLAYING, s.status); assertEquals(0, s.silent); assertEquals("none is tried twice", 3, s.problems.size); assertEquals(order[4], s.engine.state().now!!.request.seed)
        }
    }

    @Test fun `music that rests stays silent when it breaks, and goes on with the next piece when it comes back`() {
        val f = FakeEngine(); var bad: Long? = null; f.renderFails = { p, at -> if (bad == null) bad = p.request.seed; p.request.seed == bad && at > 22L * SAMPLE_RATE }
        val s = Sim(nine, f); s.speed = 3.0; s.engine.play(endless, null); s.sec(3); s.engine.pause(); s.sec(30); assertEquals(EngineStatus.PAUSED, s.status); assertEquals(0, s.problems.size)
        assertNotNull("it did break meanwhile", s.engine.buffer!!.failure); val silent = s.silent
        s.engine.resume(); s.sec(8); assertEquals(1, s.problems.size); assertEquals(0, s.silent - silent); assertEquals(EngineStatus.PLAYING, s.status); assertNotEquals(bad, s.engine.state().now!!.request.seed)
    }

    @Test fun `a change that fails again and again does not end the music`() {
        val s = Sim(nine); s.engine.play(endless, null); s.sec(10); val a = s.engine.state()
        // What is made already goes on; only what is made anew from here fails.
        s.fake.renderFails = { _, at -> at < 20L * SAMPLE_RATE }
        for (i in 1..8) { s.engine.setMixer(MixerState().with(Role.LEAD, PartMix(volume = i / 10f))); s.sec(1) }
        assertEquals(8, s.problems.size); assertEquals(EngineStatus.PLAYING, s.status); assertEquals(a.now!!.title, s.engine.state().now!!.title); assertEquals(a.at + 8, s.engine.state().at, 0.2); assertEquals(0, s.silent)
    }

    @Test fun `music that runs out while other music is being made is not over`() {
        // The first piece breaks, and what replaces it takes longer than what is left of it.
        val f = FakeEngine(); var bad: Long? = null; f.renderFails = { p, at -> if (bad == null) bad = p.request.seed; p.request.seed == bad && at > 12L * SAMPLE_RATE }
        val s = Sim(nine, f); s.speed = 3.0; s.engine.play(endless, null); var n = 0; while (!s.engine.isChanging && n++ < 100) s.run(Duration.ofMillis(100)); assertTrue(s.engine.isChanging)
        s.speed = 0.0; s.sec(12); assertEquals("somebody waits for it", EngineStatus.PREPARING, s.status); s.speed = Double.MAX_VALUE; s.sec(2)
        assertEquals(EngineStatus.PLAYING, s.status); assertNotEquals(bad, s.engine.state().now!!.request.seed); assertEquals(1, s.problems.size)
        // The same without any trouble: other music, or another place, chosen in the last seconds of a list.
        for (act in listOf<(Sim) -> Unit>({ it.engine.play(endless, null) }, { it.engine.seek(it.engine.state().now!!.request, 10_000) })) {
            val l = Sim(nine); l.engine.play(SessionSource.OfPlaylist(Playlist("l", "List", listOf(PlayItem.SavedTrack("1", PieceRequest(STYLES[0], 1, 60), "1")))), null); l.sec(57)
            l.speed = 0.0; act(l); l.sec(6); assertEquals(EngineStatus.PREPARING, l.status); l.speed = Double.MAX_VALUE; l.sec(2); assertEquals(EngineStatus.PLAYING, l.status)
        }
    }

    @Test fun `memory too short for the buffer or for the music itself is a trouble like any other`() {
        for (source in listOf(endless, day)) {
            var now = nine; var steady = 0L; val problems = ArrayList<Throwable>()
            // Twice that many samples are more than an array can count.
            val e = SessionEngine(FakeEngine().parts, { now }, { steady }, { JLM }, threaded = false, bufferSec = 40_000.0, onProblem = { problems += it })
            fun pass(sec: Int) = repeat(sec * 5) { now = now.plusMillis(200); steady += 200; e.tick() }
            e.play(source, null); assertEquals(EngineStatus.ERROR, e.state().status); assertEquals(1, problems.size)
            val saved = e.snapshot()!!; assertEquals(SessionStatus.PLAYING, saved.status); if (source === endless) assertTrue(Recovery.decide(saved, now, RestartReason.SYSTEM_KILL, JLM) is RecoveryDecision.Resume)
            pass(4); assertEquals(1, problems.size); pass(2); assertEquals(2, problems.size); assertEquals(EngineStatus.ERROR, e.state().status)
            e.stop(); assertEquals(EngineStatus.IDLE, e.state().status); pass(20); assertEquals(2, problems.size)
        }
        var now = nine; var steady = 0L; var bad = false; val problems = ArrayList<Throwable>()
        val e = SessionEngine(FakeEngine().parts, { now }, { steady }, { JLM }, latencyFrames = { if (bad) { bad = false; error("no room") }; 0 }, threaded = false, bufferSec = 20.0, onProblem = { problems += it })
        bad = true; e.play(endless, null); assertEquals(EngineStatus.ERROR, e.state().status); assertEquals(1, problems.size)
        repeat(30) { now = now.plusMillis(200); steady += 200; e.tick(); while (e.buffer?.pump() == true) Unit }; assertEquals(EngineStatus.PLAYING, e.state().status)
    }

    @Test fun `the time without music counts, not the time since the first trouble`() {
        val x = Trouble(); val s = Sim(nine, x.fake); s.engine.play(endless, null)
        // Every eight minutes it breaks again, for more than two hours.
        repeat(16) { i ->
            s.sec(2); s.skip(478); assertEquals("$i", EngineStatus.PLAYING, s.status); x.on = true; s.until { s.status == EngineStatus.ERROR }; x.on = false
            var n = 0; while (s.status == EngineStatus.ERROR && n++ < 700) s.sec(1)
        }
        assertEquals(EngineStatus.PLAYING, s.status)
    }

    @Test fun `what broke during a pause is made again for the same piece`() {
        val x = Trouble(); val s = Sim(nine, x.fake); s.speed = 3.0; s.engine.play(day, null); s.sec(4); val a = s.engine.state().now!!.request; s.engine.pause()
        x.on = true; s.sec(5); assertNotNull(s.engine.buffer!!.failure); x.on = false; s.sec(100); s.engine.resume(); s.sec(5)
        assertEquals(a.seed, s.engine.state().now!!.request.seed); assertEquals("told, and not acted upon", 1, s.problems.size)
    }

    @Test fun `a mixer that cannot be made is taken back, and does not spoil the pieces after it`() {
        val bad = MixerState().with(Role.LEAD, PartMix(instrumentId = "broken")); val s = Sim(nine); s.fake.mixerFails = { it == bad }
        s.engine.play(endless, null); s.sec(20); val a = s.engine.state(); s.engine.setMixer(bad); s.sec(1)
        assertEquals("what is shown is what is heard", a.mixer, s.engine.state().mixer); s.engine.next(); s.sec(8)
        assertEquals(EngineStatus.PLAYING, s.status); assertEquals(1, s.problems.size); assertEquals(0, s.silent); assertEquals(a.next!!.title, s.engine.state().now!!.title)
    }

    /** Two hours are for music that nobody has planned. A shop with a program is tried for as long as it is open. */
    /** On a slow phone each piece may take long before it fails, and that is no music. */
    @Test fun `the tries end after two hours without music, however long each takes`() {
        for (each in listOf(1L, 14L, 30L)) {
            val f = FakeEngine(); val s = Sim(nine, f); f.renderFails = { _, _ -> s.now = s.now.plusSeconds(each); s.steady += each * 1000; true }
            s.engine.play(endless, null); val began = s.steady; while (s.steady - began < 3 * 3600_000L && s.status != EngineStatus.IDLE) s.sec(2)
            assertEquals("$each", EngineStatus.IDLE, s.status); assertTrue("${(s.steady - began) / 60000} minutes", s.steady - began > 7200_000L)
        }
    }

    @Test fun `stop and then play begins the tries anew, as play alone does`() {
        for (stop in listOf(false, true)) {
            val x = Trouble(true); val s = Sim(nine, x.fake); s.engine.play(endless, null); s.sec(1500); assertEquals(EngineStatus.ERROR, s.status)
            if (stop) { s.engine.stop(); s.sec(2) }; s.engine.resume(); s.sec(2); assertEquals(EngineStatus.ERROR, s.status); x.on = false; s.sec(10); assertEquals("$stop", EngineStatus.PLAYING, s.status)
        }
    }

    @Test fun `a program is tried all day long`() {
        val x = Trouble(true); val s = Sim(nine, x.fake); s.engine.play(day, null); s.sec(3)
        for (hour in 1..5) { s.sec(3600); assertEquals("after $hour hours", EngineStatus.ERROR, s.status) }
        x.on = false; s.sec(601); assertEquals(EngineStatus.PLAYING, s.status)
    }

    /** Whoever pressed play, or chose other music, after half an hour of failures does not wait ten minutes for the next try. */
    @Test fun `after a command that failed as well it is tried soon again`() {
        for ((name, act) in listOf<Pair<String, (Sim) -> Unit>>("play" to { it.engine.resume() }, "next" to { it.engine.next() }, "other music" to { it.engine.play(day, null) })) {
            val x = Trouble(true); val s = Sim(nine, x.fake); s.engine.play(endless, null); s.sec(35 * 60); assertEquals(EngineStatus.ERROR, s.status)
            act(s); s.sec(1); assertEquals(name, EngineStatus.ERROR, s.status); x.on = false; s.sec(10); assertEquals(name, EngineStatus.PLAYING, s.status)
        }
    }

    @Test fun `the volume that somebody chooses meanwhile is saved`() {
        val x = Trouble(true); val s = Sim(nine, x.fake); s.engine.play(endless, null); s.sec(90); assertEquals(EngineStatus.ERROR, s.status)
        s.engine.setVolume(.3f); s.sec(2); assertEquals(.3f, s.engine.snapshot()!!.volume, 1e-4f)
    }

    @Test fun `other music chosen after the old one broke in the pause begins with its first piece`() {
        val f = FakeEngine(); var bad: Long? = null; f.renderFails = { p, at -> if (bad == null) bad = p.request.seed; p.request.seed == bad && at > 22L * SAMPLE_RATE }
        val s = Sim(nine, f); s.speed = 3.0; s.engine.play(endless, null); s.sec(3); s.engine.pause(); s.sec(30); assertNotNull(s.engine.buffer!!.failure); s.speed = Double.MAX_VALUE
        s.engine.play(SessionSource.OfPlaylist(Playlist("q", "Q", (0..2).map { PlayItem.SavedTrack("$it", PieceRequest(STYLES[it], 50L + it, 200), "$it") })), null); s.sec(12)
        assertEquals("0", s.engine.state().now!!.title.en)
    }

    /** With a thread of its own the producer can fail at any moment, also when nobody wants its music any more. */
    @Test fun `music that nobody wants any more may fail without harm to the one chosen after it`() {
        val go = CountDownLatch(1); val gone = CountDownLatch(1); val f = FakeEngine()
        f.broken = { r -> if (r.seed == 1L) { go.await(10, TimeUnit.SECONDS); gone.countDown() }; r.seed == 1L }
        fun list(first: Long) = SessionSource.OfPlaylist(Playlist("q", "Q", (0L..2).map { PlayItem.SavedTrack("${first + it}", PieceRequest(STYLES[0], first + it, 200), "${first + it}") }))
        val problems = ArrayList<Throwable>(); var steady = 1_000_000L; val began = System.nanoTime(); fun now() = nine.plusNanos(System.nanoTime() - began)
        val engine = SessionEngine(f.parts, ::now, { steady + (System.nanoTime() - began) / 1_000_000 }, { JLM }, onProblem = { problems += it })
        try {
            engine.play(list(1), null); Thread.sleep(100); assertEquals(EngineStatus.PREPARING, engine.state().status)
            engine.play(list(10), null); go.countDown(); assertTrue(gone.await(10, TimeUnit.SECONDS))
            val out = ShortArray(2 * 4410); repeat(30) { Thread.sleep(20); engine.read(out, 0, 4410); engine.tick() }
            assertEquals(emptyList<Throwable>(), problems); assertEquals("10", engine.state().now!!.title.en); assertEquals(EngineStatus.PLAYING, engine.state().status)
        } finally { go.countDown(); engine.close() }
    }
}
