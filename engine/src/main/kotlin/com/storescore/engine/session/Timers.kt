package com.storescore.engine.session

import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.Instant

/** Silence is reached exactly at [endsAt], after a fade of [fadeSec]. */
@Serializable
data class SleepTimer(@Serializable(InstantText::class) val endsAt: Instant, val fadeSec: Int = 30) {
    fun remaining(now: Instant): Duration = Duration.between(now, endsAt).coerceAtLeast(Duration.ZERO)
    fun expired(now: Instant): Boolean = now >= endsAt
    fun extend(by: Duration): SleepTimer = copy(endsAt = endsAt + by)

    fun gain(now: Instant): Float {
        val left = remaining(now)
        val fade = Duration.ofSeconds(fadeSec.coerceAtLeast(0).toLong())
        return if (left.isZero) 0f else if (left >= fade) 1f else closingCurve(left.toMillis().toDouble() / fade.toMillis())
    }

    companion object {
        fun after(now: Instant, length: Duration, fadeSec: Int = 30) = SleepTimer(now + length, fadeSec)
    }
}

enum class AudioEvent {
    /** Another app speaks briefly over the music. */
    DUCK,
    /** A call or a voice message: music stops and comes back by itself. */
    INTERRUPT,
    /** Another app took over for good. Only the user starts the music again. */
    TAKEN_OVER,
    /** The speaker cable or Bluetooth went away. Never blast from the phone's own speaker. */
    OUTPUT_LOST,
    /** The interruption is over. */
    REGAINED,
    /** The shop's own "speak now" button. */
    USER_DUCK, USER_UNDUCK,
    USER_PLAY,
}

/** Times are milliseconds of any steady clock. */
@Serializable
data class DuckState(
    val byApp: Boolean = false,
    val byUser: Boolean = false,
    val paused: Boolean = false,
    /** Whether [AudioEvent.REGAINED] may start the music again. */
    val resumesItself: Boolean = false,
    val rampFromDb: Float = 0f,
    val rampStartMs: Long = 0,
) {
    val targetDb: Float get() = if (byUser) Ducking.USER_DB else if (byApp) Ducking.APP_DB else 0f
}

object Ducking {
    const val APP_DB = -14f
    const val USER_DB = -20f
    const val DOWN_MS = 250L
    /** Coming back slowly is what makes it unobtrusive. */
    const val UP_MS = 1800L

    fun reduce(s: DuckState, event: AudioEvent, nowMs: Long): DuckState {
        val n = when (event) {
            AudioEvent.DUCK -> s.copy(byApp = true)
            AudioEvent.INTERRUPT -> if (s.paused) s else s.copy(paused = true, resumesItself = true)
            AudioEvent.TAKEN_OVER, AudioEvent.OUTPUT_LOST -> s.copy(paused = true, resumesItself = false, byApp = false)
            AudioEvent.REGAINED -> s.copy(byApp = false, paused = s.paused && !s.resumesItself, resumesItself = false)
            AudioEvent.USER_DUCK -> s.copy(byUser = true)
            AudioEvent.USER_UNDUCK -> s.copy(byUser = false)
            AudioEvent.USER_PLAY -> s.copy(paused = false, resumesItself = false, byApp = false, byUser = false)
        }
        // Starting each ramp from wherever the last one had got to avoids a jump.
        return if (n.targetDb == s.targetDb) n else n.copy(rampFromDb = gainDb(s, nowMs), rampStartMs = nowMs)
    }

    fun gainDb(s: DuckState, nowMs: Long): Float {
        val length = if (s.targetDb < s.rampFromDb) DOWN_MS else UP_MS
        val x = ((nowMs - s.rampStartMs).toFloat() / length).coerceIn(0f, 1f)
        return s.rampFromDb + (s.targetDb - s.rampFromDb) * x
    }
}
