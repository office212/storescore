package com.storescore.engine.play

import com.storescore.engine.master.MasterState
import com.storescore.engine.master.RenderAhead
import com.storescore.engine.master.SpectrumTap
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Rng
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.session.AudioEvent
import com.storescore.engine.session.DEFAULT_CROSSFADE_SEC
import com.storescore.engine.session.BlockContent
import com.storescore.engine.session.DuckState
import com.storescore.engine.session.ItemSequence
import com.storescore.engine.session.PlannedTrack
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.Recovery
import com.storescore.engine.session.RecoveryDecision
import com.storescore.engine.session.RestartReason
import com.storescore.engine.session.Schedule
import com.storescore.engine.session.SessionCodec
import com.storescore.engine.session.SessionSnapshot
import com.storescore.engine.session.SessionSource
import com.storescore.engine.session.SessionStatus
import com.storescore.engine.session.SilentReason
import com.storescore.engine.session.SleepTimer
import com.storescore.engine.session.TrackPlan
import com.storescore.engine.session.TrackPlanner
import com.storescore.engine.session.items
import com.storescore.engine.session.safeFade
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

/**
 * Plays sessions: plan, compose, render, master, crossfade, buffer. Platform neutral; the owner supplies time and an output.
 *
 * Threads: every method belongs to one control thread, except [read], [isSounding] and [gains], which the output thread uses, and [levels], which
 * belongs to the UI thread. Composing and rendering happen on the buffer's own producer thread.
 *
 * The owner calls [tick] a few times a second while [isSounding]; everything that depends on time is settled there.
 */
