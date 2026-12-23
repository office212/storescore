package com.storescore.app.playback

import com.storescore.engine.model.SAMPLE_RATE
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.locks.LockSupport
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine

/** One open way to the loudspeakers, 16-bit stereo. */
interface Speaker {
    /** Waits until everything is taken. Returns fewer frames only when the speaker was closed or broke. */
    fun write(pcm: ShortArray, offset: Int, frames: Int): Int
    /** Frames taken but not heard yet. */
    val pending: Int
    fun close()
}

/** Opens a speaker that holds about [millis] of sound, or throws when the computer has none. */
fun interface Speakers { fun open(millis: Int): Speaker }

/** The computer's own default output, as Java offers it. */
object SystemSpeakers : Speakers {
    private val format = AudioFormat(SAMPLE_RATE.toFloat(), 16, 2, true, false)

    override fun open(millis: Int): Speaker {
        val line: SourceDataLine = AudioSystem.getSourceDataLine(format)
        line.open(format, SAMPLE_RATE * millis / 1000 * 4)
        line.start()
        return LineSpeaker(line)
    }

    private class LineSpeaker(private val line: SourceDataLine) : Speaker {
        private val bytes = ByteArray(1 shl 15)
        private val shorts = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()

        override fun write(pcm: ShortArray, offset: Int, frames: Int): Int {
            var done = 0
            while (done < frames) {
                val n = minOf(frames - done, bytes.size / 4)
                shorts.clear(); shorts.put(pcm, 2 * (offset + done), 2 * n)
                val w = line.write(bytes, 0, 4 * n) / 4
                done += w
                if (w < n) break
            }
            return done
        }
        override val pending get() = if (line.isOpen) (line.bufferSize - line.available()).coerceAtLeast(0) / 4 else 0
        override fun close() { line.close() }
    }
}

/** Takes sound at the speed of a real speaker without making any, and hands it to [listen]. For tests, and for build machines without a sound card. */
class SilentSpeakers(private val speed: Double = 1.0, private val listen: (ShortArray, Int, Int) -> Unit = { _, _, _ -> }) : Speakers {
    override fun open(millis: Int): Speaker = object : Speaker {
        private val room = SAMPLE_RATE * millis / 1000
        private var from = System.nanoTime(); private var written = 0L
        @Volatile private var closed = false
        private fun heard() = ((System.nanoTime() - from) * speed * SAMPLE_RATE / 1e9).toLong()

        override fun write(pcm: ShortArray, offset: Int, frames: Int): Int {
            // It ran dry: a real one plays silence meanwhile.
            if (heard() > written) { from = System.nanoTime(); written = 0 }
            while (written + frames - heard() > room) { if (closed) return 0; LockSupport.parkNanos(2_000_000) }
            if (closed) return 0
            listen(pcm, offset, frames); written += frames
            return frames
        }
        override val pending get() = (written - heard()).coerceIn(0, room.toLong()).toInt()
        override fun close() { closed = true }
    }
}
