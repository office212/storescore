package com.storescore.app.playback

import com.storescore.app.core.Audition
import com.storescore.app.core.NowPlaying
import com.storescore.app.core.Player
import com.storescore.app.core.PlayerState
import com.storescore.app.core.PlayerStatus
import com.storescore.app.core.UpNext
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.session.SessionSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** The hub as the screens see it. */
class RealPlayer(private val hub: PlaybackHub, private val samples: SamplePlayer, scope: CoroutineScope) : Player {
    override val state: StateFlow<PlayerState> =
        combine(hub.state, samples.state, ::playerState).stateIn(scope, SharingStarted.Eagerly, playerState(hub.state.value, null))

    override fun levels(): FloatArray = hub.levels()
    override fun expect(source: SessionSource) = hub.expect(source)
    override fun expect(proposals: List<PieceRequest>) = hub.expect(proposals)
    override fun play(source: SessionSource, title: L10n) { samples.stop(); hub.play(source, title) }
    override fun pause() = hub.pause()
    override fun resume() { samples.stop(); hub.resume() }
    override fun stop() { samples.stop(); hub.stop() }
    override fun next() { samples.stop(); hub.next() }
    override fun continueLast() = resume()
    override fun setMixer(mixer: MixerState) = hub.setMixer(mixer)
    override fun setVolume(volume: Float) = hub.setVolume(volume)
    override fun setSleepTimer(minutes: Int?) = hub.setSleep(minutes)
    override fun audition(styleId: String) = samples.style(styleId)
    override fun auditionInstrument(instrumentId: String) = samples.instrument(instrumentId)
    override fun stopAudition() = samples.stop()
}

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
