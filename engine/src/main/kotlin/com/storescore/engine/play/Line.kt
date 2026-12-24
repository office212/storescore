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
) {
    /** How the master stood at frame [at], if that was made lately. From another place it would do harm: a chorus asks for a level up to 10 dB off that of an intro. */
    internal fun stateAt(at: Long): MasterState? = mastering.stateAt(at)?.takeIf { at - it.frame in 0L..2L * SAMPLE_RATE }
}

/** A piece that is not composed yet, and the frames that will be rendered before it is. In a program its length may change until that is 0, to meet the clock. */
class Coming internal constructor(val request: PieceRequest, val mixer: MixerState, val inFrames: Long)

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
) {
    /** What is really played for a planned track, and the frame at which it is left. */
    class Choice(val track: PlannedTrack, val request: PieceRequest, val cut: Long)

    /**
     * Settles what [planned] becomes when it begins at output frame [begins] and frame 0 of the plan lies at [zero]. [first]: nothing plays before it.
     * [unplanned]: it was resumed after an interruption, is not in the plan and brings its own end.
     */
    fun choose(planned: PlannedTrack, wanted: PieceRequest, position: Long, begins: Long, zero: Long, first: Boolean, unplanned: Boolean): Choice {
        if (!clocked) return Choice(planned, wanted, Long.MAX_VALUE)
        var track = planned
        var request = wanted
        var following = if (unplanned) null else plan.next(track)
        // Too little room before the change: let the next block begin a few seconds early instead of playing a snippet.
        if (position == 0L && !first && following?.index == 0L && zero + track.handoverFrame - begins < frames(20.0)) {
            track = following; request = track.request; following = plan.next(track)
        }
        val boundary: Boolean
        val ends: Long // output frame where this track should be over
        if (unplanned) {
            boundary = track.playFrames < track.request.durationSec.toLong() * SAMPLE_RATE
            ends = begins + track.playFrames
        } else {
            boundary = following == null || following.index == 0L
            ends = zero + if (following == null) track.endFrame else track.handoverFrame + frames(crossfadeSec)
            val off = zero + track.startFrame - begins
            if (position == 0L && track.itemId !in fixedItems && (boundary || abs(off) > frames(45.0))) {
                // Before closing rather a second early than cut off; before another block the crossfade hides the cut.
                val seconds = (ends - begins + if (following == null) 0 else SAMPLE_RATE - 1) / SAMPLE_RATE
                request = request.copy(durationSec = seconds.toInt().coerceIn(MIN_PIECE_SEC, MAX_PIECE_SEC))
            }
        }
        val cut = if (boundary && (following != null || unplanned)) (ends - begins).coerceAtLeast(position + frames(1.0)) else Long.MAX_VALUE
        return Choice(track, request, cut)
    }
}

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
    private var leadGiven = lead == null
    /** The newest track, composed ahead of what is heard. */
    @Volatile internal var last: Cue? = null; private set

    /** The track that was turned to last, whether it could be made or not. */
    @Volatile internal var tried: PlannedTrack? = null; private set

    /** The first real track of this line; null until it is composed. */
    @Volatile var first: Cue? = null; private set

    private val sequence = CrossfadingSequence(::next, score.crossfadeSec, startFrame, onItem = { item, switch ->
        val cue = item.meta as? Cue
        if (cue != null && onCue != null) positionOf(switch)?.let { onCue.invoke(cue, switch - it.frame) }
    })

    init { closing?.let { sequence.fadeOutAt(it.end - it.frames, it.frames) } }

    /** The place in its first track from which this line plays. */
    internal val opens: Long get() = opening?.position ?: 0
    /** The same, but never 0, which would leave the length of the track open again. */
    internal val begins: Long get() = maxOf(1, opens)
    internal val state: MasterState? get() = opening?.state

    override fun render(out: FloatArray, offset: Int, frames: Int) = sequence.render(out, offset, frames)

    /** The track after the newest one; for a line that has not begun, the first of its plan. Rendering thread. */
    internal fun coming(): Coming? {
        val inFrames = if (last == null) 0 else sequence.untilNext ?: return null
        val track = following() ?: return null
        val request = if (inFrames == 0L) choose(track).request else track.request
        return Coming(request, mixer ?: request.mixer, inFrames)
    }

    internal val isTurning: Boolean get() = last != null && sequence.untilNext == 0L

    /** What is heard at an output frame, null before the first track has taken over. A place chosen by hand counts from the first moment on. Any thread. */
    fun heardAt(frame: Long): Heard? = positionOf(frame) ?: opening?.takeIf { it.position > 0 && frame >= startFrame }?.let { o -> first?.let { Heard(it, o.position + frame - startFrame) } }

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
        if (last == null && opening != null) {
            return item(score.choose(opening.track, opening.request, opening.position, startFrame - opening.position, zero, true, !opening.inPlan), opening.position, opening.state)
        }
        return item(choose(following() ?: return null), 0, null)
    }

    /** Changes nothing, so it can be asked before the time has come. */
    private fun choose(track: PlannedTrack) = score.choose(track, track.request, 0, if (last == null) startFrame else sequence.nextBegins, zero, last == null, false)

    private fun following(): PlannedTrack? = last.let { if (it == null) score.plan.trackAt(startFrame - zero) else after(it) }

    internal fun after(cue: Cue): PlannedTrack? = if (inPlan(cue)) score.plan.next(cue.planned) else score.plan.trackAt(0)

    private fun item(choice: Score.Choice, position: Long, state: MasterState?): SequenceItem {
        tried = choice.track
        val request = choice.request
        val live = mixer ?: request.mixer
        // Files have their own ceiling and never wait for a tap.
        val ready = if (last == null && ceilingDbtp == MasterConfig().ceilingDbtp) parts.readiness.take(request, live, position) else null
        val (used, piece) = if (ready != null) request to ready.piece else parts.pieceOrSubstitute(request)
        val at = position.coerceIn(0, piece.totalFrames)
        // The very first track has to be heard at once; later ones are prepared long before.
        val mastering = ready?.mastering ?: parts.master(piece, live, at, ceilingDbtp, if (last == null) null else parts.expectedLoudness(piece, live), state)
        val cue = Cue(choice.track, used.copy(mixer = live), piece, mastering, minOf(choice.cut, piece.totalFrames))
        last = cue
        if (first == null) first = cue
        return SequenceItem(choice.track.itemId, ready?.audio ?: mastering, piece.totalFrames, at, choice.cut, cue)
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
