package com.storescore.engine.play

import com.storescore.engine.master.MasterState
import com.storescore.engine.master.RenderAhead
import com.storescore.engine.master.SpectrumTap
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Rng
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.recipe.sameMusic
import com.storescore.engine.session.AudioEvent
import com.storescore.engine.session.DEFAULT_CROSSFADE_SEC
import com.storescore.engine.session.BlockContent
import com.storescore.engine.session.DuckState
import com.storescore.engine.session.ItemSequence
import com.storescore.engine.session.ListStart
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
     * Asked before the music that plays is made anew from this place on, for the clock, for another mixer or for another place, and before music that could not
     * be made is tried again. That is one step, in which nothing can be waited for. An owner whose recordings are not here yet says no, and is asked again with
     * the next [tick].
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

    /** [from]: how its list goes on. [opens]: the piece it begins with, where the plan only begins after that. */
    private class Session(val source: SessionSource, val title: L10n?, val anchor: Instant, val zone: ZoneId, val score: Score, val from: ListStart?, val opens: PlannedTrack?) {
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
    internal val linesHeld: Int get() = lines.size
    /** The user's own mixer; null keeps each item's. */
    private var mixer: MixerState? = null
    private var mixerDirty = false
    private var sleep: SleepTimer? = null

    private var pausedByUser = false
    private var pausedAt: Instant? = null
    private var outputLost = false
    /** A call has the sound, also while the speaker goes and comes back. */
    private var called = false
    private var held = false
    /** Somebody or something wants silence for now. */
    private val rests get() = pausedByUser || gains.duck.paused || held
    /** One piece after the other could not be made. It is tried again by itself: see [giveUp]. */
    private var gaveUp = false
    /** So it is until a try brings music, or somebody asks for something. */
    private val stuck get() = gaveUp && ahead.let { it == null || !it.isReady || it.failure != null }
    /** Between two tries nothing is loaded. */
    private val failed get() = stuck && ahead == null
    /** By [steadyMs]: since when there has been no music, when it was tried last, and when it is again. */
    private var troubleMs = 0L
    private var triedMs = 0L
    /** When something was last given to the output. */
    private var musicMs = 0L
    private var dueMs = 0L
    private var tries = 0
    /** The moment for which the next try is planned. A program chooses its piece by it, so it stays the same while an owner fetches the recordings. */
    private var againAt: Instant? = null
    /** What failed last in a program's list. The next try goes on behind it, or one bad piece at its beginning would silence the whole list. */
    private var bad: ListStart? = null

    /** Set when nothing is loaded but the last session could go on. */
    private var parked: SessionSnapshot? = null
    private var offerContinue = false
    /** A program outside opening hours. */
    private var waiting = false

    @Volatile private var swapsAsked = 0
    @Volatile private var swapsDone = 0
    @Volatile private var problem: Throwable? = null
    private val problemTimes = ArrayDeque<Long>()
    private var refusedMs = -REFUSED_MS
    private var target: PlannedTrack? = null
    private var refreshing = false
    private var refreshedMs = -REFRESH_MS
    /** Another place in the piece that is heard, chosen by hand. From then on it counts as what is heard, although the old one still sounds for a moment. */
    private class Sought(val line: Line, val cue: Cue, val position: Long, val since: Instant, val sinceMs: Long) {
        /** The output frame at which the music from there begins. None yet while it waits for its recordings or for the end of a pause. */
        @Volatile var from = NEVER
        val waits get() = from == NEVER
        /** Where the piece will be left. */
        var end = cue.piece.totalFrames
    }
    private var sought: Sought? = null
    /** A place that something else was chosen after before it was heard. Only the screen still counts from it, so that it does not go back to the old one. */
    private var passed: Sought? = null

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

    fun ifPlayed(source: SessionSource, now: Instant): Start? = ifPlayed(source, now, null)

    private fun ifPlayed(source: SessionSource, now: Instant, from: ListStart?): Start? {
        val score = newSession(source, null, now, from).score; val track = score.plan.trackAt(0) ?: return null
        val request = score.choose(track, track.request, 0, 0, 0, true, false).request
        return Start(request, request.mixer, 0)
    }

    /** Null if the music only pauses and is still in the buffer. */
    fun ifResumed(now: Instant): Start? {
        sought?.takeIf { it.waits }?.let { w -> val s = session; return if (s == null || !s.clocked || onward(w, s, now) != null) start(w) else ifSkipped(now) }
        val p = parked; val again = (if (p != null) asked(p, now) else rested(now)) ?: return null
        val d = Recovery.decide(again, now, if (p != null) RestartReason.SCHEDULED_OPENING else RestartReason.SYSTEM_KILL, zone())
        if (d is RecoveryDecision.Resume) {
            val request = newSession(again.source, null, now).score.choose(d.track, d.track.request, d.positionFrames, -d.positionFrames, 0, true, d.continueAt != null).request
            return Start(request, again.liveMixer() ?: request.mixer, d.positionFrames)
        }
        return ifPlayed(again.source, now, if (failed) bad else again.lastHeard(now))?.let { Start(it.request, again.liveMixer() ?: it.mixer, 0) }
    }

    fun ifSkipped(now: Instant): Start? {
        val s = session ?: return null
        if (failed) return ifResumed(now)
        val r = (if (s.clocked) ifPlayed(s.source, now, goesOn(s))?.request else following(s, null)?.request) ?: return null
        return Start(r, mixer ?: r.mixer, 0)
    }

    /** True from a command until the producer has turned to what it asked for. */
    val isChanging: Boolean get() = swapsAsked != swapsDone

    /** What [setMixer] would make anew, and from where on. Right after a command that is the new music already, although the old one is still heard. */
    fun ifMixed(): Start? {
        sought?.let { return start(it) }
        val frame = ahead?.swapFrame ?: return null
        val line = lineAt(frame) ?: lines.lastOrNull() ?: return null
        val h = line.heardAt(frame); val request = (h?.cue ?: line.first)?.request ?: return null
        // The length of the next one may still change by some seconds, in the last piece before a change of block.
        val next = h?.takeIf { it.cue.endFrame - it.frame < frames(NEAR_END_SEC) }?.let { comesAfter(line, it.cue, frame + it.cue.endFrame - it.frame)?.request }
        return Start(request, mixer ?: request.mixer, h?.frame ?: line.begins, next?.let { Start(it, mixer ?: it.mixer, 0) })
    }

    /** What is really made after [cue], which ends at output frame [at]: close to its hour the next block begins some seconds early. */
    private fun comesAfter(line: Line, cue: Cue, at: Long): PlannedTrack? =
        line.after(cue)?.let { line.score.choose(it, it.request, 0, at - frames(line.score.crossfadeSec), line.zero, false, false).track }

    /** What was asked for last in a program, heard or not, and what comes after it. */
    private fun latest(s: Session): Pair<PlannedTrack, PlannedTrack?>? {
        val heard = hearing(); val newest = lines.lastOrNull(); val first = newest?.first; val plan = s.score.plan
        return when {
            sought != null -> heard?.let { (line, h) -> h.cue.planned to line.after(h.cue) }
            // Not made yet, so only the plan knows it.
            isChanging && !refreshing || first == null -> s.opens?.let { it to plan.trackAt(0) } ?: plan.trackAt(0)?.let { it to plan.next(it) }
            heard == null || heard.first !== newest -> first.planned to newest.after(first)
            else -> heard.second.cue.let { it.planned to newest.after(it) }
        }
    }

    /** How a program's list goes on after "next": with what the screen announces. */
    private fun goesOn(s: Session): ListStart? = latest(s)?.let { (left, then) -> goesOn(left, then) }

    /** The next block has a list of its own. */
    private fun goesOn(left: PlannedTrack, then: PlannedTrack?) =
        if (then != null && then.blockId == left.blockId) ListStart(then.itemId, ListStart.How.WITH) else ListStart(left.itemId, ListStart.How.LEFT)

    /** The same after a long pause or the end of the process. The next block and the next day begin their list anew. */
    private fun SessionSnapshot.lastHeard(now: Instant): ListStart? =
        track?.itemId?.takeIf { Schedule.of(source, zone())?.let { x -> x.segmentAt(savedAt) == x.segmentAt(now) } == true }?.let { ListStart(it, ListStart.How.LEFT) }

    private fun start(w: Sought) = Start(w.cue.request, mixer ?: w.cue.request.mixer, w.position)

    /**
     * How a program goes on from a chosen place, as after an interruption: the piece, which its block may cut short, and from its end on a new plan, so that the
     * blocks still change on time. The place counts as long as that block lasts, however long the music rests. Null after that, and shortly before: then the
     * program goes by its hours.
     */
    private fun onward(w: Sought, s: Session, now: Instant): RecoveryDecision.Resume? {
        val c = w.cue; val schedule = Schedule.of(s.source, zone())!!
        // The next day has the same blocks, but they are others.
        if (Recovery.own(c.planned, schedule, w.since) != Recovery.own(c.planned, schedule, now)) return null
        val track = c.planned.copy(request = c.request.copy(mixer = c.planned.request.mixer), playFrames = c.piece.totalFrames)
        val d = Recovery.decide(SessionSnapshot(s.source, s.anchor, track, w.position, now), now, RestartReason.SYSTEM_KILL, zone()) as? RecoveryDecision.Resume
        return d?.takeIf { it.track.playFrames - w.position >= frames(SEEK_LEFT_SEC.toDouble()) }?.also { w.end = minOf(c.piece.totalFrames, it.track.playFrames) }
    }

    // ---- control thread ----

    fun play(source: SessionSource, title: L10n?, asOf: Instant? = null) {
        mixer = null; mixerDirty = false
        gaveUp = false; tries = 0; problemTimes.clear()
        // Trying one proposal after the other is still the same evening.
        if (!(source.proposal && session?.source?.proposal == true)) { sleep = null; gains.setSleep(null) }
        val now = clock()
        val prepared = if (ahead == null && source.scheduled) parts.readiness.program(source, now) else null
        val d = prepared?.let { Recovery.decide(it, now, RestartReason.SCHEDULED_OPENING, zone()) }
        if (d is RecoveryDecision.Resume) { free(); apply(d, prepared, title) }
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
    private fun begin(source: SessionSource, title: L10n?, asOf: Instant? = null, from: ListStart? = null) {
        val now = asOf ?: clock()
        free()
        pausedByUser = false; parked = null; offerContinue = false
        wakeUp()
        val s = newSession(source, title, now, from)
        session = s
        target = if (s.clocked) null else s.score.plan.trackAt(0)
        if (s.clocked && Schedule.of(source, s.zone)!!.segmentAt(now) == null) return unload(waiting = true)
        waiting = false
        switchTo(true, if (source.proposal) QUICK_LEAD_SEC else LEAD_SEC) { frame, lead ->
            // The clock names the moment the first new frame is heard; a swap is prepared a little before that.
            val fresh = if (lead == null && frame == 0L || !s.clocked || asOf != null) s else newSession(source, title, heardTime(frame), from)
            if (fresh !== s) synchronized(this) { if (session === s) session = fresh }
            Line(parts, fresh.score, frame, frame, null, lead, mixer, closing(fresh, frame, heardTime(frame)), tag = fresh)
        }
    }

    /** A sleep timer that has run out, during a pause for example, would silence at once what begins now, and a program every day anew. */
    private fun wakeUp() { if (sleep?.expired(clock()) == true) setSleepTimer(null) }

    /** What begins now is wanted now, whatever held up the music before it. */
    private fun free() { outputLost = false; called = false; gains.onAudio(AudioEvent.USER_PLAY, steadyMs()) }

    fun resume(asOf: Instant? = null) {
        wakeUp()
        val p = parked
        free()
        // Whoever stands there may just have removed the cause.
        tries = 0
        // An error in the middle of this try must not end the others.
        if (failed) { gaveUp = false; try { return again(asOf) } catch (t: Throwable) { gaveUp = true; throw t } }
        gaveUp = false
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
        if (!pausedByUser && pausedAt == null) { update(); return }
        pausedByUser = false
        comeBack(asOf)
    }

    /** The person asked, so what held the music back no longer counts. */
    private fun asked(p: SessionSnapshot, now: Instant) =
        p.copy(status = SessionStatus.PLAYING, sleepTimer = null, autoStart = true, savedAt = if (p.source.scheduled) p.savedAt else now)

    fun pause() {
        // There is nothing to pause, but somebody wants silence.
        if (stuck) return stop()
        if (ahead == null) return
        pausedByUser = true
        rest()
    }

    /** Ends the session. It can still be continued. */
    fun stop() {
        val s = snapshot() ?: return
        parked = s.copy(status = SessionStatus.STOPPED_BY_USER)
        offerContinue = s.track != null || stuck
        unload(waiting = false)
    }

    fun next(asOf: Instant? = null) = next(null, asOf)

    private fun next(after: PlannedTrack?, asOf: Instant?) {
        val s = session ?: return
        if (failed) return resume(asOf)
        if (ahead == null) return
        gaveUp = false; wakeUp()
        if (s.clocked) {
            val from = goesOn(s)
            // Of a place that was chosen in the pause nothing was heard, and nothing of the old one must be now.
            pausedByUser = false; if (!isSeeking) pausedAt = null
            return begin(s.source, s.title, asOf, from)
        }
        turnTo(s, following(s, after) ?: return)
    }

    private fun turnTo(s: Session, following: PlannedTrack) {
        target = following
        pausedByUser = false
        free()
        switchTo(true, if (s.source.proposal) QUICK_LEAD_SEC else LEAD_SEC) { frame, lead -> Line(parts, s.score, frame, frame, Opening(following), lead, mixer, tag = s) }
    }

    private fun following(s: Session, after: PlannedTrack?): PlannedTrack? {
        val current = after ?: sought?.cue?.planned ?: target ?: heard()?.cue?.planned ?: lines.lastOrNull()?.first?.planned ?: s.score.plan.trackAt(0) ?: return null
        val following = s.score.plan.next(current) ?: s.score.plan.trackAt(0) ?: return null
        // One saved piece on endless repeat: "next" means something new.
        return if (following.request != current.request) following else following.copy(request = following.request.copy(seed = Rng.derive(current.request.seed, "next")))
    }

    /**
     * Goes on at another place of [piece], if that is still what is heard, with a short crossfade. Music that rests stays silent and comes back there.
     * See [placeFor] for how far one gets; for the next piece there is [next].
     */
    fun seek(piece: PieceRequest, positionMs: Long) {
        val s = session ?: return
        val (line, h) = hearing() ?: return
        // Something else was started a moment ago, and what is still heard is on its way out.
        if ((line.tag as Session).source !== s.source || !h.cue.request.sameMusic(piece)) return
        // Never 0: that would be a beginning, for which a program chooses another length.
        val to = ((placeFor(positionMs, ms(h.frame), ms(h.cue.piece.totalFrames)) ?: return) * SAMPLE_RATE / 1000).coerceAtLeast(1)
        // So close to itself, music that fades into itself is only an echo.
        if (abs(to - h.frame) < SAMPLE_RATE) return
        val w = Sought(line, h.cue, to, clock(), steadyMs())
        if (s.clocked && onward(w, s, w.since) == null) return
        if (sought?.waits == false) passed = sought
        sought = w
        if (isSounding) applySeek() else rest()
    }

    /** A place was chosen from which nothing is heard yet: its recordings are on their way, or the music rests. */
    val isSeeking: Boolean get() = sought?.waits == true

    /** That place cannot be had. The music goes on where it is. With [turn] it is not wanted any more, because the next piece is: the one after this. */
    fun unseek(turn: Boolean = false) {
        val w = sought?.takeIf { it.waits } ?: return
        // Whoever chose a place in what was still heard has taken back an earlier wish for the next piece.
        if (turn) target = w.cue.planned
        sought = null
    }

    /** [asOf]: the moment about which an owner has asked [ifResumed]. */
    private fun applySeek(asOf: Instant? = null) {
        val w = sought?.takeIf { it.waits } ?: return
        val s = session ?: return
        val a = ahead ?: return
        val now = if (isSounding) heardTime(a.swapFrame) else asOf ?: clock()
        val d = if (s.clocked) onward(w, s, now) else null
        if (isSounding) {
            // Its block is over, or nearly. What plays goes by the hours already.
            if (s.clocked && d == null) { sought = null; return }
            if (steadyMs() - refreshedMs < REFRESH_MS) return
            // As with a fader: the lines that are not heard yet must not become too many.
            prune()
            if (lines.size > 2) return
            // The change is one step of the producer, and what plays has to last through it. Right after another change there is little of it.
            if (!a.isComplete && a.failure == null && a.bufferedFrames < frames(4.0) && steadyMs() - w.sinceMs < PATIENCE_MS) return
            if (!mayRefresh(start(w))) {
                // Whoever waited so long that the piece is over is not brought back to it.
                if (steadyMs() - w.sinceMs > LAPSE_MS && heard()?.cue !== w.cue) sought = null
                return
            }
        }
        refreshedMs = steadyMs()
        if (s.clocked && d == null) return begin(s.source, s.title, now)
        val state = w.cue.stateAt(w.position)
        target = null
        if (d == null) switchTo(true, QUICK_LEAD_SEC, w) { frame, lead ->
            w.from = frame
            Line(parts, s.score, frame, frame, Opening(w.cue.planned, w.cue.request, w.position, state, w.line.inPlan(w.cue)), lead, mixer, tag = s)
        } else {
            val then = newSession(s.source, s.title, d.continueAt!!, goesOn(w.cue.planned, w.line.after(w.cue)), d.track)
            session = then
            switchTo(true, QUICK_LEAD_SEC, w) { frame, lead ->
                w.from = frame; val at = heardTime(frame)
                Line(parts, then.score, frame + framesBetween(at, then.anchor), frame, Opening(d.track, d.track.request, w.position, state, false), lead, mixer, closing(then, frame, at), tag = then)
            }
        }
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
        if (stuck && event == AudioEvent.TAKEN_OVER) stop()
        // Another app that has taken over keeps the sound, whether the speaker goes before that or after it.
        val taken = gains.duck.paused && !gains.duck.resumesItself && !outputLost
        gains.onAudio(event, steadyMs())
        when (event) {
            AudioEvent.OUTPUT_LOST -> outputLost = !taken
            AudioEvent.INTERRUPT -> called = true
            AudioEvent.REGAINED -> called = false
            AudioEvent.TAKEN_OVER -> { outputLost = false; called = false }
            else -> Unit
        }
        if (gains.duck.paused) rest() else if (!pausedByUser && pausedAt != null) comeBack() else update()
    }

    /** The speaker that went away is back. */
    fun onOutputReturned() {
        if (!outputLost) return
        val call = called
        free()
        // Many speakers go and come back with a call. The music waits for its end.
        if (call) return onAudio(AudioEvent.INTERRUPT)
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
        // A place of which nothing was heard yet is made when the music comes back, and nothing of the old one is heard then. What the producer makes of it meanwhile is not needed.
        hearing(); sought?.let { sought = Sought(it.line, it.cue, it.position, it.since, it.sinceMs).also { n -> n.end = it.end } }
        update()
    }

    private fun comeBack(asOf: Instant? = null) {
        if (isSeeking) return applySeek(asOf)
        val now = asOf ?: clock()
        val s = session; val snap = rested(now)
        pausedAt = null
        if (s != null && snap != null) return apply(Recovery.decide(snap, now, RestartReason.SYSTEM_KILL, zone()), snap, s.title, asOf)
        update()
        if (s?.clocked == true) checkClock()
    }

    /** What has to go on: a program that rested so long that it is planned anew. Null for any other pause. */
    private fun rested(now: Instant): SessionSnapshot? {
        val since = pausedAt ?: return null
        if (ahead == null || session?.clocked != true || Duration.between(since, now).abs() <= REBASE) return null
        return snapshot()?.copy(status = SessionStatus.PLAYING, savedAt = since, ducking = DuckState())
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
        pausedByUser = false; pausedAt = null; gaveUp = false; outputLost = false; called = false; sought = null
        when (d) {
            is RecoveryDecision.Silent -> {
                session = newSession(snap.source, title, snap.anchor)
                parked = snap
                offerContinue = d.offerResume && snap.track != null
                unload(waiting = d.reason == SilentReason.CLOSED)
            }
            is RecoveryDecision.Rejoin -> begin(snap.source, title, asOf, snap.lastHeard(asOf ?: clock()))
            is RecoveryDecision.Resume -> {
                gains.restoreDuck(DuckState(byUser = snap.ducking.byUser))
                parked = null; offerContinue = false; waiting = false; target = d.track.takeIf { d.continueAt == null }
                val s = if (d.continueAt == null) newSession(snap.source, title, snap.anchor) else newSession(snap.source, title, d.continueAt, ListStart(d.track.itemId, ListStart.How.LEFT), d.track)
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
        parked?.let { return if (failed) it.copy(sleepTimer = sleep, volume = gains.volume, autoStart = autoStart) else it.copy(autoStart = autoStart) }
        val s = session ?: return null
        // Just after a switch the old session is still heard, and after "next" the old piece, but the new one is what has to survive.
        val t = target
        val h = hearing()?.takeIf { (line, h) -> line.tag === s && (t == null || h.cue.planned == t) || sought != null }?.second
        val line = lines.lastOrNull()?.takeIf { l -> l.tag === s && (t == null || l.first?.planned.let { it == null || it == t }) }
        val cue = h?.cue ?: line?.first
        // A place can lie behind the point at which its block would have ended the piece before.
        val track = cue?.let { it.planned.copy(request = it.request.copy(mixer = it.planned.request.mixer), playFrames = if (sought != null) it.piece.totalFrames else it.endFrame) }
            ?: if (s.clocked) null else target ?: s.score.plan.trackAt(0)
        val held = pausedByUser || (gains.duck.paused && !gains.duck.resumesItself && !outputLost)
        return SessionSnapshot(
            source = s.source, anchor = s.anchor, track = track, positionFrames = h?.frame ?: line?.opens ?: 0, savedAt = clock(),
            status = if (held) SessionStatus.PAUSED_BY_USER else SessionStatus.PLAYING,
            mixer = mixer ?: track?.request?.mixer ?: MixerState(),
            levelerState = h?.cue?.stateAt(h.frame)?.let { SessionCodec.json.encodeToString(MasterState.serializer(), it) } ?: "",
            volume = gains.volume, ducking = gains.duck, sleepTimer = sleep, autoStart = autoStart,
        )
    }

    /** The same, but as old as the pause, if there is one. Or a pause of yesterday would pass for one of today. */
    private fun resting(): SessionSnapshot? = snapshot()?.let { s -> pausedAt?.let { s.copy(savedAt = it) } ?: s }

    /** What the user set, or null if the track simply plays its own mixer. */
    private fun SessionSnapshot.liveMixer(): MixerState? = mixer.takeIf { it != (track?.request?.mixer ?: MixerState()) }

    // ---- time ----

    fun tick() {
        val s = session ?: return
        val now = clock()
        if (sleep?.expired(now) == true && (ahead != null || failed)) {
            parked = resting()
            offerContinue = true
            return unload(waiting = s.clocked)
        }
        pausedAt?.let { if (!isSounding && s.clocked && isOver(s, it, now)) { parked = resting(); unload(waiting = true) } }
        if (waiting) {
            // Music that has just ended for the night, a second before the hour, does not begin once more.
            val late = Schedule.of(s.source, zone())!!.openUntil(now)?.isAfter(now.plusSeconds(CLOSING_SEC)) == false
            if (autoStart && !late && Recovery.decide(snapshot()!!, now, RestartReason.SCHEDULED_OPENING, zone()) is RecoveryDecision.Rejoin) begin(s.source, s.title)
            return
        }
        if (failed) return onTrouble(s, now)
        // Trouble that follows once there was music is new.
        if (!stuck) gaveUp = false
        problem?.let {
            // While the music rests, nobody notices, and what replaces it would start by itself.
            if (rests) return
            problem = null
            // Where memory is full, dealing with an error may end in the next one. If it were forgotten with that, nobody would look at the silence again.
            try { onFailure(it) } catch (t: Throwable) { if (problem == null) problem = it; throw t }
            return
        }
        val a = ahead ?: return
        if (isSounding && a.failure == null && a.playheadFrame > 0) musicMs = steadyMs()
        prune()
        // While something else is being made, the end of what was there is not the end.
        val over = a.isEnded && a.failure == null && !isChanging && !isSeeking
        if (isSounding && over && a.playheadFrame - heardFrame() < SAMPLE_RATE / 10) return finished(s, now)
        if (isSounding) applySeek()
        applyMixer()
        checkClock()
    }

    /** A pause holds for the opening in which it happened. Once the shop has closed, the program waits for the next one, whatever it rested for. */
    private fun isOver(s: Session, since: Instant, now: Instant) = Schedule.of(s.source, zone())!!.let { it.segmentAt(since) == null || it.openUntil(since)?.isAfter(now) == false }

    private fun finished(s: Session, now: Instant) {
        parked = if (s.clocked) SessionSnapshot(s.source, s.anchor, savedAt = now, volume = gains.volume, autoStart = autoStart, mixer = mixer ?: MixerState()) else null
        // Still open means something went wrong with the plan; join again instead of falling silent.
        if (s.clocked && Schedule.of(s.source, zone())!!.let { it.segmentAt(now) != null && it.openUntil(now)?.isAfter(now.plusSeconds(CLOSING_SEC)) != false }) return begin(s.source, s.title)
        offerContinue = false
        unload(waiting = s.clocked)
    }

    /** Keeps a program within two seconds of the wall clock, whatever made them drift: a pause, a slow phone, a corrected clock. */
    private fun checkClock() {
        val s = session ?: return
        val a = ahead ?: return
        if (!s.clocked || !isSounding || !a.isReady || a.isEnded || swapsAsked != swapsDone || sought != null || steadyMs() - refusedMs < REFUSED_MS) return
        val line = lines.lastOrNull() ?: return
        val heard = heardFrame()
        // New music that still fades in over the old one would start over.
        if (heard < line.startFrame + frames(LEAD_SEC)) return
        val now = clock()
        val off = heard - line.zero - framesBetween(s.anchor, now)
        if (s.zone == zone() && abs(off) <= frames(2.0)) return
        if (s.zone == zone() && abs(off) <= framesOf(REBASE)) {
            // On a slow device every start comes some seconds late. Here the next piece is about to be made or was just made, and to do that twice takes longer than
            // the music in stock lasts. In the next piece there is time for it.
            if (abs(off) < frames(10.0) && heard()?.let { it.cue.endFrame - it.frame < frames(45.0) && line.after(it.cue) != null } == true) return
            // Same music, new timing: only the lengths of the coming tracks change.
            if (isAllowed()) refresh(shift = off)
        } else {
            val snap = snapshot()!!.copy(savedAt = now)
            apply(Recovery.decide(snap, now, RestartReason.SYSTEM_KILL, zone()), snap, s.title)
        }
    }

    /** To write down that memory is full needs memory too, and nothing here may depend on it. */
    private fun report(t: Throwable) { try { onProblem(t) } catch (_: Throwable) { } }

    private fun onFailure(t: Throwable) {
        report(t)
        val s = session ?: return
        val ms = steadyMs()
        val broken = ahead.let { it == null || it.failure != null }
        // A change failed, and with it the track that it was to bring.
        val unmade = isChanging
        while ((problemTimes.firstOrNull() ?: ms) < ms - 600_000) problemTimes.removeFirst()
        // One bad piece says little about an entry that holds an hour of them. The second failure counts for all of it.
        val how = if (problemTimes.isEmpty()) ListStart.How.LEFT else ListStart.How.FAILED
        if (s.clocked) bad = (lines.lastOrNull()?.tried?.takeIf { broken && !unmade } ?: latest(s)?.first)?.let { ListStart(it.itemId, how) }
        // What goes on is the music that was heard, also on the screen.
        sought = null; passed = null; swapsDone = swapsAsked
        // Only a change to the running music failed; it simply goes on as it was, with the mixer that it has.
        if (!broken && refreshing) {
            refusedMs = ms
            lines.lastOrNull()?.let { session = it.tag as Session; if (!mixerDirty) mixer = it.mixer }
            return
        }
        // The newest track is the one that fails; what is buffered covers the change to the one after it.
        val following = if (s.clocked) null else following(s, if (broken && !unmade) lines.lastOrNull()?.tried else null)
        problemTimes.addLast(ms)
        when {
            problemTimes.size > MAX_PROBLEMS -> giveUp(following)
            following != null -> turnTo(s, following)
            else -> begin(s.source, s.title, from = bad)
        }
    }

    /**
     * Not one piece after the other could be made. All that is loaded goes, which alone may help where memory is short, and after a moment it is tried again,
     * less and less often: a shop is not to stay silent because of a trouble that is over.
     */
    private fun giveUp(following: PlannedTrack?) {
        val ms = steadyMs()
        if (ms - triedMs > HEALTHY_MS) tries = 0
        // A minute after a try there was music.
        if (tries == 0 || musicMs - triedMs > 60_000) troubleMs = ms
        dueMs = ms + AGAIN_SEC[minOf(tries++, AGAIN_SEC.size - 1)] * 1000L
        problemTimes.clear()
        parked = snapshot()?.copy(track = following, positionFrames = 0, levelerState = "", mixer = mixer ?: following?.request?.mixer ?: MixerState())
        unload(waiting = false)
        gaveUp = true
    }

    private fun onTrouble(s: Session, now: Instant) {
        when {
            s.clocked && Schedule.of(s.source, zone())!!.segmentAt(now) == null -> finished(s, now)
            // Nobody wants music at 3 am because a phone has memory again.
            !s.clocked && steadyMs() - troubleMs > Recovery.UNSCHEDULED_LIMIT.toMillis() -> stop()
            steadyMs() >= dueMs && !gains.duck.paused && !held -> {
                val at = againAt?.takeIf { Duration.between(it, now).abs() < REBASE } ?: now.also { againAt = it }
                // Where the question itself fails, the try shows it and counts.
                if (runCatching { ifResumed(at)?.let(mayRefresh) }.getOrNull() != false) again(at)
            }
        }
    }

    /** The program where it is now; else the piece after the one that failed last. Mixer and sleep timer stay. */
    private fun again(asOf: Instant?) {
        val s = session ?: return
        // An error in the middle of the last try has left only the target.
        val following = parked?.track ?: target
        triedMs = steadyMs()
        parked = null; againAt = null
        if (s.clocked || following == null) begin(s.source, s.title, asOf, bad) else turnTo(s, following)
    }

    // ---- plumbing ----

    /**
     * Builds a line on the producer thread and moves to it: with a full crossfade out of the running music, or at the same spot when not [withLead]. [place] is
     * the one in the running music that it begins at.
     */
    private fun switchTo(withLead: Boolean, leadSec: Double = LEAD_SEC, place: Sought? = null, make: (frame: Long, lead: ShortArray?) -> Line) =
        // An error on the way leaves things half done. The next look puts them right.
        try { move(withLead, leadSec, place, make) } catch (t: Throwable) { problem = t; throw t }

    private fun move(withLead: Boolean, leadSec: Double, place: Sought?, make: (frame: Long, lead: ShortArray?) -> Line) {
        val a = ahead
        mixerDirty = false
        refreshing = place != null
        if (withLead) { passed = if (place != null) null else sought?.takeIf { !it.waits } ?: passed; sought = place }
        if (a == null || a.isEnded || !a.isReady || pausedAt != null && withLead) {
            pausedAt = null
            refilling = false
            a?.close()
            // A change that the old buffer is just finishing belongs to nobody any more.
            synchronized(this) { ahead = null; lines = emptyList(); swapsDone = swapsAsked }
            generation++; passed = null
            val began = steadyMs()
            val mine = generation
            problem = null
            try {
                val line = make(0, null)
                lines = listOf(line)
                ahead = RenderAhead(line, 0, bufferSec, readyMs = if (calmStart) CALM_MS else QUICK_MS, threaded = threaded, onPace = onRenderPace, onError = { if (generation == mine) problem = it }, cushionMs = cushionMs,
                    enough = if (patient) { made -> ms(made) >= minOf(steadyMs() - began, PATIENCE_MS) } else null)
            } catch (t: Throwable) {
                // These two are the largest things of all, and the first that find no room where memory is short.
                report(t)
                bad = session?.from
                return giveUp(target ?: place?.cue?.planned?.takeIf { session?.clocked == false })
            }
            update()
            return
        }
        pausedAt = null
        // What went wrong before this was asked for says nothing about it.
        problem?.let { problem = null; report(it) }
        val ticket = ++swapsAsked
        var line: Line? = null
        a.replaceFrom(onDone = {
            synchronized(this) { if (ahead === a) { line?.let { lines = lines + it }; swapsDone = ticket } }
        }) { frame ->
            make(frame, if (withLead) lead(a, frame, leadSec) else null).also { line = it }
        }
        update()
    }

    /** Same music from the same spot, rendered anew. */
    private fun refresh(shift: Long = 0) {
        val s = session ?: return
        val since = pausedAt
        refreshedMs = steadyMs()
        switchTo(false) { frame, _ ->
            val line = lineAt(frame) ?: lines.last()
            val h = line.heardAt(frame)
            // Without a position the line is still fading in; its first track then starts over, as the same piece: from frame 0 on the clock would give it another length.
            val cue = h?.cue ?: line.first
            val position = h?.frame ?: line.begins
            val inPlan = cue == null || line.inPlan(cue)
            // A piece that the plan does not know, but that ends with its block, still has to do that.
            val planned = cue?.planned?.let { if (inPlan || it.playFrames >= it.request.durationSec.toLong() * SAMPLE_RATE) it else it.copy(playFrames = it.playFrames + shift) }
            val opening = planned?.let { Opening(it, cue.request, position, if (h != null) cue.stateAt(position) else line.state, inPlan) }
            Line(parts, line.score, line.zero + shift, frame, opening, null, mixer, closing(s, frame, heardTime(frame)), tag = line.tag)
        }
        refreshing = true
        // Music that rests goes on resting.
        pausedAt = since
    }

    private fun applyMixer() {
        // Another place that waits is made with the new mixer anyway.
        if (!mixerDirty || swapsAsked != swapsDone || sought?.waits == true) return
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

    private fun newSession(source: SessionSource, title: L10n?, anchor: Instant, from: ListStart? = null, opens: PlannedTrack? = null): Session {
        val z = zone()
        val fade = (source as? SessionSource.OfPlaylist)?.let { safeFade(it.playlist.crossfadeSec) } ?: safeFade(crossfadeSec)
        val fixed = source.items().filterIsInstance<PlayItem.Fixed>().map { it.id }.toSet()
        return Session(source, title, anchor, z, Score(planner.plan(source, anchor, z, 0, from), source.scheduled, fade.toDouble(), fixed), from, opens)
    }

    private fun unload(waiting: Boolean) {
        ahead?.close()
        synchronized(this) { ahead = null; lines = emptyList(); swapsDone = swapsAsked }
        generation++
        nextKey = null; nextTrack = null
        this.waiting = waiting
        gaveUp = false; problem = null
        pausedAt = null; pausedByUser = false; target = null; mixerDirty = false; sought = null; passed = null
        update()
    }

    private fun update() {
        val a = ahead
        val on = a != null && !rests
        isSounding = on
        if (a != null) if (on) a.resume() else a.pause()
    }

    private fun prune() {
        // Lets go of a chosen place that is heard by now.
        hearing()
        val h = heardFrame()
        val keep = lines.indexOfLast { it.startFrame <= h && it.heardAt(h) != null }
        // One whose successor begins before it was heard itself will never be. While the music rests, every change of a fader leaves one, and each holds a whole piece.
        if (keep > 0 || lines.size > 2) synchronized(this) {
            val l = lines.drop(maxOf(0, keep))
            lines = l.filterIndexed { i, x -> i == 0 && keep >= 0 || i == l.lastIndex || x.heardAt(l[i + 1].startFrame - 1) != null }
        }
        val t = target
        if (t != null && heard()?.cue?.planned == t) target = null
    }

    /** When an output frame will be, or was, heard. */
    private fun heardTime(frame: Long): Instant = clock().plusNanos((frame - heardFrame()) * 1_000_000_000 / SAMPLE_RATE)
    private fun heardFrame(): Long = ((ahead?.playheadFrame ?: 0) - latencyFrames()).coerceAtLeast(0)
    private fun lineAt(frame: Long) = lines.lastOrNull { it.startFrame <= frame }
    private fun heardAt(frame: Long): Heard? = lines.lastOrNull { it.startFrame <= frame && it.heardAt(frame) != null }?.heardAt(frame)
    private fun heard(): Heard? = heardAt(heardFrame())
    /** What counts as heard, and its line: a place chosen by hand from the first moment on, although the old one still sounds. */
    private fun hearing(): Pair<Line, Heard>? {
        val at = heardFrame()
        val line = lines.lastOrNull { it.startFrame <= at && it.heardAt(at) != null }
        sought?.let { w -> if (line == null || line.startFrame < w.from) return w.line to Heard(w.cue, w.position + maxOf(0, at - w.from)); sought = null }
        return line?.heardAt(at)?.let { line to it }
    }

    /** What the screen shows: the same, but no way back to the old place when one that was chosen and never heard is left again. */
    private fun shown(): Pair<Line, Heard>? {
        val x = hearing(); val w = passed ?: return x
        if (sought != null) return x
        if (x != null && x.first.startFrame < w.from) return w.line to Heard(w.cue, w.position + maxOf(0, heardFrame() - w.from))
        passed = null
        return x
    }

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
            // A try can take long on a slow phone, and come to nothing. Until there is music, nothing has changed for whoever waits.
            stuck -> EngineStatus.ERROR
            a == null -> if (waiting) EngineStatus.WAITING else EngineStatus.IDLE
            cause != null -> EngineStatus.PAUSED
            !a.isReady || refilling || a.isEnded && (isChanging || isSeeking || a.failure != null) -> EngineStatus.PREPARING
            else -> EngineStatus.PLAYING
        }
        val base = EngineState(
            status, cause, s?.source, s?.title, sleepEndsAt = sleep?.endsAt?.takeIf { a != null || failed }, volume = gains.volume,
            mixer = mixer ?: MixerState(), offerContinue = offerContinue, underruns = a?.underruns ?: 0,
            nextOpening = s?.takeIf { it.clocked }?.let { Schedule.of(it.source, zone())!!.nextOpening(clock()) },
        )
        if (s == null || status == EngineStatus.ERROR) return base
        if (a == null) {
            val opening = base.nextOpening ?: return base
            return base.copy(next = upcoming(opening) { planner.plan(s.source, opening, zone()).trackAt(0)?.let { describe(s, it, opening) } })
        }
        val (line, h) = shown() ?: return base
        val cue = h.cue
        val now = clock()
        val owner = line.tag as Session // during a change of session still the one before
        val total = cue.piece.totalFrames
        // Of a chosen place that is not heard yet, only the place itself is known.
        val w = sought
        val rendered = heardAt(a.playheadFrame + a.bufferedFrames - 1)
        val made = if (w != null) h.frame else if (rendered == null || rendered.cue !== cue) total else rendered.frame
        val live = cue.request.mixer
        return base.copy(
            now = PlayingTrack(
                cue.request, titleOf(owner, cue.planned, cue.piece.title), blockName(owner, cue.planned),
                ms(total), ms(h.frame.coerceAtMost(total)),
                cue.piece.parts.map { it.role to (live.of(it.role).instrumentId ?: it.instrumentId) }.distinctBy { it.first }.sortedBy { it.first },
                (made.toFloat() / total).coerceIn(0f, 1f),
            ),
            mixer = mixer ?: live,
            next = upcoming(cue) {
                comesAfter(line, cue, heardFrame() + cue.endFrame - h.frame)?.let { describe(owner, it, null) }
            }?.copy(startsAt = now.plusMillis(ms((w?.end ?: cue.endFrame) - h.frame)).let { due ->
                // However long the music rests, the next block comes on time.
                if (cause != null && s.clocked) listOfNotNull(due, Schedule.of(s.source, zone())!!.segmentAt(now)?.end).min() else due
            }),
            endsAt = if (owner === s || w != null) endsAt(s, cue, h.frame, now) else null,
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
        /** Somebody is comparing proposals, or looks for a place in a piece, and wants to hear the new one, not the old one leaving. */
        const val QUICK_LEAD_SEC = 1.2
        const val NEVER = Long.MAX_VALUE
        const val MIN_CLOSING_FADE_SEC = 3
        /** So shortly before closing time nothing new begins. */
        const val CLOSING_SEC = 20L
        const val MAX_PROBLEMS = 4
        /** How long the first tries wait, and all after them. */
        val AGAIN_SEC = intArrayOf(5, 15, 60, 180, 600)
        /** Music that played as long as this is well again. */
        const val HEALTHY_MS = 600_000L
        const val REFRESH_MS = 350L
        const val LAPSE_MS = 120_000L
        /** How long the clock may be off after a change to meet it failed. */
        const val REFUSED_MS = 60_000L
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
