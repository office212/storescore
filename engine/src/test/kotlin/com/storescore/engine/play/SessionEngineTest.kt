package com.storescore.engine.play

import com.storescore.engine.model.*
import com.storescore.engine.session.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Duration
import java.time.Instant
import kotlin.math.abs
import kotlin.math.sqrt

class SessionEngineTest {
    private val nine = at("2026-05-04T09:00")
    private fun endless(seed: Long = 7) = SessionSource.Endless(PlayItem.Style("e", STYLES[1], seed))
    private fun fixed(id: String, sec: Int, seed: Long) = PlayItem.SavedTrack(id, PieceRequest(STYLES[0], seed, sec), "Saved $id")
    private fun prog(close: String, vararg starts: Pair<String, String>, closing: Closing = Closing()) = SessionSource.Day(DayProgram(
        "d", "Day", starts.mapIndexed { i, (name, t) -> Block("b$i", t(t), BlockContent.OfItem(PlayItem.Preset("p$i", "x", 100L + i)), name = name) }, t(close), closing = closing,
    ))
    private fun rms(p: ShortArray, n: Int): Double { var s = 0.0; for (i in 0 until 2 * n) s += p[i].toDouble() * p[i]; return sqrt(s / maxOf(1, 2 * n)) }
    private val EngineState.at get() = now!!.positionMs / 1000.0

    @Test fun `plays, reports and goes on to the next track without a gap`() {
        val s = Sim(nine)
        assertEquals(EngineStatus.IDLE, s.engine.state().status)
        s.engine.play(endless(), L10n("Cafe", "קפה"))
        assertEquals(EngineStatus.PREPARING, s.engine.state().status)
        s.sec(5)
        val st = s.engine.state()
        assertEquals(EngineStatus.PLAYING, st.status); assertEquals("Cafe", st.sourceTitle!!.en)
        assertEquals(5.0, st.at, 0.11)
        assertEquals(listOf(Role.LEAD to Core.OUD, Role.BASS to Core.UPRIGHT_BASS), st.now!!.parts)
        val total = st.now!!.durationMs / 1000.0
        assertEquals("the share in the buffer", 25 / total, st.now!!.composed.toDouble(), 0.03)
        val first = st.now!!.title; val promised = st.next!!.title
        assertNotEquals(first, promised); assertNull(st.endsAt)
        s.sec(total.toInt())
        assertEquals(promised, s.engine.state().now!!.title)
        assertEquals(0, s.silent); assertEquals(0, s.engine.state().underruns)
    }

    @Test fun `first sound needs little rendering`() {
        val s = Sim(nine).apply { speed = 4.0 } // a very slow phone
        s.engine.play(endless(), null)
        var waited = 0
        s.listen = { _, n -> if (n == 0) waited++ }
        s.sec(5)
        assertTrue("$waited blocks of 100 ms", waited <= 9)
    }

    @Test fun `a calm start gathers music first and then plays without a gap`() {
        fun start(calm: Boolean): Pair<Int, Long> {
            val s = Sim(nine).apply { speed = 20.0; engine.calmStart = calm }
            s.engine.play(endless(), null)
            var waited = 0; var sounded = false
            s.listen = { _, n -> if (n > 0) sounded = true; if (!sounded) waited++ }
            s.sec(8)
            assertTrue(sounded)
            return waited to s.engine.state().underruns.toLong()
        }
        val quick = start(false); val calm = start(true)
        assertTrue("$quick $calm", calm.first > quick.first)
        assertEquals(0L, calm.second)
    }

