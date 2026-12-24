package com.storescore.engine.session

import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PartMix
import com.storescore.engine.model.Rng
import com.storescore.engine.model.Role
import org.junit.Assert.*
import org.junit.Test
import java.time.Duration
import java.time.Instant

class RecoveryTest {
    private val week = SessionSource.Week(shopWeek)
    private val automatic = RestartReason.values().filter { it != RestartReason.USER_OPENED_APP }

    /** Plays [source] from [start] and is killed at [killed]. */
    private fun snapshot(source: SessionSource, start: String, killed: String, status: SessionStatus = SessionStatus.PLAYING): SessionSnapshot {
        val frame = Duration.between(at(start), at(killed)).seconds * SR
        val track = planner.plan(source, at(start), JLM).trackAt(frame)!!
        return SessionSnapshot(source, at(start), track, frame - track.startFrame, at(killed), status)
    }

    private fun decide(s: SessionSnapshot, now: String, reason: RestartReason = RestartReason.CRASH) = Recovery.decide(s, at(now), reason, JLM)

    @Test fun `short interruption continues the same track and still meets the block`() {
        for (reason in RestartReason.values()) for (sec in 0 until 3600 step 97) {
            val killed = at("2026-01-05T11:00").plusSeconds(sec.toLong())
            val frame = Duration.between(at("2026-01-05T09:00"), killed).seconds * SR
            val track = planner.plan(week, at("2026-01-05T09:00"), JLM).trackAt(frame)!!
            val s = SessionSnapshot(week, at("2026-01-05T09:00"), track, frame - track.startFrame, killed)
            val now = killed.plusSeconds(40)
            val d = Recovery.decide(s, now, reason, JLM)
            val noon = at("2026-01-05T12:00")
            if (now >= noon) { assertEquals(RecoveryDecision.Rejoin(now), d); continue }
            if (d is RecoveryDecision.Rejoin) { assertTrue(track.playFrames - s.positionFrames < 30 * SR); continue }
            d as RecoveryDecision.Resume
            assertEquals(s.positionFrames, d.positionFrames)
            assertEquals(track.request, d.track.request)
            assertTrue(d.track.playFrames <= track.playFrames)
            assertTrue(d.continueAt!! <= noon)
            val heard = d.track.playFrames - d.track.crossfadeOutFrames - d.positionFrames
            assertEquals(heard.toDouble() / SR, Duration.between(now, d.continueAt).toMillis() / 1000.0, .002)
            assertNotNull(planner.plan(week, d.continueAt!!, JLM, d.track.crossfadeOutFrames).trackAt(0))
        }
    }

    /** Where the piece before has nothing left to play, the player begins a block up to 20 seconds before its hour. And the last piece of a block goes on for some after it. */
    @Test fun `a block that began early is not cut off at its hour, and one that is over is not taken up again`() {
        val anchor = at("2026-01-05T09:00"); val noon = at("2026-01-05T12:00"); val plan = planner.plan(week, anchor, JLM); val hour = Duration.between(anchor, noon).seconds * SR
        val first = plan.trackAt(hour)!!; val last = plan.trackAt(hour - 1)!!; assertEquals("noon" to "morning", first.blockId to last.blockId)
        for (early in listOf(4L, 11L, 20L)) {
            val s = SessionSnapshot(week, anchor, first, SR, noon.minusSeconds(early)); val now = noon.minusSeconds(early - 2)
            val d = Recovery.decide(s, now, RestartReason.CRASH, JLM) as RecoveryDecision.Resume
            assertEquals(first.playFrames, d.track.playFrames); assertEquals(SR, d.positionFrames)
            assertEquals(now.plusSeconds((first.playFrames - first.crossfadeOutFrames) / SR - 1), d.continueAt)
        }
        assertTrue(last.startFrame + last.playFrames > hour + 2 * SR)
        val over = SessionSnapshot(week, anchor, last, hour + SR - last.startFrame, noon.plusSeconds(1))
        assertEquals(RecoveryDecision.Rejoin(noon.plusSeconds(2)), decide(over, "2026-01-05T12:00:02"))
    }

    @Test fun `long interruption rejoins the schedule`() {
        val s = snapshot(week, "2026-01-05T09:00", "2026-01-05T10:00")
        assertEquals(RecoveryDecision.Rejoin(at("2026-01-05T10:10")), decide(s, "2026-01-05T10:10"))
        assertEquals(RecoveryDecision.Rejoin(at("2026-01-05T15:00")), decide(s, "2026-01-05T15:00", RestartReason.BOOT))
        assertEquals(RecoveryDecision.Rejoin(at("2026-01-05T15:00")), decide(s, "2026-01-05T15:00", RestartReason.USER_OPENED_APP))
        assertEquals(RecoveryDecision.Silent(SilentReason.CLOSED, at("2026-01-06T09:00"), false), decide(s, "2026-01-05T20:00"))
        // Next morning, alarm or late reboot.
        for (r in automatic) assertEquals(RecoveryDecision.Rejoin(at("2026-01-06T09:30")), decide(s, "2026-01-06T09:30", r))
        assertTrue(decide(s, "2026-01-06T09:30", RestartReason.USER_OPENED_APP) is RecoveryDecision.Silent)
    }

