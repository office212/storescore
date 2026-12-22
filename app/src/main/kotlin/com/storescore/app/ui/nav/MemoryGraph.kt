package com.storescore.app.ui.nav

import com.storescore.app.core.*
import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.session.SessionSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Lets the screens run without the playback side. Nothing sounds and nothing is stored. Used only if the Application is not a [HasGraph]. */
internal fun memoryGraph(): AppGraph {
    val library = object : Library {
        override val data = MutableStateFlow(LibraryData())
        override fun update(change: (LibraryData) -> LibraryData) = data.update(change)
    }
    val player = object : Player {
        override val state = MutableStateFlow(PlayerState())
        override fun levels() = FloatArray(6)
        override fun play(source: SessionSource, title: L10n) { state.value = PlayerState(PlayerStatus.PLAYING, source, title) }
        override fun pause() = state.update { it.copy(status = PlayerStatus.PAUSED) }
        override fun resume() = state.update { it.copy(status = PlayerStatus.PLAYING) }
        override fun stop() { state.value = PlayerState() }
        override fun next() = Unit
        override fun continueLast() = Unit
        override fun setMixer(mixer: MixerState) = state.update { it.copy(mixer = mixer) }
        override fun setVolume(volume: Float) = state.update { it.copy(volume = volume) }
        override fun setSleepTimer(minutes: Int?) = Unit
        override fun audition(styleId: String) = Unit
        override fun auditionInstrument(instrumentId: String) = Unit
        override fun stopAudition() = Unit
    }
    val exporter = object : Exporter {
        override val state = MutableStateFlow<ExportState>(ExportState.Idle)
        override fun export(target: ExportTarget, format: ExportFormat, withCertificate: Boolean) = Unit
        override fun certificate(target: ExportTarget) = Unit
        override fun cancel() = Unit
        override fun dismiss() = Unit
    }
    val health = object : Health {
        override val state = MutableStateFlow(DeviceHealth(true, true, true, null, 0))
        override fun refresh() = Unit
        override fun requestBatteryExemption() = Unit
        override fun requestExactAlarms() = Unit
        override fun openMakerSettings() = Unit
    }
    return AppGraph(library, player, exporter, health)
}
