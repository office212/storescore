package com.storescore.app.playback

import com.storescore.app.system.Log
import com.storescore.engine.model.SAMPLE_RATE
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.locks.LockSupport

/** Where the output gets its audio. Called on the output thread; must neither block nor allocate. */
interface PcmFeed {
    fun read(out: ShortArray, offset: Int, frames: Int): Int
    /** Changes when the audio has nothing to do with what was read before, so leftovers have to go. */
    val generation: Int
}

/**
 * Copies finished music to the speaker. Unlike on Android, loudness is applied to the samples themselves, because not every computer offers a control behind
 * the buffer; so the buffer is short, and a fader is heard after a quarter of a second.
 *
 * A speaker can be pulled out, and a computer can wake up with another one. Whatever happens, this keeps trying until there is sound again.
 */
class AudioOutput(private val speakers: Speakers, private val feed: PcmFeed, private val gain: (nowMs: Long) -> Float) {
    @Volatile private var active = false
    @Volatile private var quit = false
    @Volatile private var speaker: Speaker? = null
    /** When the speaker last took something, or was opened. */
    @Volatile private var alive = 0L
    @Volatile var firstWriteMs = 0L; private set
    @Volatile var restarts = 0; private set

    private val missing = MutableStateFlow(false)
    /** True while there should be music and the computer has no output for it. */
    val silent: StateFlow<Boolean> = missing

    private val thread = Thread(::loop, "audio-out").apply { isDaemon = true; priority = Thread.MAX_PRIORITY; start() }

    fun start() { if (!active) { firstWriteMs = 0; active = true; LockSupport.unpark(thread) } }
    /** Fades out; what is already in the speaker is still heard. */
    fun stop() { active = false }
    fun latencyFrames(): Long = try { speaker?.pending?.toLong() ?: 0 } catch (_: RuntimeException) { 0 }
    fun release() { quit = true; active = false; LockSupport.unpark(thread); thread.join(1000) }

    /** Call about once a second. A speaker that takes nothing for seconds is dead without saying so; closing it wakes the thread that waits for it. */
    fun check(now: Long) {
        val s = speaker ?: return
        if (active && now - alive > STUCK_MS) { Log.warn("the speaker takes nothing, opened again"); alive = now; restarts++; try { s.close() } catch (_: RuntimeException) { } }
    }

    /** Nothing may end this thread, least of all full memory, which is no Exception. The program would say that it plays, and nobody would hear it. */
    private fun loop() { while (!quit) try { turns() } catch (t: Throwable) { try { Log.error("audio", t) } catch (_: Throwable) { }; speaker?.let(::drop); LockSupport.parkNanos(500_000_000) } }

    private fun turns() {
        // The last tenth of a second is always held back: when the music has to end at once, it is what the ending is made of.
        val held = ShortArray(2 * (HOLD + CHUNK)); var have = 0
        var gate = 0f; var level = 0f; var failures = 0; var generation = 0
        while (!quit) {
            if (!active && have == 0) { missing.value = false; rest(); LockSupport.parkNanos(200_000_000); continue }
            val s = speaker ?: try { speakers.open(BUFFER_MS).also { speaker = it; alive = now(); missing.value = false; failures = 0; gate = 0f; level = 0f } } catch (e: Exception) {
                // Nothing to play on, or somebody else holds it. It may come back at any moment.
                if (failures++ == 0) Log.warn("no audio output", e)
                if (failures == 3) missing.value = true
                if (!active) have = 0
                LockSupport.parkNanos(500_000_000)
                continue
            }
            var out = 0
            if (active && (have == 0 || feed.generation == generation)) {
                if (have == 0) generation = feed.generation
                val n = feed.read(held, have, CHUNK)
                have += n
                out = maxOf(0, have - HOLD)
                if (out == 0) {
                    if (n > 0) continue
                    // Nothing new yet. The speaker still has some, and only when that runs out the music has to pause.
                    if (have == 0 || s.pending > LOW) { alive = now(); LockSupport.parkNanos(4_000_000); continue }
                }
            }
            val ending = out == 0
            if (ending) out = have
            gate = if (ending) 0f else minOf(1f, gate + out * 10f / SAMPLE_RATE)
            // From the loudness of the last block to that of this one in a straight line, so that nothing clicks.
            val target = gain(now()) * gate
            if (level != 1f || target != 1f) for (i in 0 until out) {
                val g = level + (target - level) * (i + 1) / out
                held[2 * i] = (held[2 * i] * g).toInt().toShort(); held[2 * i + 1] = (held[2 * i + 1] * g).toInt().toShort()
            }
            level = target
            val w = try { s.write(held, 0, out) } catch (e: RuntimeException) { Log.warn("the speaker failed", e); 0 }
            have -= out
            System.arraycopy(held, 2 * out, held, 0, 2 * have)
            if (w < out) { drop(s); if (!quit) LockSupport.parkNanos(100_000_000); continue }
            alive = now()
            if (firstWriteMs == 0L) { firstWriteMs = alive; Log.info("first audio written") }
        }
        rest()
    }

    /** Lets the last block be heard and gives the speaker back, so that a paused program does not keep a Bluetooth speaker awake or an output busy. */
    private fun rest() {
        val s = speaker ?: return
        val until = now() + BUFFER_MS + 100
        while (now() < until && (try { s.pending } catch (_: RuntimeException) { 0 }) > 0) { if (active) return; LockSupport.parkNanos(10_000_000) }
        drop(s)
    }

    private fun drop(s: Speaker) { speaker = null; try { s.close() } catch (_: Throwable) { } }

    companion object {
        private const val CHUNK = SAMPLE_RATE / 50
        /** Long enough for a busy computer, short enough for a hand on a fader. */
        const val BUFFER_MS = 250
        private const val HOLD = SAMPLE_RATE / 10
        private const val LOW = SAMPLE_RATE / 25
        private const val STUCK_MS = 3000L
        fun now() = System.nanoTime() / 1_000_000
    }
}
