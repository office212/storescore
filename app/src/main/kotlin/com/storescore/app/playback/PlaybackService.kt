package com.storescore.app.playback

import android.app.ForegroundServiceStartNotAllowedException
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.common.Player
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.storescore.app.R
import com.storescore.app.ui.nav.AppLanguage
import com.storescore.app.di.app
import com.storescore.app.reliability.CrashGuard
import com.storescore.app.reliability.Alarms
import com.storescore.app.reliability.Notices
import com.storescore.app.reliability.Restart
import com.storescore.engine.catalog.Presets
import com.storescore.engine.model.Rng
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.PauseCause
import com.storescore.engine.play.shouldPlay
import com.storescore.engine.session.PlayItem
import com.storescore.engine.session.RestartReason
import com.storescore.engine.session.SessionSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the process in the foreground while music plays or is about to be tried again, and shows it to the system. The music itself lives in [PlaybackHub].
 *
 * We post the notification ourselves instead of leaving it to Media3, because the service has to be in the foreground before there is anything to show:
 * after a restart, Android allows only a few seconds between the start and the notification.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var player: HubPlayer
    private lateinit var session: MediaSession
    private lateinit var notification: MusicNotification
    private lateinit var words: Context
    private val hub get() = app.hub
    private var shown: Any? = null
    private var newest = 0
    /** This instance ends because there was nothing left to do, not because somebody stopped it from outside. */
    private var leaving = false

    override fun onCreate() {
        super.onCreate()
        alive = true
        inOwnLanguage()
        player = HubPlayer({ words }, hub, app.artwork)
        val stop = SessionCommand(STOP, android.os.Bundle.EMPTY)
        session = MediaSession.Builder(this, player).setSessionActivity(MusicNotification.open(this))
            .setMediaButtonPreferences(listOf(CommandButton.Builder(CommandButton.ICON_STOP).setCustomIconResId(R.drawable.pb_stop).setDisplayName(words.getString(R.string.pb_stop)).setSessionCommand(stop).build()))
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult =
                    MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(stop).build()).build()

                override fun onPlayerCommandRequest(session: MediaSession, controller: MediaSession.ControllerInfo, playerCommand: Int): Int {
                    // The first question when somebody says that the music jumped by itself.
                    if (playerCommand == Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM) Log.i(TAG, "another place, from ${controller.packageName}")
                    if (playerCommand != Player.COMMAND_STOP) return SessionResult.RESULT_SUCCESS
                    Log.i(TAG, "stop from ${controller.packageName}")
                    return if (mayStop(controller.packageName, packageName, hub.state.value.status == EngineStatus.PAUSED)) SessionResult.RESULT_SUCCESS else SessionError.ERROR_NOT_SUPPORTED
                }

                /**
                 * Handled here because Media3 passes a stop key on under the same name as the stops that [mayStop] keeps out. And between two tries a speaker
                 * believes that music plays, so its one button sends "pause": whoever presses it in the silence wants music, also the second time.
                 */
                override fun onMediaButtonEvent(session: MediaSession, controllerInfo: MediaSession.ControllerInfo, intent: Intent): Boolean {
                    val key = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java) ?: return false
                    val again = key.keyCode in TOGGLES && hub.state.value.status.let { it == EngineStatus.ERROR || it == EngineStatus.PREPARING && stuck }
                    if (!again && key.keyCode != KeyEvent.KEYCODE_MEDIA_STOP) return false
                    if (key.action == KeyEvent.ACTION_DOWN) { if (again) hub.resume() else hub.stop() }
                    return true
                }

                override fun onCustomCommand(session: MediaSession, controller: MediaSession.ControllerInfo, command: SessionCommand, args: android.os.Bundle): ListenableFuture<SessionResult> {
                    if (command.customAction == STOP) hub.stop()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
            }).build()
        addSession(session)
        scope.launch { hub.state.collect(::show) }
        scope.launch { app.library.data.map { it.settings.language }.distinctUntilChanged().drop(1).collect { inOwnLanguage(); show(hub.state.value) } }
    }

    private fun inOwnLanguage() {
        words = AppLanguage.wrap(this, app.library.data.value.settings.language)
        Notices.channels(words)
        notification = MusicNotification(words, app.artwork)
        shown = null
    }

    override fun onConfigurationChanged(newConfig: Configuration) { super.onConfigurationChanged(newConfig); inOwnLanguage(); show(hub.state.value) }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = session

    /** Media3 would post its own notification here. */
    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) = Unit

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        newest = startId; leaving = false
        // First of all, whatever comes: the system kills an app that was started this way and does not show itself.
        val allowed = goForeground(hub.state.value)
        when (val action = intent?.action) {
            // A null intent is the system bringing the service back after killing the process.
            null -> if (allowed) recover(RestartReason.SYSTEM_KILL) else retryByAlarm()
            RECOVER -> {
                // The service is open to other apps, so nothing about an intent can be taken for granted.
                val reason = RestartReason.entries.firstOrNull { it.name == intent.getStringExtra(REASON) } ?: RestartReason.SYSTEM_KILL
                if (allowed) recover(reason) else refused(reason)
            }
            CARRY -> if (!allowed) refused()
            RESUME -> { hub.resume(); app.notices.clearTap() }
            PLAY_TODAY -> { app.library.data.value.week?.let { hub.play(SessionSource.Week(it), Restart.WEEK) } ?: hub.resume(); app.notices.clearTap() }
            PLAY_PRESET -> Presets.find(intent.getStringExtra(PRESET).orEmpty())?.let { p ->
                val seed = Rng.derive(System.currentTimeMillis(), p.id)
                hub.play(SessionSource.Endless(PlayItem.Preset("quick-$seed", p.id, seed)), p.name)
            }
            PAUSE -> hub.pause()
            NEXT -> hub.next()
            STOP -> hub.stop()
            else -> { Log.i(TAG, "media button $action"); super.onStartCommand(intent, flags, startId) }
        }
        main.removeCallbacks(nothingToDo); main.postDelayed(nothingToDo, 5000)
        return START_STICKY
    }

    /** A command that changed nothing, such as "stop" while nothing plays, must not leave a notification behind. */
    private val nothingToDo = Runnable { hub.afterCommands { main.post(::leaveIfIdle) } }

    /** Asked only once the hub has worked off its commands: after a boot, a slow phone needs longer than five seconds just to load the session. */
    private fun leaveIfIdle() { if (hub.state.value.status.let { it == EngineStatus.IDLE || it == EngineStatus.WAITING }) leave() }

    private fun recover(reason: RestartReason) {
        val verdict = app.reliability.guard.verdict()
        if (verdict == CrashGuard.Verdict.GIVE_UP && (reason == RestartReason.CRASH || reason == RestartReason.SYSTEM_KILL)) {
            app.notices.tapToStart(Notices.Why.CRASHES)
            return leave()
        }
        hub.recover(reason, verdict != CrashGuard.Verdict.RESTART) { playing ->
            main.post { if (playing) app.notices.clearTap() else if (hub.state.value.status.let { it == EngineStatus.IDLE || it == EngineStatus.WAITING }) leave() }
        }
    }

    /** After a sticky restart some versions do not let us back into the foreground, but an exact alarm may. */
    private fun retryByAlarm() {
        Log.w(TAG, "restart not allowed in the foreground, trying again through an alarm")
        app.reliability.alarms.after(2000, Alarms.Kind.KILLED)
        stopSelf()
    }

    private fun refused(reason: RestartReason? = null) { if (reason != null) insist(app, reason.name); app.notices.tapToStart(Notices.Why.REFUSED); if (!hub.state.value.status.shouldPlay) stopSelf() }

    private fun goForeground(s: EngineState): Boolean = try {
        ServiceCompat.startForeground(this, Notices.MUSIC_ID, notification.build(s, session), if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0)
        foreground = true
        refusals = 0
        true
    } catch (e: IllegalStateException) { Log.w(TAG, "foreground refused", e); false }

    /** Music could not be made, and there has been none since. */
    private var stuck = false

    private fun show(s: EngineState) {
        player.refresh()
        if (s.status != EngineStatus.PREPARING) stuck = s.status == EngineStatus.ERROR
        // Everything visible, without the running position: the system moves the progress bar itself.
        val key = listOf(s.status, s.pause, s.now?.request?.seed, s.now?.title, s.now?.blockName, s.next?.title, s.next?.blockName, s.sourceTitle)
        if (key == shown) return
        shown = key
        main.removeCallbacks(restTooLong)
        when (s.status) {
            EngineStatus.IDLE, EngineStatus.WAITING -> if (foreground && s.source != null) leave()
            else -> {
                if (foreground) goForeground(s)
                // A paused shop phone goes back to being an ordinary phone after a while. A call or a lost speaker is not a pause.
                if (s.pause == PauseCause.USER || s.pause == PauseCause.TAKEN_OVER) main.postDelayed(restTooLong, REST_MS)
            }
        }
    }

    private val restTooLong = Runnable { leave() }

    private fun leave() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        foreground = false
        leaving = true
        // With the number: music that was asked for in this very moment keeps the service.
        stopSelf(newest)
    }

    /** Swiping the app out of the list of recent apps means "tidy up", not "stop the shop's music". */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val s = hub.state.value
        val resting = s.pause == PauseCause.INTERRUPTED || s.pause == PauseCause.OUTPUT_LOST
        if (!s.status.shouldPlay && !resting) super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        alive = false; foreground = false
        main.removeCallbacksAndMessages(null)
        scope.cancel()
        session.release(); player.release()
        super.onDestroy()
        if (leaving) { if (hub.state.value.status.shouldPlay) carry(app); return } // New music began while this instance was on its way out.
        // Stopped from outside while music plays or is about to be tried again, for example by "stop" in the list of active apps: then it has to be silent,
        // not run on uncared for.
        if (hub.state.value.status.shouldPlay) hub.pause()
    }

    companion object {
        private const val TAG = "StoreScore"
        const val RECOVER = "com.storescore.app.RECOVER"; const val CARRY = "com.storescore.app.CARRY"
        const val RESUME = "com.storescore.app.RESUME"; const val PAUSE = "com.storescore.app.PAUSE"; const val NEXT = "com.storescore.app.NEXT"; const val STOP = "com.storescore.app.STOP"
        /** One tap from outside the app: the program of the week, or a preset named by the extra [PRESET]. */
        const val PLAY_TODAY = "com.storescore.app.PLAY_TODAY"; const val PLAY_PRESET = "com.storescore.app.PLAY_PRESET"; const val PRESET = "preset"
        private const val REASON = "reason"
        /** An alarm opens the door for ten seconds only, and a phone that has just started can be busier than that. So the door is knocked on again. */
        private val RETRY_MS = longArrayOf(5_000, 15_000, 30_000, 60_000, 120_000)
        private var refusals = 0
        private fun insist(context: Context, reason: String?) {
            // Not with the kind of the opening or the watchdog: those alarms have their own next time.
            val kind = if (reason == RestartReason.CRASH.name || reason == RestartReason.SYSTEM_KILL.name) Alarms.Kind.KILLED else Alarms.Kind.BOOT
            if (refusals < RETRY_MS.size) context.app.reliability.alarms.after(RETRY_MS[refusals++], kind)
        }

        private const val REST_MS = 10 * 60_000L

        /** Same process, so a flag is enough. */
        @Volatile var alive = false; private set
        @Volatile var foreground = false; private set

        private val TOGGLES = setOf(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MEDIA_PAUSE)

        /**
         * When Android tidies up its media card it sends a plain "stop" that nobody pressed, seen on Android 14 when music starts right after other music
         * ended. That must not silence a shop. Media3 usually passes it on under our [own] name. Our stop button is a command of its own, the stop key of a
         * headset is handled apart, and other devices come under other names. Swiping away the card of paused music does mean "stop".
         */
        internal fun mayStop(from: String, own: String, paused: Boolean) = paused || from != "com.android.systemui" && from != own

        fun intent(context: Context, action: String): Intent = Intent(context, PlaybackService::class.java).setAction(action)

        /** Music has begun in the app; the service takes it over. */
        fun carry(context: Context) = start(context, intent(context, CARRY))
        /** Something outside the app wants the music back. */
        fun recover(context: Context, reason: RestartReason) = start(context, intent(context, RECOVER).putExtra(REASON, reason.name))

        private fun start(context: Context, intent: Intent) {
            try { ContextCompat.startForegroundService(context, intent) } catch (e: RuntimeException) {
                if (Build.VERSION.SDK_INT >= 31 && e !is ForegroundServiceStartNotAllowedException) throw e
                Log.w(TAG, "start refused", e)
                if (intent.action == RECOVER) insist(context, intent.getStringExtra(REASON))
                context.app.notices.tapToStart(Notices.Why.REFUSED)
            }
        }
    }
}
