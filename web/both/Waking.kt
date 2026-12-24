package com.storescore.web

import com.storescore.app.core.LibraryData
import com.storescore.app.data.StoredSession
import com.storescore.app.reliability.Restart
import com.storescore.engine.play.SessionEngine
import com.storescore.engine.session.RestartReason
import com.storescore.engine.session.SessionStatus
import java.time.Instant
import java.time.ZoneId

/**
 * What a page that opens begins with: the session of the last visit, or nothing. The player does this, and the page does it once more for itself, because
 * its first picture, and a finger that is quick, come before the first word of the player.
 */
fun SessionEngine.wake(stored: StoredSession?, library: LibraryData, safe: Boolean) {
    // A page may not make a sound before somebody touches it, so what was cut off waits to be continued.
    val cut = stored?.let { if (it.snapshot.status == SessionStatus.PLAYING) it.copy(snapshot = it.snapshot.copy(status = SessionStatus.PAUSED_BY_USER)) else it }
    when (val r = Restart.decide(cut, library, RestartReason.USER_OPENED_APP, Instant.now(), ZoneId.systemDefault(), safe)) {
        is Restart.Restore -> restore(r.session.snapshot, r.reason, r.session.title)
        else -> Unit
    }
}
