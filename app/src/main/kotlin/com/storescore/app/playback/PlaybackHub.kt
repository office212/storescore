package com.storescore.app.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.storescore.app.core.Library
import com.storescore.app.core.PlayerStatus
import com.storescore.app.data.SessionStore
import com.storescore.app.data.StoredSession
import com.storescore.app.reliability.Restart
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.play.EngineParts
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.PauseCause
import com.storescore.engine.play.SessionEngine
import com.storescore.engine.session.AudioEvent
import com.storescore.engine.session.RestartReason
import com.storescore.engine.session.SessionSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** What the hub needs from the reliability layer. */
interface Keeper {
    /** Music has to go on without the UI: make sure a foreground service carries this process. */
    fun carry()
    /** [shouldPlay]: from now on, somebody has to look after us in case the process dies. */
    fun guard(shouldPlay: Boolean)
    /** The armed program or its times may have changed. */
    fun scheduleOpening()
    /** The process died while music was playing and has just come back. */
    fun countRecovery()
}

/**
 * The one player of this process. It outlives the service and every activity; the service only lends it foreground importance.
 *
 * All work happens on the control thread. Public methods post there and return at once.
 */
class PlaybackHub(
    private val context: Context,
    parts: EngineParts,
    private val library: Library,
    private val store: SessionStore,
    private val keeper: Keeper,
) {
    private val thread = HandlerThread("playback-control", Process.THREAD_PRIORITY_FOREGROUND).apply { start() }
    private val control = Handler(thread.looper)
    private val power = context.getSystemService(PowerManager::class.java)
    // Held only while music sounds. Without it the processor may sleep between two buffer refills once the screen is off, and the shop goes quiet.
    private val wake = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "StoreScore:playback").apply { setReferenceCounted(false) }

    private val engine: SessionEngine = SessionEngine(
        parts, Instant::now, SystemClock::elapsedRealtime, ZoneId::systemDefault, latencyFrames = { output.latencyFrames() },
        // Not as low as BACKGROUND: Android puts such threads on a small share of the processor, too little for a weak phone.
        onRenderPace = { urgent -> renderUrgent = urgent; Process.setThreadPriority(if (urgent) Process.THREAD_PRIORITY_FOREGROUND else 5) },
        onProblem = { Log.e(TAG, "music could not be made", it) },
    )
    private val output: AudioOutput = AudioOutput(object : PcmFeed {
        override fun read(out: ShortArray, offset: Int, frames: Int) = engine.read(out, offset, frames)
        override val generation get() = engine.generation
    }, control, { engine.gains.at(it) }, { engine.gains.steady(it, 1500) })

    private val around = Surroundings(
        context, control, { output.route }, { library.data.value.settings.duck },
        onEvent = { engine.onAudio(it); settle(true) },
        onOutputReturned = { engine.onOutputReturned(); settle(true) },
    )

    private val preparation = Preparation(context, parts, { library.data.value }, { engine.isSounding }, { renderUrgent && engine.isSounding })
    private val states = MutableStateFlow(EngineState())
    val state: StateFlow<EngineState> = states.asStateFlow()

    /** elapsedRealtime when the running music was asked for. With [firstSoundMs] this is what the two-second promise is measured by. */
    @Volatile var askedMs = 0L; private set
    val firstSoundMs: Long get() = output.firstWriteMs
    val outputRestarts: Int get() = output.restarts

    /** The running music is short of buffered audio, so nothing else may take the processor. */
    @Volatile private var renderUrgent = false
    private var sounding = false
    private var screenOn = true
    private var savedMs = 0L
    private var focusRetryMs = Long.MAX_VALUE
    private var saved: StoredSession? = null
    private var armed: Pair<SessionSource?, Instant?>? = null
    private var guarded = false
    private var loaded = false
    private var dirty = false

    init {
        control.post {
            screenOn = power.isInteractive
            // Only the system can send these, so the receiver needs no export flag.
            context.registerReceiver(object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) { screenOn = i.action == Intent.ACTION_SCREEN_ON; output.setScreenOn(screenOn); if (screenOn) settle(false) }
            }, IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) }, null, control)
        }
    }

    // ---- commands, any thread ----

    fun play(source: SessionSource, title: L10n?) = act(true, "play") { engine.play(source, title) }
    fun resume() = act(true, "resume") { load(); engine.resume() }
    fun pause() = act(name = "pause") { engine.pause() }
    fun stop() = act(name = "stop") { load(); engine.stop() }
    fun next() = act(true, "next") { load(); if (states.value.status == EngineStatus.IDLE) engine.resume() else engine.next() }
    fun setMixer(m: MixerState) = nudge { engine.setMixer(m) }
    fun setVolume(v: Float) = nudge { engine.setVolume(v) }
    fun setSleep(minutes: Int?) = act { engine.setSleepTimer(minutes?.let { Duration.ofMinutes(it.toLong()) }) }
    /** Rests while a sample plays. */
    fun hold(on: Boolean) = act { engine.hold(on) }
    fun levels(): FloatArray = engine.levels()

    /** For an opened app: shows the last session. Music that was cut off a moment ago goes on; music somebody stopped does not. */
    fun peek(safe: Boolean) = control.post { if (!loaded) { settings(); restore(RestartReason.USER_OPENED_APP, safe); settle(false) }; prepare() }

    /** Whether the app itself can be seen. */
    fun inView(on: Boolean) { control.post { output.setInView(on) } }

    /** The app is on screen, or something changed that makes other music likely. */
    fun prepare() {
        control.post {
            if (engine.isSounding || states.value.status == EngineStatus.PLAYING) return@post
            val last = if (states.value.offerContinue) engine.snapshot() else null
            preparation.begin(last?.let { s -> { now -> engine.prepareResume(s, now) } })
        }
    }

    /** Somebody looks at this music; see [Preparation.hint]. */
    fun expect(source: SessionSource) { control.post { if (!engine.isSounding) preparation.hint(source) } }

    /** Proposals of a recipe in view; see [Preparation.propose]. */
    fun expect(proposals: List<PieceRequest>) = preparation.propose(proposals)

    /** Runs [then], on the control thread, when everything asked for so far has been done. */
    fun afterCommands(then: () -> Unit) { control.post(then) }

    /** Time or time zone changed. */
    fun clockChanged() = act { engine.tick() }

    /**
     * After a restart, a boot or an alarm. [done] is told, on the control thread, whether music plays now. [safe] leaves out everything that might have
     * caused repeated crashes: the user's mixer and the track that was playing.
     */
    fun recover(reason: RestartReason, safe: Boolean, done: (playing: Boolean) -> Unit) = act(true, "recover: $reason") {
        val before = states.value.status
        if (before != EngineStatus.IDLE && before != EngineStatus.ERROR && before != EngineStatus.WAITING) {
            // Alive and busy: with music somebody chose, or resting because of somebody. An alarm does not overrule that.
            done(engine.isSounding || states.value.status == EngineStatus.PAUSED)
        } else {
            // A phone that has just started is busy with itself for a minute.
            engine.calmStart = reason == RestartReason.BOOT
            restore(reason, safe)
            if (engine.isSounding && (reason == RestartReason.CRASH || reason == RestartReason.SYSTEM_KILL)) keeper.countRecovery()
            done(engine.isSounding)
        }
    }

    // ---- control thread ----

    private fun act(starts: Boolean = false, name: String? = null, what: () -> Unit) {
        if (name != null) Log.i(TAG, "command $name")
        if (starts) askedMs = SystemClock.elapsedRealtime()
        control.post { settings(); engine.calmStart = false; what(); if (engine.state().source != null) loaded = true; settle(true) }
    }

    /** For sliders, which send many small changes: saved a little later. */
    private fun nudge(what: () -> Unit) { control.post { what(); dirty = true; settle(false) } }

    private fun settings() {
        val s = library.data.value.settings
        engine.crossfadeSec = s.crossfadeSec
        engine.autoStart = s.autoStartProgram
    }

    private fun restore(reason: RestartReason, safe: Boolean) {
        loaded = true
        when (val r = Restart.decide(store.read(), library.data.value, reason, Instant.now(), ZoneId.systemDefault(), safe)) {
            is Restart.Restore -> {
                saved = r.session
                engine.restore(r.session.snapshot, r.reason, r.session.title)
                if (r.insist && !engine.isSounding) engine.resume()
            }
            is Restart.Play -> engine.play(r.source, r.title)
            Restart.Nothing -> Unit
        }
    }

    /** A command may come from the notification or the widget of a process that has just started. */
    private fun load() { if (!loaded) restore(RestartReason.USER_OPENED_APP, false) }

    /** Brings output, focus, wake lock, state and files in line with the engine. */
    private fun settle(changed: Boolean) {
        val s = engine.state()
        states.value = s
        val on = engine.isSounding
        if (on != sounding) {
            sounding = on
            if (on) {
                output.start()
                val answered = around.begin()
                keeper.carry()
                preparation.end()
                if (!answered) { focusRetryMs = SystemClock.elapsedRealtime() + FOCUS_RETRY; control.removeCallbacks(tick); control.postDelayed(tick, FOCUS_RETRY) }
                // Refused, for example during a call: the event that came with it has already settled everything.
                if (!engine.isSounding) return
            } else output.stop()
        }
        output.gainChanged()
        // Calls and lost speakers end by themselves; everything else releases the focus.
        if (s.status == EngineStatus.IDLE || s.status == EngineStatus.WAITING || s.status == EngineStatus.ERROR || s.pause == PauseCause.USER) { around.end(); focusRetryMs = Long.MAX_VALUE }
        if (engine.isSounding) wake.acquire(WAKE_MS) else if (wake.isHeld) wake.release()

        val shouldPlay = s.status == EngineStatus.PREPARING || s.status == EngineStatus.PLAYING || s.pause == PauseCause.INTERRUPTED || s.pause == PauseCause.OUTPUT_LOST
        if (shouldPlay != guarded) { guarded = shouldPlay; keeper.guard(shouldPlay) }
        save(changed)
        val opening = s.source to s.nextOpening
        if (opening != armed) { armed = opening; keeper.scheduleOpening() }
        control.removeCallbacks(tick)
        val wait = when { engine.isSounding && screenOn -> 250L; engine.isSounding -> 1000L; focusRetryMs != Long.MAX_VALUE -> 1000L; s.status == EngineStatus.WAITING -> 30_000L; dirty -> 1000L; else -> -1L }
        if (wait > 0) control.postDelayed(tick, wait)
    }

    private val tick = Runnable {
        if (SystemClock.elapsedRealtime() >= focusRetryMs) {
            focusRetryMs = Long.MAX_VALUE
            if (around.begin()) engine.onAudio(AudioEvent.REGAINED) else focusRetryMs = SystemClock.elapsedRealtime() + FOCUS_RETRY
        }
        val before = engine.state().status
        engine.tick()
        settle(engine.state().status != before)
    }

    private fun save(changed: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (!changed && now - savedMs < SAVE_EVERY) return
        if (!changed && !dirty && !engine.isSounding) return
        dirty = false
        val snapshot = engine.snapshot() ?: return
        savedMs = now
        val session = StoredSession(snapshot, engine.state().sourceTitle)
        if (session == saved) return
        saved = session
        store.write(session, durable = changed)
    }

    companion object {
        private const val TAG = "StoreScore"
        private const val SAVE_EVERY = 5000L
        private const val FOCUS_RETRY = 2000L
        /** Renewed with every tick, so it runs out by itself if this thread should ever hang. */
        private const val WAKE_MS = 60_000L
    }
}

fun EngineStatus.toPlayer(): PlayerStatus = when (this) {
    EngineStatus.IDLE -> PlayerStatus.IDLE
    EngineStatus.PREPARING -> PlayerStatus.PREPARING
    EngineStatus.PLAYING -> PlayerStatus.PLAYING
    EngineStatus.PAUSED -> PlayerStatus.PAUSED
    EngineStatus.WAITING -> PlayerStatus.WAITING
    EngineStatus.ERROR -> PlayerStatus.ERROR
}
