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
import com.storescore.engine.model.Role
import com.storescore.engine.master.SpectrumTap
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.play.Auditions
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineParts
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.Readiness
import com.storescore.engine.play.SessionEngine
import com.storescore.engine.play.proposal
import com.storescore.engine.session.Resolver
import com.storescore.engine.session.SessionCodec
import com.storescore.engine.session.SessionSource
import com.storescore.engine.synth.SynthBank
import com.storescore.web.Ask
import com.storescore.web.Tell
import com.storescore.web.Wire
import com.storescore.web.WireState
import com.storescore.web.bufferedFrames
import com.storescore.web.first
import com.storescore.web.js.steady
import com.storescore.web.js.warn
import com.storescore.web.pump
import com.storescore.web.wake
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.coroutines.resume
import kotlin.math.abs

/** Composing takes a moment in which nothing else can happen here, so the speaker first gets enough to live on. */
private class Careful(private val before: () -> Unit) : Composer {
    override fun compose(style: com.storescore.engine.model.StyleSpec, request: PieceRequest) = run { before(); ProceduralComposer.compose(style, request) }
}

/** Whoever is called off meanwhile goes no further. */
suspend fun breath() = suspendCancellableCoroutine { c -> breathe { c.resume(Unit) } }

/**
 * The one player of the page, the counterpart of the classes of the same name on Android and on a computer. It lives in a worker: there is one thread, on which
 * the music is made ahead of time in small steps, and between them messages are heard and the speaker is fed.
 */
class Hub(private val scope: CoroutineScope) {
    val parts = EngineParts(Styles, Careful { topUp(1.5) }, Fetching, CatalogPresets)
    private var library = LibraryData()
    private val engine = SessionEngine(parts, Instant::now, { steady().toLong() }, ZoneId::systemDefault, latencyFrames = { pending(MUSIC).toLong() }, threaded = false, cushionMs = 1500, patient = true, mayRefresh = ::mayRefresh, onProblem = { problem("music", it) })
    private val auditions = Auditions(parts, SynthBank)

    private var generation = 0
    private var sounding = false
    private var loaded = false
    private var stored: StoredSession? = null
    private var savedMs = 0.0
    private var dirty = false
    private var visible = true
    /** What was told last. */
    private var told = EngineStatus.IDLE
    /** A start whose recordings are still on their way. */
    private var coming: Job? = null
    private var shown: Pair<SessionSource, L10n?>? = null
    /** The number of the last [Ask.Seek] that was heard. */
    private var sought = 0
    /** Whether the recordings can be reached. Nobody knows for how long they cannot, so a place that waits for some is given up. */
    var reach = true
        set(ok) { field = ok; if (!ok && engine.isSeeking && (coming != null || anew != null)) giveUp() }

    private fun tell(t: Tell) = tell(Wire.encodeToString(Tell.serializer(), t))
    private fun problem(what: String, t: Throwable) { warn("$what: ${t.stackTraceToString().take(1500)}"); tell(Tell.Problem("$what: ${t.message}", false)) }

    // ---- messages ----

    fun hear(a: Ask) {
        try {
            when (a) {
                is Ask.Start -> Unit
                is Ask.Library -> { library = read(a.library); settings() }
                is Ask.Play -> { engine.unseek(); begin(a.source, a.title) }
                Ask.Resume -> {
                    load(); val s = engine.state(); val at = soon()
                    if (s.isOver) shown = s.source?.let { it to s.sourceTitle }
                    gather({ engine.ifResumed(at) }) { engine.resume(at) }
                }
                Ask.Pause -> { drop(); engine.pause(); settle(true) }
                Ask.Stop -> { drop(); load(); engine.stop(); settle(true) }
                Ask.Next -> {
                    load()
                    // Other music is on its way, and the engine does not know it yet. The one after it is not wanted before it was heard, and the old one not at all.
                    if (shown != null) settle(false) else if (engine.state().isOver) hear(Ask.Resume)
                    else { engine.unseek(turn = true); val at = soon(); gather({ engine.ifSkipped(at) }) { engine.next(at) } }
                }
                is Ask.Seek -> { sought = a.n; seek(a.piece, a.positionMs) }
                is Ask.Mixer -> mix(a.mixer)
                is Ask.Volume -> { engine.setVolume(a.volume); dirty = true; settle(false) }
                is Ask.Sleep -> { engine.setSleepTimer(a.minutes?.let { Duration.ofMinutes(it.toLong()) }); settle(true) }
                is Ask.Hint -> if (!engine.isSounding) ready { hint(a.source) }
                is Ask.Proposals -> ready { propose(a.requests) }
                is Ask.SampleStyle -> sample(a.id, null) { auditions.style(a.id) }
                is Ask.SampleInstrument -> sample(null, a.id) { auditions.instrument(a.id) }
                Ask.SampleStop -> back()
                is Ask.Seen -> visible = a.visible
                is Ask.Export, is Ask.Notes, is Ask.Tune, is Ask.Guide, is Ask.Make -> Unit
            }
        } catch (t: Throwable) { problem("asked for ${a::class.simpleName}", t) }
    }

