package com.storescore.engine.play

import com.storescore.engine.model.*
import com.storescore.engine.session.*
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration

/** Another place in the piece that is heard, chosen by hand. */
class SeekTest {
    private val nine = at("2026-05-04T09:00")
    private val endless = SessionSource.Endless(PlayItem.Style("e", STYLES[1], 7))
    private fun list(vararg sec: Int) = SessionSource.OfPlaylist(Playlist("p", "P", sec.mapIndexed { i, n -> PlayItem.SavedTrack("i$i", PieceRequest(STYLES[i], i.toLong(), n), "$i") }))
    private fun day(close: String, vararg starts: String) = SessionSource.Day(DayProgram("d", "Day", starts.mapIndexed { i, t -> Block("b$i", t(t), BlockContent.OfItem(PlayItem.Preset("p$i", "x", 100L + i)), name = "$i") }, t(close)))
    private val EngineState.at get() = now!!.positionMs / 1000.0
    private val EngineState.length get() = now!!.durationMs / 1000.0
    private fun Sim.seek(sec: Double) = engine.seek(engine.state().now!!.request, (sec * 1000).toLong())
    private val Sim.at get() = engine.state().at

    @Test fun `the same piece goes on from the place, without a gap, and the next one follows as planned`() {
        val s = Sim(nine, latency = 4410); s.engine.play(endless, null); s.sec(20)
        val a = s.engine.state()
        for (to in listOf(100.0, 5.0, 70.3)) {
            s.seek(to)
            assertEquals("at once, before anything of it is heard", to, s.at, 0.01)
            // Never back to the old place, not even for a moment.
            repeat(30) { s.run(Duration.ofMillis(100)); assertEquals(to + (it + 1) / 10.0, s.at, 0.6) }
            assertEquals(a.now!!.title, s.engine.state().now!!.title); assertEquals(a.next!!.title, s.engine.state().next!!.title)
        }
        s.sec((s.engine.state().length - s.at).toInt() + 2)
        assertEquals(a.next!!.title, s.engine.state().now!!.title); assertEquals(0, s.silent); assertEquals(0, s.problems.size)
    }

    @Test fun `what is heard is the music of that place, with the mixer of the moment`() {
        val s = Sim(nine); s.engine.play(endless, null); s.sec(20)
        val m = MixerState().with(Role.LEAD, PartMix(volume = .5f)); s.engine.setMixer(m); s.sec(3)
        s.fake.rendered.clear(); s.seek(100.0); s.sec(3)
        assertEquals("made once", listOf(Triple(s.engine.state().now!!.request, m, 100L * SAMPLE_RATE)), s.fake.rendered.map { Triple(it.first.copy(mixer = m), it.second, it.third) })
        assertEquals(103.0, s.at, 0.6)
    }

    @Test fun `music that rests stays silent, tells the new place, and goes on there without a second of the old one`() {
        for (call in listOf(false, true)) for (fader in listOf(false, true)) {
            val s = Sim(nine); s.engine.play(endless, null); s.sec(20)
            if (call) s.engine.onAudio(AudioEvent.INTERRUPT) else s.engine.pause()
            // Another mixer makes the music that rests anew.
            if (fader) { s.engine.setMixer(MixerState().with(Role.BASS, PartMix(volume = .5f))); s.sec(1) }
            s.fake.rendered.clear(); s.seek(90.0); s.sec(5); s.seek(60.0); s.engine.setMixer(MixerState().with(Role.BASS, PartMix(volume = .4f))); s.sec(5)
            assertEquals(EngineStatus.PAUSED, s.engine.state().status); assertEquals(60.0, s.at, 0.01); assertEquals(0, s.fake.rendered.size)
            val saved = s.engine.snapshot()!!
            assertEquals(60L * SAMPLE_RATE, saved.positionFrames); assertEquals(if (call) SessionStatus.PLAYING else SessionStatus.PAUSED_BY_USER, saved.status)
            assertEquals("what an owner has to fetch first", 60L * SAMPLE_RATE, s.engine.ifResumed(s.now)!!.position)
            val before = s.engine.generation
            if (call) s.engine.onAudio(AudioEvent.REGAINED) else s.engine.resume()
            assertTrue("nothing of the old place is left", s.engine.generation > before)
            s.sec(5)
            assertEquals(EngineStatus.PLAYING, s.engine.state().status); assertEquals(65.0, s.at, 0.5); assertEquals(listOf(60L * SAMPLE_RATE), s.fake.rendered.map { it.third })
            assertEquals(.4f, s.fake.rendered.last().second.of(Role.BASS).volume, 1e-4f)
        }
    }

