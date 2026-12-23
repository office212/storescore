package com.storescore.web.player

import com.storescore.app.core.LibraryData
import com.storescore.app.data.StoredSession
import com.storescore.app.data.parseLibrary
import com.storescore.app.di.CatalogPresets
import com.storescore.app.playback.likely
import com.storescore.app.reliability.Restart
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.model.AudioSource
import com.storescore.engine.model.Composer
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.play.Auditions
import com.storescore.engine.play.EngineParts
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.Readiness
import com.storescore.engine.play.SessionEngine
import com.storescore.engine.session.RestartReason
import com.storescore.engine.session.SessionCodec
import com.storescore.engine.session.SessionSource
import com.storescore.engine.synth.SynthBank
import com.storescore.web.Ask
import com.storescore.web.Tell
import com.storescore.web.Wire
import com.storescore.web.WireState
import com.storescore.web.first
import com.storescore.web.js.steady
import com.storescore.web.js.warn
import com.storescore.web.pump
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.math.abs

/** Composing takes a moment in which nothing else can happen here, so the speaker first gets enough to live on. */
private class Careful(private val before: () -> Unit) : Composer {
    override fun compose(style: com.storescore.engine.model.StyleSpec, request: PieceRequest) = run { before(); ProceduralComposer.compose(style, request) }
}

suspend fun breath() = suspendCoroutine { c -> breathe { c.resume(Unit) } }

/**
 * The one player of the page, the counterpart of the classes of the same name on Android and on a computer. It lives in a worker: there is one thread, on which
 * the music is made ahead of time in small steps, and between them messages are heard and the speaker is fed.
 */
class Hub(private val scope: CoroutineScope) {
    val parts = EngineParts(Styles, Careful { topUp(3.0) }, Fetching, CatalogPresets)
    private var library = LibraryData()
    private val engine = SessionEngine(parts, Instant::now, { steady().toLong() }, ZoneId::systemDefault, latencyFrames = { pending(MUSIC).toLong() }, threaded = false, onProblem = { problem("music", it) })
    private val auditions = Auditions(parts, SynthBank)

    private var generation = 0
    private var sounding = false
    private var loaded = false
    private var stored: StoredSession? = null
    private var savedMs = 0.0
    private var dirty = false
    private var visible = true
    /** A start whose recordings are still on their way. */
    private var coming: Job? = null
    private var shown: Pair<SessionSource, L10n?>? = null

    private fun tell(t: Tell) = tell(Wire.encodeToString(Tell.serializer(), t))
    private fun problem(what: String, t: Throwable) { warn("$what: ${t.stackTraceToString().take(1500)}"); tell(Tell.Problem("$what: ${t.message}", false)) }

    // ---- messages ----

    fun hear(a: Ask) {
        try {
            when (a) {
                is Ask.Start -> Unit
                is Ask.Library -> { library = read(a.library); settings() }
                is Ask.Play -> begin(a.source, a.title)
                Ask.Resume -> { load(); val s = engine.state(); val r = s.now?.request; gather({ listOfNotNull(r?.let { Start(it, s.mixer, s.now!!.positionMs * SAMPLE_RATE / 1000) }) }) { engine.resume() } }
                Ask.Pause -> { drop(); engine.pause(); settle(true) }
                Ask.Stop -> { drop(); load(); engine.stop(); settle(true) }
                Ask.Next -> { load(); if (engine.state().status == EngineStatus.IDLE) hear(Ask.Resume) else gather({ listOfNotNull(engine.state().next?.request?.let { Start(it, it.mixer, 0) }) }) { engine.next() } }
                is Ask.Mixer -> { engine.setMixer(a.mixer); dirty = true; settle(false) }
                is Ask.Volume -> { engine.setVolume(a.volume); dirty = true; settle(false) }
                is Ask.Sleep -> { engine.setSleepTimer(a.minutes?.let { Duration.ofMinutes(it.toLong()) }); settle(true) }
                is Ask.Hint -> if (!engine.isSounding) ready { hint(a.source) }
                is Ask.Proposals -> ready { propose(a.requests) }
                is Ask.SampleStyle -> sample(a.id, null) { auditions.style(a.id) }
                is Ask.SampleInstrument -> sample(null, a.id) { auditions.instrument(a.id) }
                Ask.SampleStop -> endSample()
                is Ask.Seen -> visible = a.visible
                is Ask.Export, is Ask.Notes, is Ask.Tune -> Unit
            }
        } catch (t: Throwable) { problem("asked for ${a::class.simpleName}", t) }
    }

    fun open(a: Ask.Start, data: LibraryData) {
        library = data; settings()
        stored = a.session?.let { SessionCodec.decode(StoredSession.serializer(), it) }
        // A page may not make a sound before somebody touches it, so what was cut off waits for "Continue".
        load(a.safe); if (engine.isSounding) engine.pause()
        settle(false)
        scope.launch { work() }
        scope.launch { ticks() }
        ready { likely(library, Instant.now(), ZoneId.systemDefault()).firstOrNull()?.let { hint(it) } }
    }

