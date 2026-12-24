package com.storescore.engine.session

import com.storescore.engine.model.MixerState
import com.storescore.engine.model.SAMPLE_RATE
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

@Serializable
enum class SessionStatus { PLAYING, PAUSED_BY_USER, STOPPED_BY_USER }

/** Written every few seconds and on every change. Holds all that is needed to go on after the process is gone. */
@Serializable
data class SessionSnapshot(
    val source: SessionSource,
    /** The anchor the current [track] was planned with. */
    @Serializable(InstantText::class) val anchor: Instant,
    /** Null when nothing has played yet, for example a program started before opening time. */
    val track: PlannedTrack? = null,
    /** Frames of [track] already heard. */
    val positionFrames: Long = 0,
    @Serializable(InstantText::class) val savedAt: Instant,
    val status: SessionStatus = SessionStatus.PLAYING,
    /** The live mixer, which may be ahead of the one in the track's request. */
    val mixer: MixerState = MixerState(),
    /** Owned by the mastering code; opaque here. */
    val levelerState: String = "",
    val volume: Float = 1f,
    val ducking: DuckState = DuckState(),
    val sleepTimer: SleepTimer? = null,
    /** Whether the owner lets the program start by itself at opening time. */
    val autoStart: Boolean = true,
) {
    fun encode(): String = SessionCodec.encode(serializer(), this)

    companion object {
        fun decode(text: String): SessionSnapshot? = SessionCodec.decode(serializer(), text)
    }
}

enum class RestartReason {
    CRASH,
    /** Killed by the system or by a manufacturer's battery manager, and brought back by the service or the watchdog. */
    SYSTEM_KILL,
    BOOT,
    APP_UPDATED,
    /** The opening alarm went off. */
    SCHEDULED_OPENING,
    /** A person opened the app. That alone is never a reason to start music they had stopped. */
    USER_OPENED_APP,
}

enum class SilentReason { CLOSED, PAUSED_BY_USER, STOPPED_BY_USER, SLEEP_TIMER, FINISHED, TOO_LONG_AGO }

sealed interface RecoveryDecision {
    /**
     * Continue [track] at [positionFrames]. Its play length may be shorter than before so that it still ends with the block.
     * For programs, follow it with a plan anchored at [continueAt]; for other sources ask the original plan for the next track.
     */
    data class Resume(val track: PlannedTrack, val positionFrames: Long, val continueAt: Instant?) : RecoveryDecision

    /** Plan the program again from [anchor] and start its first track. */
    data class Rejoin(val anchor: Instant) : RecoveryDecision

    /** Do nothing now. Set the alarm for [nextOpening] if there is one and the owner allows automatic starts. [offerResume]: show a "continue" button. */
    data class Silent(val reason: SilentReason, val nextOpening: Instant?, val offerResume: Boolean) : RecoveryDecision
}

object Recovery {
    /** Longer than this, a program goes back to its schedule instead of the interrupted track. */
    val SHORT: Duration = Duration.ofMinutes(10)

    /** The first track of a block can begin up to 20 seconds before its hour. */
    private val EARLY: Duration = Duration.ofSeconds(25)

    /** An unscheduled session does not come back by itself after this: nobody wants music at 3 am because a flat phone was plugged in. */
    val UNSCHEDULED_LIMIT: Duration = Duration.ofHours(2)

    fun decide(snapshot: SessionSnapshot, now: Instant, reason: RestartReason, zone: ZoneId): RecoveryDecision {
        val schedule = Schedule.of(snapshot.source, zone)
        return if (schedule != null) scheduled(snapshot, schedule, Schedule.clamp(now), reason) else unscheduled(snapshot, now)
    }

    private fun heldBack(s: SessionSnapshot, now: Instant): SilentReason? = when {
        s.status == SessionStatus.PAUSED_BY_USER -> SilentReason.PAUSED_BY_USER
        s.status == SessionStatus.STOPPED_BY_USER -> SilentReason.STOPPED_BY_USER
        s.sleepTimer?.expired(now) == true -> SilentReason.SLEEP_TIMER
        else -> null
    }