    @Test fun `after a stop or a restart the music goes on from the place that was chosen last`() {
        val s = Sim(nine); s.engine.play(endless, null); s.sec(20); s.seek(100.0); val saved = s.engine.snapshot()!!; s.engine.stop(); s.engine.resume(); s.sec(2)
        assertEquals(102.0, s.at, 0.5)
        val again = Sim(nine.plusSeconds(60)); again.engine.restore(saved, RestartReason.CRASH, null); again.sec(2); assertEquals(102.0, again.at, 0.5)
    }

    @Test fun `a place too close to the end is taken as the last one that can be chosen, and the next piece follows`() {
        val s = Sim(nine); s.engine.play(list(60, 73, 86), null); s.sec(5)
        s.seek(1e6); assertEquals(30.0, s.at, 0.01); s.sec(23); assertEquals("0", s.engine.state().now!!.title.en); s.sec(9)
        assertEquals("1", s.engine.state().now!!.title.en); s.seek(-5.0); assertEquals(0.0, s.at, 0.01); s.sec(3); assertEquals(3.0, s.at, 0.6)
        s.sec(80); assertEquals("2", s.engine.state().now!!.title.en); assertEquals(0, s.silent)
        // Not even where the number is absurd.
        for ((ms, to) in listOf(Long.MAX_VALUE to 56.0, Long.MIN_VALUE to 0.0)) { s.engine.seek(s.engine.state().now!!.request, ms); assertEquals(to, s.at, 0.01); s.sec(2) }
        // The end of a list is told anew as well.
        val end = s.engine.state().endsAt!!; s.seek(s.at + 40); assertEquals(40.0, Duration.between(s.engine.state().endsAt, end).toMillis() / 1000.0, 0.2)
        s.sec(80); assertEquals(EngineStatus.IDLE, s.engine.state().status)
    }

    @Test fun `whoever is in the last seconds only gets back`() {
        val s = Sim(nine); s.engine.play(list(100, 90), null); s.sec(80); s.fake.rendered.clear()
        for (to in listOf(80.0, 85.0, 1e6)) { s.seek(to); assertFalse("$to", s.engine.isSeeking) }
        s.sec(2); assertEquals(82.0, s.at, 0.11); assertTrue(s.fake.rendered.none { it.first.seed == 0L })
        s.seek(75.0); assertEquals(70.0, s.at, 0.01); s.sec(3); s.seek(20.0); assertEquals(20.0, s.at, 0.01); s.sec(3); assertEquals(23.0, s.at, 0.6); assertEquals(0, s.silent)
    }

    @Test fun `a slow phone lasts through a jump to the last place`() {
        for (speed in listOf(4.0, 6.0, 12.0)) for (source in listOf(list(200, 200), day("12:00", "09:00"))) {
            val s = Sim(nine); s.speed = speed; s.honest = true; s.engine.play(source, null); s.sec(40); s.silent = 0
            val a = s.engine.state(); s.seek(1e6); s.sec(50); assertNotEquals(a.now!!.title, s.engine.state().now!!.title); assertEquals("$speed times real time", 0, s.silent)
        }
    }

    @Test fun `a place that nobody had heard yet when the music was paused is not forgotten`() {
        for (source in listOf(endless, day("12:00", "09:00"))) for (minutes in listOf(0, 3)) for (wait in listOf(0L, 200L)) for (latency in listOf(0L, 44_100L)) {
            val s = Sim(nine, latency = latency); s.engine.play(source, null); s.sec(20); val a = s.engine.state()
            s.seek(100.0); s.run(Duration.ofMillis(wait)); s.engine.pause(); assertEquals(100.0, s.at, 0.3); s.sec(5); s.skip(60 * minutes)
            assertEquals(100.0, s.at, 0.01); assertEquals(100L * SAMPLE_RATE, s.engine.ifResumed(s.now)!!.position)
            val before = s.engine.generation; s.engine.resume(); assertTrue("nothing of the old place is left", s.engine.generation > before); s.sec(3)
            assertEquals(a.now!!.title, s.engine.state().now!!.title); assertEquals(103.0 - latency / 44_100.0, s.at, 0.5)
        }
    }

