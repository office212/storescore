package com.storescore.app.playback

import com.storescore.app.core.Audition
import com.storescore.app.core.NowPlaying
import com.storescore.app.core.PlayerState
import com.storescore.app.core.PlayerStatus
import com.storescore.app.core.UpNext
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus

/** The state of the engine in the words of the screens. */
internal fun playerState(s: EngineState, audition: Audition?) = PlayerState(
    status = s.status.toPlayer(), source = s.source, sourceTitle = s.sourceTitle,
    now = s.now?.let { NowPlaying(it.request, it.title, it.request.styleId, it.blockName, it.durationMs, it.positionMs, it.parts, it.composed) },
    next = s.next?.let { UpNext(it.title, it.request.styleId, it.blockName, it.startsAt) },
    endsAt = s.endsAt, nextOpening = s.nextOpening, mixer = s.mixer, sleepEndsAt = s.sleepEndsAt, volume = s.volume,
    audition = audition, offerContinue = s.offerContinue,
)

fun EngineStatus.toPlayer(): PlayerStatus = when (this) {
    EngineStatus.IDLE -> PlayerStatus.IDLE
    EngineStatus.PREPARING -> PlayerStatus.PREPARING
    EngineStatus.PLAYING -> PlayerStatus.PLAYING
    EngineStatus.PAUSED -> PlayerStatus.PAUSED
    EngineStatus.WAITING -> PlayerStatus.WAITING
    EngineStatus.ERROR -> PlayerStatus.ERROR
}
