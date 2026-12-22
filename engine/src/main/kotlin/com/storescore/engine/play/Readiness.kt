package com.storescore.engine.play

import com.storescore.engine.master.CrossfadingSequence
import com.storescore.engine.master.MasterConfig
import com.storescore.engine.master.MasterState
import com.storescore.engine.master.Mastering
import com.storescore.engine.master.SequenceItem
import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.Piece
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.SessionSnapshot
import com.storescore.engine.session.SessionSource
import com.storescore.engine.session.TrackPlanner
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * Keeps the first seconds of the music that is likely to be asked for next, composed and rendered, so that a slow phone answers a tap at once.
 * It also runs the whole chain before the first tap, which is when Android compiles it.
 *
 * Endless music comes with a random seed that nobody has seen yet. A tap therefore gets the seed that is ready instead of its own, see [adopt].
 */
class Readiness(private val parts: EngineParts) {

    /** One use only: the mastering has already moved on past [head]. */
    internal class Ready(
        val wanted: SessionSource?, val source: SessionSource?, val snapshot: SessionSnapshot?,
        val request: PieceRequest, val live: MixerState, val position: Long,
        val piece: Piece, val mastering: Mastering, private val head: FloatArray, private val headFrames: Int,
    ) {
        val audio: AudioSource = object : AudioSource {
            private var at = 0
            override fun render(out: FloatArray, offset: Int, frames: Int): Int {
                val n = minOf(frames, headFrames - at)
                if (n > 0) { System.arraycopy(head, 2 * at, out, 2 * offset, 2 * n); at += n }
                return if (n == frames) n else maxOf(n, 0) + mastering.render(out, offset + maxOf(n, 0), frames - maxOf(n, 0))
            }
        }
    }

    private val ready = ArrayList<Ready>()
    private var hinted: Ready? = null
    /** The proposals in view, apart from the rest because they are also kept ready while music plays. */
    private val proposals = ArrayList<Ready>()

    /** How many openings are waiting. */
    val size: Int get() = synchronized(ready) { ready.size }

    /**
     * Makes one opening; takes from a tenth of a second to a few seconds, on the caller's thread. [seconds] of audio are kept.
     * Programs depend on the time, so theirs are good for [FRESH] only.
     */
    fun prepare(source: SessionSource, now: Instant, zone: ZoneId, seconds: Double = 3.0) {
        if (has(source, now)) return
        val track = TrackPlanner(parts.presets).plan(source, now, zone).trackAt(0) ?: return
        val snapshot = if (source.scheduled) SessionSnapshot(source, now, track, 0, now) else null
        keep(make(source, source, snapshot, track.request, track.request.mixer, 0, null, seconds)!!)
    }

    /** Like [prepare], for something that is only being looked at: it takes the place of the last such thing, so that browsing does not fill the memory. */
    fun hint(source: SessionSource, now: Instant, zone: ZoneId, seconds: Double = 3.0) {
        if (has(source, now)) return
        synchronized(ready) { hinted?.let { ready.remove(it) }; hinted = null }
        prepare(source, now, zone, seconds)
        synchronized(ready) { hinted = ready.lastOrNull()?.takeIf { it.wanted == source } }
    }

    /**
     * Makes these proposals ready, the most wanted first, and forgets the ones not asked for any more. [go] is asked before every tenth of a second of
     * audio: it may wait, to let the running music go first, and returns false when nobody needs this any longer.
     */
    fun propose(requests: List<PieceRequest>, seconds: Double = 2.0, go: () -> Boolean) {
        val wanted = requests.take(MOST_PROPOSALS)
        synchronized(ready) { proposals.removeAll { r -> r.request !in wanted } }
        for (r in wanted) {
            if (synchronized(ready) { proposals.any { it.request == r } }) continue
            if (!go()) return
            val made = make(null, null, null, r, r.mixer, 0, null, seconds, go) ?: return
            synchronized(ready) { proposals += made; while (proposals.size > MOST_PROPOSALS) proposals.removeAt(0) }
        }
    }

    /** Which proposals would start at once. */
    fun proposed(): List<PieceRequest> = synchronized(ready) { proposals.map { it.request } }

    /** The place where an interrupted session would go on. */
    fun prepare(request: PieceRequest, live: MixerState, position: Long, state: MasterState?, seconds: Double = 3.0) {
        if (synchronized(ready) { ready.any { it.fits(request, live, position) } }) return
        keep(make(null, null, null, request, live, position, state, seconds)!!)
    }

