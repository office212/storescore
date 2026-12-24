package com.storescore.app.playback

import com.storescore.app.core.LibraryData
import com.storescore.app.system.Log
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.play.EngineParts
import com.storescore.engine.play.Readiness
import com.storescore.engine.session.SessionSource
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Makes the likely next clicks ready while nothing plays, on a thread that yields to everything else; the same as on Android, with the memory of a computer. */
class Preparation(private val parts: EngineParts, private val library: () -> LibraryData, private val busy: () -> Boolean, private val urgent: () -> Boolean) {
    private val queue = ScheduledThreadPoolExecutor(1) { r -> Thread(r, "prepare").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 2 } }.apply { removeOnCancelPolicy = true }
    private var round: ScheduledFuture<*>? = null
    @Volatile private var wanted = false
    @Volatile private var latest: List<PieceRequest> = emptyList()

    /** [last] makes the interrupted session ready, if there is one to continue. */
    fun begin(last: ((Instant) -> Unit)?) { wanted = true; again(0) { if (last != null) guarded { last(Instant.now()) }; round() } }

    /** Makes [source] ready, as soon as what is being made now is finished. */
    fun hint(source: SessionSource) {
        wanted = true
        queue.execute { if (wanted && !busy()) guarded { parts.readiness.hint(source, Instant.now(), ZoneId.systemDefault()) } }
    }

    /** Keeps the starts of these proposals ready, also while music plays. Newer calls replace older ones, and the running music goes first. */
    fun propose(requests: List<PieceRequest>) {
        val now = requests.take(Readiness.MOST_PROPOSALS)
        if (now == latest && now.isNotEmpty() && parts.readiness.proposed().containsAll(now)) return
        latest = now
        queue.execute {
            if (latest !== now) return@execute
            if (now.isEmpty()) parts.readiness.clearProposals()
            else guarded { parts.readiness.propose(now) { while (urgent() && latest === now) Thread.sleep(50); latest === now } }
        }
    }

    /** Music plays: it covers the start of whatever comes next. */
    fun end() { if (wanted) { wanted = false; again(0) { parts.readiness.clear() } } }

    private fun round() {
        val sources = likely(library(), Instant.now(), ZoneId.systemDefault()).take(MOST)
        for (s in sources) {
            if (!wanted || busy()) return
            guarded { parts.readiness.prepare(s, Instant.now(), ZoneId.systemDefault(), if (library().settings.businessType == null) 1.5 else 3.0) }
        }
        // Programs are only ready for the next few minutes.
        if (sources.any { it.scheduled }) again(Readiness.FRESH.toMillis(), ::round)
    }

    @Synchronized private fun again(delay: Long, work: () -> Unit) { round?.cancel(false); round = queue.schedule(work, delay, TimeUnit.MILLISECONDS) }

    private fun guarded(work: () -> Unit) { try { work() } catch (e: Throwable) { Log.error("nothing prepared", e) } }

    private companion object { const val MOST = 8 }
}
