package com.storescore.app.reliability

import com.storescore.app.reliability.CrashGuard.Verdict.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashGuardTest {
    @get:Rule val tmp = TemporaryFolder()
    private var now = 1_800_000_000_000L
    // A new object each time, as after a real crash.
    private val guard get() = CrashGuard(tmp.root) { now }

    @Test fun `three quick crashes are tolerated, the fourth leads to safe mode, the fifth ends it`() {
        val seen = List(5) { guard.crashed(); now += 20_000; guard.verdict() }
        assertEquals(listOf(RESTART, RESTART, RESTART, SAFE_MODE, GIVE_UP), seen)
        now += CrashGuard.WINDOW
        assertEquals("after a quiet while all is forgiven", RESTART, guard.verdict())
    }

    @Test fun `recoveries of the last seven days are counted`() {
        guard.recovered(); now += 6 * 24 * 3600_000L; guard.recovered()
        assertEquals(2, guard.recoveriesThisWeek())
        now += 2 * 24 * 3600_000L
        assertEquals(1, guard.recoveriesThisWeek())
    }
}
