package com.storescore.app.playback

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.core.PlayerStatus
import com.storescore.app.data.SessionStore
import com.storescore.app.data.Storage
import com.storescore.app.di.StoreScoreApp
import com.storescore.app.reliability.Notices
import com.storescore.app.testing.ENDLESS
import com.storescore.app.testing.stored
import com.storescore.app.testing.week
import com.storescore.engine.model.L10n
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.PauseCause
import com.storescore.engine.session.RestartReason
import com.storescore.engine.session.SessionSource
import com.storescore.engine.session.SessionStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.time.Duration
import java.time.Instant

/** The whole chain with the real composer and synthesizer: service, hub, engine, output thread. Only the AudioTrack is a stand-in. */
@RunWith(AndroidJUnit4::class)
@Config(shadows = [SpeakerShadow::class])
class PlaybackServiceTest {
    init { org.robolectric.shadows.ShadowLog.stream = System.out }
    private val app = ApplicationProvider.getApplicationContext<StoreScoreApp>()
    private val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))
    private lateinit var controller: ServiceController<PlaybackService>
    @Volatile private var frames = 0L
    @Volatile private var peak = 0

    @Before fun listen() {
        Thread.setDefaultUncaughtExceptionHandler { t, e -> println("DIED ${t.name}"); e.printStackTrace(System.out) }
        SpeakerShadow.heard = { data, from, n ->
            for (i in from until from + n) if (data[i] > peak) peak = data[i].toInt()
            frames += n / 2
        }
        controller = Robolectric.buildService(PlaybackService::class.java).create()
    }

    @After fun quiet() { app.hub.stop(); waitFor("silence") { app.hub.state.value.status == EngineStatus.IDLE || app.hub.state.value.source == null }; controller.destroy() }

    private fun send(action: String?, reason: RestartReason? = null) {
        val i = action?.let { PlaybackService.intent(app, it).putExtra("reason", reason?.name) }
        controller.get().onStartCommand(i, 0, 1)
    }

    /** Lets simulated and real time run together. */
    private fun waitFor(what: String, seconds: Int = 20, done: () -> Boolean) {
        repeat(seconds * 50) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            ShadowSystemClock.advanceBy(Duration.ofMillis(20)); Thread.sleep(20)
        }
        throw AssertionError("no $what within $seconds s, sample ${app.samples.state.value}, state ${app.hub.state.value}")
    }

    private fun focus(change: Int) {
        val request = shadowOf(app.getSystemService(AudioManager::class.java)).lastAudioFocusRequest.audioFocusRequest
        org.robolectric.util.ReflectionHelpers.callInstanceMethod<AudioManager.OnAudioFocusChangeListener>(request, "getOnAudioFocusChangeListener").onAudioFocusChange(change)
    }

    private fun playing() = app.hub.state.value.status == EngineStatus.PLAYING && peak > 500

    @Test fun `play gives sound, a notification and a watchdog, and all go away with stop`() {
        app.graph.player.play(ENDLESS, L10n("Morning cafe", "קפה של בוקר"))
        waitFor("sound") { playing() }
        assertTrue(shadowOf(app).nextStartedService.action == PlaybackService.CARRY)
        send(PlaybackService.CARRY)
        waitFor("title") { notifications.getNotification(Notices.MUSIC_ID)?.extras?.getString("android.title") == app.hub.state.value.now?.title?.en }
        val n = notifications.getNotification(Notices.MUSIC_ID)
        assertEquals("Morning cafe", n.extras.getString("android.text")); assertEquals(3, n.actions.size); assertNotNull(n.getLargeIcon())
        // Android kills the app a few seconds later if this is missing; Robolectric does not, so it is asked for here.
        assertNotNull("channel ${n.channelId}", app.getSystemService(NotificationManager::class.java).getNotificationChannel(n.channelId))
        assertTrue(PlaybackService.foreground); assertTrue(app.reliability.shouldPlay)
        assertEquals(PlayerStatus.PLAYING, app.graph.player.state.value.status)
        send(PlaybackService.PAUSE)
        waitFor("pause") { app.hub.state.value.status == EngineStatus.PAUSED }
        waitFor("play button") { notifications.getNotification(Notices.MUSIC_ID).actions[0].title == "Play" }
        assertFalse("a pause by a person is not to be undone by the watchdog", app.reliability.shouldPlay)
        send(PlaybackService.STOP)
        waitFor("end of service") { !PlaybackService.foreground }
        assertTrue(shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty())
    }

    @Test fun `proposals of a recipe sound under their own name, and the next ones are made ready meanwhile`() {
        val studio = app.graph.studio; val ready = app.parts.readiness
        studio.open(com.storescore.engine.model.MusicRecipe("cairo-cafe", listOf("oud", "qanun", "kit_darbuka")))
        val feed = studio.state.value.feed!!
        waitFor("first proposal ready") { feed.request(0) in ready.proposed() }
        studio.play(feed.at(0))
        waitFor("sound") { playing() && app.hub.state.value.now?.request == feed.request(0) }
        waitFor("the next one ready while music plays", 60) { feed.request(1) in ready.proposed() }
        send(PlaybackService.CARRY)
        waitFor("title") { notifications.getNotification(Notices.MUSIC_ID)?.extras?.getString("android.text") == "Oud, Qanun and Darbuka" }
        studio.play(feed.at(1))
        waitFor("the next one") { app.hub.state.value.now?.request == feed.request(1) }
        assertEquals(0, app.hub.state.value.underruns)
    }

    @Test fun `after a kill the same track goes on where it was`() {
        val s = stored(ENDLESS, Instant.now().minusSeconds(4))
        SessionStore(File(Storage.dir(app), "session.json")).write(s, true)
        send(null)
        assertTrue("in the foreground before anything else", PlaybackService.foreground)
        waitFor("sound") { playing() }
        val now = app.hub.state.value.now!!
        assertEquals(s.snapshot.track!!.request.seed, now.request.seed)
        assertTrue("position ${now.positionMs}", now.positionMs in 39_000..60_000)
        assertEquals(1, app.reliability.guard.recoveriesThisWeek())
    }

    @Test fun `music stopped by a person is not started by an alarm`() {
        SessionStore(File(Storage.dir(app), "session.json")).write(stored(ENDLESS, Instant.now().minusSeconds(4), SessionStatus.STOPPED_BY_USER), true)
        send(PlaybackService.RECOVER, RestartReason.BOOT)
        waitFor("end of service") { !PlaybackService.foreground }
        assertEquals(0L, frames); assertNull(notifications.getNotification(Notices.TAP_ID))
    }

    @Test fun `the program of the week starts with one tap from outside`() {
        val all = com.storescore.app.testing.day(from = "00:00", noon = "00:01", to = "23:59")
        app.library.update { it.copy(week = week(all.copy(blocks = all.blocks.take(2)))) }
        send(PlaybackService.PLAY_TODAY)
        waitFor("sound") { playing() }
        assertTrue(app.hub.state.value.source is SessionSource.Week)
    }

    @Test fun `a call rests the music, its end brings it back, and another player keeps it quiet`() {
        app.hub.play(ENDLESS, null)
        waitFor("sound") { playing() }
        focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        waitFor("rest") { app.hub.state.value.pause == PauseCause.INTERRUPTED }
        assertTrue(app.reliability.shouldPlay)
        focus(AudioManager.AUDIOFOCUS_GAIN)
        waitFor("return") { app.hub.state.value.status == EngineStatus.PLAYING }
        focus(AudioManager.AUDIOFOCUS_LOSS)
        waitFor("rest") { app.hub.state.value.pause == PauseCause.TAKEN_OVER }
        assertFalse(app.reliability.shouldPlay)
    }

    @Test fun `swiping the app away stops neither the music nor its return after a call`() {
        app.hub.play(ENDLESS, null)
        waitFor("sound") { playing() }
        controller.get().onTaskRemoved(null)
        focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT); waitFor("rest") { app.hub.state.value.pause == PauseCause.INTERRUPTED }
        controller.get().onTaskRemoved(null)
        assertFalse(shadowOf(controller.get()).isStoppedBySelf)
        app.hub.pause(); waitFor("pause") { app.hub.state.value.pause == PauseCause.USER }
        controller.get().onTaskRemoved(null)
        assertTrue(shadowOf(controller.get()).isStoppedBySelf)
    }

    @Test fun `music asked for while the service is on its way out is not paused by it`() {
        app.graph.player.play(ENDLESS, L10n("a", "a"))
        waitFor("sound") { playing() }
        send(PlaybackService.CARRY); send(PlaybackService.STOP)
        waitFor("end of service") { !PlaybackService.foreground }
        while (shadowOf(app).nextStartedService != null) Unit
        app.graph.player.play(ENDLESS, L10n("b", "b"))
        waitFor("music") { app.hub.state.value.status.let { it == EngineStatus.PREPARING || it == EngineStatus.PLAYING } }
        controller.destroy()
        waitFor("sound") { app.hub.state.value.status == EngineStatus.PLAYING }
        repeat(50) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(20) }
        assertEquals(EngineStatus.PLAYING, app.hub.state.value.status)
        assertEquals(PlaybackService.CARRY, shadowOf(app).nextStartedService?.action)
        controller = Robolectric.buildService(PlaybackService::class.java).create()
    }

    @Test fun `tidying up by the system does not stop music that plays`() {
        val own = "com.storescore.app"
        for (system in listOf("com.android.systemui", own)) {
            assertFalse(PlaybackService.mayStop(system, own, paused = false))
            assertTrue(PlaybackService.mayStop(system, own, paused = true))
        }
        assertTrue(PlaybackService.mayStop("com.google.android.bluetooth", own, paused = false))
    }

    @Test fun `faders answer at once in the open app, and otherwise the output outlasts a pause of the whole process`() {
        assertTrue(AudioOutput.bufferFor(screenOn = true, inView = true) <= 250)
        assertTrue(AudioOutput.bufferFor(screenOn = true, inView = false) >= 1000)
        assertTrue(AudioOutput.bufferFor(screenOn = false, inView = true) >= 2000)
    }

    @Test fun `a strange intent from another app does no harm`() {
        controller.get().onStartCommand(PlaybackService.intent(app, PlaybackService.RECOVER), 0, 1)
        controller.get().onStartCommand(PlaybackService.intent(app, PlaybackService.PLAY_PRESET).putExtra(PlaybackService.PRESET, "nonsense"), 0, 2)
        waitFor("end of service") { !PlaybackService.foreground }
    }

    @Test fun `a sample rests the music and the music comes back after it`() {
        app.graph.player.play(ENDLESS, L10n("a", "a"))
        waitFor("sound") { playing() }
        app.graph.player.audition(com.storescore.engine.catalog.Styles.all[3].id)
        val progress = { app.graph.player.state.value.audition?.progress ?: 0f }
        val position = { app.hub.state.value.now!!.positionMs }
        waitFor("sample") { progress() > 0.05f }
        val rested = position(); val p = progress()
        waitFor("more of the sample") { progress() > p + 0.1f }
        assertTrue("music went on under the sample", position() - rested < 300)
        app.graph.player.stopAudition()
        waitFor("return") { position() > rested + 1000 }
        assertNull(app.graph.player.state.value.audition)
    }
}