    private fun read(json: String) = parseLibrary(json) ?: library
    private fun settings() { engine.crossfadeSec = library.settings.crossfadeSec; engine.autoStart = library.settings.autoStartProgram }

    private fun load(safe: Boolean = false) {
        if (loaded) return
        loaded = true
        when (val r = Restart.decide(stored, library, RestartReason.USER_OPENED_APP, Instant.now(), ZoneId.systemDefault(), safe)) {
            is Restart.Restore -> engine.restore(r.session.snapshot, r.reason, r.session.title)
            else -> Unit
        }
    }

    // ---- starts: first the recordings, then the music ----

    private class Start(val request: PieceRequest, val mixer: MixerState, val at: Long)

    private fun begin(source: SessionSource, title: L10n?) {
        loaded = true
        val now = Instant.now()
        if (parts.readiness.has(source, now)) { drop(); act { engine.play(source, title) }; return }
        shown = source to title
        gather({ listOfNotNull(parts.first(source, now, ZoneId.systemDefault())?.let { Start(it, it.mixer, 0) }) }) { engine.play(source, title) }
    }

    private fun act(what: () -> Unit) { endSample(); settings(); engine.calmStart = false; what(); shown = null; settle(true) }

    private fun drop() { coming?.cancel(); coming = null; if (shown != null) shown = null; tell(Tell.Loading(null)) }

    /** Has the first seconds of [starts] sent here, then does [then]. Music that is playing goes on meanwhile. */
    private fun gather(starts: () -> List<Start>, then: () -> Unit) {
        val what = shown; drop(); shown = what
        coming = scope.launch {
            settle(false)
            try { for (s in starts()) fetch(s, OPENING) { tell(Tell.Loading(it)) } } catch (t: kotlinx.coroutines.CancellationException) { throw t } catch (t: Throwable) { problem("gather", t) }
            coming = null; tell(Tell.Loading(null))
            try { act(then) } catch (t: Throwable) { shown = null; problem("start", t) }
        }
    }

    private suspend fun fetch(s: Start, seconds: Double, part: (Float) -> Unit = {}): Boolean {
        val piece = parts.pieceOrSubstitute(s.request).second
        breath()
        val (_, made) = Fetching.watching { parts.renderers.create(piece, s.mixer, s.at.coerceIn(0, piece.totalFrames)) }
        return await(made.flatMap { it.missing(seconds) }, part)
    }

    private suspend fun await(all: List<Delivery>, part: (Float) -> Unit = {}): Boolean {
        var ok = true; if (all.isNotEmpty()) part(0f)
        for ((i, d) in all.withIndex()) { ok = d.done.await() && ok; part((i + 1f) / all.size) }
        return ok
    }

    // ---- what may be asked for next ----

    private val wishes = ArrayDeque<suspend () -> Unit>()
    private var wishing = false
    private fun ready(what: suspend () -> Unit) {
        wishes.addLast(what); while (wishes.size > 4) wishes.removeFirst()
        if (wishing) return
        wishing = true
        scope.launch { try { while (wishes.isNotEmpty()) { calm(); try { wishes.removeFirst()() } catch (t: Throwable) { problem("prepare", t) } } } finally { wishing = false } }
    }
    /** Until the music that plays has plenty. */
    private suspend fun calm() { while (coming != null || engine.isSounding && !plenty) delay(100) }

    private suspend fun hint(source: SessionSource) {
        val now = Instant.now(); val zone = ZoneId.systemDefault(); if (parts.readiness.has(source, now)) return
        val r = parts.first(source, now, zone) ?: return
        if (fetch(Start(r, r.mixer, 0), 5.0)) { calm(); if (!engine.isSounding) parts.readiness.hint(source, now, zone, 2.0) }
    }

    private var latest: List<PieceRequest> = emptyList()
    private suspend fun propose(requests: List<PieceRequest>) {
        val now = requests.take(Readiness.MOST_PROPOSALS); latest = now
        if (now.isEmpty()) return parts.readiness.clearProposals()
        for (i in now.indices) {
            if (latest !== now) return
            calm(); if (!fetch(Start(now[i], now[i].mixer, 0), 4.0)) return
            breath(); parts.readiness.propose(now.take(i + 1), 1.5) { topUp(1.0); latest === now }
        }
    }

    // ---- samples ----

    private var sampling: Job? = null

