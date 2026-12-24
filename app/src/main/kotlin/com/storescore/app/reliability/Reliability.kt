package com.storescore.app.reliability

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.os.UserManager
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.storescore.app.core.Library
import com.storescore.app.data.SafeFile
import com.storescore.app.data.SessionStore
import com.storescore.app.di.app
import com.storescore.app.playback.Keeper
import com.storescore.app.playback.PlaybackService
import com.storescore.engine.session.RestartReason
import com.storescore.engine.session.SessionStatus
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Brings the music back, whatever ended it: a crash, the system, a maker's battery manager, a restart of the phone, an update.
 * The layers are listed in docs/RELIABILITY.md.
 */
class Reliability(private val context: Context, dir: File, private val library: Library, private val store: SessionStore) : Keeper {
    val alarms = Alarms(context)
    val guard = CrashGuard(dir)
    private val duty = SafeFile(File(dir, "duty"))

    /** Whether music was playing, resting for a call or waiting for its next try when somebody last looked. Survives the process. */
    @Volatile var shouldPlay: Boolean = duty.read { it.trim().toBooleanStrictOrNull() } ?: false; private set

    override fun carry() { if (!PlaybackService.foreground) PlaybackService.carry(context) }

    override fun guard(shouldPlay: Boolean) {
        if (this.shouldPlay != shouldPlay) {
            this.shouldPlay = shouldPlay
            try { duty.write(shouldPlay.toString()) } catch (e: Exception) { Log.e(TAG, "duty not saved", e) }
        }
        alarms.watchdog(shouldPlay)
        secondLayer(shouldPlay)
    }

    override fun scheduleOpening() = alarms.opening(Restart.nextOpening(store.read(), library.data.value, Instant.now(), ZoneId.systemDefault()))

    override fun countRecovery() { if (!endedByChoice()) guard.recovered() }

    /** Whether a restart of the phone or the app might have to start music. */
    fun worthWaking(): Boolean = library.data.value.settings.let { it.autoStartProgram && library.data.value.week != null } ||
        store.read()?.snapshot?.let { it.status == SessionStatus.PLAYING } == true

    /** Runs in the dying process: write down what happened, ask for a quick return, then let Android do as usual. */
    fun installCrashHandler() {
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                guard.crashed()
                if (shouldPlay) when (guard.verdict()) {
                    CrashGuard.Verdict.GIVE_UP -> { Notices(context).tapToStart(Notices.Why.CRASHES); alarms.watchdog(false); guardOff() }
                    else -> alarms.after(RESTART_MS, Alarms.Kind.CRASH)
                }
            } catch (_: Throwable) {
                // Nothing here may hide the original crash.
            }
            before?.uncaughtException(thread, error)
        }
    }

    private fun guardOff() { shouldPlay = false; duty.write("false") }

    /** WorkManager survives what alarms do not (some makers drop alarms of killed apps), but it only runs four times an hour and cannot always start a service. */
    private fun secondLayer(on: Boolean) {
        // Its database is locked until the owner has unlocked the phone once.
        if (!context.getSystemService(UserManager::class.java).isUserUnlocked) return
        try {
            val work = WorkManager.getInstance(context)
            if (on) work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<WatchdogWorker>(15, TimeUnit.MINUTES).build())
            else work.cancelUniqueWork(WORK)
        } catch (e: IllegalStateException) { Log.w(TAG, "no WorkManager", e) }
    }

    /** Swiping the app away in some launchers, "Force stop" and updates are not faults of the phone. */
    private fun endedByChoice(): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        val last = context.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 1).firstOrNull() ?: return false
        Log.i(TAG, "last exit: reason ${last.reason}, status ${last.status}, ${last.description}")
        return last.reason == ApplicationExitInfo.REASON_USER_REQUESTED || last.reason == ApplicationExitInfo.REASON_USER_STOPPED ||
            Build.VERSION.SDK_INT >= 34 && last.reason == ApplicationExitInfo.REASON_PACKAGE_UPDATED
    }

    private companion object { const val TAG = "StoreScore"; const val WORK = "watchdog"; const val RESTART_MS = 1500L }
}

class WatchdogWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext.app
        if (app.reliability.shouldPlay && !PlaybackService.alive) PlaybackService.recover(applicationContext, RestartReason.SYSTEM_KILL)
        return Result.success()
    }
}