    fun has(source: SessionSource, now: Instant): Boolean = synchronized(ready) {
        ready.removeAll { it.snapshot != null && stale(it.snapshot, now) }
        ready.any { it.wanted != null && same(it.wanted, source) }
    }

    fun clearProposals() = synchronized(ready) { proposals.clear() }

    /** Frees the memory, except for the proposals in view. While music plays nobody waits for a start, because the running music covers it. */
    fun clear() = synchronized(ready) { ready.clear(); hinted = null }

    /** [source] with the seed of the opening that is ready for it, if there is one. */
    internal fun adopt(source: SessionSource): SessionSource = synchronized(ready) {
        if (source !is SessionSource.Endless || source.item !is PlayItem.Generated) return source
        val seed = (ready.firstOrNull { it.wanted != null && same(it.wanted, source) }?.source as? SessionSource.Endless)?.item?.seed ?: return source
        when (val i = source.item) {
            // The stream of a recipe was seen by its listener, so its seed is not ours to change.
            is PlayItem.Recipe, is PlayItem.Fixed -> source
            is PlayItem.Generated -> SessionSource.Endless(i.reseeded(seed))
        }
    }

    /** For a program: the track that is ready, to be continued like one that was interrupted at its start. */
    internal fun program(source: SessionSource, now: Instant): SessionSnapshot? = synchronized(ready) {
        ready.firstOrNull { it.snapshot != null && it.wanted == source && !stale(it.snapshot, now) }?.snapshot
    }

    internal fun take(request: PieceRequest, live: MixerState, position: Long): Ready? = synchronized(ready) {
        ready.firstOrNull { it.fits(request, live, position) }?.also { ready.remove(it) }
            ?: proposals.firstOrNull { it.fits(request, live, position) }?.also { proposals.remove(it) }
    }

    private fun Ready.fits(r: PieceRequest, live: MixerState, position: Long) = request == r && this.live == live && this.position == position

    private fun stale(s: SessionSnapshot, now: Instant) = Duration.between(s.anchor, now).abs() > FRESH

    private fun same(a: SessionSource, b: SessionSource): Boolean {
        val x = (a as? SessionSource.Endless)?.item; val y = (b as? SessionSource.Endless)?.item
        return when {
            x is PlayItem.Preset && y is PlayItem.Preset -> x.presetId == y.presetId && x.mixer == y.mixer
            x is PlayItem.Style && y is PlayItem.Style -> x.styleId == y.styleId && x.mixer == y.mixer
            else -> a == b
        }
    }

    private fun keep(r: Ready) = synchronized(ready) { ready += r; while (ready.size > MOST) ready.removeAt(0) }

    private fun make(
        wanted: SessionSource?, source: SessionSource?, snapshot: SessionSnapshot?,
        request: PieceRequest, live: MixerState, position: Long, state: MasterState?, seconds: Double, go: () -> Boolean = { true },
    ): Ready? {
        val piece = parts.piece(request)
        val at = position.coerceIn(0, piece.totalFrames)
        val mastering = parts.master(piece, live, at, MasterConfig().ceilingDbtp, null, state)
        val head = FloatArray(2 * frames(seconds).toInt())
        var n = 0
        while (n < head.size / 2) { if (!go()) return null; val got = mastering.render(head, n, minOf(4410, head.size / 2 - n)); if (got == 0) break; n += got }
        warm(piece, mastering, head, n)
        return Ready(wanted, source, snapshot, request, live, position, piece, mastering, head, n)
    }

    private var warmed = false

    /** The last link of the chain is not part of an opening, but it has to be compiled too. */
    private fun warm(piece: Piece, mastering: Mastering, head: FloatArray, frames: Int) {
        if (warmed) return
        warmed = true
        val copy = PcmSource(ShortArray(2 * frames) { (head[it] * 32767f).toInt().coerceIn(-32768, 32767).toShort() })
        val sequence = CrossfadingSequence({ SequenceItem("warm", copy, piece.totalFrames, 0, Long.MAX_VALUE, mastering) })
        val out = FloatArray(2 * 4410)
        repeat(minOf(20, frames / 4410 - 1)) { sequence.render(out, 0, 4410) }
    }

    companion object {
        val FRESH: Duration = Duration.ofMinutes(9)
        private const val MOST = 24
        const val MOST_PROPOSALS = 3
    }
}
