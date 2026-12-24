package com.storescore.app.reliability

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.storescore.app.MainActivity
import com.storescore.app.di.app
import com.storescore.app.playback.PlaybackService
import com.storescore.engine.session.RestartReason
import java.time.Instant

/**
 * The only reliable way back into a dead process. Exact alarms also carry the right to start a foreground service from the background,
 * which nothing else that can happen at boot does (Android 15 and later).
 */
class Alarms(private val context: Context) {
    private val manager = context.getSystemService(AlarmManager::class.java)

    enum class Kind(val reason: RestartReason) { OPENING(RestartReason.SCHEDULED_OPENING), WATCHDOG(RestartReason.SYSTEM_KILL), BOOT(RestartReason.BOOT), UPDATED(RestartReason.APP_UPDATED), CRASH(RestartReason.CRASH), KILLED(RestartReason.SYSTEM_KILL) }

    /** Granted by the owner, or implied by the exemption from battery optimisation. */
    val exactAllowed: Boolean get() = Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()

    /** An alarm clock alarm is the one kind that no battery saver postpones. */
    fun opening(at: Instant?) {
        val pi = pending(Kind.OPENING)
        if (at == null) return manager.cancel(pi)
        val ms = at.toEpochMilli()
        try {
            if (exactAllowed) {
                val show = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
                manager.setAlarmClock(AlarmManager.AlarmClockInfo(ms, show), pi)
            } else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        } catch (e: SecurityException) { inexact(ms, pi, e) }
    }

    /** Looks after the service while music should play. Android allows idle phones one such alarm in about nine minutes. */
    fun watchdog(on: Boolean) = if (on) after(WATCHDOG_MS, Kind.WATCHDOG) else manager.cancel(pending(Kind.WATCHDOG))

    fun after(ms: Long, kind: Kind) {
        val at = System.currentTimeMillis() + ms
        val pi = pending(kind)
        try {
            if (exactAllowed) manager.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + ms, pi)
            else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) { inexact(at, pi, e) }
    }

    /** The permission can be withdrawn between the check and the call. */
    private fun inexact(at: Long, pi: PendingIntent, e: SecurityException) {
        Log.w("StoreScore", "exact alarm refused", e)
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun pending(kind: Kind) = PendingIntent.getBroadcast(
        context, kind.ordinal + 1, Intent(context, AlarmReceiver::class.java).setAction(kind.name), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object { const val WATCHDOG_MS = 12 * 60_000L }
}

/** Not exported: only our own alarms get here. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = Alarms.Kind.entries.firstOrNull { it.name == intent.action } ?: return
        val reliability = context.app.reliability
        if (kind == Alarms.Kind.WATCHDOG) {
            if (!reliability.shouldPlay) return
            reliability.alarms.watchdog(true)
            if (PlaybackService.alive && context.app.hub.state.value.source != null) return
        }
        // Used up now. Where other music plays, and goes on, nobody else would set the one for the next opening.
        if (kind == Alarms.Kind.OPENING) reliability.scheduleOpening()
        PlaybackService.recover(context, kind.reason)
    }
}

/**
 * Boot, update and clock changes. Leaves the start to an alarm: from Android 15 on a receiver of BOOT_COMPLETED may not start media playback.
 * A few seconds of delay also let the phone's audio system and Bluetooth come up.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val r = context.app.reliability
        when (intent.action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_BOOT_COMPLETED -> {
                // Arrives twice on phones with a screen lock; the second alarm replaces the first or finds the music playing.
                if (r.worthWaking()) {
                    // An inexact alarm carries no right to start the service. Before Android 15 this receiver has that right itself.
                    if (Build.VERSION.SDK_INT < 35 && !r.alarms.exactAllowed) PlaybackService.recover(context, RestartReason.BOOT)
                    else r.alarms.after(BOOT_DELAY_MS, Alarms.Kind.BOOT)
                }
                r.scheduleOpening()
            }
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                if (r.worthWaking()) r.alarms.after(UPDATE_DELAY_MS, Alarms.Kind.UPDATED)
                r.scheduleOpening()
            }
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> { r.scheduleOpening(); context.app.hub.clockChanged() }
            // The owner has just allowed exact alarms: what was set inexactly can now be set right.
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" -> { r.scheduleOpening(); if (r.shouldPlay) r.alarms.watchdog(true) }
        }
    }

    private companion object { const val BOOT_DELAY_MS = 15_000L; const val UPDATE_DELAY_MS = 6_000L }
}