    private fun sample(style: String?, instrument: String?, make: () -> com.storescore.engine.play.Sample) {
        val same = now == style to instrument
        endSample(); if (same) return
        now = style to instrument; tell(Tell.Sample(style, instrument, 0f))
        sampling = scope.launch {
            try {
                topUp(3.0)
                val (s, sources) = Fetching.watching(make)
                await(sources.flatMap { it.missing(3.0) })
                val buf = FloatArray(2 * 2048); val pcm = ShortArray(2 * 2048); var sent = 0L; var started = false
                control(SAMPLE, "flush", yes(true))
                while (sent < s.frames) {
                    while (pending(SAMPLE) > SAMPLE_RATE * 2 / 5) { tell(Tell.Sample(style, instrument, (sent - pending(SAMPLE)).toFloat() / s.frames)); delay(30) }
                    for (x in sources) while (true) { val d = x.missing() ?: break; d.done.await() }
                    val n = s.source.render(buf, 0, 2048); if (n == 0) break
                    for (i in 0 until 2 * n) pcm[i] = (buf[i] * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                    // The music goes on until the sample is ready to take over.
                    if (!started) { started = true; engine.hold(true); settle(false); control(SAMPLE, "on", yes(true)) }
                    play(SAMPLE, pcm, n); sent += n
                    breath()
                }
                while (pending(SAMPLE) > 0) { tell(Tell.Sample(style, instrument, (sent - pending(SAMPLE)).toFloat() / s.frames)); delay(30) }
                sampling = null; endSample()
            } catch (t: kotlinx.coroutines.CancellationException) { throw t } catch (t: Throwable) { problem("sample $style$instrument", t); sampling = null; endSample() }
        }
    }
    private var now: Pair<String?, String?>? = null
    private fun endSample() {
        if (now == null) return
        sampling?.cancel(); sampling = null; now = null; control(SAMPLE, "on", yes(false)); tell(Tell.Sample(null, null, 0f)); engine.hold(false); settle(false)
    }

    // ---- making music and feeding the speaker ----

    private val out = ShortArray(2 * 2048)
    private var gain = -1f
    private var plenty = false

    /** Hands finished music on until the speaker has [seconds]. */
    private fun topUp(seconds: Double) {
        if (!engine.isSounding) return
        if (engine.generation != generation) { generation = engine.generation; control(MUSIC, "flush", yes(true)) }
        val target = (seconds * SAMPLE_RATE).toInt()
        while (pending(MUSIC) < target) { val n = engine.read(out, 0, 2048); if (n == 0) break; play(MUSIC, out, n) }
        val g = engine.gains.at(steady().toLong()); if (abs(g - gain) > 0.001f) { gain = g; control(MUSIC, "gain", num(g)) }
    }
    /** Called right before everything stands still for a request that nobody foresaw. */
    fun beforeWaiting() = topUp(4.0)

    private suspend fun work() {
        while (true) {
            topUp(QUEUE)
            val until = steady() + SLICE; var worked = false; var missing: Delivery? = null
            try {
                while (steady() < until) {
                    missing = Fetching.missing(); if (missing != null) break
                    Fetching.step()
                    if (!engine.pump()) break
                    worked = true
                }
            } catch (t: Throwable) { problem("pump", t) }
            plenty = !worked && missing == null
            when {
                missing != null -> withTimeoutOrNull(20) { missing.done.await() }
                worked -> breath()
                else -> delay(if (engine.isSounding) 20 else 60)
            }
        }
    }

    private suspend fun ticks() {
        var n = 0
        while (true) {
            delay(33)
            if (visible && engine.isSounding) tell(Tell.Levels(engine.levels().map { (it * 1000).toInt() / 1000f }))
            if (++n % 8 == 0 && (engine.isSounding || n % 240 == 0)) try { val before = engine.state().status; engine.tick(); settle(engine.state().status != before) } catch (t: Throwable) { problem("tick", t) }
            if (n % 300 == 0) saveDisk()
        }
    }

    private fun settle(changed: Boolean) {
        val s = engine.state()
        val w = WireState.of(s)
        val going = shown
        tell(Tell.State(if (going != null && s.status != EngineStatus.PLAYING) w.copy(status = EngineStatus.PREPARING, source = going.first, sourceTitle = going.second, now = null, next = null) else w))
        val on = engine.isSounding
        if (on != sounding) { sounding = on; if (on) { parts.readiness.clear(); topUp(QUEUE) }; control(MUSIC, "on", yes(on)) }
        val t = steady()
        if (!changed && (t - savedMs < 5000 || !dirty && !on)) return
        dirty = false
        val snapshot = engine.snapshot() ?: return
        savedMs = t
        val session = StoredSession(snapshot, s.sourceTitle); if (session == stored) return
        stored = session
        tell(Tell.Session(SessionCodec.encode(StoredSession.serializer(), session)))
    }

    private companion object {
        const val MUSIC = "music"; const val SAMPLE = "sample"
        /** Seconds the speaker has in stock: long enough for a busy moment, short enough for a hand on a fader. */
        const val QUEUE = 0.35
        const val OPENING = 6.0
        /** Milliseconds of work before messages are heard again. */
        const val SLICE = 12.0
    }
}
