package com.storescore.app.widget

import android.content.Context
import com.storescore.app.R
import com.storescore.app.core.LibraryData
import com.storescore.app.data.isHebrew
import com.storescore.app.di.app
import com.storescore.app.playback.TrackWords
import com.storescore.engine.catalog.BusinessType
import com.storescore.engine.catalog.Presets
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.shouldPlay
import com.storescore.engine.session.BlockContent
import com.storescore.engine.session.DayProgram
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.PlayState
import com.storescore.engine.session.Resolver
import com.storescore.engine.session.SessionSource
import java.time.LocalDateTime
import java.time.ZoneId

/** Everything the widget shows, worked out before anything is drawn. */
data class WidgetModel(
    val title: String, val line: String, val next: String?, val styleId: String?,
    val playing: Boolean, val active: Boolean,
    /** Nothing plays, and it is tried again and again. */
    val stuck: Boolean,
    val blocks: List<BlockLine>, val canStartToday: Boolean, val quick: List<Quick>,
    /** The second line where there is room for two words. */
    val short: String,
) {
    data class BlockLine(val time: String, val name: String, val now: Boolean)
    data class Quick(val presetId: String, val name: String, val styleId: String)
}

fun widgetModel(context: Context, s: EngineState, d: LibraryData, now: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): WidgetModel {
    val he = context.isHebrew
    val words = TrackWords(context, s)
    val playing = s.status == EngineStatus.PLAYING || s.status == EngineStatus.PREPARING
    val active = s.status.shouldPlay || s.status == EngineStatus.PAUSED
    val type = BusinessType.entries.firstOrNull { it.name == d.settings.businessType }
    val quick = (type?.let { Presets.forBusiness(it) } ?: Presets.beginner).take(3).map { WidgetModel.Quick(it.id, it.name.get(he), it.styles.first().styleId) }

    val week = d.week
    // After midnight, a bar is still in the program of the evening before.
    val instant = now.atZone(zone).toInstant()
    val open = week != null && Resolver.resolve(SessionSource.Week(week), instant, instant, zone).state == PlayState.PLAYING
    val date = now.toLocalDate()
    val yesterday = week?.programOn(date.minusDays(1))
    val fromYesterday = yesterday != null && yesterday.closesNextDay && now.toLocalTime().isBefore(yesterday.closesAt)
    val program = if (fromYesterday) yesterday else week?.programOn(date)
    val minute = now.hour * 60 + now.minute + if (fromYesterday) 1440 else 0
    val running = if (open) program?.blocks?.indexOfLast { it.minute() <= minute } ?: -1 else -1
    val blocks = program?.let { p -> lines(context, p, running, he) }.orEmpty()
    val scheduled = s.source?.scheduled == true && active

    val opening = s.nextOpening?.atZone(zone)?.toLocalTime()?.format(TrackWords.TIME)
        ?: week?.let { Resolver.resolve(SessionSource.Week(it), instant, instant, zone).nextOpening }?.atZone(zone)?.takeIf { it.toLocalDate() == date }?.toLocalTime()?.format(TrackWords.TIME)
    return WidgetModel(
        title = if (active) words.title else if (open) week.name.ifBlank { context.getString(R.string.pb_widget_today) } else context.getString(R.string.app_name),
        line = when {
            active -> words.subtitle
            opening != null && !open -> context.getString(R.string.pb_widget_opens, opening)
            else -> context.getString(R.string.pb_widget_quiet)
        },
        next = if (active) words.next else null,
        styleId = if (active) s.now?.request?.styleId ?: s.next?.request?.styleId else quick.firstOrNull()?.styleId,
        playing = playing, active = active, stuck = s.status == EngineStatus.ERROR, blocks = blocks, canStartToday = open && !scheduled, quick = quick,
        short = when {
            s.status == EngineStatus.ERROR -> context.getString(R.string.pb_retry_short)
            active -> words.subtitle.substringBefore(" · ")
            opening != null && !open -> context.getString(R.string.pb_widget_opens_short, opening)
            week != null && !open -> context.getString(R.string.closed_now)
            else -> context.getString(R.string.pb_widget_quiet_short)
        },
    )
}

private fun com.storescore.engine.session.Block.minute() = start.hour * 60 + start.minute + if (nextDay) 1440 else 0

/** Three lines at most, beginning with what is on now. */
private fun lines(context: Context, p: DayProgram, running: Int, he: Boolean): List<WidgetModel.BlockLine> {
    val room = if (running >= 0) 3 else 4
    val from = running.coerceAtLeast(0).coerceAtMost((p.blocks.size - room).coerceAtLeast(0))
    return p.blocks.withIndex().drop(from).take(room).map { (i, b) -> WidgetModel.BlockLine(b.start.format(TrackWords.TIME), b.name?.takeIf { n -> n.isNotBlank() } ?: blockName(context, b.content, he), i == running) }
}

private fun blockName(context: Context, c: BlockContent, he: Boolean): String = when (c) {
    is BlockContent.OfItem -> when (val i = c.item) {
        is PlayItem.Preset -> Presets.find(i.presetId)?.name?.get(he)
        is PlayItem.Style -> com.storescore.engine.catalog.Styles.find(i.styleId)?.name?.get(he)
        is PlayItem.Recipe -> i.title?.takeIf { it.isNotBlank() } ?: context.app.parts.recipes.name(i.recipe).get(he)
        else -> i.title
    }
    is BlockContent.OfPlaylist -> c.playlist.name
}?.takeIf { it.isNotBlank() } ?: context.getString(R.string.pb_widget_music)