    @Test fun `a slow device that has one thread begins with enough to last through its next long step`() {
        /** Tenths of a second until the first sound, and without one after it. Two seconds go by before anything is made, and two more right after the first sound. */
        fun start(patient: Boolean): Pair<Int, Int> {
            val s = Sim(nine, patient = patient); s.engine.play(endless(), null)
            var waited = 0; var gap = 0; var sounded = false
            s.listen = { _, n -> if (n > 0) sounded = true else if (sounded) gap++ else waited++ }
            s.speed = 0.0; s.sec(2); s.speed = 4.0; while (!sounded) s.run(Duration.ofMillis(100)); s.speed = 0.0; s.sec(2); s.speed = 4.0; s.sec(5)
            return waited to gap
        }
        val hasty = start(false); val patient = start(true)
        assertTrue("$hasty $patient", hasty.second >= 10 && patient.second == 0 && patient.first - hasty.first in 1..8)

        // Where nothing ever gets better, waiting has an end. This one makes a step of 2048 frames in a tenth of a second, less than half of what it takes.
        val s = Sim(nine, patient = true).apply { speed = 0.4 }; var waited = 0
        s.engine.play(endless(), null); s.listen = { _, n -> if (n == 0) waited++ }
        s.sec(10); assertEquals(EngineStatus.PREPARING, s.engine.state().status); s.sec(2)
        assertTrue("$waited", waited in 105..110)
    }

    @Test fun `a mixer change is heard at once and moves nothing`() {
        val s = Sim(nine, latency = 4410)
        s.engine.play(endless(), null); s.sec(30)
        val before = s.engine.state()
        var changed = -1; var t = 0
        s.listen = { p, n -> if (changed < 0 && rms(p, n) < 5) changed = t; t++ }
        s.engine.setMixer(MixerState().with(Role.LEAD, PartMix(mute = true)))
        s.sec(2)
        assertTrue("heard after $changed blocks", changed in 1..6)
        val after = s.engine.state()
        assertEquals(before.now!!.title, after.now!!.title); assertEquals(before.at + 2, after.at, 0.11)
        assertTrue(after.now!!.request.mixer.of(Role.LEAD).mute)
        // It stays for the tracks after it.
        s.sec((after.now!!.durationMs / 1000).toInt() + 20)
        assertNotEquals(before.now!!.title, s.engine.state().now!!.title)
        assertTrue(s.engine.state().now!!.request.mixer.of(Role.LEAD).mute)
        assertTrue(s.fake.rendered.last().second.of(Role.LEAD).mute)
    }

    @Test fun `a dragged fader is followed while it moves`() {
        val s = Sim(nine); s.engine.play(endless(), null); s.sec(10)
        val before = s.fake.rendered.size
        for (i in 1..30) { s.engine.setMixer(MixerState().with(Role.LEAD, PartMix(volume = 1f - i / 40f))); s.run(Duration.ofMillis(100)) }
        val swaps = s.fake.rendered.size - before
        assertTrue("$swaps", swaps in 5..10)
        s.sec(1)
        assertEquals(0.25f, s.fake.rendered.last().second.of(Role.LEAD).volume, 1e-4f)
        assertEquals(0, s.silent)
    }

    @Test fun `next crossfades and repeated taps move on`() {
        val s = Sim(nine); s.engine.play(endless(), null); s.sec(20)
        val a = s.engine.state()
        s.engine.next(); s.sec(1); s.engine.next(); s.sec(8)
        val b = s.engine.state()
        assertNotEquals(a.now!!.title, b.now!!.title); assertNotEquals(a.next!!.title, b.now!!.title)
        assertTrue(b.at in 5.0..9.5); assertEquals(0, s.silent)
        // A single saved piece on endless repeat still yields something new.
        val t = Sim(nine); t.engine.play(SessionSource.Endless(fixed("x", 90, 5)), null); t.sec(5)
        assertEquals("Saved x", t.engine.state().now!!.title.en)
        t.engine.next(); t.sec(8)
        assertNotEquals(5L, t.engine.state().now!!.request.seed)
    }

    @Test fun `switching the music crossfades and keeps nothing of the old session`() {
        val s = Sim(nine); s.engine.play(endless(), null); s.engine.setMixer(MixerState().with(Role.LEAD, PartMix(volume = 0.5f))); s.sec(20)
        var quiet = 0
        s.listen = { p, n -> if (rms(p, n) < 800) quiet++ }
        s.engine.play(SessionSource.OfPlaylist(Playlist("p", "P", listOf(fixed("a", 60, 1), fixed("b", 60, 2)))), null)
        assertEquals("saved at once", "a", s.engine.snapshot()!!.track!!.itemId)
        s.sec(10)
        assertEquals("a level that never drops", 0, quiet); assertEquals(0, s.silent)
        val st = s.engine.state()
        assertEquals("Saved a", st.now!!.title.en); assertEquals("Saved b", st.next!!.title.en); assertEquals(MixerState(), st.mixer)
        assertEquals(60 + 60 - 6 - 10.0, Duration.between(s.now, st.endsAt).toMillis() / 1000.0, 1.0)
        s.sec(120)
        assertEquals(EngineStatus.IDLE, s.engine.state().status); assertFalse(s.engine.isSounding); assertFalse(s.engine.state().offerContinue)
    }

