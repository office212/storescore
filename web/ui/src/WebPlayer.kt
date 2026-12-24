package com.storescore.app.playback

import com.storescore.app.core.Audition
import com.storescore.app.core.Player
import com.storescore.app.core.PlayerState
import com.storescore.app.data.StoredSession
import com.storescore.app.system.ask
import com.storescore.app.system.keep
import com.storescore.app.system.quiet
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.session.SessionSource
import com.storescore.web.Ask
import com.storescore.web.Tell
import com.storescore.web.Wire
import com.storescore.web.js.warn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The player as the screens see it. The music itself is made in a worker; see web/player. */
class WebPlayer : Player {
    private var engine = EngineState()
    private var sample: Audition? = null
    private val states = MutableStateFlow(PlayerState())
    override val state: StateFlow<PlayerState> = states
    /** How much of the recordings that a start waits for is here, or null when nothing waits. */
    val loading = MutableStateFlow<Float?>(null)
    /** The recordings cannot be reached at all. */
    val cutOff = MutableStateFlow(false)
    /** The server has a newer version of all this. */
    val stale = MutableStateFlow(false)
    private var heard = FloatArray(0)

    fun hear(text: String) {
        when (val t = Wire.decodeFromString(Tell.serializer(), text)) {
            is Tell.State -> { engine = t.state.state(); show() }
            is Tell.Sample -> { sample = if (t.styleId == null && t.instrumentId == null) null else Audition(t.styleId ?: "", t.instrumentId, t.progress); show() }
            is Tell.Levels -> heard = t.levels.toFloatArray()
            is Tell.Loading -> loading.value = t.part
            is Tell.Session -> keep(SESSION, t.text)
            is Tell.Reach -> cutOff.value = !t.ok
            Tell.Stale -> stale.value = true
            is Tell.Problem -> warn(t.text)
            else -> Unit
        }
    }
    private fun show() { states.value = playerState(engine, sample) }
    /** What is there before the worker has said anything. */
    fun begin(with: EngineState) { engine = with; show() }
    /** Shown until the worker answers. It may still be on its way here, and a button that seems dead gets pressed twice. */
    private fun soon(status: EngineStatus, source: SessionSource?, title: L10n?) {
        if (source == null || engine.status == EngineStatus.PLAYING) return
        engine = engine.copy(status = status, source = source, sourceTitle = title, now = null, next = null, offerContinue = false); show()
    }
    private fun say(a: Ask) = ask(Wire.encodeToString(Ask.serializer(), a))

    override fun levels() = heard
    override fun expect(source: SessionSource) = say(Ask.Hint(source))
    override fun expect(proposals: List<PieceRequest>) = say(Ask.Proposals(proposals))
    override fun play(source: SessionSource, title: L10n) { soon(EngineStatus.PREPARING, source, title); say(Ask.Play(source, title)) }
    override fun pause() { if (engine.status == EngineStatus.PREPARING) soon(EngineStatus.IDLE, engine.source, engine.sourceTitle); quiet(true); say(Ask.Pause) }
    override fun resume() { quiet(false); say(Ask.Resume) }
    override fun stop() { quiet(true); say(Ask.Stop) }
    override fun next() = say(Ask.Next)
    override fun continueLast() { soon(EngineStatus.PREPARING, engine.source, engine.sourceTitle); resume() }
    // What a finger drags has to answer at once, not after the way to the worker and back.
    override fun setMixer(mixer: MixerState) { engine = engine.copy(mixer = mixer); show(); say(Ask.Mixer(mixer)) }
    override fun setVolume(volume: Float) { engine = engine.copy(volume = volume); show(); say(Ask.Volume(volume)) }
    override fun setSleepTimer(minutes: Int?) = say(Ask.Sleep(minutes))
    override fun audition(styleId: String) = say(Ask.SampleStyle(styleId))
    override fun auditionInstrument(instrumentId: String) = say(Ask.SampleInstrument(instrumentId))
    override fun stopAudition() = say(Ask.SampleStop)
    fun seen(visible: Boolean) = say(Ask.Seen(visible))
    fun library(text: String) = say(Ask.Library(text))

    companion object { const val SESSION = "session" }
}
