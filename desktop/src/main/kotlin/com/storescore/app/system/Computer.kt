package com.storescore.app.system

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.KnownFolders
import com.sun.jna.platform.win32.Shell32Util
import com.sun.jna.platform.win32.WinBase
import com.sun.jna.ptr.IntByReference
import java.awt.Desktop
import java.io.File
import java.net.URI
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** What differs between Windows, macOS and Linux. Every function here may fail on some computer; none of them may stop the program. */
object Computer {
    enum class Kind { WINDOWS, MAC, LINUX }

    val kind: Kind = System.getProperty("os.name").lowercase().let { if (it.startsWith("windows")) Kind.WINDOWS else if (it.startsWith("mac")) Kind.MAC else Kind.LINUX }
    private val home = File(System.getProperty("user.home"))
    private fun env(name: String) = System.getenv(name)?.takeIf { it.isNotBlank() }

    /** Library, session and log. Another folder can be given for tests. */
    val dataDir: File by lazy {
        System.getProperty("storescore.data")?.let(::File) ?: when (kind) {
            Kind.WINDOWS -> File(env("APPDATA") ?: "$home\\AppData\\Roaming", "StoreScore")
            Kind.MAC -> File(home, "Library/Application Support/StoreScore")
            Kind.LINUX -> File(env("XDG_DATA_HOME") ?: "$home/.local/share", "storescore")
        }
    }

    /** Where exported music goes. */
    val musicDir: File by lazy {
        val music = System.getProperty("storescore.music")?.let(::File) ?: when (kind) {
            // The person may have moved it, for instance into OneDrive.
            Kind.WINDOWS -> quietly("music folder") { File(Shell32Util.getKnownFolderPath(KnownFolders.FOLDERID_Music)) }
            Kind.MAC -> null
            Kind.LINUX -> ask("xdg-user-dir", "MUSIC")?.let(::File)?.takeIf { it.isAbsolute && it != home }
        } ?: File(home, "Music")
        File(music, "StoreScore")
    }

    /** Where people look for a file that has just been made. */
    val downloads: File by lazy { (if (kind == Kind.WINDOWS) quietly("downloads") { File(Shell32Util.getKnownFolderPath(KnownFolders.FOLDERID_Downloads)) } else null)?.takeIf { it.isDirectory } ?: File(home, "Downloads").takeIf { it.isDirectory } ?: home }

    // ---- staying awake ----

    /** Windows remembers the wish per thread, so one thread makes all of them. */
    private val awake = Executors.newSingleThreadExecutor { Thread(it, "stay-awake").apply { isDaemon = true } }
    private var music = false
    private var screens = 0
    private var helper: Process? = null

    /** While music plays the computer must not fall asleep by itself. The monitor may. */
    fun stayAwake(on: Boolean) = awake.execute { if (music != on) { music = on; hold() } }
    /** While the counter screen is open the monitor stays on too. */
    fun screenOn(on: Boolean) = awake.execute { screens += if (on) 1 else -1; hold() }

    private fun hold() = quietly("stay awake") {
        val screen = screens > 0; val any = music || screen
        if (kind == Kind.WINDOWS) {
            Kernel32.INSTANCE.SetThreadExecutionState(WinBase.ES_CONTINUOUS or (if (any) WinBase.ES_SYSTEM_REQUIRED else 0) or (if (screen) WinBase.ES_DISPLAY_REQUIRED else 0))
        } else {
            helper?.destroy(); helper = null
            // Both helpers end with this process, so a crash does not leave a computer that never sleeps.
            val pid = ProcessHandle.current().pid().toString()
            if (any) helper = start(
                if (kind == Kind.MAC) listOf("caffeinate", if (screen) "-di" else "-i", "-w", pid)
                else listOf("systemd-inhibit", "--what=" + if (screen) "idle:sleep" else "sleep", "--who=StoreScore", "--why=Music is playing", "--mode=block", "tail", "--pid=$pid", "-f", "/dev/null"),
            )
        }
    }

    // ---- small questions ----

    private interface User32 : Library { fun SystemParametersInfoW(action: Int, param: Int, value: IntByReference, update: Int): Boolean }

    private val still: Boolean by lazy {
        when (kind) {
            Kind.WINDOWS -> quietly("animations") { IntByReference(1).let { Native.load("user32", User32::class.java).SystemParametersInfoW(0x1042 /* SPI_GETCLIENTAREAANIMATION */, 0, it, 0) && it.value == 0 } }
            Kind.MAC -> ask("defaults", "read", "com.apple.universalaccess", "reduceMotion") == "1"
            Kind.LINUX -> ask("gsettings", "get", "org.gnome.desktop.interface", "enable-animations") == "false"
        } ?: false
    }
    fun animationsOff(): Boolean = still

    /** Shows finished files in the computer's own file window. [uris] are file: addresses. */
    fun showFiles(uris: List<String>) {
        val files = uris.map { File(URI(it)) }.ifEmpty { return }
        Thread {
            quietly("show files") {
                when (kind) {
                    Kind.WINDOWS -> start(listOf("explorer.exe", "/select,${files.first()}"))
                    Kind.MAC -> start(listOf("open", "-R") + files.map { it.path })
                    Kind.LINUX -> if (start(listOf("xdg-open", files.first().parent)) == null) Desktop.getDesktop().open(files.first().parentFile)
                }
            }
        }.start()
    }

    /** With the program that belongs to it. */
    fun openFile(file: File): Boolean = start(when (kind) { Kind.WINDOWS -> listOf("explorer.exe", file.path); Kind.MAC -> listOf("open", file.path); Kind.LINUX -> listOf("xdg-open", file.path) }) != null

    /** This program once more, as if the person had opened it: it must outlive whoever asked for it. */
    fun startProgram(): Boolean {
        val program = System.getProperty("jpackage.app-path") ?: return false
        return start(when (kind) {
            // The assistant ends what it has started when it is closed itself. What Explorer starts is on its own.
            Kind.WINDOWS -> listOf("explorer.exe", program)
            Kind.MAC -> listOf("open", program.substringBefore(".app/") + ".app")
            Kind.LINUX -> listOf("setsid", "-f", program)
        }) != null
    }

    private fun start(command: List<String>): Process? = try {
        ProcessBuilder(command).redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD)
            // The launcher leaves this for its own Java. Handed on, it ends a StoreScore that was unpacked on Linux instead of installed.
            .apply { environment().remove("_JPACKAGE_LAUNCHER") }.start()
    } catch (e: java.io.IOException) { Log.warn("no ${command.first()}", e); null }

    /** The first line another program answers, or null. */
    private fun ask(vararg command: String): String? = try {
        val p = ProcessBuilder(*command).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        if (!p.waitFor(1, TimeUnit.SECONDS)) { p.destroy(); null } else p.inputStream.bufferedReader().readLine()?.trim()?.takeIf { p.exitValue() == 0 && it.isNotEmpty() }
    } catch (_: java.io.IOException) { null }

    internal fun <T> quietly(what: String, work: () -> T): T? = try { work() } catch (e: Throwable) { Log.warn(what, e); null }
}
