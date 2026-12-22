package com.storescore.app

import android.content.Intent
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.storescore.app.core.LibraryData
import com.storescore.app.di.StoreScoreApp
import com.storescore.app.di.app
import com.storescore.engine.play.EngineStatus
import java.io.File

/** What the tests share. They run inside the app's own process; .github/emulator-test.sh covers what needs the process to die. */
object Device {
    val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    val app: StoreScoreApp get() = instrumentation.targetContext.app
    val ui: UiDevice get() = UiDevice.getInstance(instrumentation)

    fun shell(command: String): String = ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }

    /** As after a new installation, but with the permissions that a person would grant in dialogs. */
    fun fresh() {
        shell("pm grant ${app.packageName} android.permission.POST_NOTIFICATIONS")
        shell("appops set ${app.packageName} SCHEDULE_EXACT_ALARM allow")
        app.hub.stop()
        waitFor("silence", 10) { app.hub.state.value.status == EngineStatus.IDLE }
        app.library.update { LibraryData() }
        app.library.flush()
    }

    fun launch() {
        val i = Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        app.startActivity(i)
    }

    fun waitFor(what: String, seconds: Int, done: () -> Boolean) {
        val until = SystemClock.elapsedRealtime() + seconds * 1000L
        while (!done()) {
            if (SystemClock.elapsedRealtime() > until) { picture("failed"); throw AssertionError("no $what within $seconds s; ${app.hub.state.value.run { "$status, pause $pause, session ${source != null}, continue $offerContinue, now $now" }}") }
            Thread.sleep(50)
        }
    }

    fun position(): Long = app.hub.state.value.now?.positionMs ?: -1

    /** Collected by the script from the app's folder on shared storage. */
    fun file(name: String) = File(app.getExternalFilesDir(Environment.DIRECTORY_PICTURES), name).also { it.parentFile!!.mkdirs() }
    fun picture(name: String) { ui.takeScreenshot(file("$name.png")) }
    fun note(text: String) { Log.i("StoreScoreTest", text); file("results.txt").appendText(text + "\n") }
}
