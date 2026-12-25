package com.storescore.app.playback

import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import android.util.Log
import com.storescore.app.core.Audition
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.play.Auditions
import com.storescore.engine.play.Sample
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Plays 15-second samples on a track of its own while the music rests. A new sample replaces the one before it. */
class SamplePlayer(private val auditions: Auditions, private val hold: (Boolean) -> Unit) {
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

        override fun run() {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            var track: AudioTrack? = null
            try {
                val sample = make()
                val buf = FloatArray(2 * CHUNK); val pcm = ShortArray(2 * CHUNK)
                var written = 0L
                while (!cancelled && written < sample.frames) {
                    val n = sample.source.render(buf, 0, CHUNK)
                    if (n == 0) break
                    for (i in 0 until 2 * n) pcm[i] = (buf[i] * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    // The music goes on until the sample is ready to take over.
                    val t = track ?: create().also { track = it; rest(this); it.play() }
                    var done = 0
                    while (done < 2 * n && !cancelled) { val w = t.write(pcm, done, 2 * n - done); if (w <= 0) { Log.w("StoreScore", "sample not played: $w"); return }; done += w }
                    written += n
                    progress(this, heard(t) / sample.frames)
                }
                val t = track ?: return
                t.stop() // plays out what is buffered
                while (!cancelled && heard(t) < written - 200) { sleep(40); val h = heard(t); progress(this, h / sample.frames); if (t.playState == AudioTrack.PLAYSTATE_STOPPED && h == 0f) break }
            } catch (e: Throwable) {
                // Full memory is no Exception, and must not take the music of the shop along.
                Log.e("StoreScore", "sample ${what.styleId}${what.instrumentId.orEmpty()}", e)
            } finally {
                track?.let { t ->
                    if (cancelled) try { for (i in 7 downTo 0) { t.setVolume(i / 8f); sleep(8) } } catch (_: Exception) { }
                    t.release()
                }
                finished(this)
            }
        }

        private fun heard(t: AudioTrack) = t.playbackHeadPosition.toFloat()

        private fun create(): AudioTrack {
            val format = AudioFormat.Builder().setSampleRate(SAMPLE_RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()
            val min = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
            return AudioTrack.Builder().setAudioAttributes(AudioOutput.MUSIC).setAudioFormat(format).setBufferSizeInBytes(maxOf(min, SAMPLE_RATE)).build()
        }
    }

    private companion object { const val CHUNK = 1024 }
}
