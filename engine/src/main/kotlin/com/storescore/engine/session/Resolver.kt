package com.storescore.engine.session

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

enum class PlayState {
    PLAYING,
    /** Outside the program's opening hours. */
    CLOSED,
    /** A playlist without repeat has ended. */
    FINISHED,
    /** There is nothing to play. */
    EMPTY,
}

/** [blockId] and [blockName] are null outside programs; a null [blockId] inside one is the closing music. */
data class OnAir(val content: BlockContent, val blockId: String?, val blockName: String?, val start: Instant, val end: Instant?)

/**
 * @property position how far into [current] we are
 * @property nextChange when the block or playlist item changes, the shop closes, or, when closed, when it opens
 * @property endsAt when the music stops by itself; null if it does not
 * @property nextOpening the next scheduled start after now, for the alarm. Null for unscheduled sessions.
 */
data class Resolution(
    val state: PlayState,
    val current: OnAir? = null,
    val position: Duration = Duration.ZERO,
    val next: OnAir? = null,
    val nextChange: Instant? = null,
    val endsAt: Instant? = null,
    val nextOpening: Instant? = null,
)

/** What should be playing at a given moment. Defined for every source, valid or not, and every instant; never throws. */
object Resolver {
    /** [anchor] is when the session started; programs ignore it. A clock before the anchor counts as the anchor. */
    fun resolve(source: SessionSource, anchor: Instant, now: Instant, zone: ZoneId): Resolution {
        val t = Schedule.clamp(now)
        val schedule = Schedule.of(source, zone)
        return if (schedule != null) program(schedule, t) else sequence(ItemSequence.of(source)!!, Schedule.clamp(anchor), t)
    }

    private fun program(schedule: Schedule, now: Instant): Resolution {
        val opening = schedule.nextOpening(now)
        val here = schedule.segmentAt(now)
            ?: return Resolution(PlayState.CLOSED, next = opening?.let(schedule::segmentAt)?.onAir(), nextChange = opening, nextOpening = opening)
        return Resolution(
            PlayState.PLAYING, here.onAir(), Duration.between(here.start, now),
            schedule.segmentAt(here.end)?.onAir(), here.end, schedule.openUntil(now), opening,
        )
    }

    private fun Segment.onAir() = OnAir(content, blockId, name, start, end)

    private fun sequence(seq: ItemSequence, anchor: Instant, now: Instant): Resolution {
        if (seq.totalSec == 0L) return Resolution(PlayState.EMPTY)
        val elapsed = Duration.between(anchor, now).coerceAtLeast(Duration.ZERO)
        val endsAt = seq.totalSec?.let(anchor::plusSeconds)
        val slot = seq.at(elapsed.seconds) ?: return Resolution(PlayState.FINISHED, endsAt = endsAt)
        fun onAir(s: Slot) = OnAir(
            BlockContent.OfItem(s.item), null, null, anchor.plusSeconds(s.itemStartSec),
            s.itemSpanSec?.let { anchor.plusSeconds(s.itemStartSec + it) },
        )
        val next = slot.nextItemSec?.let(seq::at)
        return Resolution(
            PlayState.PLAYING, onAir(slot), elapsed.minusSeconds(slot.itemStartSec), next?.let(::onAir),
            slot.nextItemSec?.let(anchor::plusSeconds) ?: endsAt, endsAt,
        )
    }
}
