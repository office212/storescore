package com.storescore.app.playback

import com.storescore.app.core.Audition
import com.storescore.app.system.Log
import com.storescore.engine.play.Auditions
import com.storescore.engine.play.Sample
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Plays 15-second samples on a line of its own while the music rests. A new sample replaces the one before it. */
class SamplePlayer(private val auditions: Auditions, private val speakers: Speakers, private val hold: (Boolean) -> Unit) {
    private val now = MutableStateFlow<Audition?>(null)
    val state: StateFlow<Audition?> = now
    @Volatile var onState: () -> Unit = {}
    private fun show(a: Audition?) { now.value = a; onState() }
    private var job: Job? = null

    @Synchronized fun style(id: String) = toggle(Audition(id, null, 0f)) { auditions.style(id) }
    @Synchronized fun instrument(id: String) = toggle(Audition("", id, 0f)) { auditions.instrument(id) }

    @Synchronized fun stop() { job?.cancelled = true; job = null; if (now.value != null) { show(null); hold(false) } }

    private fun toggle(what: Audition, make: () -> Sample) {
        val same = now.value?.let { it.styleId == what.styleId && it.instrumentId == what.instrumentId } == true
        job?.cancelled = true
        if (same) return stop()
        show(what)
        job = Job(what, make).also { it.start() }
    }

    @Synchronized private fun progress(j: Job, p: Float) { if (job === j) show(j.what.copy(progress = p)) }
    @Synchronized private fun rest(j: Job) { if (job === j) hold(true) }
    @Synchronized private fun finished(j: Job) { if (job === j) stop() }

    private inner class Job(val what: Audition, private val make: () -> Sample) : Thread("sample") {
        @Volatile var cancelled = false
        /** When the speaker last took something. */
        @Volatile private var alive = 0L
        init { isDaemon = true; priority = MAX_PRIORITY }

        override fun run() {
            var speaker: Speaker? = null
            try {
                val sample = make()
                val buf = FloatArray(2 * CHUNK); val pcm = ShortArray(2 * CHUNK)
                var written = 0L; var fade = 1f
                while (written < sample.frames && fade > 0f) {
                    val n = sample.source.render(buf, 0, CHUNK)
                    if (n == 0) break
                    // A replaced sample goes down within three blocks instead of being cut.
                    val to = if (cancelled) maxOf(0f, fade - 0.34f) else fade
                    for (i in 0 until 2 * n) pcm[i] = (buf[i] * (fade + (to - fade) * (i / 2 + 1) / n) * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    fade = to
                    // The music goes on until the sample is ready to take over.
                    val s = speaker ?: if (cancelled) return else speakers.open(AudioOutput.BUFFER_MS).also { speaker = it; alive = AudioOutput.now(); rest(this); watch(it) }
                    if (s.write(pcm, 0, n) < n) return
                    alive = AudioOutput.now()
                    written += n
                    progress(this, (written - s.pending).toFloat() / sample.frames)
                }
                val s = speaker ?: return
                val until = AudioOutput.now() + 2 * AudioOutput.BUFFER_MS
                while (s.pending > 0 && AudioOutput.now() < until) { sleep(20); progress(this, (written - s.pending).toFloat() / sample.frames) }
            } catch (e: Throwable) { Log.error("sample ${what.styleId}${what.instrumentId.orEmpty()}", e) } finally {
                try { speaker?.close() } catch (_: Throwable) { }
                finished(this)
            }
        }

        /** As for the music: a speaker that takes nothing for seconds is dead without saying so, and closing it wakes the one who waits. The music rests for this. */
        private fun watch(s: Speaker) = Thread({
            while (isAlive) { sleep(500); if (AudioOutput.now() - alive > 3000) { try { s.close() } catch (_: Throwable) { }; break } }
        }, "sample-watch").apply { isDaemon = true }.start()
    }

    private companion object { const val CHUNK = 1024 }
}
