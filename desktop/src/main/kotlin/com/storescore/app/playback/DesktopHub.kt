package com.storescore.app.playback

import com.storescore.app.core.Library
import com.storescore.app.data.SessionStore
import com.storescore.app.data.StoredSession
import com.storescore.app.reliability.Restart
import com.storescore.app.system.Log
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.play.EngineParts
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.SessionEngine
import com.storescore.engine.play.shouldPlay
import com.storescore.engine.session.RestartReason
import com.storescore.engine.session.SessionSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** What the hub tells the rest of the program. Called on the control thread. */
interface Keeper {
    /** Whether music is meant to sound from now on: then the computer must not fall asleep. */
    fun guard(shouldPlay: Boolean)
}

/**
 * The one player of the program, the desktop's counterpart of the class of the same name in :app. The engine, the rules for coming back and the saved
 * session are the same; a computer has no phone calls, no audio focus and no foreground service, so those parts are missing here.
 *
 * All work happens on the control thread. Public methods post there and return at once.
 */
class PlaybackHub(
    parts: EngineParts, private val library: Library, private val store: SessionStore, private val keeper: Keeper, speakers: Speakers = SystemSpeakers,
    private val now: () -> Instant = Instant::now,
) {
    private val control = ScheduledThreadPoolExecutor(1) { r -> Thread(r, "playback-control").apply { isDaemon = true; priority = Thread.NORM_PRIORITY + 2 } }
        .apply { removeOnCancelPolicy = true; executeExistingDelayedTasksAfterShutdownPolicy = false }

    private val engine: SessionEngine = SessionEngine(
        parts, now, AudioOutput::now, ZoneId::systemDefault, latencyFrames = { output.latencyFrames() },
        onRenderPace = { urgent -> renderUrgent = urgent; Thread.currentThread().priority = if (urgent) Thread.NORM_PRIORITY + 2 else Thread.NORM_PRIORITY - 1 },
        onProblem = { Log.error("music could not be made", it) },
    )
    private val output: AudioOutput = AudioOutput(speakers, object : PcmFeed {
        override fun read(out: ShortArray, offset: Int, frames: Int) = engine.read(out, offset, frames)
        override val generation get() = engine.generation
    }, { engine.gains.at(it) })
    val noSpeaker: StateFlow<Boolean> get() = output.silent

    private val preparation = Preparation(parts, { library.data.value }, { engine.isSounding }, { renderUrgent && engine.isSounding })
    private val states = MutableStateFlow(EngineState())
    val state: StateFlow<EngineState> = states.asStateFlow()
    /** Called after every look at the engine, on the thread that looked. */
    @Volatile var onState: () -> Unit = {}

    /** When the running music was asked for, and when its first sound was written. */
    @Volatile var askedMs = 0L; private set
    val firstSoundMs: Long get() = output.firstWriteMs

    /** The running music is short of buffered audio, so nothing else may take the processor. */
    @Volatile private var renderUrgent = false
    private var sounding = false
    private var savedMs = 0L
    private var saved: StoredSession? = null
    private var guarded = false
    private var loaded = false
    private var dirty = false
    private var dueMs = Long.MAX_VALUE

    // ---- commands, any thread ----

    fun play(source: SessionSource, title: L10n?) = act(true, "play") { engine.play(source, title) }
    fun resume() = act(true, "resume") { load(); engine.resume() }
    fun pause() = act(name = "pause") { engine.pause() }
    fun stop() = act(name = "stop") { load(); engine.stop() }
    fun next() = act(true, "next") { load(); if (states.value.status == EngineStatus.IDLE) engine.resume() else engine.next() }
    /** Another place in the piece that is heard. Music that rests goes on resting. */
    fun seek(piece: PieceRequest, positionMs: Long) = act(name = "another place") { engine.seek(piece, positionMs) }
    fun setMixer(m: MixerState) = nudge { engine.setMixer(m) }
    fun setVolume(v: Float) = nudge { engine.setVolume(v) }
    fun setSleep(minutes: Int?) = act { engine.setSleepTimer(minutes?.let { Duration.ofMinutes(it.toLong()) }) }
    /** Rests while a sample plays. */
    fun hold(on: Boolean) = act { engine.hold(on) }
    fun levels(): FloatArray = engine.levels()

    /** For an opened window: shows the last session. Music that was cut off a moment ago goes on; music somebody stopped does not. */
    fun peek(safe: Boolean) = post { if (!loaded) { settings(); restore(RestartReason.USER_OPENED_APP, safe); settle(false) }; prepare() }

    fun prepare() = post {
        // After a failure memory may be what was missing, and the next try needs it more.
        if (engine.isSounding || states.value.status.shouldPlay) return@post
        val last = if (states.value.offerContinue) engine.snapshot() else null
        preparation.begin(last?.let { s -> { now -> engine.prepareResume(s, now) } })
    }

    fun expect(source: SessionSource) = post { if (!engine.isSounding && states.value.status != EngineStatus.ERROR) preparation.hint(source) }
    fun expect(proposals: List<PieceRequest>) = preparation.propose(proposals)

    /** After the computer was switched on, or when the shop opens. Music somebody chose, or paused, is left alone. */
    fun recover(reason: RestartReason, safe: Boolean) = act(true, "recover: $reason") {
        // A pause of yesterday does not hold for today.
        if (states.value.status == EngineStatus.PAUSED) beat()
        if (!Restart.isFree(engine.state(), saved, reason, now())) return@act
        engine.calmStart = reason == RestartReason.BOOT
        restore(reason, safe)
    }

    /** The computer slept, or its clock was changed. */
    fun clockChanged() = act(name = "clock changed") { beat() }

    /** Saves and falls silent. Waits, because the program ends right after this. */
    fun close() {
        try { control.submit { if (loaded) { dirty = true; save(true) }; row.cancel(false) }.get(3, TimeUnit.SECONDS) } catch (e: Exception) { Log.warn("not saved at the end", e) }
        control.shutdown(); output.release(); engine.close()
    }

    // ---- control thread ----

    /** Whatever goes wrong here, somebody has to look after the music again in a moment. */
    private fun post(what: () -> Unit) { if (!control.isShutdown) control.execute { try { what() } catch (t: Throwable) { later(1000L); Log.error("control", t) } } }

    private fun act(starts: Boolean = false, name: String? = null, what: () -> Unit) {
        if (name != null) Log.info("command $name")
        if (starts) askedMs = AudioOutput.now()
        post { settings(); engine.calmStart = false; what(); if (engine.state().source != null) loaded = true; settle(true) }
    }

    /** For sliders, which send many small changes: saved a little later. */
    private fun nudge(what: () -> Unit) = post { what(); dirty = true; settle(false) }

    private fun settings() {
        val s = library.data.value.settings
        engine.crossfadeSec = s.crossfadeSec
        engine.autoStart = s.autoStartProgram
    }

    private fun restore(reason: RestartReason, safe: Boolean) {
        loaded = true
        when (val r = Restart.decide(store.read(), library.data.value, reason, now(), ZoneId.systemDefault(), safe)) {
            is Restart.Restore -> {
                saved = r.session
                engine.restore(r.session.snapshot, r.reason, r.session.title)
                if (r.insist && !engine.isSounding) engine.resume()
            }
            is Restart.Play -> engine.play(r.source, r.title)
            Restart.Nothing -> Unit
        }
    }

    private fun load() { if (!loaded) restore(RestartReason.USER_OPENED_APP, false) }

    /** Brings output, state and files in line with the engine. */
    private fun settle(changed: Boolean) {
        val s = engine.state()
        states.value = s; onState()
        val on = engine.isSounding
        if (on != sounding) {
            if (on) { preparation.end(); output.start() } else output.stop()
            sounding = on
        }
        val shouldPlay = s.status.shouldPlay
        if (shouldPlay != guarded) { keeper.guard(shouldPlay); guarded = shouldPlay }
        save(changed)
        output.check(AudioOutput.now())
        later(when { on -> LOOK_EVERY; s.status == EngineStatus.ERROR || dirty -> 1000L; s.status == EngineStatus.WAITING || s.status == EngineStatus.PAUSED && s.nextOpening != null -> 15_000L; else -> -1L })
    }

    /** One task that comes back by itself, because to plan the next look needs memory. Nothing may end the row, least of all full memory, which is no Exception. */
    private val row = control.scheduleWithFixedDelay({ if (AudioOutput.now() >= dueMs) look() }, LOOK_EVERY, LOOK_EVERY, TimeUnit.MILLISECONDS)
    private fun later(ms: Long) { dueMs = if (ms < 0) Long.MAX_VALUE else AudioOutput.now() + ms }
    private fun look() {
        later(1000L)
        try { val before = engine.state().status; beat(); settle(engine.state().status != before) } catch (t: Throwable) { try { Log.error("tick", t) } catch (_: Throwable) { } }
    }

    /** Time goes on. A program that opens begins as it is by now, not as it was when it was started: it may have been changed, closed for today or switched off. */
    private fun beat() {
        val rested = states.value.status.let { it == EngineStatus.WAITING || it == EngineStatus.PAUSED }
        settings(); engine.tick()
        if (rested && engine.isSounding && Restart.isOld(engine.state().source, library.data.value)) { engine.stop(); restore(RestartReason.SCHEDULED_OPENING, false) }
    }

    private fun save(changed: Boolean) {
        val t = AudioOutput.now()
        if (!changed && t - savedMs < SAVE_EVERY) return
        if (!changed && !dirty && !engine.isSounding) return
        dirty = false
        val snapshot = engine.snapshot() ?: return
        savedMs = t
        val session = StoredSession(snapshot, engine.state().sourceTitle)
        if (session == saved) return
        saved = session
        store.write(session, durable = changed)
    }

    private companion object { const val SAVE_EVERY = 5000L; const val LOOK_EVERY = 250L }
}
