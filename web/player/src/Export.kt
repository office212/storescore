package com.storescore.web.player

import com.storescore.app.core.ExportFormat
import com.storescore.app.core.ExportState
import com.storescore.app.core.ExportTarget
import com.storescore.app.core.ExportedFile
import com.storescore.app.core.Library
import com.storescore.app.core.LibraryData
import com.storescore.app.export.ExportHelp
import com.storescore.app.export.FileExporter
import com.storescore.app.export.NewFile
import com.storescore.app.export.OutputFolder
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.export.AudioEncoder
import com.storescore.engine.model.PieceRequest
import com.storescore.engine.play.EngineParts
import com.storescore.engine.play.OfflineSession
import com.storescore.engine.session.CertificateContent
import com.storescore.engine.synth.SynthBank
import com.storescore.web.Ask
import com.storescore.web.Tell
import com.storescore.web.WireFile
import com.storescore.web.WirePaper
import com.storescore.web.js.steady
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException
import java.io.OutputStream
import java.nio.channels.FileChannel
import java.time.LocalDate

// Files, made by the exporter of the app in a worker of its own, so that the music goes on.

/** The browser's own disk. The page hands the finished files on from there. */
private class BrowserFolder(private val free: Double) : OutputFolder {
    private var next = 0
    override fun freeBytes() = free.toLong()
    override fun create(name: String, mime: String): NewFile {
        val id = next++; fileOpen(id, name)
        return object : NewFile {
            override val channel = object : FileChannel() { override fun put(at: Long, data: ByteArray, n: Int) { if (!writeFile(id, at, data, 0, n)) throw IOException(FULL) } }
            override fun finish() = ExportedFile(name, fileClose(id, mime), mime)
            override fun abandon() { fileClose(id, mime) }
        }
    }
    companion object { const val FULL = "no space" }
}

private class BrowserHelp(private val scope: CoroutineScope, private val parts: EngineParts, private val a: Ask.Export) : ExportHelp {
    /** In the order in which they are asked for: Hebrew, English. */
    val papers = ArrayList<WirePaper>()
    override val hebrew get() = a.hebrew
    override fun firstHour(name: String) = a.firstHour.replace("%1\$s", name)
    override fun part(name: String, part: Int, of: Int) = a.part.replace("%1\$s", name).replace("%2\$d", part.toString()).replace("%3\$d", of.toString())
    override fun inTurn(job: suspend () -> Unit) { scope.launch { job() } }
    override suspend fun write(music: OfflineSession, encoder: AudioEncoder, frames: Long, goOn: (Long) -> Boolean) {
        var left = frames; var ordered: PieceRequest? = null; var breathed = steady()
        while (left > 0) {
            // Here nobody waits for sound, so whatever a step needs is here before it, as long as that may take.
            val c = music.coming()
            if (c != null && c.inFrames == 0L && c.request != ordered) { ordered = c.request; for (d in parts.order(c.request, c.mixer, 0, Hub.HEAD, measured = true)) d.done.await() }
            while (true) { val d = Fetching.missing() ?: break; d.done.await() }
            Fetching.step()
            val step = minOf(left, STEP); val n = music.writeTo(encoder, step, goOn); left -= n
            if (steady() - breathed > stint) { breath(); breathed = steady() }
            if (n < step) break
        }
    }
    override fun stayAwake() = Unit
    override fun mayRest() = Unit
    override fun isFullDisk(e: Throwable) = e.message == BrowserFolder.FULL
    override fun certificate(content: CertificateContent, hebrew: Boolean, cover: CoverKey?, out: OutputStream) { papers += WirePaper(content.text(hebrew), cover?.category, cover?.seed ?: 0) }
    /** The engine says what comes next one tenth of a second before it turns to it. */
    private companion object { const val STEP = 2048L; val stint = stint() }
}

fun export(scope: CoroutineScope, parts: EngineParts, data: LibraryData, a: Ask.Export, say: (Tell) -> Unit) {
    val help = BrowserHelp(scope, parts, a); val t = a.target; val piece = t.piece
    val library = object : Library { override val data: StateFlow<LibraryData> = MutableStateFlow(data); override fun update(change: (LibraryData) -> LibraryData) = Unit }
    val exporter = FileExporter(help, parts, SynthBank, library, {}, BrowserFolder(a.free))
    val target = if (piece != null) ExportTarget.Piece(piece, t.name) else ExportTarget.Session(t.source!!, t.name, LocalDate.parse(t.date!!))
    ServerPacks.strict = true
    scope.launch {
        if (a.music && piece != null) for (d in parts.order(piece, piece.mixer, 0, 4.0, measured = true)) d.done.await()
        if (a.music) exporter.export(target, if (a.mp3) ExportFormat.MP3 else ExportFormat.WAV, a.certificate) else exporter.certificate(target)
        when (val end = exporter.state.first { if (it is ExportState.Running) say(Tell.Progress(it.progress)); it !is ExportState.Running }) {
            is ExportState.Done -> { var i = 0; say(Tell.Files(end.files.map { f -> WireFile(f.name, f.mime, f.uri, if (f.mime == "application/pdf") help.papers[i++] else null) })) }
            is ExportState.Failed -> say(Tell.Failed(end.noSpace))
            else -> say(Tell.Failed(false))
        }
    }
}
