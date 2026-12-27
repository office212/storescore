package com.storescore.app.playback

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import android.view.KeyEvent
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.core.PlayerStatus
import com.storescore.app.data.SessionStore
import com.storescore.app.data.Storage
import com.storescore.app.di.StoreScoreApp
import com.storescore.app.reliability.AlarmReceiver
import com.storescore.app.reliability.Alarms
import com.storescore.app.reliability.Notices
import com.storescore.app.testing.ENDLESS
import com.storescore.app.testing.FailingApp
import com.storescore.app.testing.stored
import com.storescore.app.testing.week
import com.storescore.engine.model.L10n
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.PauseCause
import com.storescore.engine.session.PlayItem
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
import android.media.AudioDeviceInfo
import org.robolectric.shadows.AudioDeviceInfoBuilder
import com.storescore.engine.session.DuckState
import com.storescore.app.testing.NoonApp
import com.storescore.app.reliability.Restart
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowPowerManager
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.util.ReflectionHelpers
import java.io.File
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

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
        ReflectionHelpers.callInstanceMethod<AudioManager.OnAudioFocusChangeListener>(request, "getOnAudioFocusChangeListener").onAudioFocusChange(change)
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
        assertNotNull("no card of a player", n.extras.getString(Notification.EXTRA_TEMPLATE))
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
        val s = stored(ENDLESS, app.clock().minusSeconds(4))
        SessionStore(File(Storage.dir(app), "session.json")).write(s, true)
        send(null)
        assertTrue("in the foreground before anything else", PlaybackService.foreground)
        waitFor("sound") { playing() }
        val now = app.hub.state.value.now!!
        assertEquals(s.snapshot.track!!.request.seed, now.request.seed)
        assertTrue("position ${now.positionMs}", now.positionMs in 39_000..60_000)
        assertEquals(1, app.reliability.guard.recoveriesThisWeek())
    }

    @Test fun `a pause that reaches a process which has just started is kept for the next one`() {
        // The widget still shows the button of the music that was killed with its process.
        val store = SessionStore(File(Storage.dir(app), "session.json")); store.write(stored(ENDLESS, app.clock().minusSeconds(4)), true)
        send(PlaybackService.PAUSE)
        waitFor("the pause on the disk") { store.read()?.snapshot?.status == SessionStatus.PAUSED_BY_USER }
        assertEquals(EngineStatus.PAUSED, app.hub.state.value.status); assertEquals("heard", 0, peak)
    }

    @Test fun `music stopped by a person is not started by an alarm`() {
        SessionStore(File(Storage.dir(app), "session.json")).write(stored(ENDLESS, app.clock().minusSeconds(4), SessionStatus.STOPPED_BY_USER), true)
        send(PlaybackService.RECOVER, RestartReason.BOOT)
        waitFor("end of service") { !PlaybackService.foreground }
        assertEquals(0L, frames); assertNull(notifications.getNotification(Notices.TAP_ID))
    }

    @Test @Config(application = NoonApp::class) fun `the program of the week starts with one tap from outside`() {
        app.library.update { it.copy(week = program) }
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

    // ---- after a failure ----

    private val failing get() = app as FailingApp
    private val status get() = app.hub.state.value.status
    private fun position() = app.hub.state.value.now?.positionMs ?: 0L
    private val program = week(com.storescore.app.testing.day())
    private val note get() = notifications.getNotification(Notices.MUSIC_ID)

    /** Up to the moment when the engine has given up for now and waits for its next try. */
    private fun giveUp() {
        app.hub.play(ENDLESS, L10n("Morning cafe", "קפה של בוקר")); send(PlaybackService.CARRY)
        waitFor("failure") { status == EngineStatus.ERROR && note?.extras?.getString("android.text") == "Trying to play again" }
    }

    /** Lets time go by, slowly enough for every tick of the hub. */
    private fun pass(seconds: Int) {
        repeat(seconds) {
            ShadowSystemClock.advanceBy(Duration.ofSeconds(1))
            val done = CountDownLatch(1); app.hub.afterCommands { done.countDown() }; done.await(5, TimeUnit.SECONDS)
            shadowOf(Looper.getMainLooper()).idle()
        }
        Thread.sleep(100) // for the thread that composes
    }

    @Test @Config(application = FailingApp::class) fun `after a failure everything stays ready, and the music comes back by itself`() {
        val wake = ShadowPowerManager.getLatestWakeLock()
        giveUp()
        assertNull("Android takes the card of a player that rests off the lock screen", note.extras.getString(Notification.EXTRA_TEMPLATE)); assertNull("whoever tidies up does not mean stop", note.deleteIntent)
        assertEquals(listOf("Play", "Stop"), note.actions.map { it.title.toString() }); assertTrue(note.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(app.reliability.shouldPlay); assertTrue("the processor may not sleep", wake.isHeld)
        assertNull("without the focus nobody tells us that another app plays", shadowOf(app.getSystemService(AudioManager::class.java)).lastAbandonedAudioFocusRequest)
        controller.get().onTaskRemoved(null)
        // "Play" that fails again. Five seconds after every command the service looks whether there is anything left to do.
        val n = failing.tries.get(); send(PlaybackService.RESUME); waitFor("a try at once", 3) { failing.tries.get() > n && status == EngineStatus.ERROR }
        pass(7)
        assertTrue(PlaybackService.foreground); assertFalse(shadowOf(controller.get()).isStoppedBySelf)
        // The later tries are ten minutes apart. A lock that nobody renews would be gone long before.
        pass(700); assertEquals(EngineStatus.ERROR, status); assertTrue("the processor may not sleep", wake.isHeld); assertTrue(PlaybackService.foreground)
        failing.fails = false; pass(601)
        waitFor("sound") { playing() && note.extras.getString("android.text") == "Morning cafe" }
    }

    @Test @Config(application = FailingApp::class) fun `stop, pause and another player end the tries`() {
        // The card of the system shows "pause" while the music is wanted, and passes it on to the player.
        for ((n, end) in listOf({ send(PlaybackService.STOP) }, { send(PlaybackService.PAUSE) }, { HubPlayer({ app }, app.hub, app.artwork).pause() }, { focus(AudioManager.AUDIOFOCUS_LOSS) }).withIndex()) {
            failing.fails = true; giveUp(); end()
            waitFor("end of service") { status == EngineStatus.IDLE && !PlaybackService.foreground }
            assertTrue(app.hub.state.value.offerContinue); assertFalse(app.reliability.shouldPlay)
            waitFor("way $n: end of the watchdog") { shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty() }
            failing.fails = false; pass(3600)
            assertEquals(EngineStatus.IDLE, status); assertEquals(0L, frames)
        }
    }

    @Test @Config(application = FailingApp::class) fun `a call holds the next try back`() {
        giveUp(); failing.fails = false
        focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT); pass(120)
        assertEquals(EngineStatus.ERROR, status); assertEquals(0L, frames)
        focus(AudioManager.AUDIOFOCUS_GAIN); waitFor("sound") { playing() }
    }

    @Test @Config(application = FailingApp::class) fun `when the speaker is lost the next try does not sound from the phone`() {
        giveUp(); failing.fails = false
        app.sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY)); pass(120)
        assertEquals(EngineStatus.ERROR, status); assertEquals(0L, frames)
    }

    @Test @Config(application = FailingApp::class) fun `a service stopped from outside leaves no tries behind`() {
        giveUp(); controller.destroy()
        waitFor("end") { status == EngineStatus.IDLE && !app.reliability.shouldPlay }
        controller = Robolectric.buildService(PlaybackService::class.java).create()
    }

    @Test @Config(application = FailingApp::class) fun `alarms leave the tries alone, only the opening brings other music`() {
        giveUp()
        while (shadowOf(app).nextStartedService != null) Unit
        AlarmReceiver().onReceive(app, Intent(Alarms.Kind.WATCHDOG.name)); assertNull(shadowOf(app).nextStartedService)
        val n = failing.tries.get()
        for (r in listOf(RestartReason.SYSTEM_KILL, RestartReason.CRASH, RestartReason.BOOT)) send(PlaybackService.RECOVER, r)
        pass(1)
        assertEquals(EngineStatus.ERROR, status); assertEquals(n, failing.tries.get()); assertEquals(0, app.reliability.guard.recoveriesThisWeek())
        app.library.update { it.copy(week = program) }
        // Even in the middle of a try, which holds the sound already. The program needs it as well.
        val hold = CountDownLatch(1); failing.hold = hold; var sec = 0; while (failing.tries.get() == n) { pass(1); assertTrue(sec++ < 60) }; assertEquals(EngineStatus.ERROR, status)
        failing.fails = false; send(PlaybackService.RECOVER, RestartReason.SCHEDULED_OPENING); hold.countDown()
        waitFor("sound") { playing() && app.hub.state.value.source is SessionSource.Week }
        app.sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY)); waitFor("rest without the speaker") { app.hub.state.value.pause == PauseCause.OUTPUT_LOST }
    }

    /** Somebody pauses in the evening and goes home. The process often lives on, and next morning the shop would stay silent. */
    @Test @Config(application = NoonApp::class) fun `a pause of yesterday does not hold for the opening of today`() {
        app.library.update { it.copy(week = program) }
        for ((why, rest) in listOf(PauseCause.USER to { send(PlaybackService.PAUSE) }, PauseCause.TAKEN_OVER to { focus(AudioManager.AUDIOFOCUS_LOSS) })) {
            app.hub.play(SessionSource.Week(program), Restart.WEEK); send(PlaybackService.CARRY); waitFor("sound") { playing() }
            rest(); waitFor("rest") { app.hub.state.value.pause == why }
            send(PlaybackService.RECOVER, RestartReason.SCHEDULED_OPENING); pass(2); assertEquals("the same day it holds", EngineStatus.PAUSED, status)
            (app as NoonApp).days++; frames = 0; send(PlaybackService.RECOVER, RestartReason.SCHEDULED_OPENING)
            waitFor("the next day") { playing() && frames > 44100 && app.hub.state.value.source is SessionSource.Week }; assertTrue(PlaybackService.foreground)
            app.hub.stop(); waitFor("silence") { status == EngineStatus.IDLE }; peak = 0
        }
        // Other music has no closing time. A volume that is moved in the morning does not make its pause a new one.
        app.hub.play(ENDLESS, null); send(PlaybackService.CARRY); waitFor("sound") { playing() }; send(PlaybackService.PAUSE); waitFor("rest") { status == EngineStatus.PAUSED }
        send(PlaybackService.RECOVER, RestartReason.SCHEDULED_OPENING); pass(2); assertEquals("the same day it holds", EngineStatus.PAUSED, status)
        (app as NoonApp).days++; app.hub.setVolume(.5f); pass(7); send(PlaybackService.RECOVER, RestartReason.SCHEDULED_OPENING); waitFor("the program") { playing() && app.hub.state.value.source is SessionSource.Week }
    }

    /** Changed in the evening, closed for a holiday or switched off: the engine still knows the program that it was started with. */
    @Test @Config(application = NoonApp::class) fun `a program opens as it is by then, not as it was the day before`() {
        val day = app as NoonApp; app.library.update { it.copy(week = program) }; fun rest() { send(PlaybackService.PAUSE); waitFor("rest") { status == EngineStatus.PAUSED } }
        app.hub.play(SessionSource.Week(program), Restart.WEEK); send(PlaybackService.CARRY); waitFor("sound") { playing() }
        // By its alarm, and where the process looks at the clock by itself.
        for (alarm in listOf(true, false)) {
            rest(); val new = program.copy(name = "$alarm"); app.library.update { it.copy(week = new) }; day.days++
            if (alarm) send(PlaybackService.RECOVER, RestartReason.SCHEDULED_OPENING) else pass(31)
            waitFor("the new program") { playing() && (app.hub.state.value.source as SessionSource.Week).program == new }
        }
        // A fader that was moved in the pause is saved soon, although there is little else to do.
        rest(); app.hub.setVolume(.3f); pass(7); val file = SessionStore(File(Storage.dir(app), "session.json")); waitFor("saved") { file.read()?.snapshot?.volume == .3f }
        app.library.update { it.copy(settings = it.settings.copy(autoStartProgram = false)) }; day.days++; pass(31); assertEquals(EngineStatus.WAITING, status)
        app.library.update { it.copy(settings = it.settings.copy(autoStartProgram = true), week = null) }; day.days++; pass(31); assertEquals(EngineStatus.IDLE, status)
    }

    @Test fun `opening the app does not bring music out of the phone whose speaker was gone, but whoever presses play has it`() {
        val gone = stored(ENDLESS, app.clock().minusSeconds(60)).let { it.copy(snapshot = it.snapshot.copy(ducking = DuckState(paused = true, resumesItself = false))) }
        SessionStore(File(Storage.dir(app), "session.json")).write(gone, true)
        app.hub.peek(false); waitFor("rest") { app.hub.state.value.pause == PauseCause.OUTPUT_LOST }; pass(5); assertEquals(0L, frames)
        send(PlaybackService.RESUME); waitFor("sound") { playing() }
    }

    @Test fun `music whose speaker was gone when the process was killed does not come out of the phone`() {
        val gone = stored(ENDLESS, app.clock().minusSeconds(60)).let { it.copy(snapshot = it.snapshot.copy(ducking = DuckState(paused = true, resumesItself = false))) }
        SessionStore(File(Storage.dir(app), "session.json")).write(gone, true)
        send(PlaybackService.RECOVER, RestartReason.SYSTEM_KILL); waitFor("rest") { app.hub.state.value.pause == PauseCause.OUTPUT_LOST }
        pass(30); assertEquals(0L, frames); assertTrue("somebody has to look after it", app.reliability.shouldPlay && PlaybackService.foreground)
        val speaker = AudioDeviceInfoBuilder.newBuilder().setType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP).build()
        // Robolectric leaves out that sound goes into it and does not come from it.
        ReflectionHelpers.setField(Class.forName("android.media.AudioPort"), ReflectionHelpers.getField(speaker, "mPort"), "mRole", 2)
        // The first call only lists what is there.
        shadowOf(app.getSystemService(AudioManager::class.java)).let { it.addOutputDevice(speaker, true); it.removeOutputDevice(speaker, true); it.addOutputDevice(speaker, true) }; waitFor("sound") { playing() }
    }

    @Test @Config(application = FailingApp::class) fun `an opening in the middle of a call waits for its end`() {
        giveUp(); focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT); pass(3); app.library.update { it.copy(week = program) }
        shadowOf(app.getSystemService(AudioManager::class.java)).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_DELAYED)
        failing.fails = false; send(PlaybackService.RECOVER, RestartReason.SCHEDULED_OPENING); waitFor("rest") { app.hub.state.value.pause == PauseCause.INTERRUPTED }
        pass(20); assertEquals(0L, frames); focus(AudioManager.AUDIOFOCUS_GAIN); waitFor("sound") { playing() && app.hub.state.value.source is SessionSource.Week }
    }

    /** With the screen off a try takes some seconds. Nobody hears anything, and many press again. */
    @Test @Config(application = FailingApp::class) fun `a second press of the button of a speaker does not end the tries`() {
        giveUp()
        fun key(code: Int) { controller.get().onStartCommand(Intent(Intent.ACTION_MEDIA_BUTTON).setClass(app, PlaybackService::class.java).putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, code)), 0, 1) }
        for (code in listOf(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PAUSE)) {
            key(code); waitFor("a try") { status == EngineStatus.PREPARING }; key(code); pass(15); assertEquals(EngineStatus.ERROR, status); assertTrue(app.reliability.shouldPlay)
        }
        failing.fails = false; pass(700); waitFor("sound") { playing() }
        // Once there is music the button is what it always was.
        key(KeyEvent.KEYCODE_MEDIA_PAUSE); waitFor("pause") { status == EngineStatus.PAUSED }
    }

    @Test @Config(application = FailingApp::class) fun `every button that asks for music tries at once`() {
        giveUp()
        fun key(code: Int) { controller.get().onStartCommand(Intent(Intent.ACTION_MEDIA_BUTTON).setClass(app, PlaybackService::class.java).putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, code)), 0, 1) }
        val buttons = listOf<Pair<String, () -> Unit>>(
            "button of a speaker" to { key(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }, "the same on a speaker that believes music plays" to { key(KeyEvent.KEYCODE_MEDIA_PAUSE) },
            "next on the media card" to { app.hub.next() },
        )
        for ((what, press) in buttons) { val n = failing.tries.get(); press(); waitFor(what, 3) { failing.tries.get() > n && status == EngineStatus.ERROR } }
        val player = HubPlayer({ app }, app.hub, app.artwork)
        assertEquals("a resting player would cost the service its place in the foreground", Player.STATE_BUFFERING, player.playbackState); assertTrue(player.playWhenReady)
        key(KeyEvent.KEYCODE_MEDIA_STOP); waitFor("end of service") { !PlaybackService.foreground }
    }

    @Test @Config(application = FailingApp::class) fun `a process that dies while waiting would go on with the piece after the one that failed`() {
        giveUp()
        val file = SessionStore(File(Storage.dir(app), "session.json"))
        waitFor("saved") { file.read()?.snapshot?.let { it.status == SessionStatus.PLAYING && it.positionFrames == 0L && it.track != null && it.track!!.request.seed != failing.last!!.seed } == true }
    }

    @Test @Config(application = FailingApp::class) fun `where memory is still short after a kill, the service stays for the next try`() {
        SessionStore(File(Storage.dir(app), "session.json")).write(stored(ENDLESS, app.clock().minusSeconds(4)), true)
        send(PlaybackService.RECOVER, RestartReason.SYSTEM_KILL); waitFor("failure") { status == EngineStatus.ERROR }
        pass(12); assertTrue(PlaybackService.foreground); assertFalse(shadowOf(controller.get()).isStoppedBySelf)
        failing.fails = false; pass(60); waitFor("sound") { playing() }
    }

    @Test @Config(application = FailingApp::class) fun `where not a note could be made, the hub asks for a service all the same`() {
        while (shadowOf(app).nextStartedService != null) Unit
        app.hub.play(ENDLESS, null); waitFor("failure") { status == EngineStatus.ERROR }
        val asked = generateSequence { shadowOf(app).nextStartedService }.map { it.action }.toList()
        assertTrue("$asked", asked.size > 1 && asked.all { it == PlaybackService.CARRY })
    }

    @Test @Config(application = FailingApp::class) fun `between two tries nothing else takes the memory`() {
        giveUp(); val n = failing.tries.get()
        app.hub.prepare(); app.hub.expect(SessionSource.Endless(PlayItem.Style("1", com.storescore.engine.catalog.Styles.all[3].id, 1)))
        pass(1); Thread.sleep(500); assertEquals(n, failing.tries.get())
    }

    @Test @Config(application = FailingApp::class) fun `full memory while something is made ready does not end the app`() {
        val source = SessionSource.Endless(PlayItem.Style("1", com.storescore.engine.catalog.Styles.all[3].id, 1))
        app.hub.expect(source); waitFor("a failure") { failing.tries.get() > 0 }; failing.fails = false
        val other = SessionSource.Endless(PlayItem.Style("1", com.storescore.engine.catalog.Styles.all[4].id, 1))
        app.hub.expect(other); waitFor("the next one") { app.parts.readiness.has(other, app.clock()) }
    }

    @Test @Config(application = FailingApp::class) fun `full memory while a sample is made leaves the music alone`() {
        failing.fails = false; app.hub.play(ENDLESS, null); send(PlaybackService.CARRY); waitFor("sound") { playing() }
        val died = java.util.concurrent.ConcurrentLinkedQueue<String>(); Thread.setDefaultUncaughtExceptionHandler { t, e -> died += "${t.name}: $e" }
        failing.fails = true; val n = failing.tries.get(); app.samples.style(com.storescore.engine.catalog.Styles.all[5].id); waitFor("a failure") { failing.tries.get() > n && app.samples.state.value == null }
        failing.fails = false; pass(2); assertEquals(emptyList<String>(), died.toList()); assertTrue(playing())
    }

    // ---- another place in the piece ----

    @Test fun `the system may move the place and never sees the old one again`() {
        app.graph.player.play(ENDLESS, L10n("a", "a"))
        waitFor("sound") { playing() && app.hub.state.value.now != null }
        val system = HubPlayer({ app }, app.hub, app.artwork); val told = ArrayList<Long>()
        system.addListener(object : Player.Listener {
            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) { told += newPosition.positionMs }
        })
        assertTrue(system.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)); assertTrue(system.isCurrentMediaItemSeekable)
        for (c in listOf(Player.COMMAND_SEEK_BACK, Player.COMMAND_SEEK_FORWARD, Player.COMMAND_SEEK_TO_PREVIOUS)) assertFalse("$c", system.isCommandAvailable(c))
        val before = app.hub.state.value.now!!; val there = before.durationMs / 2
        system.seekTo(there)
        assertEquals("shown at once", there, system.currentPosition); assertEquals("not as if the music had to load", Player.STATE_READY, system.playbackState)
        waitFor("music from there") { system.refresh(); (app.hub.state.value.now?.positionMs ?: 0) > there + 1000 }
        assertTrue("told $told after $there", told.isNotEmpty() && told.all { it > there - 1000 })
        assertEquals(before.request.seed, app.hub.state.value.now!!.request.seed)
        system.seekToNext(); waitFor("another piece") { app.hub.state.value.now.let { it != null && it.request.seed != before.request.seed } }
        system.release()
    }

    @Test fun `a place chosen in a pause is silent, saved, and where the music goes on`() {
        app.graph.player.play(ENDLESS, L10n("a", "a"))
        waitFor("sound") { playing() && app.hub.state.value.now != null }
        app.graph.player.pause(); waitFor("pause") { app.hub.state.value.status == EngineStatus.PAUSED }
        fun rest() = repeat(50) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10) }
        rest() // the last block is written
        val before = app.hub.state.value.now!!; val there = before.durationMs / 2; val heard = frames
        app.graph.player.seek(before.request, there); waitFor("the place") { kotlin.math.abs(position() - there) < 50 }
        val file = SessionStore(File(Storage.dir(app), "session.json"))
        waitFor("saved") { file.read()?.snapshot?.let { it.status == SessionStatus.PAUSED_BY_USER && kotlin.math.abs(it.positionFrames / 44.1 - there) < 100 } == true }
        rest(); assertEquals("sound in a pause", heard, frames)
        assertEquals(PauseCause.USER, app.hub.state.value.pause); assertEquals(before.title, app.hub.state.value.now?.title); assertFalse(app.reliability.shouldPlay)
        send(PlaybackService.RESUME); waitFor("sound") { frames > heard && status == EngineStatus.PLAYING }
        assertTrue("${position()}", position() in there - 50..there + 5_000)
    }
}