    fun open(a: Ask.Start, data: LibraryData) {
        library = data; settings()
        least = least(); stock = 2 * least
        stored = a.session?.let { SessionCodec.decode(StoredSession.serializer(), it) }
        load(a.safe)
        settle(false)
        Fetching.between = { topUp(0.0) }
        scope.launch { work() }
        scope.launch { ticks() }
        ready { likely(library, Instant.now(), ZoneId.systemDefault()).firstOrNull()?.let { hint(it) } }
    }

    /** Nothing is left that could go on: the music was stopped, or it could not be made. */
    private val EngineState.isOver get() = status == EngineStatus.IDLE || status == EngineStatus.ERROR

    private fun read(json: String) = parseLibrary(json) ?: library
    private fun settings() { engine.crossfadeSec = library.settings.crossfadeSec; engine.autoStart = library.settings.autoStartProgram }

    private fun load(safe: Boolean = false) {
        if (loaded) return
        loaded = true
        engine.wake(stored, library, safe)
    }

    // ---- starts: first the recordings, then the music ----

    private fun begin(source: SessionSource, title: L10n?) {
        loaded = true
        // Other music comes with instruments of its own.
        mixing?.cancel()
        if (!engine.isSounding && parts.readiness.has(source, Instant.now())) { drop(); act { engine.play(source, title) }; return }
        shown = source to title; val at = soon()
        gather({ engine.ifPlayed(source, at) }, quick = source.proposal) { engine.play(source, title, at) }
    }

    /**
     * When music that is asked for now will be heard: once its recordings are here and the speaker has played what it has in stock. A program is planned for that
     * moment. Planned for this one it would be late at once, and the engine would soon make it anew to meet the clock.
     */
    private fun soon(): Instant = Instant.now().plusMillis(1000L + if (engine.isSounding) pending(MUSIC) * 1000L / SAMPLE_RATE else 0)

    private fun act(what: () -> Unit) {
        endSample(); engine.hold(false); settings(); engine.calmStart = false
        val now = steady(); val silent = !engine.isSounding
        what()
        // What the music before this still lacks is nobody's business any more.
        Fetching.step(); anew?.cancel(); anew = null
        if (silent && engine.isSounding) beganMs = now
        shown = null; settle(true)
    }

    /** Whatever waits for its recordings waits for them in vain. */
    private fun drop() { coming?.cancel(); coming = null; anew?.cancel(); anew = null; shown = null; tell(Tell.Loading(null)) }

    /** Has the beginning of [first] sent here, then does [then]. Music that is playing goes on meanwhile; the new piece then fades in over it, which takes more at once. */
    private fun gather(first: () -> SessionEngine.Start?, quick: Boolean = false, notBefore: Instant? = null, then: () -> Unit) {
        val what = shown; drop(); shown = what
        coming = scope.launch {
            settle(false)
            try {
                val all = first()?.let { s -> needs(s, if (!engine.isSounding) OPENING else if (quick) QUICK else HEAD).ifEmpty { if (engine.isSeeking) needs(s, SIGHT).take(1) else emptyList() } }.orEmpty()
                if (all.isNotEmpty() && !reach && engine.isSeeking) return@launch giveUp()
                hurry(all); if (!await(all) { tell(Tell.Loading(it)) } && engine.isSeeking) return@launch giveUp()
            } catch (t: kotlinx.coroutines.CancellationException) { throw t } catch (t: Throwable) { problem("gather", t) }
            notBefore?.let { delay(Duration.between(Instant.now(), it).toMillis().coerceAtLeast(0)) }
            coming = null; tell(Tell.Loading(null))
            try { act(then) } catch (t: Throwable) { shown = null; problem("start", t) }
        }
    }

