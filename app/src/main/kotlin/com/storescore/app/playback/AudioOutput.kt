package com.storescore.app.playback

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioRouting
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.storescore.engine.model.SAMPLE_RATE
import java.util.concurrent.locks.LockSupport

/** Where the output gets its audio. Called on the output thread; must neither block nor allocate. */
interface PcmFeed {
    fun read(out: ShortArray, offset: Int, frames: Int): Int
    /** Changes when the audio has nothing to do with what was read before, so leftovers have to go. */
    val generation: Int
}

/**
 * Owns the AudioTrack and the thread that fills it. The track only ever copies finished audio, so this thread does almost nothing.
 *
 * Volume, ducking and fades act on the track itself, behind its buffer: they are heard at once even when the buffer holds seconds.
 */
class AudioOutput(
    private val feed: PcmFeed,
    /** Runs volume ramps and route callbacks. */
    private val control: Handler,
    private val gain: (nowMs: Long) -> Float,
    private val gainIsSteady: (nowMs: Long) -> Boolean,
) {
    @Volatile private var active = false
    @Volatile private var quit = false
    private var screenOn = true
    private var inView = false
    @Volatile private var bufferMs = bufferFor(screenOn, inView)
    private var track: AudioTrack? = null
    private val lock = Any()
    private var written = 0L
    private var headHigh = 0L
    private var headLow = 0L
    private var generation = -1

    /** elapsedRealtime of the first write after [start], 0 before it. Read by the start-up test. */
    @Volatile var firstWriteMs = 0L; private set
    @Volatile var restarts = 0; private set
    @Volatile var deviceUnderruns = 0; private set
    @Volatile var route: AudioDeviceInfo? = null; private set

    // Fade at the edges of a pause, 0..1.
    private var gateFrom = 0f; private var gateTo = 0f; private var gateMs = 0L

    private val thread = Thread(::loop, "audio-out").apply { start() }

    fun start() {
        if (active) return
        firstWriteMs = 0
        active = true
        gate(1f)
        LockSupport.unpark(thread)
    }

    /** Fades out within a tenth of a second and keeps what was not heard yet for [start]. */
    fun stop() {
        if (!active) return
        active = false
        gate(0f)
    }

    /** With the screen off nobody waits for a fader, so the processor may sleep longer between refills. */
    fun setScreenOn(on: Boolean) = synchronized(lock) { screenOn = on; resize() }

    /** Whether the app itself can be seen. Only then can somebody move a fader and expect to hear it at once. */
    fun setInView(on: Boolean) = synchronized(lock) { inView = on; resize() }

    private fun resize() { bufferMs = bufferFor(screenOn, inView); track?.let(::sizeBuffer) }

    /** Frames written but not heard yet. Any thread. */
    fun latencyFrames(): Long = synchronized(lock) {
        val t = track ?: return 0
        val head = try { t.playbackHeadPosition.toLong() and 0xFFFFFFFFL } catch (_: IllegalStateException) { return 0 }
        if (head < headLow) headHigh += 1L shl 32 // the counter has 32 bits, enough for 27 hours
        headLow = head
        (written - headHigh - head).coerceIn(0, SAMPLE_RATE * 4L)
    }

    /** Call after changing anything that [gain] depends on. */
    fun gainChanged() { control.removeCallbacks(ramp); ramp.run() }

    fun release() { quit = true; active = false; LockSupport.unpark(thread); control.removeCallbacks(ramp) }

    private fun gate(to: Float) {
        val now = SystemClock.elapsedRealtime()
        gateFrom = gateAt(now); gateTo = to; gateMs = now
        gainChanged()
    }

    private fun gateAt(now: Long) = gateFrom + (gateTo - gateFrom) * ((now - gateMs) / GATE_MS.toFloat()).coerceIn(0f, 1f)

    private val ramp = object : Runnable {
        override fun run() {
            val now = SystemClock.elapsedRealtime()
            val gate = gateAt(now)
            synchronized(lock) {
                val t = track
                if (t != null) try {
                    t.setVolume(gain(now) * gate)
                    if (gate == 0f && !active && t.playState == AudioTrack.PLAYSTATE_PLAYING) t.pause()
                } catch (_: IllegalStateException) { }
            }
            if (now - gateMs < GATE_MS + 20 || active && !gainIsSteady(now)) control.postDelayed(this, 12)
        }
    }

    // ---- output thread ----

    private fun loop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val buf = ShortArray(2 * CHUNK)
        var failures = 0
        while (!quit) {
            if (!active) { LockSupport.parkNanos(this, 500_000_000); continue }
            val t = try { ready() } catch (e: Exception) {
                // The audio system is restarting or out of tracks. It comes back; until then trying more often helps nobody.
                if (failures++ % 20 == 0) Log.w(TAG, "no audio output", e)
                LockSupport.parkNanos(minOf(50L shl minOf(failures, 5), 1000L) * 1_000_000)
                continue
            }
            val n = feed.read(buf, 0, CHUNK)
            if (n == 0) { LockSupport.parkNanos(4_000_000); continue }
            var done = 0
            var stuckSince = 0L
            while (done < n && !quit) {
                val w = t.write(buf, 2 * done, 2 * (n - done), AudioTrack.WRITE_BLOCKING)
                if (w < 0) { Log.w(TAG, "audio output died: $w"); drop(); restarts++; break }
                if (w == 0) {
                    // Paused in the middle of a block: the rest waits here until the music goes on, unless that is other music by then.
                    LockSupport.parkNanos(if (active) 2_000_000 else 20_000_000)
                    if (active) {
                        // A playing track that takes nothing for seconds is dead without saying so. Better a new one than a silent shop.
                        val now = SystemClock.elapsedRealtime()
                        if (stuckSince == 0L) stuckSince = now
                        if (now - stuckSince > STUCK_MS) { Log.w(TAG, "audio output takes nothing, replaced"); drop(); restarts++; break }
                    } else stuckSince = 0L
                    if (active) { val g = generation; try { ready() } catch (_: Exception) { drop(); break }; if (g != generation) break }
                    continue
                }
                stuckSince = 0L
                done += w / 2
                synchronized(lock) { written += w / 2 }
                failures = 0
                if (firstWriteMs == 0L) { firstWriteMs = SystemClock.elapsedRealtime(); Log.i(TAG, "first audio written") }
            }
        }
        drop()
    }

    private fun ready(): AudioTrack {
        synchronized(lock) {
            val now = feed.generation
            var t = track
            if (t != null && now != generation) { t.pause(); t.flush(); written = 0; headHigh = 0; headLow = 0 }
            generation = now
            if (t == null) {
                t = create()
                track = t; written = 0; headHigh = 0; headLow = 0
                t.setVolume(gain(SystemClock.elapsedRealtime()) * gateAt(SystemClock.elapsedRealtime()))
                t.addOnRoutingChangedListener(AudioRouting.OnRoutingChangedListener { r -> r.routedDevice?.let { route = it } }, control)
            }
            // Not while it is empty: Android takes a track that plays nothing for broken and switches it off.
            if (written > 0 && t.playState != AudioTrack.PLAYSTATE_PLAYING) t.play()
            val u = t.underrunCount
            if (u > deviceUnderruns) Log.w(TAG, "output ran dry, $u times on this track")
            deviceUnderruns = u
            return t
        }
    }

    private fun create(): AudioTrack {
        val format = AudioFormat.Builder().setSampleRate(SAMPLE_RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
        val min = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder().setAudioAttributes(MUSIC).setAudioFormat(format).setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(maxOf(2 * min, ASLEEP_MS * SAMPLE_RATE / 1000 * 4)).build()
        check(t.state == AudioTrack.STATE_INITIALIZED) { "AudioTrack not initialised" }
        sizeBuffer(t)
        // Otherwise the first sound waits until the whole buffer is full.
        if (Build.VERSION.SDK_INT >= 31) t.setStartThresholdInFrames(SAMPLE_RATE / 10)
        return t
    }

    private fun sizeBuffer(t: AudioTrack) {
        val min = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT) / 4
        t.setBufferSizeInFrames(maxOf(min, bufferMs * SAMPLE_RATE / 1000))
    }

    private fun drop() = synchronized(lock) { track?.release(); track = null; written = 0; headHigh = 0; headLow = 0 }

    companion object {
        private const val TAG = "StoreScore"
        private const val CHUNK = 2205 // 50 ms
        private const val IN_VIEW_MS = 250
        /** Android's memory management can stop all threads of the app for a quarter of a second while the phone is busy, for instance after it started. */
        private const val AWAKE_MS = 1000
        private const val ASLEEP_MS = 2500
        private const val GATE_MS = 110L
        private const val STUCK_MS = 3000L
        internal fun bufferFor(screenOn: Boolean, inView: Boolean) = if (!screenOn) ASLEEP_MS else if (inView) IN_VIEW_MS else AWAKE_MS
        val MUSIC: AudioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    }
}