    @Test fun `pause and resume continue at the same place`() {
        val s = Sim(nine); s.engine.play(endless(), null); s.sec(20)
        s.engine.pause(); assertFalse(s.engine.isSounding)
        assertEquals(PauseCause.USER, s.engine.state().pause)
        assertEquals(SessionStatus.PAUSED_BY_USER, s.engine.snapshot()!!.status)
        s.sec(3000); assertEquals(20.0, s.engine.state().at, 0.2)
        s.engine.resume(); s.sec(1); assertEquals(21.0, s.engine.state().at, 0.2)
        s.engine.stop(); assertEquals(EngineStatus.IDLE, s.engine.state().status); assertTrue(s.engine.state().offerContinue)
        s.engine.resume(); s.sec(2); assertEquals(23.0, s.engine.state().at, 0.3)
    }

    @Test fun `ducking, calls, take-over and a lost speaker`() {
        val s = Sim(nine); s.engine.play(endless(), null); s.sec(5)
        val e = s.engine
        e.onAudio(AudioEvent.DUCK); assertFalse(e.gains.steady(s.steady)); s.sec(1)
        assertTrue(e.isSounding); assertEquals(0.2f, e.gains.at(s.steady), 0.01f)
        e.onAudio(AudioEvent.REGAINED); assertEquals(0.2f, e.gains.at(s.steady), 0.02f); s.sec(2); assertEquals(1f, e.gains.at(s.steady), 1e-4f)
        e.onAudio(AudioEvent.INTERRUPT); assertFalse(e.isSounding); assertEquals(PauseCause.INTERRUPTED, e.state().pause)
        assertEquals("a crash during a call does not end the day", SessionStatus.PLAYING, e.snapshot()!!.status)
        e.onAudio(AudioEvent.REGAINED); assertTrue(e.isSounding)
        e.onAudio(AudioEvent.TAKEN_OVER); e.onAudio(AudioEvent.REGAINED); assertFalse(e.isSounding); assertEquals(PauseCause.TAKEN_OVER, e.state().pause)
        assertEquals(SessionStatus.PAUSED_BY_USER, e.snapshot()!!.status)
        e.resume(); assertTrue(e.isSounding)
        e.onAudio(AudioEvent.OUTPUT_LOST); assertEquals(PauseCause.OUTPUT_LOST, e.state().pause); s.sec(100)
        e.onOutputReturned(); assertTrue(e.isSounding); s.sec(1); assertEquals(EngineStatus.PLAYING, e.state().status)
        // Pausing by hand wins over a speaker that comes back.
        e.onAudio(AudioEvent.OUTPUT_LOST); e.pause(); e.onOutputReturned(); assertFalse(e.isSounding)
    }

    @Test fun `sleep timer fades and ends`() {
        val s = Sim(nine); s.engine.play(endless(), null); s.engine.setSleepTimer(Duration.ofMinutes(5))
        s.sec(200); assertEquals(1f, s.engine.gains.at(s.steady), 0f); assertEquals(nine.plusSeconds(300), s.engine.state().sleepEndsAt); assertEquals(nine.plusSeconds(300), s.engine.state().endsAt)
        s.sec(85); assertTrue(s.engine.gains.at(s.steady) in 0.4f..0.6f)
        s.sec(14); assertTrue(s.engine.gains.at(s.steady) < 0.01f); assertTrue(s.engine.isSounding)
        s.sec(2); assertEquals(EngineStatus.IDLE, s.engine.state().status); assertTrue(s.engine.state().offerContinue)
        val d = Recovery.decide(s.engine.snapshot()!!, s.now, RestartReason.SYSTEM_KILL, JLM) as RecoveryDecision.Silent
        assertEquals(SilentReason.SLEEP_TIMER, d.reason)
        s.engine.resume(); s.sec(1); assertTrue(s.engine.isSounding); assertEquals(1f, s.engine.gains.at(s.steady), 0f)
    }