class SessionEngine(
    private val parts: EngineParts,
    private val clock: () -> Instant,
    /** Milliseconds that never jump, counting through device sleep. */
    private val steadyMs: () -> Long,
    private val zone: () -> ZoneId,
    /** Frames already taken by the output but not yet heard. */
    private val latencyFrames: () -> Long = { 0 },
    private val threaded: Boolean = true,
    private val bufferSec: Double = 90.0,
    /** See [RenderAhead]: whether the render thread is in a hurry. */
    private val onRenderPace: ((urgent: Boolean) -> Unit)? = null,
    /** See [RenderAhead]. More where one thread does everything: right after a change there is little music in stock, and other work goes on. */
    private val cushionMs: Int = 200,
    /**
     * Begins only with as much music as it took time to make, up to [PATIENCE_MS]. For an owner whose one thread also feeds the speaker: the steps in which
     * a slow device opens its instruments are long, and there are more of them to come.
     */
    private val patient: Boolean = false,
    /**
     * Asked before the music that plays is made anew from this place on, for the clock or for another mixer. That is one step, in which nothing can be waited for.
     * An owner whose recordings are not here yet says no, and is asked again with the next [tick].
     */
    private val mayRefresh: (Start) -> Boolean = { true },
    private val onProblem: (Throwable) -> Unit = {},
) {
    private val planner = TrackPlanner(parts.presets)

    /**
     * Whether the next start out of silence first gathers some seconds of music. Not after a tap, because somebody waits for the sound;
     * but where nobody does and the phone is busy, so that the music does not stutter.
     */
    var calmStart = false

    private class Session(val source: SessionSource, val title: L10n?, val anchor: Instant, val zone: ZoneId, val score: Score) {
        val clocked get() = score.clocked
        val fixedTitles: Map<String, String> = source.items().filterIsInstance<PlayItem.Fixed>().mapNotNull { i -> i.title?.let { i.id to it } }.toMap()
    }

    val gains = Gains()

    /** Seconds of crossfade where the source does not bring its own. */
    var crossfadeSec: Int = DEFAULT_CROSSFADE_SEC
    /** Whether the program may start by itself at opening time. */
    var autoStart: Boolean = true

    @Volatile private var session: Session? = null
    @Volatile private var ahead: RenderAhead? = null
    internal val buffer: RenderAhead? get() = ahead
    @Volatile private var lines: List<Line> = emptyList()
    /** The user's own mixer; null keeps each item's. */
    private var mixer: MixerState? = null
    private var mixerDirty = false
    private var sleep: SleepTimer? = null

    private var pausedByUser = false
    private var pausedAt: Instant? = null
    private var outputLost = false
    private var held = false
    private var failed = false

    /** Set when nothing is loaded but the last session could go on. */
    private var parked: SessionSnapshot? = null
    private var offerContinue = false
    /** A program outside opening hours. */
    private var waiting = false

    @Volatile private var swapsAsked = 0
    @Volatile private var swapsDone = 0
    @Volatile private var problem: Throwable? = null
    private val problemTimes = ArrayDeque<Long>()
    private var target: PlannedTrack? = null
    private var refreshing = false
    private var refreshedMs = -REFRESH_MS

    /** True while the output should pull audio. */
    @Volatile var isSounding = false; private set
    @Volatile private var refilling = false
    /** Changes when a new buffer begins that has nothing to do with the audio read before. */
    @Volatile var generation = 0; private set

    // ---- output thread ----

    /** Interleaved 16 bit stereo. Returns 0 while nothing is ready. Never blocks or allocates. */
    fun read(out: ShortArray, offset: Int, frames: Int): Int {
        val a = ahead ?: return 0
        if (!isSounding || !a.isReady) return 0
        // After running dry, one longer gap is better than a stutter.
        if (refilling) { if (a.bufferedFrames < REFILL && a.failure == null && !a.isComplete) return 0; refilling = false }
        val n = a.read(out, offset, frames)
        if (n < frames && !a.isComplete) refilling = true
        return n
    }

    /** For an owner that drives the producer itself and has to fetch recordings: what the engine will turn to next. That then takes one long step. */
    fun coming(): Coming? = lines.lastOrNull()?.takeIf { it.first != null }?.coming()
    /** Whether that is the very next step. Costs next to nothing, unlike [coming], which looks into the plan. */
    val isTurning: Boolean get() = lines.lastOrNull()?.isTurning == true

    // ---- UI thread ----

    private val tap = SpectrumTap(bands = 6)
    private var tapMs = 0L

    /** Slow frequency band levels, 0..1. */
    fun levels(): FloatArray {
        val now = steadyMs()
        val elapsed = now - tapMs
        if (elapsed >= 45) {
            tapMs = now
            val a = ahead
            if (a != null && isSounding) tap.update(a, minOf(elapsed, 200).toDouble(), latencyFrames()) else tap.levels.fill(0f)
        }
        return tap.levels
    }

    // ---- foretelling ----

    // A player that has to fetch its recordings asks what a command would play first, fetches that, and gives the command "as of" the moment it asked
    // about. Programs depend on that moment, down to the choice of the piece.

    /** The first piece after a command, and the frame of it at which the music begins. [next]: the piece after it, where that is begun in the same step. */
    class Start internal constructor(val request: PieceRequest, val mixer: MixerState, val position: Long, val next: Start? = null)

    fun ifPlayed(source: SessionSource, now: Instant): Start? {
        val score = newSession(source, null, now).score; val track = score.plan.trackAt(0) ?: return null
        val request = score.choose(track, track.request, 0, 0, 0, true, false).request
        return Start(request, request.mixer, 0)
    }

    /** Null if the music only pauses: then it is still in the buffer. */
    fun ifResumed(now: Instant): Start? {
        val p = parked ?: return null
        val again = asked(p, now)
        val d = Recovery.decide(again, now, RestartReason.SCHEDULED_OPENING, zone())
        if (d is RecoveryDecision.Resume) {
            val request = newSession(p.source, null, now).score.choose(d.track, d.track.request, d.positionFrames, -d.positionFrames, 0, true, d.continueAt != null).request
            return Start(request, again.liveMixer() ?: request.mixer, d.positionFrames)
        }
        return ifPlayed(p.source, now)?.let { Start(it.request, p.liveMixer() ?: it.mixer, 0) }
    }

    fun ifSkipped(now: Instant): Start? {
        val s = session ?: return null
        val r = (if (s.clocked) ifPlayed(s.source, now)?.request else following(s, null)?.request) ?: return null
        return Start(r, mixer ?: r.mixer, 0)
    }

    /** True from a command until the producer has turned to what it asked for. */
    val isChanging: Boolean get() = swapsAsked != swapsDone

    /** What [setMixer] would make anew, and from where on. Right after a command that is the new music already, although the old one is still heard. */
    fun ifMixed(): Start? {
        val frame = ahead?.playheadFrame ?: return null
        val line = lineAt(frame) ?: lines.lastOrNull() ?: return null
        val h = line.heardAt(frame); val request = (h?.cue ?: line.first)?.request ?: return null
        // The length of the next one may still change by some seconds, in the last piece before a change of block.
        val next = h?.takeIf { it.cue.endFrame - it.frame < frames(NEAR_END_SEC) }?.let { line.after(it.cue)?.request }
        return Start(request, mixer ?: request.mixer, h?.frame ?: 1, next?.let { Start(it, mixer ?: it.mixer, 0) })
    }

    // ---- control thread ----

    fun play(source: SessionSource, title: L10n?, asOf: Instant? = null) {
        mixer = null; mixerDirty = false
        // Trying one proposal after the other is still the same evening.
        if (!(source.proposal && session?.source?.proposal == true)) { sleep = null; gains.setSleep(null) }
        val now = clock()
        val prepared = if (ahead == null && source.scheduled) parts.readiness.program(source, now) else null
        val d = prepared?.let { Recovery.decide(it, now, RestartReason.SCHEDULED_OPENING, zone()) }
        if (d is RecoveryDecision.Resume) { gains.onAudio(AudioEvent.USER_PLAY, steadyMs()); apply(d, prepared, title) }
        else begin(if (ahead == null) parts.readiness.adopt(source) else source, title, asOf)
    }

    /** What [resume] would need first after a restart, made in advance. Any thread, as long as [snapshot] was taken on the control thread. */
    fun prepareResume(snapshot: SessionSnapshot, now: Instant) {
        val again = asked(snapshot, now)
        when (val d = Recovery.decide(again, now, RestartReason.SCHEDULED_OPENING, zone())) {
            is RecoveryDecision.Resume -> parts.readiness.prepare(d.track.request, again.liveMixer() ?: d.track.request.mixer, d.positionFrames, masterState(again))
            is RecoveryDecision.Rejoin -> parts.readiness.prepare(snapshot.source, now, zone())
            is RecoveryDecision.Silent -> Unit
        }
    }

    private fun masterState(s: SessionSnapshot) = runCatching { SessionCodec.json.decodeFromString(MasterState.serializer(), s.levelerState) }.getOrNull()

    /** Starts [source] now; keeps mixer and sleep timer. */
    private fun begin(source: SessionSource, title: L10n?, asOf: Instant? = null) {
        val now = asOf ?: clock()
        gains.onAudio(AudioEvent.USER_PLAY, steadyMs())
        pausedByUser = false; outputLost = false; failed = false; parked = null; offerContinue = false; target = null
        val s = newSession(source, title, now)
        session = s
        if (s.clocked && Schedule.of(source, s.zone)!!.segmentAt(now) == null) return unload(waiting = true)
        waiting = false
        switchTo(true, if (source.proposal) QUICK_LEAD_SEC else LEAD_SEC) { frame, lead ->
            // The clock names the moment the first new frame is heard; a swap is prepared a little before that.
            val fresh = if (lead == null && frame == 0L || !s.clocked || asOf != null) s else newSession(source, title, heardTime(frame))
            if (fresh !== s) synchronized(this) { if (session === s) session = fresh }
            Line(parts, fresh.score, frame, frame, null, lead, mixer, closing(fresh, frame, heardTime(frame)), tag = fresh)
        }
    }

    fun resume(asOf: Instant? = null) {
        val p = parked
        gains.onAudio(AudioEvent.USER_PLAY, steadyMs())
        outputLost = false
        if (p != null) {
            val now = asOf ?: clock()
            val again = asked(p, now)
            val title = session?.title
            when (val d = Recovery.decide(again, now, RestartReason.SCHEDULED_OPENING, zone())) {
                is RecoveryDecision.Silent -> if (d.reason == SilentReason.CLOSED) begin(p.source, title, asOf) else { mixer = p.liveMixer(); begin(p.source, title, asOf) }
                else -> apply(d, again, title, asOf)
            }
            return
        }
        if (failed) { session?.let { begin(it.source, it.title) }; return }
        if (!pausedByUser && pausedAt == null) { update(); return }
        pausedByUser = false
        comeBack()
    }

    /** The person asked, so what held the music back no longer counts. */
    private fun asked(p: SessionSnapshot, now: Instant) =
        p.copy(status = SessionStatus.PLAYING, sleepTimer = null, autoStart = true, savedAt = if (p.source.scheduled) p.savedAt else now)

    fun pause() {
        if (ahead == null) return
        pausedByUser = true
        rest()
    }

    /** Ends the session. It can still be continued. */
    fun stop() {
        val s = snapshot() ?: return
        parked = s.copy(status = SessionStatus.STOPPED_BY_USER)
        offerContinue = s.track != null
        unload(waiting = false)
    }

    fun next(asOf: Instant? = null) = next(null, asOf)

    private fun next(after: PlannedTrack?, asOf: Instant?) {
        val s = session ?: return
        if (ahead == null) return
        if (s.clocked) {
            pausedByUser = false; pausedAt = null
            return begin(s.source, s.title, asOf)
        }
        val following = following(s, after) ?: return
        target = following
        pausedByUser = false; outputLost = false; failed = false
        gains.onAudio(AudioEvent.USER_PLAY, steadyMs())
        switchTo(true, if (s.source.proposal) QUICK_LEAD_SEC else LEAD_SEC) { frame, lead -> Line(parts, s.score, frame, frame, Opening(following), lead, mixer, tag = s) }
    }

    private fun following(s: Session, after: PlannedTrack?): PlannedTrack? {
        val current = after ?: target ?: heard()?.cue?.planned ?: lines.lastOrNull()?.first?.planned ?: s.score.plan.trackAt(0) ?: return null
        val following = s.score.plan.next(current) ?: s.score.plan.trackAt(0) ?: return null
        // One saved piece on endless repeat: "next" means something new.
        return if (following.request != current.request) following else following.copy(request = following.request.copy(seed = Rng.derive(current.request.seed, "next")))
    }

    /** Heard within a moment, without a restart. Holding a fader sends many of these; each waits for the one before. */
    fun setMixer(m: MixerState) {
        mixer = m
        parked = parked?.copy(mixer = m)
        mixerDirty = true
        applyMixer()
    }

    fun setVolume(v: Float) = gains.setVolume(v, steadyMs())

    fun setSleepTimer(length: Duration?) {
        sleep = length?.let { SleepTimer.after(clock(), it, fadeSec = if (it < Duration.ofMinutes(2)) 10 else 30) }
        armSleep()
    }

    private fun armSleep() {
        val t = sleep
        gains.setSleep(t?.let { steadyMs() + it.remaining(clock()).toMillis() }, (t?.fadeSec ?: 0) * 1000L)
    }

    /** Focus changes, calls, a lost speaker. */
    fun onAudio(event: AudioEvent) {
        gains.onAudio(event, steadyMs())
        if (event == AudioEvent.OUTPUT_LOST) outputLost = true
        if (gains.duck.paused) rest() else if (!pausedByUser && pausedAt != null) comeBack() else update()
    }

    /** The speaker that went away is back. */
    fun onOutputReturned() {
        if (!outputLost) return
        outputLost = false
        gains.onAudio(AudioEvent.USER_PLAY, steadyMs())
        if (!pausedByUser) comeBack()
    }

    /** Rests while a sample is played over it. */
    fun hold(on: Boolean) {
        if (held == on) return
        held = on
        if (on) rest() else if (!pausedByUser && !gains.duck.paused) comeBack()
    }

    private fun rest() {
        if (pausedAt == null && ahead != null) pausedAt = clock()
        update()
    }

    private fun comeBack() {
        val since = pausedAt
        pausedAt = null
        val s = session
        if (s == null || ahead == null) { update(); return }
        val now = clock()
        if (since != null && s.clocked && Duration.between(since, now).abs() > REBASE) {
            val snap = snapshot()!!.copy(status = SessionStatus.PLAYING, savedAt = since, ducking = DuckState())
            return apply(Recovery.decide(snap, now, RestartReason.SYSTEM_KILL, zone()), snap, s.title)
        }
        update()
        if (s.clocked) checkClock()
    }

    // ---- recovery ----

    /** After a restart of the process. Acts on the decision and returns it, so that the owner can set alarms. */
    fun restore(snapshot: SessionSnapshot, reason: RestartReason, title: L10n?): RecoveryDecision {
        val d = Recovery.decide(snapshot, clock(), reason, zone())
        gains.setVolume(snapshot.volume, steadyMs() - 1000)
        apply(d, snapshot, title)
        return d
    }

    private fun apply(d: RecoveryDecision, snap: SessionSnapshot, title: L10n?, asOf: Instant? = null) {
        mixer = snap.liveMixer()
        sleep = snap.sleepTimer?.takeIf { !it.expired(clock()) }
        armSleep()
        pausedByUser = false; pausedAt = null; failed = false; outputLost = false
        when (d) {
            is RecoveryDecision.Silent -> {
                session = newSession(snap.source, title, snap.anchor)
                parked = snap
                offerContinue = d.offerResume && snap.track != null
                unload(waiting = d.reason == SilentReason.CLOSED)
            }
            is RecoveryDecision.Rejoin -> begin(snap.source, title, asOf)
            is RecoveryDecision.Resume -> {
                gains.restoreDuck(DuckState(byUser = snap.ducking.byUser))
                parked = null; offerContinue = false; waiting = false; target = null
                val s = newSession(snap.source, title, d.continueAt ?: snap.anchor)
                session = s
                val state = masterState(snap)
                // In a running buffer the playhead moves on until the swap; then the live position counts, not the saved one.
                switchTo(false) { frame, _ ->
                    val here = heardAt(frame)?.takeIf { it.cue.request.seed == d.track.request.seed && it.cue.request.recipe == d.track.request.recipe }
                    val position = here?.frame ?: d.positionFrames
                    val after = frame + d.track.handoverFrame - d.track.startFrame - position
                    Line(
                        parts, s.score, if (d.continueAt == null) frame else after, frame,
                        Opening(d.track, d.track.request, position, here?.cue?.mastering?.stateAt(position) ?: state, inPlan = d.continueAt == null),
                        null, mixer, closing(s, frame, heardTime(frame)), tag = s,
                    )
                }
            }
        }
    }

    /** Everything needed to go on after the process is gone; null when there is no session. */
    fun snapshot(): SessionSnapshot? {
        parked?.let { return it }
        val s = session ?: return null
        // Just after a switch the old session is still heard, but the new one is what has to survive.
        val h = heard()?.takeIf { lineAt(heardFrame())?.tag === s }
        val cue = h?.cue ?: lines.lastOrNull()?.takeIf { it.tag === s }?.first
        val track = cue?.let { it.planned.copy(request = it.request.copy(mixer = it.planned.request.mixer), playFrames = it.endFrame) }
            ?: if (s.clocked) null else target ?: s.score.plan.trackAt(0)
        val held = pausedByUser || (gains.duck.paused && !gains.duck.resumesItself && !outputLost)
        return SessionSnapshot(
            source = s.source, anchor = s.anchor, track = track, positionFrames = h?.frame ?: 0, savedAt = clock(),
            status = if (held) SessionStatus.PAUSED_BY_USER else SessionStatus.PLAYING,
            mixer = mixer ?: track?.request?.mixer ?: MixerState(),
            levelerState = h?.cue?.mastering?.stateAt(h.frame)?.let { SessionCodec.json.encodeToString(MasterState.serializer(), it) } ?: "",
            volume = gains.volume, ducking = gains.duck, sleepTimer = sleep, autoStart = autoStart,
        )
    }

    /** What the user set, or null if the track simply plays its own mixer. */
    private fun SessionSnapshot.liveMixer(): MixerState? = mixer.takeIf { it != (track?.request?.mixer ?: MixerState()) }

    // ---- time ----

    fun tick() {
        val s = session ?: return
        val now = clock()
        if (sleep?.expired(now) == true && ahead != null) {
            parked = snapshot()
            offerContinue = true
            return unload(waiting = s.clocked)
        }
        if (waiting) {
            if (autoStart && Recovery.decide(snapshot()!!, now, RestartReason.SCHEDULED_OPENING, zone()) is RecoveryDecision.Rejoin) begin(s.source, s.title)
            return
        }
        val a = ahead ?: return
        problem?.let { problem = null; return onFailure(it) }
        prune()
        if (isSounding && a.isEnded && a.playheadFrame - heardFrame() < SAMPLE_RATE / 10) return finished(s, now)
        applyMixer()
        checkClock()
    }

    private fun finished(s: Session, now: Instant) {
        parked = if (s.clocked) SessionSnapshot(s.source, s.anchor, savedAt = now, volume = gains.volume, autoStart = autoStart, mixer = mixer ?: MixerState()) else null
        // Still open means something went wrong with the plan; join again instead of falling silent.
        if (s.clocked && Schedule.of(s.source, zone())!!.let { it.segmentAt(now) != null && it.openUntil(now)?.isAfter(now.plusSeconds(20)) != false }) return begin(s.source, s.title)
        offerContinue = false
        unload(waiting = s.clocked)
    }

    /** Keeps a program within two seconds of the wall clock, whatever made them drift: a pause, a slow phone, a corrected clock. */
    private fun checkClock() {
        val s = session ?: return
        val a = ahead ?: return
        if (!s.clocked || !isSounding || !a.isReady || swapsAsked != swapsDone) return
        val line = lines.lastOrNull() ?: return
        val heard = heardFrame()
        // New music that still fades in over the old one would start over.
        if (heard < line.startFrame + frames(LEAD_SEC)) return
        val now = clock()
        val off = heard - line.zero - framesBetween(s.anchor, now)
        if (s.zone == zone() && abs(off) <= frames(2.0)) return
        if (s.zone == zone() && abs(off) <= framesOf(REBASE)) {
            // Same music, new timing: only the lengths of the coming tracks change.
            if (isAllowed()) refresh(shift = off)
        } else {
            val snap = snapshot()!!.copy(savedAt = now)
            apply(Recovery.decide(snap, now, RestartReason.SYSTEM_KILL, zone()), snap, s.title)
        }
    }

    private fun onFailure(t: Throwable) {
        onProblem(t)
        val s = session ?: return
        val ms = steadyMs()
        problemTimes.addLast(ms)
        while (problemTimes.first() < ms - 600_000) problemTimes.removeFirst()
        if (problemTimes.size > MAX_PROBLEMS) { failed = true; parked = snapshot()?.copy(track = null, positionFrames = 0); unload(waiting = false); return }
        val broken = ahead?.failure != null
        if (!broken) swapsDone = swapsAsked
        when {
            // Only a change to the running music failed; it simply goes on as it was.
            !broken && refreshing -> Unit
            s.clocked -> begin(s.source, s.title)
            // The newest track is the one that fails; what is buffered covers the change to the one after it.
            else -> next(if (broken) lines.lastOrNull()?.last?.planned else null, null)
        }
    }

    // ---- plumbing ----

    /** Builds a line on the producer thread and moves to it: with a full crossfade out of the running music, or at the same spot when not [withLead]. */
    private fun switchTo(withLead: Boolean, leadSec: Double = LEAD_SEC, make: (frame: Long, lead: ShortArray?) -> Line) {
        val a = ahead
        mixerDirty = false
        refreshing = false
        if (a == null || a.isEnded || !a.isReady || pausedAt != null && withLead) {
            pausedAt = null
            a?.close()
            refilling = false
            lines = emptyList()
            ahead = null
            generation++
            val began = steadyMs()
            val line = make(0, null)
            lines = listOf(line)
            swapsDone = swapsAsked
            ahead = RenderAhead(line, 0, bufferSec, readyMs = if (calmStart) CALM_MS else QUICK_MS, threaded = threaded, onPace = onRenderPace, onError = { problem = it }, cushionMs = cushionMs,
                enough = if (patient) { made -> ms(made) >= minOf(steadyMs() - began, PATIENCE_MS) } else null)
            update()
            return
        }
        pausedAt = null
        val ticket = ++swapsAsked
        var line: Line? = null
        a.replaceFrom(onDone = {
            synchronized(this) { line?.let { lines = lines + it } }
            swapsDone = ticket
        }) { frame ->
            make(frame, if (withLead) lead(a, frame, leadSec) else null).also { line = it }
        }
        update()
    }

    /** Same music from the same spot, rendered anew. */
    private fun refresh(shift: Long = 0) {
        val s = session ?: return
        refreshedMs = steadyMs()
        switchTo(false) { frame, _ ->
            val line = lineAt(frame) ?: lines.last()
            val h = line.heardAt(frame)
            // Without a position the line is still fading in; its first track then starts over, as the same piece: from frame 0 on the clock would give it another length.
            val cue = h?.cue ?: line.first
            val position = h?.frame ?: 1
            val opening = cue?.let { Opening(it.planned, it.request, position, h?.cue?.mastering?.stateAt(position), line.inPlan(it)) }
            Line(parts, line.score, line.zero + shift, frame, opening, null, mixer, closing(s, frame, heardTime(frame)), tag = line.tag)
        }
        refreshing = true
    }

    private fun applyMixer() {
        if (!mixerDirty || swapsAsked != swapsDone) return
        val a = ahead
        if (a == null) { mixerDirty = false; return }
        // Every line holds some megabytes until the one after it is heard, so a dragged fader must not make too many.
        if (!a.isReady || a.isEnded || a.failure != null || steadyMs() - refreshedMs < REFRESH_MS) return
        prune()
        if (!isAllowed()) return
        mixerDirty = false
        refresh()
    }

    private fun isAllowed() = ifMixed()?.let(mayRefresh) != false

    /** The next seconds of what is playing, for the new music to fade in over. */
    private fun lead(a: RenderAhead, frame: Long, sec: Double): ShortArray? {
        val hop = SAMPLE_RATE / 10
        val room = (a.playheadFrame + a.bufferedFrames - frame).coerceAtMost(frames(sec))
        val n = (room / hop * hop).toInt()
        if (n < SAMPLE_RATE) return null
        val pcm = ShortArray(2 * n)
        return if (a.peek(frame, pcm, n)) pcm else null
    }

    private fun closing(s: Session, frame: Long, at: Instant): ClosingFade? {
        if (!s.clocked) return null
        val schedule = Schedule.of(s.source, s.zone)!!
        val end = schedule.openUntil(at) ?: return null
        val fade = maxOf(schedule.windowAt(end.minusMillis(1))?.fadeSec ?: 0, MIN_CLOSING_FADE_SEC)
        return ClosingFade(frame + framesBetween(at, end), fade.toLong() * SAMPLE_RATE)
    }

    private fun newSession(source: SessionSource, title: L10n?, anchor: Instant): Session {
        val z = zone()
        val fade = (source as? SessionSource.OfPlaylist)?.let { safeFade(it.playlist.crossfadeSec) } ?: safeFade(crossfadeSec)
        val fixed = source.items().filterIsInstance<PlayItem.Fixed>().map { it.id }.toSet()
        return Session(source, title, anchor, z, Score(planner.plan(source, anchor, z), source.scheduled, fade.toDouble(), fixed))
    }

    private fun unload(waiting: Boolean) {
        ahead?.close()
        ahead = null
        generation++
        lines = emptyList()
        swapsDone = swapsAsked
        this.waiting = waiting
        pausedAt = null; pausedByUser = false; target = null; mixerDirty = false
        update()
    }

    private fun update() {
        val a = ahead
        val on = a != null && !pausedByUser && !gains.duck.paused && !held
        isSounding = on
        if (a != null) if (on) a.resume() else a.pause()
    }

    private fun prune() {
        val h = heardFrame()
        val keep = lines.indexOfLast { it.startFrame <= h && it.heardAt(h) != null }
        if (keep > 0) synchronized(this) { lines = lines.drop(keep) }
        val t = target
        if (t != null && heard()?.cue?.planned === t) target = null
    }

    /** When an output frame will be, or was, heard. */
    private fun heardTime(frame: Long): Instant = clock().plusNanos((frame - heardFrame()) * 1_000_000_000 / SAMPLE_RATE)
    private fun heardFrame(): Long = ((ahead?.playheadFrame ?: 0) - latencyFrames()).coerceAtLeast(0)
    private fun lineAt(frame: Long) = lines.lastOrNull { it.startFrame <= frame }
    private fun heardAt(frame: Long): Heard? = lines.lastOrNull { it.startFrame <= frame && it.heardAt(frame) != null }?.heardAt(frame)
    private fun heard(): Heard? = heardAt(heardFrame())

    // ---- state ----

    private var nextKey: Any? = null
    private var nextTrack: UpcomingTrack? = null

    fun state(): EngineState {
        val s = session
        val a = ahead
        val cause = when {
            a == null -> null
            pausedByUser -> PauseCause.USER
            outputLost -> PauseCause.OUTPUT_LOST
            gains.duck.paused -> if (gains.duck.resumesItself) PauseCause.INTERRUPTED else PauseCause.TAKEN_OVER
            else -> null
        }
        val status = when {
            failed -> EngineStatus.ERROR
            a == null -> if (waiting) EngineStatus.WAITING else EngineStatus.IDLE
            cause != null -> EngineStatus.PAUSED
            !a.isReady || refilling -> EngineStatus.PREPARING
            else -> EngineStatus.PLAYING
        }
        val base = EngineState(
            status, cause, s?.source, s?.title, sleepEndsAt = sleep?.endsAt?.takeIf { a != null }, volume = gains.volume,
            mixer = mixer ?: MixerState(), offerContinue = offerContinue, underruns = a?.underruns ?: 0,
            nextOpening = s?.takeIf { it.clocked }?.let { Schedule.of(it.source, zone())!!.nextOpening(clock()) },
        )
        if (s == null) return base
        if (a == null) {
            val opening = base.nextOpening ?: return base
            return base.copy(next = upcoming(opening) { planner.plan(s.source, opening, zone()).trackAt(0)?.let { describe(s, it, opening) } })
        }
        val at = heardFrame()
        val h = heardAt(at) ?: return base
        val cue = h.cue
        val now = clock()
        val line = lines.last { it.startFrame <= at && it.heardAt(at) != null }
        val owner = line.tag as Session // during a change of session still the one before
        val rendered = heardAt(a.playheadFrame + a.bufferedFrames - 1)
        val live = cue.request.mixer
        return base.copy(
            now = PlayingTrack(
                cue.request, titleOf(owner, cue.planned, cue.piece.title), blockName(owner, cue.planned),
                ms(cue.endFrame), ms(h.frame.coerceAtMost(cue.endFrame)),
                cue.piece.parts.map { it.role to (live.of(it.role).instrumentId ?: it.instrumentId) }.distinctBy { it.first }.sortedBy { it.first },
                if (rendered == null || rendered.cue !== cue) 1f else (rendered.frame.toFloat() / cue.endFrame).coerceIn(0f, 1f),
            ),
            mixer = mixer ?: live,
            next = upcoming(cue) {
                line.after(cue)?.let { describe(owner, it, null) }
            }?.copy(startsAt = now.plusMillis(ms(cue.endFrame - h.frame))),
            endsAt = if (owner === s) endsAt(s, cue, h.frame, now) else null,
        )
    }

    /** Titles need the outline of a piece, so they are looked up once per track. */
    private fun upcoming(key: Any, find: () -> UpcomingTrack?): UpcomingTrack? {
        if (key != nextKey) { nextKey = key; nextTrack = runCatching(find).getOrNull() }
        return nextTrack
    }

    private fun describe(s: Session, t: PlannedTrack, at: Instant?): UpcomingTrack {
        val piece = parts.piece(t.request)
        return UpcomingTrack(t.request, titleOf(s, t, piece.title), blockName(s, t), at)
    }

    private fun titleOf(s: Session, t: PlannedTrack, own: L10n) = s.fixedTitles[t.itemId]?.let { L10n(it, it) } ?: own
    private fun blockName(s: Session, t: PlannedTrack): String? = t.blockId?.let { id -> s.source.blocks().firstOrNull { it.id == id }?.name }

    private fun endsAt(s: Session, cue: Cue, frame: Long, now: Instant): Instant? {
        val end = if (s.clocked) Schedule.of(s.source, s.zone)!!.openUntil(now)
        else ItemSequence.of(s.source)?.totalSec?.let { now.plusSeconds(it).minusMillis(ms(cue.planned.startFrame + frame)) }
        return listOfNotNull(end, sleep?.endsAt).minOrNull()
    }

    private fun ms(frames: Long) = frames * 1000 / SAMPLE_RATE

    fun close() { ahead?.close(); ahead = null; isSounding = false }

    private companion object {
        const val QUICK_MS = 400
        const val CALM_MS = 15_000
        const val PATIENCE_MS = 5_000L
        /** Up to this much off the clock is corrected by the lengths of the coming tracks, without touching the current one. */
        val REBASE: Duration = Duration.ofSeconds(60)
        const val REFILL = SAMPLE_RATE * 3L / 2
        const val LEAD_SEC = 6.0
        /** Music made anew this close to the end of a piece already contains the change to the next one. */
        const val NEAR_END_SEC = 20.0
        /** Somebody is comparing proposals and wants to hear the new one, not the old one leaving. */
        const val QUICK_LEAD_SEC = 1.2
        const val MIN_CLOSING_FADE_SEC = 3
        const val MAX_PROBLEMS = 4
        const val REFRESH_MS = 350L
    }
}

