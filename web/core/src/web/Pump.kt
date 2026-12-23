package com.storescore.web

import com.storescore.engine.model.PieceRequest
import com.storescore.engine.play.EngineParts
import com.storescore.engine.play.SessionEngine
import com.storescore.engine.session.SessionSource
import com.storescore.engine.session.TrackPlanner
import com.storescore.engine.synth.SoundPacks
import java.time.Instant
import java.time.ZoneId

/** Does one piece of the work that a thread of its own does elsewhere. False when there is nothing to do. */
fun SessionEngine.pump(): Boolean = buffer?.pump() ?: false
/** Finished music that nobody has read yet. */
val SessionEngine.bufferedFrames: Long get() = buffer?.bufferedFrames ?: 0

/** What a source plays first, if it were started now. */
fun EngineParts.first(source: SessionSource, now: Instant, zone: ZoneId): PieceRequest? = TrackPlanner(presets).plan(source, now, zone).trackAt(0)?.request

/** Forgets instruments that were taken for missing because their recordings could not be reached. */
fun forgetPacks() { SoundPacks.source = SoundPacks.source }
