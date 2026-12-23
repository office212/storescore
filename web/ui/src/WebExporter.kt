package com.storescore.app.export

import com.storescore.app.R
import com.storescore.app.core.ExportFormat
import com.storescore.app.core.ExportState
import com.storescore.app.core.ExportTarget
import com.storescore.app.core.ExportedFile
import com.storescore.app.core.Exporter
import com.storescore.app.core.LanguageChoice
import com.storescore.app.core.Library
import com.storescore.app.core.Tune
import com.storescore.app.platform.Words
import com.storescore.app.platform.isHebrew
import com.storescore.app.platform.logError
import com.storescore.app.platform.toPage
import com.storescore.app.system.forgetFiles
import com.storescore.app.system.help
import com.storescore.app.system.helpAway
import com.storescore.app.system.pdf
import com.storescore.app.system.room
import com.storescore.app.ui.visual.CoverKey
import com.storescore.engine.model.PieceRequest
import com.storescore.web.Ask
import com.storescore.web.Tell
import com.storescore.web.Wire
import com.storescore.web.WireTarget
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

/** The language of the app: the one chosen in it, or that of the browser. */
fun LanguageChoice.locale(): Locale = when (this) { LanguageChoice.SYSTEM -> Locale.getDefault(); LanguageChoice.ENGLISH -> Locale.ENGLISH; LanguageChoice.HEBREW -> Locale.forLanguageTag("he") }

/** The second worker: it makes files, and reads the melodies of pieces for their pictures, while the first one makes the music. */
class Helper(private val scope: CoroutineScope, private val library: Library) : Exporter {
    private val states = MutableStateFlow<ExportState>(ExportState.Idle)
    override val state: StateFlow<ExportState> = states
    private var target: ExportTarget? = null
    private var tunes = 0
    private val asked = HashMap<Int, CompletableDeferred<Tune>>()

    private fun say(a: Ask) = help(Wire.encodeToString(Ask.serializer(), a), ::hear)

    suspend fun tune(request: PieceRequest): Tune {
        val id = tunes++; val answer = CompletableDeferred<Tune>(); asked[id] = answer
        say(Ask.Tune(id, request)); return answer.await()
    }

    override fun export(target: ExportTarget, format: ExportFormat, withCertificate: Boolean) = begin(target, format == ExportFormat.MP3, withCertificate, true)
    override fun certificate(target: ExportTarget) = begin(target, mp3 = false, certificate = true, music = false)

    private fun begin(t: ExportTarget, mp3: Boolean, certificate: Boolean, music: Boolean) {
        if (states.value is ExportState.Running) return
        target = t; states.value = ExportState.Running(t, 0f)
        val l = library.data.value.settings.language.locale()
        forgetFiles()
        room { free ->
            if (target !== t) return@room
            val what = when (t) { is ExportTarget.Piece -> WireTarget(t.request, null, t.title, null); is ExportTarget.Session -> WireTarget(null, t.source, t.name, t.date.toString()) }
            say(Ask.Export(what, mp3, certificate, music, l.isHebrew, Words.text(l, R.string.pb_export_first_hour), Words.text(l, R.string.pb_export_part), free))
        }
    }

    override fun cancel() {
        if (states.value !is ExportState.Running) return
        // Whoever computes cannot listen, so the worker goes, and what it had written goes with it. The next question starts a new one.
        target = null; helpAway(); forgetFiles(); states.value = ExportState.Idle
        val lost = asked.values.toList(); asked.clear(); lost.forEach { it.completeExceptionally(IllegalStateException("cancelled")) }
    }
    override fun dismiss() { if (states.value !is ExportState.Running) states.value = ExportState.Idle }

    private fun hear(text: String) {
        when (val t = Wire.decodeFromString(Tell.serializer(), text)) {
            is Tell.Tune -> asked.remove(t.id)?.complete(Tune(FloatArray(t.steps.size) { t.steps[it] ?: Float.NaN }))
            is Tell.Progress -> target?.let { states.value = ExportState.Running(it, t.part) }
            is Tell.Files -> finish(t)
            is Tell.Failed -> fail(t.noSpace)
            is Tell.Problem -> if (t.fatal) fail(false)
            else -> Unit
        }
    }
    private fun fail(noSpace: Boolean) { target?.let { states.value = ExportState.Failed(it, noSpace) }; target = null }

    private fun finish(t: Tell.Files) {
        val mine = target ?: return
        scope.launch {
            states.value = try {
                ExportState.Done(mine, t.files.map { f ->
                    val p = f.paper; val c = p?.category
                    val at = if (p == null) f.at else certificatePages(p.text, c?.let { CoverKey(it, p.seed) }).pdf().let { b -> toPage(b) { pdf(f.name, it, b.size) } }
                    ExportedFile(f.name, at, f.mime)
                })
            } catch (e: Exception) { logError("certificate", e); ExportState.Failed(mine, false) }
            target = null
        }
    }
}
