package com.storescore.engine.play

import com.storescore.engine.model.*
import com.storescore.engine.session.*
import org.junit.Assert.*
import org.junit.Test
import java.time.Duration

/** Music that rests, and what brings it back. */
class RestTest {
    private val endless = SessionSource.Endless(PlayItem.Style("e", STYLES[1], 7))
    private val day = SessionSource.Day(DayProgram("d", "Day", listOf(Block("b", t("09:00"), BlockContent.OfItem(PlayItem.Preset("p", "x", 100)))), t("18:00")))
    private val Sim.status get() = engine.state().status
    private val Sim.pause get() = engine.state().pause

    /** Whoever pauses in the evening goes home, and next morning the shop would stay silent. */
    @Test fun `a pause holds until the shop closes, and the next opening starts the program`() {
        val pauses = mapOf<String, (Sim) -> Unit>("somebody" to { it.engine.pause() }, "another app" to { it.engine.onAudio(AudioEvent.TAKEN_OVER) }, "the speaker" to { it.engine.onAudio(AudioEvent.OUTPUT_LOST) })
        for ((name, pause) in pauses) for (asleep in listOf(false, true)) {
            val s = Sim(at("2026-05-04T17:00")); s.engine.play(day, null); s.sec(5); pause(s)
            repeat(58) { s.skip(60) }; assertEquals(name, EngineStatus.PAUSED, s.status); val saved = s.engine.snapshot()!!
            // A phone in a pocket sleeps until its alarm at nine; a computer looks again and again.
            if (!asleep) { repeat(5) { s.skip(60) }; assertEquals(name, EngineStatus.WAITING, s.status); assertEquals(at("2026-05-05T09:00"), s.engine.state().nextOpening); assertFalse(name, s.engine.isSounding) }
            s.now = at("2026-05-05T09:00").plusMillis(300); s.engine.tick(); assertTrue(name, s.engine.isSounding); s.sec(3); assertEquals(name, EngineStatus.PLAYING, s.status); assertTrue(s.engine.state().now!!.positionMs < 5000)
            // Whether the process lived through the night or not makes no difference.
            assertTrue(name, Recovery.decide(saved, s.now, RestartReason.SCHEDULED_OPENING, JLM) is RecoveryDecision.Rejoin)
        }
        // In the seconds in which the last piece fades out, and without automatic starts.
        val late = Sim(at("2026-05-04T17:59:50")); late.engine.play(day, null); late.engine.autoStart = false; late.sec(12); if (late.status == EngineStatus.PLAYING) late.engine.pause()
        late.skip(60); assertEquals(EngineStatus.WAITING, late.status); late.now = at("2026-05-05T09:00:01"); late.sec(2); assertEquals(EngineStatus.WAITING, late.status)
        // Music without hours rests as long as somebody wants.
        val e = Sim(at("2026-05-04T17:00")); e.engine.play(endless, null); e.sec(5); e.engine.pause(); e.skip(86_400); assertEquals(EngineStatus.PAUSED, e.status)
    }

    /** A fader is moved in the pause, and the state is saved with it. A stop counts from when somebody stops. */
    @Test fun `what is saved in a pause is as old as the pause`() {
        for (source in listOf(day, endless)) {
            val s = Sim(at("2026-05-04T17:00")); s.engine.play(source, null); s.sec(5); s.engine.pause(); val since = s.now
            s.now = at("2026-05-05T07:50"); s.engine.setVolume(.4f); val saved = s.engine.snapshot()!!; assertEquals(since, saved.savedAt); assertEquals(.4f, saved.volume, 0f)
            s.engine.stop(); assertEquals(s.now, s.engine.snapshot()!!.savedAt)
        }
    }

    /** A phone in a pocket looks at the timer only when the alarm of the next morning wakes it. */
    @Test fun `a sleep timer that ran out during a pause does not make that pause one of today`() {
        val s = Sim(at("2026-05-04T16:00")); s.engine.play(day, null); s.engine.setSleepTimer(Duration.ofHours(1)); s.sec(60); s.engine.pause(); s.sec(5)
        s.now = at("2026-05-05T09:00"); s.steady += 17 * 3_600_000L; s.engine.tick(); s.sec(5); assertEquals(EngineStatus.PLAYING, s.status)
    }

