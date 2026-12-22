package com.storescore.engine.play

import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Role
import com.storescore.engine.session.SessionSource
import java.time.Instant

enum class EngineStatus { IDLE, PREPARING, PLAYING, PAUSED, /** A program is armed and the shop is closed. */ WAITING, ERROR }

/** Why the music rests. All but [USER] and [TAKEN_OVER] end by themselves. */
enum class PauseCause { USER, /** A call or a voice message. */ INTERRUPTED, /** Another app plays now. */ TAKEN_OVER, OUTPUT_LOST }

data class PlayingTrack(
    /** With the mixer that is really in use, so saving it saves what is heard. */
    val request: PieceRequest,
    val title: L10n,
    val blockName: String?,
    val durationMs: Long,
    val positionMs: Long,
    val parts: List<Pair<Role, String>>,
    /** Share of the track that is composed, rendered and in the buffer or already played. */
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