    @Test fun `a fader moved during the change leaves the place alone`() {
        for (wait in listOf(0L, 300L, 600L, 900L)) {
            val s = Sim(nine); s.engine.play(endless, null); s.sec(20); s.fake.rendered.clear(); s.seek(100.0); s.run(Duration.ofMillis(wait))
            s.engine.setMixer(MixerState().with(Role.BASS, PartMix(volume = .5f))); s.sec(4)
            assertEquals(104.0 + wait / 1000.0, s.at, 0.7); assertEquals(.5f, s.fake.rendered.last().second.of(Role.BASS).volume, 1e-4f)
            // Made again from where it was, not from the place on.
            assertEquals("$wait", 100.0, s.fake.rendered.last().third / 44_100.0, 1.3); if (wait > 300) assertTrue("${s.fake.rendered.last().third}", s.fake.rendered.last().third > 100L * SAMPLE_RATE + 10_000)
            assertEquals(0, s.silent)
        }
    }

    @Test fun `what is told as ready never flashes to the whole piece`() {
        val s = Sim(nine); s.engine.play(SessionSource.OfPlaylist(Playlist("p", "P", listOf(PlayItem.SavedTrack("i", PieceRequest(STYLES[0], 1, 3600), "x")))), null); s.sec(30)
        for (to in listOf(1800.0, 600.0)) { s.seek(to); repeat(40) { val c = s.engine.state().now!!.composed * 3600.0; assertTrue("$c", c in to - 1..to + 60); s.run(Duration.ofMillis(100)) } }
        s.engine.pause(); s.seek(2400.0); assertEquals(2400.0, s.engine.state().now!!.composed * 3600.0, 1.0)
    }

    @Test fun `only the piece that is meant is moved`() {
        val s = Sim(nine); s.engine.play(endless, null); s.sec(20)
        val before = s.engine.state(); s.engine.seek(before.next!!.request, 100_000); s.sec(1); assertEquals(21.0, s.at, 0.11)
        s.engine.next(); s.sec(12); s.engine.seek(before.now!!.request, 100_000); s.sec(1); assertTrue(s.at < 15)
        // Other music was asked for, and the old one is still heard.
        val old = s.engine.state().now!!.request; s.engine.play(list(60), null); s.engine.seek(old, 90_000); s.sec(8); assertEquals("0", s.engine.state().now!!.title.en)
        s.engine.stop(); s.engine.seek(old, 1000); assertEquals(EngineStatus.IDLE, s.engine.state().status)
    }

    @Test fun `the newest wish counts`() {
        val s = Sim(nine); s.engine.play(endless, null); s.sec(20); val a = s.engine.state()
        // Next, and then the piece that is still heard after all.
        s.engine.next(); s.run(Duration.ofMillis(200)); s.seek(80.0); s.sec(3)
        assertEquals(a.now!!.title, s.engine.state().now!!.title); assertEquals(83.0, s.at, 0.7)
        s.seek(120.0); s.engine.next(); s.sec(8); assertEquals(a.next!!.title, s.engine.state().now!!.title)
        // The same at rest, where nothing is made yet: it is the piece of the place that is left.
        val b = s.engine.state(); s.engine.next(); s.engine.pause(); s.seek(80.0); s.engine.next(); s.sec(8); assertEquals(b.next!!.title, s.engine.state().now!!.title)
        for (i in 0..40) { s.seek(10.0 + i); s.run(Duration.ofMillis(100)) }
        s.sec(2); assertEquals(51.5, s.at, 1.0); assertEquals(0, s.silent)
        assertTrue("one line for each would be too many: ${s.fake.rendered.size}", s.fake.rendered.size < 20)
    }

    @Test fun `what cannot be made leaves the music as it was`() {
        for (source in listOf(endless, day("12:00", "09:00"))) {
            val s = Sim(nine); s.engine.play(source, null); s.sec(20); val a = s.engine.state()
            s.fake.renderFails = { _, at -> at > 100L * SAMPLE_RATE }; s.seek(110.0); assertEquals(110.0, s.at, 0.01); s.fake.renderFails = { _, at -> at in 109L * SAMPLE_RATE..130L * SAMPLE_RATE }
            s.sec(5)
            assertEquals(a.now!!.title, s.engine.state().now!!.title); assertEquals(25.0, s.at, 0.2); assertEquals(1, s.problems.size); assertEquals(0, s.silent)
            assertEquals(a.next!!.title, s.engine.state().next!!.title)
        }
    }

