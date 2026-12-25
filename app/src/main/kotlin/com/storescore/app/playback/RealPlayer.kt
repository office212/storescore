package com.storescore.app.playback

import com.storescore.app.core.Player
import com.storescore.app.core.PlayerState
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.session.SessionSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The hub as the screens see it. */
class RealPlayer(private val hub: PlaybackHub, private val samples: SamplePlayer) : Player {
    private val shown = MutableStateFlow(playerState(hub.state.value, null))
    override val state: StateFlow<PlayerState> = shown.asStateFlow()

    /**
     * Carried on by whoever changes something, not by a coroutine: when memory is full, that one can be lost, and the screens would stand still for good while
     * the music goes on. The hub looks again and again, so what fails once comes with the next look.
     */
    init { hub.onState = ::look; samples.onState = ::look; look() }
    @Synchronized private fun look() { shown.value = playerState(hub.state.value, samples.state.value) }

    override fun levels(): FloatArray = hub.levels()
    override fun expect(source: SessionSource) = hub.expect(source)
    override fun expect(proposals: List<PieceRequest>) = hub.expect(proposals)
    override fun play(source: SessionSource, title: L10n) { samples.stop(); hub.play(source, title) }
    override fun pause() = hub.pause()
    override fun resume() { samples.stop(); hub.resume() }
    override fun stop() { samples.stop(); hub.stop() }
    override fun next() { samples.stop(); hub.next() }
    override fun seek(piece: PieceRequest, positionMs: Long) { samples.stop(); hub.seek(piece, positionMs) }
    override fun continueLast() = resume()
    override fun setMixer(mixer: MixerState) = hub.setMixer(mixer)
    override fun setVolume(volume: Float) = hub.setVolume(volume)
    override fun setSleepTimer(minutes: Int?) = hub.setSleep(minutes)
    override fun audition(styleId: String) = samples.style(styleId)
    override fun auditionInstrument(instrumentId: String) = samples.instrument(instrumentId)
    override fun stopAudition() = samples.stop()
}
