package com.storescore.engine.session

import com.storescore.engine.model.Rng
import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

class ProgramTest {
    private fun resolve(s: SessionSource, now: String) = Resolver.resolve(s, Instant.EPOCH, at(now), JLM)
    private val week = SessionSource.Week(shopWeek)

    @Test fun `normal day`() {
        val r = resolve(week, "2026-01-05T10:37") // Monday
        assertEquals(PlayState.PLAYING, r.state)
        assertEquals("morning", r.current!!.blockId)
        assertEquals(Duration.ofMinutes(97), r.position)
        assertEquals("noon", r.next!!.blockId)
        assertEquals(at("2026-01-05T12:00"), r.nextChange)
        assertEquals(at("2026-01-05T20:00"), r.endsAt)
        assertEquals(at("2026-01-06T09:00"), r.nextOpening)
        assertEquals("noon", resolve(week, "2026-01-05T12:00").current!!.blockId)
        assertNull(resolve(week, "2026-01-05T19:00").next)
    }

    @Test fun `short friday, closed saturday`() {
        assertEquals(at("2026-01-09T14:00"), resolve(week, "2026-01-09T13:00").endsAt)
        for (now in listOf("2026-01-09T14:00", "2026-01-10T12:00", "2026-01-11T08:59")) {
            val r = resolve(week, now)
            assertEquals(PlayState.CLOSED, r.state)
            assertEquals(at("2026-01-11T09:00"), r.nextOpening)
            assertEquals("morning", r.next!!.blockId)
        }
    }

