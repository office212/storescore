package com.storescore.engine.session

import com.storescore.engine.model.MAX_PIECE_SEC
import com.storescore.engine.model.MIN_PIECE_SEC
import com.storescore.engine.model.Rng

/**
 * Endless rounds of shuffled indices with memory: every index appears once per round and never twice in a row, also across rounds.
 * Any round is computed directly, without the ones before it.
 */
internal class Bag(private val n: Int, private val seed: Long, private val weights: FloatArray? = null, private val first: Int? = null) {
    fun at(position: Long): Int = round(position / n)[(position % n).toInt()]

    fun round(r: Long): IntArray {
        // Two items can only alternate, so every round is the same.
        if (r == 0L || n <= 2) return opening()
        val order = raw(r)
        // The swap below never touches the last place when n >= 3, so raw() tells how the round before ended.
        val previousLast = if (r == 1L) opening()[n - 1] else raw(r - 1)[n - 1]
        if (order[0] == previousLast) { order[0] = order[1]; order[1] = previousLast }
        return order
    }

    private fun opening(): IntArray {
        val order = raw(0)
        val from = if (first == null) return order else order.indexOf(first)
        for (i in from downTo 1) order[i] = order[i - 1]
        order[0] = first
        return order
    }

    private fun raw(r: Long): IntArray {
        val rng = Rng(Rng.derive(seed, r))
        val left = (0 until n).toMutableList()
        return IntArray(n) {
            val w = FloatArray(left.size) { i -> weights?.get(left[i]) ?: 1f }
            left.removeAt(rng.weighted(w))
        }
    }
}

internal object Lengths {
    /** [k] varied whole numbers in lo..hi that add up to exactly [total]; requires k*lo <= total <= k*hi. */
    fun split(total: Int, k: Int, lo: Int, hi: Int, rng: Rng): IntArray {
        val out = IntArray(k) { rng.range(lo, hi) }
        var diff = total - out.sum()
        while (diff != 0) for (i in out.indices) {
            val left = k - i
            val share = if (diff > 0) (diff + left - 1) / left else -((-diff + left - 1) / left)
            val v = (out[i] + share).coerceIn(lo, hi)
            diff -= v - out[i]
            out[i] = v
        }
        return out
    }

    /** Track lengths whose overlapped span is exactly [span] seconds. */
    fun forSpan(span: Int, fade: Int, rng: Rng): IntArray {
        if (span <= MIN_TRACK_SEC) return intArrayOf(span)
        val total = span - fade
        val lo = MIN_TRACK_SEC - fade
        val hi = MAX_TRACK_SEC - fade
        val fewest = (total + hi - 1) / hi
        val most = total / lo
        val typical = Math.round(total / (265f - fade))
        return split(total, typical.coerceIn(fewest, most), lo, hi, rng).also { for (i in it.indices) it[i] += fade }
    }
}

/** One track in a sequence, in whole seconds. [ordinal] counts the tracks of this item over all passes. */
internal class Slot(
    val index: Long, val startSec: Long, val durSec: Int, val item: PlayItem, val ordinal: Long,
    val itemStartSec: Long, val itemSpanSec: Long?, val nextItemSec: Long?,
)

/**
 * The timing of a list of items, without saying yet which styles play. Consecutive tracks overlap by [fade] seconds.
 * Any moment is found directly: a pass through the items always lasts the same, whatever the shuffled order,
 * and endless items are laid out in hours that are planned independently.
 */
