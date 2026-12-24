package com.storescore.engine.session

import com.storescore.engine.model.MIN_PIECE_SEC
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Rng
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.recipe.ProposalFeed
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos

@Serializable
data class WeightedStyle(val styleId: String, val weight: Float = 1f)

/** The catalog, as far as planning needs it. */
interface PresetSource {
    /** Empty when the preset is unknown, for example removed in an update. */
    fun styles(presetId: String): List<WeightedStyle>

    /** Plays when a preset or a block turns out to have nothing in it: a shop should not go quiet over that. */
    val fallbackStyleId: String
}

/**
 * A concrete track. Frames count from the start of the plan. The track plays the first [playFrames] of its piece;
 * the last [crossfadeOutFrames] of those overlap the first [crossfadeInFrames] of the next track.
 * [index] counts within the block for programs, and within the session otherwise.
 */
@Serializable
data class PlannedTrack(
    val request: PieceRequest,
    val index: Long,
    val startFrame: Long,
    val playFrames: Long,
    val crossfadeInFrames: Long = 0,
    val crossfadeOutFrames: Long = 0,
    val itemId: String = "",
    val blockId: String? = null,
) {
    val endFrame: Long get() = startFrame + playFrames
    /** Where the following track starts. */
    val handoverFrame: Long get() = endFrame - crossfadeOutFrames
}

/** How the list of a program goes on, instead of beginning again: [item] was announced, or a piece of it was left, or it cannot be made. */
internal data class ListStart(val item: String, val how: How) { enum class How { WITH, LEFT, FAILED } }

/** A pure function from time to tracks. Every query costs about the same, however far away it is. */
interface TrackPlan {
    /** The track playing at [frame]; during a crossfade, the incoming one. Null when it should be silent. */
    fun trackAt(frame: Long): PlannedTrack?

    /** Null when the music ends after [track]: the playlist is over or the shop closes. */
    fun next(track: PlannedTrack): PlannedTrack? = trackAt(track.handoverFrame)

    /** Linear gain of the closing fade, 1 everywhere else. */
    fun gainAt(frame: Long): Float = 1f

    fun from(frame: Long = 0): Sequence<PlannedTrack> = generateSequence(trackAt(frame)) { next(it) }
}

/**
 * Turns a session into tracks. Same source, anchor and zone, same tracks.
 *
 * For playlists and endless sessions a frame is simply music played, so pausing does not matter. For programs frame 0 is the
 * moment [plan]'s anchor names, and block changes sit at their clock times. After a pause, a skip, or when the playhead and the clock have
 * drifted apart by more than a couple of seconds, plan again with the current time as the anchor: that joins the running
 * block with a fresh track.
 */
class TrackPlanner(private val presets: PresetSource) {

    /** [joinFrames] is the fade-in of the very first track, for when it takes over from music already playing. */
    fun plan(source: SessionSource, anchor: Instant, zone: ZoneId, joinFrames: Long = 0): TrackPlan = plan(source, anchor, zone, joinFrames, null)

    internal fun plan(source: SessionSource, anchor: Instant, zone: ZoneId, joinFrames: Long, from: ListStart?): TrackPlan {
        val schedule = Schedule.of(source, zone)
        if (schedule != null) return ProgramPlan(schedule, anchor, joinFrames, from)
        val salt = (source as? SessionSource.OfPlaylist)?.salt ?: 0
        return SequencePlan(ItemSequence.of(source)!!, salt, null, joinFrames)
    }

    /** An unscheduled source cut to exactly [seconds], ending with a proper ending where the content allows. */
    fun planExactly(source: SessionSource, seconds: Long): TrackPlan {
        val seq = requireNotNull(ItemSequence.of(source)) { "programs have their own end" }
        return SequencePlan(seq, (source as? SessionSource.OfPlaylist)?.salt ?: 0, seconds * SAMPLE_RATE, 0)
    }

    internal fun plan(schedule: Schedule, anchor: Instant): TrackPlan = ProgramPlan(schedule, anchor, 0)

    private inner class SequencePlan(
        private val seq: ItemSequence, private val salt: Long, private val length: Long?, private val joinFrames: Long,
    ) : TrackPlan {
        override fun trackAt(frame: Long) = fit(seq, salt, frame, length, 0, joinFrames, 0, null)
    }

