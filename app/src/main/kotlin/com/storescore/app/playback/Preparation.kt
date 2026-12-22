package com.storescore.app.playback

import android.app.ActivityManager
import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.storescore.app.core.LibraryData
import com.storescore.engine.catalog.BusinessType
import com.storescore.engine.catalog.Presets
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Rng
import com.storescore.engine.play.EngineParts
import com.storescore.engine.play.Readiness
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.Resolver
import com.storescore.engine.session.PlayState
import com.storescore.engine.session.SessionSource
import java.time.Instant
import java.time.ZoneId

/**
 * Makes the likely next taps ready while nothing plays, on a thread that yields to everything else. A slow phone needs seconds to compose, render and
 * compile the first music of a process; the owner should not have to wait for that.
 */
class Preparation(
    context: Context, private val parts: EngineParts, private val library: () -> LibraryData, private val busy: () -> Boolean,
    /** The running music needs the processor for itself. */
    private val urgent: () -> Boolean = { false },
) {
    private val handler by lazy { Handler(HandlerThread("prepare", Process.THREAD_PRIORITY_BACKGROUND + Process.THREAD_PRIORITY_MORE_FAVORABLE).apply { start() }.looper) }
    /** An opening takes about six megabytes, and a weak phone gives an app hardly more than a hundred. */
    private val most = context.getSystemService(ActivityManager::class.java).let { if (it.isLowRamDevice) 2 else ((it.memoryClass - 80) / 24).coerceIn(2, 8) }
    @Volatile private var wanted = false

    /** [last] makes the interrupted session ready, if there is one to continue. */
    fun begin(last: ((Instant) -> Unit)?) {
        wanted = true
        handler.removeCallbacksAndMessages(ROUND)
        post { if (last != null) guarded { last(Instant.now()) }; round() }
    }

    /** Makes [source] ready before everything else that waits. */
    fun hint(source: SessionSource) {
        wanted = true
        handler.postAtFrontOfQueue {
            if (wanted && !busy()) guarded { parts.readiness.hint(source, Instant.now(), ZoneId.systemDefault()) }
        }
    }

    @Volatile private var latest: List<PieceRequest> = emptyList()

    /**
     * Keeps the starts of these proposals ready, also while music plays: whoever browses wants to hear the next one now. Newer calls replace older ones,
     * the running music goes first, and the memory is that of three openings, or one on a small phone.
     */
    fun propose(requests: List<PieceRequest>) {
        val now = requests.take(if (most > 2) Readiness.MOST_PROPOSALS else 1)
        if (now == latest && now.isNotEmpty() && parts.readiness.proposed().containsAll(now)) return
        latest = now
        handler.removeCallbacksAndMessages(PROPOSALS)
        handler.postAtTime({
            if (now.isEmpty()) parts.readiness.clearProposals()
            else guarded { parts.readiness.propose(now) { while (urgent() && latest === now) SystemClock.sleep(50); latest === now } }
        }, PROPOSALS, SystemClock.uptimeMillis())
    }

    /** Music plays: it covers the start of whatever comes next, and the memory is better used elsewhere. */
    fun end() {
        if (!wanted) return
        wanted = false
        handler.removeCallbacksAndMessages(ROUND)
        post { parts.readiness.clear() }
    }

    private fun round() {
        val sources = likely(library(), Instant.now(), ZoneId.systemDefault()).take(most)
        // While choosing a business nobody knows which one it will be: many short openings instead of a few long ones.
        val seconds = if (library().settings.businessType == null) 1.5 else 3.0
        for (s in sources) {
            if (!wanted || busy()) return
            val t = SystemClock.elapsedRealtime()
            guarded { parts.readiness.prepare(s, Instant.now(), ZoneId.systemDefault(), seconds) }
            Log.i("StoreScore", "opening ready after ${SystemClock.elapsedRealtime() - t} ms")
        }
        // Programs are only ready for the next few minutes.
        if (sources.any { it.scheduled }) post(Readiness.FRESH.toMillis(), ::round)
    }

    private fun post(delay: Long = 0, work: () -> Unit) { handler.postAtTime(work, ROUND, SystemClock.uptimeMillis() + delay) }

    private fun guarded(work: () -> Unit) { try { work() } catch (e: Exception) { Log.w("StoreScore", "nothing prepared", e) } }

    companion object {
        private val ROUND = Any()
        private val PROPOSALS = Any()

        fun likely(d: LibraryData, now: Instant, zone: ZoneId): List<SessionSource> {
            fun preset(id: String) = SessionSource.Endless(PlayItem.Preset("ready", id, Rng.derive(now.toEpochMilli(), id)))
            val type = BusinessType.entries.firstOrNull { it.name == d.settings.businessType } ?: return BusinessType.entries.map { Presets.firstFor(it).id }.distinct().map(::preset)
            val week = d.week?.let { SessionSource.Week(it) }?.takeIf { Resolver.resolve(it, now, now, zone).state == PlayState.PLAYING }
            return listOfNotNull(week) + (listOf(Presets.firstFor(type).id) + d.favoritePresets.filter { Presets.find(it) != null }.take(2) + Presets.forBusiness(type).map { it.id }).distinct().map(::preset)
        }
    }
}