    @Test fun `the owner may first fetch what it needs, and the music goes on meanwhile`() {
        val s = Sim(nine); s.engine.play(list(80, 73), null); s.sec(20); s.fake.rendered.clear()
        val asked = ArrayList<SessionEngine.Start>(); var ready = false; s.may = { asked += it; ready }
        s.seek(30.0); s.sec(3); assertEquals("the place is told, not yet heard", 30.0, s.at, 0.01); assertTrue(s.engine.isSeeking); assertEquals(0, s.fake.rendered.size); assertEquals(0, s.silent)
        assertTrue(asked.size > 5 && asked.all { it.position == 30L * SAMPLE_RATE && it.next == null })
        ready = true; s.sec(2); assertEquals(31.8, s.at, 0.7); assertFalse(s.engine.isSeeking)
        // What cannot be fetched is given up, and the old place counts again.
        ready = false; s.seek(45.0); s.sec(3); s.engine.unseek(); assertEquals(34.8, s.at, 0.7); ready = true; s.sec(3); assertEquals(37.8, s.at, 0.7); assertEquals(0, s.silent)
        s.engine.pause(); s.seek(10.0); s.engine.unseek(); s.engine.resume(); s.sec(1); assertEquals(38.8, s.at, 0.8)
    }

    @Test fun `who fetches for another mixer is told the place that waits, not the one that is still heard`() {
        val s = Sim(nine); s.engine.play(list(150, 160), null); s.sec(20); assertEquals(20.0, s.engine.ifMixed()!!.position / 44100.0, 1.0)
        s.may = { false }; s.seek(90.0); s.sec(2); val told = s.engine.ifMixed()!!; assertEquals(90L * SAMPLE_RATE, told.position)
        val m = MixerState().with(Role.LEAD, PartMix(volume = .5f)); s.fake.rendered.clear(); s.may = { true }; s.engine.setMixer(m); s.sec(1)
        assertEquals("made once, and with it", listOf(Triple(told.request, m, told.position)), s.fake.rendered.toList()); assertEquals(0, s.silent)
    }

    @Test fun `in the last moment of a list the music still goes back`() {
        for (latency in listOf(0L, 44_100L)) {
            val s = Sim(nine, latency = latency); s.engine.play(list(60), null); s.run(Duration.ofMillis(59_500)); s.seek(10.0); s.sec(5)
            assertEquals(EngineStatus.PLAYING, s.engine.state().status); assertEquals(15.0, s.at, 1.7)
        }
    }

    @Test fun `a place right beside the old one makes no echo`() {
        val s = Sim(nine); s.engine.play(endless, null); s.sec(20); s.fake.rendered.clear(); s.seek(20.8); s.seek(19.2); s.sec(1); assertEquals(0, s.fake.rendered.size); assertEquals(21.0, s.at, 0.11)
    }

    @Test fun `many places in a row are never more than three lines of music at once`() {
        val s = Sim(nine, latency = 88_200); s.engine.play(endless, null); s.sec(20); s.fake.rendered.clear(); var most = 0
        repeat(40) { s.seek(20.0 + 3 * it); s.run(Duration.ofMillis(100)); most = maxOf(most, s.engine.linesHeld) }
        s.sec(5); assertTrue("$most", most <= 3); assertTrue("the last one counts: ${s.at}", s.at in 137.1..142.3); assertEquals(0, s.silent)
    }

    @Test fun `who waited until the piece was long over is not brought back to it`() {
        val s = Sim(nine); s.engine.play(list(150, 160, 170), null); s.sec(100); s.may = { false }; s.seek(20.0); s.sec(100); assertEquals("still wanted", 20.0, s.at, 0.01)
        s.sec(40); assertFalse(s.engine.isSeeking); assertEquals("1", s.engine.state().now!!.title.en); assertEquals(0, s.silent)
    }

    // ---- programs ----

