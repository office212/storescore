package com.storescore.app.system

import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileLock
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Two programs would play over each other and overwrite each other's files. The second one asks the first to show its window, and ends. */
class OneProgram(private val dir: File) {
    private val knock = File(dir, "open")
    private var lock: FileLock? = null

    /** True when this is the only one. The system lets go of the lock even if the program crashes. */
    fun claim(): Boolean {
        dir.mkdirs()
        lock = try { RandomAccessFile(File(dir, "lock"), "rw").channel.tryLock() } catch (_: java.nio.channels.OverlappingFileLockException) { null }
        if (lock == null) knock.writeText("")
        else knock.delete()
        return lock != null
    }

    /** Calls [show] whenever somebody starts the program again. A file, not a network port, so no firewall asks about it. */
    fun listen(show: () -> Unit) {
        Executors.newSingleThreadScheduledExecutor { Thread(it, "knock").apply { isDaemon = true } }
            .scheduleWithFixedDelay({ if (knock.exists() && knock.delete()) show() }, 500, 500, TimeUnit.MILLISECONDS)
    }

    fun release() { lock?.let { it.release(); it.channel().close() }; lock = null }
}
