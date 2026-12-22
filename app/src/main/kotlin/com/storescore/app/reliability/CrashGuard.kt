package com.storescore.app.reliability

import com.storescore.app.data.SafeFile
import java.io.File

/** Counts crashes and recoveries in a small file, so that a music that crashes the app cannot do so forever. */
class CrashGuard(dir: File, private val now: () -> Long = System::currentTimeMillis) {
    enum class Verdict { RESTART, /** Once more, without the user's mixer and with other music. */ SAFE_MODE, /** Stop trying and tell the owner. */ GIVE_UP }

    private val crashes = TimeLog(File(dir, "crashes"), WEEK)
    private val recoveries = TimeLog(File(dir, "recoveries"), WEEK)

    fun crashed() = crashes.add(now())
    fun verdict(): Verdict {
        val n = crashes.since(now() - WINDOW)
        return if (n <= MAX) Verdict.RESTART else if (n == MAX + 1) Verdict.SAFE_MODE else Verdict.GIVE_UP
    }

    fun recovered() = recoveries.add(now())
    fun recoveriesThisWeek(): Int = recoveries.since(now() - WEEK)

    companion object {
        const val MAX = 3
        const val WINDOW = 5 * 60_000L
        const val WEEK = 7 * 24 * 3600_000L
    }
}

internal class TimeLog(file: File, private val keep: Long) {
    private val file = SafeFile(file)
    private fun all(): List<Long> = file.read { t -> t.lines().filter { it.isNotBlank() }.map { it.toLongOrNull() ?: return@read null } }.orEmpty()
    @Synchronized fun add(ms: Long) = file.write((all().filter { it > ms - keep && it <= ms } + ms).takeLast(200).joinToString("\n"))
    @Synchronized fun since(ms: Long): Int = all().count { it > ms }
}