    @Test fun `a program goes on at the place, and its blocks still change on time`() {
        // Forward and back, early in a block and shortly before it changes.
        for ((start, to) in listOf("09:12" to 100.0, "09:12" to 3.0, "09:12" to 1e6, "09:16" to 100.0, "09:16" to 1e6, "09:18:40" to 2.0, "09:19:10" to 0.0, "09:19:40" to 1e6)) {
            val s = Sim(at("2026-05-04T$start")); s.engine.play(day("10:00", "09:00", "09:20"), null); s.sec(12)
            val a = s.engine.state(); val name = "$start to $to"
            s.seek(to); val told = s.at; s.sec(4)
            val b = s.engine.state()
            assertEquals(name, a.now!!.title, b.now!!.title); assertEquals(name, told + 4, b.at, 0.7)
            // Right before the change nothing is moved any more.
            assertEquals(name, if (start == "09:19:40") a.at else to.coerceIn(0.0, a.length - 30), told, 0.01)
            s.until { s.engine.state().now!!.blockName == "1" }
            assertEquals("$name: ${s.now}", 0.0, Duration.between(at("2026-05-04T09:20"), s.now).toMillis() / 1000.0, 9.0)
            assertEquals(name, 0, s.silent); assertEquals(name, 0, s.problems.size)
        }
    }

    @Test fun `the length told is that of the piece, wherever its block cuts it`() {
        val s = Sim(at("2026-05-04T09:18")); s.engine.play(day("10:00", "09:00", "09:20"), null); s.sec(40); val a = s.engine.state()
        for (to in listOf(3.0, a.length - 35, 10.0)) { s.seek(to); s.sec(4); val b = s.engine.state(); assertEquals(a.now!!.title, b.now!!.title); assertEquals(a.now!!.durationMs, b.now!!.durationMs); assertEquals(to + 4, b.at, 0.7) }
        assertEquals("the next one is told for the change of block", 0.0, Duration.between(at("2026-05-04T09:20"), s.engine.state().next!!.startsAt).toMillis() / 1000.0, 7.0)
    }

    @Test fun `a program whose recordings take their time gets what was sent for, and its blocks still change on time`() {
        for ((start, to) in listOf("09:12" to 1e6, "09:16" to 1e6, "09:18:40" to 2.0, "09:18:40" to 1e6)) for (seconds in listOf(1, 9, 25, 50)) {
            val s = Sim(at("2026-05-04T$start")); s.engine.play(day("10:00", "09:00", "09:20"), null); s.sec(12); val name = "$start to $to after $seconds s"
            val asked = ArrayList<SessionEngine.Start>(); var ready = false; s.may = { asked += it; ready }
            s.fake.rendered.clear(); s.seek(to); s.sec(seconds); val told = asked.last()
            // Whoever waited until the block was nearly over is not moved any more.
            assertEquals(name, start != "09:18:40" || seconds < 50, s.engine.isSeeking)
            if (s.engine.isSeeking) { s.fake.rendered.clear(); ready = true; s.may = { true }; s.sec(1); assertEquals(name, told.request to told.position, s.fake.rendered.first().let { it.first to it.third }) } else s.may = { true }
            s.until { s.engine.state().now!!.blockName == "1" }
            // Up to twenty seconds early where what is left of the old block is too short for another piece.
            val late = Duration.between(at("2026-05-04T09:20"), s.now).toMillis() / 1000.0; assertTrue("$name: $late", late in (if (to > 100) -21.0 else -9.0)..9.0); assertEquals(name, 0, s.silent)
        }
    }

    @Test fun `around a change of block only the music of the block that is due is moved`() {
        val noon = at("2026-05-04T09:20"); val hours = SessionSource.Week(WeekProgram("w", "W", mapOf(DayOfWeek.MONDAY to day("10:00", "09:00", "09:20").program)))
        for (source in listOf(day("10:00", "09:00", "09:20"), hours)) {
            // The last piece of the morning is still heard for a moment after the hour. It must not come back.
            val s = Sim(at("2026-05-04T09:15")); s.engine.play(source, null)
            s.until { s.now >= noon }
            assertEquals("0", s.engine.state().now!!.blockName); val old = s.engine.state().now!!.request; s.engine.seek(old, 20_000); s.sec(1)
            var n = 0; while (s.engine.state().now!!.blockName == "0" && n++ < 20) s.sec(1); assertTrue("$n s", n < 6); s.sec(10); assertEquals("1", s.engine.state().now!!.blockName); assertEquals(0, s.silent)
            // Nor does it when somebody moves it at rest, and lets it go on after the hour.
            val p = Sim(at("2026-05-04T09:15")); p.engine.play(source, null); p.until { p.now >= noon.minusSeconds(40) }; p.engine.pause(); p.seek(20.0); p.sec(50); p.seek(30.0); p.engine.resume(); p.sec(3); assertEquals("1", p.engine.state().now!!.blockName)
        }
    }

