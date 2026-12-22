package com.storescore.engine.session

import com.storescore.engine.model.MAX_CROSSFADE_SEC
import com.storescore.engine.model.MAX_PIECE_SEC
import com.storescore.engine.model.MIN_CROSSFADE_SEC
import com.storescore.engine.model.MIN_PIECE_SEC
import java.time.DayOfWeek

/** Typed so the UI can word them in both languages and point at the right row. */
sealed interface Problem {
    data class EmptyPlaylist(val playlistId: String) : Problem
    data class CrossfadeOutOfRange(val playlistId: String) : Problem
    data class LengthOutOfRange(val itemId: String) : Problem
    /** Everything after an endless item is never heard. */
    data class NeverReached(val itemId: String) : Problem
    data class NoBlocks(val programId: String) : Problem
    data class BlocksOverlap(val firstId: String, val secondId: String) : Problem
    data class EndBeforeStart(val programId: String) : Problem
    data class BlockAfterClosing(val blockId: String) : Problem
    data class LongerThanADay(val programId: String) : Problem
    data class ClosingOutOfRange(val programId: String) : Problem
    /** [day] runs past midnight into the opening of [next]. */
    data class DaysOverlap(val day: DayOfWeek, val next: DayOfWeek) : Problem
    data class ExceptionEndsBeforeItStarts(val exceptionId: String) : Problem
    data class ExceptionsOverlap(val firstId: String, val secondId: String) : Problem
}

object Validation {
    fun check(p: Playlist): List<Problem> = buildList {
        if (p.items.isEmpty()) add(Problem.EmptyPlaylist(p.id))
        if (p.crossfadeSec !in MIN_CROSSFADE_SEC.toInt()..MAX_CROSSFADE_SEC.toInt()) add(Problem.CrossfadeOutOfRange(p.id))
        for (item in p.items) addAll(check(item))
        val endless = p.items.indexOfFirst { it is PlayItem.Generated && it.limit == ItemLimit.Endless }
        if (endless >= 0 && p.repeat != RepeatRule.ONE) {
            // With shuffle any item may land behind the endless one, so all the others are affected.
            val lost = if (p.shuffle) p.items.filterIndexed { i, _ -> i != endless } else p.items.drop(endless + 1)
            for (item in lost) add(Problem.NeverReached(item.id))
        }
    }

    fun check(item: PlayItem): List<Problem> {
        val ok = when (item) {
            is PlayItem.Fixed -> item.request.durationSec in MIN_PIECE_SEC..MAX_PIECE_SEC
            is PlayItem.Generated -> when (val l = item.limit) {
                is ItemLimit.Minutes -> l.minutes in 1..MAX_ITEM_MINUTES
                is ItemLimit.Tracks -> l.count in 1..MAX_ITEM_TRACKS
                ItemLimit.Endless -> true
            }
        }
        return if (ok) emptyList() else listOf(Problem.LengthOutOfRange(item.id))
    }

    fun check(d: DayProgram): List<Problem> = buildList {
        for (b in d.blocks) when (val c = b.content) {
            is BlockContent.OfItem -> addAll(check(c.item))
            is BlockContent.OfPlaylist -> addAll(check(c.playlist))
        }
        d.closing.music?.let { addAll(check(it)) }
        if (d.closing.fadeSec !in 0..MAX_CLOSING_FADE_SEC || d.closing.musicMinutes !in 1..120) add(Problem.ClosingOutOfRange(d.id))
        if (d.blocks.isEmpty()) { add(Problem.NoBlocks(d.id)); return@buildList }

        val sorted = d.blocks.sortedBy { it.second }
        for ((a, b) in sorted.zipWithNext()) if (a.second == b.second) add(Problem.BlocksOverlap(a.id, b.id))
        val open = sorted.first().second
        if (d.closeSecond <= open) add(Problem.EndBeforeStart(d.id))
        else {
            for (b in sorted) if (b.second >= d.closeSecond) add(Problem.BlockAfterClosing(b.id))
            if (d.closeSecond - open > 86_400) add(Problem.LongerThanADay(d.id))
        }
    }

    fun check(w: WeekProgram): List<Problem> = buildList {
        for (day in DayOfWeek.values()) {
            val today = w.days[day] ?: continue
            addAll(check(today))
            val tomorrow = w.days[day.plus(1)] ?: continue
            val opening = tomorrow.blocks.minOfOrNull { it.second } ?: continue
            if (today.closeSecond - 86_400 > opening) add(Problem.DaysOverlap(day, day.plus(1)))
        }
        for ((i, e) in w.exceptions.withIndex()) {
            if (e.to.isBefore(e.from)) add(Problem.ExceptionEndsBeforeItStarts(e.id))
            e.program?.let { addAll(check(it)) }
            for (later in w.exceptions.drop(i + 1))
                if (!later.from.isAfter(e.to) && !e.from.isAfter(later.to)) add(Problem.ExceptionsOverlap(e.id, later.id))
        }
    }
}