    @Test fun `holidays`() {
        val special = friday.copy(id = "special")
        val w = Edit.putException(
            Edit.putException(shopWeek, DateException("h", "Passover", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 8))),
            DateException("m", "Midweek", LocalDate.of(2026, 4, 6), LocalDate.of(2026, 4, 6), special),
        )
        val s = SessionSource.Week(w)
        assertEquals(at("2026-04-06T08:30"), resolve(s, "2026-04-01T10:00").nextOpening)
        assertEquals("friday", resolve(s, "2026-04-06T10:00").current!!.blockId)
        assertEquals(at("2026-04-09T09:00"), resolve(s, "2026-04-06T15:00").nextOpening)
        assertEquals(listOf(Problem.ExceptionsOverlap("h", "m")), Validation.check(w))
    }

    @Test fun `bar open past midnight`() {
        val s = SessionSource.Day(bar)
        assertEquals("late", resolve(s, "2026-01-06T00:10").current!!.blockId)
        assertEquals("after", resolve(s, "2026-01-06T01:59").current!!.blockId)
        assertEquals(at("2026-01-06T02:00"), resolve(s, "2026-01-05T18:00").endsAt)
        assertEquals(PlayState.CLOSED, resolve(s, "2026-01-06T02:00").state)
        assertEquals(at("2026-01-06T18:00"), resolve(s, "2026-01-06T02:00").nextOpening)
        assertEquals(emptyList<Problem>(), Validation.check(bar))
        assertEquals(bar, Edit.setClosing(bar.copy(closesNextDay = false), t("02:00")))
        assertFalse(Edit.setClosing(bar, t("23:30")).closesNextDay)
    }

    @Test fun `clock changes in Israel`() {
        // Friday 27 March 2026: 02:00 becomes 03:00, so the bar night is an hour shorter.
        val s = SessionSource.Day(bar)
        val spring = resolve(s, "2026-03-26T18:00")
        assertEquals(Duration.ofHours(8), Duration.between(at("2026-03-26T18:00"), spring.endsAt))
        val lateBar = day(block("a", "18:00"), block("b", "02:15", nextDay = true), block("c", "02:45", nextDay = true),
            block("d", "03:00", nextDay = true), close = "05:00", nextDay = true)
        // 02:15 to 03:00 does not exist that night: only the block in force after the change is played, and the order survives.
        val r = Resolver.resolve(SessionSource.Day(lateBar), Instant.EPOCH, at("2026-03-26T23:00"), JLM)
        assertEquals("d", r.next!!.blockId)
        assertEquals(at("2026-03-27T03:00"), r.nextChange)
        assertEquals(Duration.ofHours(10), Duration.between(at("2026-03-26T18:00"), r.endsAt))
        // Sunday 25 October 2026: 02:00 becomes 01:00. Closing at 01:30 means the first 01:30.
        val early = SessionSource.Day(day(block("a", "18:00"), close = "01:30", nextDay = true))
        assertEquals(Duration.ofMinutes(450), Duration.between(at("2026-10-24T18:00"), resolve(early, "2026-10-24T18:00").endsAt))
        assertEquals(Duration.ofHours(9), Duration.between(at("2026-10-24T18:00"), resolve(s, "2026-10-24T18:00").endsAt))
        // Shop hours stay local.
        assertEquals(Instant.parse("2026-03-26T07:00:00Z"), resolve(week, "2026-03-25T21:00").nextOpening)
        assertEquals(Instant.parse("2026-03-29T06:00:00Z"), resolve(week, "2026-03-28T21:00").nextOpening)
    }

    @Test fun `closing music takes the last minutes`() {
        val d = normalDay.copy(closing = Closing(60, saved("bye", 300), 10))
        val r = resolve(SessionSource.Day(d), "2026-01-05T19:55")
        assertNull(r.current!!.blockId)
        assertEquals(at("2026-01-05T19:50"), r.current!!.start)
        val s = sessions.day(d, LocalDate.of(2026, 1, 5), JLM)!!
        assertTrue(s.tracks.takeLast(2).all { it.track.itemId == "bye" })
        assertEquals("Saved bye", s.tracks.last().title)
    }

    @Test fun `playlists resolve by position`() {
        val p = playlist(saved("a", 100), saved("b", 200))
        val from = at("2026-01-05T09:00")
        fun r(sec: Long, p: Playlist) = Resolver.resolve(SessionSource.OfPlaylist(p), from, from.plusSeconds(sec), JLM)
        fun id(o: OnAir?) = (o?.content as? BlockContent.OfItem)?.item?.id
        assertEquals("a", id(r(93, p).current)); assertEquals("b", id(r(94, p).current)); assertEquals("b", id(r(293, p).current))
        assertEquals(from.plusSeconds(94), r(5, p).nextChange)
        assertEquals("b", id(r(5, p).next))
        assertNull(r(150, p).next)
        assertEquals(from.plusSeconds(294), r(150, p).endsAt)
        assertEquals(PlayState.FINISHED, r(294, p).state)
        assertEquals(PlayState.EMPTY, r(0, playlist()).state)
        assertEquals("a", id(r(-500, p).current))
        assertEquals("a", id(r(150, p.copy(repeat = RepeatRule.ALL)).next))
        assertNull(r(150, p.copy(repeat = RepeatRule.ALL)).endsAt)
    }

    @Test fun `total for every source and instant`() {
        val r = Rng(3)
        val wild = listOf(Instant.MIN, Instant.MAX, Instant.EPOCH)
        repeat(1500) {
            val source = Random.source(r)
            val now = if (r.nextInt(8) == 0) r.pick(wild) else Random.instant(r)
            val res = Resolver.resolve(source, Random.instant(r), now, JLM)
            if (res.state == PlayState.PLAYING) assertNotNull(res.current)
            if (now in wild) return@repeat
            res.nextChange?.let { assertTrue(it > now) }
            res.nextOpening?.let { assertTrue(it > now) }
            if (source.scheduled && res.state == PlayState.PLAYING) {
                val c = res.current!!
                assertTrue(now >= c.start && now < c.end!!)
                assertEquals(res.next, Resolver.resolve(source, now, c.end!!, JLM).current)
                res.endsAt?.let { end ->
                    assertEquals(PlayState.CLOSED, Resolver.resolve(source, now, end, JLM).state)
                    assertEquals(PlayState.PLAYING, Resolver.resolve(source, now, end.minusMillis(1), JLM).state)
                }
            }
        }
        for (i in wild) planner.plan(week, i, JLM).from().take(3).toList()
    }

    @Test fun `problems are found`() {
        fun d(vararg b: Block, close: String = "20:00", next: Boolean = false) = Validation.check(day(*b, close = close, nextDay = next))
        assertEquals(listOf(Problem.NoBlocks("d")), d())
        assertEquals(listOf(Problem.BlocksOverlap("a", "b")), d(block("a", "09:00"), block("b", "09:00")))
        assertEquals(listOf(Problem.EndBeforeStart("d")), d(block("a", "21:00")))
        assertEquals(listOf(Problem.BlockAfterClosing("b")), d(block("a", "09:00"), block("b", "20:00")))
        assertEquals(listOf(Problem.LongerThanADay("d")), d(block("a", "09:00"), close = "10:00", next = true))
        assertEquals(emptyList<Problem>(), d(block("a", "09:00"), close = "09:00", next = true))
        assertEquals(listOf(Problem.ClosingOutOfRange("d")), Validation.check(normalDay.copy(closing = Closing(-1))))
        val clash = WeekProgram("w", "W", mapOf(DayOfWeek.MONDAY to bar, DayOfWeek.TUESDAY to day(block("a", "01:00"), close = "09:00")))
        assertEquals(listOf(Problem.DaysOverlap(DayOfWeek.MONDAY, DayOfWeek.TUESDAY)), Validation.check(clash))
        assertEquals(emptyList<Problem>(), Validation.check(shopWeek))
    }

    @Test fun `duplicate day and templates`() {
        val ids = Ids(4)
        val list = playlist(style("a", ItemLimit.Tracks(3)), id = "shared")
        val monday = normalDay.copy(blocks = listOf(Block("b", t("09:00"), BlockContent.OfPlaylist(list))))
        var w = WeekProgram("w", "W", mapOf(DayOfWeek.MONDAY to monday, DayOfWeek.SUNDAY to normalDay))
        w = Edit.duplicateDay(w, DayOfWeek.MONDAY, setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.SUNDAY), ids)
        assertEquals(monday, w.days[DayOfWeek.MONDAY])
        assertEquals(3, w.days.values.map { it.id }.toSet().size)
        assertEquals(t("09:00"), w.days[DayOfWeek.TUESDAY]!!.blocks.single().start)
        w = Edit.refreshPlaylist(w, list.copy(name = "New name"))
        assertTrue(w.days.values.all { (it.blocks[0].content as BlockContent.OfPlaylist).playlist.name == "New name" })
        w = Edit.duplicateDay(w, DayOfWeek.SATURDAY, setOf(DayOfWeek.MONDAY), ids)
        assertNull(w.days[DayOfWeek.MONDAY])

        val made = Edit.instantiate(Edit.saveAsTemplate(normalDay, "T", ids), "Mine", ids)
        assertFalse(made.template)
        assertNotEquals(normalDay.blocks[0].content.items()[0].seed, made.blocks[0].content.items()[0].seed)
        assertEquals(listOf("noon", "morning", "evening"), Edit.moveBlock(normalDay, "morning", t("13:00")).blocks.map { it.id })
    }
}
