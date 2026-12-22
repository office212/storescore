package com.storescore.app.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.storescore.app.R
import com.storescore.app.core.AppGraph
import com.storescore.app.ui.components.DayStrip
import com.storescore.app.ui.components.TimeBlock
import com.storescore.app.ui.components.TimeText
import com.storescore.app.ui.components.is24Hour
import com.storescore.engine.catalog.DayTemplate
import com.storescore.engine.model.L10n
import com.storescore.engine.session.*
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

/** Minutes after midnight of the program's own date; above 1440 means the night after it. */
val Block.minute: Int get() = start.minuteOfDay + if (nextDay) 1440 else 0
val DayProgram.openMinute: Int get() = blocks.minOfOrNull { it.minute } ?: 0
val DayProgram.closeMinute: Int get() = closesAt.minuteOfDay + if (closesNextDay) 1440 else 0

internal fun timeOf(minute: Int): LocalTime = LocalTime.of(Math.floorMod(minute, 1440) / 60, minute % 60)

val WEEK_TITLE = L10n("Day program", "תוכנית יומית")

fun AppGraph.startWeek(w: WeekProgram) = player.play(SessionSource.Week(w), WEEK_TITLE)

/** This day of the template, or null when the shop is closed on it. */
fun DayTemplate.program(day: DayOfWeek, he: Boolean): DayProgram? {
    val close = week.closingMinute(day, this) ?: return null
    return DayProgram(
        fresh.id(), name.get(he),
        slots.filter { it.startMinute < close }.map { Block(fresh.id(), timeOf(it.startMinute), BlockContent.OfItem(PlayItem.Preset(fresh.id(), it.presetId, fresh.seed())), it.startMinute >= 1440) },
        timeOf(close), close >= 1440,
    )
}

fun DayTemplate.week(he: Boolean) = WeekProgram(fresh.id(), name.get(he), DayOfWeek.entries.mapNotNull { d -> program(d, he)?.let { d to it } }.toMap())

/** The day as the timeline draws it, closing music included. */
fun DayProgram.timeBlocks(he: Boolean, closingTitle: String, playlistText: String): List<TimeBlock> {
    val sorted = blocks.sortedBy { it.minute }; val close = closeMinute
    val music = closing.music
    val quiet = if (music == null) close else maxOf(close - closing.musicMinutes, openMinute)
    return sorted.mapIndexedNotNull { i, b ->
        val end = minOf(sorted.getOrNull(i + 1)?.minute ?: close, quiet)
        if (end <= b.minute) return@mapIndexedNotNull null
        val content = b.content; val name = content.name(he)
        val about = when (content) {
            is BlockContent.OfPlaylist -> playlistText
            is BlockContent.OfItem -> (content.item as? PlayItem.Preset)?.let { com.storescore.engine.catalog.Presets.find(it.presetId)?.description?.get(he) } ?: ""
        }
        TimeBlock(b.id, b.minute, end, b.name?.takeIf { it.isNotBlank() } ?: name, if (b.name.isNullOrBlank()) about else name, content.cover())
    } + listOfNotNull(music?.takeIf { quiet < close }?.let { TimeBlock(CLOSING, quiet, close, closingTitle, it.name(he), it.cover()) })
}

internal const val CLOSING = "closing"

@Composable
fun DayProgram.rememberBlocks(): List<TimeBlock> {
    val he = isHebrew(); val closing = str(R.string.closing_music); val list = str(R.string.playlist)
    return remember(this, he) { timeBlocks(he, closing, list) }
}

@Composable
fun ProgramStrip(p: DayProgram, now: Int?, modifier: Modifier = Modifier) {
    val from = p.openMinute / 60; val to = ((p.closeMinute + 59) / 60).coerceAtLeast(from + 1)
    val blocks = p.rememberBlocks()
    val is24 = is24Hour()
    DayStrip(
        blocks, blocks.joinToString(", ") { TimeText.clock(it.start, is24) + " " + it.title }, modifier.fillMaxWidth(),
        now?.takeIf { it in p.openMinute..p.closeMinute }, from, to,
    )
}

fun DayOfWeek.title(locale: Locale): String = getDisplayName(TextStyle.FULL_STANDALONE, locale)

/** What is wrong, in the owner's words. Null when a problem cannot arise from these screens. */
@Composable
fun problemText(p: Problem, locale: Locale): String = when (p) {
    is Problem.EmptyPlaylist -> str(R.string.problem_empty_playlist)
    is Problem.CrossfadeOutOfRange -> str(R.string.problem_crossfade)
    is Problem.LengthOutOfRange -> str(R.string.problem_length)
    is Problem.NeverReached -> str(R.string.problem_never_reached)
    is Problem.NoBlocks -> str(R.string.problem_no_blocks)
    is Problem.BlocksOverlap -> str(R.string.problem_overlap)
    is Problem.EndBeforeStart -> str(R.string.problem_end_before_start)
    is Problem.BlockAfterClosing -> str(R.string.problem_after_closing)
    is Problem.LongerThanADay -> str(R.string.problem_longer_than_day)
    is Problem.ClosingOutOfRange -> str(R.string.problem_closing)
    is Problem.DaysOverlap -> str(R.string.problem_days_overlap, p.day.title(locale), p.next.title(locale))
    is Problem.ExceptionEndsBeforeItStarts -> str(R.string.problem_exception_dates)
    is Problem.ExceptionsOverlap -> str(R.string.problem_exceptions_overlap)
}