    @Test fun `a block that has begun early goes on at the place and ends with its hour`() {
        // A piece of the morning would begin 16 seconds before the hour. The next block begins there instead.
        val saved = Block("m", t("09:00"), BlockContent.OfPlaylist(Playlist("p", "P", List(3) { PlayItem.SavedTrack("i$it", PieceRequest(STYLES[it], it.toLong(), 230), "$it") }, crossfadeSec = 6)), name = "0")
        val s = Sim(at("2026-05-04T09:16")); s.engine.play(SessionSource.Day(DayProgram("d", "Day", listOf(saved) + day("10:00", "09:00", "09:20", "09:25").program.blocks.drop(1), t("10:00"))), null)
        s.until(300) { s.engine.state().now?.blockName == "1" }
        assertTrue("${s.now}", s.now < at("2026-05-04T09:19:56")); val a = s.engine.state().now!!
        s.fake.rendered.clear(); s.seek(40.0); s.sec(20); assertEquals(a.title, s.engine.state().now!!.title); assertEquals("made once", 1, s.fake.rendered.count { it.first.seed == a.request.seed }); assertEquals(60.0, s.at, 1.0)
        s.until { s.engine.state().now!!.blockName != "1" }; assertEquals("${s.now}", 0.0, Duration.between(at("2026-05-04T09:25"), s.now).toMillis() / 1000.0, 9.0); assertEquals(0, s.silent)
    }

    @Test fun `a pause after a jump does not make the next block late`() {
        for (seconds in listOf(20, 40)) {
            val s = Sim(at("2026-05-04T09:17:30")); s.engine.play(day("10:00", "09:00", "09:20"), null); s.sec(20); s.seek(5.0); s.sec(20); s.engine.pause(); s.sec(seconds); s.engine.resume()
            s.until { s.engine.state().now!!.blockName == "1" }
            assertEquals("${s.now}", 0.0, Duration.between(at("2026-05-04T09:20"), s.now).toMillis() / 1000.0, 9.0)
        }
    }

    @Test fun `the shop still closes on time`() {
        val s = Sim(at("2026-05-04T09:56")); s.engine.play(day("10:00", "09:00"), null); s.sec(20); s.seek(3.0); s.sec(100); s.seek(100.0)
        s.until { s.engine.state().status != EngineStatus.PLAYING }
        assertEquals(EngineStatus.WAITING, s.engine.state().status); assertEquals(0.0, Duration.between(at("2026-05-04T10:00"), s.now).toMillis() / 1000.0, 3.0)
    }

    @Test fun `a place chosen in a pause counts as long as its block lasts`() {
        // Later the same morning, in the block after it, and in the same block of the next day.
        for ((minutes, stays) in listOf(2 to true, 12 to true, 90 to true, 130 to false, 24 * 60 to false)) {
            val s = Sim(nine); s.engine.play(day("12:00", "09:00", "11:00"), null); s.sec(20); val a = s.engine.state()
            s.engine.pause(); s.seek(90.0); s.now = s.now.plusSeconds(minutes * 60L); s.steady += minutes * 60_000L
            val told = s.engine.ifResumed(s.now)!!; s.fake.rendered.clear(); s.engine.resume(s.now); s.sec(3)
            assertEquals("$minutes min: what was foretold is what plays", told.request to told.position, s.fake.rendered.first().let { it.first to it.third })
            if (stays) { assertEquals("$minutes min", a.now!!.title, s.engine.state().now!!.title); assertEquals(93.0, s.at, 0.5) } else assertTrue("$minutes min", s.at < 5)
            assertEquals(if (minutes == 130) "1" else "0", s.engine.state().now!!.blockName)
        }
    }

    @Test fun `a place behind the point where its block would have cut the piece is saved as well`() {
        val s = Sim(at("2026-05-04T09:16")); s.engine.play(day("10:00", "09:00", "09:20"), null); s.sec(140); val a = s.engine.state(); s.seek(1.0); s.sec(5)
        val before = s.engine.snapshot()!!.track!!; assertTrue("its block cuts it", before.playFrames < before.request.durationSec.toLong() * SAMPLE_RATE)
        val to = a.length - 31; assertTrue(to * SAMPLE_RATE > before.playFrames)
        s.seek(to); val saved = s.engine.snapshot()!!
        val again = Sim(s.now.plusSeconds(3)); again.engine.restore(saved, RestartReason.CRASH, null); again.sec(2); assertEquals(a.now!!.title, again.engine.state().now!!.title); assertEquals(to + 2, again.at, 0.5)
        again.until { again.engine.state().now!!.blockName == "1" }; assertEquals("${again.now}", 0.0, Duration.between(at("2026-05-04T09:20"), again.now).toMillis() / 1000.0, 9.0)
    }

