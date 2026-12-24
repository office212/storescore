package com.storescore.app.reliability

import com.storescore.app.core.LibraryData
import com.storescore.app.data.StoredSession
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.Rng
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.PauseCause
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.PlayState
import com.storescore.engine.session.Recovery
import com.storescore.engine.session.Resolver
import com.storescore.engine.session.RestartReason
import com.storescore.engine.session.SessionSource
import com.storescore.engine.session.SessionStatus
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Which session a new process should look at. Whether and where that session goes on is then settled by the engine's Recovery. */
sealed interface Restart {
    /** [insist]: play even if the interruption was long, because the owner chose "carry on when the phone is switched on". */
    data class Restore(val session: StoredSession, val reason: RestartReason, val insist: Boolean = false) : Restart
    data class Play(val source: SessionSource, val title: L10n) : Restart
    data object Nothing : Restart

    companion object {
        fun decide(stored: StoredSession?, library: LibraryData, reason: RestartReason, now: Instant, zone: ZoneId, safe: Boolean): Restart {
            val week = library.week?.takeIf { library.settings.autoStartProgram }?.let { SessionSource.Week(it) }
            val weekOpen = week != null && Resolver.resolve(week, now, now, zone).state == PlayState.PLAYING
            val starting = reason == RestartReason.BOOT || reason == RestartReason.APP_UPDATED || reason == RestartReason.SCHEDULED_OPENING
            fun startWeek() = Play(week!!, title(week))

            val s = stored?.let { if (safe) simplified(it) else it }?.let { latest(it, library) }
            if (s == null) return if (starting && weekOpen) startWeek() else Nothing
            if (s.snapshot.source.scheduled) return Restore(s.copy(snapshot = s.snapshot.copy(autoStart = library.settings.autoStartProgram)), reason)

            val wasPlaying = s.snapshot.status == SessionStatus.PLAYING
            return when (reason) {
                RestartReason.SCHEDULED_OPENING -> if (weekOpen) startWeek() else Nothing
                RestartReason.BOOT, RestartReason.APP_UPDATED -> when {
                    wasPlaying && (library.settings.startOnBoot || reason == RestartReason.APP_UPDATED) -> Restore(s, reason, insist = library.settings.startOnBoot && !slept(s, now))
                    weekOpen -> startWeek()
                    // Stays silent but shows "continue": a stopped session never starts by itself.
                    else -> Restore(s.copy(snapshot = s.snapshot.copy(status = if (wasPlaying) SessionStatus.PAUSED_BY_USER else s.snapshot.status)), reason)
                }
                else -> if (safe && wasPlaying && s.snapshot.track == null) Play(s.snapshot.source, s.title ?: title(s.snapshot.source)) else Restore(s, reason)
            }
        }

        /** Whether an alarm or a start may begin music now. What somebody chose or paused is left alone. [stored]: what was saved last. */
        fun isFree(at: EngineState, stored: StoredSession?, reason: RestartReason, now: Instant): Boolean = when (at.status) {
            EngineStatus.IDLE, EngineStatus.WAITING -> true
            // Music that could not be made is tried again by itself. Only the opening brings other music, and that may well work.
            EngineStatus.ERROR -> reason == RestartReason.SCHEDULED_OPENING
            // A program's pause ends when the shop closes. Other music has no hours, so the opening looks how old its pause is.
            EngineStatus.PAUSED -> reason == RestartReason.SCHEDULED_OPENING && at.source?.scheduled == false && (at.pause == PauseCause.USER || at.pause == PauseCause.TAKEN_OVER) &&
                (stored == null || Duration.between(stored.snapshot.savedAt, now) > Recovery.UNSCHEDULED_LIMIT)
            else -> false
        }

        /** Whether [source] was changed or taken away since it was started. */
        fun isOld(source: SessionSource?, library: LibraryData) = when (source) {
            is SessionSource.Week -> source.program != library.week
            is SessionSource.Day -> library.programs.firstOrNull { it.id == source.program.id }.let { it != null && it != source.program }
            else -> false
        }

        /** The program or week that opens next, and when. Null if nothing is armed. */
        fun nextOpening(stored: StoredSession?, library: LibraryData, now: Instant, zone: ZoneId): Instant? {
            if (!library.settings.autoStartProgram) return null
            val source = stored?.let { latest(it, library) }?.snapshot?.source?.takeIf { it.scheduled } ?: library.week?.let { SessionSource.Week(it) } ?: return null
            return Resolver.resolve(source, now, now, zone).nextOpening
        }

        private fun slept(s: StoredSession, now: Instant) = s.snapshot.sleepTimer?.expired(now) == true

        /** A program edited since the session began plays in its new form. */
        private fun latest(s: StoredSession, library: LibraryData): StoredSession? {
            val source = when (val old = s.snapshot.source) {
                is SessionSource.Week -> SessionSource.Week(library.week ?: return null)
                is SessionSource.Day -> library.programs.firstOrNull { it.id == old.program.id }?.let { SessionSource.Day(it) } ?: old
                else -> return s
            }
            return if (source == s.snapshot.source) s else s.copy(snapshot = s.snapshot.copy(source = source, track = null, positionFrames = 0, levelerState = ""))
        }

        /** After repeated crashes: no user mixer and different music, since either may be the cause. */
        private fun simplified(s: StoredSession): StoredSession {
            val source = when (val old = s.snapshot.source) {
                is SessionSource.Endless -> SessionSource.Endless(when (val i = old.item) {
                    is PlayItem.Generated -> i.reseeded(Rng.derive(i.seed, "safe")).remixed(MixerState())
                    is PlayItem.Fixed -> PlayItem.Style(i.id, i.request.styleId, Rng.derive(i.seed, "safe"))
                })
                else -> old
            }
            return s.copy(snapshot = s.snapshot.copy(source = source, track = null, positionFrames = 0, mixer = MixerState(), levelerState = ""))
        }

        /** The same words as on the program screen. */
        val WEEK = L10n("Day program", "תוכנית יומית")

        private fun title(s: SessionSource): L10n = when (s) {
            is SessionSource.Week -> WEEK
            is SessionSource.Day -> plain(s.program.name)
            is SessionSource.OfPlaylist -> plain(s.playlist.name)
            is SessionSource.Endless -> plain(s.item.title.orEmpty())
        }

        private fun plain(name: String) = L10n(name, name)
    }
}