    /** What has to be here before the first [seconds] at [s] can be made. An instrument that was chosen a moment ago follows as soon as they have begun. */
    private suspend fun needs(s: SessionEngine.Start, seconds: Double): List<Delivery> = listOfNotNull(s.mixer, wanted()).flatMap { parts.order(s.request, it, s.position, seconds) }

    /** Somebody waits for these. They go first, unless the music that plays is short of its own. */
    private fun hurry(all: List<Delivery>) { if (!engine.isSounding || engine.bufferedFrames > 20L * SAMPLE_RATE) Delivery.sooner(all) }
    /**
     * The music itself lacks this one. It goes first while there is little in stock: after a change the line is still busy with what the music before it would
     * have needed, and on a slow one that takes longer than the first seconds of the new music last.
     */
    private fun short(d: Delivery) { if (engine.bufferedFrames < 20L * SAMPLE_RATE) Delivery.sooner(listOf(d)) }

    /**
     * Goes on at another place of [piece]. In music that plays the engine waits until [mayRefresh] finds the recordings here, and the old place goes on
     * meanwhile. In music that rests they are sent for when somebody presses play.
     */
    private fun seek(piece: PieceRequest, ms: Long) {
        // Other music was asked for, and what is still heard is on its way out.
        if (shown != null) return settle(false)
        // Play was pressed already and waits for the old place, or a sample plays, which ends when the music is wanted.
        val go = !engine.isSounding && (coming != null || engine.state().status == EngineStatus.PLAYING)
        drop(); engine.seek(piece, ms)
        if (go) hear(Ask.Resume) else { dirty = true; settle(true) }
    }

    /** The music goes on where it is. If play was pressed for the new place, it is heard again at the old one: better than silence. */
    private fun giveUp() { val go = coming != null && !engine.isSounding; drop(); engine.unseek(); if (go) hear(Ask.Resume) else settle(false) }

    /** The hour at which the program that waits begins. */
    private var opening: Instant? = null
    /** Opens a program on time, with its recordings already here. True while that is under way: then the engine must not do it on its own. */
    private fun opens(): Boolean {
        val s = engine.state(); val now = Instant.now()
        if (s.status != EngineStatus.WAITING || !engine.autoStart || s.source == null) { opening = null; return false }
        // The engine knows it as it was in the evening. Nothing opens if it was taken away since.
        val source = Restart.present(s.source!!, library) ?: return true
        if (opening.let { it == null || it > now }) opening = if (source == s.source) s.nextOpening else ZoneId.systemDefault().let { Resolver.resolve(source, now, now, it).nextOpening }
        val at = opening; val left = at?.let { Duration.between(now, it).seconds }
        if (at == null || left == null || left > 20) return source != s.source
        // A computer that slept through the hour joins the program where it is now.
        if (coming == null) if (left < -60) begin(source, s.sourceTitle) else gather({ engine.ifPlayed(source, at) }, notBefore = at) { engine.play(source, s.sourceTitle, at) }
        return true
    }

    private var mixing: Job? = null
    private var mixed: MixerState? = null
    /** What somebody has chosen and what comes into force when its recordings are here. */
    private fun wanted() = mixed.takeIf { mixing?.isActive == true }
    /** Another instrument needs other recordings, and so does a part that was silent. A fader needs nothing and is followed at once. */
    private fun mix(m: MixerState) {
        mixing?.cancel(); mixed = m
        val s = engine.state(); val now = s.now
        fun set() { engine.setMixer(m); dirty = true; settle(false) }
        if (now == null || Role.entries.all { m.of(it).instrumentId == s.mixer.of(it).instrumentId && (m.gain(it) <= 0f || s.mixer.gain(it) > 0f) }) return set()
        mixing = scope.launch {
            try {
                // Other music that is on its way gets the instrument as well, and is made next, long before it is heard.
                while (true) (coming ?: break).join()
                withTimeoutOrNull(5000) { while (engine.isChanging) delay(20) }
                engine.ifMixed()?.let { await(parts.order(it.request, m, it.position, 8.0)) }
            } catch (t: kotlinx.coroutines.CancellationException) { throw t } catch (t: Throwable) { problem("mixer", t) }
            set()
        }
    }