    @Test fun `the hour told in a pause is the one at which the next block comes`() {
        for (jump in listOf(false, true)) {
            val s = Sim(at("2026-05-04T09:14")); s.engine.play(day("10:00", "09:00", "09:20"), null); s.until { s.now >= at("2026-05-04T09:16:30") }
            fun told() = Duration.between(at("2026-05-04T09:20"), s.engine.state().next!!.also { assertEquals("1", it.blockName) }.startsAt!!).toMillis() / 1000.0
            assertEquals(0.0, told(), 10.0); s.engine.pause(); if (jump) s.seek(3.0)
            repeat(3) { assertEquals("jump $jump", 0.0, told(), 10.0); s.sec(60) }
            s.engine.resume(); s.sec(3); assertEquals(0.0, told(), 10.0)
        }
    }

    /** The first change leaves little in stock, and the second must not begin before there is enough again. */
    @Test fun `a slow phone lasts through several places in a row`() {
        for (speed in listOf(3.0, 4.0, 6.0)) for (wait in listOf(400L, 800L, 1500L, 3000L)) {
            val s = Sim(nine); s.speed = speed; s.honest = true; s.engine.play(list(300), null); s.sec(40); s.silent = 0
            for (to in listOf(100.0, 20.0, 200.0)) { s.seek(to); s.run(Duration.ofMillis(wait)) }
            s.sec(20); assertEquals("$speed times real time, $wait ms apart", 0, s.silent)
        }
    }

    @Test fun `a place in a program that cannot be made changes nothing later either`() {
        val s = Sim(nine); s.engine.play(day("12:00", "09:00"), null); s.sec(20); val a = s.engine.state()
        s.fake.renderFails = { _, at -> at in 109L * SAMPLE_RATE..130L * SAMPLE_RATE }; s.seek(110.0); s.sec(3); assertEquals(1, s.problems.size); s.fake.renderFails = { _, _ -> false }
        assertEquals("when the shop closes", a.endsAt, s.engine.state().endsAt); assertEquals("what is saved", a.now!!.request, s.engine.snapshot()!!.track!!.request)
        while (s.at < a.length - 20) { val before = s.at; s.sec(10); assertEquals(a.now!!.title, s.engine.state().now!!.title); assertEquals(before + 10, s.at, 0.5) }
        assertEquals(0, s.silent)
    }

    @Test fun `who goes back in the last seconds of a list waits for the recordings`() {
        val s = Sim(nine); s.engine.play(list(60), null); s.sec(57); s.may = { false }; s.seek(10.0); s.sec(6); assertEquals("not over", EngineStatus.PREPARING, s.engine.state().status)
        s.may = { true }; s.sec(3); assertEquals(EngineStatus.PLAYING, s.engine.state().status); assertEquals(13.0, s.at, 1.5)
    }

    @Test fun `next after going back into the old piece is the piece after it`() {
        val s = Sim(nine); s.engine.play(list(200, 210, 220, 230), null); s.sec(20); s.engine.next(); s.run(Duration.ofMillis(200)); s.seek(80.0); s.sec(5)
        assertEquals("0", s.engine.state().now!!.title.en); s.engine.next(); s.sec(10); assertEquals("1", s.engine.state().now!!.title.en)
    }