    @Test fun `a killed process continues at the exact frame and level`() {
        val s = Sim(nine); s.engine.play(endless(), L10n("Cafe", "קפה")); s.engine.setMixer(MixerState().with(Role.BASS, PartMix(volume = 0.3f))); s.engine.setVolume(0.6f); s.sec(47)
        val snap = SessionSnapshot.decode(s.engine.snapshot()!!.encode())!!
        val expected = ArrayList<Double>(); s.listen = { p, n -> expected += rms(p, n) }; s.sec(3)

        val r = Sim(s.now)
        val d = r.engine.restore(snap, RestartReason.SYSTEM_KILL, null) as RecoveryDecision.Resume
        val got = ArrayList<Double>(); r.listen = { p, n -> got += rms(p, n) }; r.sec(3)
        assertEquals(d.positionFrames, r.fake.rendered.first().third)
        assertEquals("only the needed piece", 1, r.fake.composed.distinct().size)
        assertEquals(50.0, r.engine.state().at, 0.11)
        assertEquals(0.6f, r.engine.state().volume, 0f); assertEquals(0.3f, r.engine.state().mixer.of(Role.BASS).volume, 0f)
        for (i in 5 until 25) assertEquals("level at $i", expected[i], got[i], expected[i] * 0.06)
        assertEquals(s.engine.state().next!!.title, r.engine.state().next!!.title)
    }

    @Test fun `restoring something the user stopped stays silent but can go on`() {
        val s = Sim(nine); s.engine.play(endless(), null); s.sec(30); s.engine.stop()
        val snap = s.engine.snapshot()!!
        val r = Sim(s.now.plusSeconds(86400 * 3))
        assertTrue(r.engine.restore(snap, RestartReason.USER_OPENED_APP, null) is RecoveryDecision.Silent)
        assertEquals(EngineStatus.IDLE, r.engine.state().status); assertTrue(r.engine.state().offerContinue)
        assertEquals("the snapshot survives being looked at", snap, r.engine.snapshot())
        r.engine.resume(); r.sec(1); assertEquals(31.0, r.engine.state().at, 0.2)
    }

    @Test fun `blocks change on the clock and the day ends in silence at closing time`() {
        val s = Sim(at("2026-05-04T09:00")).apply { }
        s.engine.play(prog("09:40", "Morning" to "09:00", "Noon" to "09:20", closing = Closing(fadeSec = 20)), L10n("Day", "יום"))
        s.sec(3)
        assertEquals("Morning", s.engine.state().now!!.blockName); assertEquals(at("2026-05-04T09:40"), s.engine.state().endsAt)
        s.run(Duration.ofSeconds(20 * 60 - 3 - 5))
        assertEquals("Morning", s.engine.state().now!!.blockName); assertEquals("Noon", s.engine.state().next!!.blockName)
        s.sec(10)
        assertEquals("change within seconds of 09:20", "Noon", s.engine.state().now!!.blockName)
        val levels = ArrayList<Double>(); s.listen = { p, n -> levels += rms(p, n) }
        s.run(Duration.between(s.now, at("2026-05-04T09:40")).minusMillis(100))
        assertTrue("silent at the end: ${levels.takeLast(3)}", levels.last() < 60)
        assertTrue("still playing half a minute before", levels[levels.size - 300] > 1000)
        s.sec(2)
        val end = s.engine.state()
        assertEquals(EngineStatus.WAITING, end.status); assertEquals(at("2026-05-05T09:00"), end.nextOpening); assertEquals("Morning", end.next!!.blockName)
        assertEquals(0, s.problems.size)
        // The same process is still there next morning.
        s.now = at("2026-05-05T08:59:58"); s.sec(4)
        assertEquals(EngineStatus.PLAYING, s.engine.state().status)
    }

