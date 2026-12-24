package com.storescore.app.core

import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Role
import com.storescore.engine.play.SEEK_LEFT_SEC
import com.storescore.engine.session.SessionSource
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant

enum class PlayerStatus { IDLE, PREPARING, PLAYING, PAUSED, /** A program is armed and the shop is closed. */ WAITING, /** Music could not be made. It is tried again by itself. */ ERROR }

/** The track being heard. */
data class NowPlaying(
    val request: PieceRequest,
    val title: L10n,
    val styleId: String,
    /** Name of the program block, null outside programs. */
    val blockName: String?,
    val durationMs: Long,
    val positionMs: Long,
    /** Role to the instrument id actually sounding, in mixer order. */
    val parts: List<Pair<Role, String>>,
    /** How far the piece is composed and rendered, as a share of its length. After a jump, what lies before the new place was never made. */
    val composed: Float,
) {
    /** The last place one can go to. Whoever goes there still hears some of the piece before the next one begins. */
    val lastMs: Long get() = (durationMs - SEEK_LEFT_SEC * 1000L).coerceAtLeast(0)
}

data class UpNext(val title: L10n, val styleId: String, val blockName: String?, val startsAt: Instant?)

data class Audition(val styleId: String, val instrumentId: String? = null, /** 0..1 of the 15 seconds */ val progress: Float)

data class PlayerState(
    val status: PlayerStatus = PlayerStatus.IDLE,
    val source: SessionSource? = null,
    /** What the session is called: preset, style, playlist or program name. */
    val sourceTitle: L10n? = null,
    val now: NowPlaying? = null,
    val next: UpNext? = null,
    /** When the music ends by itself; null when endless. */
    val endsAt: Instant? = null,
    val nextOpening: Instant? = null,
    val mixer: MixerState = MixerState(),
    val sleepEndsAt: Instant? = null,
    val volume: Float = 1f,
    val audition: Audition? = null,
    /** The last session was cut off long ago; offer a "Continue" button. */
    val offerContinue: Boolean = false,
)

/** What the UI, the widget and the notification may ask of the player. Safe from the main thread; everything is asynchronous. */
interface Player {
    val state: StateFlow<PlayerState>

    /** Smoothed frequency band levels 0..1 for LightField. Cheap to call every frame. */
    fun levels(): FloatArray

    /** Somebody looks at this music and may ask for it next. While nothing plays, its start is made ready. */
    fun expect(source: SessionSource) = Unit
    /** The proposals in view, the most likely first. Their starts are made ready also while something else plays; an empty list lets go of them. */
    fun expect(proposals: List<PieceRequest>) = Unit
    fun play(source: SessionSource, title: L10n)
    fun pause()
    fun resume()
    fun stop()
    /** Crossfades to the next track, or to a fresh one in endless mode. */
    fun next()
    /**
     * Goes on at another place of [piece], the one in which the place was chosen. If another one is heard by then, nothing happens. Music that rests goes on
     * resting. [state] tells the new place at once.
     */
    fun seek(piece: PieceRequest, positionMs: Long)
    fun continueLast()

    /** Applies to what is playing now without a restart, and stays for the rest of the session. */
    fun setMixer(mixer: MixerState)
    fun setVolume(volume: Float)
    fun setSleepTimer(minutes: Int?)

    /** 15 seconds of a style, ducking or pausing the main music. Same style again stops it. */
    fun audition(styleId: String)
    fun auditionInstrument(instrumentId: String)
    fun stopAudition()
}

enum class ExportFormat { MP3, WAV }

sealed interface ExportTarget {
    data class Piece(val request: PieceRequest, val title: String) : ExportTarget
    /** A playlist, or one date of a program. */
    data class Session(val source: SessionSource, val name: String, val date: java.time.LocalDate) : ExportTarget
}

sealed interface ExportState {
    data object Idle : ExportState
    data class Running(val target: ExportTarget, val progress: Float) : ExportState
    data class Done(val target: ExportTarget, val files: List<ExportedFile>) : ExportState
    data class Failed(val target: ExportTarget, /** True when storage ran out. */ val noSpace: Boolean) : ExportState
}

/** [uri] is shareable. */
data class ExportedFile(val name: String, val uri: String, val mime: String)

interface Exporter {
    val state: StateFlow<ExportState>
    fun export(target: ExportTarget, format: ExportFormat, withCertificate: Boolean)
    /** Only the certificate PDFs, Hebrew and English. */
    fun certificate(target: ExportTarget)
    fun cancel()
    fun dismiss()
}

/** Reliability facts the UI explains to the owner. */
data class DeviceHealth(
    val batteryExempt: Boolean,
    val exactAlarms: Boolean,
    val notifications: Boolean,
    /** "samsung", "xiaomi", ... when that maker has extra settings that kill background apps. */
    val aggressiveMaker: String?,
    /** How many times playback had to recover from being killed in the last seven days. */
    val recentKills: Int,
)
interface Health {
    val state: StateFlow<DeviceHealth>
    fun refresh()
    fun requestBatteryExemption()
    fun requestExactAlarms()
    fun openMakerSettings()
}
