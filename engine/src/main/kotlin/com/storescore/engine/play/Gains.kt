package com.storescore.engine.play

import com.storescore.engine.session.AudioEvent
import com.storescore.engine.session.DuckState
import com.storescore.engine.session.Ducking
import com.storescore.engine.session.closingCurve
import kotlin.math.pow

/**
 * Volume, ducking and the sleep timer's fade as one gain for the output device. They sit behind the buffer, so they act at once.
 * [at] neither allocates nor locks. Times are milliseconds of a steady clock.
 */
class Gains {
    @Volatile var duck = DuckState(); private set
    var volume = 1f; private set
    @Volatile private var level = Ramp(1f, 1f, 0)
    @Volatile private var sleepEnd = Long.MAX_VALUE
    @Volatile private var sleepFade = 1L

    private class Ramp(val from: Float, val to: Float, val start: Long) {
        fun at(ms: Long) = from + (to - from) * ((ms - start).toFloat() / VOLUME_MS).coerceIn(0f, 1f)
    }

    fun setVolume(v: Float, ms: Long) {
        volume = v.coerceIn(0f, 1f)
        level = Ramp(level.at(ms), volume, ms)
    }

    fun onAudio(event: AudioEvent, ms: Long) { duck = Ducking.reduce(duck, event, ms) }

    fun restoreDuck(state: DuckState) { duck = state }

    fun setSleep(endMs: Long?, fadeMs: Long = 1) { sleepFade = fadeMs.coerceAtLeast(1); sleepEnd = endMs ?: Long.MAX_VALUE }

    fun at(ms: Long): Float {
        val db = Ducking.gainDb(duck, ms)
        var g = level.at(ms) * if (db == 0f) 1f else 10f.pow(db / 20f)
        val end = sleepEnd
        if (end != Long.MAX_VALUE) g *= closingCurve(((end - ms).toDouble() / sleepFade).coerceIn(0.0, 1.0))
        return g
    }

    /** False while something is moving, or about to within [aheadMs]. */
    fun steady(ms: Long, aheadMs: Long = 0): Boolean =
        ms - level.start >= VOLUME_MS && ms - duck.rampStartMs >= Ducking.UP_MS && (sleepEnd == Long.MAX_VALUE || sleepEnd - ms - aheadMs > sleepFade)

    private companion object { const val VOLUME_MS = 80L }
}