    @Test fun `a program follows the clock after pauses and clock changes`() {
        val s = Sim(at("2026-05-04T09:00")); val day = prog("18:00", "Morning" to "09:00", "Noon" to "09:15")
        s.engine.play(day, null); s.sec(60)
        val title = s.engine.state().now!!.title
        s.engine.onAudio(AudioEvent.INTERRUPT); s.sec(30); s.engine.onAudio(AudioEvent.REGAINED); s.sec(5)
        assertEquals("a short call does not change the track", title, s.engine.state().now!!.title)
        assertEquals(65.0, s.engine.state().at, 0.5)
        s.engine.pause(); s.sec(180); s.engine.resume(); s.sec(5)
        assertEquals("nor does a short pause", title, s.engine.state().now!!.title)
        s.run(Duration.between(s.now, at("2026-05-04T09:15:05")))
        assertEquals("Noon", s.engine.state().now!!.blockName)
        s.engine.pause(); s.run(Duration.ofMinutes(20)); s.engine.resume(); s.sec(10)
        assertEquals("Noon", s.engine.state().now!!.blockName); assertTrue(s.engine.state().at < 15)
        s.now = at("2026-05-04T18:30"); s.sec(1)
        assertEquals("the clock was set past closing", EngineStatus.WAITING, s.engine.state().status)
    }

    @Test fun `two programs that wait for the same hour are not confused`() {
        fun program(id: String, seed: Long) = SessionSource.Day(DayProgram(id, id, listOf(Block("b", t("10:00"), BlockContent.OfItem(PlayItem.Style("s", STYLES[2], seed)), name = id)), t("12:00")))
        val s = Sim(at("2026-05-04T09:00")); val told = listOf(program("a", 1), program("b", 2)).map { s.engine.play(it, null); s.sec(2); assertEquals(EngineStatus.WAITING, s.engine.state().status); s.engine.state().next!!.title }
        assertNotEquals(told[0], told[1])
    }

    @Test fun `next in a program stays in its block`() {
        val s = Sim(at("2026-05-04T09:05")); s.engine.play(prog("18:00", "Morning" to "09:00"), null); s.sec(30)
        val a = s.engine.state().now!!; s.engine.next(); s.sec(8)
        val b = s.engine.state().now!!
        assertNotEquals(a.request.seed, b.request.seed); assertEquals("Morning", b.blockName); assertEquals(0, s.silent)
    }

    /** The old piece is still heard then. Together with the new plan it would be neither the one nor the other. */
    @Test fun `next and then stop does not bring the old piece back`() {
        for (latency in listOf(0L, 88200L)) for (ms in listOf(0L, 500L, 1500L, 3000L, 6000L)) {
            val s = Sim(nine, latency = latency); s.engine.play(endless(), null); s.sec(20); val old = s.engine.state().now!!.request; val told = s.engine.state().next!!.request
            s.engine.next(); s.run(Duration.ofMillis(ms)); s.engine.stop(); s.sec(60); s.engine.resume(); s.sec(4)
            assertNotEquals("$latency $ms", old, s.engine.state().now!!.request); assertEquals("$latency $ms", told, s.engine.state().now!!.request)
        }
    }

    /** Each of them holds a whole piece, and some 200 MB are all that a phone gives. */
    @Test fun `many changes in a pause and many taps on next do not pile up music`() {
        fun Sim.lines() = SessionEngine::class.java.getDeclaredField("lines").let { it.isAccessible = true; (it.get(engine) as List<*>).size }
        for (latency in listOf(0L, 88200L)) {
            val s = Sim(nine, latency = latency); s.engine.play(endless(), null); s.sec(20); s.engine.pause(); s.sec(1); val at = s.engine.state().now!!
            repeat(30) { s.engine.setMixer(MixerState().with(Role.LEAD, PartMix(volume = .1f + it / 100f))); s.run(Duration.ofMillis(400)); assertTrue("${s.lines()}", s.lines() <= 3) }
            assertEquals(at.request, s.engine.state().now!!.request); s.engine.resume(); s.sec(1); assertTrue(kotlin.math.abs(at.positionMs - s.engine.state().now!!.positionMs) < 1600)
            repeat(30) { s.engine.next(); s.run(Duration.ofMillis(300)); assertTrue("${s.lines()}", s.lines() <= 3) }; s.sec(9); assertEquals(1, s.lines()); assertEquals(EngineStatus.PLAYING, s.engine.state().status)
        }
    }