internal class ItemSequence(
    private val items: List<PlayItem>,
    val fade: Int,
    private val repeat: Boolean,
    shuffleSeed: Long? = null,
    firstItem: Int? = null,
) {
    private class Lane(val item: PlayItem, val lengths: IntArray?, fade: Int) {
        val starts: LongArray? = lengths?.let { l ->
            LongArray(l.size + 1).also { for (i in l.indices) it[i + 1] = it[i] + l[i] - fade }
        }
        val advance: Long? get() = starts?.last()
    }

    private val lanes = items.map { Lane(it, lengths(it), fade) }
    private val bag = if (shuffleSeed != null && items.size > 1) Bag(items.size, shuffleSeed, first = firstItem) else null
    private val natural = IntArray(items.size) { it }

    private val finite = lanes.all { it.lengths != null }
    private val passSec = if (finite) lanes.sumOf { it.advance!! } else 0L
    private val passTracks = if (finite) lanes.sumOf { it.lengths!!.size } else 0

    /** Null when it never ends. */
    val totalSec: Long? = when {
        items.isEmpty() -> 0
        repeat || !finite -> null
        else -> passSec + fade
    }

    private fun lengths(item: PlayItem): IntArray? = when (item) {
        is PlayItem.Fixed -> intArrayOf(fixedSec(item))
        // Lengths depend on the item alone, not on the pass or the day, which keeps displayed runtimes true.
        is PlayItem.Generated -> Rng(Rng.derive(item.seed, "lengths")).let { rng ->
            when (val l = item.limit) {
                is ItemLimit.Minutes -> Lengths.forSpan(l.minutes.coerceIn(1, MAX_ITEM_MINUTES) * 60, fade, rng)
                is ItemLimit.Tracks -> IntArray(l.count.coerceIn(1, MAX_ITEM_TRACKS)) { steady(item) ?: rng.range(MIN_TRACK_SEC, MAX_TRACK_SEC) }
                ItemLimit.Endless -> null
            }
        }
    }

    /** The latest track that has started by [sec], or null when the music is over. */
    fun at(sec: Long): Slot? {
        if (sec < 0 || items.isEmpty() || (totalSec != null && sec >= totalSec)) return null
        val pass = if (repeat && finite) sec / passSec else 0
        var start = pass * passSec
        // The last track of a finite sequence rings on for [fade] seconds after the pass would have moved on.
        val within = if (repeat || !finite) sec - start else sec.coerceAtMost(passSec - 1)
        var index = pass * passTracks
        for (i in bag?.round(pass) ?: natural) {
            val lane = lanes[i]
            val starts = lane.starts ?: return endless(lane, index, start, sec)
            val into = within - (start - pass * passSec)
            if (into < starts.last()) {
                var t = starts.size - 2
                while (starts[t] > into) t--
                val next = start + starts.last()
                return Slot(
                    index + t, start + starts[t], lane.lengths!![t], lane.item, pass * lane.lengths.size + t,
                    start, starts.last() + fade, next.takeIf { repeat || next < passSec },
                )
            }
            start += starts.last()
            index += lane.lengths!!.size
        }
        return null
    }

    private fun steady(item: PlayItem): Int? = (item as? PlayItem.Recipe)?.trackSec?.coerceIn(MIN_PIECE_SEC, MAX_PIECE_SEC)

    private fun endless(lane: Lane, index: Long, start: Long, sec: Long): Slot {
        steady(lane.item)?.let { length ->
            val n = (sec - start) / (length - fade)
            return Slot(index + n, start + n * (length - fade), length, lane.item, n, start, null, null)
        }
        val hour = (sec - start) / HOUR
        val lengths = Lengths.split(
            HOUR, TRACKS_PER_HOUR, MIN_TRACK_SEC - fade, MAX_TRACK_SEC - fade,
            Rng(Rng.derive(Rng.derive(lane.item.seed, "hour"), hour)),
        )
        var t = 0
        var at = start + hour * HOUR
        while (at + lengths[t] <= sec) at += lengths[t++]
        val ordinal = hour * TRACKS_PER_HOUR + t
        return Slot(index + ordinal, at, lengths[t] + fade, lane.item, ordinal, start, null, null)
    }

    companion object {
        private const val HOUR = 3600
        /** Averages about 4:20 per track. */
        private const val TRACKS_PER_HOUR = 14

        fun fixedSec(item: PlayItem.Fixed) = item.request.durationSec.coerceIn(MIN_PIECE_SEC, MAX_PIECE_SEC)

        /** Null for programs, whose sequence depends on the time of day. */
        fun of(source: SessionSource): ItemSequence? = when (source) {
            is SessionSource.Endless -> looped(source.item)
            is SessionSource.OfPlaylist -> of(source.playlist, source.startItemId, source.salt)
            is SessionSource.Day, is SessionSource.Week -> null
        }

        fun looped(item: PlayItem) = ItemSequence(listOf(forever(item)), DEFAULT_CROSSFADE_SEC, repeat = true)

        fun of(p: Playlist, startItemId: String?, salt: Long, neverEnds: Boolean = false): ItemSequence {
            val fade = safeFade(p.crossfadeSec)
            val start = p.items.indexOfFirst { it.id == startItemId }.takeIf { it >= 0 }
            if (p.repeat == RepeatRule.ONE)
                return ItemSequence(p.items.drop(start ?: 0).take(1), fade, repeat = true)
            val repeat = neverEnds || p.repeat == RepeatRule.ALL
            if (p.shuffle)
                return ItemSequence(p.items, fade, repeat, Rng.derive(Rng.derive(salt, "shuffle"), p.id), start)
            val items = if (start == null) p.items else p.items.drop(start) + if (repeat) p.items.take(start) else emptyList()
            return ItemSequence(items, fade, repeat)
        }

        private fun forever(item: PlayItem): PlayItem = when (item) {
            is PlayItem.Generated -> item.limited(ItemLimit.Endless)
            is PlayItem.Fixed -> item
        }
    }
}
