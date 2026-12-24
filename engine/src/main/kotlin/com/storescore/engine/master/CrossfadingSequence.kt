package com.storescore.engine.master

import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.MAX_CROSSFADE_SEC
import com.storescore.engine.model.MIN_CROSSFADE_SEC
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One mastered piece in an endless programme. */
class SequenceItem(
    val id: String,
    /** Positioned at [startFrame] of the piece. */
    val source: AudioSource,
    /** Length of the whole piece. */
    val totalFrames: Long,
    val startFrame: Long = 0,
    /** Leave the piece at this frame (through a crossfade that ends there), even though it would go on. */
    val cutAtFrame: Long = Long.MAX_VALUE,
    /** Anything the caller wants back with the timeline. */
    val meta: Any? = null,
) {
    internal val endFrame: Long get() = min(totalFrames, cutAtFrame)
}

/** What is playing at an output frame. [itemFrame] is the position within the piece. */
data class TimelinePosition(val item: SequenceItem, val itemFrame: Long, val itemStartedAt: Long)

/**
 * Plays items one after the other without a gap. The overlap is placed where the outgoing piece starts to ring out, and the two curves
 * are corrected with the measured loudness of both sides, so the sum neither dips nor swells.
 *
 * Runs on 100 ms steps. Not thread safe except where noted; [render] belongs to one producer thread.
 */
