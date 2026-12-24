package com.storescore.engine.master

import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.SAMPLE_RATE
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.LockSupport
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * A producer thread that renders far ahead into a PCM16 stereo ring, and a consumer side that only copies.
 *
 * The consumer never blocks, locks or allocates. It owns [playheadFrame]; the producer owns everything after it.
 * [limit] is how far the consumer may read. To rewrite audio that is already buffered, the producer first pulls the limit back in front of
 * the region and then checks that the playhead is far enough away, so a read in flight can never see half-written samples.
 *
 * With [threaded] false nothing runs by itself and [pump] does one unit of producer work, which makes tests deterministic.
 */
class RenderAhead(
    source: AudioSource,
    startFrame: Long = 0,
    capacitySec: Double = 90.0,
    private val readyMs: Int = 400,
    private val threaded: Boolean = true,
    /**
     * Runs on the producer thread: true at the start and whenever little is buffered or a change waits, false once there is plenty.
     * The app sets the thread's priority here, so that filling the buffer does not take the processor from the screen.
     */
    private val onPace: ((urgent: Boolean) -> Unit)? = null,
    private val onError: ((Throwable) -> Unit)? = null,
    /** How much of a new source is finished when it takes over, besides the crossfade into it. The longer that takes, the less is insisted on. */
    cushionMs: Int = 200,
    /** Asked with each step once [readyMs] are there: whether so many frames are enough to begin with. */
    private val enough: ((frames: Long) -> Boolean)? = null,
) : AutoCloseable {
    private val capacity = max((capacitySec * SAMPLE_RATE).toInt(), 4 * SAMPLE_RATE)
    private val ring = ShortArray(2 * capacity)
    /** Frames behind the playhead that stay readable for the visualiser. */
    private val history = 8192
    private val room = capacity - history
    private val lowWater = (room * 0.7).toLong()
    private val cushion = min(SAMPLE_RATE / 100L * (cushionMs / 10), SIDE - FADE - CHUNK.toLong())

    private var source: AudioSource? = source
    private var write = startFrame
    private var sourceEnded = false

    @Volatile private var limit = startFrame
    @Volatile private var read = startFrame
    @Volatile private var end = Long.MAX_VALUE
    @Volatile private var halted = false
    @Volatile private var inRead = false
    @Volatile private var filling = true
    @Volatile private var closed = false
    @Volatile private var readyAt = startFrame + readyMs * SAMPLE_RATE / 1000L

    @Volatile var underruns = 0L; private set
    @Volatile var isReady = false; private set
    @Volatile var isPaused = false; private set
    /** Set when the source threw, until another one takes over. What was buffered still plays. */
    @Volatile var failure: Throwable? = null; private set
    /** Number of completed hot swaps. */
    @Volatile var swaps = 0; private set

    private class Request(val seekTo: Long, val onDone: ((Long) -> Unit)?, val factory: (Long) -> AudioSource)
    private val pending = AtomicReference<Request?>(null)

    private val work = FloatArray(2 * CHUNK)
    private val side = FloatArray(2 * SIDE)
    private val lcg = Dither()
    private val fadeOut = FloatArray(FADE)
    private val fadeIn = FloatArray(FADE)

    private val thread: Thread?

    init {
        for (i in 0 until FADE) {
            val u = (i + 0.5) / FADE * PI / 2
            fadeOut[i] = cos(u).toFloat(); fadeIn[i] = sin(u).toFloat()
        }
        thread = if (threaded) Thread(::loop, "render-ahead").apply { isDaemon = true; start() } else null
    }

    // ---- consumer side ----

    /** Copies up to [frames] interleaved frames and returns how many were available. Never blocks, never allocates. */
    fun read(out: ShortArray, offset: Int, frames: Int): Int {
        if (isPaused || closed) return 0
        inRead = true
        var done = 0
        if (!halted) {
            var r = read
            while (done < frames) {
                val n = min(min(frames - done, READ_CHUNK).toLong(), limit - r).toInt()
                if (n <= 0) break
                copyOut(r, out, offset + done, n)
                r += n
                read = r
                done += n
            }
            if (done < frames && isReady && r < end) underruns++
        }
        inRead = false
        if (filling.not() && (done == 0 || limit - read < lowWater)) wake()
        return done
    }

    /** Next frame the consumer will get. Subtract the device latency for what is heard right now. */
    val playheadFrame: Long get() = read
    val bufferedFrames: Long get() = max(0, limit - read)
    /** The frame that [replaceFrom] would give its factory now. */
    val swapFrame: Long get() = read + LEAD
    /** Everything the source had to give was played. */
    val isEnded: Boolean get() = read >= end
    /** The source has ended; what is buffered is all there will be. */
    val isComplete: Boolean get() = end != Long.MAX_VALUE

    fun pause() { isPaused = true }
    fun resume() { isPaused = false }

    /** Copies audio around the playhead for display. Returns false when that region is not in the buffer. May run on any thread. */
    fun peek(fromFrame: Long, out: ShortArray, frames: Int): Boolean {
        if (halted || fromFrame < read - history + READ_CHUNK || fromFrame < 0 || fromFrame + frames > limit) return false
        copyOut(fromFrame, out, 0, frames)
        return true
    }

    private fun copyOut(from: Long, out: ShortArray, offset: Int, frames: Int) {
        val p = (from % capacity).toInt()
        val a = min(frames, capacity - p)
        System.arraycopy(ring, 2 * p, out, 2 * offset, 2 * a)
        if (a < frames) System.arraycopy(ring, 0, out, 2 * (offset + a), 2 * (frames - a))
    }

    // ---- control, any thread ----

    /**
     * Swaps the future for a new source, e.g. after a mixer change. [factory] gets the frame its source has to start at, about 250 ms
     * after the playhead, and runs on the producer thread. The old audio keeps playing until the new one is ready;
     * the two are joined with a 120 ms equal-power crossfade. When called again before that, only the latest request counts.
     * [onDone] runs on the producer thread once the swap really happened, with the frame [factory] was given.
     */
    fun replaceFrom(onDone: ((Long) -> Unit)? = null, factory: (frame: Long) -> AudioSource) {
        // A swap asked for during a seek must not lose the seek target.
        while (true) {
            val old = pending.get()
            if (pending.compareAndSet(old, Request(old?.seekTo ?: -1, onDone, factory))) break
        }
        wake()
    }

    /** Drops everything buffered and goes on at [frame]. Silent until ready again; prefer [replaceFrom] for changes while playing. */
    fun seek(frame: Long, factory: (frame: Long) -> AudioSource) {
        pending.set(Request(frame, null, factory))
        wake()
    }

    /** Waits for the first [readyMs] of audio. Not for the audio thread. */
    fun awaitReady(timeoutMs: Long): Boolean {
        val until = System.nanoTime() + timeoutMs * 1_000_000
        while (!isReady && !closed && System.nanoTime() < until) LockSupport.parkNanos(1_000_000)
        return isReady
    }

    override fun close() {
        closed = true
        wake()
    }

    private fun wake() { LockSupport.unpark(thread) }

    // ---- producer side ----

    private fun loop() {
        var urgent = true
        onPace?.invoke(true)
        while (!closed) {
            val now = isUrgent(urgent)
            if (now != urgent) { urgent = now; onPace?.invoke(now) }
            if (!pump()) LockSupport.parkNanos(this, IDLE_NANOS)
        }
        source = null
    }

    private fun isUrgent(before: Boolean): Boolean =
        pending.get() != null || !sourceEnded && bufferedFrames < (if (before) PLENTY else SCARCE)

    /** One unit of work: a swap, a seek or one chunk. Returns false when there is nothing to do. */
    fun pump(): Boolean {
        val r = pending.get()
        try {
            if (r != null) { if (r.seekTo >= 0) doSeek(r) else trySwap(r); return true }
            return fillChunk()
        } catch (t: Throwable) {
            failure = t
            source = null; sourceEnded = true
            end = write
            limit = write
            halted = false
            isReady = true
            tell(r, t)
            return true
        }
    }

    /** Only the latest request counts. Where one has arrived meanwhile it decides how it goes on, and tells for itself if it cannot be made either. */
    private fun tell(r: Request?, t: Throwable) {
        pending.compareAndSet(r, null)
        if (pending.get() == null) onError?.invoke(t)
    }

    private fun fillChunk(): Boolean {
        if (sourceEnded) { filling = false; return false }
        val ahead = write - read
        if (!filling) { if (ahead < lowWater) filling = true else return false }
        val space = room - ahead
        if (space < CHUNK) { filling = false; return false }
        val s = source ?: return false
        val n = s.render(work, 0, CHUNK)
        store(work, 0, n)
        limit = write
        if (n < CHUNK) finish()
        ready()
        return true
    }

    private fun finish() { sourceEnded = true; end = write }

    private fun ready() {
        if (!isReady && (sourceEnded || limit >= readyAt && enough?.invoke(limit - read) != false)) isReady = true
    }

    private fun store(buf: FloatArray, from: Int, frames: Int) {
        var p = (write % capacity).toInt()
        for (i in from until from + frames) {
            ring[2 * p] = lcg.quantize(buf[2 * i])
            ring[2 * p + 1] = lcg.quantize(buf[2 * i + 1])
            if (++p == capacity) p = 0
        }
        write += frames
    }

    private fun doSeek(r: Request) {
        halted = true
        // The consumer raises inRead before it looks at halted, so once it is down here no copy is running.
        while (inRead) Thread.yield()
        val s = r.factory(r.seekTo)
        if (!pending.compareAndSet(r, null)) return
        source = s
        sourceEnded = false
        filling = true
        isReady = false
        end = Long.MAX_VALUE
        failure = null
        write = r.seekTo; read = r.seekTo; limit = r.seekTo
        readyAt = r.seekTo + readyMs * SAMPLE_RATE / 1000L
        halted = false
        r.onDone?.invoke(r.seekTo)
    }

    /** A new source that fails must not take the music down: the old one simply goes on. */
    private fun trySwap(r: Request) { try { doSwap(r) } catch (t: Throwable) { tell(r, t) } }

    private fun doSwap(r: Request) {
        val from = swapFrame
        val fresh = r.factory(from)
        var base = from // output frame of side[0]
        var have = 0
        var freshEnded = false
        while (true) {
            if (closed || pending.get() !== r) return // superseded: the old audio is untouched
            val at = max(from, read + MARGIN)
            // The playhead kept moving while we rendered: drop what is already too late.
            if (at > base) {
                val drop = min(at - base, have.toLong()).toInt()
                System.arraycopy(side, 2 * drop, side, 0, 2 * (have - drop))
                base += drop; have -= drop
            }
            if (base == at && (have >= FADE + max(CUSHION, cushion - (at - from)) || freshEnded)) {
                if (!splice(at, have, r)) continue
                source = fresh
                sourceEnded = freshEnded
                if (freshEnded) end = write
                break
            }
            if (freshEnded) { base = at; continue }
            // Skip in large steps when late, build up in small ones so that the playhead is checked often.
            val want = min(CHUNK, SIDE - have)
            val n = fresh.render(side, have, want)
            have += n
            if (n < want) freshEnded = true
        }
        filling = true
        failure = null
        swaps++
        ready()
        r.onDone?.invoke(from)
    }

    private fun splice(at: Long, have: Int, r: Request): Boolean {
        // The old source has to cover the fade if the buffer is nearly empty.
        while (write < at + FADE && !sourceEnded) {
            val n = source?.render(work, 0, CHUNK) ?: 0
            store(work, 0, n)
            limit = write
            if (n < CHUNK) finish()
        }
        while (write < at + FADE) { work.fill(0f); store(work, 0, min(CHUNK.toLong(), at + FADE - write).toInt()) }

        val before = limit
        limit = min(before, at)
        if (read + READ_CHUNK > at) { limit = before; return false }
        if (!pending.compareAndSet(r, null)) { limit = before; return false }
        write = at
        var p = (at % capacity).toInt()
        val n = min(FADE, have)
        for (i in 0 until FADE) {
            val a = fadeOut[i]; val b = fadeIn[i]
            val l = if (i < n) side[2 * i] * b else 0f
            val q = if (i < n) side[2 * i + 1] * b else 0f
            ring[2 * p] = lcg.quantize(ring[2 * p] * (a / 32768f) + l)
            ring[2 * p + 1] = lcg.quantize(ring[2 * p + 1] * (a / 32768f) + q)
            if (++p == capacity) p = 0
        }
        write += FADE
        if (have > FADE) store(side, FADE, have - FADE)
        end = Long.MAX_VALUE
        limit = write
        return true
    }

    private companion object {
        const val CHUNK = 2048
        const val READ_CHUNK = 2048
        const val FADE = SAMPLE_RATE * 120 / 1000
        const val LEAD = SAMPLE_RATE / 4L
        /** Closest a splice may get to the playhead. */
        const val MARGIN = SAMPLE_RATE * 100 / 1000L
        const val CUSHION = SAMPLE_RATE * 200L / 1000
        const val SIDE = 2 * SAMPLE_RATE
        const val PLENTY = 20L * SAMPLE_RATE
        const val SCARCE = 8L * SAMPLE_RATE
        const val IDLE_NANOS = 5_000_000_000L // only a safety net; reads and requests wake the thread
    }
}

/** Float to 16 bit with triangular dither. Digital silence stays silent. */
internal class Dither {
    private var s = 0x12345678

    fun quantize(x: Float): Short {
        if (x == 0f) return 0
        s = s * 1664525 + 1013904223
        val a = s ushr 16
        s = s * 1664525 + 1013904223
        val b = s ushr 16
        val v = x * 32767f + (a - b) * (1f / 65536f)
        val r = if (v >= 0f) (v + 0.5f).toInt() else -((0.5f - v).toInt())
        return (if (r > 32767) 32767 else if (r < -32768) -32768 else r).toShort()
    }
}
