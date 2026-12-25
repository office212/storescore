package com.storescore.app.di

import com.storescore.app.assistant.Assistant
import com.storescore.app.core.AppGraph
import com.storescore.app.core.DeviceHealth
import com.storescore.app.core.Health
import com.storescore.app.core.RealStudio
import com.storescore.app.core.Tunes
import com.storescore.app.data.FileLibrary
import com.storescore.app.data.SafeFile
import com.storescore.app.data.SessionStore
import com.storescore.app.export.DesktopFolder
import com.storescore.app.export.desktopExporter
import com.storescore.app.playback.Keeper
import com.storescore.app.playback.PlaybackHub
import com.storescore.app.playback.RealPlayer
import com.storescore.app.playback.SamplePlayer
import com.storescore.app.playback.Speakers
import com.storescore.app.playback.SystemSpeakers
import com.storescore.app.reliability.CrashGuard
import com.storescore.app.reliability.Restart
import com.storescore.app.system.AssistantDoor
import com.storescore.app.system.Autostart
import com.storescore.app.system.Computer
import com.storescore.app.system.Log
import com.storescore.app.ui.nav.Instruments
import com.storescore.engine.catalog.Presets
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.play.Auditions
import com.storescore.engine.play.EngineParts
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.shouldPlay
import com.storescore.engine.session.RestartReason
import com.storescore.engine.synth.FolderPacks
import com.storescore.engine.synth.SoundPacks
import com.storescore.engine.synth.SynthBank
import com.storescore.engine.synth.SynthRendererFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Builds and owns everything that lives as long as the program, whether its window can be seen or not. */
class DesktopGraph(
    private val dir: File = Computer.dataDir, speakers: Speakers = SystemSpeakers, private val autostart: Autostart = Autostart(), exports: File = Computer.musicDir, awake: (Boolean) -> Unit = Computer::stayAwake,
    val parts: EngineParts = EngineParts(Styles, ProceduralComposer, SynthRendererFactory, CatalogPresets),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val library = FileLibrary(File(dir, "library.json"))
    private val store = SessionStore(File(dir, "session.json"))

    /** Music and exports both want the computer awake, each for itself. */
    private val busy = HashSet<String>()
    private val hold: (String, Boolean) -> Unit = { who, on -> synchronized(busy) { if (on) busy += who else busy -= who; awake(busy.isNotEmpty()) } }

    /** Whether music was playing when somebody last looked. True at the start means that the program ended without being closed: a power cut, or a crash. */
    private val duty = SafeFile(File(dir, "duty"))
    private val guard = CrashGuard(dir)
    private val safe: Boolean

    val hub: PlaybackHub
    val graph: AppGraph
    val health = DesktopHealth(autostart)
    private val clock = Executors.newSingleThreadScheduledExecutor { Thread(it, "opening").apply { isDaemon = true } }

    init {
        packs()?.let { SoundPacks.source = FolderPacks(it) } ?: Log.warn("no recorded instruments found; the computed ones play")
        Instruments.bank = SynthBank
        if (duty.read { it.trim().toBooleanStrictOrNull() } == true) guard.crashed()
        safe = guard.verdict() != CrashGuard.Verdict.RESTART
        hub = PlaybackHub(parts, library, store, object : Keeper {
            override fun guard(shouldPlay: Boolean) {
                hold("music", shouldPlay)
                try { duty.write(shouldPlay.toString()) } catch (e: Exception) { Log.warn("duty not saved", e) }
            }
        }, speakers)
        val samples = SamplePlayer(Auditions(parts, SynthBank), speakers) { hub.hold(it) }
        val player = RealPlayer(hub, samples, scope)
        graph = AppGraph(library, player, desktopExporter(parts, SynthBank, library, DesktopFolder(exports), { hold("export", it) }), health, RealStudio(library, player, parts.recipes), Tunes(parts::piece))
        // The catalog and the instruments take a moment to build. Whoever clicks "play" should find them ready.
        Thread({ Styles.all; Presets.all; SynthBank.all; SoundPacks.warm() }, "warm-up").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }.start()
        scope.launch { library.data.map { listOf(it.settings.businessType, it.week) }.distinctUntilChanged().drop(1).collect { hub.prepare() } }
        // "Carry on after a restart" can only work if the program is started.
        scope.launch { library.data.map { it.settings.startOnBoot }.distinctUntilChanged().drop(1).collect { if (it && autostart.possible && !autostart.on) { autostart.on = true; health.refresh() } } }
    }

    /** [hidden]: the computer has just been switched on and nobody asked for the window. */
    fun start(hidden: Boolean) {
        autostart.refresh()
        if (hidden) hub.recover(RestartReason.BOOT, safe) else hub.peek(safe)
        clock.scheduleWithFixedDelay(Openings(), 5, 5, TimeUnit.SECONDS)
    }

    // ---- assistants ----

    private val door = AssistantDoor(dir)

    /** Lets AI assistants in while the person allows it. [show] opens a link's query in the window. */
    fun openDoor(show: (String) -> Unit) {
        val assistant = Assistant(graph, Dispatchers.Main, show)
        scope.launch {
            library.data.map { it.settings.assistants }.distinctUntilChanged().collect { on ->
                try { if (on) door.open { tool, args -> runBlocking { assistant.call(tool, args) } } else door.close(true) } catch (e: Exception) { Log.warn("assistants", e) }
            }
        }
    }

    /** Whether something is going on or coming up that closing the window must not end. */
    fun hasDuty(): Boolean = hub.state.value.status.let { it.shouldPlay || it == EngineStatus.WAITING } ||
        library.data.value.let { it.settings.autoStartProgram && it.week != null }

    fun close() {
        clock.shutdownNow()
        door.close(false)
        hub.close()
        try { duty.write("false"); library.flush() } catch (e: Exception) { Log.warn("not saved at the end", e) }
        scope.cancel()
    }

    /** Looks at the clock instead of setting a timer, because a timer stands still while the computer sleeps. */
    private inner class Openings : Runnable {
        private var due: Instant? = null
        private var wall = System.currentTimeMillis(); private var steady = System.nanoTime() / 1_000_000

        override fun run() = try {
            val now = Instant.now()
            val w = System.currentTimeMillis(); val s = System.nanoTime() / 1_000_000
            if (abs((w - wall) - (s - steady)) > 10_000) hub.clockChanged()
            wall = w; steady = s
            due?.let { if (!now.isBefore(it)) hub.recover(RestartReason.SCHEDULED_OPENING, safe) }
            due = Restart.nextOpening(store.read(), library.data.value, now, ZoneId.systemDefault())
        } catch (e: Throwable) { try { Log.error("opening", e) } catch (_: Throwable) { } } // One error let through, full memory for example, and nobody would look at the clock again.
    }

    companion object {
        /** Installed programs carry the recordings with them; a program run from the sources takes them from there. */
        fun packs(): File? = listOfNotNull(System.getProperty("compose.application.resources.dir")?.let { File(it, "packs") }, System.getProperty("storescore.packs")?.let(::File), File("sounds/packs"), File("../sounds/packs")).firstOrNull { it.isDirectory }
    }
}

/** Android's questions, answered for a computer: nothing limits a running program, so the only one left is whether it is started. */
class DesktopHealth(private val autostart: Autostart) : Health {
    val canStart: Boolean get() = autostart.possible
    /** Set by the window: whether the program can live beside the clock. */
    @Volatile var staysBesideClock = true
    private fun look() = DeviceHealth(batteryExempt = true, exactAlarms = autostart.on || !autostart.possible, notifications = true, aggressiveMaker = null, recentKills = 0)
    private val values = MutableStateFlow(look())
    override val state: StateFlow<DeviceHealth> = values
    override fun refresh() { values.value = look() }
    override fun requestExactAlarms() { autostart.on = !autostart.on; refresh() }
    override fun requestBatteryExemption() = Unit
    override fun openMakerSettings() = Unit
}