    private inner class ProgramPlan(private val schedule: Schedule, anchor: Instant, private val joinFrames: Long, private val from: ListStart? = null) : TrackPlan {
        private val anchor = Schedule.clamp(anchor)
        @Volatile private var last: Laid? = null

        override fun trackAt(frame: Long): PlannedTrack? {
            if (frame < 0) return null
            val here = laid(schedule.segmentAt(instantOf(frame)) ?: return null)
            val track = here.track(frame, joinFrames) ?: return null
            if (track.index > 0 || here.first == 0L) return track
            // The first track of a block fades in for as long as the block before fades out.
            val before = schedule.segmentAt(here.segment.start.minusNanos(1)) ?: return track
            return track.copy(crossfadeInFrames = Laid(before).track(here.first - 1, 0)?.crossfadeOutFrames ?: 0)
        }

        override fun gainAt(frame: Long): Float {
            val w = schedule.windowAt(instantOf(frame.coerceAtLeast(0))) ?: return 0f
            val left = frameOf(w.end) - frame
            val fade = w.fadeSec.toLong() * SAMPLE_RATE
            return if (left >= fade) 1f else closingCurve(left.toDouble() / fade)
        }

        private fun laid(s: Segment): Laid = last?.takeIf { it.segment == s } ?: Laid(s).also { last = it }

        private inner class Laid(val segment: Segment) {
            private val joinedLateMs = Duration.between(segment.start, anchor).toMillis().coerceAtLeast(0)
            /**
             * Date, block and the moment of joining all change the music: Tuesday's breakfast differs from Monday's,
             * and restarting mid-morning does not replay the opening track.
             */
            private val salt = Rng.derive(Rng.derive(segment.date.toEpochDay(), joinedLateMs), segment.blockId ?: "closing")
            private val seq = sequence(segment.content, salt, from.takeIf { joinedLateMs > 0 })
            private val followed = schedule.segmentAt(segment.end) != null
            val first = frameOf(segment.start)
            private val length = frameOf(segment.end) - first

            fun track(frame: Long, joinFrames: Long): PlannedTrack? =
                fit(seq, salt, frame - first, length, if (followed) seq.fade.toLong() * SAMPLE_RATE else 0, joinFrames, first, segment.blockId)
        }

        /** The item with which a list begins, null for its own beginning. */
        private fun first(p: Playlist, salt: Long, from: ListStart?): String? {
            val n = p.items.size; val at = p.items.indexOfFirst { it.id == from?.item }
            if (at < 0 || n < 2 || p.repeat == RepeatRule.ONE) return null
            // An entry can stand for an hour of music. Whoever leaves one piece of it does not leave the hour.
            val goesOn = from!!.how == ListStart.How.LEFT && p.items[at].let { it is PlayItem.Generated && it.limit != ItemLimit.Tracks(1) }
            if (goesOn || from.how == ListStart.How.WITH) return from.item
            // The one behind it, or in a shuffled list any other.
            return p.items[(at + 1 + if (p.shuffle) ((Rng.derive(salt, "behind") ushr 1) % (n - 1)).toInt() else 0) % n].id
        }

        private fun sequence(content: BlockContent, salt: Long, from: ListStart?): ItemSequence = when (content) {
            is BlockContent.OfItem -> ItemSequence.looped(content.item)
            is BlockContent.OfPlaylist ->
                if (content.playlist.items.isEmpty()) ItemSequence.looped(PlayItem.Style("fallback", presets.fallbackStyleId, 0))
                else ItemSequence.of(content.playlist, first(content.playlist, salt, from), salt, neverEnds = true)
        }

        // Boundaries round up and lookups round down, so the frame of a boundary always falls into the new block.
        private fun frameOf(t: Instant): Long {
            if (t <= anchor) return 0
            val d = Duration.between(anchor, t)
            return d.seconds * SAMPLE_RATE + (d.nano.toLong() * SAMPLE_RATE + 999_999_999) / 1_000_000_000
        }

        private fun instantOf(frame: Long): Instant = Schedule.clamp(
            anchor.plusSeconds((frame / SAMPLE_RATE).coerceAtMost(MAX_SECONDS)).plusNanos(frame % SAMPLE_RATE * 1_000_000_000 / SAMPLE_RATE),
        )
    }

