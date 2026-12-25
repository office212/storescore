package com.storescore.web

import com.storescore.engine.model.L10n
import com.storescore.engine.model.MixerState
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.Role
import com.storescore.engine.model.StyleCategory
import com.storescore.engine.play.EngineState
import com.storescore.engine.play.EngineStatus
import com.storescore.engine.play.PauseCause
import com.storescore.engine.play.PlayingTrack
import com.storescore.engine.play.UpcomingTrack
import com.storescore.engine.session.CertificateText
import com.storescore.engine.session.InstantText
import com.storescore.engine.session.SessionCodec
import com.storescore.engine.session.SessionSource
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

// What the page and the worker that makes the music say to each other, as JSON.

@Serializable
sealed interface Ask {
    /** The first message: the library as it is, the last session, and where the recordings lie. Without [play] the worker only makes files. */
    @Serializable @SerialName("start") data class Start(val library: String, val session: String?, val packs: String, val safe: Boolean, val play: Boolean) : Ask
    @Serializable @SerialName("library") data class Library(val library: String) : Ask
    @Serializable @SerialName("play") data class Play(val source: SessionSource, val title: L10n?) : Ask
    @Serializable @SerialName("resume") data object Resume : Ask
    @Serializable @SerialName("pause") data object Pause : Ask
    @Serializable @SerialName("stop") data object Stop : Ask
    @Serializable @SerialName("next") data object Next : Ask
    /** Another place in [piece], the one in which it was chosen. [n] counts these wishes: see [Tell.State]. */
    @Serializable @SerialName("seek") data class Seek(val piece: PieceRequest, val positionMs: Long, val n: Int) : Ask
    @Serializable @SerialName("mixer") data class Mixer(val mixer: MixerState) : Ask
    @Serializable @SerialName("volume") data class Volume(val volume: Float) : Ask
    @Serializable @SerialName("sleep") data class Sleep(val minutes: Int?) : Ask
    @Serializable @SerialName("hint") data class Hint(val source: SessionSource) : Ask
    @Serializable @SerialName("proposals") data class Proposals(val requests: List<PieceRequest>) : Ask
    @Serializable @SerialName("style") data class SampleStyle(val id: String) : Ask
    @Serializable @SerialName("instrument") data class SampleInstrument(val id: String) : Ask
    @Serializable @SerialName("quiet") data object SampleStop : Ask
    /** Whether anybody can see the moving light; if not, nobody needs to measure the music for it. */
    @Serializable @SerialName("seen") data class Seen(val visible: Boolean) : Ask
    /** For tests: every note of a piece as text. */
    @Serializable @SerialName("notes") data class Notes(val piece: PieceRequest) : Ask
    /** For the tool in skills/storescore: what an assistant asks. See com.storescore.engine.share.Guide. */
    @Serializable @SerialName("guide") data class Guide(val what: String, val words: String = "") : Ask
    /** For the same tool: the piece that this link names, as a file. */
    @Serializable @SerialName("make") data class Make(val link: String, val mp3: Boolean = true, val certificate: Boolean = false, val hebrew: Boolean = false) : Ask
    /** The melody of a piece from afar, for its picture. */
    @Serializable @SerialName("tune") data class Tune(val id: Int, val piece: PieceRequest) : Ask
    /** Only in a worker of its own: files, as the exporter of the app makes them. [words] are its texts in the language of the page, [free] the bytes there is room for. */
    @Serializable @SerialName("export") data class Export(val target: WireTarget, val mp3: Boolean, val certificate: Boolean, val music: Boolean, val hebrew: Boolean, val firstHour: String, val part: String, val free: Double) : Ask
}

@Serializable
sealed interface Tell {
    /** [sought]: the last [Ask.Seek] that was heard before this was said. What was said before it still names the old place. */
    @Serializable @SerialName("state") data class State(val state: WireState, val sought: Int = 0) : Tell
    @Serializable @SerialName("session") data class Session(val text: String) : Tell
    @Serializable @SerialName("levels") data class Levels(val levels: List<Float>) : Tell
    @Serializable @SerialName("sample") data class Sample(val styleId: String?, val instrumentId: String?, val progress: Float) : Tell
    /** Recordings on their way: how much of what the start needs is here. */
    @Serializable @SerialName("loading") data class Loading(val part: Float?) : Tell
    /** Whether the recordings can be reached. While they cannot, what is on this device goes on, and the rest waits. */
    @Serializable @SerialName("reach") data class Reach(val ok: Boolean) : Tell
    /** The server has other recordings by now than this page knows: somebody should open the new version. */
    @Serializable @SerialName("stale") data object Stale : Tell
    @Serializable @SerialName("notes") data class Notes(val text: String) : Tell
    @Serializable @SerialName("guide") data class Guide(val text: String) : Tell
    @Serializable @SerialName("tune") data class Tune(val id: Int, val steps: List<Float?>) : Tell
    @Serializable @SerialName("files") data class Files(val files: List<WireFile>) : Tell
    @Serializable @SerialName("failed") data class Failed(val noSpace: Boolean) : Tell
    @Serializable @SerialName("progress") data class Progress(val part: Float) : Tell
    @Serializable @SerialName("problem") data class Problem(val text: String, val fatal: Boolean) : Tell
}

val Wire = SessionCodec.json

/** What is to be saved: a piece, or a session and its date. */
@Serializable data class WireTarget(val piece: PieceRequest?, val source: SessionSource?, val name: String, val date: String?)
/** A finished file. A certificate comes as its text, because only the page can draw. */
@Serializable data class WireFile(val name: String, val mime: String, val at: String, val paper: WirePaper? = null)
@Serializable data class WirePaper(val text: CertificateText, val category: StyleCategory?, val seed: Long)

@Serializable
data class WireTrack(val request: PieceRequest, val title: L10n, val blockName: String?, val durationMs: Long, val positionMs: Long, val parts: List<WirePart>, val composed: Float)
@Serializable data class WirePart(val role: Role, val instrument: String)
@Serializable data class WireNext(val request: PieceRequest, val title: L10n, val blockName: String?, @Serializable(InstantText::class) val startsAt: Instant?)

/** [EngineState], which has no words of its own because on a phone and on a computer it never leaves the program. */
@Serializable
data class WireState(
    val status: EngineStatus, val pause: PauseCause?, val source: SessionSource?, val sourceTitle: L10n?, val now: WireTrack?, val next: WireNext?,
    @Serializable(InstantText::class) val endsAt: Instant?, @Serializable(InstantText::class) val nextOpening: Instant?, val mixer: MixerState,
    @Serializable(InstantText::class) val sleepEndsAt: Instant?, val volume: Float, val offerContinue: Boolean, val underruns: Long,
) {
    fun state() = EngineState(
        status, pause, source, sourceTitle, now?.run { PlayingTrack(request, title, blockName, durationMs, positionMs, parts.map { it.role to it.instrument }, composed) },
        next?.run { UpcomingTrack(request, title, blockName, startsAt) }, endsAt, nextOpening, mixer, sleepEndsAt, volume, offerContinue, underruns,
    )
    companion object {
        fun of(s: EngineState) = WireState(
            s.status, s.pause, s.source, s.sourceTitle, s.now?.run { WireTrack(request, title, blockName, durationMs, positionMs, parts.map { WirePart(it.first, it.second) }, composed) },
            s.next?.run { WireNext(request, title, blockName, startsAt) }, s.endsAt, s.nextOpening, s.mixer, s.sleepEndsAt, s.volume, s.offerContinue, s.underruns,
        )
    }
}
