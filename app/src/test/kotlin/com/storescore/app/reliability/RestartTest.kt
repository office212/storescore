package com.storescore.app.reliability

import com.storescore.app.core.LibraryData
import com.storescore.app.core.Settings
import com.storescore.app.testing.ENDLESS
import com.storescore.app.testing.day
import com.storescore.app.testing.stored
import com.storescore.app.testing.week
import com.storescore.engine.model.PartMix
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.Role
import com.storescore.engine.session.RestartReason
import com.storescore.engine.session.SessionSource
import com.storescore.engine.session.SessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Which session comes back, for every way a phone can lose one. Whether it then sounds is tested in the engine's RecoveryTest and SessionEngineTest. */
class RestartTest {
    private val zone = ZoneId.of("Asia/Jerusalem")
    private fun at(t: String): Instant = LocalDateTime.parse("2026-12-22T$t").atZone(zone).toInstant()
    private val plain = LibraryData()
    private val armed = LibraryData(week = week())
    private fun decide(s: com.storescore.app.data.StoredSession?, l: LibraryData, r: RestartReason, t: String, safe: Boolean = false) = Restart.decide(s, l, r, at(t), zone, safe)

    @Test fun `nothing saved and nothing armed stays silent`() {
        for (r in RestartReason.entries) assertEquals(Restart.Nothing, decide(null, plain, r, "10:00:00"))
    }

    @Test fun `an armed week starts at boot and at opening, only while the shop is open`() {
        for (r in listOf(RestartReason.BOOT, RestartReason.SCHEDULED_OPENING, RestartReason.APP_UPDATED)) {
            assertEquals(SessionSource.Week(armed.week!!), (decide(null, armed, r, "10:00:00") as Restart.Play).source)
            assertEquals(Restart.Nothing, decide(null, armed, r, "21:00:00"))
        }
        val off = armed.copy(settings = Settings(autoStartProgram = false))
        assertEquals(Restart.Nothing, decide(null, off, RestartReason.BOOT, "10:00:00"))
        assertNull(Restart.nextOpening(null, off, at("06:00:00"), zone))
    }

    @Test fun `a crash or a kill brings back what was playing`() {
        val s = stored(ENDLESS, at("10:00:00"))
        for (r in listOf(RestartReason.CRASH, RestartReason.SYSTEM_KILL)) assertEquals(Restart.Restore(s, r), decide(s, plain, r, "10:00:03"))
    }

    @Test fun `after a boot, music without a program waits for a person unless the owner chose otherwise`() {
        val s = stored(ENDLESS, at("10:00:00"))
        val quiet = decide(s, plain, RestartReason.BOOT, "10:02:00") as Restart.Restore
        assertEquals(SessionStatus.PAUSED_BY_USER, quiet.session.snapshot.status); assertFalse(quiet.insist)
        val always = plain.copy(settings = Settings(startOnBoot = true))
        val loud = decide(s, always, RestartReason.BOOT, "18:00:00") as Restart.Restore
        assertTrue(loud.insist); assertEquals(SessionStatus.PLAYING, loud.session.snapshot.status)
        val stopped = decide(stored(ENDLESS, at("10:00:00"), SessionStatus.STOPPED_BY_USER), always, RestartReason.BOOT, "10:02:00") as Restart.Restore
        assertFalse("what somebody stopped stays stopped", stopped.insist)
    }

    @Test fun `opening time starts the program even if other music played yesterday`() {
        val r = decide(stored(ENDLESS, at("07:00:00"), SessionStatus.STOPPED_BY_USER), armed, RestartReason.SCHEDULED_OPENING, "08:00:01")
        assertTrue((r as Restart.Play).source is SessionSource.Week)
    }

    @Test fun `an edited or deleted program is used as it is now`() {
        val old = stored(SessionSource.Week(week()), at("10:00:00"))
        val edited = armed.copy(week = week(day(noon = "11:00")))
        val r = decide(old, edited, RestartReason.SYSTEM_KILL, "10:00:05") as Restart.Restore
        assertEquals(edited.week, (r.session.snapshot.source as SessionSource.Week).program)
        assertNull(r.session.snapshot.track)
        assertEquals(Restart.Nothing, decide(old, plain, RestartReason.SYSTEM_KILL, "10:00:05"))
    }

    @Test fun `safe mode leaves out the track and the mixer that may have caused the crashes`() {
        val loud = MixerState().with(Role.LEAD, PartMix(volume = 1.4f))
        val r = decide(stored(ENDLESS, at("10:00:00"), mixer = loud), plain, RestartReason.CRASH, "10:00:03", safe = true) as Restart.Play
        val item = (r.source as SessionSource.Endless).item
        assertTrue(item.seed != ENDLESS.item.seed); assertEquals(MixerState(), item.mixer)
        val w = decide(stored(SessionSource.Week(week()), at("10:00:00"), mixer = loud), armed, RestartReason.CRASH, "10:00:03", safe = true) as Restart.Restore
        assertEquals(MixerState(), w.session.snapshot.mixer); assertNull(w.session.snapshot.track)
    }

    @Test fun `the next opening is tomorrow morning after closing`() {
        assertEquals(at("08:00:00").plusSeconds(86_400), Restart.nextOpening(null, armed, at("20:00:00"), zone))
        assertEquals(at("08:00:00"), Restart.nextOpening(stored(ENDLESS, at("01:00:00")), armed, at("06:00:00"), zone))
    }
}
