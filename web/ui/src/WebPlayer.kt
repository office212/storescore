package com.storescore.app.playback

import com.storescore.app.core.Audition
import com.storescore.app.core.Player
import com.storescore.app.core.PlayerState
import com.storescore.app.data.StoredSession
import com.storescore.app.system.ask
import com.storescore.app.system.keep
import com.storescore.app.system.mediaPlace
import com.storescore.app.system.quiet
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.placeFor
import com.storescore.engine.recipe.sameMusic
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
    /** A place that was chosen here, until the worker has heard of it: what it says before that still names the old one. */
    private var place: Pair<PieceRequest, Long>? = null
    private var wishes = 0

    fun hear(text: String) {
        when (val t = Wire.decodeFromString(Tell.serializer(), text)) {
            is Tell.State -> { if (t.sought == wishes) place = null; engine = placed(t.state.state()); show() }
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
    private fun placed(s: EngineState): EngineState {
        val (piece, ms) = place ?: return s; val now = s.now ?: return s
        return if (now.request.sameMusic(piece)) s.copy(now = now.copy(positionMs = ms)) else s
    }
    private fun show() {
        states.value = playerState(engine, sample)
        // Not from the screens: they stand still on a page that nobody sees, and the lock screen belongs to just such a page.
        val now = engine.now; mediaPlace((now?.positionMs ?: 0) / 1000.0, (now?.durationMs ?: 0) / 1000.0, engine.status == EngineStatus.PLAYING)
    }
    /** What is there before the worker has said anything. */
    fun begin(with: EngineState) { engine = with; show() }
    /** Shown until the worker answers. It may still be on its way here, and a button that seems dead gets pressed twice. */
    private fun soon(status: EngineStatus, source: SessionSource?, title: L10n?, offer: Boolean = false) {
        if (source == null || engine.status == EngineStatus.PLAYING) return
        engine = engine.copy(status = status, source = source, sourceTitle = title, now = null, next = null, offerContinue = offer); show()
    }
    private fun say(a: Ask) = ask(Wire.encodeToString(Ask.serializer(), a))

    override fun levels() = heard
    override fun expect(source: SessionSource) = say(Ask.Hint(source))
    override fun expect(proposals: List<PieceRequest>) = say(Ask.Proposals(proposals))
    override fun play(source: SessionSource, title: L10n) { soon(EngineStatus.PREPARING, source, title); say(Ask.Play(source, title)) }
    override fun pause() {
        // Music that was heard before only rests again. A start that is called off leaves nothing.
        if (engine.status == EngineStatus.PREPARING) if (engine.now == null) soon(EngineStatus.IDLE, engine.source, engine.sourceTitle) else { engine = engine.copy(status = EngineStatus.PAUSED); show() }
        quiet(true); say(Ask.Pause)
    }
    override fun resume() { quiet(false); say(Ask.Resume) }
    override fun stop() { soon(EngineStatus.IDLE, engine.source, engine.sourceTitle, offer = true); quiet(true); say(Ask.Stop) }
    override fun next() = say(Ask.Next)
    override fun seek(piece: PieceRequest, positionMs: Long) {
        val now = engine.now?.takeIf { it.request.sameMusic(piece) } ?: return
        val ms = placeFor(positionMs, now.positionMs, now.durationMs) ?: return
        place = piece to ms; engine = placed(engine); show(); say(Ask.Seek(piece, ms, ++wishes))
    }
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