    /**
     * Track at [frame] of a sequence that has to stop [length] frames in. The last track then runs [tail] frames past
     * that point, under the fade-in of what follows.
     *
     * A generated track that would leave less than a minute behind it is composed at the length that ends right there. A fixed piece keeps
     * its length: it is cut by the crossfade, or if it ends shortly before, another track fills in and is cut.
     */
    private fun fit(
        seq: ItemSequence, salt: Long, frame: Long, length: Long?, tail: Long, joinFrames: Long, offset: Long, blockId: String?,
    ): PlannedTrack? {
        if (frame < 0 || (length != null && frame >= length)) return null
        val fade = seq.fade.toLong() * SAMPLE_RATE
        var slot = seq.at(frame / SAMPLE_RATE) ?: return null
        var play = slot.durSec.toLong() * SAMPLE_RATE
        var pieceSec = slot.durSec
        var out = if (seq.totalSec != null && slot.startSec + slot.durSec >= seq.totalSec) 0 else fade

        if (length != null) {
            val end = length + tail
            val closer = seq.at(length / SAMPLE_RATE - MIN_PIECE_SEC)
            if (closer != null && slot.index >= closer.index && closer.item is PlayItem.Generated && !endsBefore(seq, closer, length)) {
                slot = closer
                play = end - slot.startSec * SAMPLE_RATE
                pieceSec = ((play + SAMPLE_RATE - 1) / SAMPLE_RATE).toInt()
                out = tail
            } else {
                // Starting something for the last few seconds would only be heard as a blip; let the track before finish instead.
                if (slot.index > 0 && slot.startSec * SAMPLE_RATE >= length - fade) slot = seq.at(slot.startSec - 1)!!
                val start = slot.startSec * SAMPLE_RATE
                pieceSec = slot.durSec
                play = minOf(pieceSec.toLong() * SAMPLE_RATE, end - start)
                if (start + pieceSec.toLong() * SAMPLE_RATE >= length) out = (start + play - length).coerceIn(0, tail)
            }
        }
        return PlannedTrack(
            request(slot, salt, pieceSec), slot.index, offset + slot.startSec * SAMPLE_RATE, play,
            if (slot.index == 0L) (if (offset == 0L) joinFrames else 0) else fade, out, slot.item.id, blockId,
        )
    }

    /** A finite playlist may be over before [length]; its last track then keeps its own length. */
    private fun endsBefore(seq: ItemSequence, slot: Slot, length: Long) =
        seq.totalSec != null && slot.startSec + slot.durSec >= seq.totalSec && seq.totalSec * SAMPLE_RATE <= length

    private fun request(slot: Slot, salt: Long, seconds: Int): PieceRequest = when (val item = slot.item) {
        is PlayItem.Fixed -> item.request.copy(durationSec = ItemSequence.fixedSec(item))
        is PlayItem.Style -> PieceRequest(item.styleId, Rng.derive(item.seed, salt, slot.ordinal), seconds, item.mixer)
        is PlayItem.Recipe -> ProposalFeed.request(item.recipe, if (salt == 0L) item.seed else Rng.derive(item.seed, salt), item.from + slot.ordinal, seconds, item.like, item.mixer)
        is PlayItem.Preset -> PieceRequest(style(item, salt, slot.ordinal), Rng.derive(item.seed, salt, slot.ordinal), seconds, item.mixer)
    }

    /** Weights decide which styles tend to come early in a round, not how often: a round always goes through all of them. */
    private fun style(item: PlayItem.Preset, salt: Long, ordinal: Long): String {
        val styles = presets.styles(item.presetId).filter { it.weight > 0f && it.weight.isFinite() }.distinctBy { it.styleId }
        if (styles.isEmpty()) return presets.fallbackStyleId
        val bag = Bag(styles.size, Rng.derive(Rng.derive(item.seed, "styles"), salt), FloatArray(styles.size) { styles[it].weight })
        return styles[bag.at(ordinal)].styleId
    }

    private companion object {
        const val MAX_SECONDS = 300_000_000_000L
    }
}

/** 1 to 0 with no corner at either end. [left] is the remaining share of the fade, 1..0. */
internal fun closingCurve(left: Double): Float = (0.5 - 0.5 * cos(PI * left.coerceIn(0.0, 1.0))).toFloat()
