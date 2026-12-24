package com.storescore.engine.play

import com.storescore.engine.export.AudioEncoder
import com.storescore.engine.master.MasterConfig
import com.storescore.engine.master.Mastering
import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.session.DEFAULT_CROSSFADE_SEC
import com.storescore.engine.session.DayProgram
import com.storescore.engine.session.PlannedTrack
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.Playlist
import com.storescore.engine.session.RepeatRule
import com.storescore.engine.session.Runtime
import com.storescore.engine.session.Schedule
import com.storescore.engine.session.SessionSource
import com.storescore.engine.session.TimedSession
import com.storescore.engine.session.TimedTrack
import com.storescore.engine.session.TrackPlanner
import com.storescore.engine.session.safeFade
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Music rendered as fast as the processor allows, through the same path as live playback.
 * [expectedFrames] is a close estimate for pieces joined by crossfades and exact for single pieces and programs.
 */
class OfflineSession internal constructor(val name: String, val expectedFrames: Long, make: (onCue: (Cue, Long) -> Unit) -> AudioSource, private val titles: Map<String, String>) {
    /** A whole cue would keep the orchestra of every piece in memory until the end of a file of hours. */
    private class Past(val planned: PlannedTrack, val request: PieceRequest, val begins: Long, val endFrame: Long)

    private val heard = ArrayList<Past>()
    private val source = make { cue, begins -> heard += Past(cue.planned, cue.request, begins, cue.endFrame) }
    private var done = 0L

    /** Renders at most [maxFrames] into [encoder]; returns the frames written, 0 at the end. [goOn] is asked about ten times per second of music. */
    fun writeTo(encoder: AudioEncoder, maxFrames: Long = Long.MAX_VALUE, goOn: (framesDone: Long) -> Boolean): Long {
        val buf = FloatArray(2 * CHUNK)
        var written = 0L
        while (written < maxFrames && goOn(done)) {
            val want = minOf(CHUNK.toLong(), maxFrames - written).toInt()
            val n = source.render(buf, 0, want)
            encoder.write(buf, 0, n)
            written += n; done += n
            if (n < want) break
        }
        return written
    }

    /** The piece that comes next, see [Line.coming]. Null if there is only one. */
    fun coming(): Coming? = (source as? Line)?.coming()

    /** What was rendered so far, with the real start times: these are what a cue sheet and a certificate have to state. */
    fun tracks(): TimedSession = TimedSession(name, heard.mapIndexed { i, p ->
        val end = minOf(heard.getOrNull(i + 1)?.let { p.begins + p.endFrame } ?: done, p.begins + p.endFrame)
        TimedTrack(p.planned.copy(request = p.request, startFrame = p.begins, playFrames = end - p.begins), titles[p.planned.itemId])
    }, done)

    private companion object { const val CHUNK = 4410 }
}

class OfflineRender(private val parts: EngineParts) {
    /** [ceilingDbtp] should leave room for what a lossy encoder adds. */
    fun piece(request: PieceRequest, name: String, ceilingDbtp: Double): OfflineSession {
        val piece = parts.piece(request)
        return OfflineSession(name, piece.totalFrames, {
            Mastering(
                parts.renderers.create(piece, request.mixer, 0),
                MasterConfig(ceilingDbtp = ceilingDbtp, totalFrames = piece.totalFrames, expectedInputLufs = parts.expectedLoudness(piece, request.mixer)),
            )
        }, emptyMap())
    }

    /** One pass through [playlist]. With an endless item in it, the first [limitSec] seconds. */
    fun playlist(playlist: Playlist, ceilingDbtp: Double, limitSec: Long): OfflineSession {
        val once = playlist.copy(repeat = RepeatRule.OFF)
        val runtime = (once.singlePass() as? Runtime.Exact)?.seconds
        val source = SessionSource.OfPlaylist(once)
        val score = Score(TrackPlanner(parts.presets).plan(source, Instant.EPOCH, ZoneOffset.UTC), false, safeFade(once.crossfadeSec).toDouble())
        val total = (runtime ?: limitSec) * SAMPLE_RATE
        val closing = if (runtime == null) ClosingFade(total, 8L * SAMPLE_RATE) else null
        return OfflineSession(once.name, total, { onCue -> Line(parts, score, 0, 0, closing = closing, ceilingDbtp = ceilingDbtp, onCue = onCue) }, titles(source))
    }

    /** The day as it plays when started before opening, silent exactly at closing time. Null if the shop never opens that day. */
    fun day(program: DayProgram, date: LocalDate, zone: ZoneId, ceilingDbtp: Double, crossfadeSec: Int = DEFAULT_CROSSFADE_SEC): OfflineSession? {
        val schedule = Schedule.singleDay(program, date, zone)
        val window = schedule.window(date) ?: return null
        val source = SessionSource.Day(program)
        val fixed = source.items().filterIsInstance<PlayItem.Fixed>().map { it.id }.toSet()
        val score = Score(TrackPlanner(parts.presets).plan(schedule, window.start), true, safeFade(crossfadeSec).toDouble(), fixed)
        val length = framesBetween(window.start, window.end)
        return OfflineSession(program.name, length, { onCue ->
            Line(parts, score, 0, 0, closing = ClosingFade(length, maxOf(window.fadeSec, 3).toLong() * SAMPLE_RATE), ceilingDbtp = ceilingDbtp, onCue = onCue)
        }, titles(source))
    }

    private fun titles(s: SessionSource) = s.items().filterIsInstance<PlayItem.Fixed>().mapNotNull { i -> i.title?.let { i.id to it } }.toMap()
}
