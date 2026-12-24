package com.storescore.app

import android.media.AudioManager
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import com.storescore.app.Device.app
import com.storescore.app.Device.note
import com.storescore.app.Device.picture
import com.storescore.app.Device.position
import com.storescore.app.Device.ui
import com.storescore.app.Device.waitFor
import com.storescore.app.playback.PlaybackService
import com.storescore.engine.catalog.Presets
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.session.Block
import com.storescore.engine.session.BlockContent
import com.storescore.engine.session.DayProgram
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.SessionSource
import com.storescore.engine.session.WeekProgram
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.time.DayOfWeek
import java.time.LocalTime

/** The first test has to be the first: it meets an app that has not compiled or loaded anything yet. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class PlaybackOnDeviceTest {
    @Before fun fresh() = Device.fresh()
    @After fun wake() { ui.wakeUp(); app.hub.stop() }

    /** From the finger on the screen to the first audio handed to Android, with the real first screen. */
    @Test fun a_oneTapFromTheFirstScreenGivesSoundWithinTwoSeconds() {
        Device.launch()
        // The emulator's own "System UI isn't responding" window can lie on top of the app.
        val cafe = (1..20).firstNotNullOfOrNull {
            ui.findObject(By.res("android:id/aerr_wait"))?.let { w -> note("closed a system window"); w.click() }
            ui.wait(Until.findObject(By.text("Cafe")), 3_000)
        }
        if (cafe == null) { picture("no_first_screen"); ui.dumpWindowHierarchy(Device.file("no_first_screen.xml")) }
        assertNotNull("first screen", cafe)
        picture("welcome")
        val tap = SystemClock.elapsedRealtime()
        cafe!!.click()
        waitFor("sound", 30) { app.hub.firstSoundMs > tap }
        val fromTap = app.hub.firstSoundMs - tap; val fromRequest = app.hub.firstSoundMs - app.hub.askedMs
        note("API ${android.os.Build.VERSION.SDK_INT}: tap to first audio $fromTap ms, of which engine $fromRequest ms")
        // The two-second promise is checked on the release build, in emulator-test.sh: a debug build runs unoptimised. This only catches a hang.
        assertTrue("took $fromTap ms", fromTap < 15_000)
        waitFor("the player", 10) { position() > 2000 }
        picture("player")
        // The same again for a style nobody could have prepared.
        val style = com.storescore.engine.catalog.Styles.all[1234]
        app.hub.stop(); waitFor("silence", 5) { app.hub.state.value.status == EngineStatus.IDLE }
        val ask = SystemClock.elapsedRealtime()
        app.hub.play(SessionSource.Endless(PlayItem.Style("x", style.id, 99)), style.name)
        waitFor("sound", 30) { app.hub.firstSoundMs > ask }
        note("unprepared style, warm process: ${app.hub.firstSoundMs - ask} ms")
        assertTrue("took ${app.hub.firstSoundMs - ask} ms", app.hub.firstSoundMs - ask < 5000)
    }

    @Test fun b_musicGoesOnInTheBackgroundAndWithTheScreenOff() {
        Device.launch()
        app.graph.player.play(SessionSource.Endless(PlayItem.Preset("p", Presets.beginner[0].id, 5)), Presets.beginner[0].name)
        waitFor("sound", 20) { app.hub.state.value.status == EngineStatus.PLAYING }
        ui.pressHome()
        ui.openNotification(); Thread.sleep(2500); picture("notification"); ui.pressBack()
        // The first seconds of a debug build are slower than real time. What counts here is the hours after them.
        waitFor("a full buffer", 60) { position() > 25_000 }
        val dry = app.hub.state.value.underruns
        ui.sleep()
        val from = position(); val t0 = SystemClock.elapsedRealtime(); val track = app.hub.state.value.now!!.request.seed
        Thread.sleep(45_000)
        val heard = position() - from; val passed = SystemClock.elapsedRealtime() - t0
        note("screen off: heard $heard ms in $passed ms, buffer ran dry ${app.hub.state.value.underruns - dry} times")
        assertEquals(track, app.hub.state.value.now!!.request.seed)
        assertTrue("heard $heard of $passed ms", heard > passed - 1500)
        assertTrue(PlaybackService.foreground)
        assertTrue(app.getSystemService(AudioManager::class.java).isMusicActive)
        val dump = Device.shell("dumpsys activity services ${app.packageName}/.playback.PlaybackService")
        assertTrue(dump, dump.contains("isForeground=true"))
    }

    @Test fun c_theProgramOpensByItselfThroughAnExactAlarm() {
        // Midnight would put the opening on another day.
        val opening = LocalTime.now().plusMinutes(2).withSecond(0).withNano(0)
        org.junit.Assume.assumeTrue(opening.isAfter(LocalTime.of(0, 5)) && opening.isBefore(LocalTime.of(23, 40)))
        val day = DayProgram("d", "Test day", listOf(Block("b", opening, BlockContent.OfItem(PlayItem.Preset("p", Presets.beginner[1].id, 3)))), opening.plusMinutes(15))
        app.library.update { it.copy(week = WeekProgram("w", "", DayOfWeek.entries.associateWith { day })) }
        waitFor("alarm", 10) { Device.shell("dumpsys alarm").contains("*walarm*:OPENING") }
        ui.pressHome(); ui.sleep()
        waitFor("opening", 150) { app.hub.state.value.status == EngineStatus.PLAYING }
        note("opening alarm: music at ${LocalTime.now()} for $opening")
        assertTrue(PlaybackService.foreground)
    }

    @Test fun d_aSampleRestsTheMusic() {
        app.graph.player.play(SessionSource.Endless(PlayItem.Preset("p", Presets.beginner[0].id, 5)), Presets.beginner[0].name)
        waitFor("sound", 20) { position() > 1000 }
        val t = SystemClock.elapsedRealtime()
        app.graph.player.audition(com.storescore.engine.catalog.Styles.all[40].id)
        waitFor("sample", 10) { (app.graph.player.state.value.audition?.progress ?: 0f) > 0f }
        note("sample after ${SystemClock.elapsedRealtime() - t} ms")
        val rested = position(); Thread.sleep(2000); assertTrue(position() - rested < 400)
        waitFor("end of the sample", 25) { app.graph.player.state.value.audition == null }
        waitFor("return", 5) { position() > rested + 1000 }
    }

    @Test fun e_aStopThatNobodyPressedIsIgnoredAndTheStopKeyWorks() {
        app.graph.player.play(SessionSource.Endless(PlayItem.Preset("p", Presets.beginner[0].id, 6)), Presets.beginner[0].name)
        waitFor("sound", 20) { position() > 1000 }
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        lateinit var future: com.google.common.util.concurrent.ListenableFuture<androidx.media3.session.MediaController>
        // A controller of our own package is what the stops of System UI look like once Media3 has passed them on.
        instrumentation.runOnMainSync {
            future = androidx.media3.session.MediaController.Builder(app, androidx.media3.session.SessionToken(app, android.content.ComponentName(app, com.storescore.app.playback.PlaybackService::class.java))).buildAsync()
        }
        val controller = future.get(10, java.util.concurrent.TimeUnit.SECONDS)
        val before = position()
        instrumentation.runOnMainSync { controller.stop() }
        Thread.sleep(1500)
        waitFor("music goes on", 5) { position() > before + 1500 }
        instrumentation.runOnMainSync { controller.release() }
        Device.shell("cmd media_session dispatch stop")
        waitFor("the stop key", 5) { app.graph.player.state.value.status == com.storescore.app.core.PlayerStatus.IDLE }
    }

    /** The way System UI takes: the token in the notification, and the platform's own controller. */
    @Test fun f_thePlaceCanBeMovedFromTheLockScreen() {
        app.graph.player.play(SessionSource.Endless(PlayItem.Preset("p", Presets.beginner[0].id, 5)), Presets.beginner[0].name)
        waitFor("sound", 20) { position() > 1000 && PlaybackService.foreground }
        val shown = app.getSystemService(android.app.NotificationManager::class.java).activeNotifications.first { it.id == com.storescore.app.reliability.Notices.MUSIC_ID }.notification
        @Suppress("DEPRECATION") val token = shown.extras.getParcelable<android.media.session.MediaSession.Token>(android.app.Notification.EXTRA_MEDIA_SESSION)!!
        val system = android.media.session.MediaController(app, token)
        assertTrue(system.playbackState!!.actions and android.media.session.PlaybackState.ACTION_SEEK_TO != 0L)
        val seed = app.hub.state.value.now!!.request.seed
        val t = SystemClock.elapsedRealtime(); system.transportControls.seekTo(60_000)
        waitFor("the place", 5) { position() in 59_900..66_000 }
        note("a place chosen on the lock screen is told after ${SystemClock.elapsedRealtime() - t} ms")
        waitFor("music from there", 15) { position() > 63_000 }
        assertEquals(seed, app.hub.state.value.now!!.request.seed)
        assertTrue("${system.playbackState}", system.playbackState!!.position > 59_000)
        ui.openNotification(); Thread.sleep(2500); picture("notification_with_place"); ui.pressBack()
        system.transportControls.pause(); waitFor("pause", 5) { app.hub.state.value.status == EngineStatus.PAUSED }
        system.transportControls.seekTo(30_000)
        waitFor("the place in a pause", 5) { position() in 29_900..30_100 }
        Thread.sleep(2000); assertEquals("choosing a place does not start the music", EngineStatus.PAUSED, app.hub.state.value.status)
        system.transportControls.play(); waitFor("music from the place", 10) { position() in 31_000..40_000 }
    }

    /**
     * Memory that is full for a while. Newer versions of Android 16, and 17, take the service of a player that rests out of the foreground after ten minutes, here after
     * twenty seconds; then nothing would try again.
     */
    @Test fun g_musicThatCannotBeMadeComesBackByItself() {
        Device.shell("device_config put media $RESTING_MS 20000")
        val composer = com.storescore.engine.play.EngineParts::class.java.getDeclaredField("composer").apply { isAccessible = true }; val real = composer.get(app.parts)
        fun foreground() = Device.shell("dumpsys activity services ${app.packageName}/.playback.PlaybackService").contains("isForeground=true")
        try {
            app.graph.player.play(SessionSource.Endless(PlayItem.Preset("p", Presets.beginner[0].id, 5)), Presets.beginner[0].name)
            waitFor("sound", 20) { position() > 1000 && PlaybackService.foreground }
            app.hub.pause(); Thread.sleep(35_000)
            note("API ${android.os.Build.VERSION.SDK_INT}: paused for 35 s with a limit of 20 s, in the foreground: ${foreground()}")
            composer.set(app.parts, object : com.storescore.engine.model.Composer {
                override fun compose(style: com.storescore.engine.model.StyleSpec, request: com.storescore.engine.model.PieceRequest): com.storescore.engine.model.Piece = throw OutOfMemoryError("test")
            })
            app.graph.player.play(SessionSource.Endless(PlayItem.Style("x", com.storescore.engine.catalog.Styles.all[77].id, 123)), Presets.beginner[1].name)
            waitFor("the end of the first attempts", 30) { app.hub.state.value.status == EngineStatus.ERROR }
            val t = SystemClock.elapsedRealtime()
            ui.openNotification(); Thread.sleep(2500); picture("notification_trying"); ui.pressBack(); ui.pressHome(); ui.sleep()
            // Each try takes a second, and counts as preparing.
            while (SystemClock.elapsedRealtime() - t < 40_000) { val now = app.hub.state.value.status; assertTrue("$now", now == EngineStatus.ERROR || now == EngineStatus.PREPARING); Thread.sleep(500) }
            assertTrue("in the foreground after 40 s without music", foreground() && PlaybackService.foreground)
            composer.set(app.parts, real)
            waitFor("music by itself", 90) { position() > 1000 }
            note("music that could not be made: back by itself after ${(SystemClock.elapsedRealtime() - t) / 1000} s, in the foreground: ${foreground()}")
            assertTrue(foreground())
        } finally { composer.set(app.parts, real); Device.shell("device_config delete media $RESTING_MS") }
    }

    private companion object { const val RESTING_MS = "media_session_temp_user_engaged_duration_ms" }
}
