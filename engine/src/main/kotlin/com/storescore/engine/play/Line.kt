package com.storescore.engine.play

import com.storescore.engine.master.CrossfadingSequence
import com.storescore.engine.master.MasterConfig
import com.storescore.engine.master.MasterState
import com.storescore.engine.master.Mastering
import com.storescore.engine.master.SequenceItem
import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.MAX_PIECE_SEC
import com.storescore.engine.model.MIN_PIECE_SEC
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.Piece
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.session.PlannedTrack
import com.storescore.engine.session.TrackPlan
import kotlin.math.abs

/** One track as it is really played. [request] may ask for a few seconds more or less than [planned], to meet the clock. */
class Cue internal constructor(
    val planned: PlannedTrack, val request: PieceRequest, val piece: Piece, internal val mastering: Mastering,
    /** Where the track is left, counted from its start. */
    val endFrame: Long,
)

/** [frame] counts from the start of the track. */
class Heard internal constructor(val cue: Cue, val frame: Long)

/** Where a line begins, if not at the start of a planned track. */
internal class Opening(
    val track: PlannedTrack,
    val request: PieceRequest = track.request,
    val position: Long = 0,
    val state: MasterState? = null,
    /** False when the plan only begins after this track. */
    val inPlan: Boolean = true,
)

/** Silence is reached at output frame [end]. */
internal class ClosingFade(val end: Long, val frames: Long)

/** A plan and what playing it needs to know about its source. */
internal class Score(
    val plan: TrackPlan,
    /** A program: tracks have to meet the clock. */
    val clocked: Boolean,
    val crossfadeSec: Double,
    /** Items that are one particular piece and therefore cannot change length. */
    val fixedItems: Set<String> = emptySet(),
)

/**
 * One uninterrupted run of music along a plan, from output frame [startFrame] on: composing, rendering, mastering, crossfading.
 *
 * Real transitions follow the ring-out of the music, so tracks begin some seconds before or after their planned time. A program must
 * not run away from the clock because of that: the last track before a block change, and any track more than 45 s off,
 * gets the length that ends on time.
 */