    @Test fun `a pause holds until the next opening`() {
        for ((status, why) in listOf(SessionStatus.PAUSED_BY_USER to SilentReason.PAUSED_BY_USER, SessionStatus.STOPPED_BY_USER to SilentReason.STOPPED_BY_USER)) {
            val s = snapshot(week, "2026-01-05T09:00", "2026-01-05T10:00", status)
            for (reason in RestartReason.values()) for (now in listOf("2026-01-05T10:01", "2026-01-05T12:00", "2026-01-05T19:59"))
                assertEquals(RecoveryDecision.Silent(why, at("2026-01-06T09:00"), true), decide(s, now, reason))
            assertEquals(RecoveryDecision.Rejoin(at("2026-01-06T09:00")), decide(s, "2026-01-06T09:00", RestartReason.SCHEDULED_OPENING))
            assertEquals(why, (decide(s, "2026-01-06T09:00", RestartReason.USER_OPENED_APP) as RecoveryDecision.Silent).reason)
            val manual = s.copy(autoStart = false)
            assertEquals(why, (decide(manual, "2026-01-06T09:00", RestartReason.SCHEDULED_OPENING) as RecoveryDecision.Silent).reason)
            // Unscheduled music never comes back from a pause.
            val e = snapshot(SessionSource.Endless(preset("x")), "2026-01-05T09:00", "2026-01-05T10:00", status)
            for (reason in RestartReason.values()) for (now in listOf("2026-01-05T10:01", "2026-01-06T09:00"))
                assertEquals(RecoveryDecision.Silent(why, null, true), decide(e, now, reason))
        }
    }

    @Test fun `a pause in a shop that never closes has no next opening`() {
        val always = SessionSource.Day(day(block("a", "00:00"), close = "00:00", nextDay = true))
        val s = snapshot(always, "2026-01-05T09:00", "2026-01-05T10:00", SessionStatus.PAUSED_BY_USER)
        assertEquals(RecoveryDecision.Silent(SilentReason.PAUSED_BY_USER, null, true), decide(s, "2026-01-08T10:00"))
    }

    @Test fun `sleep timer`() {
        val s = snapshot(week, "2026-01-05T09:00", "2026-01-05T10:00").copy(sleepTimer = SleepTimer(at("2026-01-05T10:05")))
        assertTrue(decide(s, "2026-01-05T10:04") is RecoveryDecision.Resume)
        assertEquals(SilentReason.SLEEP_TIMER, (decide(s, "2026-01-05T10:05") as RecoveryDecision.Silent).reason)
        assertEquals(RecoveryDecision.Rejoin(at("2026-01-06T09:00")), decide(s, "2026-01-06T09:00"))
    }

    @Test fun `unscheduled sessions`() {
        val s = snapshot(SessionSource.Endless(preset("x")), "2026-01-05T09:00", "2026-01-05T10:00")
        val expected = RecoveryDecision.Resume(s.track!!, s.positionFrames, null)
        assertEquals(expected, decide(s, "2026-01-05T10:01"))
        assertEquals(expected, decide(s, "2026-01-05T11:30", RestartReason.BOOT))
        assertEquals("clock set back", expected, decide(s, "2026-01-05T07:00"))
        assertEquals(RecoveryDecision.Silent(SilentReason.TOO_LONG_AGO, null, true), decide(s, "2026-01-06T03:00", RestartReason.BOOT))
        val list = SessionSource.OfPlaylist(playlist(saved("a", 100)))
        val over = snapshot(list, "2026-01-05T09:00", "2026-01-05T09:01").copy(positionFrames = 100 * SR)
        assertEquals(RecoveryDecision.Silent(SilentReason.FINISHED, null, false), decide(over, "2026-01-05T09:02"))
        assertEquals(SilentReason.FINISHED, (decide(over.copy(track = null), "2026-01-05T09:02") as RecoveryDecision.Silent).reason)
    }

    @Test fun `started before opening, restarted before and after it`() {
        val s = SessionSnapshot(week, at("2026-01-05T08:00"), savedAt = at("2026-01-05T08:10"))
        assertEquals(RecoveryDecision.Silent(SilentReason.CLOSED, at("2026-01-05T09:00"), false), decide(s, "2026-01-05T08:30", RestartReason.BOOT))
        assertEquals(RecoveryDecision.Rejoin(at("2026-01-05T09:05")), decide(s, "2026-01-05T09:05", RestartReason.BOOT))
    }