    private var anew: Deferred<Boolean>? = null
    /** Music that plays is made anew, or goes on at another place, only where its recordings are here: see [SessionEngine]. */
    private fun mayRefresh(at: SessionEngine.Start): Boolean {
        val before = anew; if (before?.isActive == true) return false
        anew = null
        // Only for a place that somebody has chosen does anybody wait.
        val place = engine.isSeeking
        // What cannot be had must not hold up the music for ever. But nobody has to go to another place without it: the old one plays.
        if (before?.getCompleted() == false) { if (place) engine.unseek(); return !place }
        // Where the next piece is begun in the same step, so is all that is left of this one.
        val first = parts.missing(at.request, at.mixer, at.position, if (at.next == null) 8.0 else 30.0, false) + at.next?.let { parts.missing(it.request, it.mixer, 0, HEAD, true) }.orEmpty()
        val all = first.ifEmpty { if (place && before == null) parts.missing(at.request, at.mixer, at.position, SIGHT, false).take(1) else first }
        if (all.isEmpty()) return true
        if (place && !reach) { engine.unseek(); return false }
        if (place) hurry(all)
        anew = scope.async { await(all) { if (place) tell(Tell.Loading(it)) }.also { if (place) tell(Tell.Loading(null)) } }
        return false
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

    /** How far one has to see into a piece to make its first [seconds]: the master listens two seconds ahead, and further with every second. */
    private fun reach(seconds: Double) = 2.3 + 1.5 * seconds

    private suspend fun hint(source: SessionSource) {
        val now = Instant.now(); val zone = ZoneId.systemDefault(); if (parts.readiness.has(source, now)) return
        val r = parts.first(source, now, zone) ?: return
        if (await(parts.order(r, r.mixer, 0, reach(2.0)))) { calm(); if (!engine.isSounding) parts.readiness.hint(source, now, zone, 2.0) }
    }

    private var ordered: Pair<PieceRequest, MixerState>? = null
    private var order: Job? = null
    /**
     * One piece passes into the next in one long step of the engine, in which nothing can be waited for. So the recordings of the next one are sent for
     * long before, and in the worst case the step waits for them. Returns what it has to wait for.
     */
    private fun follow(): Job? {
        val c = engine.coming() ?: return null
        if (c.request to c.mixer != ordered) {
            ordered = c.request to c.mixer; order?.cancel()
            order = scope.launch {
                try {
                    while (!plenty && (engine.coming()?.inFrames ?: 0) > 30L * SAMPLE_RATE) delay(100)
                    await(parts.order(c.request, c.mixer, 0, HEAD, measured = true))
                } catch (t: kotlinx.coroutines.CancellationException) { throw t } catch (t: Throwable) { problem("following", t) }
            }
        }
        return order?.takeIf { it.isActive && c.inFrames < 2L * SAMPLE_RATE }
    }

    private var latest: List<PieceRequest> = emptyList()
    private suspend fun propose(requests: List<PieceRequest>) {
        val now = requests.take(Readiness.MOST_PROPOSALS); latest = now
        if (now.isEmpty()) return parts.readiness.clearProposals()
        for (i in now.indices) {
            if (latest !== now) return
            calm(); if (!await(parts.order(now[i], now[i].mixer, 0, reach(1.5)))) return
            breath(); parts.readiness.propose(now.take(i + 1), 1.5) { topUp(1.0); latest === now }
        }
    }

    // ---- samples ----

    private var sampling: Job? = null

    private fun sample(style: String?, instrument: String?, make: () -> com.storescore.engine.play.Sample) {
        val same = now == style to instrument
        back(); if (same) return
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
                sampling = null; back()
            } catch (t: kotlinx.coroutines.CancellationException) { throw t } catch (t: Throwable) { problem("sample $style$instrument", t); sampling = null; back() }
        }
    }
    private var now: Pair<String?, String?>? = null
    private fun endSample() {
        if (now == null) return
        sampling?.cancel(); sampling = null; now = null; control(SAMPLE, "on", yes(false)); tell(Tell.Sample(null, null, 0f))
    }
    /** After a sample the music comes back. Where a place was chosen that it has not reached yet, the recordings of that place come first. */
    private fun back() {
        if (now == null) return
        endSample()
        if (engine.isSeeking && engine.state().status == EngineStatus.PLAYING) { if (coming == null) hear(Ask.Resume) } else engine.hold(false)
        settle(false)
    }

    // ---- making music and feeding the speaker ----

    private val out = ShortArray(2 * 2048)
    private var gain = -1f
    private var least = 0.0
    private var plenty = false

    /**
     * How many seconds the speaker has in stock while somebody looks. Little is enough where each step of the work is short, and lets a hand on a fader be
     * heard soon. A slow device needs more than its longest step takes, and any device in the beginning, when a browser still translates what it runs for the
     * first time. The stock goes down over minutes, not at once: where the player stood still for a second, it does so again. While nobody looks there is no
     * hand on a fader, and the speaker gets all it may have.
     */
    private var stock = 0.0; private var toppedMs = 0.0
    /** When something new was begun of which the speaker has nothing yet. */
    private var beganMs = 0.0

    /** Hands finished music on until the speaker has its stock, or [seconds] if that is more. */
    private fun topUp(seconds: Double) {
        if (!engine.isSounding) { toppedMs = 0.0; return }
        val now = steady(); if (toppedMs > 0) { val step = (now - toppedMs) / 1000; stock = maxOf(stock - step * SHRINK, step * 2) }; toppedMs = now
        if (engine.generation != generation) { generation = engine.generation; control(MUSIC, "flush", yes(true)) }
        while (true) {
            stock = stock.coerceIn(least, MOST)
            val has = pending(MUSIC); if (has >= maxOf(seconds, if (visible) stock else UNSEEN) * SAMPLE_RATE) break
            // An engine that is read empty believes that it ran dry, and gives nothing until it has a second and a half again. The speaker still has enough.
            if (engine.bufferedFrames < 2048 && has > SAMPLE_RATE / 10) break
            val n = engine.read(out, 0, 2048); if (n == 0) break
            // On a slow device what follows a beginning takes about as long as the beginning.
            if (beganMs > 0) { stock = maxOf(stock, (now - beganMs) / 1000); beganMs = 0.0 }
            remember(n); play(MUSIC, out, n)
        }
        val g = engine.gains.at(steady().toLong()); if (abs(g - gain) > 0.001f) { gain = g; control(MUSIC, "gain", num(g)) }
    }

    /** What the speaker was sent lately. The light moves with what is heard now, and the speaker has more in stock than the engine remembers. */
    private val sent = ShortArray(2 * SENT); private var sentTo = 0L
    private val tap = SpectrumTap(bands = 6); private val look = ShortArray(2 * SpectrumTap.FRAMES); private var lookedMs = 0.0
    private fun remember(n: Int) {
        val at = (sentTo % SENT).toInt(); val a = minOf(n, SENT - at)
        out.copyInto(sent, 2 * at, 0, 2 * a); if (a < n) out.copyInto(sent, 0, 2 * a, 2 * n)
        sentTo += n
    }
    private fun levels(): List<Float> {
        val now = steady(); val from = sentTo - pending(MUSIC) - SpectrumTap.FRAMES
        if (from < maxOf(0, sentTo - SENT)) look.fill(0) else {
            val at = (from % SENT).toInt(); val a = minOf(SpectrumTap.FRAMES, SENT - at)
            sent.copyInto(look, 0, 2 * at, 2 * (at + a)); if (a < SpectrumTap.FRAMES) sent.copyInto(look, 2 * a, 0, 2 * (SpectrumTap.FRAMES - a))
        }
        tap.update(look, (now - lookedMs).coerceIn(0.0, 200.0)); lookedMs = now
        return tap.levels.map { (it * 1000).toInt() / 1000f }
    }

    /** Called right before everything stands still for a request that nobody foresaw. */
    fun beforeWaiting() = topUp(4.0)

    /** Milliseconds of work before messages are heard again. */
    private val stint = stint()
    private suspend fun work() {
        while (true) {
            topUp(0.0)
            val until = steady() + stint; var worked = false; var missing: Job? = null
            try {
                // Music that other music is about to replace is made only a little further, and what follows in it is not made at all.
                Fetching.hurry = engine.isChanging || engine.bufferedFrames < 10L * SAMPLE_RATE && (engine.coming()?.inFrames ?: Long.MAX_VALUE) > 3L * SAMPLE_RATE
                var look = true
                while (steady() < until) {
                    missing = (if (!engine.isChanging && (look || engine.isTurning)) follow() else null) ?: Fetching.missing()?.let { short(it); it.done }; if (missing != null) break
                    look = false
                    Fetching.step()
                    if (!engine.pump()) break
                    worked = true
                }
            } catch (t: Throwable) { problem("pump", t) }
            plenty = !worked && missing == null
            when {
                missing != null -> withTimeoutOrNull(20) { missing.join() }
                worked -> breath()
                else -> delay(if (engine.isSounding) 20 else 60)
            }
        }
    }

    private suspend fun ticks() {
        var n = 0
        while (true) {
            delay(33)
            if (visible && engine.isSounding) tell(Tell.Levels(levels()))
            // In silence there is little to do, except where music could not be made: the engine tries again by itself.
            if (++n % 8 == 0 && (engine.isSounding || n % (if (told == EngineStatus.ERROR) 32 else 240) == 0)) try {
                val before = engine.state().status
                // What somebody has asked for comes first, and it is on its way.
                if (!opens() && (coming == null || engine.isSounding)) engine.tick()
                // A pause ended together with the night in which the computer slept, and the program began as it was the evening before.
                val s = engine.state(); if (before == EngineStatus.PAUSED && engine.isSounding && Restart.isOld(s.source, library)) { engine.stop(); Restart.present(s.source!!, library)?.let { begin(it, s.sourceTitle) } }
                settle(engine.state().status != before)
            } catch (t: Throwable) { problem("tick", t) }
        }
    }

    private fun settle(changed: Boolean) {
        val s = engine.state(); told = s.status
        // What the music that could not be made still lacks must not hold up the next.
        if (told == EngineStatus.ERROR && !engine.isSounding) Fetching.step()
        // The screen shows an instrument as chosen from the first moment, not only once it is heard.
        val w = WireState.of(s).let { w -> wanted()?.let { w.copy(mixer = it) } ?: w }
        val going = shown
        tell(Tell.State(when {
            going != null && s.status != EngineStatus.PLAYING -> w.copy(status = EngineStatus.PREPARING, source = going.first, sourceTitle = going.second, now = null, next = null)
            // Play was pressed.
            coming != null && s.status == EngineStatus.PAUSED -> w.copy(status = EngineStatus.PREPARING, pause = null)
            else -> w
        }, sought))
        val on = engine.isSounding
        if (on != sounding) { sounding = on; if (on) { parts.readiness.clear(); topUp(0.0) }; control(MUSIC, "on", yes(on)) }
        val t = steady()
        if (!changed && (t - savedMs < 5000 || !dirty && !on)) return
        dirty = false
        val snapshot = engine.snapshot() ?: return
        savedMs = t
        val session = StoredSession(snapshot, s.sourceTitle); if (session == stored) return
        stored = session
        tell(Tell.Session(SessionCodec.encode(StoredSession.serializer(), session)))
    }

    companion object {
        /** Seconds of a piece that are made at once when it follows another, and when it is one of the proposals that are being tried. */
        const val HEAD = 18.0
        private const val QUICK = 9.0
        private const val OPENING = 6.0
        /**
         * Where the first seconds of a chosen place are here already, one delivery of those up to here has to come as well. If none does, that place would soon
         * fall silent, and the old one has more in stock.
         */
        private const val SIGHT = 24.0
        private const val MUSIC = "music"
        private const val SAMPLE = "sample"
        /** Six seconds: more than the speaker ever has in stock. */
        private const val SENT = 1 shl 18
        /** The most of [stock], and what it loses in a second. */
        private const val MOST = 2.5
        private const val SHRINK = 0.005
        /** What the speaker has while nobody looks. */
        private const val UNSEEN = 4.0
    }
}