class Line internal constructor(
    private val parts: EngineParts,
    internal val score: Score,
    /** Output frame where the plan's frame 0 lies. */
    internal val zero: Long,
    val startFrame: Long,
    private val opening: Opening? = null,
    /** The end of the music playing before, as interleaved stereo. This line fades in over it. */
    private val lead: ShortArray? = null,
    /** Overrides the mixers of all tracks. */
    internal val mixer: MixerState? = null,
    internal val closing: ClosingFade? = null,
    private val ceilingDbtp: Double = MasterConfig().ceilingDbtp,
    /** Whatever the owner wants to find again. */
    internal val tag: Any? = null,
    private val onCue: ((Cue, Long) -> Unit)? = null,
) : AudioSource {
    private val fade = frames(score.crossfadeSec)
    private var leadGiven = lead == null
    /** The newest track, composed ahead of what is heard. */
    @Volatile internal var last: Cue? = null; private set

    /** The first real track of this line; null until it is composed. */
    @Volatile var first: Cue? = null; private set

    private val sequence = CrossfadingSequence(::next, score.crossfadeSec, startFrame, onItem = { item, switch ->
        val cue = item.meta as? Cue
        if (cue != null && onCue != null) positionOf(switch)?.let { onCue.invoke(cue, switch - it.frame) }
    })

    init { closing?.let { sequence.fadeOutAt(it.end - it.frames, it.frames) } }

    override fun render(out: FloatArray, offset: Int, frames: Int) = sequence.render(out, offset, frames)

    /** What is heard at an output frame, null before the first track has taken over. Any thread. */
    fun heardAt(frame: Long): Heard? = positionOf(frame)

    /** Whether the plan knows this track, as opposed to one resumed after an interruption. */
    internal fun inPlan(cue: Cue) = opening == null || opening.inPlan || cue.planned !== opening.track

    private fun positionOf(frame: Long): Heard? =
        sequence.positionAt(frame)?.let { p -> (p.item.meta as? Cue)?.let { Heard(it, p.itemFrame.coerceAtLeast(0)) } }

    private fun next(): SequenceItem? {
        if (!leadGiven) {
            leadGiven = true
            val n = lead!!.size / 2L
            return SequenceItem("lead", PcmSource(lead), n + 1, cutAtFrame = n)
        }
        val before = last
        if (before == null && opening != null) return item(opening.track, opening.request, opening.position, opening.state)
        val track = when {
            before == null -> score.plan.trackAt(startFrame - zero)
            !inPlan(before) -> score.plan.trackAt(0)
            else -> score.plan.next(before.planned)
        } ?: return null
        return item(track, track.request, 0, null)
    }

    private fun item(planned: PlannedTrack, wanted: PieceRequest, position: Long, state: MasterState?): SequenceItem? {
        val begins = (if (last == null) startFrame else sequence.nextBegins) - position
        var track = planned
        var request = wanted
        var cut = Long.MAX_VALUE
        if (score.clocked) {
            // A track resumed after an interruption is not in the plan and brings its own end.
            val unplanned = track === opening?.track && !opening.inPlan
            var following = if (unplanned) null else score.plan.next(track)
            // Too little room before the change: let the next block begin a few seconds early instead of playing a snippet.
            if (position == 0L && last != null && following?.index == 0L && zero + track.handoverFrame - begins < frames(20.0)) {
                track = following; request = track.request; following = score.plan.next(track)
            }
            val boundary: Boolean
            val ends: Long // output frame where this track should be over
            if (unplanned) {
                boundary = track.playFrames < track.request.durationSec.toLong() * SAMPLE_RATE
                ends = begins + track.playFrames
            } else {
                boundary = following == null || following.index == 0L
                ends = zero + if (following == null) track.endFrame else track.handoverFrame + fade
                val off = zero + track.startFrame - begins
                if (position == 0L && track.itemId !in score.fixedItems && (boundary || abs(off) > frames(45.0))) {
                    // Before closing rather a second early than cut off; before another block the crossfade hides the cut.
                    val seconds = (ends - begins + if (following == null) 0 else SAMPLE_RATE - 1) / SAMPLE_RATE
                    request = request.copy(durationSec = seconds.toInt().coerceIn(MIN_PIECE_SEC, MAX_PIECE_SEC))
                }
            }
            if (boundary && (following != null || unplanned)) cut = (ends - begins).coerceAtLeast(position + frames(1.0))
        }

        val live = mixer ?: request.mixer
        // Files have their own ceiling and never wait for a tap.
        val ready = if (last == null && ceilingDbtp == MasterConfig().ceilingDbtp) parts.readiness.take(request, live, position) else null
        val (used, piece) = if (ready != null) request to ready.piece else parts.pieceOrSubstitute(request)
        val at = position.coerceIn(0, piece.totalFrames)
        // The very first track has to be heard at once; later ones are prepared long before.
        val mastering = ready?.mastering ?: parts.master(piece, live, at, ceilingDbtp, if (last == null) null else parts.expectedLoudness(piece, live), state)
        val cue = Cue(track, used.copy(mixer = live), piece, mastering, minOf(cut, piece.totalFrames))
        last = cue
        if (first == null) first = cue
        return SequenceItem(track.itemId, ready?.audio ?: mastering, piece.totalFrames, at, cut, cue)
    }
}

internal class PcmSource(private val pcm: ShortArray) : AudioSource {
    private var at = 0
    override fun render(out: FloatArray, offset: Int, frames: Int): Int {
        val n = minOf(frames, pcm.size / 2 - at)
        for (i in 0 until 2 * n) out[2 * offset + i] = pcm[2 * at + i] / 32768f
        at += n
        return n
    }
}