    @Test fun `never throws and never wakes a paused session within its opening`() {
        val r = Rng(5)
        repeat(1500) {
            val source = Random.source(r)
            val anchor = Random.instant(r)
            val frame = (r.nextDouble() * 5 * 3600 * SR).toLong()
            val track = planner.plan(source, anchor, JLM).trackAt(frame)
            val saved = anchor.plusSeconds(frame / SR)
            val s = SessionSnapshot(source, anchor, track, track?.let { frame - it.startFrame } ?: 0, saved, r.pick(SessionStatus.values().toList()),
                autoStart = r.chance(.8f))
            val now = when (r.nextInt(10)) { 0 -> Instant.MIN; 1 -> Instant.MAX; in 2..5 -> saved.plusSeconds(r.range(-300, 900).toLong()); else -> Random.instant(r) }
            when (val d = Recovery.decide(s, now, r.pick(RestartReason.values().toList()), JLM)) {
                is RecoveryDecision.Resume -> {
                    assertEquals(SessionStatus.PLAYING, s.status)
                    assertTrue(d.positionFrames in 0..d.track.playFrames)
                }
                is RecoveryDecision.Rejoin -> assertEquals(PlayState.PLAYING, Resolver.resolve(source, anchor, now, JLM).state)
                is RecoveryDecision.Silent -> Unit
            }
        }
    }

    @Test fun `snapshot survives a round trip`() {
        val r = Rng(8)
        repeat(300) {
            val source = Random.source(r)
            val anchor = Random.instant(r)
            val s = SessionSnapshot(
                source, anchor, planner.plan(source, anchor, JLM).trackAt(0), r.nextInt(1000).toLong(), anchor.plusMillis(1234),
                mixer = MixerState().with(Role.LEAD, PartMix("oud", .7f, solo = true)), levelerState = "{\"a\":[1,2]}", volume = .4f,
                ducking = Ducking.reduce(DuckState(), AudioEvent.DUCK, 5), sleepTimer = SleepTimer(anchor),
            )
            assertEquals(s, SessionSnapshot.decode(s.encode()))
        }
    }

    @Test fun `decoding tolerates the future and the damaged`() {
        val text = SessionCodec.encode(Playlist.serializer(), playlist(style("a"), saved("b", 100)))
        val future = text.replaceFirst("\"schema\":1", "\"schema\":9,\"extra\":{}").replaceFirst("\"name\"", "\"mood\":[1],\"name\"")
            .replaceFirst("\"items\":[", "\"items\":[{\"type\":\"hologram\",\"id\":\"z\"},").replaceFirst("\"repeat\":\"OFF\"", "\"repeat\":\"SOMETIMES\"")
        assertNotEquals(text, future)
        assertEquals(playlist(style("a"), saved("b", 100)), SessionCodec.decode(Playlist.serializer(), future))
        assertEquals(Playlist("p", "n"), SessionCodec.decode(Playlist.serializer(), """{"data":{"id":"p","name":"n"}}"""))
        for (bad in listOf("", "null", "{", "[]", text.dropLast(9), """{"schema":1,"data":{}}""")) {
            assertNull(SessionCodec.decode(Playlist.serializer(), bad))
            assertNull(SessionSnapshot.decode(bad))
        }
        assertEquals(shopWeek, SessionCodec.decode(WeekProgram.serializer(), SessionCodec.encode(WeekProgram.serializer(), shopWeek)))
    }

    @Test fun `sleep timer fades to zero`() {
        val now = at("2026-01-05T10:00")
        val s = SleepTimer.after(now, Duration.ofMinutes(30))
        assertEquals(1f, s.gain(now), 0f)
        assertEquals(.5f, s.gain(s.endsAt.minusSeconds(15)), 1e-4f)
        assertEquals(0f, s.gain(s.endsAt), 0f)
        assertTrue(s.expired(s.endsAt))
        assertFalse(s.extend(Duration.ofMinutes(5)).expired(s.endsAt))
        assertEquals(0f, s.gain(Instant.MAX), 0f)
    }

    @Test fun `ducking`() {
        var s = Ducking.reduce(DuckState(), AudioEvent.DUCK, 1000)
        assertEquals(0f, Ducking.gainDb(s, 1000), 0f)
        assertEquals(Ducking.APP_DB, Ducking.gainDb(s, 1250), 0f)
        val half = Ducking.gainDb(s, 1125)
        s = Ducking.reduce(s, AudioEvent.REGAINED, 1125)
        assertEquals("no jump", half, Ducking.gainDb(s, 1125), 1e-4f)
        assertEquals(0f, Ducking.gainDb(s, 9999), 0f)

        val call = Ducking.reduce(DuckState(), AudioEvent.INTERRUPT, 0)
        assertTrue(call.paused)
        assertFalse(Ducking.reduce(call, AudioEvent.REGAINED, 1).paused)
        for (e in listOf(AudioEvent.TAKEN_OVER, AudioEvent.OUTPUT_LOST)) {
            val lost = Ducking.reduce(call, e, 1)
            assertTrue(Ducking.reduce(Ducking.reduce(lost, AudioEvent.INTERRUPT, 2), AudioEvent.REGAINED, 3).paused)
            assertFalse(Ducking.reduce(lost, AudioEvent.USER_PLAY, 3).paused)
        }
        val both = Ducking.reduce(Ducking.reduce(DuckState(), AudioEvent.USER_DUCK, 0), AudioEvent.DUCK, 0)
        assertEquals(Ducking.USER_DB, Ducking.reduce(both, AudioEvent.REGAINED, 5).targetDb, 0f)
    }
}