    /** The sound card runs a little faster than the clock, so the last piece ends a second before the hour. */
    @Test fun `nothing begins once more for the last second before closing time`() {
        for (drift in listOf(0L, 500L, 1800L)) for (every in listOf(2, 40)) {
            val s = Sim(at("2026-05-04T17:56")); s.engine.play(prog("18:00", "Morning" to "09:00"), null); s.sec(60); s.now = s.now.minusMillis(drift); val close = at("2026-05-04T18:00"); var after = 0L
            s.listen = { pcm, n -> if (s.now >= close) after += (0 until n).count { pcm[2 * it] != 0.toShort() } }
            repeat(60) { s.run(Duration.ofMillis(4000), every) }; assertEquals("$drift $every", EngineStatus.WAITING, s.engine.state().status); assertTrue("$drift $every: $after", after <= SAMPLE_RATE / 5)
        }
        // And what somebody starts in the last seconds ends with the hour.
        val s = Sim(at("2026-05-04T17:59:58")); s.engine.play(prog("18:00", "Morning" to "09:00"), null); s.sec(3); val heard = s.fed; s.sec(20); assertTrue("${s.fed - heard}", s.fed - heard <= SAMPLE_RATE)
    }

    @Test fun `right after next in a program the new piece is what is saved`() {
        for (ms in listOf(0L, 200L, 1500L, 4000L)) {
            val s = Sim(at("2026-05-04T09:05")); s.engine.play(prog("18:00", "Morning" to "09:00"), null); s.sec(30); val old = s.engine.state().now!!.request
            s.engine.next(); s.run(Duration.ofMillis(ms)); val saved = s.engine.snapshot()!!; assertNotEquals("$ms", old.seed, saved.track?.request?.seed)
            val r = Sim(s.now); r.engine.restore(saved, RestartReason.CRASH, null); s.sec(9); r.sec(9)
            // Before anything of it is made there is only the plan, and a program chooses its piece by the moment at which it begins.
            if (ms == 0L) assertNull(saved.track) else assertEquals("$ms", s.engine.state().now!!.title, r.engine.state().now!!.title)
            assertEquals("Morning", r.engine.state().now!!.blockName); assertEquals(0, r.silent)
        }
    }

    @Test fun `a program before opening waits, and a new day starts by itself`() {
        val s = Sim(at("2026-05-04T07:00")); s.engine.play(prog("18:00", "Morning" to "09:00"), null)
        assertEquals(EngineStatus.WAITING, s.engine.state().status); assertEquals(at("2026-05-04T09:00"), s.engine.state().nextOpening)
        val r = Sim(at("2026-05-04T09:00")); assertTrue(r.engine.restore(s.engine.snapshot()!!, RestartReason.SCHEDULED_OPENING, null) is RecoveryDecision.Rejoin)
        r.sec(1); assertEquals(EngineStatus.PLAYING, r.engine.state().status)
    }

    @Test fun `broken music is replaced, not silent`() {
        val f = FakeEngine(broken = { it.styleId == STYLES[1] })
        val s = Sim(nine, f); s.engine.play(endless(), null); s.sec(3)
        assertEquals(STYLES[0], s.engine.state().now!!.request.styleId)
        // Rendering that fails 40 s into every first piece.
        val g = FakeEngine(); var bad: Long? = null
        g.renderFails = { p, at -> if (bad == null) bad = p.request.seed; p.request.seed == bad && at > 40L * SAMPLE_RATE }
        val t = Sim(nine, g); t.engine.play(endless(), null); t.sec(60)
        assertEquals(1, t.problems.size); assertEquals(0, t.silent); assertEquals(EngineStatus.PLAYING, t.engine.state().status)
        // Nothing works at all: an honest error instead of an endless loop.
        val h = FakeEngine(); h.renderFails = { _, _ -> true }
        val u = Sim(nine, h); u.engine.play(endless(), null); u.sec(4)
        assertEquals(EngineStatus.ERROR, u.engine.state().status); assertTrue(u.problems.size in 2..6)
        h.renderFails = { _, _ -> false }; u.engine.resume(); u.sec(2); assertEquals(EngineStatus.PLAYING, u.engine.state().status)
    }

