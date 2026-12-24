package com.storescore.app.reliability

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.core.Settings
import com.storescore.app.di.StoreScoreApp
import com.storescore.app.playback.PlaybackService
import com.storescore.app.testing.week
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(AndroidJUnit4::class)
class AlarmsTest {
    private val app = ApplicationProvider.getApplicationContext<StoreScoreApp>()
    private val alarms = app.getSystemService(AlarmManager::class.java)
    private val manager = shadowOf(alarms)
    /** The hub sets it only when the program changes. While other music plays nothing does, and after that no opening ever came. */
    @Test fun `the alarm of one opening sets that of the next`() {
        app.library.update { it.copy(week = week()) }; app.reliability.scheduleOpening()
        alarms.cancel(alarm(Alarms.Kind.OPENING)!!.operation!!); assertNull("one that has gone off is gone", alarm(Alarms.Kind.OPENING))
        AlarmReceiver().onReceive(app, Intent(Alarms.Kind.OPENING.name)); assertTrue(alarm(Alarms.Kind.OPENING)!!.triggerAtTime > System.currentTimeMillis())
    }

    private fun alarm(kind: Alarms.Kind) = manager.scheduledAlarms.firstOrNull { shadowOf(it.operation).savedIntent.action == kind.name }
    private fun boot(action: String) = BootReceiver().onReceive(app, Intent(action))
    private fun nextService(): Intent? = shadowOf(app as Application).nextStartedService

    @Test fun `a boot never starts the service itself, it sets an exact alarm`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        app.library.update { it.copy(week = week()) }
        for (action in listOf(Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_BOOT_COMPLETED)) boot(action)
        assertNull(nextService())
        val a = alarm(Alarms.Kind.BOOT)!!
        assertTrue(a.isAllowWhileIdle); assertEquals(0L, a.windowLengthMs)
        assertEquals("two boot broadcasts, one alarm", 1, manager.scheduledAlarms.count { shadowOf(it.operation).savedIntent.action == "BOOT" })
        assertNotNull("opening time is an alarm clock", alarm(Alarms.Kind.OPENING)!!.alarmClockInfo)
    }

    @Test @Config(sdk = [32]) fun `without the permission an older Android starts at boot directly`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        app.library.update { it.copy(week = week()) }
        boot(Intent.ACTION_BOOT_COMPLETED)
        assertEquals(PlaybackService.RECOVER, nextService()!!.action); assertNull(alarm(Alarms.Kind.BOOT))
    }

    @Test fun `without the permission the alarms are inexact but still there`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        app.library.update { it.copy(week = week()) }
        boot(Intent.ACTION_MY_PACKAGE_REPLACED)
        assertNotNull(alarm(Alarms.Kind.UPDATED)); assertNull(alarm(Alarms.Kind.OPENING)!!.alarmClockInfo)
    }

    @Test fun `a phone without a program and without music is left alone`() {
        boot(Intent.ACTION_BOOT_COMPLETED)
        assertTrue(manager.scheduledAlarms.isEmpty())
    }

    @Test fun `switching automatic start off removes the opening alarm`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        app.library.update { it.copy(week = week()) }; app.reliability.scheduleOpening()
        assertNotNull(alarm(Alarms.Kind.OPENING))
        app.library.update { it.copy(settings = Settings(autoStartProgram = false)) }; app.reliability.scheduleOpening()
        assertNull(alarm(Alarms.Kind.OPENING))
    }

    @Test fun `alarms start the service with their reason`() {
        for (k in listOf(Alarms.Kind.OPENING, Alarms.Kind.BOOT, Alarms.Kind.CRASH)) {
            AlarmReceiver().onReceive(app, Intent(k.name))
            val i = nextService()!!
            assertEquals(PlaybackService::class.java.name, i.component!!.className); assertEquals(PlaybackService.RECOVER, i.action); assertEquals(k.reason.name, i.getStringExtra("reason"))
        }
    }

    @Test fun `the watchdog acts only while music should play, and sets itself again`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        AlarmReceiver().onReceive(app, Intent(Alarms.Kind.WATCHDOG.name))
        assertNull(nextService()); assertNull(alarm(Alarms.Kind.WATCHDOG))
        app.reliability.guard(true)
        val a = alarm(Alarms.Kind.WATCHDOG)!!
        assertEquals(SystemClock.elapsedRealtime() + Alarms.WATCHDOG_MS, a.triggerAtMs)
        AlarmReceiver().onReceive(app, Intent(Alarms.Kind.WATCHDOG.name))
        assertEquals(PlaybackService.RECOVER, nextService()!!.action); assertNotNull(alarm(Alarms.Kind.WATCHDOG))
        app.reliability.guard(false)
        assertNull(alarm(Alarms.Kind.WATCHDOG))
    }

    @Test fun `a refused start asks the owner instead of failing silently`() {
        val refusing = object : android.content.ContextWrapper(app) {
            override fun startForegroundService(service: Intent?) = throw android.app.ForegroundServiceStartNotAllowedException("no")
            override fun getApplicationContext(): Context = app
        }
        PlaybackService.recover(refusing, com.storescore.engine.session.RestartReason.BOOT)
        val n = shadowOf(app.getSystemService(android.app.NotificationManager::class.java)).getNotification(Notices.TAP_ID)
        assertEquals("Tap to start the music", n.extras.getString("android.title"))
        assertEquals(PlaybackService.RESUME, shadowOf(n.contentIntent).savedIntent.action)
        assertNotNull("and tries again by itself", alarm(Alarms.Kind.BOOT))
    }

    @Test fun `a crash while music plays is written down and asks for a restart`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        app.reliability.guard(true)
        val before = Thread.getDefaultUncaughtExceptionHandler()
        try {
            Thread.setDefaultUncaughtExceptionHandler { _, _ -> }
            app.reliability.installCrashHandler()
            repeat(4) { Thread { error("test") }.apply { start(); join() } }
            assertEquals(CrashGuard.Verdict.SAFE_MODE, app.reliability.guard.verdict()); assertNotNull(alarm(Alarms.Kind.CRASH))
            Thread { error("test") }.apply { start(); join() }
            assertEquals(false, app.reliability.shouldPlay)
            assertNotNull(shadowOf(app.getSystemService(android.app.NotificationManager::class.java)).getNotification(Notices.TAP_ID))
        } finally { Thread.setDefaultUncaughtExceptionHandler(before) }
    }

    @Test @Config(qualifiers = "iw") fun `the message is Hebrew on a Hebrew phone`() {
        app.notices.tapToStart(Notices.Why.REFUSED)
        assertEquals("הקישו להפעלת המוזיקה", shadowOf(app.getSystemService(android.app.NotificationManager::class.java)).getNotification(Notices.TAP_ID).extras.getString("android.title"))
    }

    @Test fun `makers are recognised by brand or manufacturer`() {
        assertEquals("redmi", Makers.current("Redmi", "Xiaomi")); assertEquals("samsung", Makers.current("samsung", "samsung")); assertNull(Makers.current("google", "Google"))
    }
}
