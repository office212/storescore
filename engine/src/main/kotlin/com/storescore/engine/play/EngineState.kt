package com.storescore.engine.play

import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Role
import com.storescore.engine.session.SessionSource
import java.time.Instant

enum class EngineStatus { IDLE, PREPARING, PLAYING, PAUSED, /** A program is armed and the shop is closed. */ WAITING, /** Music could not be made. It is tried again by itself. */ ERROR }

/** Whether music is meant to sound: now, in a moment, or as soon as it can be made again. */
val EngineStatus.shouldPlay: Boolean get() = this == EngineStatus.PREPARING || this == EngineStatus.PLAYING || this == EngineStatus.ERROR

/** Why the music rests. All but [USER] and [TAKEN_OVER] end by themselves. */
enum class PauseCause { USER, /** A call or a voice message. */ INTERRUPTED, /** Another app plays now. */ TAKEN_OVER, OUTPUT_LOST }

/**
 * What is always left of a piece when a place in it is chosen. 16 seconds before its end the rest of it and the beginning of the next one are made in one go, and
 * right after a jump there is little finished music to last through that.
 */
const val SEEK_LEFT_SEC = 30

/** Where a wish for [ms] leads in a piece of [length] that has come to [now]. Null where the music stays as it is: from within its last seconds one only gets back. */
fun placeFor(ms: Long, now: Long, length: Long): Long? {
    val last = maxOf(0, length - SEEK_LEFT_SEC * 1000L)
    return if (now > last && ms >= now) null else ms.coerceIn(0, last)
}

data class PlayingTrack(
    /** With the mixer that is really in use, so saving it saves what is heard. */
    val request: PieceRequest,
    val title: L10n,
    val blockName: String?,
    /** Of the whole piece, as its melody is drawn. A program may leave it before, where a block ends. */
    val durationMs: Long,
    val positionMs: Long,
    val parts: List<Pair<Role, String>>,
    /** How far the track is composed and rendered, as a share of its length. After a jump, what lies before the new place was never made. */
    val composed: Float,
)

data class UpcomingTrack(val request: PieceRequest, val title: L10n, val blockName: String?, val startsAt: Instant?)

data class EngineState(
    val status: EngineStatus = EngineStatus.IDLE,
    val pause: PauseCause? = null,
    val source: SessionSource? = null,
    val sourceTitle: L10n? = null,
    val now: PlayingTrack? = null,
    val next: UpcomingTrack? = null,
    val endsAt: Instant? = null,
    val nextOpening: Instant? = null,
    val mixer: MixerState = MixerState(),
    val sleepEndsAt: Instant? = null,
    val volume: Float = 1f,
    val offerContinue: Boolean = false,
    /** Times the output ran dry since the session started. */
    val underruns: Long = 0,
)
