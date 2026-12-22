package com.storescore.app.export

import android.content.Context
import android.os.PowerManager
import android.os.Process
import android.system.ErrnoException
import android.system.OsConstants
import android.util.Log
import com.storescore.app.BuildConfig
import com.storescore.app.core.ExportFormat
import com.storescore.app.core.ExportState
import com.storescore.app.core.ExportTarget
import com.storescore.app.core.ExportedFile
import com.storescore.app.core.Exporter
import com.storescore.app.core.Library
import com.storescore.app.data.isHebrew
import com.storescore.app.ui.nav.AppLanguage
import com.storescore.app.R
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.export.Id3Tag
import com.storescore.engine.export.Mp3Encoder
import com.storescore.engine.export.WavWriter
import com.storescore.engine.model.InstrumentBank
import com.storescore.engine.model.L10n
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.model.SAMPLE_RATE
import com.storescore.engine.play.EngineParts
import com.storescore.engine.play.OfflineRender
import com.storescore.engine.play.OfflineSession
import com.storescore.engine.session.CertificateContent
import com.storescore.engine.session.CertificateKind
import com.storescore.engine.session.Certificates
import com.storescore.engine.session.CueSheet
import com.storescore.engine.session.DayProgram
import com.storescore.engine.session.MAX_TRACK_SEC
import com.storescore.engine.session.MusicNames
import com.storescore.engine.session.Playlist
import com.storescore.engine.session.SeedCode
import com.storescore.engine.session.SessionSource
import com.storescore.engine.session.TimedSession
import com.storescore.engine.session.TimedSessions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors

/** Names of styles, tunes and instruments for certificates and tags. */
class CatalogNames(private val parts: EngineParts, private val bank: InstrumentBank) : MusicNames {
    override fun style(styleId: String): L10n = parts.style(styleId).name
    override fun title(request: PieceRequest): L10n = parts.piece(request).title
    override fun instruments(request: PieceRequest): List<L10n> = 
        (if (request.recipe != null) parts.recipes.players(request) else parts.piece(request).parts.map { request.mixer.of(it.role).instrumentId ?: it.instrumentId })
        .distinct().filter(bank::has).map { bank.info(it).name }
}

/**
 * Renders to files, one job at a time. A file is either complete or not there: what is cancelled, fails or does not fit is removed again.
 * A program longer than a WAV file can hold is split, and each file says which part it is.
 */