    @Test fun `a program that was not to start by itself opens again once it may`() {
        val s = Sim(at("2026-05-04T17:59:00")); s.engine.play(day, null); s.engine.autoStart = false; s.sec(90); assertEquals(EngineStatus.WAITING, s.status)
        s.now = at("2026-05-05T09:00"); s.engine.tick(); assertEquals(EngineStatus.WAITING, s.status); s.engine.autoStart = true; s.engine.tick(); s.sec(5); assertEquals(EngineStatus.PLAYING, s.status)
    }

    @Test fun `another app that has taken over keeps the sound when a speaker goes and comes back`() {
        for (order in listOf(listOf(AudioEvent.TAKEN_OVER, AudioEvent.OUTPUT_LOST), listOf(AudioEvent.OUTPUT_LOST, AudioEvent.TAKEN_OVER))) {
            val s = Sim(at("2026-05-04T12:00")); s.engine.play(endless, null); s.sec(5); order.forEach { s.engine.onAudio(it); s.sec(5) }
            assertEquals("$order", PauseCause.TAKEN_OVER, s.pause); assertEquals("a restart does not start it either", SessionStatus.PAUSED_BY_USER, s.engine.snapshot()!!.status)
            s.engine.onOutputReturned(); s.sec(5); assertEquals("$order", EngineStatus.PAUSED, s.status); s.engine.resume(); s.sec(2); assertEquals(EngineStatus.PLAYING, s.status)
        }
        val s = Sim(at("2026-05-04T12:00")); s.engine.play(endless, null); s.sec(5); s.engine.onAudio(AudioEvent.OUTPUT_LOST); s.sec(5); assertEquals(PauseCause.OUTPUT_LOST, s.pause)
        s.engine.onOutputReturned(); s.sec(2); assertEquals(EngineStatus.PLAYING, s.status)
    }

    /** Many speakers go and come back when the phone rings. */
    @Test fun `a speaker that comes back during a call does not bring the music into the call`() {
        for (order in listOf(listOf(AudioEvent.INTERRUPT, AudioEvent.OUTPUT_LOST), listOf(AudioEvent.OUTPUT_LOST, AudioEvent.INTERRUPT))) for (source in listOf(endless, day)) {
            val s = Sim(at("2026-05-04T12:00")); s.engine.play(source, null); s.sec(5); order.forEach { s.engine.onAudio(it); s.sec(5) }; assertEquals("$order", PauseCause.OUTPUT_LOST, s.pause)
            s.engine.onOutputReturned(); s.sec(5); assertFalse("$order", s.engine.isSounding); assertEquals("$order", PauseCause.INTERRUPTED, s.pause)
            s.engine.onAudio(AudioEvent.REGAINED); s.sec(2); assertEquals("$order", EngineStatus.PLAYING, s.status)
            // The other way round: the call ends first.
            order.forEach { s.engine.onAudio(it); s.sec(5) }; s.engine.onAudio(AudioEvent.REGAINED); s.sec(5); assertEquals("$order", PauseCause.OUTPUT_LOST, s.pause)
            s.engine.onOutputReturned(); s.sec(2); assertEquals("$order", EngineStatus.PLAYING, s.status)
            // Whoever wants music in a call has it.
            s.engine.onAudio(AudioEvent.INTERRUPT); s.sec(5); s.engine.resume(); s.sec(2); assertEquals(EngineStatus.PLAYING, s.status)
        }
    }

    @Test fun `a sleep timer that ran out during a pause does not end what is started after it`() {
        for (source in listOf(endless, day)) for (act in listOf<(SessionEngine) -> Unit>({ it.resume() }, { it.next() })) {
            val s = Sim(at("2026-05-04T12:00")); s.engine.play(source, null); s.engine.setSleepTimer(Duration.ofMinutes(30)); s.sec(5); s.engine.pause()
            // Nobody looks at music that rests.
            s.now = s.now.plusSeconds(3600); s.steady += 3_600_000
            act(s.engine); s.sec(120); assertEquals(EngineStatus.PLAYING, s.status); assertNull(s.engine.state().sleepEndsAt); assertTrue("${s.silent}", s.engine.gains.at(s.steady) > .9f)
        }
    }
}