    @Test fun `a sleep timer that has run out does not silence the program of the next day`() {
        // The second one ends after closing time.
        for (minutes in listOf(1L, 5L)) {
            val s = Sim(at("2026-05-04T17:57")); s.engine.play(prog("18:00", "Day" to "09:00"), null); s.sec(5); s.engine.setSleepTimer(Duration.ofMinutes(minutes)); s.run(Duration.ofMinutes(6))
            assertEquals(EngineStatus.WAITING, s.engine.state().status)
            s.now = at("2026-05-05T08:59:58"); s.steady += 14 * 3_600_000L; s.sec(10)
            assertEquals("$minutes", EngineStatus.PLAYING, s.engine.state().status); assertEquals(1f, s.engine.gains.at(s.steady), 0f); assertNull(s.engine.state().sleepEndsAt)
        }
    }

    @Test fun `next leads on from what was asked for last, not from what is still heard`() {
        val list = SessionSource.OfPlaylist(Playlist("p", "P", listOf(fixed("1", 60, 1), fixed("2", 70, 2), fixed("3", 80, 3))))
        val s = Sim(nine); s.engine.play(list, null); s.sec(70); assertEquals(2L, s.engine.state().now!!.request.seed); s.engine.next(); s.sec(8); assertEquals(3L, s.engine.state().now!!.request.seed)
        val o = Sim(nine); o.engine.play(endless(), null); o.sec(30); o.engine.play(list, null); o.engine.next(); o.sec(8); assertEquals(2L, o.engine.state().now!!.request.seed)
    }

    @Test fun `a program that was paused goes by the clock again, whoever moved a fader meanwhile`() {
        for (fader in listOf(false, true)) {
            val s = Sim(at("2026-05-04T10:00")); s.engine.play(prog("20:00", "Morning" to "09:00", "Noon" to "14:00"), null); s.sec(20); s.engine.pause()
            if (fader) { s.engine.setMixer(MixerState().with(Role.LEAD, PartMix(volume = .5f))); s.sec(2) }
            s.now = at("2026-05-04T15:00"); s.steady += 5 * 3_600_000L; s.fake.rendered.clear(); s.engine.resume(); s.sec(10)
            assertEquals("fader: $fader", "Noon", s.engine.state().now!!.blockName); assertEquals("nothing of the morning any more", 1, s.fake.rendered.map { it.first.seed }.toSet().size)
        }
    }

    @Test fun `a sample rests the music`() {
        val s = Sim(nine); s.engine.play(endless(), null); s.sec(5); s.engine.hold(true); s.sec(15); assertEquals(5.0, s.engine.state().at, 0.2)
        s.engine.hold(false); s.sec(1); assertEquals(6.0, s.engine.state().at, 0.2)
    }

    @Test fun `runs with its own thread`() {
        val f = FakeEngine(); val t0 = System.nanoTime()
        val e = SessionEngine(f.parts, Instant::now, { System.nanoTime() / 1_000_000 }, { JLM })
        e.play(endless(), null)
        val out = ShortArray(8820); var n = 0
        while (n == 0 && System.nanoTime() - t0 < 5e9) { n = e.read(out, 0, 4410); if (n == 0) Thread.sleep(2) }
        assertTrue(n > 0); println("first audio after ${(System.nanoTime() - t0) / 1_000_000} ms with a trivial synth")
        repeat(20) { i -> e.setMixer(MixerState().with(Role.LEAD, PartMix(volume = i / 20f))); repeat(10) { e.read(out, 0, 4410); Thread.sleep(5) }; e.tick(); e.state(); e.snapshot() }
        assertEquals(EngineStatus.PLAYING, e.state().status); e.close()
    }
}