internal fun framesBetween(a: Instant, b: Instant): Long = Duration.between(a, b).let { it.seconds * SAMPLE_RATE + it.nano.toLong() * SAMPLE_RATE / 1_000_000_000 }
internal fun framesOf(d: Duration): Long = d.toMillis() * SAMPLE_RATE / 1000

internal fun SessionSource.blocks() = when (this) {
    is SessionSource.Day -> program.blocks
    is SessionSource.Week -> (program.days.values + program.exceptions.mapNotNull { it.program }).flatMap { it.blocks }
    else -> emptyList()
}

/** Music tapped in the stream of a recipe: that piece alone, or the stream from there on. */
val SessionSource.proposal: Boolean get() = when (this) {
    is SessionSource.Endless -> (item as? PlayItem.Recipe)?.trackSec != null
    is SessionSource.OfPlaylist -> (playlist.items.singleOrNull() as? PlayItem.Fixed)?.request?.recipe != null
    else -> false
}

internal fun SessionSource.items(): List<PlayItem> = when (this) {
    is SessionSource.Endless -> listOf(item)
    is SessionSource.OfPlaylist -> playlist.items
    is SessionSource.Day -> program.blocks.flatMap { it.content.items() } + listOfNotNull(program.closing.music)
    is SessionSource.Week -> (program.days.values + program.exceptions.mapNotNull { it.program }).flatMap { p -> p.blocks.flatMap { it.content.items() } + listOfNotNull(p.closing.music) }
}