class CrossfadingSequence(
    /** Asked for the next item about 16 s before it is heard. Null ends the programme after the current item. */
    private val next: () -> SequenceItem?,
    crossfadeSec: Double = 6.0,
    /** Output frame number of the first rendered frame. */
    private val startFrame: Long = 0,
    /** Called on the rendering thread, ahead of the playhead, when an item is scheduled. The frame is where it takes over. */
    private val onItem: ((SequenceItem, Long) -> Unit)? = null,
) : AudioSource {
    private val fadeHops = (crossfadeSec.coerceIn(MIN_CROSSFADE_SEC, MAX_CROSSFADE_SEC) * 10).toInt()

    private class Segment(val switchFrame: Long, val zeroFrame: Long, val item: SequenceItem)

    private val timeline = ArrayDeque<Segment>()

    private var current: SequenceItem? = null
    private var position = 0L
    private var begun = false
    private var finished = false

    // The tail of the outgoing item and the head of the incoming one, rendered as a whole before the transition.
    private val tail = FloatArray(TAIL_HOPS * 2 * HOP)
    private val head = FloatArray(HEAD_HOPS * 2 * HOP)
    private val tailEnergy = DoubleArray(TAIL_HOPS)
    private val headEnergy = DoubleArray(HEAD_HOPS)
    private var tailHops = 0
    private var tailHop = -1
    private var headHops = 0
    private var fadeAt = 0
    private var fadeLen = 0
    private var incoming: SequenceItem? = null
    private var headHop = -1
    /** The outgoing item is rendered to its end, and what comes next is asked for in the next step. The rest is what [prepare] found out about it. */
    private var asks = false
    private var natural = false
    private var loud = 0.0
    private var ringOut = 0
    private var tailEnd = 0L
    private val gainOut = FloatArray(HEAD_HOPS + 1)
    private val gainIn = FloatArray(HEAD_HOPS + 1)

    // Loudness of the outgoing item over the seconds before its tail buffer.
    private val runningFilter = KWeighting()
    private var running = 0.0

    private val limiter = HopLimiter(-1.1)
    private val hop = FloatArray(2 * HOP)
    private var hopPos = HOP
    private var mixed = 0L
    private var emitted = 0L
    private var contentEnd = Long.MAX_VALUE

    @Volatile private var skip = false
    @Volatile private var fadeOutStart = Long.MAX_VALUE
    @Volatile private var fadeOutFrames = 1L

    /**
     * Output frame at which the item now being asked for will begin. Only valid inside the `next` callback, and while [untilNext] is 0, so that a
     * caller tied to a clock can choose a length that ends on time.
     */
    var nextBegins = startFrame; private set

    /**
     * Frames still to be rendered before the end of the current item is, and then 0 for a moment, right before the next one is asked for. Null once that
     * has happened, or when nothing plays. Rendering thread.
     */
    val untilNext: Long? get() {
        val c = current
        return if (c == null || finished) null else if (asks) 0 else if (tailHop >= 0) null else max(1, c.endFrame - position - TAIL_HOPS.toLong() * HOP)
    }

    /** Next output frame to be rendered. */
    val outputFrame: Long get() = startFrame + emitted

    /** Leaves the current item through a crossfade that begins with the next rendered frames. Safe from any thread. */
    fun skipToNext() { skip = true }

    /** Closing time: fades out from output frame [atFrame] over [frames] and ends the stream. Safe from any thread. */
    fun fadeOutAt(atFrame: Long, frames: Long) {
        // What begins in the middle of the fade ends with it.
        fadeOutFrames = max(1, frames + min(atFrame, 0))
        fadeOutStart = max(atFrame, 0)
    }

    /** Which item is heard at an output frame; during a crossfade the louder one. Null before the first item or after a pruned past. Safe from any thread. */
    fun positionAt(frame: Long): TimelinePosition? = synchronized(timeline) {
        val s = timeline.lastOrNull { it.switchFrame <= frame } ?: return null
        TimelinePosition(s.item, frame - s.zeroFrame, max(s.zeroFrame + s.item.startFrame, startFrame))
    }

    override fun render(out: FloatArray, offset: Int, frames: Int): Int {
        var done = 0
        while (done < frames) {
            if (hopPos == HOP) {
                if (!begun) { step(); begun = true }
                step()
                hopPos = 0
            }
            val stop = if (fadeOutStart == Long.MAX_VALUE) Long.MAX_VALUE else fadeOutStart - startFrame + fadeOutFrames
            val left = min(contentEnd, stop) - emitted
            val n = min(min(frames - done, HOP - hopPos).toLong(), left).toInt()
            if (n <= 0) break
            System.arraycopy(hop, 2 * hopPos, out, 2 * (offset + done), 2 * n)
            if (stop != Long.MAX_VALUE) closingFade(out, offset + done, n)
            hopPos += n; done += n; emitted += n
        }
        return done
    }

    private fun closingFade(out: FloatArray, offset: Int, frames: Int) {
        val at = startFrame + emitted - fadeOutStart
        for (i in 0 until frames) {
            val t = at + i
            if (t < 0) continue
            // Squared cosine in amplitude: soft at both ends, no audible stop.
            val c = 1f - t.toFloat() / fadeOutFrames
            val g = if (c <= 0f) 0f else c * c * (3 - 2 * c)
            out[2 * (offset + i)] *= g; out[2 * (offset + i) + 1] *= g
        }
    }

    /** Mixes one hop into the limiter; [hop] receives the one before it. */
    private fun step() {
        mix()
        mixed++
        limiter.process(hop)
    }

    private fun mix() {
        hop.fill(0f)
        if (finished) return
        val c = current ?: start() ?: return
        if (asks) ask()
        if (skip) {
            skip = false
            val n = incoming
            if (tailHop < 0) prepare(c, cutNow = true)
            else if (n != null && tailHop < fadeAt) {
                // The transition is already rendered and only has to begin earlier.
                fadeAt = tailHop
                curves(max(running, smooth(tailEnergy, tailHops, tailHop, 7)))
                synchronized(timeline) { timeline.removeLast() }
                schedule(n)
            }
        } else if (tailHop < 0 && c.endFrame - position <= TAIL_HOPS.toLong() * HOP) prepare(c, cutNow = false)

        if (tailHop < 0) {
            val n = fill(c.source, hop, 0, HOP)
            position += n
            if (n < HOP) prepare(c, cutNow = false) // shorter than announced
            val e = runningFilter.energy(hop, 0, HOP) / HOP
            running += (e - running) * (if (running == 0.0) 1.0 else 0.03)
            return
        }

        val t = tailHop
        if (incoming == null || t < fadeAt) {
            if (t < tailHops) System.arraycopy(tail, t * 2 * HOP, hop, 0, 2 * HOP)
        } else {
            val k = t - fadeAt
            if (t < tailHops) ramp(tail, t * HOP, hop, 0, HOP, gainOut[k], gainOut[k + 1])
            if (headHop < headHops) addRamp(head, headHop * HOP, hop, gainIn[k], gainIn[k + 1])
            headHop++
        }
        tailHop++
        if (incoming != null) { if (tailHop >= fadeAt + fadeLen) takeOver() }
        else if (tailHop >= tailHops) finished = true
    }

    private fun start(): SequenceItem? {
        val item = next()
        if (item == null) { finished = true; contentEnd = 0; return null }
        current = item
        position = item.startFrame
        announce(item, startFrame, startFrame)
        return item
    }

    private fun announce(item: SequenceItem, switchAt: Long, beginsAt: Long) {
        synchronized(timeline) {
            timeline.addLast(Segment(switchAt, beginsAt - item.startFrame, item))
            // An item holds some megabytes, its whole orchestra among them, so it goes as soon as nobody can ask for it any more.
            while (timeline.size > 1 && timeline[1].switchFrame < outputFrame - KEEP) timeline.removeFirst()
        }
        onItem?.invoke(item, switchAt)
    }

    private fun fill(s: AudioSource, buf: FloatArray, at: Int, frames: Int): Int {
        var got = 0
        while (got < frames) { val n = s.render(buf, at + got, frames - got); if (n == 0) break; got += n }
        return got
    }

    private fun prepare(c: SequenceItem, cutNow: Boolean) {
        val room = c.endFrame - position
        val want = min(room, (if (cutNow) fadeHops else TAIL_HOPS).toLong() * HOP).toInt().coerceAtLeast(0)
        val got = fill(c.source, tail, 0, want)
        tailHops = (got + HOP - 1) / HOP
        tail.fill(0f, 2 * got, tailHops * 2 * HOP)
        measure(tail, tailHops, tailEnergy)
        tailHop = 0
        tailEnd = mixed * HOP + got

        natural = !cutNow && c.endFrame == c.totalFrames
        loud = max(running, tailEnergy.take(tailHops).sorted().let { if (it.isEmpty()) 0.0 else it[it.size * 3 / 4] })
        // The ring-out starts after the last hop that is still within 6 LU of the piece.
        ringOut = tailHops
        if (natural) while (ringOut > 0 && smooth(tailEnergy, tailHops, ringOut - 1, 2) < loud * 0.25) ringOut--
        val begins = beginning(min(fadeHops, tailHops))
        nextBegins = startFrame + (mixed + begins) * HOP
        asks = true
        // Rendering both sides takes a while, so they are two steps if there is time. In between, a player that fetches its recordings can wait for them.
        if (begins < 2) ask()
    }

    /** The hop of the tail at which a crossfade of [length] hops begins. */
    private fun beginning(length: Int) = (if (natural) ringOut - length / 2 else tailHops).coerceIn(0, max(0, tailHops - length))

    private fun ask() {
        asks = false
        val n = next()
        incoming = n
        if (n == null) { contentEnd = tailEnd; return }

        fadeLen = min(fadeHops, max(1, min(tailHops, ((n.endFrame - n.startFrame) / HOP / 2).toInt())))
        fadeAt = beginning(fadeLen)
        val headFrames = fill(n.source, head, 0, min((fadeLen + 10).toLong() * HOP, n.endFrame - n.startFrame).toInt())
        headHops = (headFrames + HOP - 1) / HOP
        head.fill(0f, 2 * headFrames, headHops * 2 * HOP)
        measure(head, headHops, headEnergy)
        headHop = 0
        curves(loud)
        schedule(n)
    }

    private fun schedule(n: SequenceItem) {
        val begins = startFrame + (mixed + fadeAt - tailHop) * HOP
        announce(n, begins + fadeLen / 2 * HOP.toLong(), begins)
    }

    private fun measure(buf: FloatArray, hops: Int, into: DoubleArray) {
        val f = KWeighting()
        for (h in 0 until hops) into[h] = f.energy(buf, h * HOP, HOP) / HOP
    }

    private fun smooth(e: DoubleArray, n: Int, at: Int, radius: Int): Double {
        var s = 0.0; var c = 0
        for (i in max(0, at - radius)..min(n - 1, at + radius)) { s += e[i]; c++ }
        return if (c == 0) 0.0 else s / c
    }

    private fun curves(before: Double) {
        var after = 0.0
        for (h in headHops / 2 until headHops) after = max(after, smooth(headEnergy, headHops, h, 8))
        val a = max(before, 1e-9); val b = max(after, 1e-9)
        for (k in 0..fadeLen) {
            val u = k.toDouble() / fadeLen
            val o = cos(PI / 2 * u); val i = sin(PI / 2 * u)
            // One-second averages of what the equal-power sum would give, against a straight line between both sides in dB.
            val sum = o * o * smooth(tailEnergy, tailHops, fadeAt + k, 7) + i * i * smooth(headEnergy, headHops, k, 7)
            val wanted = a.pow(1 - u) * b.pow(u)
            val edge = min(1.0, 5 * min(u, 1 - u))
            val fix = sqrt(wanted / max(sum, 1e-9)).coerceIn(0.71, 1.6).pow(edge)
            gainOut[k] = (o * fix).toFloat()
            gainIn[k] = (i * fix).toFloat()
        }
        gainOut[fadeLen] = 0f
        gainIn[0] = 0f
    }

    private fun addRamp(src: FloatArray, srcFrame: Int, dst: FloatArray, from: Float, to: Float) {
        var g = from
        val s = (to - from) / HOP
        var i = 2 * srcFrame
        for (o in 0 until 2 * HOP step 2) {
            dst[o] += src[i] * g; dst[o + 1] += src[i + 1] * g
            i += 2; g += s
        }
    }

    private fun takeOver() {
        val n = incoming ?: return
        current = n
        incoming = null
        tailHop = -1
        val rest = headHops - headHop
        position = n.startFrame + headHop.toLong() * HOP
        running = 0.0
        if (rest > 0) pending(n, rest)
    }

    private fun pending(n: SequenceItem, rest: Int) {
        // Hand the already rendered hops back in front of the source.
        val buffered = head.copyOfRange(headHop * 2 * HOP, (headHop + rest) * 2 * HOP)
        val inner = n.source
        current = SequenceItem(n.id, object : AudioSource {
            private var at = 0
            override fun render(out: FloatArray, offset: Int, frames: Int): Int {
                val size = buffered.size / 2
                if (at >= size) return inner.render(out, offset, frames)
                val k = min(frames, size - at)
                System.arraycopy(buffered, 2 * at, out, 2 * offset, 2 * k)
                at += k
                return k
            }
        }, n.totalFrames, n.startFrame, n.cutAtFrame, n.meta)
    }

    private companion object {
        /** 16 s: the longest ring-out handled plus the longest crossfade. */
        const val TAIL_HOPS = 160
        const val HEAD_HOPS = 90 + 1
        /** Three minutes, which is twice what lies ready in front of the speaker: what is heard now was rendered long ago. */
        const val KEEP = 1800L * HOP
    }
}