class RealExporter(
    private val context: Context,
    private val parts: EngineParts,
    bank: InstrumentBank,
    private val library: Library,
    /** Brings a foreground service up for the time of the job. */
    private val carry: () -> Unit,
    private val folder: OutputFolder = OutputFolder.of(context),
    /** Android draws PDFs only on a device; tests on a computer put something else here. */
    private val writePdf: (CertificatePages, java.io.OutputStream) -> Unit = CertificatePages::writePdf,
    private val today: () -> LocalDate = LocalDate::now,
) : Exporter {
    private val states = MutableStateFlow<ExportState>(ExportState.Idle)
    override val state: StateFlow<ExportState> = states
    private val offline = OfflineRender(parts)
    private val names = CatalogNames(parts, bank)
    private val certificates = Certificates(names, BuildConfig.VERSION_NAME)
    private val worker = Executors.newSingleThreadExecutor { r ->
        // Below the music that may be playing at the same time, but not so low that Android parks it on a slow core.
        Thread({ Process.setThreadPriority(5); r.run() }, "export").apply { isDaemon = true }
    }
    @Volatile private var cancelled = false

    private class Cancelled : Exception()
    private class NoSpace : IOException()

    override fun export(target: ExportTarget, format: ExportFormat, withCertificate: Boolean) = run(target) { files -> music(target, format, withCertificate, files) }
    override fun certificate(target: ExportTarget) = run(target) { files -> onlyCertificate(target, files) }
    override fun cancel() { cancelled = true }
    override fun dismiss() { if (states.value !is ExportState.Running) states.value = ExportState.Idle }

    private fun run(target: ExportTarget, work: (MutableList<NewFile>) -> Unit) {
        synchronized(this) {
            if (states.value is ExportState.Running) return
            cancelled = false
            states.value = ExportState.Running(target, 0f)
        }
        carry()
        worker.execute {
            val lock = context.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "StoreScore:export")
            wake = lock
            val files = ArrayList<NewFile>()
            states.value = try {
                lock.acquire(WAKE_MS)
                work(files)
                ExportState.Done(target, files.map { it.finish() })
            } catch (_: Cancelled) { discard(files); ExportState.Idle } catch (e: Throwable) {
                Log.e("StoreScore", "export failed", e)
                discard(files)
                ExportState.Failed(target, noSpace = e.isFullDisk())
            } finally { if (lock.isHeld) lock.release() }
        }
    }

    private var wake: PowerManager.WakeLock? = null
    private var renewed = 0L

    private fun discard(files: List<NewFile>) = files.forEach { runCatching { it.abandon() } }

    private fun Throwable.isFullDisk(): Boolean = generateSequence(this) { it.cause }.take(5).any { it is NoSpace || (it is ErrnoException && it.errno == OsConstants.ENOSPC) || it.message?.contains("ENOSPC") == true }

    private fun words() = AppLanguage.wrap(context, library.data.value.settings.language)

    // ---- music ----

    private fun music(target: ExportTarget, format: ExportFormat, withCertificate: Boolean, files: MutableList<NewFile>) {
        val mp3 = format == ExportFormat.MP3
        // Lossy coding adds peaks; the extra headroom keeps the decoded file below full scale.
        val ceiling = if (mp3) MP3_CEILING else WAV_CEILING
        val name: String
        val job: OfflineSession
        when (target) {
            is ExportTarget.Piece -> { name = target.title; job = offline.piece(target.request, name, ceiling) }
            is ExportTarget.Session -> when (val s = plain(target)) {
                is DayProgram -> { name = "${target.name} ${target.date}"; job = offline.day(s, target.date, ZoneId.systemDefault(), ceiling, library.data.value.settings.crossfadeSec) ?: throw IOException("closed on ${target.date}") }
                is Playlist -> {
                    val endless = s.singlePass() !is com.storescore.engine.session.Runtime.Exact
                    name = if (endless) words().getString(R.string.pb_export_first_hour, target.name) else target.name
                    job = offline.playlist(s, ceiling, HOUR)
                }
                else -> throw IOException("nothing to export")
            }
        }
        val bytesPerFrame = if (mp3) KBPS * 125.0 / SAMPLE_RATE else 4.0
        if (job.expectedFrames * bytesPerFrame * 1.02 + SPARE_BYTES > folder.freeBytes()) throw NoSpace()

        val pieces = if (mp3) 1 else ((job.expectedFrames + WAV_PART - 1) / WAV_PART).toInt().coerceAtLeast(1)
        val stem = OutputFolder.fileName(name)
        val extension = if (mp3) "mp3" else "wav"; val mime = if (mp3) "audio/mpeg" else "audio/x-wav"
        val goOn = { done: Long -> progress(target, done.toFloat() / job.expectedFrames); if (cancelled) throw Cancelled(); true }
        var fileName = ""
        for (p in 1..pieces) {
            val title = if (pieces == 1) stem else OutputFolder.fileName(words().getString(R.string.pb_export_part, stem, p, pieces))
            fileName = "$title.$extension"
            val file = folder.create(fileName, mime).also(files::add)
            val sink = ChannelSink(file.channel)
            val encoder = if (mp3) Mp3Encoder(sink, KBPS, tag = tag(target, title)) else WavWriter(sink)
            job.writeTo(encoder, if (p == pieces) Long.MAX_VALUE else WAV_PART, goOn)
            encoder.finish(); sink.flush()
        }

        if (target is ExportTarget.Session) {
            val played = job.tracks()
            val he = words().isHebrew
            val titles = played.tracks.map { it.title ?: names.title(it.track.request).get(he) }
            text(files, "$stem.txt", "text/plain", CueSheet.trackList(played, titles))
            if (pieces == 1) text(files, "$stem.cue", "application/x-cue", CueSheet.cue(played, fileName, if (mp3) CueSheet.AudioFile.MP3 else CueSheet.AudioFile.WAV, titles))
            if (withCertificate) pdfs(files, stem, certificates.forSession(kind(target), renamed(played, name), business(), today()), played.tracks.firstOrNull()?.track?.request)
        } else if (withCertificate) piecePdfs(files, target as ExportTarget.Piece)
    }

    private fun progress(target: ExportTarget, p: Float) {
        val old = (states.value as? ExportState.Running)?.progress ?: 0f
        val now = p.coerceIn(0f, 0.999f)
        if (now - old >= 0.004f) states.value = ExportState.Running(target, now)
        val ms = System.nanoTime() / 1_000_000
        if (ms - renewed > WAKE_MS / 4) { renewed = ms; wake?.acquire(WAKE_MS) }
    }

    private fun tag(target: ExportTarget, title: String) = when (target) {
        is ExportTarget.Piece -> target.request.let { r ->
            Id3Tag(title, comment = "Style ${r.styleId}, seed ${SeedCode.of(r.seed)}, ${r.durationSec} s. $LICENCE", album = (r.recipe?.let(parts.recipes::name) ?: parts.style(r.styleId).name).get(words().isHebrew), year = today().year, lengthMs = r.durationSec * 1000L)
        }
        is ExportTarget.Session -> Id3Tag(title, comment = LICENCE, album = target.name, year = today().year)
    }

    /** What a session consists of on its date: a [DayProgram], a [Playlist], or null. */
    private fun plain(t: ExportTarget.Session): Any? = when (val s = t.source) {
        is SessionSource.Day -> s.program
        is SessionSource.Week -> s.program.programOn(t.date)
        is SessionSource.OfPlaylist -> s.playlist
        is SessionSource.Endless -> Playlist("export", t.name, listOf(s.item))
    }

    // ---- documents ----

    private fun onlyCertificate(target: ExportTarget, files: MutableList<NewFile>) = when (target) {
        is ExportTarget.Piece -> piecePdfs(files, target)
        is ExportTarget.Session -> {
            val sessions = TimedSessions(parts.presets)
            val s = when (val p = plain(target)) {
                is DayProgram -> sessions.day(p, target.date, ZoneId.systemDefault())
                is Playlist -> sessions.playlist(p) ?: sessions.exactly(p.name, SessionSource.OfPlaylist(p), HOUR)
                else -> null
            } ?: throw IOException("nothing to certify")
            val name = if (kind(target) == CertificateKind.DAY_PROGRAM) "${target.name} ${target.date}" else target.name
            pdfs(files, OutputFolder.fileName(name), certificates.forSession(kind(target), renamed(s, name), business(), today()), s.tracks.firstOrNull()?.track?.request)
        }
    }

    private fun kind(t: ExportTarget.Session) = if (t.source.scheduled) CertificateKind.DAY_PROGRAM else if (t.source is SessionSource.OfPlaylist) CertificateKind.PLAYLIST else CertificateKind.SESSION
    private fun renamed(s: TimedSession, name: String) = TimedSession(name, s.tracks, s.totalFrames)
    private fun business() = library.data.value.settings.businessName

    private fun piecePdfs(files: MutableList<NewFile>, t: ExportTarget.Piece) =
        pdfs(files, OutputFolder.fileName(t.title), certificates.forPiece(t.request, t.title, business(), today(), longForm = t.request.durationSec > MAX_TRACK_SEC), t.request)

    private fun pdfs(files: MutableList<NewFile>, stem: String, content: CertificateContent, first: PieceRequest?) {
        val cover = first?.let { CoverKey(parts.style(it.styleId).category, it.styleId) }
        for (he in listOf(true, false)) {
            if (cancelled) throw Cancelled()
            val file = folder.create("$stem - ${if (he) "אישור" else "certificate"}.pdf", "application/pdf").also(files::add)
            val bytes = java.io.ByteArrayOutputStream().also { writePdf(CertificateDesign.pages(context, content, he, cover), it) }.toByteArray()
            ChannelSink(file.channel).apply { write(bytes, 0, bytes.size); flush() }
        }
    }

    private fun text(files: MutableList<NewFile>, name: String, mime: String, content: String) {
        val file = folder.create(name, mime).also(files::add)
        // The mark at the start is how Windows players recognise Hebrew.
        val bytes = "\uFEFF$content".toByteArray()
        ChannelSink(file.channel).apply { write(bytes, 0, bytes.size); flush() }
    }

    companion object {
        const val KBPS = 192
        const val MP3_CEILING = -2.0
        private const val WAV_CEILING = -1.3
        /** Six hours; the format ends at 4 GB, which is 6 h 45 min. */
        private const val WAV_PART = 6L * 3600 * SAMPLE_RATE
        private const val HOUR = 3600L
        private const val SPARE_BYTES = 20_000_000L
        private const val WAKE_MS = 120_000L
        private const val LICENCE = "Composed on the device by StoreScore. May be used commercially by the holder; see the certificate."
    }
}
