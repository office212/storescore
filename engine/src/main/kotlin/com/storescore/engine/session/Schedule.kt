package com.storescore.engine.session

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** A stretch of one program day with one content. [blockId] is null for closing music. */
internal data class Segment(
    val date: LocalDate,
    val blockId: String?,
    val name: String?,
    val content: BlockContent,
    val start: Instant,
    val end: Instant,
)

/** One opening of the shop, in real time. [joined] means another opening follows without a break, so there is no closing. */
internal data class Window(val start: Instant, val end: Instant, val segments: List<Segment>, val joined: Boolean, val fadeSec: Int)

/** Turns programs, which speak local time, into instants. All daylight saving and midnight questions are settled here. */
internal class Schedule(private val zone: ZoneId, private val programOn: (LocalDate) -> DayProgram?) {

    fun windowAt(t: Instant): Window? {
        val today = dateOf(t)
        // The latest opening wins; two days back covers any overnight program.
        for (back in 0L..2L) window(today.minusDays(back))?.let { if (t >= it.start && t < it.end) return it }
        return null
    }

    fun segmentAt(t: Instant): Segment? = windowAt(t)?.segments?.firstOrNull { t >= it.start && t < it.end }

    /** The next time the shop goes from closed to open, strictly after [t]. */
    fun nextOpening(t: Instant): Instant? {
        val today = dateOf(t)
        for (ahead in -1L..SEARCH_DAYS) {
            val w = window(today.plusDays(ahead)) ?: continue
            if (w.start > t && windowAt(w.start.minusNanos(1)) == null) return w.start
        }
        return null
    }

    /** When the current opening began, looking back no further than [notBefore]. */
    fun openSince(t: Instant, notBefore: Instant): Instant? {
        var start = windowAt(t)?.start ?: return null
        repeat(SEARCH_DAYS.toInt()) {
            if (start <= notBefore) return start
            start = windowAt(start.minusNanos(1))?.start ?: return start
        }
        // A shop that never closes, and a clock years off.
        return notBefore
    }

    /** When the music stops, or null if it is closed now or stays open for more than a week. */
    fun openUntil(t: Instant): Instant? {
        var w = windowAt(t) ?: return null
        repeat(8) { if (!w.joined) return w.end; w = windowAt(w.end) ?: return w.end }
        return null
    }

    fun window(date: LocalDate): Window? {
        val program = programOn(date) ?: return null
        val span = span(date, program) ?: return null
        var end = span.second
        var joined = false
        for (d in 1L..2L) {
            val next = programOn(date.plusDays(d))?.let { span(date.plusDays(d), it) } ?: continue
            if (next.first <= end) { end = next.first; joined = true; break }
        }
        if (end <= span.first) return null

        val starts = program.blocks.sortedBy { it.second }.map { it to instant(date, it.start, it.nextDay) }
        val closing = program.closing
        val closingStart = if (joined || closing.music == null) end
        else end.minusSeconds(closing.musicMinutes.coerceAtLeast(0) * 60L).coerceAtLeast(span.first)
        val segments = ArrayList<Segment>()
        for ((i, s) in starts.withIndex()) {
            val until = minOf(starts.getOrNull(i + 1)?.second ?: end, closingStart)
            if (s.second < until) segments += Segment(date, s.first.id, s.first.name, s.first.content, s.second, until)
        }
        if (closingStart < end) segments += Segment(date, null, null, BlockContent.OfItem(closing.music!!), closingStart, end)
        return Window(span.first, end, segments, joined, if (joined) 0 else closing.fadeSec.coerceIn(0, MAX_CLOSING_FADE_SEC))
    }

    private fun span(date: LocalDate, p: DayProgram): Pair<Instant, Instant>? {
        val first = p.blocks.minByOrNull { it.second } ?: return null
        if (p.closeSecond <= first.second) return null
        return (instant(date, first.start, first.nextDay) to instant(date, p.closesAt, p.closesNextDay)).takeIf { it.first < it.second }
    }

    /**
     * A local time skipped by the spring change means the moment of the change; a repeated one in autumn means its first occurrence.
     * This keeps local order and real order the same, which java.time's own rule (shift by the gap) does not.
     */
    private fun instant(date: LocalDate, time: LocalTime, nextDay: Boolean): Instant {
        val local = LocalDateTime.of(if (nextDay) date.plusDays(1) else date, time)
        val gap = zone.rules.getTransition(local)
        return if (gap != null && gap.isGap) gap.instant else local.atZone(zone).withEarlierOffsetAtOverlap().toInstant()
    }

    private fun dateOf(t: Instant) = t.atZone(zone).toLocalDate()

    companion object {
        private const val SEARCH_DAYS = 800L

        fun of(source: SessionSource, zone: ZoneId): Schedule? = when (source) {
            is SessionSource.Day -> Schedule(zone) { source.program }
            is SessionSource.Week -> Schedule(zone) { source.program.programOn(it) }
            else -> null
        }

        fun singleDay(program: DayProgram, date: LocalDate, zone: ZoneId) = Schedule(zone) { d -> program.takeIf { d == date } }

        private val EARLIEST: Instant = Instant.parse("1900-01-01T00:00:00Z")
        private val LATEST: Instant = Instant.parse("9000-01-01T00:00:00Z")

        /** Keeps calendar arithmetic in range for absurd clocks. */
        fun clamp(t: Instant): Instant = t.coerceIn(EARLIEST, LATEST)
    }
}
