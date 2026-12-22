package com.storescore.app.di

import com.storescore.app.data.isHebrew
import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.work.Configuration
import com.storescore.app.core.AppGraph
import com.storescore.app.core.RealStudio
import com.storescore.app.core.Tunes
import com.storescore.app.data.FileLibrary
import com.storescore.app.data.SessionStore
import com.storescore.app.data.Storage
import com.storescore.app.export.ExportService
import com.storescore.app.export.RealExporter
import com.storescore.app.playback.Artwork
import com.storescore.app.playback.AssetPacks
import com.storescore.app.playback.PlaybackHub
import com.storescore.app.playback.RealPlayer
import com.storescore.app.playback.SamplePlayer
import com.storescore.app.reliability.CrashGuard
import com.storescore.app.reliability.Notices
import com.storescore.app.reliability.RealHealth
import com.storescore.app.reliability.Reliability
import com.storescore.app.ui.nav.HasGraph
import com.storescore.app.ui.nav.Instruments
import com.storescore.app.ui.visual.LightTextures
import com.storescore.app.widget.WidgetUpdates
import com.storescore.engine.catalog.Presets
import com.storescore.engine.catalog.Styles
import com.storescore.engine.compose.ProceduralComposer
import com.storescore.engine.play.Auditions
import com.storescore.engine.play.EngineParts
import com.storescore.engine.session.PresetSource
import com.storescore.engine.session.WeightedStyle
import com.storescore.engine.synth.SoundPacks
import com.storescore.engine.synth.SynthBank
import com.storescore.engine.synth.SynthRendererFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File

/** The presets of the catalog, in the form the planner wants. */
object CatalogPresets : PresetSource {
    override fun styles(presetId: String) = Presets.find(presetId)?.styles?.map { WeightedStyle(it.styleId, it.weight.toFloat()) }.orEmpty()
    override val fallbackStyleId: String by lazy { Presets.beginner.first().styles.first().styleId }
}

/** Builds and owns everything that lives as long as the process. Also created by alarms, the widget and Android itself, long before or without any activity. */
open class StoreScoreApp : Application(), HasGraph, Configuration.Provider {
    /** On demand, not at start: a phone that starts at night runs this process before WorkManager's storage is unlocked. */
    override val workManagerConfiguration get() = Configuration.Builder().build()

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val library by lazy { FileLibrary(File(Storage.dir(this), "library.json")) }
    private val store by lazy { SessionStore(File(Storage.dir(this), "session.json")) }
    val parts by lazy { makeParts() }
    val artwork by lazy { Artwork({ isHebrew }) { Styles } }
    val reliability by lazy { Reliability(this, Storage.dir(this), library, store) }
    val hub by lazy { PlaybackHub(this, parts, library, store, reliability).also { WidgetUpdates.follow(this, it) } }
    val samples by lazy { SamplePlayer(Auditions(parts, SynthBank)) { hub.hold(it) } }
    /** Made anew each time, because the language may have changed. */
    val notices get() = Notices(this)
    override val graph: AppGraph by lazy {
        val player = RealPlayer(hub, samples, scope)
        AppGraph(library, player, RealExporter(this, parts, SynthBank, library, { ExportService.carry(this) }), RealHealth(this, reliability), RealStudio(library, player, parts.recipes), Tunes(parts::piece)).also {
            // The first look at the graph means that a person opened the app.
            hub.peek(safe = reliability.guard.verdict() != CrashGuard.Verdict.RESTART)
        }
    }

    protected open fun makeParts() = EngineParts(Styles, ProceduralComposer, SynthRendererFactory, CatalogPresets)

    override fun onCreate() {
        super.onCreate()
        reliability.installCrashHandler()
        Instruments.bank = SynthBank
        LightTextures.attach(this)
        SoundPacks.source = AssetPacks(assets)
        // The catalog and the instruments take a moment to build on a weak phone. Whoever taps "play" should find them ready.
        Thread({ Styles.all; Presets.all; SynthBank.all; SoundPacks.warm() }, "warm-up").apply { priority = Thread.NORM_PRIORITY - 1 }.start()
        scope.launch { library.data.map { listOf(it.week, it.programs, it.settings.autoStartProgram) }.distinctUntilChanged().drop(1).collect { reliability.scheduleOpening() } }
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var seen = 0
            override fun onActivityStarted(a: Activity) { if (++seen == 1) hub.inView(true); hub.prepare() }
            override fun onActivityCreated(a: Activity, b: Bundle?) = Unit
            override fun onActivityResumed(a: Activity) = Unit
            override fun onActivityPaused(a: Activity) = Unit
            override fun onActivityStopped(a: Activity) { if (--seen == 0) hub.inView(false) }
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) = Unit
            override fun onActivityDestroyed(a: Activity) = Unit
        })
        scope.launch { library.data.map { listOf(it.settings.businessType, it.week) }.distinctUntilChanged().drop(1).collect { hub.prepare() } }
    }
}

val Context.app: StoreScoreApp get() = applicationContext as StoreScoreApp