    /** Where somebody plays the recordings to a browser, the place may still wait for some when the next piece is wanted. */
    @Test fun `next after a place never leads back to the old one, not on the screen and not to the ear`() {
        for (source in listOf(endless, day("20:00", "09:00"))) {
            val s = Sim(nine); s.engine.play(source, null); s.sec(30); s.engine.pause(); s.sec(1); val r = s.engine.state().now!!.request; s.engine.seek(r, 120_000); s.sec(1); s.engine.next(); var old = 0L
            s.listen = { pcm, n -> old += n }; repeat(20) { s.run(Duration.ofMillis(100)); s.engine.state().now?.let { if (it.request == r) assertTrue("${it.positionMs}", it.positionMs >= 119_000) } }
            s.sec(8); assertNotEquals(r, s.engine.state().now!!.request)
            // The music is heard two seconds late, as from a wireless speaker.
            for (ms in listOf(100L, 1000L, 1900L)) {
                val x = Sim(nine, latency = 88200); x.engine.play(source, null); x.sec(20); val p = x.engine.state().now!!.request; x.engine.seek(p, 100_000); x.run(Duration.ofMillis(ms)); x.engine.next()
                repeat(120) { x.run(Duration.ofMillis(100)); x.engine.state().now!!.let { if (it.request == p) assertTrue("$ms: ${it.positionMs}", it.positionMs >= 100_000) } }
                assertNotEquals(p, x.engine.state().now!!.request); assertEquals(0, x.silent)
            }
        }
    }

    /** Close to its hour the next block begins some seconds early, and what was announced for the time until then never comes. */
    @Test fun `what is announced after a small step forward is what comes`() {
        for (step in listOf(0L, 5_000L, 10_000L, 20_000L, 30_000L, 45_000L)) {
            val s = Sim(nine); s.engine.play(day("20:00", "09:00", "09:08"), null); s.sec(2); s.until { s.engine.state().next?.blockName == "1" }; s.sec(20)
            val now = s.engine.state().now!!; if (step > 0) s.engine.seek(now.request, now.positionMs + step); s.sec(8); val told = s.engine.state().next!!.request
            s.until { s.engine.state().now!!.let { it.durationMs - it.positionMs < 14_000 } }; val mixed = s.engine.ifMixed()?.next?.request
            s.until { s.engine.state().now!!.request.seed != now.request.seed }; val came = s.engine.state().now!!.request.seed
            assertEquals("$step", came, told.seed); if (mixed != null) assertEquals("$step", came, mixed.seed)
        }
    }

    @Test fun `next after a place that was never reached is the piece that was announced`() {
        for (paused in listOf(false, true)) {
            val s = Sim(nine, patient = true); s.engine.play(endless, null); s.sec(20); val a = s.engine.state()
            s.engine.next(); s.run(Duration.ofMillis(200)); if (paused) s.engine.pause() else s.may = { false }
            s.engine.seek(a.now!!.request, 80_000); s.run(Duration.ofMillis(300)); assertEquals(a.next!!.title, s.engine.state().next!!.title)
            s.engine.unseek(turn = true); s.may = { true }; s.engine.next(); s.sec(8); assertEquals("paused $paused", a.next!!.title, s.engine.state().now!!.title)
        }
    }

    /** Two places, one right after the other, and the first cannot be made. Then the music goes on where it was, and the screen has to say so. */
    @Test fun `after a place that could not be made the screen shows what is heard`() {
        for (source in listOf(endless, day("20:00", "08:00", "12:00"))) {
            val f = FakeEngine(); var down = false; f.renderFails = { _, at -> down && at > 60L * SAMPLE_RATE }; val s = Sim(nine, f); s.engine.play(source, null); s.sec(20)
            val piece = s.engine.state().now!!.request; down = true; s.engine.seek(piece, 80_000); s.engine.buffer!!.pump(); s.engine.seek(piece, 40_000); down = false
            repeat(12) { s.sec(if (it < 3) 1 else 30); val told = s.engine.state().now!!; val heard = s.engine.snapshot()!!; assertEquals(heard.track!!.request.seed, told.request.seed); assertEquals(heard.positionFrames / 44.1, told.positionMs.toDouble(), 300.0) }
        }
    }

    /** There every start comes some seconds late, and near the end of a piece there is no time to put the clock right as well. */
    @Test fun `a program on a slow device goes on without a gap at a place that was chosen in a pause`() {
        for (speed in listOf(4.0, 5.0, 6.5, 8.0, 12.0)) for (left in listOf(30.0, 33.0, 36.0, 40.0, 45.0, 60.0)) {
            val s = Sim(nine, patient = true); s.speed = speed; s.honest = true; s.engine.play(day("20:00", "08:00", "12:00"), null); s.sec(40)
            s.engine.pause(); s.sec(2); s.seek(s.engine.state().length - left); s.sec(3); s.engine.resume(s.now); s.until { s.engine.state().status == EngineStatus.PLAYING }
            s.silent = 0; s.sec(60); assertEquals("$speed times real time, $left s before the end", 0, s.silent)
        }
    }
}
