package com.storescore.app.core

import com.storescore.engine.model.MixerState
import com.storescore.engine.model.Piece
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Role
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * How the melody of a piece really moves from its first second to its last: the notes of the leading voice, averaged over short steps.
 * Heights are 0..1 between the lowest and the highest place; NaN where the leader rests.
 */
class Tune(val steps: FloatArray)

/** Reads tunes from composed pieces. Not for the main thread: the notes have to be composed first. */
class Tunes(private val piece: (PieceRequest) -> Piece, /** Where the page may not wait for the notes, somebody else reads them. */ private val elsewhere: (suspend (PieceRequest) -> Tune)? = null) {
    private val known = object : LinkedHashMap<PieceRequest, Tune>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<PieceRequest, Tune>) = size > 60
    }

    private fun key(r: PieceRequest) = r.copy(mixer = MixerState())
    fun peek(request: PieceRequest): Tune? = synchronized(known) { known[key(request)] }
    fun of(request: PieceRequest): Tune = peek(request) ?: read(piece(key(request))).also { synchronized(known) { known[key(request)] = it } }

    /** Away from the screen. */
    suspend fun find(request: PieceRequest): Tune = peek(request) ?: elsewhere?.invoke(key(request))?.also { synchronized(known) { known[key(request)] = it } } ?: withContext(Dispatchers.Default) { of(request) }

    companion object {
        const val STEPS = 132
        /** Of four hours, evenly spaced sections tell enough. */
        private const val SECTIONS = 160

        fun read(p: Piece): Tune {
            val sum = FloatArray(STEPS); val weight = FloatArray(STEPS); val step = p.totalFrames.toDouble() / STEPS
            val skip = (p.sections.size + SECTIONS - 1) / SECTIONS
            for (i in p.sections.indices step skip.coerceAtLeast(1)) for (e in p.events(i)) {
                if (e.role != Role.LEAD) continue
                // Seen from afar, a skipped section stands where its neighbour does.
                val end = if (skip > 1) maxOf(e.end, e.start + (p.sections[i].endFrame - p.sections[i].startFrame) * (skip - 1)) else e.end
                val from = (e.start / step).toInt(); val to = ((end - 1) / step).toInt()
                for (k in from..to) if (k in 0 until STEPS) {
                    val w = (minOf(end.toDouble(), (k + 1) * step) - maxOf(e.start.toDouble(), k * step)).toFloat().coerceAtLeast(0f)
                    sum[k] += e.pitch * w; weight[k] += w
                }
            }
            val heights = FloatArray(STEPS) { if (weight[it] > step * 0.08) sum[it] / weight[it] else Float.NaN }
            var low = Float.MAX_VALUE; var high = -Float.MAX_VALUE
            for (h in heights) if (!h.isNaN()) { low = minOf(low, h); high = maxOf(high, h) }
            // A tune that hardly moves must look as if it hardly moves.
            val room = maxOf(high - low, 7f); val base = (low + high - room) / 2
            return Tune(FloatArray(STEPS) { (heights[it] - base) / room })
        }
    }
}