    private fun unscheduled(s: SessionSnapshot, now: Instant): RecoveryDecision {
        fun silent(why: SilentReason, offer: Boolean) = RecoveryDecision.Silent(why, null, offer)
        val t = s.track
        if (t == null || (t.crossfadeOutFrames == 0L && s.positionFrames >= t.playFrames)) return silent(SilentReason.FINISHED, false)
        heldBack(s, now)?.let { return silent(it, true) }
        if (Duration.between(s.savedAt, now) > UNSCHEDULED_LIMIT) return silent(SilentReason.TOO_LONG_AGO, true)
        return RecoveryDecision.Resume(t, s.positionFrames.coerceIn(0, t.handoverFrame - t.startFrame), null)
    }

    private fun scheduled(s: SessionSnapshot, schedule: Schedule, now: Instant, reason: RestartReason): RecoveryDecision {
        val saved = Schedule.clamp(s.savedAt)
        val opening = schedule.nextOpening(now)
        fun silent(why: SilentReason) = RecoveryDecision.Silent(why, opening, false)
        val here = schedule.segmentAt(now) ?: return silent(SilentReason.CLOSED)

        // Pausing or a sleep timer holds for the opening it happened in. If the shop has opened anew since, that start is
        // due even when the alarm itself was missed because the phone was off.
        val openedSince = schedule.openSince(now, saved)!! > saved
        if (openedSince) {
            if (s.autoStart && reason != RestartReason.USER_OPENED_APP) return RecoveryDecision.Rejoin(now)
            return silent(heldBack(s, now) ?: SilentReason.TOO_LONG_AGO).copy(offerResume = true)
        }
        heldBack(s, now)?.let { return silent(it).copy(offerResume = true) }

        val away = Duration.between(saved, now).abs()
        if (away >= SHORT || schedule.segmentAt(saved) != here) return RecoveryDecision.Rejoin(now)
        return own(s.track, schedule, now)?.let { resume(s, schedule, it, now) } ?: RecoveryDecision.Rejoin(now)
    }

    /** The hours of the block that a track belongs to which is heard at [at]. Null once they are over: the last track of a block goes on for some seconds. */
    internal fun own(track: PlannedTrack?, schedule: Schedule, at: Instant): Segment? {
        val here = schedule.segmentAt(at) ?: return null
        return if (track?.blockId == here.blockId) here else schedule.segmentAt(here.end)?.takeIf { it.blockId == track?.blockId && Duration.between(at, here.end) < EARLY }
    }

    /** Null when too little of the track is left to be worth it. */
    private fun resume(s: SessionSnapshot, schedule: Schedule, here: Segment, now: Instant): RecoveryDecision? {
        val t = s.track ?: return null
        val fadeSec = (here.content as? BlockContent.OfPlaylist)?.let { safeFade(it.playlist.crossfadeSec) } ?: DEFAULT_CROSSFADE_SEC
        val fade = fadeSec.toLong() * SAMPLE_RATE
        val left = t.playFrames - s.positionFrames
        if (s.positionFrames < 0 || left < fade + 20 * SAMPLE_RATE) return null
        val untilEnd = Duration.between(now, here.end).let { it.seconds * SAMPLE_RATE + it.nano.toLong() * SAMPLE_RATE / 1_000_000_000 }
        if (left - fade >= untilEnd) {
            val tail = if (schedule.segmentAt(here.end) != null) fade else 0
            return RecoveryDecision.Resume(t.copy(playFrames = s.positionFrames + untilEnd + tail, crossfadeOutFrames = tail), s.positionFrames, here.end)
        }
        val handover = left - fade
        val continueAt = now.plusSeconds(handover / SAMPLE_RATE).plusNanos(handover % SAMPLE_RATE * 1_000_000_000 / SAMPLE_RATE)
        return RecoveryDecision.Resume(t.copy(crossfadeOutFrames = fade), s.positionFrames, continueAt)
    }
}
